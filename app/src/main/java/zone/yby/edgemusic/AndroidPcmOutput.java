package zone.yby.edgemusic;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Local-URI PCM output foundation. Not yet selected by MainActivity or owned by PlaybackService.
 * Native resources are worker-owned; only the main-thread listener sees immutable snapshots.
 * No network URLs, DRM decryption, inferred PCM formats, wall-clock playhead, EQ or fake meter.
 */
public final class AndroidPcmOutput implements AutoCloseable {
    public enum State { IDLE, PREPARING, PLAYING, PAUSED, ENDED, FAILED, CLOSED }

    public interface Listener {
        void onSnapshot(Snapshot value);
        void onEnded();
        void onError(String safeCode);
    }

    public static final class Snapshot {
        public final State state;
        public final long positionMs, durationMs;
        public final int sampleRate, channels, encoding, audioSessionId;
        Snapshot(State state, long position, long duration, int rate, int channels, int encoding, int session) {
            this.state = state; positionMs = position; durationMs = duration;
            sampleRate = rate; this.channels = channels; this.encoding = encoding; audioSessionId = session;
        }
    }

    private final Context context;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> new Thread(task, "edge-pcm-output"));
    private final AtomicLong generation = new AtomicLong();
    private final PcmDynamics dynamics = new PcmDynamics();
    private volatile Run active;
    private volatile boolean closed;
    private volatile Snapshot snapshot = new Snapshot(State.IDLE, 0, 0, 0, 0, 0, 0);

    public AndroidPcmOutput(Context context, Listener listener) {
        if (context == null || listener == null) throw new IllegalArgumentException("pcm_owner");
        this.context = context.getApplicationContext(); this.listener = listener;
    }

    public Snapshot snapshot() { return snapshot; }
    public PcmDynamics dynamics() { return dynamics; }

    /** Caller must already hold permission for a user-selected content/file URI. Never fetches HTTP. */
    public synchronized void start(Uri source, long positionMs, boolean autoplay) {
        if (closed) throw new IllegalStateException("pcm_closed");
        if (source == null || !("content".equals(source.getScheme()) || "file".equals(source.getScheme())))
            throw new IllegalArgumentException("pcm_local_uri");
        Run previous = active;
        if (previous != null) previous.cancel();
        dynamics.reset();
        Run run = new Run(generation.incrementAndGet(), source, Math.max(0, positionMs), !autoplay);
        active = run;
        Snapshot value = new Snapshot(State.PREPARING, run.initialMs, 0, 0, 0, 0, 0);
        snapshot = value;
        post(run, () -> listener.onSnapshot(value));
        main.postDelayed(run.deadline, 20000);
        worker.execute(run);
    }

    public void pause() { Run run = active; if (run != null && !run.terminal.get()) { run.paused = true; run.wake(); } }
    public void resume() { Run run = active; if (run != null && !run.terminal.get()) { run.paused = false; run.wake(); } }
    public void seek(long positionMs) {
        Run run = active;
        if (run != null && !run.terminal.get()) { run.pendingSeek.set(Math.max(0, positionMs)); run.wake(); }
    }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true; generation.incrementAndGet();
        Run run = active; active = null;
        if (run != null) run.cancel();
        main.removeCallbacksAndMessages(null);
        worker.shutdownNow(); dynamics.reset();
        snapshot = new Snapshot(State.CLOSED, snapshot.positionMs, snapshot.durationMs, 0, 0, 0, 0);
    }

    private boolean current(Run run) { return !closed && active == run && generation.get() == run.id; }
    private void post(Run run, Runnable callback) {
        main.post(() -> { if (current(run)) callback.run(); });
    }

    private static final class Failure extends Exception {
        private static final long serialVersionUID = 1L;
        final String code;
        Failure(String code) { this.code = code; }
    }

    private final class Run implements Runnable {
        final long id, initialMs;
        final Uri uri;
        final AtomicLong pendingSeek = new AtomicLong(-1);
        final AtomicBoolean terminal = new AtomicBoolean();
        final Object wakeLock = new Object();
        volatile boolean cancelled, paused;
        final Runnable deadline = this::expirePreparation;
        MediaExtractor extractor;
        MediaCodec codec;
        AudioTrack track;
        final PcmClock clock = new PcmClock();
        boolean codecStarted, ready, inputEos, outputEos, trackRunning;
        int sampleRate, channels, encoding, frameSize, outputIndex = -1;
        ByteBuffer pendingOutput;
        long durationMs, seekBaseMs, lastPublish, lastAdvance, lastPlayed;
        State lastState = State.PREPARING;

        Run(long id, Uri uri, long initialMs, boolean paused) {
            this.id = id; this.uri = uri; this.initialMs = initialMs; this.paused = paused;
        }

        void cancel() { cancelled = true; main.removeCallbacks(deadline); wake(); }
        void expirePreparation() {
            synchronized (AndroidPcmOutput.this) {
                if (!ready) fail("PREPARE_TIMEOUT");
            }
        }
        void wake() { synchronized (wakeLock) { wakeLock.notifyAll(); } }
        void idle() throws InterruptedException { synchronized (wakeLock) { if (!cancelled) wakeLock.wait(5); } }
        void check() throws InterruptedException {
            if (cancelled || !current(this) || Thread.currentThread().isInterrupted()) throw new InterruptedException();
        }

        void fail(String code) {
            final Snapshot value;
            synchronized (AndroidPcmOutput.this) {
                if (!current(this) || !terminal.compareAndSet(false, true)) return;
                cancel();
                Snapshot before = snapshot;
                value = new Snapshot(State.FAILED, before.positionMs, before.durationMs,
                    before.sampleRate, before.channels, before.encoding, before.audioSessionId);
                snapshot = value;
            }
            post(this, () -> { listener.onSnapshot(value); if (current(this)) listener.onError("PCM_" + code); });
        }

        @Override public void run() {
            try {
                check(); prepare();
                MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
                lastAdvance = SystemClock.elapsedRealtime();
                while (true) {
                    check();
                    // Flushing before the initial output format can discard codec-specific data.
                    long seek = ready ? pendingSeek.getAndSet(-1) : -1;
                    if (seek >= 0) performSeek(seek);
                    if (ready) {
                        reconcilePause();
                        publish(false);
                        if (!trackRunning) {
                            synchronized (wakeLock) {
                                while (paused && !cancelled && pendingSeek.get() < 0) wakeLock.wait();
                            }
                            lastAdvance = SystemClock.elapsedRealtime(); continue;
                        }
                        // EOS may share the final nonempty payload: zero writes must still time out.
                        if ((pendingOutput != null || !outputEos) && SystemClock.elapsedRealtime() - lastAdvance > 20000)
                            throw new Failure("OUTPUT_STALLED");
                    }
                    if (pendingOutput != null) { writePending(); continue; }
                    if (outputEos) {
                        if (clock.drained()) { ended(); return; }
                        if (SystemClock.elapsedRealtime() - lastAdvance > 5000) throw new Failure("DRAIN_TIMEOUT");
                        idle(); continue;
                    }
                    feedInput();
                    int index = codec.dequeueOutputBuffer(info, 10000);
                    if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        configureOutput(codec.getOutputFormat());
                    } else if (index >= 0) {
                        if (!ready) configureOutput(codec.getOutputFormat());
                        consumeOutput(index, info);
                    }
                    if (ready && SystemClock.elapsedRealtime() - lastAdvance > 20000) throw new Failure("DECODE_STALLED");
                }
            } catch (InterruptedException cancelledRun) {
                // Cancellation is not a user-visible decoder error; the next generation owns state.
                Thread.currentThread().interrupt();
            } catch (Failure failure) { fail(failure.code); }
            catch (SecurityException denied) { fail("SOURCE_PERMISSION"); }
            catch (IOException input) { fail("SOURCE_IO"); }
            catch (RuntimeException nativeFailure) { fail("NATIVE_FAILURE"); }
            finally { release(); }
        }

        void prepare() throws IOException, Failure, InterruptedException {
            extractor = new MediaExtractor();
            extractor.setDataSource(context, uri, null);
            check();
            MediaFormat source = null; String mime = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat candidate = extractor.getTrackFormat(i);
                String type = candidate.getString(MediaFormat.KEY_MIME);
                if (type != null && type.startsWith("audio/")) {
                    extractor.selectTrack(i); source = candidate; mime = type; break;
                }
            }
            if (source == null) throw new Failure("NO_AUDIO_TRACK");
            if (source.containsKey(MediaFormat.KEY_DURATION)) durationMs = Math.max(0, source.getLong(MediaFormat.KEY_DURATION) / 1000);
            seekBaseMs = boundedSeek(initialMs);
            if (seekBaseMs > 0) extractor.seekTo(micros(seekBaseMs), MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            codec = MediaCodec.createDecoderByType(mime);
            // PCM16 is the documented default; an explicit output encoding is still checked below.
            codec.configure(source, null, null, 0); check();
            codec.start(); codecStarted = true;
        }

        long boundedSeek(long ms) { return durationMs > 0 ? Math.min(ms, durationMs) : ms; }
        long micros(long ms) { return ms > Long.MAX_VALUE / 1000 ? Long.MAX_VALUE : ms * 1000; }

        void feedInput() throws Failure {
            if (inputEos) return;
            int index = codec.dequeueInputBuffer(10000);
            if (index < 0) return;
            ByteBuffer input = codec.getInputBuffer(index);
            if (input == null) throw new Failure("INPUT_BUFFER");
            input.clear();
            int trackIndex = extractor.getSampleTrackIndex();
            PcmFrames.Input kind = PcmFrames.classify(trackIndex, trackIndex < 0 ? -1 : extractor.getSampleFlags(),
                MediaExtractor.SAMPLE_FLAG_ENCRYPTED);
            if (kind == PcmFrames.Input.ENCRYPTED) throw new Failure("DRM_UNSUPPORTED");
            int size = kind == PcmFrames.Input.END ? -1 : extractor.readSampleData(input, 0);
            if (size < 0) {
                codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputEos = true;
            } else {
                codec.queueInputBuffer(index, 0, size, extractor.getSampleTime(), 0);
                extractor.advance(); lastAdvance = SystemClock.elapsedRealtime();
            }
        }

        void configureOutput(MediaFormat format) throws Failure, InterruptedException {
            int rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            int count = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            int pcm = format.containsKey("pcm-encoding") ? format.getInteger("pcm-encoding") : AudioFormat.ENCODING_PCM_16BIT;
            if (rate < 8000 || rate > 384000) throw new Failure("RATE_UNSUPPORTED");
            if (count < 1 || count > 2) throw new Failure("CHANNELS_UNSUPPORTED");
            if (pcm != AudioFormat.ENCODING_PCM_16BIT && pcm != AudioFormat.ENCODING_PCM_FLOAT) throw new Failure("ENCODING_UNSUPPORTED");
            if (ready) {
                if (rate != sampleRate || count != channels || pcm != encoding) throw new Failure("MIDSTREAM_FORMAT_UNSUPPORTED");
                return;
            }
            sampleRate = rate; channels = count; encoding = pcm;
            frameSize = PcmFrames.frameBytes(encoding, channels);
            int mask = count == 1 ? AudioFormat.CHANNEL_OUT_MONO : AudioFormat.CHANNEL_OUT_STEREO;
            int minimum = AudioTrack.getMinBufferSize(rate, mask, pcm);
            if (minimum <= 0) throw new Failure("TRACK_CONFIG");
            int capacity = Math.max(minimum, rate / 10 * frameSize);
            capacity += (frameSize - capacity % frameSize) % frameSize;
            track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setChannelMask(mask).setEncoding(pcm).build())
                // Omit setSessionId: Builder allocates a fresh session by default.
                .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(capacity).build();
            if (track.getState() != AudioTrack.STATE_INITIALIZED) throw new Failure("TRACK_INIT");
            synchronized (AndroidPcmOutput.this) {
                check(); clock.reset(rate, seekBaseMs); ready = true; dynamics.reset();
            }
            main.removeCallbacks(deadline); reconcilePause(); publish(true);
        }

        void consumeOutput(int index, MediaCodec.BufferInfo info) throws Failure {
            outputIndex = index;
            if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputEos = true;
            if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0 || info.size == 0) { releaseOutput(); return; }
            ByteBuffer buffer = codec.getOutputBuffer(index);
            if (buffer == null || info.size % frameSize != 0) throw new Failure("OUTPUT_FRAME");
            pendingOutput = PcmFrames.payload(buffer, info.offset, info.size);
            int skip = PcmFrames.skipFrames(info.presentationTimeUs, micros(seekBaseMs), sampleRate, info.size / frameSize);
            pendingOutput.position(skip * frameSize);
            if (!pendingOutput.hasRemaining()) releaseOutput();
            lastAdvance = SystemClock.elapsedRealtime();
        }

        void writePending() throws Failure, InterruptedException {
            int before = pendingOutput.position();
            int written = track.write(pendingOutput, pendingOutput.remaining(), AudioTrack.WRITE_NON_BLOCKING);
            if (written < 0) throw new Failure("TRACK_WRITE");
            if (written % frameSize != 0) throw new Failure("TRACK_PARTIAL_FRAME");
            if (written > 0) {
                clock.written(written / frameSize);
                ByteBuffer measured = pendingOutput.duplicate(); measured.position(before); measured.limit(before + written);
                synchronized (AndroidPcmOutput.this) {
                    if (current(this)) dynamics.capture(measured, written, PcmFrames.dynamicsFormat(encoding), channels, sampleRate);
                }
                lastAdvance = SystemClock.elapsedRealtime();
            } else idle();
            if (!pendingOutput.hasRemaining()) releaseOutput();
        }

        void releaseOutput() {
            pendingOutput = null;
            if (outputIndex >= 0) { codec.releaseOutputBuffer(outputIndex, false); outputIndex = -1; }
        }

        void reconcilePause() {
            if (paused && trackRunning) {
                track.pause(); clock.sample(track.getPlaybackHeadPosition()); trackRunning = false;
            } else if (!paused && !trackRunning) {
                track.play(); trackRunning = true; lastAdvance = SystemClock.elapsedRealtime();
            }
        }

        void performSeek(long targetMs) {
            seekBaseMs = boundedSeek(targetMs);
            if (track != null) { track.pause(); track.flush(); trackRunning = false; }
            releaseOutput(); codec.flush();
            extractor.seekTo(micros(seekBaseMs), MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            inputEos = false; outputEos = false; dynamics.reset();
            if (ready) { clock.reset(sampleRate, seekBaseMs); reconcilePause(); }
            lastPlayed = 0; lastAdvance = SystemClock.elapsedRealtime(); publish(true);
        }

        void publish(boolean force) {
            long now = SystemClock.elapsedRealtime();
            if (ready && trackRunning) clock.sample(track.getPlaybackHeadPosition());
            if (clock.playedFrames() > lastPlayed) { lastPlayed = clock.playedFrames(); lastAdvance = now; }
            State state = ready ? (trackRunning ? State.PLAYING : State.PAUSED) : State.PREPARING;
            if (!force && state == lastState && now - lastPublish < 250) return;
            lastPublish = now; lastState = state;
            long position = ready ? clock.positionMs() : seekBaseMs;
            if (durationMs > 0) position = Math.min(position, durationMs);
            Snapshot value = new Snapshot(state, position, durationMs, sampleRate, channels, encoding,
                track == null ? 0 : track.getAudioSessionId());
            synchronized (AndroidPcmOutput.this) {
                if (current(this) && !terminal.get()) {
                    snapshot = value; post(this, () -> { if (!terminal.get()) listener.onSnapshot(value); });
                }
            }
        }

        void ended() {
            final Snapshot value;
            synchronized (AndroidPcmOutput.this) {
                if (!current(this) || !terminal.compareAndSet(false, true)) return;
                long position = clock.positionMs();
                if (durationMs > 0) position = Math.min(position, durationMs);
                value = new Snapshot(State.ENDED, position, durationMs, sampleRate, channels, encoding,
                    track == null ? 0 : track.getAudioSessionId());
                snapshot = value;
            }
            post(this, () -> { listener.onSnapshot(value); if (current(this)) listener.onEnded(); });
        }

        void release() {
            main.removeCallbacks(deadline);
            if (track != null) {
                try { track.pause(); track.flush(); } catch (RuntimeException ignored) { }
                try { track.release(); } catch (RuntimeException ignored) { }
                track = null;
            }
            if (codec != null) {
                if (codecStarted) try { codec.stop(); } catch (RuntimeException ignored) { }
                try { codec.release(); } catch (RuntimeException ignored) { }
                codec = null;
            }
            if (extractor != null) {
                try { extractor.release(); } catch (RuntimeException ignored) { }
                extractor = null;
            }
            if (current(this)) dynamics.reset();
        }
    }
}

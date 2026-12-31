package zone.yby.edgemusic;

import android.media.audiofx.Visualizer;
import android.os.Handler;
import android.os.Looper;

/**
 * Real audio bands for the lyrics rhythm meter.
 * Binds an Android Visualizer to the current MediaPlayer audio session, maps the
 * FFT frame through AudioBandMapper and delivers bass/mids/treble on the main thread.
 */
final class VisualizerRhythm {
    interface Listener {
        void onBands(float bass, float mids, float treble);
    }

    private static final int PREFERRED_CAPTURE_SIZE = 1024;
    private static final int FALLBACK_SAMPLE_RATE = 44100;
    private static final int FALLBACK_CAPTURE_RATE = 20000;

    private final int sessionId;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile Listener listener;
    private Visualizer visualizer;
    private int sampleRate = FALLBACK_SAMPLE_RATE;
    private volatile boolean running;
    private volatile boolean released;

    VisualizerRhythm(int sessionId, Listener listener) {
        this.sessionId = sessionId;
        this.listener = listener;
    }

    /** 1024 when the device allows it; otherwise the closest allowed capture size. */
    static int captureSize(int[] range) {
        if (range == null || range.length < 2) return PREFERRED_CAPTURE_SIZE;
        int min = range[0], max = range[1];
        if (min <= 0 || max < min) return PREFERRED_CAPTURE_SIZE;
        if (PREFERRED_CAPTURE_SIZE < min) return min;
        if (PREFERRED_CAPTURE_SIZE > max) return max;
        return PREFERRED_CAPTURE_SIZE;
    }

    /** Creates and enables the Visualizer. Returns false when the device or session cannot provide one. */
    boolean start() {
        if (released || running) return running && !released;
        if (sessionId <= 0 || listener == null) return false;
        Visualizer created = null;
        try {
            created = new Visualizer(sessionId);
            if (created.setCaptureSize(captureSize(Visualizer.getCaptureSizeRange())) != Visualizer.SUCCESS) {
                created.release();
                return false;
            }
            int rate = created.getSamplingRate();
            sampleRate = rate > 0 ? rate : FALLBACK_SAMPLE_RATE;
            int maxRate = Visualizer.getMaxCaptureRate();
            int listenerResult = created.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override public void onWaveFormDataCapture(Visualizer visualizer, byte[] waveform, int samplingRate) { }
                @Override public void onFftDataCapture(Visualizer visualizer, byte[] fft, int samplingRate) {
                    handleFft(fft, samplingRate);
                }
            }, maxRate > 0 ? maxRate : FALLBACK_CAPTURE_RATE, false, true);
            if (listenerResult != Visualizer.SUCCESS) {
                created.release();
                return false;
            }
            if (created.setEnabled(true) != Visualizer.SUCCESS) {
                try { created.setEnabled(false); } catch (Exception ignored) { }
                created.release();
                return false;
            }
            visualizer = created;
            running = true;
            return true;
        } catch (Exception | LinkageError failure) {
            if (created != null) {
                try { created.setEnabled(false); } catch (Exception ignored) { }
                try { created.release(); } catch (Exception ignored) { }
            }
            visualizer = null;
            running = false;
            return false;
        }
    }

    private void handleFft(byte[] fft, int rate) {
        if (released || !running) return;
        float[] bands = AudioBandMapper.bands(fft, rate > 0 ? rate : sampleRate);
        final float bass = bands[0], mids = bands[1], treble = bands[2];
        main.post(() -> {
            if (released || !running) return;
            Listener target = listener;
            if (target != null) target.onBands(bass, mids, treble);
        });
    }

    boolean isRunning() {
        return running && !released && visualizer != null;
    }

    /** Stops capture and releases the Visualizer and all queued main-thread updates. */
    void stop() {
        running = false;
        main.removeCallbacksAndMessages(null);
        Visualizer active = visualizer;
        visualizer = null;
        if (active != null) {
            try { active.setEnabled(false); } catch (Exception ignored) { }
            try { active.release(); } catch (Exception ignored) { }
        }
    }

    /** Stops and prevents any later start or callback. */
    void release() {
        released = true;
        listener = null;
        stop();
    }
}

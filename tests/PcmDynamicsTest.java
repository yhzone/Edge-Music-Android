import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Random;
import zone.yby.edgemusic.PcmDynamics;

/** Numeric fixtures only: does not produce audio files, access songs, or play sound. */
public final class PcmDynamicsTest {
    private static int checks;
    private static void check(boolean value) { checks++; if (!value) throw new AssertionError("check " + checks); }
    private static void eq(double expected, double actual) {
        check(Double.isFinite(actual) && Math.abs(expected - actual) <= 1e-12);
    }
    private static PcmDynamics active() { PcmDynamics d = new PcmDynamics(); d.subscribe(1, true); return d; }
    private static ByteBuffer samples(int format, int channels, int frames, int rate, double hz, boolean antiphase) {
        ByteBuffer b = ByteBuffer.allocate(frames * channels * (format == 1 ? 2 : 4)).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < frames; i++) {
            double value = .35 * Math.sin(i * 2 * Math.PI * hz / rate);
            for (int c = 0; c < channels; c++) {
                double sample = antiphase && c % 2 != 0 ? -value : value;
                if (format == 1) b.putShort((short) Math.round(sample * 32768));
                else b.putInt((int) Math.round(sample * 2147483648d));
            }
        }
        b.flip(); return b;
    }
    private static double[] tone(double hz) {
        PcmDynamics d = active();
        for (int n = 0; n < 10; n++) {
            ByteBuffer b = samples(3, 1, 4800, 48000, hz, false);
            d.capture(b, b.remaining(), 3, 1, 48000); d.tick();
        }
        return d.bands();
    }
    private static void rules() throws Exception {
        PcmDynamics d = new PcmDynamics(); check(!d.enabled()); eq(0, d.tick());
        ByteBuffer full = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN);
        while (full.hasRemaining()) full.putShort(Short.MIN_VALUE); full.flip();
        d.capture(full, 16, 1, 1, 48000); eq(0, d.tick());
        d.subscribe(7, true); d.subscribe(7, true); check(d.enabled());
        d.capture(full, 16, 1, 1, 48000); eq(1, d.tick());
        d.subscribe(8, true); d.subscribe(7, false); check(d.enabled());
        d.subscribe(8, false); check(!d.enabled()); eq(0, d.tick());
        for (double band : d.bands()) eq(0, band);
        d.subscribe(8, true); d.capture(full, 16, 1, 1, 48000); d.reset(); check(d.enabled()); eq(0, d.tick());
        d.capture(full, 16, 1, 1, 48000); d.tick(); double[] copy = d.bands(); copy[0] = -100; check(d.bands()[0] >= 0);
        d.reset();
        for (int format : new int[]{0, 2, 5, Integer.MAX_VALUE}) d.capture(full, 16, format, 1, 48000);
        for (int ch : new int[]{0, -1, 9, Integer.MAX_VALUE}) d.capture(full, 16, 1, ch, 48000);
        for (int size : new int[]{0, -1, Integer.MIN_VALUE}) d.capture(full, size, 1, 1, 48000);
        d.capture(null, 16, 1, 1, 48000); eq(0, d.tick());
        d.capture(full, 1, 1, 1, 48000); eq(0, d.tick());
        // Every view's remaining region is its own logical Core ArrayBuffer.
        for (int format : new int[]{1, 3}) for (int channels = 1; channels <= 8; channels++) {
            ByteBuffer source = samples(format, channels, 97, 48000, 371, true);
            PcmDynamics reference = active(); reference.capture(source, Integer.MAX_VALUE, format, channels, 48000);
            double pulse = reference.tick(); double[] bands = reference.bands();
            for (int kind = 0; kind < 6; kind++) {
                ByteBuffer storage = kind % 2 == 0 ? ByteBuffer.allocate(source.remaining() + 19) : ByteBuffer.allocateDirect(source.remaining() + 19);
                storage.position(7); storage.put(source.duplicate()); storage.limit(storage.position()); storage.position(7);
                ByteBuffer view = kind >= 2 ? storage.slice() : storage;
                if (kind >= 4) view = view.asReadOnlyBuffer();
                view.order(ByteOrder.BIG_ENDIAN); int position = view.position(), limit = view.limit(); view.mark();
                PcmDynamics actual = active(); actual.capture(view, Integer.MAX_VALUE, format, channels, 48000);
                eq(pulse, actual.tick()); for (int i = 0; i < 3; i++) eq(bands[i], actual.bands()[i]);
                check(view.position() == position); check(view.limit() == limit); check(view.order() == ByteOrder.BIG_ENDIAN);
                view.reset(); check(view.position() == position);
            }
        }
        // No stereo cancellation: aggregate channel energy, not summed wave amplitudes.
        for (int format : new int[]{1, 3}) {
            PcmDynamics mono = active(), stereo = active();
            ByteBuffer m = samples(format, 1, 4096, 48000, 500, false), s = samples(format, 2, 4096, 48000, 500, true);
            mono.capture(m, m.remaining(), format, 1, 48000); stereo.capture(s, s.remaining(), format, 2, 48000);
            eq(mono.tick(), stereo.tick()); for (int i = 0; i < 3; i++) eq(mono.bands()[i], stereo.bands()[i]);
        }
        double[] bass = tone(60), mid = tone(1000), treble = tone(12000);
        check(bass[0] > bass[1] && bass[0] > bass[2]); check(mid[1] > mid[0] && mid[1] > mid[2]);
        check(treble[2] > treble[0] && treble[2] > treble[1]);
        // Reset is exact, and invalid sample rates use 48000 without special timing paths.
        for (int rate : new int[]{Integer.MIN_VALUE, -1, 0, 7999, 384001, Integer.MAX_VALUE}) {
            PcmDynamics ref = active(), got = active(); ref.capture(full, 16, 1, 1, 48000); got.capture(full, 16, 1, 1, rate);
            eq(ref.tick(), got.tick()); for (int i = 0; i < 3; i++) eq(ref.bands()[i], got.bands()[i]);
        }
        PcmDynamics f = active(), int32 = active();
        float[] floats = {Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, 3f, -3f, .5f, -.5f, 0f};
        int[] ints = {0, 0, 0, Integer.MAX_VALUE, Integer.MIN_VALUE, 1073741824, -1073741824, 0};
        ByteBuffer fb = ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN), ib = ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN);
        for (float value : floats) fb.putFloat(value); for (int value : ints) ib.putInt(value); fb.flip(); ib.flip();
        f.capture(fb, 32, PcmDynamics.FORMAT_FLOAT32, 2, 48000); int32.capture(ib, 32, 3, 2, 48000);
        eq(f.tick(), int32.tick()); for (double value : f.bands()) check(Double.isFinite(value) && value >= 0 && value <= 1);
        PcmDynamics bad = active(); ByteBuffer nan = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(Float.NaN); nan.flip();
        bad.capture(nan, 4, 4, 1, 48000); eq(0, bad.tick());
        // 0x3f800000 is float 1.0, but Core format 3 must read it as integer .49609375.
        PcmDynamics core32 = active(), equivalent16 = active();
        ByteBuffer integerBits = ByteBuffer.allocate(128).order(ByteOrder.LITTLE_ENDIAN);
        ByteBuffer integer16 = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN);
        while (integerBits.hasRemaining()) integerBits.putInt(0x3f800000);
        while (integer16.hasRemaining()) integer16.putShort((short) 16256);
        integerBits.flip(); integer16.flip();
        core32.capture(integerBits, 128, 3, 1, 48000); equivalent16.capture(integer16, 64, 1, 1, 48000);
        eq(equivalent16.tick(), core32.tick());
        for (int band = 0; band < 3; band++) eq(equivalent16.bands()[band], core32.bands()[band]);
        // Nonfinite extension inputs cannot poison persistent filter state or future ticks.
        bad.capture(full, 16, 1, 1, 48000); check(bad.tick() > 0);
        PcmDynamics sustained = active(); double initialPulse = 0, settled = 0;
        for (int n = 0; n < 100; n++) {
            sustained.capture(full, 16, 1, 1, 48000); settled = sustained.tick();
            if (n == 0) initialPulse = settled;
        }
        check(initialPulse > .9); eq(0, settled);
        // An impulse is transient and decay eventually reaches exact display zero.
        PcmDynamics impulse = active(); ByteBuffer impulseBuffer = ByteBuffer.allocate(2048).order(ByteOrder.LITTLE_ENDIAN);
        impulseBuffer.putShort(0, Short.MAX_VALUE); impulse.capture(impulseBuffer, 2048, 1, 1, 48000); check(impulse.tick() > 0);
        for (int i = 0; i < 60; i++) impulse.tick(); eq(0, impulse.tick()); for (double band : impulse.bands()) eq(0, band);
        for (java.lang.reflect.Method method : PcmDynamics.class.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers()) && !Modifier.isStatic(method.getModifiers())) check(Modifier.isSynchronized(method.getModifiers()));
        }
        // Capture/tick synchronize shared filter state. No frame scheduler is installed.
        final PcmDynamics concurrent = active(); final Throwable[] failed = new Throwable[1];
        Thread worker = new Thread(() -> {
            try { for (int i = 0; i < 500; i++) concurrent.capture(full, 16, 1, 1, 48000); }
            catch (Throwable e) { failed[0] = e; }
        });
        worker.start(); for (int i = 0; i < 500; i++) { double value = concurrent.tick(); check(value >= 0 && value <= 1); }
        worker.join(); check(failed[0] == null);
        System.out.println("PcmDynamicsTest: " + checks + " checks passed");
    }
    private static String hex(ByteBuffer value) {
        StringBuilder result = new StringBuilder();
        for (int i = value.position(); i < value.limit(); i++) result.append(String.format(java.util.Locale.ROOT, "%02x", value.get(i) & 255));
        return result.toString();
    }
    private static void appendTick(StringBuilder events, PcmDynamics d) {
        double pulse = d.tick();
        events.append(",{\"op\":\"tick\",\"pulse\":").append(pulse).append(",\"bands\":").append(Arrays.toString(d.bands())).append('}');
    }
    private static void differential(String path) throws IOException {
        Random random = new Random(0xD1A091C5L);
        try (BufferedWriter output = Files.newBufferedWriter(Paths.get(path), StandardCharsets.UTF_8)) {
            for (int scenario = 0; scenario < 432; scenario++) {
                PcmDynamics d = new PcmDynamics();
                ByteBuffer disabled = ByteBuffer.wrap(new byte[]{-1, 127, -1, 127});
                d.capture(disabled, 4, 1, 1, 48000);
                StringBuilder events = new StringBuilder("[{\"op\":\"capture\",\"hex\":\"ff7fff7f\",\"bytes\":4,\"format\":1,\"channels\":1,\"rate\":48000}");
                appendTick(events, d);
                d.subscribe(1, true); events.append(",{\"op\":\"subscribe\",\"id\":1,\"active\":true}");
                for (int step = 0; step < 18; step++) {
                    if (step == 5 || step == 11 || step == 12) {
                        int id = step == 5 ? 2 : 1; boolean on = step != 11;
                        d.subscribe(id, on); events.append(",{\"op\":\"subscribe\",\"id\":").append(id).append(",\"active\":").append(on).append('}');
                    }
                    if (step == 8) { d.reset(); events.append(",{\"op\":\"reset\"}"); }
                    int format = (scenario + step) % 2 == 0 ? 1 : 3;
                    int channels = 1 + (scenario / 2 + step) % 8;
                    int frames = 1 + random.nextInt(90), width = format == 1 ? 2 : 4;
                    byte[] bytes = new byte[frames * channels * width + step % 7]; random.nextBytes(bytes);
                    ByteBuffer b = ByteBuffer.allocateDirect(bytes.length + 9); b.position(5); b.put(bytes); b.limit(b.position()); b.position(5);
                    int count = step % 6 == 0 ? 0 : step % 6 == 1 ? bytes.length - 1 : step % 6 == 2 ? Integer.MAX_VALUE : random.nextInt(bytes.length + 1);
                    int[] rates = {0, 7999, 8000, 11025, 22050, 44100, 48000, 96000, 192000, 384000, 384001, -1};
                    int rate = rates[(scenario + step) % rates.length];
                    d.capture(b.asReadOnlyBuffer(), count, format, channels, rate);
                    events.append(",{\"op\":\"capture\",\"hex\":\"").append(hex(b)).append("\",\"bytes\":").append(count)
                        .append(",\"format\":").append(format).append(",\"channels\":").append(channels).append(",\"rate\":").append(rate).append('}');
                    if (step % 3 != 1) appendTick(events, d);
                }
                d.subscribe(1, false); d.subscribe(2, false);
                events.append(",{\"op\":\"subscribe\",\"id\":1,\"active\":false},{\"op\":\"subscribe\",\"id\":2,\"active\":false}");
                d.capture(disabled, 4, 1, 1, 48000);
                events.append(",{\"op\":\"capture\",\"hex\":\"ff7fff7f\",\"bytes\":4,\"format\":1,\"channels\":1,\"rate\":48000}");
                appendTick(events, d); for (int n = 0; n < 3; n++) appendTick(events, d);
                output.write(events.append(']').toString()); output.newLine();
            }
        }
    }
    public static void main(String[] args) throws Exception {
        rules(); if (args.length == 1) differential(args[0]);
    }
}

package zone.yby.edgemusic;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashSet;
import java.util.Set;

/** Core playback/Dynamics.ets arithmetic; caller drives tick every 50ms, no timer or decoder. */
public final class PcmDynamics {
    public static final int FORMAT_PCM16 = 1;
    /** Core format 3 is signed PCM32, NOT Android ENCODING_PCM_FLOAT. */
    public static final int FORMAT_PCM32 = 3;
    /** Android adapter extension, not a Core format: little-endian IEEE float samples. */
    public static final int FORMAT_FLOAT32 = 4;
    private final double[] levels = new double[3], peaks = new double[3];
    private final double[] low = new double[8], upper = new double[8];
    private final Set<Integer> owners = new HashSet<>();
    private double peak, envelope, baseline;

    public synchronized void subscribe(int id, boolean active) {
        if (active) owners.add(id); else owners.remove(id);
        if (owners.isEmpty()) reset();
    }

    public synchronized boolean enabled() { return !owners.isEmpty(); }

    /** Reset signal state without changing subscriptions, matching Core. */
    public synchronized void reset() {
        peak = 0; envelope = 0; baseline = 0;
        java.util.Arrays.fill(low, 0); java.util.Arrays.fill(upper, 0);
        java.util.Arrays.fill(peaks, 0); java.util.Arrays.fill(levels, 0);
    }

    /**
     * Reads complete interleaved frames starting at the supplied view's position.
     * Leaves the caller's position, mark, limit, and byte order untouched; direct,
     * sliced, and read-only views work identically. Partial frames are discarded.
     * Float extension maps nonfinite values to silence and clamps finite values
     * to [-1,1]; this is deliberately separate from the exact Core integer path.
     */
    public synchronized void capture(ByteBuffer buffer, int bytes, int format, int channels, int rate) {
        if (owners.isEmpty() || buffer == null || bytes <= 0 || channels < 1 || channels > 8
                || format != FORMAT_PCM16 && format != FORMAT_PCM32 && format != FORMAT_FLOAT32) return;
        int width = format == FORMAT_PCM16 ? 2 : 4;
        int frames = Math.min(bytes, buffer.remaining()) / (channels * width);
        if (frames == 0) return;
        ByteBuffer data = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN);
        int base = data.position();
        double hz = rate >= 8000 && rate <= 384000 ? rate : 48000;
        double a = 1 - Math.exp(-2 * Math.PI * 220 / hz);
        double b = 1 - Math.exp(-2 * Math.PI * 3000 / hz);
        double bass = 0, mids = 0, highs = 0, power = 0, count = 0;
        for (int i = 0; i < frames; i++) {
            for (int c = 0; c < channels; c++) {
                int offset = base + (i * channels + c) * width;
                double value;
                if (format == FORMAT_PCM16) value = data.getShort(offset) / 32768d;
                else if (format == FORMAT_PCM32) value = data.getInt(offset) / 2147483648d;
                else {
                    value = data.getFloat(offset);
                    value = Double.isFinite(value) ? Math.max(-1, Math.min(1, value)) : 0;
                }
                low[c] += (value - low[c]) * a;
                upper[c] += (value - upper[c]) * b;
                double mid = upper[c] - low[c], high = value - upper[c];
                bass += low[c] * low[c]; mids += mid * mid; highs += high * high;
                power += value * value; count++;
            }
        }
        peaks[0] = Math.max(peaks[0], Math.sqrt(bass / count));
        peaks[1] = Math.max(peaks[1], Math.sqrt(mids / count));
        peaks[2] = Math.max(peaks[2], Math.sqrt(highs / count));
        peak = Math.max(peak, Math.sqrt(power / count));
    }

    /** Called by a visible subscriber every 50ms. No playback or wall-clock inference. */
    public synchronized double tick() {
        for (int i = 0; i < 3; i++) {
            double level = Math.min(1, Math.max(levels[i] * .68, Math.sqrt(peaks[i] * 2)));
            levels[i] = level < .01 ? 0 : level; peaks[i] = 0;
        }
        double level = peak; peak = 0;
        double pulse = Math.max(0, level - baseline - .008) / (.16 + baseline);
        baseline += (level - baseline) * .12;
        envelope = Math.min(1, Math.max(envelope * .72, pulse));
        return envelope < .01 ? 0 : envelope;
    }

    /** Defensive snapshot: UI changes cannot mutate capture/tick state. */
    public synchronized double[] bands() { return levels.clone(); }
}

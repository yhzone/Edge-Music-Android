package zone.yby.edgemusic;

/**
 * Played-frame clock for an AudioTrack playback head, without wall-clock extrapolation.
 * The track must start at frame zero; every seek, flush or new track requires reset.
 * Call sample more often than half a 32-bit playback-head period. Samples cannot
 * distinguish a plausible forward device reset from real progress: the owner must
 * reset explicitly, not ask this clock to infer a track lifecycle from raw counters.
 */
public final class PcmClock {
    private static final long MASK = 0xffffffffL;
    private static final long MAX_FORWARD = 0x7fffffffL;
    private int rate = 48000;
    private long baseMs;
    private long written;
    private long played;
    private long lastRaw;

    /** Invalid rates leave all state intact; negative seek positions clamp to zero. */
    public synchronized void reset(int sampleRate, long seekBaseMs) {
        if (sampleRate < 8000 || sampleRate > 384000) throw new IllegalArgumentException("pcm_rate");
        rate = sampleRate;
        baseMs = Math.max(0, seekBaseMs);
        written = 0;
        played = 0;
        lastRaw = 0;
    }

    /** Count only complete frames successfully written, never bytes merely offered. */
    public synchronized void written(long frames) {
        if (frames < 0 || frames > Long.MAX_VALUE - written) throw new IllegalArgumentException("pcm_frames");
        written += frames;
    }

    public synchronized long writtenFrames() { return written; }

    public synchronized long playedFrames() { return played; }

    /** Seek base plus floor(played*1000/rate), with no intermediate multiplication overflow. */
    public synchronized long positionMs() {
        long whole = played / rate;
        long fraction = (played % rate) * 1000 / rate;
        if (whole > Long.MAX_VALUE / 1000) return Long.MAX_VALUE;
        long milliseconds = whole * 1000;
        if (fraction > Long.MAX_VALUE - milliseconds) return Long.MAX_VALUE;
        milliseconds += fraction;
        return baseMs > Long.MAX_VALUE - milliseconds ? Long.MAX_VALUE : baseMs + milliseconds;
    }

    /**
     * Expand a signed Java int as an unsigned modulo-2^32 counter. Backward,
     * ambiguous half-period, and beyond-written samples are ignored, including
     * their raw anchor. A later valid reading can therefore recover normally.
     * This is not an EOS signal; its owner must separately know decoder EOS.
     */
    public synchronized long sample(int rawHead32) {
        long raw = rawHead32 & MASK;
        long delta = (raw - lastRaw) & MASK;
        if (delta <= MAX_FORWARD && delta <= written - played) {
            played += delta;
            lastRaw = raw;
        }
        return positionMs();
    }

    /** True for 0/0 too. Only combine this with actual decoder EOS in the output owner. */
    public synchronized boolean drained() { return played >= written; }
}

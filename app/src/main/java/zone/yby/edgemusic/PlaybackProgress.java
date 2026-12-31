package zone.yby.edgemusic;

/** Converts renderer position samples to conservative audible time, never seek distance. */
public final class PlaybackProgress {
    private long position = -1;
    private long sampledAt = -1;
    private boolean advancing;

    public void reset() {
        position = -1;
        sampledAt = -1;
        advancing = false;
    }

    public void anchor(long positionMs, long monotonicMs, boolean playing) {
        position = positionMs;
        sampledAt = monotonicMs;
        advancing = playing;
    }

    public long sample(long positionMs, long monotonicMs, boolean playing) {
        long delta = 0;
        if (position >= 0 && sampledAt >= 0 && advancing && playing) {
            long wall = monotonicMs - sampledAt;
            long moved = positionMs - position;
            // Discontinuities are seeks or a new renderer. Buffering contributes zero.
            if (wall > 0 && moved > 0 && moved <= wall + 1500) delta = Math.min(wall, moved);
        }
        anchor(positionMs, monotonicMs, playing);
        return delta;
    }
}

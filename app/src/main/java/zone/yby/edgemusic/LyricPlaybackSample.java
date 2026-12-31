package zone.yby.edgemusic;

/** Transport.ended publishes the exact duration; an explicit subsequent seek is not an ended sample. */
public final class LyricPlaybackSample {
    private LyricPlaybackSample() { }
    public static long position(long rendererPosition, long duration, String phase) {
        return "ended".equals(phase) && duration > 0 ? duration : Math.max(0, rendererPosition);
    }
}

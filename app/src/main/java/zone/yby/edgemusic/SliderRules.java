package zone.yby.edgemusic;

/** SparkUI 1.3.0 SSlider, horizontal single thumb. Coordinates are in dp (ArkUI vp).
 * Playback uses milliseconds; settings encode their min and step as integer SeekBar ticks.
 * MIT, see assets/licenses/SparkUI.txt. */
final class SliderRules {
    static final int THUMB = 16, TRACK = 6, TOUCH_EXTRA = 10;

    private SliderRules() { }

    private static double clamp(double ratio) {
        return Math.max(0, Math.min(1, ratio));
    }

    static double ratio(int value, int max) {
        return max > 0 ? clamp((double) value / max) : 0;
    }

    // Fill ends at the thumb's centre, not at a percentage of the full track width.
    static double center(double ratio, double width) {
        return THUMB / 2.0 + clamp(ratio) * Math.max(0, width - THUMB);
    }

    static int valueAt(double x, double width, int max) {
        double fraction = clamp((x - THUMB / 2.0) / Math.max(1, width - THUMB));
        return (int) Math.round(fraction * Math.max(0, max));
    }

    static boolean horizontalPan(double dx, double dy) {
        return Math.abs(dx) >= 2 && Math.abs(dx) >= Math.abs(dy);
    }

    static int nudge(int value, int max, int direction) {
        return (int) Math.max(0, Math.min((long) max, (long) value + direction));
    }
}

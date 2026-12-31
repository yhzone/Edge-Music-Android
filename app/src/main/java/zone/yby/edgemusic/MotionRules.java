package zone.yby.edgemusic;

import java.util.Random;

/** SparkUI 1.3.0 SparkTheme, TransitionSpec and BurstMotion. MIT, see assets/licenses/SparkUI.txt. */
final class MotionRules {
    static final int FAST = 150, NORMAL = 200, SLOW = 300, AXIS_DP = 30, BURST_MS = 760;
    static final float SPLIT = .30f;
    static final float X1 = .2f, Y1 = 0, X2 = 0, Y2 = 1;
    private MotionRules() { }

    // Transform runs for the whole duration, opacity gets its own easing within each interval.
    static float segment(float time, boolean enter) {
        return Math.min(1f, Math.max(0f, enter ? (time - SPLIT) / (1 - SPLIT) : time / SPLIT));
    }

    /** MusicPage uses spin=0 and particleSize=1; positions are relative to the burst radius. */
    static final class Dot {
        final double angle, start, end, delay, life, radius, phase;
        double x, y, size, alpha;
        Dot(Random r) {
            angle = r.nextDouble() * Math.PI * 2;
            start = .26 + r.nextDouble() * .26;
            end = .75 + r.nextDouble() * .29;
            delay = r.nextDouble() * .17;
            life = .45 + r.nextDouble() * .38;
            r.nextDouble(); // Spark's drift sample (unused with spin=0).
            radius = .009 + Math.pow(r.nextDouble(), 2) * .017;
            phase = r.nextDouble() * 2 * Math.PI;
        }
        boolean at(double time) {
            double t = (time - delay) / life;
            if (t <= 0 || t >= 1 || time >= 1) return false;
            double distance = start + (end - start) * (1 - Math.pow(1 - t, 2.2));
            x = Math.cos(angle) * distance; y = Math.sin(angle) * distance;
            alpha = Math.min(1, t / .11) * Math.min(1, (1 - t) / .42) * (.73 + .24 * Math.sin(phase + t * 11));
            size = radius * (1 - .32 * t);
            return true;
        }
    }
}

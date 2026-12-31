package zone.yby.edgemusic;

/** Absolute-time analytic spring used by LyricsPanel; no frame integration or Android clock. */
public final class LyricFollow {
    public static final double DEFAULT_MASS = .3, DEFAULT_STIFFNESS = 200, DEFAULT_DAMPING = 15;
    public static final long MAX_DURATION_MS = 8000;
    private double mass = DEFAULT_MASS, stiffness = DEFAULT_STIFFNESS, damping = DEFAULT_DAMPING;
    private double origin, target, initialVelocity, position, velocity;
    private long started;
    private boolean running, browsing;

    public LyricFollow() { }
    public LyricFollow(double mass, double stiffness, double damping) { configure(mass, stiffness, damping); }

    public void configure(double mass, double stiffness, double damping) {
        this.mass = valid(mass, .0001, 1000) ? mass : DEFAULT_MASS;
        this.stiffness = valid(stiffness, .0001, 1000000) ? stiffness : DEFAULT_STIFFNESS;
        this.damping = valid(damping, 0, 1000000) ? damping : DEFAULT_DAMPING;
        reset(position);
    }

    public void reset(double value) {
        position = finiteCoordinate(value); origin = position; target = position;
        initialVelocity = 0; velocity = 0; running = false;
    }

    /** Retarget at the supplied monotonic time, preserving position and velocity. */
    public void target(double value, long nowMillis, boolean jump) {
        sample(nowMillis);
        if (browsing) return;
        double wanted = finiteCoordinate(value);
        if (jump) { reset(wanted); return; }
        origin = position; initialVelocity = velocity; target = wanted; started = nowMillis;
        running = origin != target || initialVelocity != 0;
    }

    /** Idempotent at a timestamp: evaluating at 60Hz or 120Hz gives the same trajectory. */
    public double sample(long nowMillis) {
        if (!running || browsing) return position;
        double elapsedMillis = (double) nowMillis - (double) started;
        if (!(elapsedMillis > 0)) return position;
        if (elapsedMillis >= MAX_DURATION_MS) { reset(target); return position; }
        double t = elapsedMillis / 1000;
        double a = damping / (2 * mass), w2 = stiffness / mass;
        double discriminant = a * a - w2;
        double y0 = origin - target, v0 = initialVelocity;
        double y, v;
        if (Math.abs(discriminant) <= Math.max(1, w2) * 1e-10) {
            double b = v0 + a * y0, e = Math.exp(-a * t);
            y = (y0 + b * t) * e;
            v = (b - a * (y0 + b * t)) * e;
        } else if (discriminant < 0) {
            double w = Math.sqrt(-discriminant), b = (v0 + a * y0) / w;
            double cos = Math.cos(w * t), sin = Math.sin(w * t), e = Math.exp(-a * t);
            y = e * (y0 * cos + b * sin);
            v = e * ((b * w - a * y0) * cos + (-y0 * w - a * b) * sin);
        } else {
            double root = Math.sqrt(discriminant);
            // Stable slow root avoids subtracting two almost equal values at high damping.
            double r1 = -w2 / (a + root), r2 = -a - root;
            double c1 = (v0 - r2 * y0) / (r1 - r2), c2 = y0 - c1;
            double e1 = Math.exp(r1 * t), e2 = Math.exp(r2 * t);
            y = c1 * e1 + c2 * e2; v = c1 * r1 * e1 + c2 * r2 * e2;
        }
        position = target + y; velocity = v;
        if (!Double.isFinite(position) || !Double.isFinite(velocity)) reset(target);
        return position;
    }

    public double position() { return position; }
    public double velocity() { return velocity; }
    public boolean running() { return running && !browsing; }
    public boolean browsing() { return browsing; }
    public void setBrowsing(boolean value) {
        browsing = value;
        if (value) reset(position);
    }
    public static double centeredTarget(double currentOffset, double rowY, double rowHeight, double viewport) {
        if (!Double.isFinite(currentOffset) || !Double.isFinite(rowY) || !Double.isFinite(rowHeight)
                || !Double.isFinite(viewport) || rowHeight <= 0 || viewport <= 0) return Math.max(0, finiteCoordinate(currentOffset));
        return Math.max(0, finiteCoordinate(currentOffset + rowY + (rowHeight - viewport) / 2));
    }
    private static boolean valid(double n, double min, double max) { return Double.isFinite(n) && n >= min && n <= max; }
    private static double finiteCoordinate(double n) { return Double.isFinite(n) ? Math.max(-1e9, Math.min(1e9, n)) : 0; }
}

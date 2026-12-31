import zone.yby.edgemusic.LyricFollow;

/** Synthetic positions only; no lyrics, catalog, Android or real-time sleeping. */
public final class LyricFollowTest {
    private static int checks;
    private static void check(boolean value) { checks++; if (!value) throw new AssertionError("check " + checks); }
    private static void near(double expected, double actual, double tolerance) {
        checks++; if (!Double.isFinite(actual) || Math.abs(expected - actual) > tolerance)
            throw new AssertionError("check " + checks + ": " + expected + " vs " + actual);
    }
    public static void main(String[] args) {
        for (double damping : new double[] {0, 8, 15, 2 * Math.sqrt(.3 * 200), 30, 100, 1e6}) {
            LyricFollow sixty = new LyricFollow(.3, 200, damping), oneTwenty = new LyricFollow(.3, 200, damping);
            sixty.reset(40); oneTwenty.reset(40); sixty.target(580, 1000, false); oneTwenty.target(580, 1000, false);
            for (long t = 1000; t < 4000; t += 16) {
                sixty.sample(t);
                oneTwenty.sample(t - 8); oneTwenty.sample(t);
                near(sixty.position(), oneTwenty.position(), 1e-10);
                near(sixty.velocity(), oneTwenty.velocity(), 1e-9);
                check(Math.abs(sixty.position()) < 1e5);
            }
            near(580, sixty.sample(1000 + LyricFollow.MAX_DURATION_MS), 0);
            check(!sixty.running());
            near(580, sixty.sample(Long.MAX_VALUE), 0);
        }
        LyricFollow spring = new LyricFollow(); spring.target(100, 10, false);
        near(0, spring.sample(10), 0); near(0, spring.sample(-100), 0);
        double at100 = spring.sample(110), velocity100 = spring.velocity();
        spring.target(500, 110, false);
        near(at100, spring.position(), 1e-12); near(velocity100, spring.velocity(), 1e-12);
        check(spring.sample(210) > at100);
        spring.setBrowsing(true); double stopped = spring.position();
        check(spring.browsing() && !spring.running());
        spring.target(900, 500, false); near(stopped, spring.sample(1000), 0);
        spring.setBrowsing(false); spring.target(900, 1000, true);
        near(900, spring.position(), 0); check(!spring.running());
        spring.target(Double.NaN, 1000, true); near(0, spring.position(), 0);
        spring.reset(Double.POSITIVE_INFINITY); near(0, spring.position(), 0);
        spring.configure(Double.NaN, -1, Double.POSITIVE_INFINITY); spring.target(100, 0, false);
        check(Double.isFinite(spring.sample(500))); near(100, spring.sample(8000), 0);
        near(300, LyricFollow.centeredTarget(200, 250, 100, 400), 0);
        near(0, LyricFollow.centeredTarget(0, 0, 40, 400), 0);
        near(30, LyricFollow.centeredTarget(30, Double.NaN, 40, 400), 0);
        // Closed-form references exercise each branch beyond merely checking finite output.
        LyricFollow undamped = new LyricFollow(1, 1, 0);
        undamped.target(100, 0, false);
        near(100 * (1 - Math.cos(1)), undamped.sample(1000), 1e-10);
        near(100 * Math.sin(1), undamped.velocity(), 1e-10);
        LyricFollow critical = new LyricFollow(1, 1, 2);
        critical.target(100, 0, false);
        near(100 * (1 - 2 / Math.E), critical.sample(1000), 1e-10);
        near(100 / Math.E, critical.velocity(), 1e-10);
        LyricFollow overdamped = new LyricFollow(1, 2, 3);
        overdamped.target(100, 0, false);
        near(100 - 200 * Math.exp(-1) + 100 * Math.exp(-2), overdamped.sample(1000), 1e-10);
        near(200 * Math.exp(-1) - 200 * Math.exp(-2), overdamped.velocity(), 1e-10);
        double stable = overdamped.sample(1234);
        near(stable, overdamped.sample(1234), 0);
        check(overdamped.running());
        for (int i = 0; i < 100; i++) {
            spring.target(i % 2 == 0 ? 1e9 : -1e9, i * 25L, false);
            check(Double.isFinite(spring.sample(i * 25L + 24)));
        }
        spring.target(123, 3000, false); near(123, spring.sample(Long.MAX_VALUE), 0);
        check(!spring.running());
        System.out.println("LyricFollowTest: " + checks + " checks passed");
    }
}

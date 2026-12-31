package zone.yby.edgemusic;

/** Pure timing / scale / blur rules shared by the player motion and backdrop. */
public final class PlayerEffectRulesTest {
    private static int checks;

    private PlayerEffectRulesTest() { }

    private static void check(boolean ok, String label) {
        checks++;
        if (!ok) throw new AssertionError(label + " (case " + checks + ")");
    }

    private static void near(float expected, float actual, String label) {
        check(Math.abs(expected - actual) < 1e-6f, label + ": expected " + expected + ", got " + actual);
    }

    public static void main(String[] args) {
        sharedAxisEnter();
        pressFeedback();
        backdropGradient();
        backdropLayerTiming();
        blurRadius();
        System.out.println("PlayerEffectRulesTest: " + checks + " checks passed");
    }

    // The incoming page always uses shared-axis enter opacity, even when no snapshot was available.
    private static void sharedAxisEnter() {
        near(0f, PlayerEffectRules.axisEnterAlpha(0f), "axis enter at start");
        near(0f, PlayerEffectRules.axisEnterAlpha(MotionRules.SPLIT), "axis enter at split");
        near(0f, PlayerEffectRules.axisEnterAlpha(.1f), "axis enter before split");
        near(.5f, PlayerEffectRules.axisEnterAlpha(.65f), "axis enter at midpoint");
        near(1f, PlayerEffectRules.axisEnterAlpha(1f), "axis enter at end");
        for (int i = 0; i <= MotionRules.NORMAL; i++) {
            float time = i / (float) MotionRules.NORMAL;
            float actual = PlayerEffectRules.axisEnterAlpha(time);
            near(MotionRules.segment(time, true), actual, "axis enter sample " + i);
            check(actual >= 0f && actual <= 1f, "axis enter range " + i);
        }
        // Regression guard: the old fallback returned raw time, which is non-zero before 0.3.
        check(PlayerEffectRules.axisEnterAlpha(.1f) != .1f, "axis enter must not use raw time");
    }

    private static void pressFeedback() {
        check(PlayerEffectRules.PRESS_MS == 0, "pressed scale duration is instant");
        check(PlayerEffectRules.pressDuration(false) == 0, "press duration normal");
        check(PlayerEffectRules.pressDuration(true) == 0, "press duration reduced");
        near(.94f, PlayerEffectRules.pressScale(true), "square pressed scale");
        near(.97f, PlayerEffectRules.pressScale(false), "other pressed scale");
    }

    private static void backdropGradient() {
        near(1f, PlayerEffectRules.backdropGradientAlpha(true, false), "expanded player gradient");
        near(0f, PlayerEffectRules.backdropGradientAlpha(true, true), "stage hides gradient");
        near(0f, PlayerEffectRules.backdropGradientAlpha(false, false), "collapsed player gradient");
        near(0f, PlayerEffectRules.backdropGradientAlpha(false, true), "collapsed stage gradient");
    }

    private static void backdropLayerTiming() {
        check(PlayerEffectRules.backdropEnterDuration(true, false) == MotionRules.NORMAL, "stage enter");
        check(PlayerEffectRules.backdropEnterDuration(true, true) == MotionRules.NORMAL, "stage enter over player");
        check(PlayerEffectRules.backdropEnterDuration(false, true) == MotionRules.SLOW, "player enter");
        check(PlayerEffectRules.backdropEnterDuration(false, false) == MotionRules.FAST, "collapse enter");
        check(PlayerEffectRules.backdropLeaveDuration(true) == MotionRules.FAST, "stage leave");
        check(PlayerEffectRules.backdropLeaveDuration(false) == MotionRules.SLOW, "player leave");
    }

    private static void blurRadius() {
        check(PlayerEffectRules.blurRadius(0, 256, 720f) == 0, "zero blur");
        check(PlayerEffectRules.blurRadius(72, 0, 720f) == 0, "zero side");
        // The legacy 720 dp baseline is retained for callers that do not pass a display size.
        check(PlayerEffectRules.blurRadius(72, 256, 0f) == 26, "invalid display falls back to 720");
        check(PlayerEffectRules.blurRadius(72, 256, 720f) == Math.max(1, Math.round(72 * 256 / 720f)), "legacy formula");
        int[] sizes = {360, 412, 720, 1160};
        int[] stage256 = {51, 45, 26, 16};
        int[] stage320 = {64, 56, 32, 20};
        int[] art256 = {55, 48, 28, 17};
        for (int i = 0; i < sizes.length; i++) {
            check(PlayerEffectRules.blurRadius(72, 256, sizes[i]) == stage256[i], "stage blur 256 at " + sizes[i]);
            check(PlayerEffectRules.blurRadius(72, 320, sizes[i]) == stage320[i], "stage blur 320 at " + sizes[i]);
            check(PlayerEffectRules.blurRadius(78, 256, sizes[i]) == art256[i], "art blur 256 at " + sizes[i]);
        }
        check(PlayerEffectRules.blurRadius(72, 256, 360) > PlayerEffectRules.blurRadius(72, 256, 720), "smaller display blurs more");
        check(PlayerEffectRules.blurRadius(72, 256, 720) > PlayerEffectRules.blurRadius(72, 256, 1160), "larger display blurs less");
    }
}

package zone.yby.edgemusic;

public final class RhythmRulesTest {
    private static void eq(boolean expected, boolean actual) {
        if (expected != actual) throw new AssertionError("expected " + expected + ", got " + actual);
    }
    private static void close(float expected, float actual) {
        if (Math.abs(expected - actual) > .0001f) throw new AssertionError(expected + " != " + actual);
    }
    public static void main(String[] args) {
        eq(true, RhythmRules.active(true, true, false, true, true, true));
        eq(false, RhythmRules.active(false, true, false, true, true, true));
        eq(false, RhythmRules.active(true, false, false, true, true, true));
        eq(false, RhythmRules.active(true, true, true, true, true, true));
        eq(false, RhythmRules.active(true, true, false, false, true, true));
        eq(false, RhythmRules.active(true, true, false, true, false, true));
        eq(false, RhythmRules.active(true, true, false, true, true, false));
        close(.8f, RhythmRules.level(0, .2f, .5f, .8f));
        close(.5f, RhythmRules.level(1, .2f, .5f, .8f));
        close(.2f, RhythmRules.level(2, .2f, .5f, .8f));
        close(.5f, RhythmRules.level(3, .2f, .5f, .8f));
        close(.8f, RhythmRules.level(4, .2f, .5f, .8f));
        close(3f, RhythmRules.heightDp(0));
        close(20f, RhythmRules.heightDp(1));
        close(20f, RhythmRules.heightDp(3));
        close(.46f, RhythmRules.opacity(0));
        close(1f, RhythmRules.opacity(1));
        close(.46f, RhythmRules.opacity(Float.NaN));
        // Runtime permission rules: a saved switch is ineffective without RECORD_AUDIO,
        // only turning it on asks, and a denied result keeps it off.
        eq(false, RhythmPermission.effective(true, false));
        eq(true, RhythmPermission.effective(true, true));
        eq(false, RhythmPermission.effective(false, true));
        eq(false, RhythmPermission.requestOnToggle(true, false));
        eq(true, RhythmPermission.requestOnToggle(false, false));
        eq(false, RhythmPermission.requestOnToggle(false, true));
        eq(false, RhythmPermission.enableAfterResult(false));
        eq(true, RhythmPermission.enableAfterResult(true));
        if (!RhythmPermission.deniedMessage().contains("权限"))
            throw new AssertionError("denied message must explain the permission");
        if (!RhythmPermission.unsupportedMessage().equals("当前设备不支持音频频段"))
            throw new AssertionError("unsupported device message changed");
        System.out.println("RhythmRulesTest: gate, five-bar mapping, height, opacity and permission rules passed");
    }
}

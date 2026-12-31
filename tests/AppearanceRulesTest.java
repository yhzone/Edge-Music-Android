package zone.yby.edgemusic;

public final class AppearanceRulesTest {
    private static void eq(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError(actual + " != " + expected);
    }
    private static void yes(boolean value) {
        if (!value) throw new AssertionError("expected true");
    }
    public static void main(String[] args) {
        for (String mode : new String[]{"system", "light", "dark"})
            eq(mode, AppearanceRules.mode(mode));
        for (String mode : new String[]{null, "", "auto", "SYSTEM", "unknown"})
            eq("system", AppearanceRules.mode(mode));
        for (String accent : new String[]{"blue", "violet", "rose", "green", "orange", "red", "yellow", "none"})
            eq(accent, AppearanceRules.accent(accent));
        for (String accent : new String[]{null, "", "teal", "BLUE", "unknown"})
            eq("blue", AppearanceRules.accent(accent));
        yes(AppearanceRules.dark("dark", false));
        yes(!AppearanceRules.dark("light", true));
        yes(AppearanceRules.dark("system", true));
        yes(!AppearanceRules.dark("system", false));
        yes(AppearanceRules.dark("auto", true));
        System.out.println("AppearanceRulesTest: mode/accent normalization and dark selection passed");
    }
}

package zone.yby.edgemusic;

/** Core Appearance constructor normalization; never let a stale value select a silent light theme. */
final class AppearanceRules {
    private static final String[] ACCENTS = {"blue", "violet", "rose", "green", "orange", "red", "yellow", "none"};

    private AppearanceRules() { }

    static String mode(String value) {
        return "light".equals(value) || "dark".equals(value) ? value : "system";
    }

    static String accent(String value) {
        for (String name : ACCENTS) if (name.equals(value)) return name;
        return "blue";
    }

    static boolean dark(String mode, boolean systemNight) {
        String normalized = mode(mode);
        return "dark".equals(normalized) || ("system".equals(normalized) && systemNight);
    }
}

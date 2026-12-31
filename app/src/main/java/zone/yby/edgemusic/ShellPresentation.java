package zone.yby.edgemusic;

/**
 * Immutable, platform-free presentation derived from the existing shell state.
 * This organizes Index/MusicPage visibility rules, not a full navigation state machine:
 * callers still own navigation history, panel dismissal, track changes and hover posture.
 */
public final class ShellPresentation {
    public final String route;
    public final String pane;
    public final boolean settings;
    public final boolean isImmersive;
    public final boolean settingsWide;
    public final boolean musicWide;
    public final boolean playerExpanded;
    public final boolean sidePlayer;
    public final boolean miniPlayer;
    public final boolean tabs;
    public final boolean mainHeader;

    private ShellPresentation(double width, double height, String normalizedRoute,
            boolean requestedExpanded, boolean queueOpen, boolean hasTrack) {
        route = normalizedRoute;
        settings = "settings".equals(route) || "services".equals(route)
                || "settings-detail".equals(route);
        isImmersive = "stage".equals(route) || "clock".equals(route);
        settingsWide = settings && LayoutRules.rootWide(width);
        musicWide = !settings && !isImmersive && LayoutRules.musicWide(width, height);
        playerExpanded = hasTrack && !settings && !isImmersive
                && LayoutRules.expanded(width, height, requestedExpanded, false);

        if (settings || isImmersive) {
            pane = route;
        } else if ("lyrics".equals(route)) {
            pane = "lyrics";
        } else if (queueOpen) {
            pane = "queue";
        } else if (playerExpanded) {
            pane = "player";
        } else {
            pane = route;
        }

        sidePlayer = musicWide && hasTrack;
        miniPlayer = hasTrack && !musicWide && !settings && !isImmersive
                && !"player".equals(pane) && !"lyrics".equals(pane);
        tabs = !settings && !isImmersive
                && ("home".equals(pane) || "search".equals(pane) || "mine".equals(pane));
        // These pages own their title/back row, as MusicPage.regular does.
        mainHeader = !isImmersive && !"queue".equals(pane) && !"lyrics".equals(pane)
                && !"library-detail".equals(pane) && !"local-detail".equals(pane)
                && !"offline".equals(pane) && !"history".equals(pane);
    }

    /** Dimensions are safe-area logical pixels, as required by LayoutRules. */
    public static ShellPresentation derive(double width, double height, String route,
            String origin, boolean requestedExpanded, boolean queueOpen, boolean hasTrack) {
        String normalized = route == null || route.isEmpty() ? "home" : route;
        if ("player".equals(normalized)) {
            normalized = playerOrigin(origin);
        }
        return new ShellPresentation(width, height, normalized,
                requestedExpanded, queueOpen, hasTrack);
    }

    private static String playerOrigin(String origin) {
        if (origin == null || origin.isEmpty() || "player".equals(origin)
                || "lyrics".equals(origin) || "queue".equals(origin)
                || "stage".equals(origin) || "clock".equals(origin)) {
            return "home";
        }
        return origin;
    }
}

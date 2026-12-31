package zone.yby.edgemusic;

/**
 * Platform-free port of the original ArkTS layout decisions, in logical pixels (dp).
 * Inputs are the safe-area foreground size, not display pixels. Width limits include
 * the corresponding page's padding; playerWidth instead takes the inner pane width.
 */
public final class LayoutRules {
    public static final int MAX_MUSIC_WIDTH = 1160;
    public static final int MAX_SETTINGS_WIDTH = 1100;
    public static final int NAV_MAX_WIDTH = 550;
    public static final int SETTINGS_GAP = 24;
    public static final int ROOT_TOP = 12;
    public static final int ROOT_BOTTOM = 8;
    public static final int DIVIDER_WIDTH = 24;
    public static final double SETTINGS_MENU_RATIO = 0.38;
    public static final double DEFAULT_SPLIT = 0.42;
    public static final double MIN_SPLIT = 0.30;
    public static final double MAX_SPLIT = 0.65;

    private LayoutRules() { }

    /** Index.ets: root/settings breakpoint; not the music side-by-side predicate. */
    public static boolean rootWide(double width) {
        return width >= 720;
    }

    /** Index.ets: even a very short window stays tall when its width is below 600. */
    public static boolean tall(double width, double height) {
        return height >= 520 || width < 600;
    }

    /** Index.ets: hover must additionally disable this mode at the call site. */
    public static boolean musicWide(double width, double height) {
        return rootWide(width) || !tall(width, height);
    }

    /** Index.ets playerExpanded; track existence is managed separately by the UI. */
    public static boolean expanded(double width, double height, boolean requested,
            boolean hover) {
        return hover || (requested && !rootWide(width) && tall(width, height));
    }

    public static int horizontalInset(boolean musicWide) {
        return musicWide ? 28 : 20;
    }

    /** Capped outer music page width; no inset subtraction. */
    public static double musicWidth(double width) {
        return Math.max(0, Math.min(MAX_MUSIC_WIDTH, width));
    }

    /** Capped outer settings page width; no inset subtraction. */
    public static double settingsWidth(double width) {
        return Math.max(0, Math.min(MAX_SETTINGS_WIDTH, width));
    }

    /** Takes the available content width, after the page's horizontal padding. */
    public static double navWidth(double width) {
        return Math.max(0, Math.min(NAV_MAX_WIDTH, width));
    }

    /**
     * PlayerStyle.ets restore behavior: invalid stored values reset, not saturate.
     * This is intentionally different from dragRatio's edge clamping.
     */
    public static double clampSplit(double split) {
        return split >= MIN_SPLIT && split <= MAX_SPLIT ? split : DEFAULT_SPLIT;
    }

    /** Exact StageLayout.ets playerWidth; do not pre-clamp split here. */
    public static double playerWidth(double paneWidth, double split) {
        double room = Math.max(0, paneWidth - DIVIDER_WIDTH);
        double min = Math.min(308, room * 0.5);
        double max = Math.max(min, room - 320);
        // Math.floor preserves ArkTS NaN/infinity behavior, unlike Java Math.round.
        return Math.floor(Math.min(max, Math.max(min, room * split)) + 0.5);
    }

    /**
     * Exact StageLayout.ets dragRatio. Start is the initial player width, not split.
     * For playerLeft, the MusicPage caller negates the gesture's horizontal delta.
     */
    public static double dragRatio(double width, double start, double delta) {
        if (width <= DIVIDER_WIDTH) {
            return DEFAULT_SPLIT;
        }
        double ratio = (start - delta) / (width - DIVIDER_WIDTH);
        return Math.max(MIN_SPLIT,
                Math.min(MAX_SPLIT, playerWidth(width, ratio) / (width - DIVIDER_WIDTH)));
    }

    /**
     * Exact StageLayout.ets gesture classification, including horizontal priority.
     * Lyrics/queue restrictions are MusicPage's caller policy, not this classifier.
     */
    public static String coverAction(double x, double y, boolean wide, boolean expanded) {
        if (Math.abs(x) >= 55 && Math.abs(x) > Math.abs(y) * 1.25) {
            return x < 0 ? "next" : "previous";
        }
        if (wide || Math.abs(y) < 64 || Math.abs(y) <= Math.abs(x) * 1.25) {
            return "";
        }
        if (expanded && y > 0) {
            return "collapse";
        }
        if (!expanded && y < 0) {
            return "expand";
        }
        return "";
    }
}

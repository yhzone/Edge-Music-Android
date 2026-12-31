import zone.yby.edgemusic.LayoutRules;

/** Offline, synthetic geometry only: no Android runtime, files, network or audio. */
public final class LayoutRulesTest {
    private static int checks;

    private LayoutRulesTest() { }

    private static void eq(String label, boolean expected, boolean actual) {
        checks++;
        if (expected != actual) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }

    private static void eq(String label, double expected, double actual) {
        checks++;
        if (Double.compare(expected, actual) != 0 && !(Math.abs(expected - actual) < 1e-12)) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }

    private static void eq(String label, String expected, String actual) {
        checks++;
        if (!expected.equals(actual)) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }

    private static void breakpoints() {
        double[] widths = {599, 600, 719, 720};
        double[] heights = {519, 520};
        boolean[][] expectedTall = {{true, true}, {false, true}, {false, true}, {false, true}};
        boolean[][] expectedMusicWide = {{false, false}, {true, false}, {true, false}, {true, true}};
        for (int w = 0; w < widths.length; w++) {
            eq("root wide " + widths[w], w == 3, LayoutRules.rootWide(widths[w]));
            for (int h = 0; h < heights.length; h++) {
                String label = widths[w] + "x" + heights[h];
                eq("tall " + label, expectedTall[w][h], LayoutRules.tall(widths[w], heights[h]));
                eq("music wide " + label, expectedMusicWide[w][h],
                        LayoutRules.musicWide(widths[w], heights[h]));
                eq("requested expansion " + label, w != 3 && expectedTall[w][h],
                        LayoutRules.expanded(widths[w], heights[h], true, false));
                eq("unrequested expansion " + label, false,
                        LayoutRules.expanded(widths[w], heights[h], false, false));
                eq("hover expansion " + label, true,
                        LayoutRules.expanded(widths[w], heights[h], false, true));
                eq("hover requested expansion " + label, true,
                        LayoutRules.expanded(widths[w], heights[h], true, true));
            }
        }
        eq("fraction below width 600", true, LayoutRules.tall(599.999, 519.999));
        eq("fraction below height 520", false, LayoutRules.tall(600, 519.999));
        eq("fraction below width 720", false, LayoutRules.rootWide(719.999));
        eq("zero root", false, LayoutRules.rootWide(0));
        eq("zero tall", true, LayoutRules.tall(0, 0));
        eq("zero expansion is still predicate only", true, LayoutRules.expanded(0, 0, true, false));
        eq("tiny music", false, LayoutRules.musicWide(0.001, 0.001));
        eq("wide short music", true, LayoutRules.musicWide(100000, 0));
        eq("wide requested collapsed", false, LayoutRules.expanded(100000, 0, true, false));
        eq("negative inputs retain source predicate", true, LayoutRules.tall(-1, -1));
    }

    private static void dimensions() {
        eq("music max constant", 1160, LayoutRules.MAX_MUSIC_WIDTH);
        eq("settings max constant", 1100, LayoutRules.MAX_SETTINGS_WIDTH);
        eq("nav max constant", 550, LayoutRules.NAV_MAX_WIDTH);
        eq("menu fraction", 0.38, LayoutRules.SETTINGS_MENU_RATIO);
        eq("settings gap", 24, LayoutRules.SETTINGS_GAP);
        eq("top", 12, LayoutRules.ROOT_TOP);
        eq("bottom", 8, LayoutRules.ROOT_BOTTOM);
        eq("divider", 24, LayoutRules.DIVIDER_WIDTH);
        eq("wide horizontal inset", 28, LayoutRules.horizontalInset(true));
        eq("narrow horizontal inset", 20, LayoutRules.horizontalInset(false));
        eq("music at max", 1160, LayoutRules.musicWidth(1160));
        eq("music below max", 1159.5, LayoutRules.musicWidth(1159.5));
        eq("music huge", 1160, LayoutRules.musicWidth(100000));
        eq("settings huge", 1100, LayoutRules.settingsWidth(100000));
        eq("settings below max", 1099.5, LayoutRules.settingsWidth(1099.5));
        eq("settings at max", 1100, LayoutRules.settingsWidth(1100));
        eq("nav huge", 550, LayoutRules.navWidth(100000));
        eq("nav at max", 550, LayoutRules.navWidth(550));
        eq("nav below max", 549.5, LayoutRules.navWidth(549.5));
        eq("music zero", 0, LayoutRules.musicWidth(0));
        eq("settings tiny", 0.001, LayoutRules.settingsWidth(0.001));
        eq("nav negative geometry guard", 0, LayoutRules.navWidth(-1));
        eq("music negative geometry guard", 0, LayoutRules.musicWidth(-1));
        eq("settings negative geometry guard", 0, LayoutRules.settingsWidth(-1));
        // Width caps and insets are separate: a 1160 outer page has a 1104 pane.
        double pane = LayoutRules.musicWidth(100000) - 2 * LayoutRules.horizontalInset(true);
        eq("ultrawide capped pane", 1104, pane);
        eq("ultrawide capped player", 454, LayoutRules.playerWidth(pane, LayoutRules.DEFAULT_SPLIT));
        double settingsInner = LayoutRules.settingsWidth(100000) - 40;
        eq("menu uses inner width before gap", 402.8, settingsInner * LayoutRules.SETTINGS_MENU_RATIO);
        eq("detail receives remainder after gap", 633.2,
                settingsInner * (1 - LayoutRules.SETTINGS_MENU_RATIO) - LayoutRules.SETTINGS_GAP);
    }

    private static void splitAndDrag() {
        eq("default split", 0.42, LayoutRules.DEFAULT_SPLIT);
        eq("lower split", 0.30, LayoutRules.MIN_SPLIT);
        eq("upper split", 0.65, LayoutRules.MAX_SPLIT);
        eq("restore min inclusive", 0.30, LayoutRules.clampSplit(0.30));
        eq("restore max inclusive", 0.65, LayoutRules.clampSplit(0.65));
        eq("restore low falls back", 0.42, LayoutRules.clampSplit(0.299999));
        eq("restore high falls back", 0.42, LayoutRules.clampSplit(0.650001));
        eq("restore NaN falls back", 0.42, LayoutRules.clampSplit(Double.NaN));
        eq("restore infinity falls back", 0.42, LayoutRules.clampSplit(Double.POSITIVE_INFINITY));
        eq("negative pane", 0, LayoutRules.playerWidth(-1, 0.42));
        eq("empty pane", 0, LayoutRules.playerWidth(0, 0.42));
        eq("divider-only pane", 0, LayoutRules.playerWidth(24, 0.42));
        eq("tiny pane rounding", 1, LayoutRules.playerWidth(25, 0.42));
        eq("small pane forced half", 50, LayoutRules.playerWidth(124, 0.42));
        eq("half-room boundary", 308, LayoutRules.playerWidth(640, 0.42));
        eq("library minimum boundary", 308, LayoutRules.playerWidth(652, 0.42));
        eq("narrow two-pane min", 308, LayoutRules.playerWidth(720, 0.42));
        eq("split saturates player min", 308, LayoutRules.playerWidth(1000, -10));
        eq("split saturates library min", 656, LayoutRules.playerWidth(1000, 10));
        eq("default player", 410, LayoutRules.playerWidth(1000, 0.42));
        eq("half rounds up", 411, LayoutRules.playerWidth(1000, 410.5 / 976));
        eq("below half rounds down", 410, LayoutRules.playerWidth(1000, 410.499 / 976));
        eq("playerWidth does not ratio-clamp", 9680, LayoutRules.playerWidth(10024, 1));
        eq("NaN stays NaN like ArkTS", Double.NaN, LayoutRules.playerWidth(1000, Double.NaN));
        eq("negative drag pane", 0.42, LayoutRules.dragRatio(-100, 100, 10));
        eq("zero drag pane", 0.42, LayoutRules.dragRatio(0, 0, 0));
        eq("divider-only drag pane", 0.42, LayoutRules.dragRatio(24, 0, 0));
        eq("tiny drag rounds before ratio clamp", 0.65, LayoutRules.dragRatio(25, 0.5, 0));
        eq("no motion preserves rounded width not original split", 410.0 / 976,
                LayoutRules.dragRatio(1000, 410, 0));
        eq("right drag shrinks right player", 360.0 / 976, LayoutRules.dragRatio(1000, 410, 50));
        eq("left drag grows right player", 460.0 / 976, LayoutRules.dragRatio(1000, 410, -50));
        eq("player-left caller negates delta", 460.0 / 976, LayoutRules.dragRatio(1000, 410, -50));
        eq("min width can dominate min split", 308.0 / 976,
                LayoutRules.dragRatio(1000, 410, 10000));
        eq("upper drag split clamp", 0.65, LayoutRules.dragRatio(1000, 410, -10000));
        eq("lower drag split clamp", 0.30, LayoutRules.dragRatio(10024, 4200, 100000));
        eq("NaN drag stays NaN", Double.NaN, LayoutRules.dragRatio(1000, Double.NaN, 0));
        for (double width : new double[] {25, 26, 100, 599, 600, 719, 720, 1104, 10024}) {
            for (double delta : new double[] {-100000, -64, 0, 64, 100000}) {
                double ratio = LayoutRules.dragRatio(width,
                        LayoutRules.playerWidth(width, LayoutRules.DEFAULT_SPLIT), delta);
                eq("drag lower bound " + width + "/" + delta, true, ratio >= 0.30);
                eq("drag upper bound " + width + "/" + delta, true, ratio <= 0.65);
            }
        }
    }

    private static void gestures() {
        eq("no movement", "", LayoutRules.coverAction(0, 0, false, false));
        eq("horizontal just below threshold", "", LayoutRules.coverAction(54.999, 0, false, false));
        eq("positive horizontal threshold", "previous", LayoutRules.coverAction(55, 0, false, false));
        eq("negative horizontal threshold", "next", LayoutRules.coverAction(-55, 0, false, false));
        eq("horizontal wins even wide", "next", LayoutRules.coverAction(-55, 0, true, true));
        eq("horizontal ratio equal is excluded", "", LayoutRules.coverAction(80, 64, false, true));
        eq("horizontal ratio just greater", "previous", LayoutRules.coverAction(80.001, 64, false, true));
        eq("vertical just below threshold", "", LayoutRules.coverAction(0, -63.999, false, false));
        eq("vertical expand threshold", "expand", LayoutRules.coverAction(0, -64, false, false));
        eq("vertical collapse threshold", "collapse", LayoutRules.coverAction(0, 64, false, true));
        eq("vertical up already expanded", "", LayoutRules.coverAction(0, -64, false, true));
        eq("vertical down already collapsed", "", LayoutRules.coverAction(0, 64, false, false));
        eq("wide disallows expand", "", LayoutRules.coverAction(0, -1000, true, false));
        eq("wide disallows collapse", "", LayoutRules.coverAction(0, 1000, true, true));
        eq("vertical ratio equal is excluded", "", LayoutRules.coverAction(64, -80, false, false));
        eq("vertical ratio just greater", "expand", LayoutRules.coverAction(64, -80.001, false, false));
        eq("diagonal dead zone", "", LayoutRules.coverAction(-80, -80, false, false));
        eq("left diagonal horizontal", "next", LayoutRules.coverAction(-81, 64, false, true));
        eq("right diagonal horizontal", "previous", LayoutRules.coverAction(81, -64, false, false));
        eq("NaN horizontal source fallback", "expand", LayoutRules.coverAction(Double.NaN, -64, false, false));
        eq("NaN vertical no action", "", LayoutRules.coverAction(0, Double.NaN, false, false));
    }

    public static void main(String[] args) {
        breakpoints();
        dimensions();
        splitAndDrag();
        gestures();
        System.out.println("LayoutRulesTest: " + checks + " checks passed");
    }
}

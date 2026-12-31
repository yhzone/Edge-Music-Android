import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import zone.yby.edgemusic.ShellPresentation;

/** Synthetic shell-state tests, without Android, network, catalog or music input. */
public final class ShellPresentationTest {
    private static int checks;

    private ShellPresentationTest() { }

    private static void eq(String label, boolean expected, boolean actual) {
        checks++;
        if (expected != actual) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }

    private static void eq(String label, String expected, String actual) {
        checks++;
        if (!expected.equals(actual)) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }

    private static ShellPresentation state(double width, double height, String route,
            String origin, boolean expanded, boolean queue, boolean track) {
        return ShellPresentation.derive(width, height, route, origin, expanded, queue, track);
    }

    private static void startupAndGeometry() {
        ShellPresentation initial = state(390, 844, "home", "", false, false, false);
        eq("startup route", "home", initial.route);
        eq("startup pane", "home", initial.pane);
        eq("startup settings", false, initial.settings);
        eq("startup immersive", false, initial.isImmersive);
        eq("startup settings wide", false, initial.settingsWide);
        eq("startup music wide", false, initial.musicWide);
        eq("startup expansion", false, initial.playerExpanded);
        eq("startup side player", false, initial.sidePlayer);
        eq("startup mini player", false, initial.miniPlayer);
        eq("startup tabs", true, initial.tabs);
        eq("startup header", true, initial.mainHeader);
        ShellPresentation absent = state(390, 844, "player", "search", true, false, false);
        eq("no-track normalized origin", "search", absent.route);
        eq("no-track requested expansion ignored", false, absent.playerExpanded);
        eq("no-track player pane prevented", "search", absent.pane);
        eq("no-track side prevented", false, absent.sidePlayer);
        eq("no-track mini prevented", false, absent.miniPlayer);

        double[] widths = {599, 600, 719, 720};
        double[] heights = {519, 520};
        boolean[][] wide = {{false, false}, {true, false}, {true, false}, {true, true}};
        for (int w = 0; w < widths.length; w++) {
            for (int h = 0; h < heights.length; h++) {
                String label = widths[w] + "x" + heights[h];
                ShellPresentation requested = state(widths[w], heights[h], "search", "home",
                        true, false, true);
                eq("music breakpoint " + label, wide[w][h], requested.musicWide);
                eq("player breakpoint " + label, !wide[w][h], requested.playerExpanded);
                eq("side breakpoint " + label, wide[w][h], requested.sidePlayer);
                eq("requested mini hidden " + label, false, requested.miniPlayer);
                eq("pane breakpoint " + label, wide[w][h] ? "search" : "player", requested.pane);
                eq("tab breakpoint " + label, wide[w][h], requested.tabs);
                ShellPresentation collapsed = state(widths[w], heights[h], "search", "home",
                        false, false, true);
                eq("collapsed pane " + label, "search", collapsed.pane);
                eq("collapsed mini breakpoint " + label, !wide[w][h], collapsed.miniPlayer);
                eq("collapsed tabs " + label, true, collapsed.tabs);
            }
        }
        ShellPresentation tiny = state(0, 0, "mine", "", false, false, true);
        eq("tiny width keeps narrow layout", false, tiny.musicWide);
        eq("tiny width mini", true, tiny.miniPlayer);
        ShellPresentation ultra = state(100000, 1, "mine", "", true, false, true);
        eq("ultrawide side", true, ultra.sidePlayer);
        eq("ultrawide expanded suppressed", false, ultra.playerExpanded);
    }

    private static void originAndRotation() {
        String[] invalid = {null, "", "player", "lyrics", "queue", "stage", "clock"};
        for (String origin : invalid) {
            ShellPresentation p = state(720, 520, "player", origin, true, false, true);
            eq("invalid player origin " + origin, "home", p.route);
            eq("invalid player origin pane " + origin, "home", p.pane);
        }
        for (String origin : new String[] {"home", "search", "mine", "local-detail", "cloud-detail"}) {
            ShellPresentation narrow = state(390, 844, "player", origin, true, false, true);
            ShellPresentation wide = state(844, 390, "player", origin, true, false, true);
            ShellPresentation narrowAgain = state(390, 844, wide.route, origin, true, false, true);
            eq("narrow normalized route " + origin, origin, narrow.route);
            eq("narrow player " + origin, "player", narrow.pane);
            eq("wide retains browsing origin " + origin, origin, wide.route);
            eq("wide restores browsing pane " + origin, origin, wide.pane);
            eq("wide side player " + origin, true, wide.sidePlayer);
            eq("rotation restores requested expansion " + origin, "player", narrowAgain.pane);
            eq("derive leaves previous value immutable " + origin, "player", narrow.pane);
        }
        eq("null route default", "home", state(390, 844, null, "mine", false, false, false).route);
        eq("empty route default", "home", state(390, 844, "", "mine", false, false, false).route);
        eq("nonplayer ignores invalid origin", "search",
                state(390, 844, "search", "lyrics", false, false, false).route);
        eq("unrecognized detail route preserved", "synthetic-detail",
                state(390, 844, "synthetic-detail", "", false, false, true).route);
    }

    private static void panePriority() {
        for (double width : new double[] {390, 720}) {
            ShellPresentation lyrics = state(width, 844, "lyrics", "home", true, false, true);
            eq("lyrics wins expansion " + width, "lyrics", lyrics.pane);
            eq("lyrics no mini " + width, false, lyrics.miniPlayer);
            eq("lyrics no tabs " + width, false, lyrics.tabs);
            eq("lyrics no shared header " + width, false, lyrics.mainHeader);
            ShellPresentation both = state(width, 844, "lyrics", "home", true, true, true);
            eq("lyrics wins queue and expansion like MusicPage paneKey " + width, "lyrics", both.pane);
            eq("lyrics conflict preserves route " + width, "lyrics", both.route);
            eq("lyrics conflict has no mini " + width, false, both.miniPlayer);
            eq("lyrics conflict side remains in wide mode " + width, width >= 720, both.sidePlayer);
            eq("lyrics conflict no tabs " + width, false, both.tabs);
            eq("lyrics conflict no shared header " + width, false, both.mainHeader);
            ShellPresentation queue = state(width, 844, "home", "home", true, true, true);
            eq("queue wins expansion when lyrics absent " + width, "queue", queue.pane);
            eq("queue leaves route intact " + width, "home", queue.route);
            eq("queue mini remains in narrow mode " + width, width < 720, queue.miniPlayer);
            eq("queue side remains in wide mode " + width, width >= 720, queue.sidePlayer);
            eq("queue no tabs " + width, false, queue.tabs);
            eq("queue no shared header " + width, false, queue.mainHeader);
            ShellPresentation noTrackQueue = state(width, 844, "home", "", true, true, false);
            eq("queue pane without track " + width, "queue", noTrackQueue.pane);
            eq("queue without track no mini " + width, false, noTrackQueue.miniPlayer);
            eq("queue without track no side " + width, false, noTrackQueue.sidePlayer);
        }
        ShellPresentation player = state(390, 844, "mine", "", true, false, true);
        eq("expanded keeps route", "mine", player.route);
        eq("expanded pane", "player", player.pane);
        eq("expanded header preserved", true, player.mainHeader);
        ShellPresentation detail = state(390, 844, "cloud-detail", "", false, false, true);
        eq("detail header for shared back", true, detail.mainHeader);
        eq("detail no tabs", false, detail.tabs);
        eq("detail has mini", true, detail.miniPlayer);
        for (String route : new String[] {"library-detail", "local-detail", "offline", "history"}) {
            for (double width : new double[] {390, 720}) {
                eq("page-owned header " + route + width, false, state(width, 844, route, "home", false, false, true).mainHeader);
                eq("expanded player still owns shared header " + route + width, width < 720,
                        state(width, 844, route, "home", true, false, true).mainHeader);
            }
        }
        for (String tab : new String[] {"home", "search", "mine"}) {
            eq("tab visible " + tab, true, state(390, 844, tab, "", false, false, false).tabs);
        }
    }

    private static void overlaysSuppressMusicChrome() {
        for (String route : new String[] {"settings", "services", "settings-detail", "stage", "clock"}) {
            boolean settings = !"stage".equals(route) && !"clock".equals(route);
            for (double width : new double[] {390, 600, 719, 720, 1200}) {
                for (boolean queue : new boolean[] {false, true}) {
                    ShellPresentation p = state(width, 519, route, "home", true, queue, true);
                    String label = route + "/" + width + "/queue=" + queue;
                    eq("overlay route " + label, route, p.route);
                    eq("overlay pane beats queue/expansion " + label, route, p.pane);
                    eq("overlay settings " + label, settings, p.settings);
                    eq("overlay immersive " + label, !settings, p.isImmersive);
                    eq("settings uses root not music breakpoint " + label,
                            settings && width >= 720, p.settingsWide);
                    eq("overlay suppresses music wide " + label, false, p.musicWide);
                    eq("overlay suppresses expansion " + label, false, p.playerExpanded);
                    eq("overlay suppresses side " + label, false, p.sidePlayer);
                    eq("overlay suppresses mini " + label, false, p.miniPlayer);
                    eq("overlay suppresses tabs " + label, false, p.tabs);
                    eq("settings retains shared header, immersive hides " + label, settings, p.mainHeader);
                }
            }
        }
        ShellPresentation fromSettings = state(720, 520, "player", "settings", true, true, true);
        eq("valid player origin may be settings", "settings", fromSettings.route);
        eq("normalized settings suppresses queue", "settings", fromSettings.pane);
        eq("normalized settings wide", true, fromSettings.settingsWide);
    }

    private static void immutableApi() {
        eq("class final", true, Modifier.isFinal(ShellPresentation.class.getModifiers()));
        int fields = 0;
        for (Field field : ShellPresentation.class.getDeclaredFields()) {
            if (!field.isSynthetic()) {
                fields++;
                eq("field public " + field.getName(), true, Modifier.isPublic(field.getModifiers()));
                eq("field final " + field.getName(), true, Modifier.isFinal(field.getModifiers()));
                eq("field value type " + field.getName(), true,
                        field.getType() == String.class || field.getType() == boolean.class);
            }
        }
        eq("exactly eleven presentation fields", true, fields == 11);
    }

    public static void main(String[] args) {
        startupAndGeometry();
        originAndRotation();
        panePriority();
        overlaysSuppressMusicChrome();
        immutableApi();
        System.out.println("ShellPresentationTest: " + checks + " checks passed");
    }
}

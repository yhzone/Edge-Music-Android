package zone.yby.edgemusic;

import zone.yby.edgemusic.NowPlayingWidgetState.Layout;

/** JVM-only coverage: neither Android services nor a network connection are needed. */
public final class NowPlayingWidgetStateTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        check(NowPlayingWidgetState.layout(110, 40, false) == Layout.COMPACT, "smallest slot");
        check(NowPlayingWidgetState.layout(320, 107, true) == Layout.COMPACT, "short lyrics slot");
        check(NowPlayingWidgetState.layout(249, 108, false) == Layout.SQUARE, "narrow slot");
        check(NowPlayingWidgetState.layout(250, 110, false) == Layout.WIDE, "default music slot");
        check(NowPlayingWidgetState.layout(250, 110, true) == Layout.LYRICS, "lyrics picker");
        for (Layout layout : Layout.values()) {
            for (int height = -1; height <= 240; height++) {
                float padding = layout.verticalPadding(height);
                check(padding >= 0 && padding <= layout.padding, "safe insets");
                if (height >= 96) check(height - 2 * padding >= 96, "room for art and controls");
            }
        }

        Object art = new Object();
        NowPlayingWidgetState<Object> song = new NowPlayingWidgetState<>(null, "Song", "Singer",
                null, art, true, true, false);
        check(song.needsFull(null), "first render");
        check("Song".equals(song.line(Layout.COMPACT, "App", "Music")), "compact fallback");
        check("Song".equals(song.line(Layout.SQUARE, "App", "Music")), "square fallback");
        check("Singer".equals(song.line(Layout.LYRICS, "App", "Music")), "large fallback");
        check(song.line(Layout.WIDE, "App", "Music").isEmpty(), "no duplicate title");
        for (String action : new String[] {"pause", "previous", "next", "like"}) {
            check(song.accepts(song.token, action), "allow " + action);
            check(!song.accepts(null, action), "missing key " + action);
        }
        for (String action : new String[] {"play", "unlike", "stop", "", null}) {
            check(!song.accepts(song.token, action), "wrong state or unknown action " + action);
        }

        NowPlayingWidgetState<Object> lyric = new NowPlayingWidgetState<>(song, "Song", "Singer",
                "Line", art, true, true, false);
        check(!lyric.needsFull(song) && !lyric.controlsChanged(song), "lyric-only delta");
        for (Layout layout : Layout.values()) {
            check("Line".equals(lyric.line(layout, "App", "Music")), "lyric priority " + layout);
        }
        NowPlayingWidgetState<Object> paused = new NowPlayingWidgetState<>(lyric, "Song", "Singer",
                "Line", art, false, true, true);
        check(!paused.needsFull(lyric) && paused.controlsChanged(lyric), "control-only delta");
        check(paused.accepts(song.token, "play") && paused.accepts(song.token, "unlike"), "toggle");
        check(!paused.accepts(song.token, "pause") && !paused.accepts(song.token, "like"), "stale toggle");
        NowPlayingWidgetState<Object> local = new NowPlayingWidgetState<>(paused, "Song", "Singer",
                "Line", null, false, false, true);
        check(local.needsFull(paused) && !local.liked && !local.accepts(local.token, "like")
                && !local.accepts(local.token, "unlike"), "art removed, favorite unavailable");

        NowPlayingWidgetState<Object> changed = new NowPlayingWidgetState<>(song, "Other", "Singer",
                null, art, true, true, false);
        NowPlayingWidgetState<Object> sameLabels = new NowPlayingWidgetState<>(null, "Song", "Singer",
                null, art, true, true, false);
        check(changed.needsFull(song) && sameLabels.needsFull(song), "new identity or app process");
        for (String action : new String[] {"pause", "previous", "next", "like"}) {
            check(!changed.accepts(song.token, action) && !sameLabels.accepts(song.token, action),
                    "reject previous track " + action);
        }
        NowPlayingWidgetState<Object> cleared = new NowPlayingWidgetState<>(song, " ", "Singer",
                "Line", art, true, true, true);
        check(cleared.needsFull(song) && cleared.artwork == null && cleared.subtitle.isEmpty()
                && cleared.lyric.isEmpty() && !cleared.playing && !cleared.canLike && !cleared.liked,
                "clear all old data on empty title");
        check(!cleared.accepts("", "next") && !cleared.accepts(song.token, "pause"), "empty is inert");
        check("App".equals(cleared.line(Layout.COMPACT, "App", "Music")), "empty product");
        check("Music".equals(cleared.line(Layout.LYRICS, "App", "Music")), "empty music");

        String longText = new String(new char[511]).replace('\0', 'x') + "🎧more";
        NowPlayingWidgetState<Object> bounded = new NowPlayingWidgetState<>(null, longText, longText,
                longText, null, false, false, false);
        check(bounded.title.length() == 511 && bounded.subtitle.equals(bounded.title)
                && bounded.lyric.equals(bounded.title), "bounded parcel and intact Unicode");
    }
}

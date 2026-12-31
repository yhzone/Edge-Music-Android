package zone.yby.edgemusic;

import java.util.UUID;

/** Immutable event snapshot. T is the shared, already decoded artwork, never an image URL. */
final class NowPlayingWidgetState<T> {
    enum Layout {
        COMPACT(7), SQUARE(10), WIDE(14), LYRICS(13);

        final int padding;
        Layout(int padding) { this.padding = padding; }

        float verticalPadding(int height) {
            return this == COMPACT ? 0 : Math.min(padding, Math.max(0, height - 96f) / 2);
        }
    }

    final String token, title, subtitle, lyric;
    final T artwork;
    final boolean playing, canLike, liked;

    NowPlayingWidgetState(NowPlayingWidgetState<T> previous, String title, String subtitle,
                          String lyric, T artwork, boolean playing, boolean canLike, boolean liked) {
        this.title = bounded(title);
        boolean empty = this.title.isEmpty();
        this.subtitle = empty ? "" : bounded(subtitle);
        this.lyric = empty ? "" : bounded(lyric);
        this.artwork = empty ? null : artwork;
        this.playing = !empty && playing;
        this.canLike = !empty && canLike;
        this.liked = this.canLike && liked;
        // The caller also invalidates previous on a track identity change with identical labels.
        boolean same = previous != null && this.title.equals(previous.title)
                && this.subtitle.equals(previous.subtitle);
        token = empty ? "" : same ? previous.token : UUID.randomUUID().toString();
    }

    // The host displays at most two lines. Never parcel an entire lyric file or unbounded tag.
    private static String bounded(String value) {
        if (value == null) return "";
        int end = Math.min(512, value.length());
        if (end > 0 && Character.isHighSurrogate(value.charAt(end - 1))) end--;
        return value.substring(0, end).trim();
    }

    static Layout layout(int width, int height, boolean lyrics) {
        if (height < 108) return Layout.COMPACT;
        if (lyrics) return Layout.LYRICS;
        return width >= 250 ? Layout.WIDE : Layout.SQUARE;
    }

    String line(Layout layout, String product, String music) {
        if (!lyric.isEmpty()) return lyric;
        switch (layout) {
            case COMPACT: return title.isEmpty() ? product : title;
            case SQUARE: return title.isEmpty() ? music : title;
            case LYRICS: return subtitle.isEmpty() ? music : subtitle;
            default: return "";
        }
    }

    boolean needsFull(NowPlayingWidgetState<T> old) {
        return old == null || !token.equals(old.token) || artwork != old.artwork;
    }

    boolean controlsChanged(NowPlayingWidgetState<T> old) {
        return old == null || playing != old.playing || canLike != old.canLike || liked != old.liked;
    }

    boolean accepts(String key, String action) {
        if (token.isEmpty() || !token.equals(key)) return false;
        return "previous".equals(action) || "next".equals(action)
                || (playing ? "pause" : "play").equals(action)
                || (canLike && (liked ? "unlike" : "like").equals(action));
    }
}

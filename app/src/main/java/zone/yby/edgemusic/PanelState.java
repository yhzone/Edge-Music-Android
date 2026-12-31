package zone.yby.edgemusic;

/** MusicModel.toggleQueue/toggleLyrics, independent of page routes and Android. */
public final class PanelState {
    public final boolean lyrics;
    public final boolean queue;
    public final boolean queueFromLyrics;

    private PanelState(boolean lyrics, boolean queue, boolean queueFromLyrics) {
        this.lyrics = lyrics;
        this.queue = queue;
        this.queueFromLyrics = queueFromLyrics;
    }

    public static PanelState toggleQueue(boolean lyrics, boolean queue, boolean fromLyrics) {
        return queue ? new PanelState(fromLyrics, false, false) : new PanelState(false, true, lyrics);
    }

    public static PanelState toggleLyrics(boolean lyrics) {
        return new PanelState(!lyrics, false, false);
    }
}

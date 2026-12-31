import zone.yby.edgemusic.PanelState;
import zone.yby.edgemusic.ShellPresentation;

/** Synthetic panel sequences from MusicModel, not a device UI test. */
public final class PanelStateTest {
    private static int checks;
    private static void check(boolean condition) {
        checks++;
        if (!condition) throw new AssertionError("panel check " + checks);
    }
    public static void main(String[] args) {
        for (int width : new int[] {390, 600, 720, 1160}) {
            for (int height : new int[] {519, 520, 844}) {
                for (boolean expanded : new boolean[] {false, true}) {
                    PanelState lyrics = PanelState.toggleLyrics(false);
                    check(lyrics.lyrics && !lyrics.queue && !lyrics.queueFromLyrics);
                    PanelState queue = PanelState.toggleQueue(lyrics.lyrics, lyrics.queue, lyrics.queueFromLyrics);
                    check(!queue.lyrics && queue.queue && queue.queueFromLyrics);
                    ShellPresentation showing = ShellPresentation.derive(width, height,
                            queue.lyrics ? "lyrics" : "search", "search", expanded, queue.queue, true);
                    check("queue".equals(showing.pane));
                    PanelState back = PanelState.toggleQueue(queue.lyrics, queue.queue, queue.queueFromLyrics);
                    check(back.lyrics && !back.queue && !back.queueFromLyrics);
                    check("lyrics".equals(ShellPresentation.derive(width, height, "lyrics", "search",
                            expanded, back.queue, true).pane));
                    PanelState closed = PanelState.toggleLyrics(back.lyrics);
                    check(!closed.lyrics && !closed.queue && !closed.queueFromLyrics);
                    PanelState normalQueue = PanelState.toggleQueue(false, false, false);
                    check(!normalQueue.lyrics && normalQueue.queue && !normalQueue.queueFromLyrics);
                    PanelState normalBack = PanelState.toggleQueue(false, true, false);
                    check(!normalBack.lyrics && !normalBack.queue && !normalBack.queueFromLyrics);
                    PanelState switchToLyrics = PanelState.toggleLyrics(normalQueue.lyrics);
                    check(switchToLyrics.lyrics && !switchToLyrics.queue && !switchToLyrics.queueFromLyrics);
                }
            }
        }
        System.out.println("PanelStateTest: " + checks + " checks passed");
    }
}

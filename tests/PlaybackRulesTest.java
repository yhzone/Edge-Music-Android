import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import zone.yby.edgemusic.PlaybackProgress;
import zone.yby.edgemusic.QueueActions;

public final class PlaybackRulesTest {
    private static int checks;
    private static void eq(Object expected, Object actual) {
        checks++;
        if (!expected.equals(actual)) throw new AssertionError("expected " + expected + ", got " + actual);
    }
    public static void main(String[] args) {
        PlaybackProgress progress = new PlaybackProgress();
        eq(0L, progress.sample(0, 1000, true));
        eq(500L, progress.sample(500, 1500, true));
        eq(0L, progress.sample(500, 2000, true)); // buffering
        eq(0L, progress.sample(60000, 2500, true)); // forward seek
        eq(0L, progress.sample(0, 3000, true)); // backward seek
        eq(500L, progress.sample(500, 3500, true));
        progress.anchor(500, 3500, false);
        eq(0L, progress.sample(500, 35000, false)); // pause time
        progress.anchor(500, 35000, true);
        eq(500L, progress.sample(1000, 35500, true));
        progress.reset();
        eq(0L, progress.sample(200000, 50000, true));

        List<String> list = new ArrayList<>(Arrays.asList("a", "b", "c"));
        QueueActions.replace(list, list);
        eq(Arrays.asList("a", "b", "c"), list); // alias must not erase list
        QueueActions.Key<String> key = value -> value;
        int current = QueueActions.playNext(list, 1, "a", key);
        eq(0, current);
        eq(Arrays.asList("b", "a", "c"), list);
        current = QueueActions.playNext(list, current, "b", key);
        eq(0, current);
        eq(Arrays.asList("b", "b", "a", "c"), list);
        current = QueueActions.playNext(list, current, "c", key);
        eq(Arrays.asList("b", "c", "b", "a"), list);
        eq(0, current);
        List<String> empty = new ArrayList<>();
        eq(-1, QueueActions.playNext(empty, -1, "x", key));
        eq(Arrays.asList("x"), empty);
        System.out.println("PlaybackRulesTest: " + checks + " checks passed");
    }
}

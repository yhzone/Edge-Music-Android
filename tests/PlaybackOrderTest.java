import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import zone.yby.edgemusic.PlaybackOrder;
import zone.yby.edgemusic.QueueActions;

/** Deterministic tests of Transport's queue/order behavior, independent of Android. */
public final class PlaybackOrderTest {
    private static int assertions;
    private static final QueueActions.Key<String> KEY = value -> value.split(":", 2)[0];

    private static final class ZeroRandom extends Random {
        private static final long serialVersionUID = 1L;
        int calls;
        @Override public int nextInt(int bound) {
            if (bound <= 0) throw new IllegalArgumentException("bound");
            calls++;
            return 0;
        }
    }

    public static void main(String[] args) {
        shuffleAndSnapshot();
        restoreValidation();
        previewAndStep();
        targetBoundaries();
        insertNewAndRestore();
        movePriorAndFuture();
        currentAndDuplicates();
        emptyAndInactiveOrder();
        invalidArguments();
        permutationAndTraversalProperties();
        System.out.println("PlaybackOrderTest: " + assertions + " assertions passed");
    }

    private static void shuffleAndSnapshot() {
        ZeroRandom random = new ZeroRandom();
        PlaybackOrder order = new PlaybackOrder(random);
        order.shuffle(5, 2);
        eq(ints(2, 1, 3, 4, 0), order.snapshot(), "current first, Fisher-Yates remainder");
        eq(3, random.calls, "only shuffle consumes randomness");
        List<Integer> snapshot = order.snapshot();
        snapshot.clear();
        eq(ints(2, 1, 3, 4, 0), order.snapshot(), "snapshot isolated");
        order.shuffle(1, 0);
        eq(ints(0), order.snapshot(), "singleton shuffle");
        eq(3, random.calls, "singleton needs no random draw");
        order.shuffle(0, -1);
        eq(ints(), order.snapshot(), "empty shuffle clears prior order");
        order.shuffle(3, -1);
        eq(ints(0, 2, 1), order.snapshot(), "missing current uses safe zero anchor");
        order.shuffle(3, 999);
        eq(ints(0, 2, 1), order.snapshot(), "invalid current never enters permutation");
        PlaybackOrder a = new PlaybackOrder(new Random(98765));
        PlaybackOrder b = new PlaybackOrder(new Random(98765));
        a.shuffle(20, 7); b.shuffle(20, 7);
        eq(a.snapshot(), b.snapshot(), "seeded runs reproducible");
        new PlaybackOrder().shuffle(0, -1);
    }

    private static void restoreValidation() {
        ZeroRandom random = new ZeroRandom();
        PlaybackOrder order = new PlaybackOrder(random);
        List<Integer> saved = ints(4, 1, 0, 3, 2);
        order.restore(5, 3, saved);
        eq(saved, order.snapshot(), "restore keeps current in middle of saved order");
        eq(0, random.calls, "valid restore never reshuffles");
        saved.set(0, 99);
        eq(ints(4, 1, 0, 3, 2), order.snapshot(), "saved input detached");
        List<List<Integer>> invalid = Arrays.asList(null, ints(), ints(0, 1, 2, 3),
                ints(0, 1, 2, 3, 3), ints(-1, 1, 2, 3, 4), ints(0, 1, 2, 3, 5),
                Arrays.asList(0, 1, 2, 3, null), ints(0, 1, 2, 3, 4, 5));
        for (List<Integer> input : invalid) {
            List<Integer> before = input == null ? null : new ArrayList<>(input);
            order.restore(5, 2, input);
            eq(ints(2, 1, 3, 4, 0), order.snapshot(), "invalid restore falls back to shuffle");
            eq(before, input, "restore does not edit caller data");
        }
        order.restore(0, -1, ints(100));
        eq(ints(), order.snapshot(), "empty restore rejects stale saved indices");
        order.restore(1, 0, ints(0));
        eq(ints(0), order.snapshot(), "singleton restore");
    }

    private static void previewAndStep() {
        ZeroRandom random = new ZeroRandom();
        PlaybackOrder order = new PlaybackOrder(random);
        List<Integer> saved = ints(2, 4, 1, 0, 3);
        order.restore(5, 2, saved);
        for (int i = 0; i < 20; i++) eq(4, order.target("shuffle", 5, 2, 1), "preview stays fixed");
        eq(0, random.calls, "preview does not generate random next songs");
        int current = 2;
        for (int expected : new int[] {4, 1, 0, 3, 2}) {
            int preview = order.target("shuffle", 5, current, 1);
            eq(expected, preview, "preview matches saved traversal");
            int next = order.target("shuffle", 5, current, 1);
            eq(preview, next, "step equals immediately preceding preview");
            eq(current, order.target("shuffle", 5, next, -1), "previous reverses step");
            current = next;
        }
        eq(saved, order.snapshot(), "traversal does not consume or rotate order");
        order.shuffle(0, -1);
        int next = order.target("shuffle", 5, 2, 1);
        int draws = random.calls;
        for (int i = 0; i < 20; i++) eq(next, order.target("shuffle", 5, 2, 1), "lazy repair stable");
        eq(draws, random.calls, "lazy initialization happens only once");
        order.target("shuffle", 3, 1, 1);
        permutation(order.snapshot(), 3, "size change repairs stale order");
    }

    private static void targetBoundaries() {
        PlaybackOrder order = new PlaybackOrder(new ZeroRandom());
        for (String mode : Arrays.asList("sequence", "loop", "single", "shuffle")) {
            eq(-1, order.target(mode, 0, -1, 1), "empty target");
            eq(0, order.target(mode, 1, 0, 0), "zero delta singleton");
            eq(-1, order.target(mode, 3, -2, 1), "invalid negative current");
            eq(-1, order.target(mode, 3, 3, -1), "invalid upper current");
        }
        eq(-1, order.target("sequence", 1, 0, 1), "sequence singleton next boundary");
        eq(-1, order.target("sequence", 3, 0, -1), "sequence first previous boundary");
        eq(-1, order.target("sequence", 3, 2, 1), "sequence last next boundary");
        eq(1, order.target("sequence", 3, 2, -1), "sequence previous");
        eq(0, order.target("sequence", 3, -1, 1), "before-first cursor enters sequence");
        eq(-1, order.target("sequence", 3, -1, 0), "before-first preview without step");
        for (String mode : Arrays.asList("loop", "single")) {
            eq(2, order.target(mode, 3, 0, -1), "loop previous wraps");
            eq(0, order.target(mode, 3, 2, 1), "loop next wraps");
            eq(1, order.target(mode, 3, 1, 0), "zero delta returns current");
            eq(0, order.target(mode, 3, -1, 1), "before-first loop enters queue");
            eq(0, order.target(mode, 3, 2, Integer.MAX_VALUE), "positive int overflow avoided");
            eq(0, order.target(mode, 3, 2, Integer.MIN_VALUE), "negative int delta wraps");
        }
        eq(-1, order.target("sequence", 3, 2, Integer.MAX_VALUE), "large sequence delta stops");
        order.restore(5, 2, ints(2, 4, 1, 0, 3));
        eq(2, order.target("shuffle", 5, -1, 1), "before-first shuffle uses saved first");
        eq(3, order.target("shuffle", 5, 2, -1), "shuffle previous wraps to saved last");
        eq(2, order.target("shuffle", 5, 2, 5), "full shuffle cycle");
        eq(0, order.target("shuffle", 5, 2, -2), "negative multi-step shuffle");
    }

    private static void insertNewAndRestore() {
        PlaybackOrder order = fixture();
        List<String> queue = strings("a", "b", "c", "d", "e");
        int current = order.playNext(queue, 2, "x", KEY, true);
        eq(2, current, "new insert keeps current index");
        eq(strings("a", "b", "c", "x", "d", "e"), queue, "new item inserted after active");
        eq(ints(2, 3, 5, 1, 0, 4), order.snapshot(), "new token and shifted indices remapped");
        eq(strings("x", "e", "b", "a", "d"), nextSongs(order, queue, current, 5), "remaining random path retained");
        eq(3, order.target("shuffle", queue.size(), current, 1), "preview after insert is inserted item");
        PlaybackOrder restored = new PlaybackOrder(new ZeroRandom());
        restored.restore(queue.size(), current, order.snapshot());
        eq(nextSongs(order, queue, current, 8), nextSongs(restored, queue, current, 8), "save/restore preserves steps");
        List<Integer> saved = restored.snapshot();
        for (int i = 0; i < 8; i++) restored.target("shuffle", queue.size(), current, 1);
        eq(saved, restored.snapshot(), "restored preview does not mutate order");
        current = order.target("shuffle", queue.size(), current, 1);
        current = order.playNext(queue, current, "y", KEY, true);
        eq("x", queue.get(current), "second insert preserves renderer's current object");
        eq("y", queue.get(order.target("shuffle", queue.size(), current, 1)), "second insert is next preview");
        permutation(order.snapshot(), queue.size(), "successive insertion permutation");
    }

    private static void movePriorAndFuture() {
        PlaybackOrder prior = fixture();
        List<String> queue = strings("a", "b", "c", "d", "e");
        int current = prior.playNext(queue, 2, "a:new", KEY, true);
        eq(1, current, "moving earlier item shifts active left");
        eq(strings("b", "c", "a:new", "d", "e"), queue, "earlier item moved, metadata replaced");
        eq(ints(1, 2, 4, 0, 3), prior.snapshot(), "earlier move remaps order");
        eq(strings("a:new", "e", "b", "d"), nextSongs(prior, queue, current, 4), "earlier move retains other order");
        PlaybackOrder future = fixture();
        queue = strings("a", "b", "c", "d", "e");
        current = future.playNext(queue, 2, "e:new", KEY, true);
        eq(2, current, "moving later item keeps active index");
        eq(strings("a", "b", "c", "e:new", "d"), queue, "later item moved after active");
        eq(ints(2, 3, 1, 0, 4), future.snapshot(), "future move remaps order");
        eq(strings("e:new", "b", "a", "d"), nextSongs(future, queue, current, 4), "future move retains other order");
        PlaybackOrder last = fixture();
        queue = strings("a", "b", "c", "d", "e");
        current = last.playNext(queue, 4, "a", KEY, true);
        eq(3, current, "last current shifts when earlier song removed");
        eq("e", queue.get(current), "active key retained after last insertion");
        eq("a", queue.get(last.target("shuffle", queue.size(), current, 1)), "insertion after shuffled cursor in middle");
        permutation(last.snapshot(), queue.size(), "last insertion permutation");
    }

    private static void currentAndDuplicates() {
        PlaybackOrder order = fixture();
        List<String> queue = strings("a", "b", "c:old", "d", "e");
        List<Integer> before = order.snapshot();
        eq(2, order.playNext(queue, 2, "c:new", KEY, true), "active first match is no-op");
        eq(strings("a", "b", "c:old", "d", "e"), queue, "active metadata not replaced");
        eq(before, order.snapshot(), "active no-op retains order");
        List<String> oldQueue = new ArrayList<>(queue);
        QueueActions.playNext(oldQueue, 2, "c:new", KEY);
        eq(6, oldQueue.size(), "old QueueActions differs by duplicating active song");

        queue = strings("a:old", "b", "a:other", "c");
        order.restore(4, 3, ints(3, 0, 2, 1));
        int current = order.playNext(queue, 3, "a:new", KEY, true);
        eq(2, current, "duplicate first match moved before current");
        eq(strings("b", "a:other", "c", "a:new"), queue, "other duplicates preserved");
        eq(ints(2, 3, 1, 0), order.snapshot(), "duplicate entries retain separate indices");
        permutation(order.snapshot(), 4, "duplicates do not duplicate order indices");
        oldQueue = strings("a:old", "b", "a:other", "c");
        QueueActions.playNext(oldQueue, 3, "a:new", KEY);
        eq(strings("b", "c", "a:new"), oldQueue, "old QueueActions removes every other duplicate");

        queue = strings("a:old", "b", "a:active", "c");
        order.restore(4, 2, ints(2, 3, 0, 1));
        current = order.playNext(queue, 2, "a:new", KEY, true);
        eq(1, current, "find-first, not find-current, determines duplicate behavior");
        eq(strings("b", "a:active", "a:new", "c"), queue, "renderer duplicate stays active");
        eq("a:new", queue.get(order.target("shuffle", 4, current, 1)), "first duplicate scheduled next");

        queue = strings("a:active", "b", "a:other");
        order.restore(3, 0, ints(0, 2, 1));
        eq(0, order.playNext(queue, 0, "a:new", KEY, true), "first current duplicate no-op");
        eq(strings("a:active", "b", "a:other"), queue, "no-op does not deduplicate later matches");
    }

    private static void emptyAndInactiveOrder() {
        PlaybackOrder order = fixture();
        List<String> queue = strings("a", "b");
        eq(0, order.playNext(queue, -1, "x", KEY, true), "no active item selects singleton");
        eq(strings("x"), queue, "no-active replaces stale queue");
        eq(ints(0), order.snapshot(), "singleton shuffled order");
        List<String> oldQueue = strings("a", "b");
        eq(-1, QueueActions.playNext(oldQueue, -1, "x", KEY), "old QueueActions leaves no active index");
        eq(strings("x", "a", "b"), oldQueue, "old QueueActions preserves stale queue");
        queue = strings();
        eq(0, order.playNext(queue, -10, "z", KEY, false), "empty insertion selects item");
        eq(strings("z"), queue, "empty insertion queue");
        eq(ints(), order.snapshot(), "inactive shuffle order cleared");
        queue = strings("a", "b");
        eq(0, order.playNext(queue, 100, "x", KEY, false), "invalid current behaves as no active");
        eq(strings("x"), queue, "out-of-bounds current replaces queue");
        order = fixture();
        queue = strings("a", "b", "c", "d", "e");
        eq(1, order.playNext(queue, 2, "a", KEY, false), "nonshuffle move adjusts current");
        eq(strings("b", "c", "a", "d", "e"), queue, "nonshuffle first move");
        eq(ints(), order.snapshot(), "changed nonshuffle queue discards inactive order");
        eq(2, order.target("single", queue.size(), 1, 1), "single manual step reaches scheduled item");
        order.shuffle(queue.size(), 1);
        eq(1, order.snapshot().get(0), "reentering shuffle anchors updated current");
    }

    private static void invalidArguments() {
        final PlaybackOrder order = fixture();
        final List<Integer> before = order.snapshot();
        rejects(() -> new PlaybackOrder(null), "null random");
        rejects(() -> order.shuffle(-1, 0), "negative shuffle size");
        rejects(() -> order.restore(-1, 0, ints()), "negative restore size");
        rejects(() -> order.target("shuffle", -1, 0, 1), "negative target size");
        rejects(() -> order.target(null, 5, 2, 1), "null mode");
        rejects(() -> order.target("random", 5, 2, 1), "unknown mode");
        eq(before, order.snapshot(), "invalid order arguments leave snapshot intact");
        final List<String> queue = strings("a", "b", "c", "d", "e");
        final List<String> original = new ArrayList<>(queue);
        rejects(() -> order.playNext(null, 2, "x", KEY, true), "null queue");
        rejects(() -> order.playNext(queue, 2, null, KEY, true), "null item");
        rejects(() -> order.playNext(queue, 2, "x", null, true), "null key mapper");
        rejects(() -> order.playNext(queue, 2, "x", value -> null, true), "null item identity");
        rejects(() -> order.playNext(queue, 2, "x", value -> "b".equals(value) ? null : value, true), "null existing identity");
        rejects(() -> order.playNext(queue, 2, "x", value -> {
            if ("c".equals(value)) throw new IllegalArgumentException("mapper failure");
            return value;
        }, true), "mapper exception before mutation");
        eq(original, queue, "failed key mapping leaves queue intact");
        eq(before, order.snapshot(), "failed key mapping leaves order intact");
        final List<String> malformed = strings("a", null, "c");
        rejects(() -> order.playNext(malformed, 2, "x", KEY, true), "null queue entry");
        eq(strings("a", null, "c"), malformed, "null-entry rejection atomic");
    }

    private static void permutationAndTraversalProperties() {
        for (int size = 1; size <= 12; size++) for (int current = 0; current < size; current++) {
            PlaybackOrder order = new PlaybackOrder(new Random(size * 100L + current));
            order.shuffle(size, current);
            eq(current, order.snapshot().get(0), "generated first is active");
            permutation(order.snapshot(), size, "generated full permutation");
            List<String> queue = new ArrayList<>();
            for (int i = 0; i < size; i++) queue.add("song" + i);
            List<String> oldPath = nextSongs(order, queue, current, size - 1);
            int updated = order.playNext(queue, current, "inserted", KEY, true);
            List<String> expected = new ArrayList<>();
            expected.add("inserted"); expected.addAll(oldPath);
            eq(expected, nextSongs(order, queue, updated, size), "insertion retains every other successor");
            permutation(order.snapshot(), size + 1, "inserted permutation");
            PlaybackOrder restored = new PlaybackOrder(new ZeroRandom());
            restored.restore(queue.size(), updated, order.snapshot());
            eq(nextSongs(order, queue, updated, size + 2), nextSongs(restored, queue, updated, size + 2),
                    "restored preview/step identity for every anchor");
            int movedCurrent = order.playNext(queue, updated, "song0:new", KEY, true);
            eq("song" + current, queue.get(movedCurrent), "move retains active item for every anchor");
            permutation(order.snapshot(), queue.size(), "moved permutation");
            if (current != 0) eq("song0:new", queue.get(order.target("shuffle", queue.size(), movedCurrent, 1)),
                    "moved item is next for every nonactive key");
        }
    }

    private static PlaybackOrder fixture() {
        PlaybackOrder order = new PlaybackOrder(new ZeroRandom());
        order.restore(5, 2, ints(2, 4, 1, 0, 3));
        return order;
    }
    private static List<String> nextSongs(PlaybackOrder order, List<String> queue, int current, int count) {
        List<String> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int preview = order.target("shuffle", queue.size(), current, 1);
            current = order.target("shuffle", queue.size(), current, 1);
            eq(preview, current, "preview equals step while traversing");
            result.add(queue.get(current));
        }
        return result;
    }
    private static List<Integer> ints(Integer... values) { return new ArrayList<>(Arrays.asList(values)); }
    private static List<String> strings(String... values) { return new ArrayList<>(Arrays.asList(values)); }
    private static void permutation(List<Integer> values, int size, String message) {
        eq(size, values.size(), message + " size");
        List<Integer> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        List<Integer> expected = new ArrayList<>();
        for (int i = 0; i < size; i++) expected.add(i);
        eq(expected, sorted, message + " membership");
    }
    private static void rejects(Runnable action, String message) {
        try { action.run(); } catch (IllegalArgumentException expected) { assertions++; return; }
        throw new AssertionError(message + " did not throw");
    }
    private static void eq(Object expected, Object actual, String message) {
        assertions++;
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }
}

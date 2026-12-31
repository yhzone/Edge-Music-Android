package zone.yby.edgemusic;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The queue/order portion of Transport.ets, with no renderer or Android dependencies.
 * Call shuffle on entering shuffle mode or replacing the queue; use restore on startup.
 * Preview and step both use target: neither consumes nor reshuffles a valid saved order.
 * The caller validates song/playable eligibility and owns mode and current-index state.
 */
public final class PlaybackOrder {
    private final Random random;
    private List<Integer> order = new ArrayList<>();

    public PlaybackOrder() { this(new Random()); }

    /** Random injection keeps tests deterministic without fixing production's shuffle seed. */
    public PlaybackOrder(Random random) {
        if (random == null) throw new IllegalArgumentException("random required");
        this.random = random;
    }

    /** Fisher-Yates of the other indices, with current first, as in Transport.shuffle(). */
    public void shuffle(int size, int current) {
        requireSize(size);
        List<Integer> next = new ArrayList<>();
        if (size > 0) {
            int first = current >= 0 && current < size ? current : 0;
            for (int i = 0; i < size; i++) if (i != first) next.add(i);
            for (int i = next.size() - 1; i > 0; i--) {
                int pick = random.nextInt(i + 1);
                Integer temporary = next.get(i);
                next.set(i, next.get(pick));
                next.set(pick, temporary);
            }
            next.add(0, first);
        }
        order = next;
    }

    /**
     * Accepts only a complete permutation; invalid/null/duplicate saved orders are shuffled anew.
     * A valid order is retained exactly, even when current is in its middle. Lists are copied.
     * Empty queues clear order. Invalid current anchors regenerated nonempty order at zero.
     */
    public void restore(int size, int current, List<Integer> saved) {
        requireSize(size);
        if (permutation(saved, size)) order = new ArrayList<>(saved);
        else shuffle(size, current);
    }

    /** Detached, mutable snapshot, corresponding to Transport's order.slice(). */
    public List<Integer> snapshot() { return new ArrayList<>(order); }

    /**
     * Transport.target(), shared by neighbor preview and actual steps. Sequence stops at either
     * boundary; loop/single/shuffle wrap in either direction. Single's automatic repeat and its
     * one-shot play-next override belong to the caller, not manual target selection.
     *
     * A -1 current uses Transport's before-first cursor. Other invalid indices return -1.
     * A missing/wrong-size shuffle order is generated once, then reused by subsequent previews.
     * Negative size or an unknown mode is a programmer error (IllegalArgumentException).
     */
    public int target(String mode, int size, int current, int delta) {
        requireSize(size);
        if (!"sequence".equals(mode) && !"loop".equals(mode)
                && !"single".equals(mode) && !"shuffle".equals(mode)) {
            throw new IllegalArgumentException("unknown playback mode");
        }
        if (size == 0 || current < -1 || current >= size) return -1;
        boolean shuffled = "shuffle".equals(mode);
        if (shuffled && !permutation(order, size)) shuffle(size, current);
        int cursor = shuffled ? order.indexOf(current) : current;
        long next = (long) cursor + delta;
        if ("sequence".equals(mode) && (next < 0 || next >= size)) return -1;
        int wrapped = (int) ((next % size + size) % size);
        return shuffled ? order.get(wrapped) : wrapped;
    }

    /**
     * Transport.playNext(), using the same key interface as QueueActions. Moves the first matching
     * entry immediately after current, replacing its metadata with item. If that first match is
     * current, nothing changes (no duplicate is scheduled). Further equal-key entries are retained.
     * Without a valid current, replaces the queue with item and returns zero.
     *
     * In shuffle mode, inserts after current in both queue and playback order and remaps every old
     * index, retaining all other order relationships. A nonshuffled mutation clears inactive order;
     * call shuffle when reentering shuffle mode. Eligibility checks stay with the caller.
     * Invalid arguments/keys throw before mutation. The queue must support clear/addAll.
     */
    public <T> int playNext(List<T> queue, int current, T item, QueueActions.Key<T> key,
                            boolean shuffled) {
        if (queue == null || item == null || key == null) {
            throw new IllegalArgumentException("queue, item and key required");
        }
        String wanted = key.of(item);
        if (wanted == null) throw new IllegalArgumentException("item key required");
        int size = queue.size();
        if (current < 0 || current >= size) {
            queue.clear();
            queue.add(item);
            order = new ArrayList<>();
            if (shuffled) order.add(0);
            return 0;
        }
        int found = -1;
        for (int i = 0; i < size; i++) {
            T entry = queue.get(i);
            if (entry == null) throw new IllegalArgumentException("queue entry required");
            String identity = key.of(entry);
            if (identity == null) throw new IllegalArgumentException("queue key required");
            if (found < 0 && wanted.equals(identity)) found = i;
        }
        if (found == current) return current;

        // A -1 token denotes a brand-new song, just as found=-1 in Transport's index map.
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < size; i++) if (i != found) ids.add(i);
        int at = ids.indexOf(current);
        ids.add(at + 1, found);

        List<Integer> nextOrder = new ArrayList<>();
        if (shuffled) {
            // Build fallback order separately so a key/queue exception cannot partly remap it.
            List<Integer> prior = order;
            if (!permutation(prior, size)) {
                PlaybackOrder fallback = new PlaybackOrder(random);
                fallback.shuffle(size, current);
                prior = fallback.order;
            }
            int[] remap = new int[size];
            for (int i = 0; i < ids.size(); i++) if (ids.get(i) >= 0) remap[ids.get(i)] = i;
            List<Integer> tokens = new ArrayList<>();
            for (int index : prior) if (index != found) tokens.add(index);
            tokens.add(tokens.indexOf(current) + 1, found);
            for (int index : tokens) nextOrder.add(index == -1 ? at + 1 : remap[index]);
        }
        List<T> nextQueue = new ArrayList<>();
        for (int index : ids) nextQueue.add(index == found ? item : queue.get(index));
        queue.clear();
        queue.addAll(nextQueue);
        order = nextOrder;
        return at;
    }

    private static boolean permutation(List<Integer> candidate, int size) {
        if (candidate == null || candidate.size() != size) return false;
        boolean[] seen = new boolean[size];
        for (Integer index : candidate) {
            if (index == null || index < 0 || index >= size || seen[index]) return false;
            seen[index] = true;
        }
        return true;
    }

    private static void requireSize(int size) {
        if (size < 0) throw new IllegalArgumentException("negative queue size");
    }
}

package zone.yby.edgemusic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Platform-independent port of Listening.ets. Only renderer progress belongs in advance();
 * wall-clock time and seeks are not listening progress. All times and durations are milliseconds.
 * A ticket identifies one playback, including a new ticket for a natural single-song repeat.
 * Callers own persistence and key-to-song/account lookup; keys are opaque to this class.
 *
 * Mutation results describe changes to serializable records, not pending playback progress.
 * Use from one owner thread (or synchronize externally).
 */
public final class ListeningLedger {
    /** Matches the original ledger's Number.isSafeInteger persistence range. */
    public static final long MAX_SAFE_INTEGER = 9007199254740991L;

    /** Snapshot DTO. Inputs and returned snapshots never share slot arrays with the ledger. */
    public static final class Record {
        public final String key;
        public final long plays;
        public final long last;
        public final long millis;
        public final long[] slots;
        public final long legacy;

        public Record(String key, long plays, long last, long millis, long[] slots, long legacy) {
            this.key = key;
            this.plays = plays;
            this.last = last;
            this.millis = millis;
            this.slots = slots == null ? null : slots.clone();
            this.legacy = legacy;
        }

        public Record(String key, long plays, long last, long millis, long[] slots) {
            this(key, plays, last, millis, slots, 0);
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof Record)) return false;
            Record row = (Record) other;
            return (key == null ? row.key == null : key.equals(row.key))
                    && plays == row.plays && last == row.last && millis == row.millis
                    && legacy == row.legacy && Arrays.equals(slots, row.slots);
        }

        @Override public int hashCode() {
            int hash = key == null ? 0 : key.hashCode();
            hash = 31 * hash + Long.valueOf(plays).hashCode();
            hash = 31 * hash + Long.valueOf(last).hashCode();
            hash = 31 * hash + Long.valueOf(millis).hashCode();
            hash = 31 * hash + Long.valueOf(legacy).hashCode();
            return 31 * hash + Arrays.hashCode(slots);
        }
    }

    private final List<Record> rows = new ArrayList<>();
    private boolean hasTicket;
    private long ticket;
    private boolean hasSuppressedTicket;
    private long suppressedTicket;
    private String activeKey;
    private String countedKey;
    private int startedHour;
    private long elapsed;
    private boolean recorded;
    private boolean counted;

    /** Recent-first, detached snapshots. No global cap is imposed without account information. */
    public List<Record> records() {
        List<Record> copy = new ArrayList<>();
        for (Record row : rows) copy.add(copy(row));
        return Collections.unmodifiableList(copy);
    }

    public Record get(String key) {
        Record row = find(key);
        return row == null ? null : copy(row);
    }

    /**
     * Applies actual progress. Invalid/nonfinite/unsafe progress and malformed metadata are ignored.
     * Nonpositive duration means unknown duration. Hour is local 0..23 at this callback; only the
     * first callback's hour is used for that ticket's six-hour slot. A key cannot change mid-ticket.
     */
    public boolean advance(String key, double delta, long newTicket, double duration,
                           long now, int hour) {
        if (!validKey(key) || !Double.isFinite(delta) || delta <= 0
                || delta > MAX_SAFE_INTEGER || !Double.isFinite(duration)
                || newTicket < 0 || !safe(now) || hour < 0 || hour > 23
                || (hasSuppressedTicket && newTicket == suppressedTicket)) return false;
        boolean switching = !hasTicket || newTicket != ticket;
        if (!switching && !key.equals(activeKey)) return false;
        long increment = Math.round(delta);
        long pending;
        long millis;
        Record old = find(key);
        boolean alreadyCounted = !switching && counted;
        boolean alreadyRecorded = !switching && recorded;
        boolean qualified;
        // Preflight arithmetic before draining or changing session state, so rejected callbacks
        // cannot partly switch tracks or overflow a persisted JavaScript-safe integer.
        try {
            pending = add(switching ? 0 : elapsed, increment);
            qualified = pending >= (duration > 0 ? Math.min(5000d, duration / 2d) : 5000d);
            millis = old == null ? 0 : old.millis;
            if (switching && counted && key.equals(countedKey)) millis = add(millis, elapsed);
            // Also reserve room for a future flush of counted but not yet batched progress.
            if (qualified || alreadyCounted) add(millis, pending);
            if (!alreadyCounted && qualified) {
                add(old == null ? 0 : old.plays, 1);
                add(old == null ? 0 : old.slots[(switching ? hour : startedHour) / 6], 1);
            }
        } catch (IllegalArgumentException invalid) {
            return false;
        }
        boolean changed = false;
        if (switching) {
            changed = drain();
            hasTicket = true;
            ticket = newTicket;
            activeKey = key;
            startedHour = hour;
            recorded = false;
            counted = false;
        }
        elapsed = pending;
        if (alreadyRecorded && (alreadyCounted ? elapsed < 15000 : !qualified)) return changed;
        old = find(key);
        long[] slots = old == null ? new long[4] : old.slots.clone();
        if (!counted && qualified) slots[startedHour / 6]++;
        Record row = new Record(key, (old == null ? 0 : old.plays) + (!counted && qualified ? 1 : 0),
                now, (old == null ? 0 : old.millis) + (qualified ? elapsed : 0), slots,
                old == null ? 0 : old.legacy);
        int oldIndex = rows.indexOf(old);
        rows.remove(old);
        rows.add(0, row);
        recorded = true;
        if (qualified) {
            elapsed = 0;
            counted = true;
        }
        countedKey = key;
        return changed || oldIndex != 0 || !row.equals(old);
    }

    /** Adds only already-qualified playback's remainder; leaves last/recent ordering unchanged. */
    public boolean drain() {
        if (!counted || elapsed == 0) return false;
        Record old = find(countedKey);
        if (old == null) {
            elapsed = 0;
            return false;
        }
        Record row = new Record(old.key, old.plays, old.last, add(old.millis, elapsed),
                old.slots, old.legacy);
        rows.set(rows.indexOf(old), row);
        elapsed = 0;
        return true;
    }

    public boolean flush() { return drain(); }

    /** Stops this ticket from writing again, retaining its existing history. */
    public boolean suppress() {
        boolean changed = drain();
        markSuppressedCurrent();
        return changed;
    }

    public boolean suppressCurrent() { return suppress(); }

    public boolean remove(String key) {
        if (!validKey(key)) return false;
        boolean changed = drain();
        if (key.equals(activeKey)) markSuppressedCurrent();
        Record old = find(key);
        return rows.remove(old) || changed;
    }

    public boolean clear() {
        boolean changed = drain();
        markSuppressedCurrent();
        changed |= !rows.isEmpty();
        rows.clear();
        return changed;
    }

    /**
     * Startup replacement from decoded persistence. Validates every record before changing anything;
     * resets playback state. Restore/import instead preserve a running ticket. Empty lists are valid.
     */
    public boolean hydrate(List<Record> records) {
        List<Record> next = validated(records);
        boolean changed = !rows.equals(next);
        rows.clear();
        rows.addAll(next);
        hasTicket = false;
        hasSuppressedTicket = false;
        activeKey = null;
        countedKey = null;
        elapsed = 0;
        recorded = false;
        counted = false;
        return changed;
    }

    /**
     * Merges overlapping backup records intact: greater plays wins, then greater millis; last is max.
     * Throws IllegalArgumentException on invalid data, without partially importing or draining.
     */
    public boolean restore(List<Record> records) { return merge(records, true); }

    /**
     * Imports external historical play counts as legacy, preserving local slots/time. Reimporting
     * the same counts is idempotent. Supply a valid DTO with legacy=plays and zero slots/time.
     */
    public boolean importHistory(List<Record> records) { return merge(records, false); }

    private boolean merge(List<Record> records, boolean restoring) {
        List<Record> incoming = validated(records);
        Map<String, Record> merged = new LinkedHashMap<>();
        for (Record row : rows) {
            if (counted && elapsed > 0 && row.key.equals(countedKey)) {
                row = new Record(row.key, row.plays, row.last, add(row.millis, elapsed), row.slots, row.legacy);
            }
            merged.put(row.key, row);
        }
        for (Record item : incoming) {
            Record prior = merged.get(item.key);
            if (restoring) {
                Record chosen = prior != null && (prior.plays > item.plays
                        || (prior.plays == item.plays && prior.millis >= item.millis)) ? prior : item;
                merged.put(item.key, new Record(item.key, chosen.plays,
                        Math.max(prior == null ? 0 : prior.last, item.last),
                        chosen.millis, chosen.slots, chosen.legacy));
            } else {
                long legacy = Math.max(item.plays, prior == null ? 0 : prior.legacy);
                long plays = add(prior == null ? 0 : prior.plays - prior.legacy, legacy);
                if (plays == 0) continue;
                merged.put(item.key, new Record(item.key, plays,
                        Math.max(prior == null ? 0 : prior.last, item.last),
                        prior == null ? 0 : prior.millis, prior == null ? new long[4] : prior.slots, legacy));
            }
        }
        List<Record> next = new ArrayList<>(merged.values());
        Collections.sort(next, new Comparator<Record>() {
            @Override public int compare(Record left, Record right) {
                return Long.compare(right.last, left.last);
            }
        });
        boolean changed = !rows.equals(next);
        rows.clear();
        rows.addAll(next);
        if (counted) elapsed = 0;
        return changed;
    }

    private void markSuppressedCurrent() {
        if (!hasTicket) return;
        hasSuppressedTicket = true;
        suppressedTicket = ticket;
        counted = false;
        elapsed = 0;
    }

    private Record find(String key) {
        for (Record row : rows) if (row.key.equals(key)) return row;
        return null;
    }

    private static Record copy(Record row) {
        return new Record(row.key, row.plays, row.last, row.millis, row.slots, row.legacy);
    }

    private static List<Record> validated(List<Record> records) {
        if (records == null) throw new IllegalArgumentException("records required");
        List<Record> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Record row : records) {
            if (row == null || !validKey(row.key) || !seen.add(row.key)
                    || !safe(row.plays) || !safe(row.last) || !safe(row.millis) || !safe(row.legacy)
                    || row.slots == null || row.slots.length != 4
                    || (row.millis == 0 && row.legacy == 0 && row.plays != 0)) {
                throw new IllegalArgumentException("invalid listening record");
            }
            long total = row.legacy;
            for (long slot : row.slots) total = add(total, slot);
            if (total != row.plays) throw new IllegalArgumentException("inconsistent play counts");
            result.add(copy(row));
        }
        return result;
    }

    private static boolean validKey(String key) { return key != null && !key.isEmpty(); }
    private static boolean safe(long value) { return value >= 0 && value <= MAX_SAFE_INTEGER; }
    private static long add(long left, long right) {
        if (!safe(left) || !safe(right) || left > MAX_SAFE_INTEGER - right) {
            throw new IllegalArgumentException("unsafe listening counter");
        }
        return left + right;
    }
}

package zone.yby.edgemusic;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Standalone regression tests: no Android, JSON, JUnit, network, or music fixtures. */
public final class ListeningLedgerTest {
    private static int assertions;

    public static void main(String[] args) {
        belowThresholdAndPause();
        shortTracksAndSlots();
        batchingAndFlush();
        repeatsAndSwitches();
        recentOrderMutation();
        deletionAndSuppression();
        hydrationAndSnapshots();
        restoreAndImport();
        invalidProgress();
        invalidRecordsAndOverflow();
        System.out.println("ListeningLedgerTest: " + assertions + " assertions passed");
    }

    private static void belowThresholdAndPause() {
        ListeningLedger ledger = new ListeningLedger();
        yes(ledger.advance("a", 1000, 1, 120000, 100, 23), "first progress creates recent");
        row(ledger, "a", 0, 0, 100, 0, 0, 0, 0);
        no(ledger.advance("a", 3000, 1, 120000, 200, 0), "pending progress is not persisted");
        no(ledger.flush(), "unqualified flush does not add time");
        row(ledger, "a", 0, 0, 100, 0, 0, 0, 0);
        no(ledger.advance("a", 999, 1, 120000, 300, 0), "4999ms remains unqualified");
        yes(ledger.advance("a", 1, 1, 120000, 400, 0), "progress survives pause/flush");
        row(ledger, "a", 1, 5000, 400, 0, 0, 0, 1);
        no(ledger.flush(), "qualified batch leaves no remainder");
        ListeningLedger abandoned = new ListeningLedger();
        abandoned.advance("a", 4999, 1, 120000, 1, 0);
        abandoned.advance("b", 1, 2, 120000, 2, 0);
        row(abandoned, "a", 0, 0, 1, 0, 0, 0, 0);
    }

    private static void shortTracksAndSlots() {
        ListeningLedger ledger = new ListeningLedger();
        ledger.advance("short", 999, 1, 2000, 1, 6);
        row(ledger, "short", 0, 0, 1, 0, 0, 0, 0);
        yes(ledger.advance("short", 1, 1, 2000, 2, 12), "half short duration qualifies");
        row(ledger, "short", 1, 1000, 2, 0, 1, 0, 0);
        ledger.advance("tiny", 1, 2, 1, 3, 12);
        row(ledger, "tiny", 1, 1, 3, 0, 0, 1, 0);
        ledger.advance("unknown", 4999, 3, 0, 4, 18);
        no(ledger.flush(), "unknown duration still needs five seconds");
        ledger.advance("unknown", 1, 3, -10, 5, 18);
        row(ledger, "unknown", 1, 5000, 5, 0, 0, 0, 1);
        ledger.advance("fraction", 0.49, 4, 3, 6, 5);
        row(ledger, "fraction", 0, 0, 6, 0, 0, 0, 0);
        ledger.advance("fraction", 1.4, 4, 3, 7, 6);
        ledger.advance("fraction", 0.5, 4, 3, 8, 6);
        row(ledger, "fraction", 1, 2, 8, 1, 0, 0, 0);
    }

    private static void batchingAndFlush() {
        ListeningLedger ledger = new ListeningLedger();
        ledger.advance("a", 5000, 1, 100000, 10, 0);
        no(ledger.advance("a", 14999, 1, 100000, 20, 6), "15s batch boundary");
        row(ledger, "a", 1, 5000, 10, 1, 0, 0, 0);
        yes(ledger.advance("a", 1, 1, 100000, 30, 6), "15s batch commits");
        row(ledger, "a", 1, 20000, 30, 1, 0, 0, 0);
        no(ledger.advance("a", 2000, 1, 100000, 40, 6), "small counted remainder waits");
        yes(ledger.flush(), "flush adds counted remainder");
        row(ledger, "a", 1, 22000, 30, 1, 0, 0, 0);
        no(ledger.flush(), "flush is idempotent");
        ledger.advance("a", 30001, 1, 100000, 50, 6);
        row(ledger, "a", 1, 52001, 50, 1, 0, 0, 0);
        no(ledger.drain(), "drain aliases flush");
    }

    private static void repeatsAndSwitches() {
        ListeningLedger ledger = new ListeningLedger();
        ledger.advance("a", 5000, 1, 100000, 10, 5);
        ledger.advance("a", 2000, 1, 100000, 11, 7);
        yes(ledger.advance("a", 5000, 2, 100000, 12, 7), "natural repeat is new play");
        row(ledger, "a", 2, 12000, 12, 1, 1, 0, 0);
        ledger.advance("a", 3000, 2, 100000, 13, 7);
        ledger.advance("b", 1000, 3, 100000, 14, 12);
        row(ledger, "a", 2, 15000, 12, 1, 1, 0, 0);
        row(ledger, "b", 0, 0, 14, 0, 0, 0, 0);
        eq("b", ledger.records().get(0).key, "switch moves new recent to head");
        no(ledger.advance("c", 5000, 3, 100000, 15, 12), "ticket cannot change identity");
        eq(null, ledger.get("c"), "mismatched identity ignored");
        ledger.advance("b", 4000, 3, 100000, 16, 18);
        row(ledger, "b", 1, 5000, 16, 0, 0, 1, 0);
    }

    private static void deletionAndSuppression() {
        ListeningLedger ledger = new ListeningLedger();
        ledger.advance("a", 5000, 1, 100000, 1, 0);
        ledger.advance("a", 1000, 1, 100000, 2, 0);
        yes(ledger.remove("a"), "remove active");
        no(ledger.advance("a", 100000, 1, 100000, 3, 0), "removed ticket suppressed");
        no(ledger.flush(), "deleted pending time cannot return");
        eq(null, ledger.get("a"), "active stays deleted");
        ledger.advance("a", 5000, 2, 100000, 4, 6);
        row(ledger, "a", 1, 5000, 4, 0, 1, 0, 0);
        ledger.advance("b", 1000, 3, 100000, 5, 12);
        yes(ledger.remove("b"), "remove unqualified active");
        no(ledger.advance("b", 5000, 3, 100000, 6, 12), "unqualified ticket suppressed too");
        ledger.advance("a", 5000, 4, 100000, 7, 12);
        ledger.advance("a", 2000, 4, 100000, 8, 12);
        yes(ledger.remove("missing"), "unrelated removal still drains active like original");
        row(ledger, "a", 2, 12000, 7, 0, 1, 1, 0);
        yes(ledger.clear(), "clear removes history");
        no(ledger.advance("a", 5000, 4, 100000, 9, 12), "clear suppresses active ticket");
        no(ledger.clear(), "clear empty is unchanged");
        eq(0, ledger.records().size(), "cleared records stay empty");
        ledger.advance("a", 5000, 5, 100000, 10, 18);
        ledger.advance("a", 10, 5, 100000, 11, 18);
        yes(ledger.suppressCurrent(), "explicit suppression drains qualified remainder");
        no(ledger.advance("a", 5000, 5, 100000, 12, 18), "explicit suppression blocks progress");
        row(ledger, "a", 1, 5010, 10, 0, 0, 0, 1);
        no(ledger.suppress(), "suppression alias is idempotent");
        ledger.restore(Collections.singletonList(record("a", 1, 10, 5010, 0, 0, 0, 0, 1)));
        no(ledger.advance("a", 5000, 5, 100000, 12, 18), "restore preserves suppression");
        ledger.advance("a", 5000, 6, 100000, 13, 0);
        row(ledger, "a", 2, 10010, 13, 1, 0, 0, 1);
        yes(ledger.remove("a"), "suppressed record can still be removed");
        no(ledger.remove("missing"), "absent removal is unchanged");
    }

    private static void recentOrderMutation() {
        ListeningLedger ledger = new ListeningLedger();
        ledger.hydrate(Arrays.asList(record("a", 0, 1, 0, 0, 0, 0, 0, 0),
                record("b", 0, 1, 0, 0, 0, 0, 0, 0)));
        yes(ledger.advance("b", 1, 1, 0, 1, 0), "reorder alone is a serializable mutation");
        eq("b", ledger.records().get(0).key, "first progress moves existing row to head");
        no(ledger.advance("b", 1, 2, 0, 1, 0), "identical head record has no persisted change");
        ledger.advance("b", 4999, 2, 0, 2, 0);
        row(ledger, "b", 1, 5000, 2, 1, 0, 0, 0);
        ledger.advance("b", 1, 2, 0, 3, 0);
        yes(ledger.remove("a"), "remove unrelated row");
        no(ledger.advance("b", 1, 2, 0, 4, 0), "unrelated removal keeps current ticket active");
        yes(ledger.flush(), "unrelated removal did not suppress pending progress");
        row(ledger, "b", 1, 5002, 2, 1, 0, 0, 0);
    }

    private static void hydrationAndSnapshots() {
        ListeningLedger ledger = new ListeningLedger();
        long[] slots = {1, 0, 0, 0};
        ListeningLedger.Record initial = new ListeningLedger.Record("opaque:unknown-account", 1, 5, 5000, slots);
        slots[0] = 100;
        yes(ledger.hydrate(Collections.singletonList(initial)), "hydrate decoded persistence");
        initial.slots[0] = 200;
        ledger.get(initial.key).slots[0] = 300;
        List<ListeningLedger.Record> snapshot = ledger.records();
        snapshot.get(0).slots[0] = 400;
        row(ledger, initial.key, 1, 5000, 5, 1, 0, 0, 0);
        eq(1, ledger.records().size(), "opaque account key is retained verbatim");
        try {
            snapshot.clear();
            fail("record list must be immutable");
        } catch (UnsupportedOperationException expected) { assertions++; }
        no(ledger.hydrate(ledger.records()), "same hydration reports unchanged");
        ledger.advance("x", 5000, 1, 0, 1, 0);
        ledger.clear();
        ledger.hydrate(Collections.<ListeningLedger.Record>emptyList());
        yes(ledger.advance("x", 5000, 1, 0, 2, 0), "hydrate resets suppression and session");
        eq(null, ledger.get("unknown"), "missing lookup is null");
        List<ListeningLedger.Record> held = ledger.records();
        ledger.clear();
        eq(1, held.size(), "snapshot survives later clear");
    }

    private static void restoreAndImport() {
        ListeningLedger ledger = new ListeningLedger();
        ledger.advance("a", 5000, 1, 0, 10, 0);
        ledger.advance("a", 1000, 1, 0, 11, 0);
        ListeningLedger.Record bigger = record("a", 2, 20, 10000, 0, 0, 2, 0, 0);
        yes(ledger.restore(Collections.singletonList(bigger)), "restore merges backup");
        row(ledger, "a", 2, 10000, 20, 0, 2, 0, 0);
        no(ledger.restore(Collections.singletonList(bigger)), "overlapping restore idempotent");
        ledger.restore(Collections.singletonList(record("a", 1, 30, 99999, 0, 1, 0, 0, 0)));
        row(ledger, "a", 2, 10000, 30, 0, 2, 0, 0);
        ledger.restore(Collections.singletonList(record("a", 2, 25, 12000, 0, 2, 0, 0, 0)));
        row(ledger, "a", 2, 12000, 30, 2, 0, 0, 0);
        ledger.restore(Collections.singletonList(record("a", 2, 40, 12000, 0, 0, 0, 2, 0)));
        row(ledger, "a", 2, 12000, 40, 2, 0, 0, 0);
        ledger.advance("a", 500, 1, 0, 41, 0);
        yes(ledger.flush(), "restore preserves counted current ticket");
        row(ledger, "a", 2, 12500, 40, 2, 0, 0, 0);
        ListeningLedger.Record historical = record("a", 7, 35, 0, 7, 0, 0, 0, 0);
        yes(ledger.importHistory(Collections.singletonList(historical)), "history imports as legacy");
        row(ledger, "a", 9, 12500, 40, 2, 0, 0, 0);
        eq(7L, ledger.get("a").legacy, "legacy tracked separately");
        no(ledger.importHistory(Collections.singletonList(historical)), "history import idempotent");
        no(ledger.importHistory(Collections.singletonList(record("a", 3, 1, 0, 3, 0, 0, 0, 0))),
                "smaller external count never subtracts plays");
        ledger.restore(Collections.singletonList(record("b", 1, 50, 0, 1, 0, 0, 0, 0)));
        eq("b", ledger.records().get(0).key, "restore sorts last descending");
        ledger.importHistory(Collections.singletonList(record("zero", 0, 60, 0, 0, 0, 0, 0, 0)));
        eq(null, ledger.get("zero"), "zero external count skipped");
        ListeningLedger pending = new ListeningLedger();
        pending.advance("a", 3000, 1, 0, 1, 0);
        no(pending.restore(Collections.<ListeningLedger.Record>emptyList()), "empty restore preserves unqualified pending");
        pending.advance("a", 2000, 1, 0, 2, 0);
        row(pending, "a", 1, 5000, 2, 1, 0, 0, 0);
    }

    private static void invalidProgress() {
        ListeningLedger ledger = new ListeningLedger();
        double[] bad = {0, -1, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY,
                Double.MAX_VALUE, ListeningLedger.MAX_SAFE_INTEGER + 1d};
        for (double delta : bad) no(ledger.advance("a", delta, 1, 0, 1, 0), "invalid delta ignored " + delta);
        no(ledger.advance(null, 5000, 1, 0, 1, 0), "null key");
        no(ledger.advance("", 5000, 1, 0, 1, 0), "empty key");
        no(ledger.advance("a", 5000, -1, 0, 1, 0), "negative ticket");
        no(ledger.advance("a", 5000, 1, Double.NaN, 1, 0), "NaN duration");
        no(ledger.advance("a", 5000, 1, Double.POSITIVE_INFINITY, 1, 0), "infinite duration");
        no(ledger.advance("a", 5000, 1, 0, -1, 0), "negative timestamp");
        no(ledger.advance("a", 5000, 1, 0, Long.MAX_VALUE, 0), "unsafe timestamp");
        no(ledger.advance("a", 5000, 1, 0, 1, -1), "negative hour");
        no(ledger.advance("a", 5000, 1, 0, 1, 24), "invalid hour");
        eq(0, ledger.records().size(), "invalid calls create nothing");
        ledger.advance("a", 5000, 1, 0, 1, 0);
        ledger.advance("a", 1000, 1, 0, 2, 0);
        no(ledger.advance("b", Double.NaN, 2, 0, 3, 6), "invalid new ticket cannot switch/drain");
        row(ledger, "a", 1, 5000, 1, 1, 0, 0, 0);
        yes(ledger.flush(), "pending survived invalid new ticket");
        row(ledger, "a", 1, 6000, 1, 1, 0, 0, 0);
    }

    private static void invalidRecordsAndOverflow() {
        ListeningLedger ledger = new ListeningLedger();
        ledger.advance("a", 5000, 1, 0, 1, 0);
        ledger.advance("a", 1000, 1, 0, 2, 0);
        ListeningLedger.Record[] bad = {
            null, record(null, 0, 0, 0, 0, 0, 0, 0, 0),
            record("", 0, 0, 0, 0, 0, 0, 0, 0),
            record("x", -1, 0, 0, 0, 0, 0, 0, 0),
            record("x", 0, -1, 0, 0, 0, 0, 0, 0),
            record("x", 0, 0, -1, 0, 0, 0, 0, 0),
            record("x", 0, 0, 0, -1, 0, 0, 0, 0),
            record("x", 1, 0, 0, 0, 1, 0, 0, 0),
            record("x", 2, 0, 5000, 0, 1, 0, 0, 0),
            record("x", 0, 0, 5000, 0, -1, 0, 0, 0),
            record("x", Long.MAX_VALUE, 0, 1, 0, Long.MAX_VALUE, 0, 0, 0),
            record("x", 0, Long.MAX_VALUE, 0, 0, 0, 0, 0, 0),
            record("x", 0, 0, Long.MAX_VALUE, 0, 0, 0, 0, 0),
            new ListeningLedger.Record("x", 0, 0, 0, null),
            new ListeningLedger.Record("x", 0, 0, 0, new long[3]),
            record("x", 0, 0, 1, 0, ListeningLedger.MAX_SAFE_INTEGER, 1, 0, 0)
        };
        for (ListeningLedger.Record row : bad) {
            final List<ListeningLedger.Record> input = Collections.singletonList(row);
            rejects(new Runnable() { public void run() { ledger.restore(input); } }, "invalid restore rejected");
            rejects(new Runnable() { public void run() { ledger.hydrate(input); } }, "invalid hydrate rejected");
            rejects(new Runnable() { public void run() { ledger.importHistory(input); } }, "invalid import rejected");
        }
        rejects(new Runnable() { public void run() { ledger.hydrate(null); } }, "null list rejected");
        final ListeningLedger.Record valid = record("b", 1, 3, 5000, 0, 1, 0, 0, 0);
        rejects(new Runnable() { public void run() { ledger.restore(Arrays.asList(valid, valid)); } }, "duplicate keys rejected");
        rejects(new Runnable() { public void run() { ledger.restore(Arrays.asList(valid, bad[1])); } }, "all rows validated first");
        eq(null, ledger.get("b"), "failed imports cannot insert valid prefix");
        row(ledger, "a", 1, 5000, 1, 1, 0, 0, 0);
        yes(ledger.flush(), "failed restore did not drain progress");
        row(ledger, "a", 1, 6000, 1, 1, 0, 0, 0);

        long max = ListeningLedger.MAX_SAFE_INTEGER;
        ledger.hydrate(Collections.singletonList(record("max", max, 0, 1, max, 0, 0, 0, 0)));
        no(ledger.advance("max", 5000, 2, 0, 1, 0), "play overflow ignored atomically");
        row(ledger, "max", max, 1, 0, 0, 0, 0, 0);
        ledger.hydrate(Collections.singletonList(record("max", 1, 0, max - 5000, 0, 1, 0, 0, 0)));
        yes(ledger.advance("max", 5000, 1, 0, 1, 0), "safe integer boundary allowed");
        no(ledger.advance("max", 1, 1, 0, 2, 0), "pending flush overflow prevented");
        no(ledger.flush(), "overflowing progress was not retained");
        row(ledger, "max", 2, max, 1, 2, 0, 0, 0);
        ledger.hydrate(Collections.singletonList(record("max", max, 0, 1, 0, max, 0, 0, 0)));
        final ListeningLedger.Record historical = record("max", 1, 0, 0, 1, 0, 0, 0, 0);
        rejects(new Runnable() { public void run() { ledger.importHistory(Collections.singletonList(historical)); } },
                "import count overflow rejected");
        row(ledger, "max", max, 1, 0, max, 0, 0, 0);
    }

    private static ListeningLedger.Record record(String key, long plays, long last, long millis,
                                                 long legacy, long a, long b, long c, long d) {
        return new ListeningLedger.Record(key, plays, last, millis, new long[] {a, b, c, d}, legacy);
    }

    private static void row(ListeningLedger ledger, String key, long plays, long millis, long last,
                            long a, long b, long c, long d) {
        ListeningLedger.Record row = ledger.get(key);
        yes(row != null, "record exists: " + key);
        eq(plays, row.plays, "plays " + key);
        eq(millis, row.millis, "millis " + key);
        eq(last, row.last, "last " + key);
        yes(Arrays.equals(new long[] {a, b, c, d}, row.slots), "slots " + key + " " + Arrays.toString(row.slots));
    }

    private static void rejects(Runnable run, String message) {
        try { run.run(); } catch (IllegalArgumentException expected) { assertions++; return; }
        fail(message);
    }
    private static void yes(boolean value, String message) { if (!value) fail(message); assertions++; }
    private static void no(boolean value, String message) { yes(!value, message); }
    private static void eq(Object expected, Object actual, String message) {
        yes(expected == null ? actual == null : expected.equals(actual), message + ": expected " + expected + ", got " + actual);
    }
    private static void fail(String message) { throw new AssertionError(message); }
}

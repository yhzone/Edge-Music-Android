package zone.yby.edgemusic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Offline, fictional fixtures only; expectations follow Discovery.ets, not a second ranking implementation. */
public final class RecommendationTest {
    private static final long DAY = 86400000L;
    private static final long NOW = 1000 * DAY;
    private static int checks;
    private static int cases;
    private static int failures;

    public static void main(String[] args) {
        test("daily retains all four source lanes and ignores the taste profile", () -> {
            Entry n1 = n("n1"), n2 = n("n2"), o1 = o("o1"), o2 = o("o2");
            Entry en1 = n("en1"), en2 = n("en2"), eo1 = o("eo1"), eo2 = o("eo2");
            List<Entry> daily = list(o1, n1, local("ignored"), n2, o2);
            List<Entry> extras = list(eo1, en1, eo2, en2);
            Entry[] expected = {n1, o1, en1, eo1, n2, o2, en2, eo2};
            order(Recommendation.blendSongs(daily, extras, list(n2), "daily"), expected);
            order(mix(daily, extras, list(n2), "daily", history(row(n2, 999, NOW))), expected);
            order(mix(daily, extras, list(n2), "daily", history()), expected);
        });
        test("familiar interleaves known as the first lane, including local entries", () -> {
            Entry n1 = n("one"), n2 = n("two"), knownCopy = n("two"), local = local("saved");
            Entry o1 = o("one"), en = n("extra"), eo = o("extra");
            order(mix(list(n1, n2, o1), list(en, eo), list(local, knownCopy), "familiar", history()),
                local, n1, o1, en, eo, knownCopy);
        });
        test("familiar precedence applies per round, not to the entire known lane", () -> {
            Entry known = local("saved"), daily = n("same"), laterKnownCopy = n("same");
            order(Recommendation.blendSongs(list(daily), list(), list(known, laterKnownCopy), "familiar"),
                known, daily);
        });
        test("duplicates occupy their original lane slots and first encountered object wins", () -> {
            Entry first = n("same"), second = n("second"), omsp = o("same");
            Entry extraN = n("extra"), extraO = o("extra");
            order(Recommendation.blendSongs(list(first, n("same"), second, omsp),
                list(n("same"), extraN, o("same"), extraO), list(), "daily"),
                first, omsp, extraN, extraO, second);
        });
        test("identity includes provider, owner, kind and id, not title or artist", () -> {
            Entry a = n("same"), duplicate = song("netease", "", "songs", "same", "other", "other");
            Entry owner = song("netease", "other", "songs", "same", "", "");
            Entry kind = song("netease", "", "albums", "same", "", "");
            Entry provider = o("same");
            order(Recommendation.blendSongs(list(a, duplicate, owner, kind, provider), list(), list(), "daily"),
                a, provider, owner, kind);
        });
        test("fresh filters known identities but retains a different owner or provider", () -> {
            Entry old = n("saved"), changed = song("netease", "", "songs", "saved", "changed", "");
            Entry otherOwner = song("netease", "other", "songs", "saved", "", "");
            Entry otherProvider = o("saved"), fresh = n("new");
            order(mix(list(changed, fresh, otherOwner), list(otherProvider), list(old), "fresh", history()),
                otherProvider, fresh, otherOwner);
        });
        test("local and unsupported providers are absent from daily/extras lanes", () -> {
            Entry local = local("local"), unknown = song("future", "", "songs", "unknown", "", "");
            Entry a = n("a"), b = o("b");
            order(Recommendation.blendSongs(list(local, unknown, a), list(local, unknown, b), list(local), "daily"), a, b);
            order(Recommendation.blendSongs(list(local, a), list(unknown, b), list(local, unknown), "familiar"),
                local, a, b, unknown);
        });
        test("no-history fallback retains extras in fresh and familiar modes", () -> {
            Entry a = n("a"), b = o("b"), saved = local("saved");
            order(mix(list(a), list(b), list(saved), "fresh", history()), a, b);
            order(mix(list(a), list(b), list(saved), "familiar", null), saved, a, b);
        });
        test("the default-clock overload exposes the same daily and empty-history behavior", () -> {
            Entry a = n("a"), b = o("b");
            order(Recommendation.personalizedMix(list(a), list(b), list(), "daily", history()), a, b);
            order(Recommendation.personalizedMix(list(a), list(b), list(), "fresh", history()), a, b);
        });
        test("fresh excludes known and history, including zero-play records", () -> {
            Entry heard = n("heard"), saved = o("saved"), fresh = n("fresh"), zero = o("zero");
            order(mix(list(heard, fresh, saved), list(zero, n("heard")), list(saved), "fresh",
                history(row(heard, 3, NOW), row(zero, 0, NOW))), fresh);
        });
        test("familiar candidates include history followed by known before other lanes", () -> {
            Entry heard = local("heard"), saved = local("saved"), daily = n("daily"), extra = o("extra");
            order(mix(list(daily), list(extra), list(saved), "familiar", history(row(heard, 0, NOW))),
                heard, daily, extra, saved);
        });
        test("fresh ranks an artist match above an earlier unrelated candidate", () -> {
            Entry heard = song("local", "", "songs", "heard", "x", "Maker");
            Entry plain = n("plain"), match = song("netease", "", "songs", "match", "y", "Maker");
            order(mix(list(plain, match), list(), list(), "fresh", history(row(heard, 3, NOW))), match, plain);
        });
        test("Android slash-separated artists match each collaborator", () -> {
            Entry heard = song("local", "", "songs", "heard", "x", "One / Two");
            Entry plain = n("plain"), match = song("netease", "", "songs", "match", "y", "Two");
            order(mix(list(plain, match), list(), list(), "fresh", history(row(heard, 3, NOW))), match, plain);
        });
        test("artist affinity uses the maximum collaborator weight, not their sum", () -> {
            Entry heard = song("local", "", "songs", "heard", "x", "A / B");
            Entry first = song("netease", "", "songs", "first", "y", "A");
            Entry second = song("netease", "", "songs", "second", "z", "A / B");
            order(mix(list(first, second), list(), list(), "fresh", history(row(heard, 1, NOW))), first, second);
        });
        test("artist matching is case-sensitive and does not use subtitle as a fallback", () -> {
            Entry heard = song("local", "", "songs", "heard", "x", "Maker");
            Entry first = n("first"), second = song("netease", "", "songs", "second", "z", "maker");
            second.subtitle = "Maker";
            order(mix(list(first, second), list(), list(), "fresh", history(row(heard, 127, NOW))), first, second);
        });
        test("title matching lowercases and removes ECMAScript Unicode whitespace", () -> {
            Entry heard = song("local", "", "songs", "heard", "\ufeff A\u00a0B\u2003A\u2028B\u3000", "");
            Entry first = n("first"), second = song("netease", "", "songs", "second", "aB", "");
            order(mix(list(first, second), list(), list(), "fresh", history(row(heard, 3, NOW))), second, first);
        });
        test("title bigrams are unique instead of counting repetitions", () -> {
            Entry heard = song("local", "", "songs", "heard", "aaaaaa", "");
            Entry first = n("first"), second = song("netease", "", "songs", "second", "aaaaaa", "");
            order(mix(list(first, second), list(), list(), "fresh", history(row(heard, 1, NOW))), first, second);
        });
        test("title affinity averages weights over unique candidate bigrams", () -> {
            Entry heard = song("local", "", "songs", "heard", "abcde", "");
            Entry first = song("netease", "", "songs", "first", "ab", "");
            Entry second = song("netease", "", "songs", "second", "abcde", "");
            order(mix(list(first, second), list(), list(), "fresh", history(row(heard, 3, NOW))), first, second);
        });
        test("the title limit applies to both history and candidates after normalization", () -> {
            String prefix = String.join("", Collections.nCopies(64, "q"));
            Entry shortHistory = song("local", "", "songs", "heard", "xy", "");
            Entry first = n("first"), longCandidate = song("netease", "", "songs", "long", prefix + "xy", "");
            order(mix(list(first, longCandidate), list(), list(), "fresh", history(row(shortHistory, 1023, NOW))), first, longCandidate);
            Entry longHistory = song("local", "", "songs", "long-history", prefix + "xy", "");
            Entry shortCandidate = song("netease", "", "songs", "short", "xy", "");
            order(mix(list(first, shortCandidate), list(), list(), "fresh", history(row(longHistory, 1023, NOW))), first, shortCandidate);
        });
        test("history decay uses 30-day scaling and log2 of one plus plays", () -> {
            Entry old = n("old"), current = n("current");
            order(mix(list(), list(), list(), "familiar", history(row(old, 7, NOW - 60 * DAY), row(current, 3, NOW))),
                current, old);
        });
        test("future timestamps clamp age to zero", () -> {
            Entry current = n("current"), future = n("future");
            order(mix(list(), list(), list(), "familiar", history(row(current, 1, NOW), row(future, 1, NOW + 90 * DAY))),
                current, future);
        });
        test("equal scores preserve the original blend order across repeated calls", () -> {
            // Scores are exactly 1: 0*2+1, and (log2(2)/(1+90/30))*2+1/2.
            Entry first = n("first"), second = n("second");
            List<Recommendation.HistoryItem> rows = history(row(first, 0, NOW), row(second, 1, NOW - 90 * DAY));
            order(mix(list(), list(), list(), "familiar", rows), first, second);
            order(mix(list(), list(), list(), "familiar", rows), first, second);
        });
        test("the 101st history row is excluded from fresh but does not affect the taste profile", () -> {
            List<Recommendation.HistoryItem> rows = firstHundred();
            Entry beyond = song("netease", "", "songs", "beyond", "xy", "Beyond");
            rows.add(row(beyond, 1023, NOW));
            Entry first = n("first"), similar = song("netease", "", "songs", "similar", "xy", "Beyond");
            order(mix(list(beyond, first, similar), list(), list(), "fresh", rows), first, similar);
        });
        test("the 100th valid history row still contributes to the taste profile", () -> {
            List<Recommendation.HistoryItem> rows = firstHundred();
            Entry boundary = song("local", "", "songs", "boundary", "x", "Boundary");
            rows.set(99, row(boundary, 3, NOW));
            rows.add(0, null);
            rows.add(0, row(null, 3, NOW));
            Entry plain = n("plain"), matching = song("netease", "", "songs", "matching", "y", "Boundary");
            order(mix(list(plain, matching), list(), list(), "fresh", rows), matching, plain);
        });
        test("the 101st history row still enters familiar candidates with its repeat weight", () -> {
            List<Recommendation.HistoryItem> rows = firstHundred();
            Entry beyond = n("beyond");
            rows.add(row(beyond, 1023, NOW));
            List<Entry> result = mix(list(), list(), list(), "familiar", rows);
            check(result.size() == 101, "all history rows must remain candidates");
            check(result.get(0) == beyond, "repeat weights must not be limited to 100 rows");
            check(result.get(1) == rows.get(0).song, "unweighted history must retain order");
        });
        test("duplicate history identities overwrite repeat weight while keeping first candidate", () -> {
            Entry first = n("same"), laterCopy = n("same"), other = n("other");
            order(mix(list(), list(), list(), "familiar",
                history(row(first, 7, NOW), row(laterCopy, 0, NOW), row(other, 1, NOW))), other, first);
        });
        test("duplicate history rows still accumulate profile token weights", () -> {
            Entry h1 = song("local", "", "songs", "same", "ab", ""), h2 = song("local", "", "songs", "same", "ab", "");
            Entry plain = n("plain"), matching = song("netease", "", "songs", "matching", "ab", "");
            order(mix(list(plain, matching), list(), list(), "fresh", history(row(h1, 1, NOW), row(h2, 1, NOW))), matching, plain);
        });
        test("null containers and a null mode are accepted", () -> {
            order(Recommendation.blendSongs(null, null, null, null));
            for (String mode : list("daily", "fresh", "familiar", null)) {
                order(mix(null, null, null, mode, null));
            }
            Entry extra = n("extra");
            order(mix(null, list(extra), null, "daily", null), extra);
        });
        test("null songs and incomplete history records are skipped", () -> {
            Entry a = n("a"), b = o("b"), known = local("known");
            order(Recommendation.blendSongs(list(null, a), list(null, b), list(null, known), "familiar"), a, b, known);
            order(mix(list(null, a), list(null, b), list(null, known), "fresh",
                history(null, row(null, 1, NOW), row(known, 0, NOW))), a, b);
        });
        test("nullable title, artists and identity fields retain the actual Entry semantics", () -> {
            Entry a = song("netease", null, null, null, null, null), b = o("b");
            Entry heard = song("local", "", "songs", "heard", null, null);
            Entry noProvider = song(null, "", "songs", "ignored", null, null);
            order(mix(list(noProvider, a), list(b), null, "fresh", history(row(heard, 0, NOW))), a, b);
            check("[netease,null,null,null]".equals(a.identity()), "stub must copy Android null concatenation");
        });
        test("unknown modes retain the source's fallback behavior", () -> {
            Entry heard = local("heard"), first = n("first"), second = o("second");
            order(mix(list(first), list(second), list(heard), "other", history(row(heard, 0, NOW))), first, second);
        });
        test("inputs remain unchanged and outputs are independent mutable lists", () -> {
            Entry a = n("a"), b = o("b");
            List<Entry> daily = Collections.unmodifiableList(list(a));
            List<Entry> extras = Collections.unmodifiableList(list(b));
            List<Entry> known = Collections.unmodifiableList(list(a));
            List<Recommendation.HistoryItem> rows = Collections.unmodifiableList(history(row(a, 1, NOW)));
            List<Entry> result = mix(daily, extras, known, "familiar", rows);
            order(result, a, b);
            result.clear();
            order(daily, a);
            order(extras, b);
            order(known, a);
            check(rows.size() == 1 && rows.get(0).plays == 1, "history must be unchanged");
        });
        test("stub defaults and unescaped identity match the actual Android Entry", () -> {
            Entry defaults = new Entry();
            check("[netease,,songs,]".equals(defaults.identity()), "Android default identity");
            check("".equals(defaults.artistNames) && defaults.playable && defaults.duration == 0, "Android defaults");
            Entry first = song("netease", "a,b", "songs", "c", "", "");
            Entry collision = song("netease,a", "b", "songs", "c", "", "");
            check(first.identity().equals(collision.identity()), "document the existing unescaped identity limitation");
        });
        System.out.println("RecommendationTest: " + cases + " cases, " + checks + " assertions, " + failures + " failures");
        if (failures != 0) throw new AssertionError("Recommendation tests failed");
    }

    private static List<Recommendation.HistoryItem> firstHundred() {
        List<Recommendation.HistoryItem> rows = new ArrayList<>();
        for (int i = 0; i < 100; i++) rows.add(row(local("h" + i), 0, NOW));
        return rows;
    }

    private static void test(String name, Runnable body) {
        cases++;
        try { body.run(); }
        catch (AssertionError | RuntimeException error) {
            failures++;
            System.err.println("FAIL " + name + ": " + error);
        }
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static void order(List<Entry> actual, Entry... expected) {
        check(actual != null, "result must not be null");
        check(actual.size() == expected.length, "expected " + keys(Arrays.asList(expected)) + ", got " + keys(actual));
        for (int i = 0; i < expected.length; i++) {
            check(actual.get(i) == expected[i], "wrong object/order at " + i + ": expected " + keys(Arrays.asList(expected)) + ", got " + keys(actual));
        }
    }

    private static String keys(List<Entry> entries) {
        List<String> keys = new ArrayList<>();
        for (Entry entry : entries) keys.add(entry == null ? "null" : entry.identity());
        return keys.toString();
    }

    private static Entry n(String id) { return song("netease", "", "songs", id, "", ""); }
    private static Entry o(String id) { return song("omsp", "", "songs", id, "", ""); }
    private static Entry local(String id) { return song("local", "", "songs", id, "", ""); }
    private static Entry song(String provider, String owner, String kind, String id, String title, String artists) {
        Entry entry = new Entry(provider, owner, kind, id, title, "");
        entry.artistNames = artists;
        return entry;
    }
    private static Recommendation.HistoryItem row(Entry song, int plays, long last) {
        return new Recommendation.HistoryItem(song, plays, last);
    }
    private static List<Recommendation.HistoryItem> history(Recommendation.HistoryItem... rows) { return Arrays.asList(rows); }
    @SafeVarargs private static <T> List<T> list(T... items) {
        List<T> result = new ArrayList<>();
        for (T item : items) result.add(item);
        return result;
    }
    private static List<Entry> mix(List<Entry> daily, List<Entry> extras, List<Entry> known,
                                   String mode, List<Recommendation.HistoryItem> recent) {
        return Recommendation.personalizedMix(daily, extras, known, mode, recent, NOW);
    }
}

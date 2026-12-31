package zone.yby.edgemusic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Pure-Java port of Discovery.ets. All modes interleave daily NetEase, daily
 * OMSP, extra NetEase and extra OMSP lanes, preserving each lane's sequence.
 * Familiar prepends the known lane; fresh excludes known identities. Only
 * daily (or an empty history) skips the local taste ranking.
 *
 * Null lists are empty; null entries/history records are ignored. Identity
 * uses the actual Android Entry contract, and artistNames adapts Android's
 * slash-separated string to the original model's artist array.
 */
public final class Recommendation {
    // Java's default \\s omits whitespace that ECMAScript's /\\s/ includes.
    private static final Pattern WHITESPACE = Pattern.compile(
        "[\\s\\u00a0\\u1680\\u2000-\\u200a\\u2028\\u2029\\u202f\\u205f\\u3000\\ufeff]+");

    public static final class HistoryItem {
        public final Entry song;
        public final int plays;
        public final long last;
        public HistoryItem(Entry song, int plays, long last) {
            this.song = song; this.plays = plays; this.last = last;
        }
    }

    public static List<Entry> blendSongs(List<Entry> daily, List<Entry> extras,
                                         List<Entry> known, String mode) {
        known = orEmpty(known);
        Set<String> familiar = new HashSet<>();
        for (Entry song : known) if (song != null) familiar.add(song.identity());
        Set<String> seen = new HashSet<>();
        List<Entry> pool = new ArrayList<>();
        List<List<Entry>> groups = new ArrayList<>();
        groups.add(filter(daily, "netease"));
        groups.add(filter(daily, "omsp"));
        groups.add(filter(extras, "netease"));
        groups.add(filter(extras, "omsp"));
        if ("familiar".equals(mode)) groups.add(0, known);
        int count = 0;
        for (List<Entry> group : groups) count = Math.max(count, group.size());
        for (int i = 0; i < count; i++) {
            for (List<Entry> group : groups) {
                if (i >= group.size()) continue;
                Entry song = group.get(i);
                if (song == null) continue;
                String key = song.identity();
                if (seen.contains(key) || ("fresh".equals(mode) && familiar.contains(key))) continue;
                seen.add(key); pool.add(song);
            }
        }
        return pool;
    }

    private static List<Entry> filter(List<Entry> list, String provider) {
        List<Entry> out = new ArrayList<>();
        if (list == null) return out;
        for (Entry e : list) if (e != null && provider.equals(e.provider)) out.add(e);
        return out;
    }

    private static List<String> terms(String title) {
        String text = title == null ? "" : WHITESPACE.matcher(title.toLowerCase(java.util.Locale.ROOT)).replaceAll("");
        if (text.length() > 64) text = text.substring(0, 64);
        Set<String> set = new LinkedHashSet<>();
        for (int i = 1; i < text.length(); i++) set.add(text.substring(i - 1, i + 1));
        return new ArrayList<>(set);
    }

    /** Same default clock as Discovery.personalizedMix; use the explicit-now overload in tests. */
    public static List<Entry> personalizedMix(List<Entry> daily, List<Entry> extras,
                                             List<Entry> known, String mode,
                                             List<HistoryItem> recent) {
        return personalizedMix(daily, extras, known, mode, recent, System.currentTimeMillis());
    }

    public static List<Entry> personalizedMix(List<Entry> daily, List<Entry> extras,
                                             List<Entry> known, String mode,
                                             List<HistoryItem> recent, long now) {
        if ("daily".equals(mode) || recent == null || recent.isEmpty()) {
            return blendSongs(daily, extras, known, mode);
        }
        Map<String, Double> weights = new LinkedHashMap<>();
        Map<String, Double> artists = new LinkedHashMap<>();
        Map<String, Double> tokens = new LinkedHashMap<>();
        List<Entry> history = new ArrayList<>();
        for (HistoryItem row : recent) {
            if (row == null || row.song == null) continue;
            double age = Math.max(0d, (double) now - row.last) / 86400000d;
            double weight = (Math.log(row.plays + 1d) / Math.log(2d)) / (1d + age / 30d);
            weights.put(row.song.identity(), weight);
            history.add(row.song);
            if (history.size() > 100) continue;
            if (row.song.artistNames != null) {
                for (String name : row.song.artistNames.split("\\s*/\\s*")) {
                    if (!name.isEmpty()) artists.put(name, get(artists, name) + weight);
                }
            }
            for (String term : terms(row.song.title)) tokens.put(term, get(tokens, term) + weight);
        }
        List<Entry> historyAndKnown = new ArrayList<>(history);
        historyAndKnown.addAll(orEmpty(known));
        List<Entry> candidates = blendSongs(daily, extras, historyAndKnown, mode);
        final class Weighted { final Entry song; final double score; Weighted(Entry s, double v) { song = s; score = v; } }
        List<Weighted> ranked = new ArrayList<>();
        int index = 0;
        for (Entry song : candidates) {
            double artist = 0;
            if (song.artistNames != null) for (String name : song.artistNames.split("\\s*/\\s*"))
                artist = Math.max(artist, get(artists, name));
            List<String> words = terms(song.title);
            double match = 0;
            for (String term : words) match += get(tokens, term);
            double affinity = Math.log(artist + 1d) / Math.log(2d) +
                (Math.log(1d + match / Math.max(1, words.size())) / Math.log(2d)) * 0.4d;
            double repeats = get(weights, song.identity());
            double score = repeats * 2d + affinity + 1d / (index + 1);
            ranked.add(new Weighted(song, score));
            index++;
        }
        // Collections.sort is stable, matching Array.sort when scores are equal.
        Collections.sort(ranked, new java.util.Comparator<Weighted>() {
            @Override public int compare(Weighted a, Weighted b) { return Double.compare(b.score, a.score); }
        });
        List<Entry> result = new ArrayList<>();
        for (Weighted row : ranked) result.add(row.song);
        return result;
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? Collections.<T>emptyList() : list;
    }

    private static double get(Map<String, Double> map, String key) {
        Double value = map.get(key);
        return value == null ? 0d : value;
    }
}

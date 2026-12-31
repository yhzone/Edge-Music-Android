package zone.yby.edgemusic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Core music/Lyrics.ets cue parser and edition/auxiliary merger; no Android dependency. */
public final class LyricParser {
    private static final double MAX_SAFE_INTEGER = 9007199254740991d;
    // ECMAScript WhiteSpace + LineTerminator (Java trim/\\s use a different set).
    private static final String SPACE = "[\\u0009-\\u000D\\u0020\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]";
    private static final Pattern TRIM = Pattern.compile("^" + SPACE + "+|" + SPACE + "+$");
    private static final Pattern ZERO_WIDTH = Pattern.compile("[\\u200B-\\u200F\\uFEFF]");
    private static final Pattern OFFSET = Pattern.compile("\\[offset:" + SPACE + "*([+-]?\\d+)\\]", Pattern.CASE_INSENSITIVE);
    private static final Pattern YRC = Pattern.compile("^\\[(\\d+),(\\d+)\\]");
    private static final Pattern HEAD = Pattern.compile("^(?:\\[\\d+:\\d{1,2}(?:[.:]\\d+)?\\])+");
    private static final Pattern STAMP = Pattern.compile("\\[(\\d+:\\d{1,2}(?:[.:]\\d+)?)\\]");
    private static final Pattern ABSOLUTE = Pattern.compile("<(\\d+:\\d{1,2}(?:\\.\\d+)?)>");
    private static final Pattern RELATIVE = Pattern.compile("\\((\\d+)\\)");
    private static final Pattern WORD_DURATION = Pattern.compile("\\((\\d+),(\\d+),\\d+\\)");
    private static final Pattern QRC_DURATION = Pattern.compile("\\((\\d+),(\\d+)\\)");
    private static final Pattern META = Pattern.compile("^\\[(?:ar|ti|al|by|offset|kana|tool|length|re|ve|id|hash|sign|qq|language|artist|album|author):", Pattern.CASE_INSENSITIVE);
    private static final Pattern CREDIT = Pattern.compile(
        "^(?:作[词詞曲]|[词詞曲]|[编編]曲|[词詞]曲|填[词詞]|[译譯][词詞]|[译譯]者|作[词詞]人|作曲人|制作人?|製作人?|制作统筹|混音(?:师)?|母带(?:工程师)?|录音(?:师|室)?|和声(?:编写)?|演唱|原唱|歌手|专辑|歌曲|发行|出品(?:人|方)?|监制|音乐总监|版权(?:所有)?|企划|策划|吉他|贝斯|鼓|键盘|弦乐|歌词(?:制作|提供|编辑|翻译)?|翻译|音译|人声|配唱制作人|OP|SP|ISRC)" + SPACE + "*[:：]", Pattern.CASE_INSENSITIVE);
    private static final Pattern CREDIT_ENGLISH = Pattern.compile(
        "^(?:lyrics?(?:" + SPACE + "+by)?|written by|composed by|composer|lyricist|arranged by|produced by|producer|music by|mixed by|mastered by|recorded by|vocals?|copyright|artist|album|title|translation|translated by|作詞|編曲|唄)" + SPACE + "*[:：]", Pattern.CASE_INSENSITIVE);
    private static final Pattern NOTICE = Pattern.compile(
        "^(?:未经(?:著作权人|版权方|许可方)?(?:授权|许可)|本歌曲来自|(?:本歌词由|歌词提供[：:]?)" + SPACE + "*(?:QQ音乐|酷狗音乐|酷我音乐|网易云音乐)|(?:QQ音乐|酷狗音乐|酷我音乐|网易云音乐)" + SPACE + "*(?:独家|提供|出品)|[©℗]" + SPACE + "*\\d{4})", Pattern.CASE_INSENSITIVE);
    private static final Pattern PHRASE_PUNCTUATION = Pattern.compile("['’.,!?，。！？]|" + SPACE);
    private static final Pattern MASK = Pattern.compile("\\*{2,}");
    private static final Comparator<Line> BY_START = new Comparator<Line>() {
        @Override public int compare(Line left, Line right) { return Long.compare(left.start, right.start); }
    };

    public static final class Word {
        public long start, end;
        public String text;
        public Word(long start, long end, String text) { this.start = start; this.end = end; this.text = text; }
    }

    public static final class Line {
        public long start, end;
        public String text = "", translation = "", phonetic = "";
        public final List<Word> words = new ArrayList<>();
        public Line(long start, String text) { this.start = start; this.text = text; this.end = -1; }
    }

    public static final class LyricText {
        public String normal = "", wordforword = "", wordTranslation = "", wordTransliteration = "";
        public String translation = "", transliteration = "";
    }

    private LyricParser() { }

    private static String trim(String text) { return TRIM.matcher(text).replaceAll(""); }

    private static boolean isCredit(String text) {
        String label = trim(ZERO_WIDTH.matcher(text).replaceAll(""));
        return META.matcher(label).find() || CREDIT.matcher(label).find()
                || CREDIT_ENGLISH.matcher(label).find() || NOTICE.matcher(label).find();
    }

    private static double number(String value) {
        try { return Double.parseDouble(value); }
        catch (NumberFormatException ignored) { return Double.NaN; }
    }

    private static boolean safe(double value) {
        return Double.isFinite(value) && Math.abs(value) <= MAX_SAFE_INTEGER && Math.floor(value) == value;
    }

    private static double millis(String stamp) {
        // Core permits mm:ss:fff as an alternative decimal timestamp, and rounds to ms.
        int colon = stamp.indexOf(':');
        String seconds = stamp.substring(colon + 1).replace(':', '.');
        return number(stamp.substring(0, colon)) * 60000d + Math.floor(number(seconds) * 1000d + .5d);
    }

    private static Line cue(long start, long end, String text) {
        Line line = new Line(Math.max(0, start), text); line.end = end; return line;
    }

    private static Line timed(long start, long end, String body, double offset, boolean relative) {
        return timed(start, end, body, offset, relative, true);
    }

    private static Line timed(long start, long end, String body, double offset, boolean relative, boolean qrcEnabled) {
        boolean absolute = body.startsWith("<");
        Matcher qrcMatcher = QRC_DURATION.matcher(body);
        boolean qrc = qrcEnabled && !absolute && !relative && qrcMatcher.find() && qrcMatcher.start() > 0;
        Line line = cue(start, end, body);
        if (qrc) {
            qrcMatcher.reset();
            boolean qrcAbsolute = qrcMatcher.find() && number(qrcMatcher.group(1)) >= start;
            qrcMatcher.reset();
            long previous = start;
            boolean valid = true;
            StringBuilder text = new StringBuilder();
            int lastEnd = 0;
            while (qrcMatcher.find()) {
                String part = body.substring(lastEnd, qrcMatcher.start());
                double at = number(qrcMatcher.group(1)) + (qrcAbsolute ? offset : start);
                double until = at + number(qrcMatcher.group(2));
                if (!safe(at) || at < previous || (end >= 0 && at > end) || !safe(until)) valid = false;
                if (!part.isEmpty()) {
                    line.words.add(new Word(safe(at) ? (long)at : 0, safe(until) ? (long)until : -1, part));
                    text.append(part);
                }
                previous = safe(at) ? (long)at : previous;
                lastEnd = qrcMatcher.end();
            }
            String tail = body.substring(lastEnd);
            if (!tail.isEmpty()) {
                if (!line.words.isEmpty()) {
                    Word last = line.words.get(line.words.size() - 1);
                    last.text += tail;
                }
                text.append(tail);
            }
            line.text = trim(text.toString());
            if (!valid) line.words.clear();
            return line;
        }
        Matcher pattern = (absolute ? ABSOLUTE : relative ? RELATIVE : WORD_DURATION).matcher(body);
        if (!pattern.find() || pattern.start() != 0) return line;
        double previous = start;
        boolean valid = true;
        StringBuilder text = new StringBuilder();
        do {
            double at;
            if (absolute) at = millis(pattern.group(1)) + offset;
            else if (relative) at = number(pattern.group(1)) + start;
            else at = number(pattern.group(1)) + offset;
            double until = !absolute && !relative ? at + number(pattern.group(2)) : -1;
            int from = pattern.end();
            boolean next = pattern.find();
            String part = body.substring(from, next ? pattern.start() : body.length());
            if (!safe(at) || at < previous || (end >= 0 && at > end) || (until != -1 && !safe(until))) valid = false;
            Word last = line.words.isEmpty() ? null : line.words.get(line.words.size() - 1);
            if (last != null && last.end < 0 && safe(at)) last.end = (long) at;
            if (!part.isEmpty()) {
                // Invalid timing still contributes its literal text, as Core.timed does.
                line.words.add(new Word(safe(at) ? (long) at : 0, safe(until) ? (long) until : -1, part));
                text.append(part);
            } else if (!next && valid) {
                line.end = (long) at;
            }
            previous = at;
            if (!next) break;
        } while (true);
        line.text = trim(text.toString());
        if (!valid) line.words.clear();
        return line;
    }

    /** Backward compatible plain-LRC entry point; enhanced formats are also recognized. */
    public static List<Line> parse(String input) { return parseCues(input, false); }

    public static List<Line> parseCues(String input, boolean relative) { return parseCues(input, relative, true); }

    /** Core-compatible parser without Android's extra QRC 2-tuple extension. */
    public static List<Line> parseCuesCore(String input, boolean relative) { return parseCues(input, relative, false); }

    private static List<Line> parseCues(String input, boolean relative, boolean qrcEnabled) {
        List<Line> rows = new ArrayList<>();
        if (input == null || input.isEmpty()) return rows;
        Matcher offsetMatch = OFFSET.matcher(input);
        double offset = offsetMatch.find() ? number(offsetMatch.group(1)) : 0;
        for (String source : input.split("\\r?\\n", -1)) {
            String raw = trim(source);
            if (raw.startsWith("{")) continue;
            Matcher yrc = YRC.matcher(raw);
            if (yrc.find()) {
                double start = number(yrc.group(1)) + offset;
                double end = start + number(yrc.group(2));
                // Core does not guard YRC header ranges; reject unrepresentable times rather
                // than saturating Java long or propagating Infinity into a renderer/seek.
                if (safe(start) && safe(end)) rows.add(timed((long) start, (long) end,
                        raw.substring(yrc.end()), offset, false, qrcEnabled));
                continue;
            }
            Matcher head = HEAD.matcher(raw);
            if (!head.find()) continue;
            String body = trim(raw.substring(head.end()));
            Matcher tags = STAMP.matcher(head.group());
            while (tags.find()) {
                double start = millis(tags.group(1)) + offset;
                if (!safe(start)) continue;
                rows.add(relative || body.startsWith("<") ? timed((long) start, -1, body, offset, relative, qrcEnabled)
                        : cue((long) start, -1, body));
            }
        }
        List<Line> clean = new ArrayList<>();
        for (Line line : rows) if (!isCredit(line.text)) clean.add(line);
        Collections.sort(clean, BY_START); // Stable for duplicate timestamps, like JS Array.sort.
        capEnds(clean); // Empty cues bound their predecessor before being removed.
        List<Line> result = new ArrayList<>();
        for (Line line : clean) if (!line.text.isEmpty()) result.add(line);
        return result;
    }

    private static void capEnds(List<Line> lines) {
        for (int i = 0; i + 1 < lines.size(); i++) {
            Line line = lines.get(i);
            long next = lines.get(i + 1).start;
            if (line.end < 0 || line.end > next) line.end = next;
        }
    }

    private static boolean samePhrase(String a, String b) {
        String left = PHRASE_PUNCTUATION.matcher(a.toLowerCase(Locale.ROOT)).replaceAll("");
        String right = PHRASE_PUNCTUATION.matcher(b.toLowerCase(Locale.ROOT)).replaceAll("");
        if (left.equals(right)) return true;
        String masked = left.contains("**") ? left : right;
        String plain = masked.equals(left) ? right : left;
        String[] parts = MASK.split(masked, -1);
        return parts.length == 2 && parts[0].length() + parts[1].length() >= 4
                && plain.length() > parts[0].length() + parts[1].length()
                && plain.startsWith(parts[0]) && plain.endsWith(parts[1]);
    }

    private static List<Line> mergeLines(List<Line> normal, List<Line> real, boolean preserveNormalDisplay) {
        List<Line> lines = new ArrayList<>(real);
        int first = 0;
        for (Line row : normal) {
            while (first < real.size() && real.get(first).start < row.start - 1800) first++;
            int best = -1;
            boolean phrase = false;
            for (int i = first; i < real.size() && real.get(i).start <= row.start + 1800; i++) {
                if (best >= 0 && Math.abs(real.get(i).start - row.start) >= Math.abs(real.get(best).start - row.start)) continue;
                if (samePhrase(row.text, real.get(i).text)) { best = i; phrase = true; }
            }
            if (best < 0) {
                int index = previousStart(real, row.start);
                if (index >= 0) {
                    Line line = real.get(index);
                    if (line.words.isEmpty()) {
                        if (line.start == row.start) best = index;
                    } else {
                        Word last = line.words.get(line.words.size() - 1);
                        if (line.start == row.start || row.start < Math.max(last.start, last.end)) best = index;
                    }
                }
            }
            if (best < 0) lines.add(row);
            else {
                Line target = real.get(best);
                if (phrase && preserveNormalDisplay) reconcileDisplayText(target, row);
                if (target.translation.isEmpty()) target.translation = row.translation;
                if (target.phonetic.isEmpty()) target.phonetic = row.phonetic;
                first = Math.max(first, best + 1);
            }
        }
        Collections.sort(lines, BY_START);
        return lines;
    }

    /** Preserve normal-LRC spacing/punctuation while retaining YRC word timings when alignable. */
    private static void reconcileDisplayText(Line target, Line normal) {
        if (normal == null || target == null || target.words.isEmpty()) return;
        String display = trim(normal.text);
        if (display.isEmpty() || display.equals(target.text)) return;
        List<String> tokens = whitespaceTokens(display);
        if (tokens.size() == target.words.size()) {
            for (int i = 0; i < tokens.size(); i++) target.words.get(i).text = tokens.get(i);
            target.text = display;
            return;
        }
        int targetChars = 0;
        for (Word word : target.words) targetChars += nonSpaceCount(word.text);
        int normalChars = nonSpaceCount(display);
        if (targetChars == 0 || targetChars != normalChars) {
            target.text = display; target.words.clear(); return;
        }
        int pos = 0;
        for (Word word : target.words) {
            int need = nonSpaceCount(word.text), start = pos;
            while (pos < display.length() && need > 0) {
                if (!isSpace(display.charAt(pos))) need--;
                pos++;
            }
            if (need > 0) { target.text = display; target.words.clear(); return; }
            word.text = display.substring(start, pos);
        }
        if (pos < display.length() && !target.words.isEmpty()) {
            Word last = target.words.get(target.words.size() - 1);
            last.text += display.substring(pos);
        }
        target.text = display;
    }

    private static List<String> whitespaceTokens(String text) {
        List<String> tokens = new ArrayList<>();
        int i = 0;
        while (i < text.length()) {
            int start = i;
            while (i < text.length() && isSpace(text.charAt(i))) i++;
            if (i >= text.length()) {
                if (!tokens.isEmpty()) tokens.set(tokens.size() - 1, tokens.get(tokens.size() - 1) + text.substring(start));
                break;
            }
            while (i < text.length() && !isSpace(text.charAt(i))) i++;
            tokens.add(text.substring(start, i));
        }
        return tokens;
    }

    private static int nonSpaceCount(String text) {
        if (text == null) return 0;
        int count = 0;
        for (int i = 0; i < text.length(); i++) if (!isSpace(text.charAt(i))) count++;
        return count;
    }

    private static boolean isSpace(char ch) {
        return Character.isWhitespace(ch) || Character.isSpaceChar(ch);
    }

    private static List<Line> align(List<Line> lines, List<Line> extra, boolean phonetic) {
        List<Line> unmatched = new ArrayList<>();
        int i = 0;
        long distance = Long.MAX_VALUE;
        for (Line row : extra) {
            while (i + 1 < lines.size() && Math.abs(lines.get(i + 1).start - row.start)
                    < Math.abs(lines.get(i).start - row.start)) { i++; distance = Long.MAX_VALUE; }
            if (lines.isEmpty() || Math.abs(lines.get(i).start - row.start) > 400) { unmatched.add(row); continue; }
            long delta = Math.abs(lines.get(i).start - row.start);
            if (delta >= distance) continue;
            Line target = lines.get(i);
            if (distance == Long.MAX_VALUE && !(phonetic ? target.phonetic : target.translation).isEmpty()) continue;
            distance = delta;
            if (phonetic) target.phonetic = row.text; else target.translation = row.text;
        }
        return unmatched;
    }

    /** Retained legacy API; now uses the original nearest-within-400ms auxiliary rule. */
    public static void attachAux(List<Line> base, List<Line> extra, boolean phonetic) {
        if (base != null && extra != null) align(base, extra, phonetic);
    }

    public static List<Line> build(LyricText input) { return build(input, true); }

    /** Exact Core-compatible merge, used by differential tests; app display uses build(). */
    public static List<Line> buildCore(LyricText input) { return build(input, false); }

    private static List<Line> build(LyricText input, boolean preserveNormalDisplay) {
        if (input == null) return new ArrayList<>();
        List<Line> normal = parseCues(input.normal, false, preserveNormalDisplay);
        List<Line> enhanced = parseCues(input.wordforword, true, preserveNormalDisplay);
        if (preserveNormalDisplay) {
            for (Line line : enhanced) {
                if (line.words.size() == 1 && line.words.get(0).end <= line.words.get(0).start) {
                    line.words.clear();
                }
            }
        }
        List<Line> real = new ArrayList<>();
        for (Line line : enhanced) if (!line.words.isEmpty()) real.add(line);
        List<Line> translated = align(normal, parseCues(input.translation, false, preserveNormalDisplay), false);
        List<Line> phonetic = align(normal, parseCues(input.transliteration, false, preserveNormalDisplay), true);
        List<Line> timed = !real.isEmpty() ? real : !normal.isEmpty() ? normal : enhanced;
        align(timed, parseCues(input.wordTranslation, false, preserveNormalDisplay), false);
        align(timed, parseCues(input.wordTransliteration, false, preserveNormalDisplay), true);
        List<Line> lines;
        if (!real.isEmpty()) {
            List<Line> fallback = normal;
            if (normal.isEmpty()) {
                fallback = new ArrayList<>();
                for (Line line : enhanced) if (line.words.isEmpty()) fallback.add(line);
            }
            lines = mergeLines(fallback, real, preserveNormalDisplay);
        } else lines = timed;
        capEnds(lines);
        align(lines, translated, false);
        align(lines, phonetic, true);
        if (!lines.isEmpty() && lines.get(0).start > 400 && lines.get(0).start <= 1800) {
            Line first = lines.get(0);
            if (first.translation.isEmpty() && !translated.isEmpty() && translated.get(0).start == 0) first.translation = translated.get(0).text;
            if (first.phonetic.isEmpty() && !phonetic.isEmpty() && phonetic.get(0).start == 0) first.phonetic = phonetic.get(0).text;
        }
        return lines;
    }

    private static int previousStart(List<Line> lines, long position) {
        int low = 0, high = lines.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (lines.get(mid).start <= position) low = mid + 1; else high = mid;
        }
        return low - 1;
    }

    /** Exact active interval, unlike the display-only heldCue fallback. */
    public static int lineAt(List<Line> lines, long position) {
        if (lines == null) return -1;
        int index = previousStart(lines, position);
        return index >= 0 && lines.get(index).end >= 0 && position >= lines.get(index).end ? -1 : index;
    }

    /** Last nonblank cue remains available during a gap, without changing its exact timings. */
    public static Line heldCue(List<Line> lines, long position) {
        if (lines == null) return null;
        for (int i = previousStart(lines, position); i >= 0; i--) if (!trim(lines.get(i).text).isEmpty()) return lines.get(i);
        return null;
    }

    public static String standardLyrics(List<Line> lines) {
        StringBuilder output = new StringBuilder();
        if (lines == null) return "";
        for (Line line : lines) {
            if (output.length() > 0) output.append('\n');
            output.append(String.format(Locale.US, "[%02d:%02d.%03d]", line.start / 60000,
                    line.start / 1000 % 60, line.start % 1000));
            output.append(line.text.replaceAll("[\\r\\n]+", " "));
        }
        return output.toString();
    }

    public static String formatMillis(long ms) {
        long seconds = Math.max(0, ms) / 1000;
        return String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60);
    }
}

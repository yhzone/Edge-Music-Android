import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import zone.yby.edgemusic.LyricParser;
import zone.yby.edgemusic.LyricParser.Line;
import zone.yby.edgemusic.LyricParser.LyricText;
import zone.yby.edgemusic.LyricParser.Word;
import zone.yby.edgemusic.SweepTiming;

/** Invented tokens only: no catalog, song, real lyrics, Android or network dependencies. */
public final class LyricParserTest {
    private static int checks;
    private static void eq(long expected, long actual) {
        checks++;
        if (expected != actual) throw new AssertionError("check " + checks + ": " + expected + " != " + actual);
    }
    private static void eq(String expected, String actual) {
        checks++;
        if (!expected.equals(actual)) throw new AssertionError("check " + checks + ": " + expected + " != " + actual);
    }
    private static void yes(boolean condition) {
        checks++;
        if (!condition) throw new AssertionError("check " + checks);
    }
    private static Line first(String text, boolean relative) {
        List<Line> lines = LyricParser.parseCues(text, relative);
        yes(!lines.isEmpty()); return lines.get(0);
    }
    private static LyricText input(String normal, String enhanced, String translation, String phonetic,
                                   String wordTranslation, String wordPhonetic) {
        LyricText text = new LyricText();
        text.normal = normal; text.wordforword = enhanced; text.translation = translation;
        text.transliteration = phonetic; text.wordTranslation = wordTranslation;
        text.wordTransliteration = wordPhonetic; return text;
    }

    private static void plainCues() {
        eq(0, LyricParser.parse(null).size()); eq(0, LyricParser.parse("").size());
        eq(0, LyricParser.parse("plain token\n[title:box]\n{\"x\":1}").size());
        List<Line> lines = LyricParser.parse("[00:03]C\r\n[00:01.2345][00:02:25]A\n[00:04.9995]D");
        eq(4, lines.size()); eq(1235, lines.get(0).start); eq(2250, lines.get(0).end);
        eq(2250, lines.get(1).start); eq(3000, lines.get(2).start); eq(5000, lines.get(3).start);
        eq(-1, lines.get(3).end); eq("A", lines.get(1).text);
        lines = LyricParser.parse("[offset: -1500]\n[00:01] A \n[00:02] B");
        eq(0, lines.get(0).start); eq(500, lines.get(1).start); eq("A", lines.get(0).text);
        lines = LyricParser.parse("[offset:+125]\n[00:01]A\n[offset:-100]\n[00:02]B");
        eq(1125, lines.get(0).start); eq(2125, lines.get(1).start);
        lines = LyricParser.parse("[00:01]A\n[00:02] \n[00:05]B");
        eq(2, lines.size()); eq(2000, lines.get(0).end);
        eq(-1, LyricParser.lineAt(lines, 3000)); yes(LyricParser.heldCue(lines, 3000) == lines.get(0));
        eq(-1, LyricParser.lineAt(lines, 999)); yes(LyricParser.heldCue(lines, 999) == null);
        eq(0, LyricParser.lineAt(lines, 1999)); eq(-1, LyricParser.lineAt(lines, 2000));
        eq(1, LyricParser.lineAt(lines, Long.MAX_VALUE));
        lines = LyricParser.parse("[00:01]A\n[00:01]B\n[00:02]C");
        eq(1000, lines.get(0).end); eq(1, LyricParser.lineAt(lines, 1000));
        eq("A", lines.get(0).text); eq("B", lines.get(1).text);
        eq("A", first("\uFEFF\u2000[00:01]\u00A0A\u3000", false).text);
        eq(99000, first("[00:99]A", false).start);
    }

    private static void credits() {
        String[] labels = {"作词", "作詞", "作曲人", "製作人", "制作统筹", "吉他", "贝斯", "鼓", "键盘", "弦乐",
            "歌词提供", "翻译", "音译", "版权所有", "配唱制作人", "ISRC", "OP", "SP", "唄", "作詞", "編曲",
            "lyrics by", "MUSIC BY", "translation", "translated by", "recorded by", "title"};
        for (String label : labels) {
            List<Line> lines = LyricParser.parse("[00:01]A\n[00:02]\u200B" + label + "：X\n[00:03]B");
            eq(2, lines.size()); eq(3000, lines.get(0).end);
        }
        for (String notice : new String[] {"未经授权", "未经著作权人许可", "本歌曲来自X", "本歌词由 网易云音乐", "歌词提供：QQ音乐",
                "酷狗音乐 独家", "© 2024 X", "℗2025 X", "[ar:X]", "[ti:X]", "[offset:10]"}) {
            eq(0, LyricParser.parse("[00:00]" + notice).size());
        }
        eq(1, LyricParser.parse("[00:01]title token").size());
        eq(1, LyricParser.parse("[00:01]A 作词：X").size());
        eq(1, LyricParser.parse("[00:01][title:X]").size()); // Deliberately not a Core metadata tag.
        eq(0, LyricParser.parseCues("[1000,1000](1000,200,0)作(1200,200,0)词：X", false).size());
    }

    private static void timedWords() {
        Line line = first("[00:01]<00:01.10>A<00:01.50> B<00:02.00>", false);
        eq("A B", line.text); eq(2000, line.end); eq(2, line.words.size());
        eq(1100, line.words.get(0).start); eq(1500, line.words.get(0).end);
        eq(" B", line.words.get(1).text); eq(2000, line.words.get(1).end);
        line = first("[offset:200]\n[00:01]<00:01>A<00:02>B", false);
        eq(1200, line.start); eq(1200, line.words.get(0).start); eq(-1, line.words.get(1).end);
        line = first("[00:01](0)A(125) B(500)", true);
        eq("A B", line.text); eq(1000, line.words.get(0).start); eq(1125, line.words.get(0).end);
        eq(1500, line.end); eq(1500, line.words.get(1).end);
        line = first("[00:01](0)A(125) B", false);
        eq("(0)A(125) B", line.text); eq(0, line.words.size());
        line = first("[1000,800](1000,100,0)A(1300,200,7)B", true);
        eq(1000, line.start); eq(1800, line.end); eq(1100, line.words.get(0).end);
        eq(1300, line.words.get(1).start); eq(1500, line.words.get(1).end);
        line = first("[offset:100]\n[1000,800](1000,100,0)A", false);
        eq(1100, line.start); eq(1900, line.end); eq(1100, line.words.get(0).start);
        line = first("[00:01]prefix<00:02>A", false);
        eq("prefix<00:02>A", line.text); eq(0, line.words.size());
        line = first("[1000,800] (1000,100,0)A", false);
        eq(" (1000,100,0)A", line.text); eq(0, line.words.size());
        line = first("[00:01]<00:02>A<00:01.5>B", false);
        eq("AB", line.text); eq(0, line.words.size());
        line = first("[1000,100](1500,20,0)A", false);
        eq("A", line.text); eq(0, line.words.size());
        line = first("[00:01](0)A(0)B(300)", true);
        eq(2, line.words.size()); eq(1000, line.words.get(0).end); eq(1300, line.end);
        line = first("[00:01]<00:01><00:02>A", false);
        eq(1, line.words.size()); eq(2000, line.words.get(0).start);
        List<Line> lines = LyricParser.parseCues("[1000,4000](1000,3500,0)A\n[00:02]\n[00:03]B", true);
        eq(2, lines.size()); eq(2000, lines.get(0).end);
        eq(4500, lines.get(0).words.get(0).end); // Core caps cue end, not individual words.
    }

    private static void alignAndBuild() {
        LyricText source = input("[00:01]A\n[00:03]B", "", "[00:00.600]far\n[00:01.100]near\n[00:01.200]later\n[00:03.401]miss", "[00:03.400]phon", "", "");
        List<Line> lines = LyricParser.build(source);
        eq(2, lines.size()); eq("near", lines.get(0).translation); eq("", lines.get(1).translation);
        eq("phon", lines.get(1).phonetic);
        List<Line> base = LyricParser.parse("[00:01]A\n[00:02]B");
        LyricParser.attachAux(base, LyricParser.parse("[00:01.500]tie"), false);
        eq("", base.get(0).translation); // 500ms misses either side.
        eq("", base.get(1).translation);
        base = LyricParser.parse("[00:01]A\n[00:01.800]B");
        LyricParser.attachAux(base, LyricParser.parse("[00:01.400]tie"), false);
        eq("tie", base.get(0).translation); eq("", base.get(1).translation);
        base.get(0).translation = "existing";
        LyricParser.attachAux(base, LyricParser.parse("[00:01]replacement"), false);
        eq("existing", base.get(0).translation);

        source = input("[00:01.000]Alfa, beta!\n[00:03]Gamma", "[1100,800](1100,300,0)ALFA (1400,200,0)BETA", "[00:01]N\n[00:03]G", "", "[00:01.100]W", "[00:01.100]P");
        lines = LyricParser.build(source);
        eq(2, lines.size()); eq(1100, lines.get(0).start); eq("Alfa, beta!", lines.get(0).text);
        eq(2, lines.get(0).words.size());
        eq("Alfa,", lines.get(0).words.get(0).text); eq(" beta!", lines.get(0).words.get(1).text);
        eq("W", lines.get(0).translation); eq("P", lines.get(0).phonetic); eq("G", lines.get(1).translation);
        source = input("[00:01]preSTONEpost", "[1700,500](1700,100,0)pre**post", "[00:01]masked", "", "", "");
        lines = LyricParser.build(source);
        eq(1, lines.size()); eq("preSTONEpost", lines.get(0).text); eq("masked", lines.get(0).translation);
        eq(1, lines.get(0).words.size()); eq("preSTONEpost", lines.get(0).words.get(0).text);
        source = input("[00:01]Hello world", "[1000,1000](1000,500,0)Hello(1500,500,0)world", "", "", "", "");
        lines = LyricParser.build(source);
        eq(1, lines.size()); eq("Hello world", lines.get(0).text);
        eq("Hello", lines.get(0).words.get(0).text); eq(" world", lines.get(0).words.get(1).text);
        source = input("[00:01]Find this word now", "[1000,1000](1000,200,0)Find this (1200,200,0)**** (1400,200,0)now", "", "", "", "");
        lines = LyricParser.build(source);
        eq(1, lines.size()); eq("Find this word now", lines.get(0).text);
        eq(3, lines.get(0).words.size()); eq("Find this", lines.get(0).words.get(0).text);
        eq(" word", lines.get(0).words.get(1).text); eq(" now", lines.get(0).words.get(2).text);
        source = input("[00:01.200]different\n[00:03]outside", "[1000,1000](1000,600,0)token", "[00:01.200]inside", "", "", "");
        lines = LyricParser.build(source);
        eq(2, lines.size()); eq("token", lines.get(0).text); eq("inside", lines.get(0).translation); eq("outside", lines.get(1).text);
        source = input("", "[00:01](0)A(400)\n[00:03]plain", "[00:01]N", "", "", "");
        lines = LyricParser.build(source);
        eq(2, lines.size()); eq("N", lines.get(0).translation); eq("plain", lines.get(1).text);
        source = input("[00:01]normal", "[00:02]not-timed", "", "", "", "");
        lines = LyricParser.build(source); eq(1, lines.size()); eq("normal", lines.get(0).text);
        source = input("", "[00:02]not-timed", "[00:02]aux", "", "", "");
        lines = LyricParser.build(source); eq("not-timed", lines.get(0).text); eq("aux", lines.get(0).translation);
        for (int start : new int[] {400, 401, 1800, 1801}) {
            source = input("[00:00]作词：X\n" + stamp(start) + "A", "", "[00:00]T", "[00:00]P", "", "");
            Line row = LyricParser.build(source).get(0);
            eq(start <= 1800 ? "T" : "", row.translation); eq(start <= 1800 ? "P" : "", row.phonetic);
        }
        source = input("[00:01]A", "", "[00:00]orphan\n[00:00.900]closer", "", "", "");
        eq("closer", LyricParser.build(source).get(0).translation);
        source = input("[00:01]preSTONEpost", "[2801,100](2801,100,0)pre**post", "", "", "", "");
        eq(2, LyricParser.build(source).size()); // Matching editions beyond 1800ms do not collapse.
        source.wordforword = "[2800,100](2800,100,0)pre**post";
        eq(1, LyricParser.build(source).size());
        source = input("[00:01]abXz", "[1700,100](1700,100,0)ab**z", "", "", "", "");
        eq(2, LyricParser.build(source).size()); // Mask needs at least four surrounding characters.
        source = input("[00:01]presuf", "[1700,100](1700,100,0)pre**suf", "", "", "", "");
        eq(2, LyricParser.build(source).size()); // A mask must consume some actual text.
        source = input("[00:00.800]Alfa\n[00:01.200]Alfa", "[1000,500](1000,400,0)Alfa", "", "", "", "");
        eq(1, LyricParser.build(source).size()); // One edition maps by phrase, the other by covered interval.
        eq(0, LyricParser.build(new LyricText()).size()); eq(0, LyricParser.build(null).size());
    }

    private static void wordLanguagesAndLongNotes() {
        Line line = first("[1000,3000](1000,400,0)你(1400,300,0)好(1700,800,0)，(2500,300,0)Hello (2800,200,0)world!", false);
        eq("你好，Hello world!", line.text);
        eq(5, line.words.size());
        eq("你", line.words.get(0).text); eq("好", line.words.get(1).text);
        eq("，", line.words.get(2).text); eq("Hello ", line.words.get(3).text);
        eq("world!", line.words.get(4).text);
        eq(1000, line.words.get(0).start); eq(1400, line.words.get(0).end);
        eq(1400, line.words.get(1).start); eq(1700, line.words.get(1).end);
        eq(1700, line.words.get(2).start); eq(2500, line.words.get(2).end);
        eq(2500, line.words.get(3).start); eq(2800, line.words.get(3).end);
        eq(2800, line.words.get(4).start); eq(3000, line.words.get(4).end);
        SweepTiming.Box longNote = new SweepTiming.Box();
        longNote.start = 1700; longNote.end = 2500; longNote.width = 100; longNote.height = 20;
        yes(Math.abs(SweepTiming.sweepFraction(longNote, 2100) - .5) < .0001);
        Line plain = first("[00:01]没有逐字时间戳", false);
        eq(0, plain.words.size());
        Line english = first("[1000,800](1000,200,0)Hello (1200,200,0)world", false);
        eq("Hello ", english.words.get(0).text);
        eq("world", english.words.get(1).text);
        eq("Hello world", english.text);
        Line qrc = first("[0,1000]Hello(0,300) world(300,700)", false);
        eq(2, qrc.words.size()); eq("Hello", qrc.words.get(0).text);
        eq(" world", qrc.words.get(1).text); eq("Hello world", qrc.text);
        eq(0, qrc.words.get(0).start); eq(300, qrc.words.get(0).end);
        eq(300, qrc.words.get(1).start); eq(1000, qrc.words.get(1).end);
        Line qrcAbsolute = first("[1000,1000]Hello(1000,300) world(1300,700)", false);
        eq(1000, qrcAbsolute.words.get(0).start); eq(1300, qrcAbsolute.words.get(0).end);
        eq(1300, qrcAbsolute.words.get(1).start); eq(2000, qrcAbsolute.words.get(1).end);
        LyricText single = input("[00:01]whole line", "[00:01]<00:01>whole line", "", "", "", "");
        List<Line> singleBuilt = LyricParser.build(single);
        eq(1, singleBuilt.size()); eq("whole line", singleBuilt.get(0).text);
        eq(0, singleBuilt.get(0).words.size());
    }

    private static void boundariesAndSafety() {
        List<Line> lines = new ArrayList<>();
        Line a = new Line(1000, " A\r\nB "); a.end = 1500; lines.add(a);
        Line blank = new Line(2000, " \uFEFF"); blank.end = 2500; lines.add(blank);
        eq(-1, LyricParser.lineAt(lines, 1800)); yes(LyricParser.heldCue(lines, 2400) == a);
        eq(1, LyricParser.lineAt(lines, 2000)); eq(-1, LyricParser.lineAt(lines, 2500));
        eq("[00:01.000] A B \n[00:02.000] \uFEFF", LyricParser.standardLyrics(lines));
        eq("", LyricParser.standardLyrics(new ArrayList<Line>()));
        eq("[123:04.056]X", LyricParser.standardLyrics(Arrays.asList(new Line(7384056, "X"))));
        eq("0:00", LyricParser.formatMillis(-1)); eq("1:02", LyricParser.formatMillis(62999));
        eq(-1, LyricParser.lineAt(null, 0)); yes(LyricParser.heldCue(null, 0) == null);
        String huge = "99999999999999999999999999999999999999999999999999999999999999999999999999999999999999999999999999999999999999";
        eq(0, LyricParser.parse("[" + huge + ":00]A").size());
        eq(0, LyricParser.parse("[offset:" + huge + "]\n[00:01]A").size());
        eq(0, LyricParser.parseCues("[" + huge + ",1000](0,100,0)A", false).size());
        Line line = first("[00:01](0)A(" + huge + ")B", true);
        eq("AB", line.text); eq(0, line.words.size());
        line = first("[1000,2000](1000," + huge + ",0)A", false);
        eq("A", line.text); eq(0, line.words.size());
        line = first("[00:01]<" + huge + ":00>A", false);
        eq("A", line.text); eq(0, line.words.size());
        eq(0, LyricParser.parse("[offset:9007199254740991]\n[00:01]A").size());
        eq(9007199254740991L, first("[offset:9007199254740990]\n[00:00.001]A", false).start);
        eq(0, LyricParser.parseCues("[9007199254740991,1]A", false).size());
        eq(0, LyricParser.parseCues("[1000,2000](1000,1,0)A(9007199254740992,1,0)B", false).get(0).words.size());
        eq("AB", first("[1000,2000](1000,1,0)A(9007199254740992,1,0)B", false).text);
        eq(0, LyricParser.parse("[offset:9007199254740992]\n[00:00]A").size());
        Line mutable = new Line(0, "A"); mutable.translation = "T"; mutable.phonetic = "P";
        mutable.words.add(new Word(0, 100, "A")); mutable.words.get(0).end = 200;
        eq(200, mutable.words.get(0).end);
    }

    private static String stamp(long ms) {
        return String.format(java.util.Locale.US, "[%02d:%02d.%03d]", ms / 60000, ms / 1000 % 60, ms % 1000);
    }

    /** Corpus emitted for Node's built-in TS type erasure and the unchanged original functions. */
    private static void dumpDifferential() {
        List<String> cases = new ArrayList<>();
        String[] plain = {null, "", "[00:01]A\n[00:02]\n[00:03]B", "[00:01.2345][00:02:9995]A", "[offset:-1500]\n[00:01]A\n[00:02]B", "[00:01]A\n[00:02]吉他：X\n[00:03]B", "\uFEFF[00:01]\u00A0A\u3000", "[00:01]A\n[00:01]B", "[00:01]<00:01>A<00:02>B<00:03>", "[00:01]<00:02>A<00:01.5>B", "[1000,500](1000,200,0)A(1200,100,0)B", "[1000,500] (1000,100,0)A", "[1000,0](1000,100,0)A", "[00:01](0)A(500)B(1000)", "[00:01](0)A(0)B(100)", "[00:01]prefix(0)A", "[offset:10]\n[00:01]<00:01>A", "[00:99]A", "[00:01]<00:01>作词：X"};
        for (String text : plain) {
            cases.add(parseCase(text, false)); cases.add(parseCase(text, true));
        }
        for (String text : new String[] {"[offset:9007199254740990]\n[00:00.001]A", "[offset:-2000]\n[1000,2000](1000,100,0)A", "[00:01]A\n[00:01.100]<00:01.100> B <00:01.200>", "[00:01][title:X]", "[1000,2000](1000,5000,0)A"}) {
            cases.add(parseCase(text, true));
        }
        Random random = new Random(63051);
        for (int n = 0; n < 260; n++) {
            int start = random.nextInt(3000), offset = random.nextInt(500) - 250;
            StringBuilder body = new StringBuilder("[offset:" + offset + "]\n");
            int kind = n % 4;
            if (kind == 0) {
                body.append(stamp(start)).append("A").append('\n').append(stamp(start + 300)).append("\n")
                        .append(stamp(start + 1300)).append("B");
            } else if (kind == 1) {
                body.append(stamp(start)).append("(0)A(").append(n % 7 == 0 ? 0 : 200).append(")B(900)");
            } else if (kind == 2) {
                body.append('[').append(start).append(",1200](").append(start).append(",200,0)A(")
                        .append(start + (n % 11 == 0 ? 1400 : 300)).append(",300,0)B");
            } else {
                String a = stamp(start).replace('[', '<').replace(']', '>');
                String b = stamp(start + (n % 9 == 0 ? -Math.min(start, 100) : 500)).replace('[', '<').replace(']', '>');
                body.append(stamp(start)).append(a).append("A").append(b).append(" B");
            }
            cases.add(parseCase(body.toString(), true));
        }
        for (int n = 0; n < 180; n++) {
            int start = 500 + n * 13;
            String normal = stamp(start) + (n % 3 == 0 ? "Alfa, beta!" : n % 3 == 1 ? "preSTONEpost" : "different") + "\n" + stamp(start + 2400) + "Z";
            String enhanced = "[" + (start + 100) + ",1200](" + (start + 100) + ",300,0)"
                    + (n % 3 == 0 ? "ALFA BETA" : n % 3 == 1 ? "pre**post" : "X");
            if (n % 8 == 0) normal = "";
            if (n % 9 == 0) enhanced = "";
            LyricText in = input(normal, enhanced,
                    "[00:00]orphan\n" + stamp(start - 300) + "far\n" + stamp(start + 40) + "near",
                    stamp(start + 50) + "P", n % 2 == 0 ? stamp(start + 100) + "W" : "", stamp(start + 100) + "Q");
            cases.add(buildCase(in));
        }
        System.out.println("[" + String.join(",", cases) + "]");
    }

    private static String parseCase(String input, boolean relative) {
        List<Line> lines = LyricParser.parseCuesCore(input, relative);
        return "{\"op\":\"parse\",\"input\":" + quote(input) + ",\"relative\":" + relative + ",\"actual\":" + results(lines) + "}";
    }
    private static String buildCase(LyricText input) {
        String in = "{\"normal\":" + quote(input.normal) + ",\"wordforword\":" + quote(input.wordforword)
                + ",\"translation\":" + quote(input.translation) + ",\"transliteration\":" + quote(input.transliteration)
                + ",\"wordTranslation\":" + quote(input.wordTranslation) + ",\"wordTransliteration\":" + quote(input.wordTransliteration) + "}";
        return "{\"op\":\"build\",\"input\":" + in + ",\"actual\":" + results(LyricParser.buildCore(input)) + "}";
    }
    private static String results(List<Line> lines) {
        StringBuilder out = new StringBuilder("{\"lines\":[");
        for (Line line : lines) {
            if (out.charAt(out.length() - 1) != '[') out.append(',');
            out.append("{\"start\":").append(line.start).append(",\"end\":").append(line.end)
                    .append(",\"text\":").append(quote(line.text)).append(",\"words\":[");
            for (Word word : line.words) {
                if (out.charAt(out.length() - 1) != '[') out.append(',');
                out.append("{\"start\":").append(word.start).append(",\"end\":").append(word.end).append(",\"text\":").append(quote(word.text)).append('}');
            }
            out.append("],\"translation\":").append(quote(line.translation)).append(",\"phonetic\":").append(quote(line.phonetic)).append('}');
        }
        out.append("],\"standard\":").append(quote(LyricParser.standardLyrics(lines))).append(",\"positions\":[");
        List<Long> positions = new ArrayList<>(Arrays.asList(-1L, 0L, 400L, 1000L, 2000L, 9000L));
        for (Line line : lines) {
            positions.add(line.start - 1); positions.add(line.start); positions.add(line.start + 1);
            if (line.end >= 0) { positions.add(line.end - 1); positions.add(line.end); positions.add(line.end + 1); }
        }
        for (long position : positions) {
            if (out.charAt(out.length() - 1) != '[') out.append(',');
            Line held = LyricParser.heldCue(lines, position);
            out.append("{\"at\":").append(position).append(",\"active\":").append(LyricParser.lineAt(lines, position))
                    .append(",\"held\":").append(held == null ? -1 : lines.indexOf(held)).append('}');
        }
        return out.append("]}").toString();
    }
    private static String quote(String text) {
        if (text == null) return "null";
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            switch (ch) {
                case '"': out.append("\\\""); break;
                case '\\': out.append("\\\\"); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                case '\t': out.append("\\t"); break;
                default:
                    if (ch < 0x20) out.append(String.format(java.util.Locale.US, "\\u%04x", (int) ch));
                    else out.append(ch);
            }
        }
        return out.append('"').toString();
    }

    public static void main(String[] args) {
        if (args.length == 1 && "--dump-differential".equals(args[0])) { dumpDifferential(); return; }
        plainCues(); credits(); timedWords(); alignAndBuild(); wordLanguagesAndLongNotes(); boundariesAndSafety();
        System.out.println("LyricParserTest: " + checks + " assertions passed");
    }
}

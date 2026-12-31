import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import zone.yby.edgemusic.LyricParser;
import zone.yby.edgemusic.SweepTiming;

/** All strings and timelines below are synthetic, not song lyrics. */
public final class SweepTimingTest {
    private static int checks;
    private static void eq(double expected, double actual) {
        checks++;
        if (Math.abs(expected - actual) > 0.000001) throw new AssertionError("check " + checks + ": " + expected + " != " + actual);
    }
    private static void check(boolean result) { checks++; if (!result) throw new AssertionError("check " + checks); }
    private static LyricParser.Word word(long start, long end, String text) {
        return new LyricParser.Word(start, end, text);
    }
    private static SweepTiming.Box box(double x, double width, boolean rtl) {
        SweepTiming.Box value = new SweepTiming.Box(); value.x = x; value.width = width; value.height = 23; value.rtl = rtl; return value;
    }
    private static int levelAt(List<int[]> runs, int offset) {
        for (int[] run : runs) if (offset >= run[0] && offset < run[1]) return run[2];
        throw new AssertionError("uncovered text offset " + offset);
    }
    public static void main(String[] args) {
        LyricParser.Line line = new LyricParser.Line(1000, "synthetic alpha beta"); line.end = 2600;
        line.words.add(word(1000, 1200, "synthetic "));
        line.words.add(word(1200, -1, "alpha "));
        line.words.add(word(1800, 1800, "beta"));
        eq(1200, SweepTiming.wordEnd(line, 0));
        eq(1800, SweepTiming.wordEnd(line, 1));
        eq(2600, SweepTiming.wordEnd(line, 2));
        line.end = 2000; eq(2000, SweepTiming.wordEnd(line, 2));
        line.end = 1700; eq(2160, SweepTiming.wordEnd(line, 2));
        line.end = -1; line.words.get(2).end = 3000; eq(3000, SweepTiming.wordEnd(line, 2));
        line.words.get(2).end = -1;
        eq(5000, SweepTiming.wordEnd(line, 2, 5000));
        eq(2160, SweepTiming.wordEnd(line, 2, -1));
        line.words.get(2).end = 3000;
        line.words.get(1).start = 1000; line.words.get(0).end = -1;
        eq(1360, SweepTiming.wordEnd(line, 0));
        LyricParser.Line overlap = new LyricParser.Line(0, "overlap"); overlap.end = 2000;
        overlap.words.add(word(0, 1000, "A")); overlap.words.add(word(500, 700, "B"));
        eq(500, SweepTiming.wordEnd(overlap, 0));
        eq(700, SweepTiming.wordEnd(overlap, 1));
        for (boolean playing : new boolean[] {false, true}) {
            for (double elapsed : new double[] {-100, 0, 1, 250, 299, 300, 301, 10000}) {
                eq(500 + (playing ? Math.min(300, Math.max(0, elapsed)) : 0), SweepTiming.projectedPosition(500, elapsed, playing));
                eq(SweepTiming.fresh((long)elapsed) ? 500 + (playing ? Math.min(300, Math.max(0, elapsed)) : 0) : 500,
                    SweepTiming.projectedPosition(500, elapsed, playing, SweepTiming.fresh((long)elapsed)));
            }
        }
        eq(500, SweepTiming.projectedPosition(500, 100, true, false));
        eq(600, SweepTiming.projectedPosition(500, 100, true, true));
        check(SweepTiming.fresh(0)); check(SweepTiming.fresh(150)); check(!SweepTiming.fresh(151)); check(!SweepTiming.fresh(-1));
        for (boolean rtl : new boolean[] {false, true}) {
            List<SweepTiming.Box> boxes = Arrays.asList(box(10, 10, rtl), box(35, 20, !rtl), box(0, 30, rtl));
            SweepTiming.distribute(boxes, 1000, 1600);
            eq(1000, boxes.get(0).start); eq(1100, boxes.get(0).end);
            eq(1100, boxes.get(1).start); eq(1300, boxes.get(1).end);
            eq(1300, boxes.get(2).start); eq(1600, boxes.get(2).end);
            eq(10, boxes.get(0).x); check(boxes.get(0).rtl == rtl);
            for (SweepTiming.Box b : boxes) {
                eq(0, SweepTiming.sweepFraction(b, b.start - 1)); eq(0, SweepTiming.sweepFraction(b, b.start));
                eq(.5, SweepTiming.sweepFraction(b, (b.start + b.end) / 2));
                eq(1, SweepTiming.sweepFraction(b, b.end)); eq(1, SweepTiming.sweepFraction(b, b.end + 1));
            }
        }
        SweepTiming.Box zero = box(0, 0, false); zero.start = 12; zero.end = 13;
        SweepTiming.distribute(Collections.singletonList(zero), 100, 200); eq(12, zero.start); eq(13, zero.end);
        SweepTiming.distribute(new ArrayList<SweepTiming.Box>(), 100, 200);
        for (int count = 1; count <= 30; count++) {
            List<SweepTiming.Box> boxes = new ArrayList<>(); double total = 0;
            for (int i = 0; i < count; i++) { boxes.add(box(i * 20, i + 1, i % 2 == 1)); total += i + 1; }
            SweepTiming.distribute(boxes, 400, 940);
            double sum = 0;
            for (SweepTiming.Box b : boxes) {
                eq(400 + sum / total * 540, b.start); sum += b.width;
                eq(400 + sum / total * 540, b.end);
                check(b.end >= b.start);
                eq(.25, SweepTiming.sweepFraction(b, b.start + (b.end - b.start) * .25));
            }
            eq(940, boxes.get(count - 1).end);
        }
        check(SweepTiming.resetDrawn(1000, 999)); check(SweepTiming.resetDrawn(1000, 1501));
        check(!SweepTiming.resetDrawn(1000, 1500)); check(!SweepTiming.resetDrawn(1000, 1000));
        eq(1300, SweepTiming.stablePosition(1000, 1300)); eq(999, SweepTiming.stablePosition(999, 1300));
        eq(1301, SweepTiming.stablePosition(1301, 1300)); eq(1000, SweepTiming.stablePosition(1000, -1));
        eq(1000, SweepTiming.stablePosition(1000, 1300, false));
        eq(1300, SweepTiming.stablePosition(1000, 1300, true));
        SweepTiming.Box instant = box(0, 20, false); instant.start = 100; instant.end = 100;
        eq(0, SweepTiming.sweepFraction(instant, 100)); eq(1, SweepTiming.sweepFraction(instant, 101));
        // A wrapped substring alone loses RLO/LRO state from the preceding visual line.
        for (boolean rtl : new boolean[]{false, true}) {
            for (char override : new char[]{'\u202E', '\u202D'}) {
                String content = override + "ABC DEF GHI JKL MNO PQR" + '\u202C';
                SweepTiming.Directions resolver = new SweepTiming.Directions(content);
                for (int split = 2; split < content.length() - 2; split++) {
                    List<int[]> first = resolver.lineRuns(0, split, rtl);
                    List<int[]> second = resolver.lineRuns(split, content.length(), rtl);
                    eq(0, first.get(0)[0]); eq(content.length(), second.get(second.size() - 1)[1]);
                    int at = split;
                    while (content.charAt(at) == ' ') at++;
                    eq(override == '\u202E' ? 1 : 0, levelAt(second, at) & 1);
                }
            }
        }
        SweepTiming.Directions paragraphs = new SweepTiming.Directions("\u202EABC DEF\nXYZ");
        eq(1, levelAt(paragraphs.lineRuns(4, 9, false), 4) & 1);
        eq(0, levelAt(paragraphs.lineRuns(9, 12, false), 9) & 1);
        check(paragraphs.lineRuns(-1, 2, false).isEmpty()); check(paragraphs.lineRuns(2, 2, false).isEmpty());
        check(paragraphs.lineRuns(0, 99, false).isEmpty()); check(paragraphs.lineRuns(0, 12, false).isEmpty());
        System.out.println("SweepTimingTest: " + checks + " checks passed");
    }
}

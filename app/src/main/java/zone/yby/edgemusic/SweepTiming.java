package zone.yby.edgemusic;

import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import java.text.Bidi;

/** Platform-free translation of Core music/SweepTiming.ets. Times are milliseconds. */
public final class SweepTiming {
    public static final class Box {
        public double x, y, width, height, start, end;
        public boolean rtl;
    }
    public static final long FRESH_MS = 150;

    private SweepTiming() { }

    public static long wordEnd(LyricParser.Line line, int index) {
        return wordEnd(line, index, -1);
    }

    public static long wordEnd(LyricParser.Line line, int index, long trackDuration) {
        LyricParser.Word word = line.words.get(index);
        LyricParser.Word next = index + 1 < line.words.size() ? line.words.get(index + 1) : null;
        long end;
        if (word.end > word.start) end = word.end;
        else if (next != null && next.start > word.start) end = next.start;
        else if (line.end > word.start) end = line.end;
        else if (trackDuration > word.start) end = trackDuration;
        else end = word.start + 360;
        if (next != null && next.start > word.start) end = Math.min(end, next.start);
        if (line.end > word.start) end = Math.min(end, line.end);
        else if (trackDuration > word.start) end = Math.min(end, trackDuration);
        return end;
    }

    /** A stopped or stalled renderer must never be extrapolated indefinitely. */
    public static double projectedPosition(long position, double elapsed, boolean playing) {
        return position + (playing ? Math.min(300, Math.max(0, elapsed)) : 0);
    }

    /** Only extrapolate from a fresh, live sample; paused/stale positions stay exact. */
    public static double projectedPosition(long position, double elapsed, boolean playing, boolean fresh) {
        return playing && fresh ? projectedPosition(position, elapsed, true) : position;
    }

    public static boolean fresh(long elapsedMillis) {
        return elapsedMillis >= 0 && elapsedMillis <= FRESH_MS;
    }

    /** Keep parts in logical text order; long wrapped words share time by their visual widths. */
    public static void distribute(List<Box> boxes, double start, double end) {
        double total = 0;
        for (Box box : boxes) total += box.width;
        if (total == 0) return;
        double done = 0;
        for (Box box : boxes) {
            box.start = start + (end - start) * done / total;
            done += box.width;
            box.end = start + (end - start) * done / total;
        }
    }

    public static double sweepFraction(Box box, double position) {
        if (position <= box.start) return 0;
        if (position >= box.end) return 1;
        return (position - box.start) / (box.end - box.start);
    }

    /** WordSweep.sync resets smoothing on a seek, rather than dragging old paint across it. */
    public static boolean resetDrawn(long previousSample, long sample) {
        return sample < previousSample || (double) sample - previousSample > 500;
    }

    /** Only interpolated small regressions are held; explicit seeks reset drawn before this. */
    public static double stablePosition(double position, double drawn) {
        return position < drawn && drawn - position <= 300 ? drawn : position;
    }

    public static double stablePosition(double position, double drawn, boolean fresh) {
        return fresh ? stablePosition(position, drawn) : position;
    }

    /** Layout adapter: resolve the whole paragraph before slicing a soft-wrapped line. */
    public static final class Directions {
        private final String text;
        private int paragraphStart = -1, paragraphEnd = -1;
        private boolean paragraphRtl;
        private Bidi paragraph;

        public Directions(String text) { this.text = text == null ? "" : text; }

        /** Logical UTF-16 start/end plus level, retaining embeddings across soft wraps. */
        public List<int[]> lineRuns(int start, int end, boolean rtl) {
            if (start < 0 || end > text.length() || start >= end) return Collections.emptyList();
            if (paragraph == null || start < paragraphStart || start >= paragraphEnd || end > paragraphEnd || paragraphRtl != rtl) {
                int from = start == 0 ? 0 : text.lastIndexOf('\n', start - 1) + 1;
                int newline = text.indexOf('\n', start);
                int until = newline < 0 ? text.length() : newline + 1;
                if (end > until) return Collections.emptyList();
                paragraphStart = from; paragraphEnd = until; paragraphRtl = rtl;
                paragraph = new Bidi(text.substring(from, until), rtl ? Bidi.DIRECTION_RIGHT_TO_LEFT : Bidi.DIRECTION_LEFT_TO_RIGHT);
            }
            Bidi line = paragraph.createLineBidi(start - paragraphStart, end - paragraphStart);
            List<int[]> runs = new ArrayList<>();
            for (int run = 0; run < line.getRunCount(); run++) {
                runs.add(new int[]{start + line.getRunStart(run), start + line.getRunLimit(run), line.getRunLevel(run)});
            }
            Collections.sort(runs, (a, b) -> Integer.compare(a[0], b[0]));
            return runs;
        }
    }
}

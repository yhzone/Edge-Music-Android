package zone.yby.edgemusic;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.view.View;
import android.view.ViewTreeObserver;

import java.util.ArrayList;
import java.util.List;

/**
 * Shaped-text equivalent of Core WordSweep: each timed word is split at line/bidi boundaries.
 * Shaders color those glyph ranges, never a sentence-wide translated gradient. bind/sample do
 * not rebuild text layout on position updates; only content/typography/width changes do so.
 */
public final class WordSweepView extends View {
    private final TextPaint paint = new TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    private final List<TimedBox> boxes = new ArrayList<>();
    private final Rect visibleRect = new Rect();
    private final Path selection = new Path();
    private final Path lineBand = new Path();
    private final RectF selectionBounds = new RectF();
    private final Runnable frame = new Runnable() {
        @Override public void run() { framePosted = false; invalidate(); syncFrames(); }
    };
    private final ViewTreeObserver.OnScrollChangedListener scrollListener = new ViewTreeObserver.OnScrollChangedListener() {
        @Override public void onScrollChanged() { syncFrames(); }
    };
    private LyricParser.Line cue;
    private String content = "";
    private String geometryKey = "";
    private StaticLayout layout;
    private int layoutWidth = -1;
    private int muted, accent;
    private float sizeSp = 23;
    private boolean centered, active, continuous, hasWords;
    private boolean attached, released, playing, foreground, framePosted;
    private long position, sampledAt, lastSample = -1;
    private long trackDuration = -1;
    private double drawn = -1;
    private ViewTreeObserver registeredObserver;

    private static final class TimedBox {
        final SweepTiming.Box box;
        final long wordStart;
        TimedBox(SweepTiming.Box box, long wordStart) { this.box = box; this.wordStart = wordStart; }
    }

    public WordSweepView(Context context) {
        super(context);
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    public void bind(LyricParser.Line cue, float sizeSp, boolean centered, int muted, int accent,
            boolean active, boolean sweep, boolean still, boolean reduceMotion) {
        bind(cue, sizeSp, centered, muted, accent, active, sweep, still, reduceMotion, -1);
    }

    public void bind(LyricParser.Line cue, float sizeSp, boolean centered, int muted, int accent,
            boolean active, boolean sweep, boolean still, boolean reduceMotion, long trackDuration) {
        this.cue = cue;
        this.trackDuration = trackDuration;
        this.sizeSp = sizeSp;
        this.centered = centered;
        this.muted = muted;
        this.accent = accent;
        this.active = active;
        hasWords = active && cue != null && !cue.words.isEmpty();
        continuous = hasWords && sweep && !still && !reduceMotion;
        released = false;
        if (attached && registeredObserver == null) registerScroll();
        StringBuilder text = new StringBuilder();
        StringBuilder key = new StringBuilder().append(sizeSp).append(':').append(centered).append(':').append(active).append(':');
        if (hasWords) {
            key.append(cue.end).append(':').append(trackDuration).append(':');
            for (LyricParser.Word word : cue.words) {
                String part = safe(word.text);
                text.append(part);
                key.append(word.start).append(',').append(word.end).append(',').append(part.length()).append(':').append(part);
            }
        } else if (cue != null) text.append(safe(cue.text));
        content = text.toString();
        key.append('|').append(content);
        if (!geometryKey.equals(key.toString())) {
            geometryKey = key.toString(); layout = null; layoutWidth = -1;
            boxes.clear(); drawn = -1; lastSample = -1;
            requestLayout();
        }
        setContentDescription(content);
        invalidate(); syncFrames();
    }

    /** sampledAtUptime must use SystemClock.uptimeMillis(), not wall time or elapsedRealtime(). */
    public void sample(long position, long sampledAtUptime, boolean playing, boolean foreground) {
        if (SweepTiming.resetDrawn(lastSample, position)) drawn = -1;
        lastSample = position;
        this.position = position;
        this.sampledAt = sampledAtUptime;
        this.playing = playing;
        this.foreground = foreground;
        invalidate(); syncFrames();
    }

    /** Detach from an obsolete row before removing it. A subsequent bind explicitly reuses it. */
    public void release() {
        released = true; playing = false; stopFrames();
        unregisterScroll();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int widthMode = MeasureSpec.getMode(widthSpec);
        int width = MeasureSpec.getSize(widthSpec);
        configurePaint();
        if (widthMode == MeasureSpec.UNSPECIFIED) width = Math.max(getSuggestedMinimumWidth(),
                (int) Math.ceil(Layout.getDesiredWidth(content, paint)) + getPaddingLeft() + getPaddingRight());
        int available = Math.max(1, width - getPaddingLeft() - getPaddingRight());
        ensureLayout(available);
        int desiredHeight = layout.getHeight() + getPaddingTop() + getPaddingBottom();
        setMeasuredDimension(resolveSize(width, widthSpec), resolveSize(Math.max(getSuggestedMinimumHeight(), desiredHeight), heightSpec));
    }

    private void configurePaint() {
        paint.setTextSize(Math.max(1, active ? sizeSp : sizeSp - 3) * getResources().getDisplayMetrics().scaledDensity);
        paint.setTypeface(Typeface.create(active ? "sans-serif" : "sans-serif-medium", active ? Typeface.BOLD : Typeface.NORMAL));
        paint.setColor(muted); paint.setShader(null);
    }

    private void ensureLayout(int width) {
        if (layout != null && layoutWidth == width) return;
        configurePaint(); layoutWidth = width;
        layout = StaticLayout.Builder.obtain(content, 0, content.length(), paint, width)
                .setAlignment(centered ? Layout.Alignment.ALIGN_CENTER : Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR)
                .setIncludePad(false).setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE).build();
        measureWords(); drawn = -1;
    }

    /** Each selection segment belongs to exactly one physical line and one direction run. */
    private void measureWords() {
        boxes.clear();
        if (!hasWords || cue == null) return;
        SweepTiming.Directions directions = new SweepTiming.Directions(content);
        List<List<int[]>> lineRuns = new ArrayList<>();
        for (int line = 0; line < layout.getLineCount(); line++) {
            lineRuns.add(directions.lineRuns(layout.getLineStart(line), layout.getLineEnd(line),
                layout.getParagraphDirection(line) == Layout.DIR_RIGHT_TO_LEFT));
        }
        int offset = 0;
        for (int wordIndex = 0; wordIndex < cue.words.size(); wordIndex++) {
            LyricParser.Word word = cue.words.get(wordIndex);
            int limit = Math.min(content.length(), offset + safe(word.text).length());
            List<SweepTiming.Box> parts = new ArrayList<>();
            if (limit > offset) {
                int firstLine = layout.getLineForOffset(offset);
                int lastLine = layout.getLineForOffset(limit - 1);
                for (int line = firstLine; line <= lastLine; line++) {
                    int lineStart = layout.getLineStart(line), lineEnd = layout.getLineEnd(line);
                    int from = Math.max(offset, lineStart), to = Math.min(limit, lineEnd);
                    while (to > from && (content.charAt(to - 1) == '\n' || content.charAt(to - 1) == '\r')) to--;
                    if (from >= to) continue;
                    // Full-paragraph embedding/override state must survive a soft wrap.
                    for (int[] run : lineRuns.get(line)) {
                        int start = Math.max(from, run[0]), end = Math.min(to, run[1]);
                        if (start >= end) continue;
                        selection.reset(); layout.getSelectionPath(start, end, selection);
                        // At a soft-wrap offset, Layout assigns end to the following line.
                        // Its selection path can therefore contain both a paragraph-edge fill
                        // and a zero/next-line rectangle. Never measure those as one word box.
                        // LineLeft/Right use the visual line extent (not the whole layout width),
                        // retaining alignment/bidi position while excluding wrap-tail padding.
                        // Using primary/secondary carets instead is ambiguous at bidi boundaries:
                        // the two carets may belong to different adjacent direction runs.
                        float left = layout.getLineLeft(line), right = layout.getLineRight(line);
                        float top = layout.getLineTop(line), bottom = layout.getLineBottom(line);
                        if (right <= left || bottom <= top) continue;
                        lineBand.reset();
                        lineBand.addRect(left, top, right, bottom, Path.Direction.CW);
                        if (!selection.op(lineBand, Path.Op.INTERSECT)) continue;
                        selection.computeBounds(selectionBounds, true);
                        if (selectionBounds.width() <= 0 || selectionBounds.height() <= 0) continue;
                        SweepTiming.Box box = new SweepTiming.Box();
                        box.x = selectionBounds.left; box.y = selectionBounds.top;
                        box.width = selectionBounds.width(); box.height = selectionBounds.height();
                        box.rtl = (run[2] & 1) != 0;
                        parts.add(box);
                    }
                }
            }
            SweepTiming.distribute(parts, word.start, SweepTiming.wordEnd(cue, wordIndex, trackDuration));
            for (SweepTiming.Box box : parts) boxes.add(new TimedBox(box, word.start));
            offset = limit;
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        ensureLayout(Math.max(1, getWidth() - getPaddingLeft() - getPaddingRight()));
        int rootSave = canvas.save(); canvas.translate(getPaddingLeft(), getPaddingTop());
        paint.setShader(null);
        paint.setColor(active && !hasWords ? accent : muted);
        layout.draw(canvas);
        if (hasWords) {
            boolean moving = canAnimate();
            long elapsed = SystemClock.uptimeMillis() - sampledAt;
            double projected = SweepTiming.projectedPosition(position, elapsed, moving, moving);
            double at = continuous ? SweepTiming.stablePosition(projected, drawn, moving) : position;
            drawn = at;
            for (TimedBox timed : boxes) {
                SweepTiming.Box box = timed.box;
                double fraction = continuous ? SweepTiming.sweepFraction(box, at) : timed.wordStart <= position ? 1 : 0;
                if (fraction <= 0) continue;
                paint.setColor(accent);
                if (fraction < 1) {
                    float feather = (float) Math.min(12 * getResources().getDisplayMetrics().density, box.width * .45);
                    float front = (float) ((box.width + feather) * fraction);
                    float edge = (float) (box.rtl ? box.x + box.width - front : box.x + front);
                    paint.setShader(new LinearGradient(edge + (box.rtl ? feather : -feather), 0, edge, 0,
                            accent, Color.argb(0, Color.red(accent), Color.green(accent), Color.blue(accent)), Shader.TileMode.CLAMP));
                } else paint.setShader(null);
                int save = canvas.save();
                canvas.clipRect((float) box.x, (float) box.y, (float) (box.x + box.width), (float) (box.y + box.height));
                // Reuse the full shaped layout: clipping/shader colors real glyphs, including ligatures.
                layout.draw(canvas); canvas.restoreToCount(save);
            }
        }
        paint.setShader(null); canvas.restoreToCount(rootSave);
    }

    private boolean canAnimate() {
        return !released && continuous && active && attached && playing && foreground && isShown()
                && getWindowVisibility() == VISIBLE && getGlobalVisibleRect(visibleRect) && !visibleRect.isEmpty()
                && SweepTiming.fresh(SystemClock.uptimeMillis() - sampledAt);
    }

    private void syncFrames() {
        boolean run = canAnimate();
        if (!run) { stopFrames(); return; }
        if (!framePosted) { framePosted = true; postOnAnimation(frame); }
    }

    private void stopFrames() { removeCallbacks(frame); framePosted = false; }
    private void unregisterScroll() {
        if (registeredObserver != null && registeredObserver.isAlive()) registeredObserver.removeOnScrollChangedListener(scrollListener);
        registeredObserver = null;
    }
    private void registerScroll() {
        registeredObserver = getViewTreeObserver(); registeredObserver.addOnScrollChangedListener(scrollListener);
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow(); attached = true;
        registerScroll(); syncFrames();
    }
    @Override protected void onDetachedFromWindow() {
        attached = false; stopFrames(); unregisterScroll(); super.onDetachedFromWindow();
    }
    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility); if (frame != null) syncFrames();
    }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility); if (frame != null) syncFrames();
    }
    private static String safe(String text) { return text == null ? "" : text; }
}

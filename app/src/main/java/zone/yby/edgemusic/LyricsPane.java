package zone.yby.edgemusic;

import android.content.Context;
import android.graphics.Color;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Fixed lyrics header and transport around a virtualized, independently following list. */
public final class LyricsPane extends LinearLayout {
    public static final class Style {
        public int size = 23, gap = 60, secondary = 1;
        public boolean centered, still, reduceMotion, sweep = true;
        public double mass = .3, stiffness = 200, damping = 15;
    }
    public interface Actions {
        void close(); void options(); void stage(); void queue(); void step(int delta);
        void toggle(); void seek(long position); void retry();
    }

    private final Palette colors;
    private final Style style;
    private final Actions actions;
    private final List<LyricParser.Line> lines;
    private final ListView list;
    private final FrameLayout followButton, previousButton, nextButton, playButton;
    private final TextView positionLabel, durationLabel, stateLabel;
    private final TextView retryButton;
    private final ProgressBar spinner;
    private final LinearLayout stateBox;
    private final SeekBar timeline;
    private final LinearLayout timelineRow, playbackFailure;
    private final RhythmMeterView rhythmMeter;
    private final boolean showControls;
    private final LyricFollow spring;
    private long position, duration, sampledAt;
    private long previewPosition = -1;
    private boolean previewing;
    private int active = -1, appliedScroll;
    private double followDistance;
    private boolean playing, ready, foreground = true, scrubbing, attached, released, followPosted;
    private boolean rhythm, rhythmGate, bandsZero = true;
    private Runnable rhythmGateListener;
    private String playbackPhase, lyricState = "waiting", shownPlayPhase = "";

    private final Runnable followRequest = new Runnable() {
        @Override public void run() { followPosted = false; followActive(); }
    };
    private final Runnable springFrame = new Runnable() {
        @Override public void run() {
            if (released || !attached || !foreground || spring.browsing()) return;
            double value = spring.sample(SystemClock.uptimeMillis());
            int scroll = (int) Math.round(value);
            list.scrollListBy(scroll - appliedScroll); appliedScroll = scroll;
            if (spring.running() && (Math.abs(followDistance - value) > .25 || Math.abs(spring.velocity()) > .5)) {
                postOnAnimation(this);
            }
        }
    };

    public LyricsPane(Context context, Palette palette, List<LyricParser.Line> lines,
                      Entry track, Style style, boolean showControls, Actions actions) {
        super(context);
        this.showControls = showControls;
        if (palette == null || actions == null) throw new IllegalArgumentException("Palette and Actions required");
        colors = palette; this.style = copyStyle(style); this.actions = actions;
        this.lines = Collections.unmodifiableList(new ArrayList<>(lines == null
                ? Collections.<LyricParser.Line>emptyList() : lines));
        spring = new LyricFollow(this.style.mass, this.style.stiffness, this.style.damping);
        setOrientation(VERTICAL);
        LinearLayout header = Ui.row(context);
        header.addView(button("chevron-left", R.string.core_return_results, v -> actions.close()), lp(32, 32));
        TextView title = Ui.text(context, track == null ? context.getString(R.string.core_lyrics) : track.title, 16, colors.ink, false);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        Ui.trim(title, 1);
        LayoutParams titleParams = new LayoutParams(0, -2, 1); titleParams.leftMargin = dp(6);
        header.addView(title, titleParams);
        followButton = button("music", R.string.core_lyric_follow, v -> retryFollow());
        followButton.setBackground(Ui.round(colors.secondary, 8, context));
        followButton.setVisibility(GONE); header.addView(followButton, lp(32, 32));
        FrameLayout more = button("more-horizontal", R.string.core_player_more, v -> actions.options());
        LayoutParams moreParams = lp(36, 36); moreParams.leftMargin = dp(6); header.addView(more, moreParams);
        addView(header, new LayoutParams(-1, -2));
        rhythmMeter = new RhythmMeterView(context);
        rhythmMeter.setAccent(colors.accent);
        rhythmMeter.setVisibility(GONE);
        LayoutParams meterParams = new LayoutParams(-2, dp(20));
        meterParams.gravity = Gravity.CENTER_HORIZONTAL; meterParams.topMargin = dp(4);
        addView(rhythmMeter, meterParams);

        FrameLayout body = new FrameLayout(context);
        list = new ListView(context) {
            @Override public boolean onTouchEvent(MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_MOVE) setBrowsing(true);
                return super.onTouchEvent(event);
            }
            @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
                super.onSizeChanged(w, h, oldw, oldh);
                if (h != oldh || w != oldw) requestFollow();
            }
        };
        list.setDivider(null); list.setDividerHeight(0); list.setCacheColorHint(Color.TRANSPARENT);
        list.setSelector(android.R.color.transparent); list.setVerticalScrollBarEnabled(false);
        list.setAdapter(new LinesAdapter());
        list.setRecyclerListener(view -> { if (view instanceof LineRow) ((LineRow) view).words.release(); });
        list.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(AbsListView view, int state) {
                if (state == SCROLL_STATE_TOUCH_SCROLL) setBrowsing(true);
            }
            @Override public void onScroll(AbsListView view, int first, int count, int total) { }
        });
        list.setOnItemClickListener((parent, view, index, id) -> {
            if (index < 0 || index >= this.lines.size()) return;
            setBrowsing(false); actions.seek(this.lines.get(index).start);
        });
        body.addView(list, new FrameLayout.LayoutParams(-1, -1));
        stateBox = Ui.column(context); stateBox.setGravity(Gravity.CENTER); stateBox.setPadding(dp(16), 0, dp(16), 0);
        stateBox.addView(new CoreIconView(context, "music", colors.accent, 32), lp(32, 32));
        spinner = new ProgressBar(context); LayoutParams spinnerParams = lp(24, 24); spinnerParams.topMargin = dp(12);
        stateBox.addView(spinner, spinnerParams);
        stateLabel = Ui.text(context, context.getString(R.string.core_fetching), 14, colors.muted, false);
        stateLabel.setGravity(Gravity.CENTER); LayoutParams stateParams = new LayoutParams(-1, -2); stateParams.topMargin = dp(12);
        stateBox.addView(stateLabel, stateParams);
        retryButton = Ui.button(context, context.getString(R.string.core_account_retry), false, v -> actions.retry());
        LayoutParams retryParams = new LayoutParams(-2, -2); retryParams.topMargin = dp(12); stateBox.addView(retryButton, retryParams);
        body.addView(stateBox, new FrameLayout.LayoutParams(-1, -1));
        LayoutParams bodyParams = new LayoutParams(-1, 0, 1); bodyParams.topMargin = dp(12); addView(body, bodyParams);

        timelineRow = Ui.row(context);
        positionLabel = Ui.text(context, "0:00", 11, colors.muted, false);
        durationLabel = Ui.text(context, "0:00", 11, colors.muted, false);
        timelineRow.addView(positionLabel);
        timeline = new PlaybackSlider(context, colors, this.style.reduceMotion); timeline.setMax(1); timeline.setEnabled(false);
        timeline.setContentDescription(context.getString(R.string.core_now_playing));
        timeline.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean user) {
                if (user) {
                    scrubbing = true; preview(value);
                    positionLabel.setText(LyricParser.formatMillis(value));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { scrubbing = true; preview(bar.getProgress()); }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                scrubbing = false;
                if (!released && !PlaybackSlider.cancelled(bar)) {
                    preview(bar.getProgress());
                    actions.seek(bar.getProgress());
                } else {
                    clearPreview();
                    positionLabel.setText(LyricParser.formatMillis(position));
                }
            }
        });
        LayoutParams seekParams = new LayoutParams(0, dp(PlaybackSlider.HEIGHT_DP), 1); seekParams.leftMargin = dp(8); seekParams.rightMargin = dp(8);
        timelineRow.addView(timeline, seekParams); timelineRow.addView(durationLabel);
        LayoutParams timeParams = new LayoutParams(-1, -2); timeParams.topMargin = dp(2);
        if (showControls) addView(timelineRow, timeParams);
        playbackFailure = Ui.row(context); playbackFailure.setPadding(dp(12), dp(8), dp(12), dp(8));
        playbackFailure.setBackground(Ui.round(colors.accentSoft, 12, context)); playbackFailure.setVisibility(GONE);
        TextView failure = Ui.text(context, context.getString(R.string.core_play_failed), 13, colors.ink, false);
        playbackFailure.addView(failure, new LayoutParams(0, -2, 1));
        TextView retryPlayback = Ui.button(context, context.getString(R.string.core_account_retry), false, v -> actions.toggle());
        playbackFailure.addView(retryPlayback, new LayoutParams(-2, -2));
        LayoutParams failureParams = new LayoutParams(-1, -2); failureParams.topMargin = dp(12); failureParams.bottomMargin = dp(10);
        if (showControls) addView(playbackFailure, failureParams);

        LinearLayout controls = Ui.row(context); controls.setGravity(Gravity.CENTER);
        PlayerColumn.gap(controls);
        controls.addView(button("activity", R.string.core_stage_title, v -> actions.stage()), lp(32, 32));
        PlayerColumn.gap(controls);
        previousButton = button("skip-back", R.string.core_prev_song, v -> actions.step(-1));
        controls.addView(previousButton, lp(32, 32));
        PlayerColumn.gap(controls);
        playButton = button("play", R.string.core_play_music, v -> actions.toggle());
        playButton.setBackground(Ui.round(colors.accent, 8, context));
        controls.addView(playButton, lp(40, 40));
        PlayerColumn.gap(controls);
        nextButton = button("skip-forward", R.string.core_next_song, v -> actions.step(1));
        controls.addView(nextButton, lp(32, 32));
        PlayerColumn.gap(controls);
        controls.addView(button("list", R.string.core_queue_title, v -> actions.queue()), lp(32, 32));
        PlayerColumn.gap(controls);
        if (showControls) {
            addView(Ui.spacer(context, 2));
            PlayerColumn.buttons(this, controls, 380, 40);
        }
        showState("waiting");
    }

    public void update(long position, long duration, boolean playing, boolean ready,
                       boolean hasPrevious, boolean hasNext, String lyricState,
                       long sampledAtUptime, boolean foreground) {
        if (released) return;
        this.position = Math.max(0, position); this.duration = Math.max(0, duration);
        this.playing = playing; this.ready = ready; this.sampledAt = Math.max(0, sampledAtUptime);
        boolean foregroundChanged = this.foreground != foreground; this.foreground = foreground;
        this.lyricState = lyricState;
        syncRhythm();
        if (showControls && !scrubbing) {
            timeline.setMax((int)Math.max(1, Math.min(Integer.MAX_VALUE, duration)));
            long at = displayPosition();
            timeline.setProgress((int)Math.max(0, Math.min(timeline.getMax(), at)));
            positionLabel.setText(LyricParser.formatMillis(at));
        }
        durationLabel.setText(LyricParser.formatMillis(duration));
        enable(previousButton, hasPrevious); enable(nextButton, hasNext);
        syncPlaybackChrome();
        showState(lyricState);
        long at = displayPosition();
        int nextActive = LyricParser.lineAt(lines, at);
        boolean changed = nextActive != active; int previous = active; active = nextActive;
        for (int i = 0; i < list.getChildCount(); i++) {
            View child = list.getChildAt(i);
            if (!(child instanceof LineRow)) continue;
            LineRow row = (LineRow) child;
            if (!foreground) row.settle();
            if (changed && (row.index == previous || row.index == active)) row.bind(row.index);
            else row.words.sample(at, this.sampledAt, previewing ? false : playing, foreground);
        }
        if (!foreground) cancelFollow();
        else if (changed || foregroundChanged) requestFollow();
    }

    public void retryFollow() { setBrowsing(false); requestFollow(); }
    /** Preview a dragged/selected timeline position without committing transport state. */
    public void preview(long position) {
        if (released) return;
        previewing = true;
        previewPosition = Math.max(0, duration > 0 ? Math.min(position, duration) : position);
        updatePreview();
    }
    public void clearPreview() {
        if (!previewing) return;
        previewing = false; previewPosition = -1;
        updatePreview();
    }
    public boolean previewing() { return previewing; }
    private long displayPosition() { return previewing ? previewPosition : position; }
    private void updatePreview() {
        if (released) return;
        long at = displayPosition();
        int nextActive = LyricParser.lineAt(lines, at);
        boolean changed = nextActive != active; int previous = active; active = nextActive;
        for (int i = 0; i < list.getChildCount(); i++) {
            View child = list.getChildAt(i);
            if (!(child instanceof LineRow)) continue;
            LineRow row = (LineRow) child;
            if (changed && (row.index == previous || row.index == active)) row.bind(row.index);
            else row.words.sample(at, SystemClock.uptimeMillis(), false, foreground);
        }
        if (changed && foreground) requestFollow();
    }
    /** Optional richer transport state; existing update callers retain the ready/playing fallback. */
    public void updatePlaybackPhase(String phase) {
        if (released) return;
        playbackPhase = "loading".equals(phase) || "failed".equals(phase) || "playing".equals(phase) || "paused".equals(phase) || "ended".equals(phase) ? phase : null;
        syncRhythm(); syncPlaybackChrome(); showState(lyricState);
    }
    private void syncPlaybackChrome() {
        if (!showControls) return;
        String phase = playbackPhase == null ? playing ? "playing" : "paused" : playbackPhase;
        boolean failed = "failed".equals(phase);
        timelineRow.setVisibility(failed ? GONE : VISIBLE); playbackFailure.setVisibility(failed ? VISIBLE : GONE);
        timeline.setEnabled(ready && duration > 0 && ("playing".equals(phase) || "paused".equals(phase)));
        if (phase.equals(shownPlayPhase)) return;
        shownPlayPhase = phase; playButton.removeAllViews();
        if ("loading".equals(phase)) {
            ProgressBar busy = new ProgressBar(getContext());
            busy.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(colors.primaryForeground));
            playButton.addView(busy, new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER));
            playButton.setContentDescription(getContext().getString(R.string.core_fetching));
        } else {
            boolean pause = "playing".equals(phase);
            playButton.addView(new CoreIconView(getContext(), pause ? "pause" : "play", colors.primaryForeground, 16),
                    new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER));
            playButton.setContentDescription(getContext().getString(pause ? R.string.core_pause_music : R.string.core_play_music));
        }
    }
    public boolean browsing() { return spring.browsing(); }
    /** Visible index and pixel offset allow the host to preserve manual browsing on resize. */
    public int firstIndex() { return list.getFirstVisiblePosition(); }
    public int firstOffset() {
        View row = list.getChildAt(0); return row == null ? 0 : row.getTop() - list.getPaddingTop();
    }
    public void restore(int index, int offset) {
        if (released || lines.isEmpty()) return;
        cancelFollow();
        list.setSelectionFromTop(Math.max(0, Math.min(lines.size() - 1, index)), offset);
    }
    public void setBrowsing(boolean value) {
        if (released) return;
        spring.setBrowsing(value); followButton.setVisibility(value ? VISIBLE : GONE);
        syncRhythm();
        if (value) cancelFollow(); else requestFollow();
    }
    /** Core LyricsPanel rhythm gate; bars stay hidden until the host supplies real audio bands. */
    public void setRhythm(boolean enabled) {
        rhythm = enabled;
        syncRhythm();
    }
    /** Host hook so the audio source starts and stops with the exact Core gate. */
    public void setRhythmGateListener(Runnable listener) {
        rhythmGateListener = listener;
    }
    /** True only while the Core LyricsPanel gate allows live bands (not loading or failed). */
    public boolean rhythmActive() {
        if (released) return false;
        return RhythmRules.active(attached, rhythm, browsing(), foreground, !lines.isEmpty(), playing)
            && !"loading".equals(playbackPhase) && !"failed".equals(playbackPhase)
            && !"loading".equals(lyricState) && !"error".equals(lyricState);
    }
    public void setBands(float bass, float mids, float treble) {
        if (!rhythmActive()) return;
        bandsZero = bass == 0f && mids == 0f && treble == 0f;
        rhythmMeter.setBands(bass, mids, treble);
    }
    private void syncRhythm() {
        boolean visible = rhythm && !lines.isEmpty() && !browsing() && !released;
        boolean active = rhythmActive();
        rhythmMeter.setVisibility(visible ? VISIBLE : GONE);
        rhythmMeter.setActive(active);
        if (!active && !bandsZero) {
            rhythmMeter.setBands(0, 0, 0);
            bandsZero = true;
        }
        boolean changed = active != rhythmGate;
        rhythmGate = active;
        if (changed) {
            Runnable listener = rhythmGateListener;
            if (listener != null) listener.run();
        }
    }
    public void release() {
        if (released) return;
        released = true; cancelFollow();
        syncRhythm();
        for (int i = 0; i < list.getChildCount(); i++) {
            View child = list.getChildAt(i); if (child instanceof LineRow) ((LineRow) child).dispose();
        }
        list.setAdapter(null);
    }

    private void requestFollow() {
        if (released || spring.browsing() || followPosted) return;
        followPosted = true; post(followRequest);
    }
    private void cancelFollow() {
        removeCallbacks(springFrame); removeCallbacks(followRequest); followPosted = false;
        spring.reset(0); appliedScroll = 0;
    }
    private void followActive() {
        if (released || !attached || !foreground || spring.browsing() || active < 0 || active >= lines.size() || list.getHeight() <= 0) return;
        removeCallbacks(springFrame); spring.reset(0); appliedScroll = 0;
        int childIndex = active - list.getFirstVisiblePosition();
        View row = childIndex >= 0 && childIndex < list.getChildCount() ? list.getChildAt(childIndex) : null;
        int viewport = list.getHeight() - list.getPaddingTop() - list.getPaddingBottom();
        if (row == null || row.getHeight() <= 0) {
            int estimate = dp(style.size * 2 * style.gap / 100f + style.size * 1.2f);
            list.setSelectionFromTop(active, (viewport - estimate) / 2);
            // Once virtual layout has measured the row, correct its center without integrating estimates.
            list.post(() -> {
                if (released || spring.browsing() || !attached || !foreground) return;
                int at = active - list.getFirstVisiblePosition();
                View measured = at >= 0 && at < list.getChildCount() ? list.getChildAt(at) : null;
                if (measured != null && measured.getHeight() > 0) list.setSelectionFromTop(active, (list.getHeight() - measured.getHeight()) / 2);
            });
            return;
        }
        if (noMotion()) {
            list.setSelectionFromTop(active, (viewport - row.getHeight()) / 2); return;
        }
        followDistance = row.getTop() - list.getPaddingTop() + (row.getHeight() - viewport) / 2d;
        spring.target(followDistance, SystemClock.uptimeMillis(), false); postOnAnimation(springFrame);
    }

    private void showState(String state) {
        boolean empty = lines.isEmpty(); list.setVisibility(empty ? GONE : VISIBLE); stateBox.setVisibility(empty ? VISIBLE : GONE);
        if (!empty) return;
        int message = "error".equals(state) ? R.string.core_lyric_problem : "empty".equals(state) ? R.string.core_lyric_none
                : "paused".equals(playbackPhase) || playbackPhase == null && ready && !playing ? R.string.core_lyric_start
                : "failed".equals(playbackPhase) ? R.string.core_play_failed
                : R.string.core_fetching;
        stateLabel.setText(message); spinner.setVisibility("loading".equals(state) ? VISIBLE : GONE);
        retryButton.setVisibility("error".equals(state) ? VISIBLE : GONE);
    }
    private static void enable(View view, boolean value) { view.setEnabled(value); view.setAlpha(value ? 1 : .5f); }
    private FrameLayout button(String icon, int description, OnClickListener click) {
        FrameLayout button = new FrameLayout(getContext()); button.setFocusable(true); button.setClickable(true);
        button.setContentDescription(getContext().getString(description)); button.setOnClickListener(click);
        button.addView(new CoreIconView(getContext(), icon, colors.foreground, 16), new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER));
        PlayerMotion.press(button, true, style.reduceMotion);
        return button;
    }
    private LayoutParams lp(int widthDp, int heightDp) { return new LayoutParams(dp(widthDp), dp(heightDp)); }
    private int dp(float value) { return Ui.dp(getContext(), value); }
    private static Style copyStyle(Style input) {
        Style s = new Style(); if (input == null) return s;
        s.size = input.size == 19 || input.size == 23 || input.size == 28 ? input.size : 23;
        s.gap = input.gap == 35 || input.gap == 60 || input.gap == 85 ? input.gap : 60;
        s.secondary = input.secondary >= 0 && input.secondary <= 2 ? input.secondary : 1;
        s.centered = input.centered; s.still = input.still; s.reduceMotion = input.reduceMotion; s.sweep = input.sweep;
        s.mass = Double.isFinite(input.mass) && input.mass >= .2 && input.mass <= .5 ? input.mass : .3;
        s.stiffness = Double.isFinite(input.stiffness) && input.stiffness >= 100 && input.stiffness <= 320 ? input.stiffness : 200;
        s.damping = Double.isFinite(input.damping) && input.damping >= 8 && input.damping <= 30 ? input.damping : 15;
        return s;
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow(); attached = true;
        syncRhythm();
        for (int i = 0; i < list.getChildCount(); i++) {
            View child = list.getChildAt(i); if (child instanceof LineRow) ((LineRow) child).bind(((LineRow) child).index);
        }
        requestFollow();
    }
    @Override protected void onDetachedFromWindow() {
        attached = false; syncRhythm(); cancelFollow();
        for (int i = 0; i < list.getChildCount(); i++) {
            View child = list.getChildAt(i); if (child instanceof LineRow) ((LineRow) child).dispose();
        }
        super.onDetachedFromWindow();
    }

    private boolean noMotion() {
        return style.still || style.reduceMotion || (android.os.Build.VERSION.SDK_INT >= 26 && !android.animation.ValueAnimator.areAnimatorsEnabled());
    }

    private final class LinesAdapter extends BaseAdapter {
        @Override public int getCount() { return lines.size(); }
        @Override public LyricParser.Line getItem(int index) { return lines.get(index); }
        @Override public long getItemId(int index) { return index; }
        @Override public View getView(int index, View convert, ViewGroup parent) {
            LineRow row = convert instanceof LineRow ? (LineRow) convert : new LineRow(); row.bind(index); return row;
        }
    }
    private final class LineRow extends LinearLayout {
        final WordSweepView words;
        final TextView secondary;
        int index = -1;
        float opacity;
        LineRow() {
            super(LyricsPane.this.getContext()); setOrientation(VERTICAL);
            int vertical = dp(style.size * style.gap / 100f); setPadding(dp(12), vertical, dp(12), vertical);
            words = new WordSweepView(getContext()); words.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(words, new LayoutParams(-1, -2));
            secondary = Ui.text(getContext(), "", style.size * .68f, colors.muted, false);
            secondary.setGravity(style.centered ? Gravity.CENTER : Gravity.START);
            LayoutParams secondaryParams = new LayoutParams(-1, -2); secondaryParams.topMargin = dp(6); addView(secondary, secondaryParams);
            setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        }
        void settle() { animate().cancel(); setAlpha(opacity); }
        void dispose() { settle(); words.release(); }
        void bind(int index) {
            boolean recycled = this.index != index;
            this.index = index; LyricParser.Line line = lines.get(index); boolean highlighted = index == active;
            // WordSweepView applies the inactive -3sp itself; always pass the style's base size.
            words.bind(line, style.size, style.centered, colors.muted, colors.accent,
                    highlighted, style.sweep, style.still, noMotion(), duration > 0 ? duration : -1);
            words.sample(position, sampledAt, playing, foreground);
            String text = style.secondary == 1 ? line.translation : style.secondary == 2 ? line.phonetic : "";
            if (text == null) text = "";
            secondary.setText(text); secondary.setVisibility(text.isEmpty() ? GONE : VISIBLE);
            float goal = highlighted ? 1 : .72f;
            boolean changed = opacity != goal;
            opacity = goal;
            if (recycled || !foreground || !attached || noMotion()) settle();
            else if (changed) {
                animate().cancel();
                animate().alpha(goal).setInterpolator(PlayerMotion.EASE).setDuration(MotionRules.NORMAL).start();
            }
            setContentDescription(line.text + (text.isEmpty() ? "" : ", " + text));
        }
    }
}

package zone.yby.edgemusic;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

/** NightClock and RhythmStage (plain). Keep wake/dim timers across song and image refreshes. */
final class StagePane extends FrameLayout {
    private static final int INK = 0xfff2ede4;
    private final SharedPreferences prefs;
    private final boolean clock;
    private final LinearLayout middle, top, bottom;
    private TextView line, detail;
    private boolean active, dimmed, reduced, customizing;
    private int drift;
    private String songTitle = "";
    private long cue = -1;
    private float cueOpacity;
    private boolean barsVisible = true;
    private final Runnable hide = () -> controls(false);
    private final Runnable dim = () -> opacity(true);
    private final Runnable shift = new Runnable() {
        @Override public void run() {
            if (!active || !clock) return;
            drift = (drift + 1) % 4; moveClock(true); postDelayed(this, 60000);
        }
    };

    StagePane(Context c, SharedPreferences prefs, boolean clock, Runnable close, Runnable options, PlayerArtwork.Actions actions) {
        super(c); this.clock = clock; this.prefs = prefs;
        if (clock) setBackgroundColor(0xff050506);
        middle = Ui.column(c); middle.setGravity(Gravity.CENTER);
        top = Ui.row(c); bottom = Ui.row(c); bottom.setGravity(Gravity.CENTER);
        addView(middle, new LayoutParams(-1, -1, Gravity.CENTER));
        View gesture = new View(c);
        gesture.setContentDescription(c.getString(R.string.core_stage_hide_note));
        gesture.setOnClickListener(v -> {
            if (dimmed || top.getVisibility() != VISIBLE) wake();
            else { removeCallbacks(hide); controls(false); }
        });
        gesture.setOnLongClickListener(v -> { options.run(); return true; });
        PlayerArtwork.bindSwipe(gesture, new PlayerArtwork.Actions() {
            @Override public void swipe(double x, double y) {
                int action = PlayerVisuals.stageSwipe(clock, x, y);
                if (action == 2) close.run(); else if (action != 0) actions.step(action);
            }
            @Override public void inspect() { options.run(); }
            @Override public void step(int delta) { actions.step(delta); }
            @Override public void lyrics() { }
        });
        addView(gesture, new LayoutParams(-1, -1));
        int pad = dp(clock ? 14 : 10);
        top.setPadding(pad, pad, pad, 0); bottom.setPadding(0, 0, 0, pad);
        addView(top, new LayoutParams(-1, -2, Gravity.TOP));
        addView(bottom, new LayoutParams(-1, -2, Gravity.BOTTOM));
        top.addView(button(clock ? "x" : "chevron-down", clock ? R.string.core_clock_exit : R.string.core_stage_close, close));
        TextView title = text("", 16, false, 1); top.addView(title, Ui.weight());
        top.addView(button("sliders-horizontal", clock ? R.string.core_night_settings : R.string.core_stage_style, options));
    }

    void bind(Entry track, double width, double height, int size, int secondary, boolean reduced,
              View toggle, View heart, PlayerArtwork.Actions actions) {
        this.reduced = reduced;
        Context c = getContext();
        songTitle = track == null ? "" : track.title;
        ((TextView)top.getChildAt(1)).setText(clock ? "" : songTitle);
        bottom.removeAllViews(); middle.removeAllViews(); line = detail = null;
        cueOpacity = 0;
        boolean compact = height < (clock ? 460 : 480);
        int gap = dp(compact ? 6 : clock ? 14 : 16);
        int inset = dp((float)(width * (clock ? .07 : .06)));
        middle.setPadding(inset, dp(compact ? 52 : 72), inset, dp(compact ? 58 : 86));
        if (clock) {
            TextClock time = new TextClock(c);
            time.setFormat12Hour("HH:mm"); time.setFormat24Hour("HH:mm");
            time.setTextColor(INK); time.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            time.setIncludeFontPadding(false); time.setGravity(Gravity.CENTER);
            time.setTextSize(TypedValue.COMPLEX_UNIT_DIP, PlayerVisuals.clockSize(prefs.getInt("clockSize", 96), width, height));
            middle.addView(time, Ui.lp(-1, -2));
            if (!prefs.getBoolean("clockOnly", false)) {
                if (prefs.getBoolean("clockLyric", true)) {
                    line = text("", compact ? 16 : 21, false, compact ? 1 : 2);
                    addMiddle(line, gap, dp(compact ? 27 : 56));
                }
                if (track != null && prefs.getBoolean("clockArtist", true)) {
                    TextView artist = text(songTitle + (track.subtitle.isEmpty() ? "" : " · " + track.subtitle), 14, false, 1);
                    artist.setAlpha(.62f); addMiddle(artist, gap, -2);
                }
            }
            moveClock(false);
        } else {
            line = text("", size + (compact ? 0 : 6), true, compact ? 1 : 3);
            addMiddle(line, 0, dp((size + 16) * (compact ? 1 : 3)));
            if (!compact && secondary != 0) {
                detail = text("", 16, false, 2); detail.setAlpha(.68f); addMiddle(detail, gap, dp(46));
            }
        }
        if (track != null) {
            int space = dp(clock ? 16 : 20);
            bottom.addView(button("skip-back", R.string.core_prev_song, () -> actions.step(-1)));
            LinearLayout.LayoutParams play = Ui.lp(dp(52), dp(52)); play.leftMargin = play.rightMargin = space;
            bottom.addView(toggle, play);
            bottom.addView(button("skip-forward", R.string.core_next_song, () -> actions.step(1)));
            if (clock && heart != null) {
                LinearLayout.LayoutParams p = Ui.lp(dp(44), dp(44)); p.leftMargin = space; bottom.addView(heart, p);
            }
        }
    }
    void update(LyricParser.Line held, boolean hasLines, long next, boolean between, int secondary) {
        if (line == null) return;
        String value = held != null ? held.text : clock || hasLines ? "" : songTitle;
        if (!value.contentEquals(line.getText())) line.setText(value);
        if (clock) return;
        float opacity = between && held != null ? .72f : 1f;
        if (cueOpacity != opacity) {
            line.animate().cancel();
            if (reduced || !active || cueOpacity == 0) line.setAlpha(opacity);
            else line.animate().alpha(opacity).setDuration(MotionRules.NORMAL).setInterpolator(PlayerMotion.EASE).start();
            cueOpacity = opacity;
        }
        if (detail != null) {
            String other = held == null ? "" : secondary == 1 ? held.translation : held.phonetic;
            if (!other.contentEquals(detail.getText())) detail.setText(other);
        }
        long start = held == null ? -1 : held.start;
        if (cue == start) return;
        cue = start;
        if (!active || reduced || start < 0 || !prefs.getBoolean("moveLines", true)) return;
        boolean dense = PlayerVisuals.denseCue(prefs.getBoolean("softDense", true), start, next);
        middle.animate().cancel(); middle.setTranslationY(dp(dense ? 3 : 14));
        middle.animate().translationY(0).setDuration(dense ? 120 : 320).setInterpolator(new PathInterpolator(0, 0, .58f, 1)).start();
    }
    void foreground(boolean visible) {
        if (active == visible) return;
        active = visible; setKeepScreenOn(clock && visible);
        removeCallbacks(shift); cancelTimers();
        if (!visible) {
            middle.animate().cancel();
            if (clock) moveClock(false); else middle.setTranslationY(0);
            if (line != null && !clock) { line.animate().cancel(); line.setAlpha(cueOpacity); }
            top.animate().cancel(); bottom.animate().cancel();
            return;
        }
        wake(); if (clock) postDelayed(shift, 60000);
    }
    void options(boolean open) { customizing = open; wake(); }
    private void cancelTimers() { removeCallbacks(hide); removeCallbacks(dim); }
    void wake() {
        cancelTimers(); opacity(false); controls(true);
        if (!active || customizing) return;
        if (!clock || prefs.getBoolean("autoHide", true)) postDelayed(hide, prefs.getInt("hideSeconds", 4) * 1000L);
        if (clock && prefs.getBoolean("dim", true)) postDelayed(dim, prefs.getInt("dimSeconds", 12) * 1000L);
    }
    private void opacity(boolean dimmed) {
        this.dimmed = dimmed;
        float alpha = dimmed ? .32f : 1;
        top.setAlpha(alpha); bottom.setAlpha(alpha);
        if (clock && active && !reduced) middle.animate().alpha(alpha).setInterpolator(PlayerMotion.EASE).setDuration(MotionRules.SLOW).start();
        else middle.setAlpha(alpha);
    }
    private void controls(boolean visible) {
        barsVisible = visible;
        for (View bar : new View[]{top, bottom}) {
            boolean entering = visible && (bar.getVisibility() != VISIBLE || bar.getAlpha() < 1);
            bar.animate().cancel(); bar.setTranslationY(0);
            if (!visible && !reduced && active) {
                bar.animate().alpha(0).setDuration(MotionRules.FAST).setInterpolator(PlayerMotion.EASE)
                    .withEndAction(() -> { if (!barsVisible) bar.setVisibility(INVISIBLE); }).start();
            } else {
                bar.setVisibility(visible ? VISIBLE : INVISIBLE); bar.setAlpha(dimmed ? .32f : 1);
                if (entering && !reduced) PlayerMotion.enter(bar, 6, 1);
            }
        }
    }
    private void moveClock(boolean animate) {
        int x = dp(drift < 2 ? -5 : 5), y = dp(drift % 2 == 1 ? 6 : -6);
        if (animate && !reduced) middle.animate().translationX(x).translationY(y).setDuration(MotionRules.SLOW).setInterpolator(PlayerMotion.EASE).start();
        else { middle.setTranslationX(x); middle.setTranslationY(y); }
    }
    private View button(String name, int description, Runnable click) {
        FrameLayout v = new FrameLayout(getContext()); v.setLayoutParams(Ui.lp(dp(44), dp(44)));
        v.setFocusable(true); v.setContentDescription(getContext().getString(description));
        if (!clock) v.setBackground(Ui.round(0x1affffff, 15, getContext()));
        v.addView(new CoreIconView(getContext(), name, INK, 21), new LayoutParams(dp(21), dp(21), Gravity.CENTER));
        v.setOnClickListener(t -> { wake(); click.run(); }); return v;
    }
    private TextView text(String value, int size, boolean bold, int lines) {
        TextView t = Ui.text(getContext(), value, size, INK, bold);
        t.setGravity(Gravity.CENTER); t.setIncludeFontPadding(false); Ui.trim(t, lines); return t;
    }
    private void addMiddle(TextView view, int gap, int height) {
        LinearLayout.LayoutParams lp = Ui.lp(-1, height); lp.topMargin = gap; middle.addView(view, lp);
    }
    private int dp(float value) { return Ui.dp(getContext(), value); }
}

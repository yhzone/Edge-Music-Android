package zone.yby.edgemusic;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Native content counterpart of music/LibraryLanding.ets; the caller owns scrolling and gutters. */
public final class LibraryLandingView extends LinearLayout {
    public interface Actions {
        void open(String route);
        void services();
        void play(List<Entry> tracks, int index);
    }

    private final Palette palette;
    private final Actions actions;
    private final List<Entry> history;

    public LibraryLandingView(Context context, Palette palette, boolean mine,
                              List<Entry> history, Actions actions) {
        super(context);
        if (palette == null || actions == null) throw new IllegalArgumentException("Palette and Actions are required");
        this.palette = palette;
        this.actions = actions;
        this.history = Collections.unmodifiableList(new ArrayList<Entry>(
                history == null ? Collections.<Entry>emptyList() : history));
        setOrientation(VERTICAL);
        setLayoutParams(new ViewGroup.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        setPadding(0, 0, 0, dp(12));
        if (mine) buildMine(); else buildHome();
    }

    private void buildHome() {
        addView(welcome(), matchWrap());
        LinearLayout quick = column();
        TextView title = text(R.string.core_home_quick, 19, palette.ink, true);
        heading(title);
        LayoutParams titleParams = matchWrap();
        titleParams.leftMargin = dp(4);
        titleParams.bottomMargin = dp(14); // Column gap 12 plus source title's bottom margin 2.
        quick.addView(title, titleParams);
        LinearLayout first = row();
        addTile(first, "offline", R.string.core_device_music, R.string.core_quick_import, "folder", palette.accent, false);
        addTile(first, "history", R.string.core_listening_title, R.string.core_quick_stats, "clock", chart2(), true);
        quick.addView(first, matchWrap());
        LinearLayout second = row();
        addTile(second, "local", R.string.core_my_collection, R.string.core_quick_lists, "heart", chart1(), false);
        addTile(second, "library", R.string.core_nav_cloud, R.string.core_quick_cloud, "cloud", chart4(), true);
        LayoutParams secondParams = matchWrap(); secondParams.topMargin = dp(12);
        quick.addView(second, secondParams);
        LayoutParams quickParams = matchWrap(); quickParams.topMargin = dp(16);
        addView(quick, quickParams);
    }

    private View welcome() {
        FrameLayout card = new FrameLayout(getContext());
        card.setMinimumHeight(dp(164));
        card.setBackground(Ui.round(palette.surface, 26, getContext()));
        card.setClipToOutline(true);
        card.addView(new WelcomeArtwork(getContext()), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout words = column();
        words.setPadding(dp(20), dp(18), dp(122), dp(18));
        words.addView(text(R.string.core_start_title, 24, palette.ink, true), matchWrap());
        TextView caption = text(R.string.core_start_caption, 14, palette.muted, false);
        caption.setLineSpacing(dp(21) - caption.getPaint().getFontSpacing(), 1f);
        LayoutParams captionParams = matchWrap(); captionParams.topMargin = dp(10);
        words.addView(caption, captionParams);

        LinearLayout connect = row();
        connect.setGravity(Gravity.CENTER);
        connect.setMinimumHeight(dp(32));
        connect.setPadding(dp(12), dp(7), dp(12), dp(7));
        connect.addView(icon("arrow-right", Color.WHITE, 14), new LayoutParams(dp(14), dp(14)));
        TextView buttonText = text(R.string.core_start_connect, 13, Color.WHITE, true);
        LayoutParams buttonTextParams = new LayoutParams(-2, -2); buttonTextParams.leftMargin = dp(6);
        connect.addView(buttonText, buttonTextParams);
        clickable(connect, getContext().getString(R.string.core_start_connect), palette.accent, 12,
                new OnClickListener() { @Override public void onClick(View v) { actions.services(); } });
        LayoutParams connectParams = new LayoutParams(-2, -2); connectParams.topMargin = dp(20);
        words.addView(connect, connectParams);
        card.addView(words, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL | Gravity.START));
        return card;
    }

    private void addTile(LinearLayout parent, final String route, int titleId, int noteId,
                         String iconName, int tint, boolean gap) {
        LinearLayout tile = column();
        tile.setPadding(dp(16), dp(12), dp(12), dp(12));
        LinearLayout top = row();
        FrameLayout badge = new FrameLayout(getContext());
        badge.setBackground(Ui.round(Palette.withAlpha(tint, 31), 13, getContext()));
        badge.addView(icon(iconName, tint, 21), new FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER));
        top.addView(badge, new LayoutParams(dp(34), dp(34)));
        View space = new View(getContext()); top.addView(space, new LayoutParams(0, 1, 1));
        top.addView(icon("chevron-right", palette.muted, 16), new LayoutParams(dp(16), dp(16)));
        LayoutParams topParams = matchWrap(); topParams.bottomMargin = dp(9);
        tile.addView(top, topParams);
        TextView title = text(titleId, 17, palette.ink, false);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tile.addView(title, matchWrap());
        LayoutParams noteParams = matchWrap(); noteParams.topMargin = dp(5);
        tile.addView(text(noteId, 13, palette.muted, false), noteParams);
        clickable(tile, getContext().getString(titleId) + ", " + getContext().getString(noteId), palette.surface, 20,
                new OnClickListener() { @Override public void onClick(View v) { actions.open(route); } });
        LayoutParams tileParams = new LayoutParams(0, -1, 1);
        if (gap) tileParams.leftMargin = dp(12);
        parent.addView(tile, tileParams);
        parent.setBaselineAligned(false);
    }

    private void buildMine() {
        LinearLayout shortcuts = surfaceCard();
        shortcuts.addView(shortcut("local", R.string.core_my_collection, "heart"), matchWrap());
        shortcuts.addView(shortcut("library", R.string.core_nav_cloud, "cloud"), matchWrap());
        shortcuts.addView(shortcut("offline", R.string.core_offline_title, "download"), matchWrap());
        shortcuts.addView(shortcut("history", R.string.core_listening_title, "clock"), matchWrap());
        addView(shortcuts, matchWrap());
        LinearLayout services = surfaceCard();
        services.addView(shortcut("services", R.string.core_services, "users"), matchWrap());
        LayoutParams servicesParams = matchWrap(); servicesParams.topMargin = dp(16);
        addView(services, servicesParams);
        if (history.isEmpty()) return;

        LinearLayout historyHeader = row();
        TextView title = text(R.string.core_my_plays, 19, palette.ink, true);
        heading(title); historyHeader.addView(title, new LayoutParams(0, -2, 1));
        TextView all = text(R.string.core_all_history, 13, palette.accent, true);
        all.setGravity(Gravity.CENTER); all.setPadding(dp(10), dp(8), dp(10), dp(8));
        clickable(all, getContext().getString(R.string.core_all_history), Color.TRANSPARENT, 12,
                new OnClickListener() { @Override public void onClick(View v) { actions.open("history"); } });
        historyHeader.addView(all, new LayoutParams(-2, -2));
        LayoutParams headerParams = matchWrap(); headerParams.topMargin = dp(16);
        addView(historyHeader, headerParams);

        LinearLayout tracks = surfaceCard(); tracks.setPadding(dp(16), dp(16), dp(16), dp(16));
        for (int index = 0; index < Math.min(5, history.size()); index++) {
            final int trackIndex = index;
            Entry entry = history.get(index);
            if (entry == null) continue;
            LinearLayout track = row();
            track.addView(cover(entry), new LayoutParams(dp(44), dp(44)));
            LinearLayout labels = column();
            TextView trackTitle = text(entry.title, 16, palette.ink, false);
            trackTitle.setSingleLine(true); trackTitle.setEllipsize(TextUtils.TruncateAt.END);
            labels.addView(trackTitle, matchWrap());
            TextView subtitle = text(entry.subtitle, 13, palette.muted, false);
            subtitle.setSingleLine(true); subtitle.setEllipsize(TextUtils.TruncateAt.END);
            LayoutParams subtitleParams = matchWrap(); subtitleParams.topMargin = dp(4);
            labels.addView(subtitle, subtitleParams);
            LayoutParams labelsParams = new LayoutParams(0, -2, 1); labelsParams.leftMargin = dp(12);
            track.addView(labels, labelsParams);
            LayoutParams playParams = new LayoutParams(dp(18), dp(18)); playParams.leftMargin = dp(12);
            track.addView(icon("play", palette.accent, 18), playParams);
            clickable(track, safe(entry.title) + ", " + safe(entry.subtitle), Color.TRANSPARENT, 8,
                    new OnClickListener() { @Override public void onClick(View v) {
                        // Display only five rows, but never truncate the queue passed to playback.
                        actions.play(new ArrayList<Entry>(history), trackIndex);
                    } });
            LayoutParams trackParams = matchWrap(); if (tracks.getChildCount() > 0) trackParams.topMargin = dp(18);
            tracks.addView(track, trackParams);
        }
        LayoutParams tracksParams = matchWrap(); tracksParams.topMargin = dp(16);
        addView(tracks, tracksParams);
    }

    private View shortcut(final String route, int titleId, String iconName) {
        LinearLayout row = row(); row.setPadding(dp(18), dp(17), dp(18), dp(17));
        row.addView(icon(iconName, palette.accent, 22), new LayoutParams(dp(22), dp(22)));
        TextView label = text(titleId, 16, palette.ink, false);
        LayoutParams labelParams = new LayoutParams(0, -2, 1); labelParams.leftMargin = dp(14);
        row.addView(label, labelParams);
        row.addView(icon("chevron-right", palette.muted, 16), new LayoutParams(dp(16), dp(16)));
        clickable(row, getContext().getString(titleId), Color.TRANSPARENT, 0,
                new OnClickListener() { @Override public void onClick(View v) {
                    if ("services".equals(route)) actions.services(); else actions.open(route);
                } });
        return row;
    }

    private FrameLayout cover(Entry entry) {
        FrameLayout holder = new FrameLayout(getContext());
        // SparkUI's muted surface is neutral; derive it from the supplied palette, not Ui.colors.
        holder.setBackground(Ui.round(Palette.withAlpha(palette.ink, 14), 12, getContext()));
        holder.setClipToOutline(true);
        holder.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        holder.addView(icon("music", palette.accent, 24), new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        String source = Ui.cover(entry);
        if (!source.isEmpty()) {
            ImageView art = new ImageView(getContext());
            art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            holder.addView(art, new FrameLayout.LayoutParams(-1, -1));
            Ui.loadCover(source, 160, art);
        }
        return holder;
    }

    private LinearLayout surfaceCard() {
        LinearLayout card = column();
        card.setBackground(Ui.round(palette.surface, 20, getContext())); card.setClipToOutline(true);
        return card;
    }

    private void clickable(View view, String label, int fill, float radius, OnClickListener listener) {
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(Palette.withAlpha(palette.accent, 36)),
                Ui.round(fill, radius, getContext()), Ui.round(Color.WHITE, radius, getContext())));
        view.setContentDescription(label);
        view.setFocusable(true); view.setOnClickListener(listener);
        view.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        view.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info); info.setClassName(Button.class.getName());
            }
        });
        // Read the parent label once instead of repeating all of its decorative descendants.
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                group.getChildAt(i).setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            }
        }
    }

    private TextView text(int resource, float size, int color, boolean bold) {
        return text(getContext().getString(resource), size, color, bold);
    }
    private TextView text(String value, float size, int color, boolean bold) {
        TextView text = new TextView(getContext()); text.setText(safe(value)); text.setTextSize(size);
        text.setTextColor(color); text.setIncludeFontPadding(false);
        if (bold) text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return text;
    }
    private void heading(TextView view) { if (Build.VERSION.SDK_INT >= 28) view.setAccessibilityHeading(true); }
    private CoreIconView icon(String name, int color, float size) { return new CoreIconView(getContext(), name, color, size); }
    private LinearLayout column() { LinearLayout layout = new LinearLayout(getContext()); layout.setOrientation(VERTICAL); return layout; }
    private LinearLayout row() { LinearLayout layout = new LinearLayout(getContext()); layout.setOrientation(HORIZONTAL); layout.setGravity(Gravity.CENTER_VERTICAL); return layout; }
    private LayoutParams matchWrap() { return new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT); }
    private int dp(float value) { return Ui.dp(getContext(), value); }
    private static String safe(String value) { return value == null ? "" : value; }

    // Palette exposes no SparkUI chart tokens; keep the three secondary icon tones local.
    private int chart1() { return palette.dark ? 0xFFFB923C : 0xFFEA580C; }
    private int chart2() { return palette.dark ? 0xFF2DD4BF : 0xFF0D9488; }
    private int chart4() { return palette.dark ? 0xFFC084FC : 0xFF9333EA; }

    /** Static artwork only: no animation, audio, font asset, or network access. */
    private final class WelcomeArtwork extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] rings = {158, 150, 146, 142, 138, 132, 128, 124, 120, 116, 110, 106, 102, 98, 94, 90, 82};
        private final float[] sweepStops = {0f, .17f, .29f, .5f, .67f, .81f, 1f};
        private Shader wash;
        private Shader vinyl;

        WelcomeArtwork(Context context) {
            super(context); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            double angle = Math.toRadians(112);
            float x = (float) Math.sin(angle), y = (float) -Math.cos(angle);
            float span = Math.abs(w * x) + Math.abs(h * y);
            wash = new LinearGradient(w / 2f - x * span / 2f, h / 2f - y * span / 2f,
                    w / 2f + x * span / 2f, h / 2f + y * span / 2f,
                    Palette.withAlpha(palette.accent, 11), Palette.withAlpha(palette.accent, 66), Shader.TileMode.CLAMP);
            vinyl = new SweepGradient(w - dp(29), h / 2f + dp(4),
                    new int[]{palette.vinyl, palette.groove, palette.vinyl, palette.vinyl,
                            palette.groove, palette.vinyl, palette.vinyl}, sweepStops);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            paint.setStyle(Paint.Style.FILL); paint.setColor(palette.surface); paint.setShader(null);
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            paint.setShader(wash); canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            float cx = getWidth() - dp(29), cy = getHeight() / 2f + dp(4);
            paint.setShader(null); paint.setColor(palette.vinyl);
            paint.setShadowLayer(dp(22), 0, dp(10), 0x36000000);
            canvas.drawCircle(cx, cy, dp(83), paint); paint.clearShadowLayer();
            paint.setShader(vinyl); canvas.drawCircle(cx, cy, dp(83), paint); paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(.6f * getResources().getDisplayMetrics().density);
            paint.setColor(0x24FFFFFF);
            for (float diameter : rings) canvas.drawCircle(cx, cy, diameter * getResources().getDisplayMetrics().density / 2f, paint);
            paint.setStyle(Paint.Style.FILL); paint.setColor(palette.accent); canvas.drawCircle(cx, cy, dp(36), paint);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(getResources().getDisplayMetrics().density);
            paint.setColor(0x73FFFFFF); canvas.drawCircle(cx, cy, 30.5f * getResources().getDisplayMetrics().density, paint);
            paint.setStyle(Paint.Style.FILL); paint.setColor(palette.vinyl); canvas.drawCircle(cx, cy, dp(7), paint);
            paint.setColor(palette.surface); canvas.drawCircle(cx, cy, 3.5f * getResources().getDisplayMetrics().density, paint);
        }
    }
}

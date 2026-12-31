package zone.yby.edgemusic;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Virtualized queue snapshot. Its owner validates identity before applying callbacks. */
public final class QueuePane extends LinearLayout {
    public interface Actions {
        void close();
        void jump(Entry entry, int index);
        void inspect(Entry entry);
    }

    private final Palette colors;
    private final List<Entry> entries;
    private final int current;
    private final boolean still;
    private final Actions actions;
    private final ListView list;
    private int pendingIndex;
    private int pendingOffset;

    public QueuePane(Context context, Palette palette, List<Entry> entries, int current,
            boolean still, Actions actions) {
        super(context);
        this.colors = palette;
        this.entries = entries == null ? Collections.<Entry>emptyList() : new ArrayList<>(entries);
        this.current = current >= 0 && current < this.entries.size() ? current : -1;
        this.still = still;
        this.actions = actions;
        setOrientation(VERTICAL);

        LinearLayout header = Ui.row(context);
        FrameLayout back = iconButton("chevron-left", context.getString(R.string.core_dismiss_queue));
        back.setOnClickListener(v -> actions.close());
        header.addView(back, new LayoutParams(dp(40), dp(40)));
        TextView title = Ui.text(context, context.getString(R.string.core_queue_title), 17, colors.ink, true);
        Ui.trim(title, 1);
        LayoutParams titleParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        titleParams.leftMargin = dp(8);
        header.addView(title, titleParams);
        TextView count = Ui.text(context, String.format(Locale.getDefault(), "%d / %d",
                this.current + 1, this.entries.size()), 13, colors.muted, false);
        LayoutParams countParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        countParams.leftMargin = dp(8);
        header.addView(count, countParams);
        TextView locate = Ui.text(context, context.getString(R.string.core_queue_locate), 13, colors.ink, false);
        locate.setGravity(Gravity.CENTER);
        locate.setPadding(dp(10), dp(8), dp(10), dp(8));
        locate.setMinHeight(dp(40));
        locate.setContentDescription(context.getString(R.string.core_queue_locate));
        locate.setEnabled(this.current >= 0);
        locate.setAlpha(this.current >= 0 ? 1f : 0.5f);
        locate.setOnClickListener(v -> locateCurrent());
        LayoutParams locateParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        locateParams.leftMargin = dp(8);
        header.addView(locate, locateParams);
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        list = new ListView(context);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setCacheColorHint(Color.TRANSPARENT);
        list.setSelector(android.R.color.transparent);
        list.setBackground(Ui.round(colors.surface, 18, context));
        list.setClipToOutline(true);
        list.setAdapter(new QueueAdapter());
        list.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < this.entries.size()) {
                this.actions.jump(this.entries.get(position), position);
            }
        });
        LayoutParams listParams = new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1);
        listParams.topMargin = dp(12);
        addView(list, listParams);
        // Match Core initialIndex. A subsequent restore overrides this before layout.
        restore(Math.max(0, this.current), 0);
    }

    /** First visible snapshot index, including any partially visible row. */
    public int firstIndex() {
        return list.getChildCount() == 0 ? pendingIndex : list.getFirstVisiblePosition();
    }

    /** Pixel offset relative to the list's top content edge; may be negative. */
    public int firstOffset() {
        View first = list.getChildAt(0);
        return first == null ? pendingOffset : first.getTop() - list.getPaddingTop();
    }

    /** Restore synchronously; ListView retains this request until its next layout. */
    public void restore(int index, int offset) {
        pendingIndex = Math.max(0, Math.min(index, Math.max(0, entries.size() - 1)));
        pendingOffset = offset;
        list.setSelectionFromTop(pendingIndex, offset);
    }

    private void locateCurrent() {
        if (current < 0) return;
        View sample = list.getChildAt(0);
        int rowHeight = sample == null ? dp(66) : sample.getHeight();
        int offset = Math.max(0, (list.getHeight() - list.getPaddingTop()
                - list.getPaddingBottom() - rowHeight) / 2);
        pendingIndex = current;
        pendingOffset = offset;
        if (still) list.setSelectionFromTop(current, offset);
        else list.smoothScrollToPositionFromTop(current, offset);
    }

    private FrameLayout iconButton(String icon, String label) {
        FrameLayout button = new FrameLayout(getContext());
        button.setContentDescription(label);
        button.setFocusable(true);
        button.setClickable(true);
        button.addView(new CoreIconView(getContext(), icon, colors.ink, 18),
                new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        return button;
    }

    private int dp(float value) { return Ui.dp(getContext(), value); }

    private String source(Entry entry) {
        if ("local".equals(entry.provider)) return getContext().getString(R.string.core_device_label);
        if ("netease".equals(entry.provider)) return getContext().getString(R.string.core_source_ncm);
        return getContext().getString(R.string.core_source_omsp);
    }

    private static String clock(long milliseconds) {
        long seconds = Math.max(0, milliseconds / 1000);
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    private final class QueueAdapter extends BaseAdapter {
        @Override public int getCount() { return entries.size(); }
        @Override public Entry getItem(int position) { return entries.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            QueueRow row = convertView instanceof QueueRow ? (QueueRow) convertView : new QueueRow();
            row.bind(getItem(position), position);
            return row;
        }
    }

    private final class QueueRow extends LinearLayout {
        private final ImageView image;
        private final TextView title;
        private final TextView source;
        private final TextView subtitle;
        private final TextView trailing;
        private final CoreIconView chevron;
        private final FrameLayout more;
        private String coverUrl;

        QueueRow() {
            super(QueuePane.this.getContext());
            Context context = getContext();
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(12), dp(9), dp(12), dp(9));
            FrameLayout cover = new FrameLayout(context);
            cover.setBackground(Ui.round(colors.accentSoft, 9, context));
            cover.setClipToOutline(true);
            cover.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            cover.addView(new CoreIconView(context, "list-music", colors.accent, 20),
                    new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
            image = new ImageView(context);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.addView(image, new FrameLayout.LayoutParams(-1, -1));
            addView(cover, new LayoutParams(dp(48), dp(48)));
            LinearLayout details = Ui.column(context);
            title = Ui.text(context, "", 16, colors.ink, false);
            title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            Ui.trim(title, 1);
            details.addView(title, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            source = Ui.text(context, "", 11, colors.accent, false);
            subtitle = Ui.text(context, "", 12, colors.muted, false);
            Ui.trim(source, 1);
            Ui.trim(subtitle, 1);
            LinearLayout metadata = new LinearLayout(context) {
                @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
                    super.onSizeChanged(w, h, oldw, oldh);
                    source.setMaxWidth(Math.max(0, Math.round(w * 0.48f)));
                }
            };
            metadata.setOrientation(HORIZONTAL);
            metadata.setGravity(Gravity.CENTER_VERTICAL);
            metadata.addView(source, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            LayoutParams subtitleParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
            subtitleParams.leftMargin = dp(6);
            metadata.addView(subtitle, subtitleParams);
            LayoutParams metadataParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            metadataParams.topMargin = dp(5);
            details.addView(metadata, metadataParams);
            LayoutParams detailsParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
            detailsParams.leftMargin = dp(12);
            addView(details, detailsParams);
            trailing = Ui.text(context, "", 12, colors.muted, false);
            LayoutParams trailingParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            trailingParams.leftMargin = dp(12);
            addView(trailing, trailingParams);
            chevron = new CoreIconView(context, "chevron-right", colors.muted, 16);
            LayoutParams chevronParams = new LayoutParams(dp(16), dp(16));
            chevronParams.leftMargin = dp(12);
            addView(chevron, chevronParams);
            more = iconButton("more-horizontal", context.getString(R.string.core_song_options));
            more.setFocusable(false); // Keep ListView row clicks while retaining a separate action.
            LayoutParams moreParams = new LayoutParams(dp(40), dp(40));
            moreParams.leftMargin = dp(12);
            addView(more, moreParams);
        }

        void bind(Entry entry, int position) {
            title.setText(entry.title);
            title.setTextColor(current >= 0 && entries.get(current).identity().equals(entry.identity())
                    ? colors.accent : colors.ink);
            source.setText(source(entry));
            subtitle.setText(entry.subtitle);
            boolean song = entry.isSong();
            chevron.setVisibility(song ? GONE : VISIBLE);
            more.setVisibility(song ? VISIBLE : GONE);
            more.setOnClickListener(v -> actions.inspect(entry));
            trailing.setText(!entry.playable ? getContext().getString(R.string.core_unavailable)
                    : entry.duration > 0 ? clock(entry.duration) : "");
            trailing.setVisibility(song && (!entry.playable || entry.duration > 0) ? VISIBLE : GONE);
            setAlpha(entry.playable ? 1f : 0.55f);
            setBackgroundColor(position == current ? colors.accentSoft : Color.TRANSPARENT);
            String url = Ui.cover(entry);
            if (coverUrl == null || !coverUrl.equals(url)) {
                coverUrl = url;
                Ui.loadCover(url, 160, image);
            }
        }
    }
}

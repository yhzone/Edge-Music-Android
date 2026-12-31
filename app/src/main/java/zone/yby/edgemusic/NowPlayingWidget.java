package zone.yby.edgemusic;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import zone.yby.edgemusic.NowPlayingWidgetState.Layout;

/** The two picker entries share live playback state, never persisted credentials or playback commands. */
public class NowPlayingWidget extends AppWidgetProvider {
    public static final class Lyrics extends NowPlayingWidget { }

    private static final String CONTROL = "zone.yby.edgemusic.WIDGET_CONTROL";
    private static final NowPlayingWidgetState<Bitmap> EMPTY =
            new NowPlayingWidgetState<>(null, "", "", "", null, false, false, false);
    private static volatile NowPlayingWidgetState<Bitmap> current;

    // Main thread, before publishing a different track (including same-title tracks).
    static void trackChanged() { current = null; }

    static void update(Context context, String title, String subtitle, String lyric, Bitmap artwork,
                       boolean playing, boolean canLike, boolean liked) {
        NowPlayingWidgetState<Bitmap> old = current;
        NowPlayingWidgetState<Bitmap> next = new NowPlayingWidgetState<>(old, title, subtitle, lyric,
                artwork, playing, canLike, liked);
        if (!next.needsFull(old) && !next.controlsChanged(old) && next.lyric.equals(old.lyric)) return;
        current = next;
        Context app = context.getApplicationContext();
        WORKER.execute(() -> {
            if (current == next) publish(app, false);
        });
    }

    @Override public void onReceive(Context context, Intent intent) {
        if (!CONTROL.equals(intent.getAction())) {
            super.onReceive(context, intent);
            return;
        }
        MainActivity activity = MainActivity.active();
        NowPlayingWidgetState<Bitmap> state = current;
        if (activity == null || state == null) {
            // The launcher may retain the last RemoteViews after a process kill. Replace with
            // open-player intents, never start playback or a service from an orphaned click.
            current = EMPTY;
            refresh(context);
            return;
        }
        Uri data = intent.getData();
        if (data == null || !state.accepts(data.getHost(), data.getLastPathSegment())) return;
        int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        AppWidgetProviderInfo info = AppWidgetManager.getInstance(context).getAppWidgetInfo(id);
        if (info != null && (new ComponentName(context, NowPlayingWidget.class).equals(info.provider)
                || new ComponentName(context, Lyrics.class).equals(info.provider))) {
            activity.widgetAction(data.getLastPathSegment());
        }
    }

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) { refresh(context); }
    @Override public void onDeleted(Context context, int[] ids) { refresh(context); }
    @Override public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager,
                                                    int id, Bundle options) { refresh(context); }

    private void refresh(Context context) {
        Context app = context.getApplicationContext();
        PendingResult result = goAsync();
        WORKER.execute(() -> {
            try { publish(app, true); } finally { result.finish(); }
        });
    }

    // Worker-owned caches. Host lifecycle broadcasts invalidate the list, so a lyric change
    // with no installed widgets does not cross Binder or touch artwork.
    private static final Executor WORKER = Executors.newSingleThreadExecutor();
    private static List<Card> cards;
    private static int orientation;
    private static Bitmap source, thumbnail, backdrop;

    private static void publish(Context context, boolean refresh) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int direction = context.getResources().getConfiguration().orientation;
        if (refresh || cards == null || direction != orientation) {
            List<Card> updated = new ArrayList<>();
            try {
                boolean landscape = direction == Configuration.ORIENTATION_LANDSCAPE;
                for (Class<?> provider : new Class<?>[] {NowPlayingWidget.class, Lyrics.class}) {
                    for (int id : manager.getAppWidgetIds(new ComponentName(context, provider))) {
                        updated.add(new Card(id, manager.getAppWidgetOptions(id), landscape, provider == Lyrics.class));
                    }
                }
            } catch (RuntimeException unavailable) {
                cards = null;
                return;
            }
            cards = updated;
            orientation = direction;
        }
        NowPlayingWidgetState<Bitmap> snapshot = current;
        NowPlayingWidgetState<Bitmap> value = snapshot == null ? EMPTY : snapshot;
        prepareArt(cards.isEmpty() ? null : value.artwork);
        for (Card card : cards) {
            if (current != snapshot) return;
            try {
                card.send(context, manager, value, true);
            } catch (RuntimeException unavailable) {
                // One removed host or bitmap limit must not starve the other instances.
                card.last = null;
                try { card.send(context, manager, value, false); } catch (RuntimeException ignored) { }
            }
        }
    }

    private static void prepareArt(Bitmap artwork) {
        if (source == artwork) return;
        source = artwork;
        thumbnail = backdrop = null;
        if (artwork == null || artwork.isRecycled()) return;
        try {
            int w = artwork.getWidth(), h = artwork.getHeight(), side = Math.min(w, h);
            int size = Math.min(192, side);
            Bitmap image = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            int x = (w - side) / 2, y = (h - side) / 2;
            new Canvas(image).drawBitmap(artwork, new Rect(x, y, x + side, y + side),
                    new Rect(0, 0, size, size), new Paint(Paint.FILTER_BITMAP_FLAG));
            thumbnail = image;
            // Core scales the blurred image by 1.35. Keep just the central 74% and run
            // the player's blur on a small field of album colors, once per artwork.
            int inset = size * 13 / 100;
            Bitmap crop = Bitmap.createBitmap(image, inset, inset, size - 2 * inset, size - 2 * inset);
            int[] colors = new int[48 * 48];
            Bitmap.createScaledBitmap(crop, 48, 48, true).getPixels(colors, 0, 48, 0, 0, 48, 48);
            PlayerVisuals.soften(colors, 48, 4);
            backdrop = Bitmap.createBitmap(colors, 48, 48, Bitmap.Config.ARGB_8888);
        } catch (RuntimeException unreadable) { /* Missing artwork leaves fully usable controls. */ }
    }

    private static final class Card {
        final int id, layoutId, height;
        final Layout layout;
        NowPlayingWidgetState<Bitmap> last;

        Card(int id, Bundle options, boolean landscape, boolean lyrics) {
            this.id = id;
            // Legacy hosts supply portrait minWidth/maxHeight, landscape maxWidth/minHeight.
            int w = options.getInt(landscape ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
                    : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
            int h = options.getInt(landscape ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
                    : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
            if (w <= 0) w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250);
            if (h <= 0) h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110);
            height = h;
            layout = NowPlayingWidgetState.layout(w, h, lyrics);
            switch (layout) {
                case COMPACT: layoutId = R.layout.widget_compact; break;
                case SQUARE: layoutId = R.layout.widget_square; break;
                case LYRICS: layoutId = R.layout.widget_lyrics; break;
                default: layoutId = R.layout.widget_wide;
            }
        }

        void send(Context context, AppWidgetManager manager, NowPlayingWidgetState<Bitmap> value, boolean art) {
            boolean full = value.needsFull(last);
            RemoteViews views = new RemoteViews(context.getPackageName(), layoutId);
            String product = context.getString(R.string.core_product_name);
            String music = context.getString(R.string.core_form_music);
            views.setTextViewText(R.id.widget_line, value.line(layout, product, music));
            if (full || value.controlsChanged(last)) {
                PendingIntent open = PlaybackService.openPlayer(context);
                if (full) bindTrack(context, views, value, open, art);
                views.setImageViewResource(R.id.widget_toggle,
                        value.playing ? R.drawable.widget_pause : R.drawable.widget_play);
                views.setContentDescription(R.id.widget_toggle,
                        context.getString(value.playing ? R.string.core_pause_music : R.string.core_play_music));
                views.setViewVisibility(R.id.widget_like, value.canLike ? View.VISIBLE : View.GONE);
                if (value.canLike) {
                    views.setImageViewResource(R.id.widget_like,
                            value.liked ? R.drawable.widget_liked : R.drawable.widget_like);
                    views.setContentDescription(R.id.widget_like,
                            context.getString(value.liked ? R.string.core_heart_yes : R.string.core_heart_no));
                    bind(context, views, value, open, R.id.widget_like, value.liked ? "unlike" : "like");
                }
                bind(context, views, value, open, R.id.widget_previous, "previous");
                bind(context, views, value, open, R.id.widget_toggle, value.playing ? "pause" : "play");
                bind(context, views, value, open, R.id.widget_next, "next");
            }
            if (full) manager.updateAppWidget(id, views);
            else manager.partiallyUpdateAppWidget(id, views);
            last = value;
        }

        private void bindTrack(Context context, RemoteViews views, NowPlayingWidgetState<Bitmap> value,
                               PendingIntent open, boolean art) {
            views.setOnClickPendingIntent(R.id.widget_root, open);
            if (art && backdrop != null) views.setImageViewBitmap(R.id.widget_backdrop, backdrop);
            else views.setImageViewResource(R.id.widget_backdrop, 0);
            if (layout == Layout.COMPACT) return;
            views.setOnClickPendingIntent(R.id.widget_cover, open);
            if (art && thumbnail != null) views.setImageViewBitmap(R.id.widget_cover, thumbnail);
            else views.setImageViewResource(R.id.widget_cover, R.drawable.widget_placeholder);
            views.setTextViewText(R.id.widget_title, value.title.isEmpty()
                    ? context.getString(R.string.core_product_name) : value.title);
            if (layout != Layout.LYRICS) {
                views.setTextViewText(R.id.widget_subtitle, value.subtitle.isEmpty()
                        ? context.getString(R.string.core_form_music) : value.subtitle);
            }
            float density = context.getResources().getDisplayMetrics().density;
            int horizontal = Math.round(layout.padding * density);
            int vertical = Math.round(layout.verticalPadding(height) * density);
            views.setViewPadding(R.id.widget_content, horizontal, vertical, horizontal, vertical);
        }

        private void bind(Context context, RemoteViews views, NowPlayingWidgetState<Bitmap> value,
                          PendingIntent open, int viewId, String action) {
            if (value.token.isEmpty()) {
                views.setOnClickPendingIntent(viewId, open);
                return;
            }
            // Data participates in PendingIntent identity. Updating extras alone would let
            // an obsolete launcher click acquire the token of a different song.
            Intent command = new Intent(context, NowPlayingWidget.class).setAction(CONTROL)
                    .setData(Uri.parse("edgemusic-widget://" + value.token + "/" + action))
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
            views.setOnClickPendingIntent(viewId, PendingIntent.getBroadcast(context, id, command,
                    PendingIntent.FLAG_IMMUTABLE));
        }
    }
}

package zone.yby.edgemusic;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.session.MediaSession;
import android.os.Build;
import android.os.IBinder;

/** Foreground playback service and system notification controls. */
public final class PlaybackService extends Service {
    public static final String ACTION_PLAY = "zone.yby.edgemusic.PLAY";
    public static final String ACTION_PAUSE = "zone.yby.edgemusic.PAUSE";
    public static final String ACTION_PREVIOUS = "zone.yby.edgemusic.PREV";
    public static final String ACTION_NEXT = "zone.yby.edgemusic.NEXT";
    public static final String ACTION_START = "zone.yby.edgemusic.START";
    public static final String ACTION_STOP = "zone.yby.edgemusic.STOP";
    static final String OPEN_PLAYER = "zone.yby.edgemusic.OPEN_PLAYER";
    private static final String CHANNEL = "edge_music_playback";
    private static final int ID = 3500;
    private static PlaybackService active;

    interface Commands {
        void play();
        void pause();
        void previous();
        void next();
    }

    public static void setCommands(Commands commands) { PlaybackService.commands = commands; }
    private static Commands commands;

    @Override public void onCreate() {
        super.onCreate();
        active = this;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "云享社播放控制", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("在锁屏和后台控制音乐播放");
            ((NotificationManager) getSystemService(NotificationManager.class)).createNotificationChannel(channel);
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (commands == null || ACTION_STOP.equals(action)) { stopForeground(true); stopSelf(); return START_NOT_STICKY; }
        active = this;
        startForeground(ID, buildNotification());
        if (commands != null) {
            if (ACTION_PLAY.equals(action)) commands.play();
            else if (ACTION_PAUSE.equals(action)) commands.pause();
            else if (ACTION_PREVIOUS.equals(action)) commands.previous();
            else if (ACTION_NEXT.equals(action)) commands.next();
        }
        return START_NOT_STICKY;
    }

    public static void update(android.content.Context context, String title, String subtitle, boolean playing) {
        if (context == null) return;
        PlaybackService.currentTitle = title;
        PlaybackService.currentSubtitle = subtitle;
        PlaybackService.currentPlaying = playing;
        if (active != null) { refresh(); return; }
        Intent intent = new Intent(context, PlaybackService.class).setAction(ACTION_START);
        try {
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent); else context.startService(intent);
        } catch (IllegalStateException | SecurityException limited) {
            // A background-restricted device must not crash the player's prepared callback.
        }
    }

    static void select(String title, String subtitle, boolean loading) {
        currentTitle = title; currentSubtitle = subtitle; currentPlaying = loading; picture = null;
        refresh();
    }
    static void artwork(android.graphics.Bitmap bitmap) {
        picture = bitmap; refresh();
    }
    private static void refresh() {
        if (active == null) return;
        try { active.startForeground(ID, active.buildNotification()); }
        catch (IllegalStateException | SecurityException limited) { /* Android may restrict foreground promotion. */ }
    }
    public static void stop(android.content.Context context) {
        if (context == null) return;
        context.stopService(new Intent(context, PlaybackService.class));
        active = null; picture = null; currentTitle = "云享社"; currentSubtitle = "未播放"; currentPlaying = false;
    }

    private static String currentTitle = "云享社";
    private static String currentSubtitle = "未播放";
    private static boolean currentPlaying = false;
    private static android.graphics.Bitmap picture;

    static PendingIntent openPlayer(android.content.Context context) {
        Intent open = new Intent(context, MainActivity.class).setAction(OPEN_PLAYER);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(context, 0, open,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    private Notification buildNotification() {
        PendingIntent content = openPlayer(this);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.ic_media_play)
            .setCategory(Notification.CATEGORY_TRANSPORT).setShowWhen(false)
            .setContentTitle(currentTitle)
            .setContentText(currentSubtitle)
            .setContentIntent(content)
            .setOngoing(currentPlaying)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true);
        if (picture != null) builder.setLargeIcon(picture);
        Notification.Action previous = action(ACTION_PREVIOUS, "上一首", android.R.drawable.ic_media_previous, 1);
        Notification.Action toggle = action(currentPlaying ? ACTION_PAUSE : ACTION_PLAY,
            currentPlaying ? "暂停" : "播放", currentPlaying ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play, 2);
        Notification.Action next = action(ACTION_NEXT, "下一首", android.R.drawable.ic_media_next, 3);
        builder.addAction(previous).addAction(toggle).addAction(next);
        Notification.MediaStyle style = new Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2);
        MainActivity activity = MainActivity.active();
        if (activity != null && activity.sessionToken() != null) style.setMediaSession(activity.sessionToken());
        builder.setStyle(style);
        return builder.build();
    }

    private Notification.Action action(String action, String title, int icon, int request) {
        Intent intent = new Intent(this, PlaybackService.class).setAction(action);
        PendingIntent p = PendingIntent.getService(this, request, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, icon), title, p).build();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public void onDestroy() { if (active == this) active = null; super.onDestroy(); }
}

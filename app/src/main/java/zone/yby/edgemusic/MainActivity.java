package zone.yby.edgemusic;

import org.json.JSONArray;
import org.json.JSONObject;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.audiofx.AudioEffect;
import android.media.audiofx.Equalizer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** In-progress Android port; source-backed layout is not a claim of visual parity. */
public final class MainActivity extends Activity {
    private static final String PREFS = "edgemusic_android_v1";
    static final int REQUEST_RECORD_AUDIO = 0x52A1;
    private static MainActivity active;
    public static MainActivity active() { return active; }
    public MediaSession.Token sessionToken() { return mediaSession == null ? null : mediaSession.getSessionToken(); }
    private final ExecutorService pool = Executors.newFixedThreadPool(3);
    private final ExecutorService resolver = Executors.newFixedThreadPool(2);
    private java.util.concurrent.Future<?> resolving;
    private final PlaybackDeadline playbackDeadline = new PlaybackDeadline();
    private String playbackHint = "";
    private String directScope = "", serviceScope = "";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Entry> queue = new ArrayList<>();
    private final List<Entry> currentList = new ArrayList<>();
    private final List<Entry> history = new ArrayList<>();
    private final ListeningLedger listening = new ListeningLedger();
    private final PlaybackProgress playbackProgress = new PlaybackProgress();
    private Entry playingEntry;
    private long listeningTicket;
    private long suppressedListeningTicket = Long.MIN_VALUE;
    private boolean playerReady;
    private String playbackPhase = "paused";
    private boolean playbackCompleted;
    private boolean seeking;
    private boolean historyEnabled = true;
    private final List<Entry> playlists = new ArrayList<>();
    private final List<Entry> discoverySongs = new ArrayList<>();
    private final List<Entry> discoveryDaily = new ArrayList<>();
    private final List<Entry> discoveryMix = new ArrayList<>();
    private boolean discoveryRequested;
    private boolean discoveryLoading;
    private final List<Entry> discoveryPicks = new ArrayList<>();
    private final List<Entry> discoveryCharts = new ArrayList<>();
    private final List<String> discoveryFailed = new ArrayList<>();
    private boolean discoveryAuthExpired;
    private final List<LyricParser.Line> lyricLines = new ArrayList<>();
    private LyricFiles lyricFiles;
    private Entry lyricImportTarget;
    private boolean importingLyrics;
    private String lyricState = "waiting";
    private int lyricRequest;
    private int lyricRevision;
    private String renderedLyricKey = "";
    private LyricParser.LyricText omspLyrics = new LyricParser.LyricText();
    private long sampledPosition;
    private long sampledAt;
    private final HashSet<String> hearts = new HashSet<>();
    private final HashSet<String> pendingHearts = new HashSet<>();
    private final Map<String, Entry> localTracks = new HashMap<>();
    private final Map<Long, Entry> pendingDownloads = new LinkedHashMap<>();
    private final HashSet<Long> importingDownloads = new HashSet<>();
    private BroadcastReceiver downloadReceiver;
    private final Map<String, Boolean> selectedSources = new HashMap<>();
    private SharedPreferences prefs;
    private Palette colors;
    private String cookie = "";
    private String omspEndpoint = "";
    private String omspToken = "";
    private String omspUid = "";
    private String neteaseUid = "0";
    private String mode = "system";
    private String accent = "blue";
    private String level = "exhigh";
    private String discoveryMode = "daily";
    private String searchKind = "songs";
    private String currentScreen = "home";
    private String searchText = "";
    private String returnScreen = "home";
    private String playerOrigin = "home";
    private CharSequence playerOriginTitle = "云享社";
    private String settingsOrigin = "home";
    private CharSequence settingsOriginTitle = "云享社";
    private boolean settingsOriginExpanded;
    private boolean directSettingsSection;
    private String immersiveOrigin = "home";
    private CharSequence immersiveOriginTitle = "云享社";
    private boolean immersiveOriginExpanded;
    private final List<DetailFrame> detailFrames = new ArrayList<>();
    private String currentPlaylistId = "";
    private Entry detailParent;
    private String currentLyricText = "";
    private int currentIndex = -1;
    private int historyIndex = -1;
    private int lyricActive = -1;
    private int eqPreset = 0;
    private int feedGeneration = 0;
    private int searchGeneration = 0;
    private int detailGeneration = 0;
    private QueueStore queueStore;
    private int playbackGeneration = 0;
    private long pendingSeekMs = 0;
    private int pendingSeekIndex = -1;
    private String pendingSeekKey = "";
    private String lyricSecondary = "1";
    private int lyricSize = 23;
    private int lyricGap = 60;
    private boolean lyricCentered = false;
    private boolean lyricStill = false;
    private boolean lyricSweep = true;
    private double lyricMass = 0.3;
    private double lyricStiffness = 200;
    private double lyricDamping = 15;
    private boolean fadeAudio = false;
    private boolean mixAudio = false;
    private boolean resumeOnFocus = false;
    private boolean autoFill = true;
    private QrLoginSheet loginSheet;
    private boolean matchCover = false;
    private boolean rhythm = false;
    private boolean rhythmPermissionNotice;
    private boolean themeSaveFailed;
    private boolean lyricTickerPosted;
    private VisualizerRhythm rhythmVisualizer;
    private int rhythmVisualizerSession;
    private boolean expanded = false;
    private boolean queueOpen = false;
    private boolean queueFromLyrics;
    private final PlaybackOrder playbackOrder = new PlaybackOrder();
    private boolean singleNext;
    private String libraryOrigin = "home";
    private long detailVisit;
    private long nextDetailVisit;
    private EditText searchInput;
    private String searchDraft = "";
    private boolean searchRestoreFocus;
    private int searchSelectionStart;
    private int searchSelectionEnd;
    private PlayerArtwork playerArtwork;
    private final PlayerMotion paneMotion = new PlayerMotion();
    private PlayerBackdrop backdrop;
    private PlayerBackdrop.Frames artFrames;
    private String artProvider = "", artOwner = "";
    private ArtworkRecovery artRecovery;
    private int artRevision, artBlur, artOpacity, bitrate, particleCount;
    private boolean haptic, particles;
    private String miniKey = "";
    private LinearLayout miniSummary;
    private FrameLayout miniArt;
    private android.widget.ImageView miniPicture;
    private String heartKey = "";
    private View heartGlyph;
    private final ExecutorService artWorker = Executors.newSingleThreadExecutor();
    private boolean foregroundVisible;
    private boolean recordArtwork;
    private boolean neighbors = false;
    private boolean reduceMotion;
    private int artworkRadius = 24;
    private TextView durationLabel;
    private boolean searching = false;
    private boolean loading = false;
    private String status = "就绪";
    private CharSequence titleValue = "云享社";
    private LinearLayout root;
    private LinearLayout content;
    private ScrollView scroll;
    private TextView statusView;
    private TextView nowTitle;
    private TextView nowSub;
    private TextView miniTitle;
    private TextView miniSub;
    private TextView modeButton;
    private SeekBar progress;
    private TextView timeLabel;
    private TextView playerLyricLine;
    private MediaPlayer media;
    private MediaSession mediaSession;
    private Equalizer equalizer;
    private long currentDuration = 0;
    private boolean draggingProgress = false;
    private int audioSession = 0;
    private LinearLayout topActions;
    private LinearLayout headerBar;
    private LinearLayout bottomNav;
    private LinearLayout miniBar;
    private FrameLayout lyricsHost;
    private LyricsPane lyricsPane;
    private LinearLayout contentHost;
    private FrameLayout windowLayer;
    private MaxWidthFrame foreground;
    private MaxWidthFrame navConstraint;
    private FrameLayout sideHost;
    private FrameLayout mainPane;
    private LinearLayout fullPlayerContent;
    private StagePane stagePane;
    private boolean artworkRenderPending;
    private FrameLayout queueHost;
    private QueuePane queuePane;
    private ScrollView settingsScroll;
    private LinearLayout sideContent;
    private LinearLayout settingsContent;
    private View settingsGap;
    private SplitHandleView splitHandle;
    private ShellPresentation presentation;
    private double viewportWidth;
    private double viewportHeight;
    private int systemTop, systemBottom, systemLeft, systemRight;
    private double playerSplit = LayoutRules.DEFAULT_SPLIT;
    private double initialSplit;
    private double initialPlayerWidth;
    private boolean playerLeft;
    private boolean renderingSidePlayer;
    private boolean suppressChromeEnter;
    private String renderedPane = "";
    private int renderGeneration;
    private final Map<String, Integer> paneOffsets = new HashMap<>();
    private android.widget.Toast statusToast;
    private final Runnable sizeRenderer = () -> { if (root != null && !isFinishing()) render(); };
    private static final long LYRIC_TICK_MS = 50;
    private final Runnable lyricTicker = new Runnable() {
        @Override public void run() {
            lyricTickerPosted = false;
            if (lyricsPane == null || !foregroundVisible || media == null || !playerReady
                    || seeking || lyricsPane.previewing() || !"playing".equals(playbackPhase)) return;
            try {
                if (!media.isPlaying()) {
                    if ("playing".equals(playbackPhase)) {
                        lyricTickerPosted = true;
                        main.postDelayed(this, 100);
                    }
                    return;
                }
                long position = media.getCurrentPosition();
                long duration = media.getDuration();
                if (duration > 0) currentDuration = duration;
                position = LyricPlaybackSample.position(position, currentDuration, playbackPhase);
                sampledPosition = position; sampledAt = SystemClock.uptimeMillis();
                lyricActive = LyricParser.lineAt(lyricLines, position);
                LyricParser.Line held = LyricParser.heldCue(lyricLines, position);
                String text = held == null ? "" : held.text;
                if (!text.equals(currentLyricText)) {
                    currentLyricText = text; publishWidget(); updatePlayerLyricPreview();
                }
                if (stagePane != null) updateStageLine(held);
                updateLyricsPane();
            } catch (IllegalStateException ignored) { }
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        SystemBars.edgeToEdge(this);
        active = this;
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        Ui.initCovers(this);
        queueStore = new QueueStore(getFilesDir());
        lyricFiles = new LyricFiles(getFilesDir());
        readState();
        registerDownloadReceiver();
        colors = new Palette(AppearanceRules.dark(mode, isNight()), accent);
        Ui.colors = colors;
        buildMediaSession();
        PlaybackService.setCommands(new PlaybackService.Commands() {
            @Override public void play() { resumePlayback(); }
            @Override public void pause() { pausePlayback(); }
            @Override public void previous() { playRelative(-1); }
            @Override public void next() { playRelative(1); }
        });
        buildShell();
        if (currentTrack() != null && PlaybackService.OPEN_PLAYER.equals(getIntent().getAction())) expanded = true;
        render();
        selectArtwork(currentTrack());
        if (rhythmPermissionNotice) {
            setStatus(RhythmPermission.deniedMessage());
            rhythmPermissionNotice = false;
        }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (PlaybackService.OPEN_PLAYER.equals(intent.getAction()) && currentTrack() != null) {
            if (presentation.isImmersive) closeImmersive();
            openPlayer();
        }
    }

    @Override protected void onPause() {
        foregroundVisible = false;
        stopLyricTicker();
        paneMotion.stop(mainPane); backdrop.settle();
        if (stagePane != null) stagePane.foreground(false);
        if (playerArtwork != null) playerArtwork.setRunning(false);
        updateLyricsPane();
        flushListening();
        saveQueue();
        super.onPause();
    }

    @Override protected void onStop() {
        super.onStop();
        stopLyricTicker();
        // No retained transition snapshot or overlay may survive leaving the foreground.
        paneMotion.stop(mainPane);
        stopRhythmVisualizer();
    }

    @Override protected void onResume() {
        super.onResume(); foregroundVisible = true;
        if (stagePane != null) stagePane.foreground(true);
        // Recheck elapsed time on return from a scanner. Do not cancel or issue a new challenge.
        if (loginSheet != null) loginSheet.expire();
        if (playerArtwork != null) playerArtwork.setRunning(playerArtwork.getParent() != null && !still() && media != null && playerReady && media.isPlaying());
        refreshRhythmPermission();
        if (media != null && playerReady) refreshPlaybackPosition(false); else updateLyricsPane();
        reconcileDownloads();
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration configuration) {
        super.onConfigurationChanged(configuration);
        // Keep navigation, search/detail data and the current renderer through window rotations.
        // Size decisions use the measured safe foreground in the layout listener, not screen pixels.
        if ("system".equals(mode)) colors = new Palette(isNight(), accent);
        render();
    }

    private boolean isNight() {
        int mode = getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return mode == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private void readState() {
        cookie = prefs.getString("cookie", "");
        omspEndpoint = prefs.getString("omspEndpoint", "");
        omspToken = prefs.getString("omspToken", "");
        omspUid = prefs.getString("omspUid", "");
        if (!OmspClient.validEndpoint(omspEndpoint)) { omspEndpoint = ""; omspToken = ""; omspUid = ""; }
        neteaseUid = prefs.getString("neteaseUid", "0");
        // .10 used the empty owner. Keep it for existing sessions only, until a new sign-in.
        directScope = prefs.getString("directScope", "");
        serviceScope = prefs.getString("serviceScope", "");
        mode = AppearanceRules.mode(prefs.getString("mode", "system"));
        accent = AppearanceRules.accent(prefs.getString("accent", "blue"));
        level = prefs.getString("level", "exhigh");
        discoveryMode = prefs.getString("discoveryMode", "daily");
        matchCover = prefs.getBoolean("matchCover", false);
        boolean savedRhythm = prefs.getBoolean("rhythm", false);
        boolean rhythmGranted = hasRecordAudioPermission();
        rhythm = RhythmPermission.effective(savedRhythm, rhythmGranted);
        rhythmPermissionNotice = savedRhythm && !rhythmGranted;
        lyricSecondary = prefs.getString("lyricSecondary", "1");
        lyricSize = prefs.getInt("lyricSize", 23);
        lyricGap = prefs.getInt("lyricGap", 60);
        lyricCentered = prefs.getBoolean("lyricCentered", false);
        lyricStill = prefs.getBoolean("lyricStill", false);
        lyricSweep = prefs.getBoolean("lyricSweep", true);
        lyricMass = prefs.getFloat("lyricMass", 0.3f);
        lyricMass = Math.round(lyricMass * 100) / 100d;
        lyricStiffness = prefs.getFloat("lyricStiffness", 200);
        lyricDamping = prefs.getFloat("lyricDamping", 15);
        if (!Double.isFinite(lyricMass) || lyricMass < 0.2 || lyricMass > 0.5) lyricMass = 0.3;
        if (!Double.isFinite(lyricStiffness) || lyricStiffness < 100 || lyricStiffness > 320) lyricStiffness = 200;
        if (!Double.isFinite(lyricDamping) || lyricDamping < 8 || lyricDamping > 30) lyricDamping = 15;
        if (lyricSize != 19 && lyricSize != 23 && lyricSize != 28) lyricSize = 23;
        if (lyricGap != 35 && lyricGap != 60 && lyricGap != 85) lyricGap = 60;
        if (!"0".equals(lyricSecondary) && !"1".equals(lyricSecondary) && !"2".equals(lyricSecondary)) lyricSecondary = "1";
        fadeAudio = prefs.getBoolean("fadeAudio", false);
        mixAudio = prefs.getBoolean("mixAudio", false);
        resumeOnFocus = prefs.getBoolean("resumeOnFocus", false);
        autoFill = prefs.getBoolean("autoFill", true);
        historyEnabled = prefs.getBoolean("historyEnabled", true);
        try {
            JSONArray h = new JSONArray(prefs.getString("hearts", "[]"));
            for (int i = 0; i < h.length(); i++) hearts.add(h.optString(i));
            history.addAll(Entry.fromArray(new JSONArray(prefs.getString("history", "[]"))));
            playlists.addAll(Entry.fromArray(new JSONArray(prefs.getString("playlists", "[]"))));
            String ncmScope = cookie.isEmpty() ? null : directScope;
            String omspScope = StreamRequest.connected(omspEndpoint, omspToken) ? serviceScope : null;
            SessionScope.retainForScope(history, "netease", ncmScope);
            SessionScope.retainForScope(history, "omsp", omspScope);
            SessionScope.retainForScope(playlists, "netease", ncmScope);
            SessionScope.retainForScope(playlists, "omsp", omspScope);
            localTracks.putAll(toMap(Entry.fromArray(new JSONArray(prefs.getString("localTracks", "[]")))));
            pendingDownloads.putAll(OfflineDownload.decodePending(prefs.getString(OfflineDownload.PENDING_KEY, "")));
            if (playlists.isEmpty()) playlists.add(defaultHearts());
        } catch (Exception e) { playlists.add(defaultHearts()); }
        restoreListening();
        QueueStore.Snapshot snapshot = queueStore.read();
        if (!snapshot.tracks.isEmpty()) {
            if (SessionScope.queueRestorable(snapshot.tracks, directScope, !cookie.isEmpty(),
                    serviceScope, StreamRequest.connected(omspEndpoint, omspToken))) {
                queue.addAll(snapshot.tracks);
                currentIndex = snapshot.index;
                pendingSeekIndex = snapshot.index;
                pendingSeekMs = snapshot.position;
                if (currentIndex >= 0 && currentIndex < queue.size()) pendingSeekKey = queue.get(currentIndex).identity();
                if ("loop".equals(snapshot.mode) || "single".equals(snapshot.mode) || "shuffle".equals(snapshot.mode)) playMode = snapshot.mode;
                if ("shuffle".equals(playMode)) playbackOrder.restore(queue.size(), currentIndex, snapshot.order);
            } else {
                queueStore.clear();
            }
        }
    }

    private Entry defaultHearts() {
        Entry e = new Entry("local", "device", "playlists", "hearts", "已确认的红心", "");
        return e;
    }

    private Map<String, Entry> toMap(List<Entry> list) {
        Map<String, Entry> map = new HashMap<>();
        for (Entry e : list) map.put(e.id, e);
        return map;
    }

    private void saveState() {
        try {
            JSONArray h = new JSONArray(); for (String s : hearts) h.put(s);
            prefs.edit()
                .putString("mode", mode).putString("accent", accent).putString("level", level)
                .putString("discoveryMode", discoveryMode).putBoolean("matchCover", matchCover)
                .putBoolean("rhythm", rhythm).putString("hearts", h.toString())
                .putString("lyricSecondary", lyricSecondary).putInt("lyricSize", lyricSize)
                .putInt("lyricGap", lyricGap).putBoolean("lyricCentered", lyricCentered)
                .putBoolean("lyricStill", lyricStill).putBoolean("lyricSweep", lyricSweep)
                .putFloat("lyricMass", (float) lyricMass).putFloat("lyricStiffness", (float) lyricStiffness)
                .putFloat("lyricDamping", (float) lyricDamping)
                .putBoolean("fadeAudio", fadeAudio).putBoolean("mixAudio", mixAudio)
                .putBoolean("resumeOnFocus", resumeOnFocus).putBoolean("autoFill", autoFill)
                .putBoolean("historyEnabled", historyEnabled)
                .putString("history", Entry.toArray(history).toString())
                .putString("listeningLedgerV1", listeningJson().toString())
                .putString("playlists", Entry.toArray(playlists).toString())
                .putString("localTracks", Entry.toArray(new ArrayList<>(localTracks.values())).toString())
                .putString(OfflineDownload.PENDING_KEY, OfflineDownload.encodePending(pendingDownloads).toString())
                .apply();
        } catch (Exception ignored) {}
    }

    private void saveQueue() {
        if (queueStore == null) return;
        if (queue.isEmpty()) { queueStore.clear(); return; }
        Entry selected = currentTrack();
        long position = selected != null && pendingSeekKey.equals(selected.identity()) ? pendingSeekMs : 0;
        try { if (media != null && playerReady) position = media.getCurrentPosition(); } catch (Exception ignored) {}
        queueStore.write(queue, currentIndex, Math.max(0, position), playMode,
            "shuffle".equals(playMode) ? playbackOrder.snapshot() : Collections.emptyList());
    }

    private void buildMediaSession() {
        mediaSession = new MediaSession(this, "EdgeMusic");
        mediaSession.setSessionActivity(PlaybackService.openPlayer(this));
        mediaSession.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        mediaSession.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { resumePlayback(); }
            @Override public void onPause() { pausePlayback(); }
            @Override public void onStop() {
                saveQueue(); releasePlayer(); PlaybackService.stop(MainActivity.this);
                updateMediaState(false); render(); publishWidget();
            }
            @Override public void onCustomAction(String action, Bundle extras) {
                if ("zone.yby.edgemusic.MODE".equals(action) && currentTrack() != null) cycleMode();
            }
            @Override public void onSkipToNext() { playRelative(1); }
            @Override public void onSkipToPrevious() { playRelative(-1); }
            @Override public void onSeekTo(long position) { seekTo(position); }
        });
        mediaSession.setActive(true);
    }

    private void buildShell() {
        viewportWidth = getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density;
        viewportHeight = getResources().getDisplayMetrics().heightPixels / getResources().getDisplayMetrics().density;
        // The reference split is nearly even. A divider tap still restores Core's 0.42.
        playerSplit = LayoutRules.clampSplit(prefs.getFloat("playerSplit", .495f));
        playerLeft = prefs.getBoolean("playerLeft", false);
        // The supplied portrait and split reference both use DiscArt. Respect any explicit choice.
        recordArtwork = prefs.getBoolean("recordArtwork", true);
        neighbors = false;
        reduceMotion = prefs.getBoolean("reduceMotion", false);
        haptic = prefs.getBoolean("haptic", false);
        particles = prefs.getBoolean("particles", true);
        particleCount = Math.max(16, Math.min(96, prefs.getInt("particlesCount", 48)));
        artBlur = Math.max(0, Math.min(120, prefs.getInt("artBlur", 78)));
        artOpacity = Math.max(0, Math.min(50, prefs.getInt("artOpacity", 16)));
        artworkRadius = Math.max(0, Math.min(64, prefs.getInt("artworkRadius", 24)));
        windowLayer = new FrameLayout(this);
        backdrop = new PlayerBackdrop(this);
        windowLayer.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));
        foreground = new MaxWidthFrame(this, LayoutRules.MAX_MUSIC_WIDTH);
        root = Ui.column(this);
        foreground.addView(root, new FrameLayout.LayoutParams(-1, -1));
        windowLayer.addView(foreground, new FrameLayout.LayoutParams(-1, -1, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        headerBar = Ui.row(this);
        LinearLayout.LayoutParams headerParams = Ui.lp(-1, -2);
        headerParams.bottomMargin = Ui.dp(this, 12);
        root.addView(headerBar, headerParams);
        statusView = Ui.muted(this, status, 12);
        // Original MusicPage has conditional alerts/toasts, not a permanent status row.
        statusView.setVisibility(View.GONE);
        contentHost = Ui.row(this);
        contentHost.setGravity(Gravity.TOP);
        root.addView(contentHost, new LinearLayout.LayoutParams(-1, 0, 1));
        settingsScroll = paneScroll();
        settingsContent = Ui.column(this);
        settingsContent.setPadding(0, 0, 0, Ui.dp(this, 28));
        settingsScroll.addView(settingsContent, new ScrollView.LayoutParams(-1, -2));
        contentHost.addView(settingsScroll, Ui.lp(0, -1));
        settingsGap = new View(this);
        contentHost.addView(settingsGap, Ui.lp(Ui.dp(this, LayoutRules.SETTINGS_GAP), -1));
        scroll = paneScroll();
        content = Ui.column(this);
        content.setPadding(0, 0, 0, Ui.dp(this, 12));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        mainPane = new FrameLayout(this);
        mainPane.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        fullPlayerContent = new PlayerColumn(this);
        mainPane.addView(fullPlayerContent, new FrameLayout.LayoutParams(-1, -1));
        queueHost = new FrameLayout(this);
        mainPane.addView(queueHost, new FrameLayout.LayoutParams(-1, -1));
        lyricsHost = new FrameLayout(this);
        mainPane.addView(lyricsHost, new FrameLayout.LayoutParams(-1, -1));
        contentHost.addView(mainPane, new LinearLayout.LayoutParams(0, -1, 1));
        splitHandle = new SplitHandleView(this, new SplitHandleView.Actions() {
            @Override public void start() {
                initialSplit = playerSplit;
                initialPlayerWidth = LayoutRules.playerWidth(paneWidth(), playerSplit);
            }
            @Override public void move(double delta) {
                playerSplit = LayoutRules.dragRatio(paneWidth(), initialPlayerWidth, playerLeft ? -delta : delta);
                sizeSidePlayer();
            }
            @Override public void finish(boolean cancelled) {
                if (cancelled) playerSplit = initialSplit;
                else prefs.edit().putFloat("playerSplit", (float) playerSplit).apply();
                sizeSidePlayer();
            }
            @Override public void reset() {
                playerSplit = LayoutRules.DEFAULT_SPLIT;
                prefs.edit().putFloat("playerSplit", (float) playerSplit).apply();
                sizeSidePlayer();
            }
        });
        contentHost.addView(splitHandle, Ui.lp(Ui.dp(this, LayoutRules.DIVIDER_WIDTH), -1));
        sideHost = new FrameLayout(this);
        sideContent = new PlayerColumn(this);
        sideHost.addView(sideContent, new FrameLayout.LayoutParams(-1, -1));
        contentHost.addView(sideHost, Ui.lp(0, -1));
        miniBar = Ui.row(this);
        miniBar.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        miniBar.setOnClickListener(v -> openPlayer());
        LinearLayout.LayoutParams miniLp = Ui.lp(-1, -2);
        miniLp.topMargin = Ui.dp(this, 12);
        root.addView(miniBar, miniLp);
        navConstraint = new MaxWidthFrame(this, LayoutRules.NAV_MAX_WIDTH);
        bottomNav = Ui.row(this);
        bottomNav.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        bottomNav.setGravity(Gravity.CENTER);
        navConstraint.addView(bottomNav, new FrameLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams navParams = Ui.lp(-1, -2);
        navParams.gravity = Gravity.CENTER_HORIZONTAL;
        navParams.topMargin = Ui.dp(this, 12);
        root.addView(navConstraint, navParams);
        windowLayer.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            double oldWidth = viewportWidth, oldHeight = viewportHeight;
            updateViewport();
            if (viewportWidth == oldWidth && viewportHeight == oldHeight) return;
            refreshBlur();
            main.removeCallbacks(sizeRenderer); main.post(sizeRenderer);
        });
        setContentView(windowLayer);
        SystemBars.listen(windowLayer, insets -> {
            systemTop = insets.top; systemBottom = insets.bottom;
            systemLeft = insets.left; systemRight = insets.right;
            updateViewport();
            main.removeCallbacks(sizeRenderer); main.post(sizeRenderer);
        });
    }

    private void updateViewport() {
        float density = getResources().getDisplayMetrics().density;
        int width = windowLayer != null && windowLayer.getWidth() > 0
            ? windowLayer.getWidth() : getResources().getDisplayMetrics().widthPixels;
        int height = windowLayer != null && windowLayer.getHeight() > 0
            ? windowLayer.getHeight() : getResources().getDisplayMetrics().heightPixels;
        viewportWidth = Math.max(0, (width - systemLeft - systemRight) / (double)density);
        viewportHeight = Math.max(0, (height - systemTop - systemBottom) / (double)density);
    }

    private ScrollView paneScroll() {
        ScrollView view = new ScrollView(this);
        view.setFillViewport(true);
        view.setClipToPadding(false);
        view.setVerticalScrollBarEnabled(false);
        return view;
    }

    private double paneWidth() {
        return Math.max(0, LayoutRules.musicWidth(viewportWidth) - 2 * LayoutRules.horizontalInset(true));
    }

    private void sizeSidePlayer() {
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) sideHost.getLayoutParams();
        params.width = Ui.dp(this, (float) LayoutRules.playerWidth(paneWidth(), playerSplit));
        sideHost.setLayoutParams(params);
    }

    private boolean still() {
        return reduceMotion || !foregroundVisible || (Build.VERSION.SDK_INT >= 26 && !android.animation.ValueAnimator.areAnimatorsEnabled());
    }

    private void applyPresentation() {
        ShellPresentation next = ShellPresentation.derive(viewportWidth, viewportHeight, currentScreen, playerOrigin,
            expanded, queueOpen, currentTrack() != null);
        paneMotion.before(mainPane, headerBar, settingsScroll, presentation, next, still(),
            renderedPane, activeSettingsKey());
        suppressChromeEnter = presentation != null && (presentation.settings || presentation.isImmersive)
            && !next.settings && !next.isImmersive;
        boolean paneChanged = presentation != null && !presentation.pane.equals(next.pane);
        boolean barsRemoved = presentation != null && ((presentation.miniPlayer && !next.miniPlayer)
            || (presentation.tabs && !next.tabs));
        if (!still() && presentation != null && !next.settings && !next.isImmersive && (paneChanged || barsRemoved)) {
            paneMotion.leaveBars(root, presentation.miniPlayer && !next.miniPlayer ? miniBar : null,
                presentation.tabs && !next.tabs ? navConstraint : null);
        }
        presentation = next;
        foreground.setMaximumWidth(presentation.isImmersive ? 0 : presentation.settings ?
            LayoutRules.MAX_SETTINGS_WIDTH : LayoutRules.MAX_MUSIC_WIDTH);
        int inset = presentation.settings ? 20 : LayoutRules.horizontalInset(presentation.musicWide);
        root.setPadding(systemLeft + Ui.dp(this, presentation.isImmersive ? 0 : inset),
            systemTop + Ui.dp(this, presentation.isImmersive ? 0 : LayoutRules.ROOT_TOP),
            systemRight + Ui.dp(this, presentation.isImmersive ? 0 : inset),
            systemBottom + Ui.dp(this, presentation.isImmersive || presentation.settings ? 0 : LayoutRules.ROOT_BOTTOM));
        LinearLayout.LayoutParams headerParams = (LinearLayout.LayoutParams) headerBar.getLayoutParams();
        headerParams.bottomMargin = Ui.dp(this, presentation.settings ? 16 : 12);
        headerBar.setLayoutParams(headerParams);
        settingsScroll.setVisibility(presentation.settingsWide ? View.VISIBLE : View.GONE);
        settingsGap.setVisibility(presentation.settingsWide ? View.VISIBLE : View.GONE);
        if (presentation.settingsWide) {
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) settingsScroll.getLayoutParams();
            params.width = Ui.dp(this, (float) ((LayoutRules.settingsWidth(viewportWidth) - 40) * LayoutRules.SETTINGS_MENU_RATIO));
            settingsScroll.setLayoutParams(params);
        }
        sideHost.setVisibility(presentation.sidePlayer ? View.VISIBLE : View.GONE);
        scroll.setVisibility(presentation.isImmersive || "player".equals(presentation.pane) || "queue".equals(presentation.pane) || "lyrics".equals(presentation.pane) ? View.GONE : View.VISIBLE);
        fullPlayerContent.setVisibility("player".equals(presentation.pane) ? View.VISIBLE : View.GONE);
        queueHost.setVisibility("queue".equals(presentation.pane) ? View.VISIBLE : View.GONE);
        lyricsHost.setVisibility("lyrics".equals(presentation.pane) ? View.VISIBLE : View.GONE);
        splitHandle.setVisibility(presentation.sidePlayer ? View.VISIBLE : View.GONE);
        splitHandle.setColors(colors.muted, colors.accent, reduceMotion);
        if (presentation.sidePlayer) sizeSidePlayer();
        // Preserve the source's reversible pane order without mirroring text or icon direction.
        int sideIndex = contentHost.indexOfChild(sideHost);
        int wantedIndex = playerLeft && presentation.sidePlayer ? 0 : contentHost.getChildCount() - 1;
        if (sideIndex != wantedIndex) {
            contentHost.removeView(sideHost); contentHost.removeView(splitHandle);
            if (playerLeft && presentation.sidePlayer) {
                contentHost.addView(sideHost, 0); contentHost.addView(splitHandle, 1);
            } else { contentHost.addView(splitHandle); contentHost.addView(sideHost); }
        }
    }

    private void render() {
        if (colors == null) return;
        artworkRenderPending = false;
        int tint = matchCover && artFrames != null ? PlayerVisuals.tone(artFrames.sample, colors.dark) : 0;
        colors.applyAccent(accent, tint);
        Ui.colors = colors;
        applyPresentation();
        paintBackdrop();
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        View decor = getWindow().getDecorView();
        int flags = decor.getSystemUiVisibility();
        flags = colors.dark || presentation.isImmersive ? flags & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : flags | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= 26) flags = colors.dark || presentation.isImmersive ?
            flags & ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : flags | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        decor.setSystemUiVisibility(flags);
        root.setBackgroundColor(Color.TRANSPARENT);
        scroll.setBackgroundColor(presentation.isImmersive ? Color.TRANSPARENT : colors.canvas);
        statusView.setText(status);
        statusView.setTextColor(colors.muted);
        renderHeader();
        renderMini();
        renderBottom();
        renderContent();
        renderAuxiliaryPanes();
        paneMotion.after(mainPane);
    }

    private void paintBackdrop() {
        boolean stage = "stage".equals(currentScreen);
        backdrop.display(colors, presentation.playerExpanded, stage, presentation.isImmersive,
            artFrames == null ? null : stage ? artFrames.stage : artFrames.backdrop, artOpacity, still() || presentation.settings);
    }

    private void renderHeader() {
        headerBar.removeAllViews();
        headerBar.setVisibility(presentation.mainHeader ? View.VISIBLE : View.GONE);
        if (!presentation.mainHeader) return;
        boolean fullPlayer = "player".equals(presentation.pane);
        boolean topTab = isMainTab(presentation.pane);
        if (fullPlayer || !topTab) {
            View back = iconButton(fullPlayer ? "chevron-down" : "chevron-left",
                getString(fullPlayer ? R.string.core_collapse_player : R.string.core_return_results), fullPlayer,
                v -> { if (fullPlayer) collapsePlayer(); else goBack(); });
            int side = Ui.dp(this, fullPlayer ? 32 : 36);
            LinearLayout.LayoutParams backParams = Ui.lp(side, side);
            backParams.rightMargin = Ui.dp(this, 8); headerBar.addView(back, backParams);
        }
        String title = fullPlayer ? getString(R.string.core_now_playing) : presentation.settings ?
            (presentation.settingsWide || "settings".equals(currentScreen) ? getString(R.string.core_settings) : settingsTitle(activeSettingsKey())) :
            isMainTab(presentation.route) ? heading(presentation.route) :
            "player".equals(currentScreen) ? String.valueOf(playerOriginTitle) : String.valueOf(titleValue);
        nowTitle = Ui.title(this, title, fullPlayer ? 17 : presentation.settings ? 24 : 26);
        Ui.trim(nowTitle, 1);
        nowTitle.setLayoutParams(Ui.weight());
        headerBar.addView(nowTitle);
        if (fullPlayer) {
            headerBar.addView(iconButton("more-horizontal", getString(R.string.core_player_more), true,
                v -> playerMore(currentTrack())), Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36)));
            return;
        }
        if (topTab && "home".equals(presentation.route) && (!cookie.isEmpty() || !omspToken.isEmpty())) {
            headerBar.addView(iconButton("refresh-cw", getString(R.string.core_rec_refresh), true,
                v -> loadDiscovery()), Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40)));
        }
        if (topTab && !presentation.settings) {
            headerBar.addView(iconButton("settings", getString(R.string.core_settings), false,
                v -> openSettings()), Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40)));
        }
    }

    private View iconButton(String icon, String description, boolean ghost, View.OnClickListener action) {
        FrameLayout button = new FrameLayout(this);
        button.setContentDescription(description);
        button.setFocusable(true); button.setClickable(true);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(colors.accentSoft),
            ghost ? null : Ui.round(colors.secondary, 8, this), Ui.round(Color.WHITE, 8, this)));
        button.addView(new CoreIconView(this, icon, ghost ? colors.foreground : colors.secondaryForeground, 16),
            new FrameLayout.LayoutParams(Ui.dp(this, 16), Ui.dp(this, 16), Gravity.CENTER));
        PlayerMotion.press(button, true, still());
        button.setOnClickListener(action);
        return button;
    }

    private boolean isMainTab(String route) {
        return "home".equals(route) || "search".equals(route) || "mine".equals(route);
    }

    private void renderMini() {
        boolean wasVisible = miniBar.getVisibility() == View.VISIBLE;
        Entry track = currentTrack();
        boolean hidden = !presentation.miniPlayer || track == null;
        if (hidden) {
            paneMotion.clearMiniFade();
            miniBar.setVisibility(View.GONE); miniBar.removeAllViews(); miniKey = "";
            miniPicture = null; miniArt = null; miniSummary = null; miniTitle = null; miniSub = null; return;
        }
        miniBar.setVisibility(View.VISIBLE);
        miniBar.setBackground(Ui.round(colors.surface, 20, this));
        if (miniSummary == null) {
            miniSummary = Ui.row(this);
            miniSummary.setOnClickListener(v -> openPlayer());
            PlayerArtwork.bindSwipe(miniSummary, artworkActions);
            miniBar.addView(miniSummary, Ui.weight());
        }
        if (miniBar.getChildCount() > 1) miniBar.removeViews(1, miniBar.getChildCount() - 1);
        miniSummary.setContentDescription(getString(R.string.core_open_player) + " · " + track.title);
        if (miniSummary.getChildCount() > 1) miniSummary.removeViewAt(1);
        String source = availableSource(track) ? Ui.cover(track) : "";
        if (miniArt == null || !source.equals(miniKey)) {
            if (miniArt != null) paneMotion.leaveMini(miniArt);
            miniKey = source;
            if (miniArt != null) miniSummary.removeView(miniArt);
            miniArt = Ui.art(this, "", 42, 10, 192);
            miniSummary.addView(miniArt, 0);
            miniPicture = new android.widget.ImageView(this);
            miniPicture.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            miniArt.addView(miniPicture, new FrameLayout.LayoutParams(-1, -1));
            // Keyed by URL in Core: the new cover enters at once, independent of bitmap arrival.
            if (!still()) PlayerMotion.enter(miniArt, 0, PlayerMotion.MINI_SCALE);
            if (!source.isEmpty()) {
                android.widget.ImageView target = miniPicture;
                if (artFrames != null && artFrames.source.equals(source)) showMini(source, artFrames.session);
                else Ui.requestCover(source, 192, image -> {
                    if (target == miniPicture && !isDestroyed()) showMini(source, image);
                });
            }
        }
        miniArt.setBackground(Ui.round(colors.coverMuted, 10, this));
        ((TextView)miniArt.getChildAt(0)).setTextColor(colors.accent);
        if (!still() && !wasVisible && !suppressChromeEnter) PlayerMotion.enter(miniBar, 10, 1);
        LinearLayout info = Ui.column(this);
        info.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        miniTitle = Ui.text(this, track.title, 16, colors.ink, false);
        miniTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        miniTitle.setIncludeFontPadding(false);
        Ui.trim(miniTitle, 1);
        miniSub = Ui.text(this, track == null ? "" : playbackHint.isEmpty() ? track.subtitle : playbackHint, 13, colors.muted, false);
        Ui.trim(miniSub, 1);
        miniSub.setIncludeFontPadding(false);
        info.addView(miniTitle); info.addView(Ui.spacer(this, 4)); info.addView(miniSub);
        miniSummary.addView(info, Ui.weight());
        boolean playing = media != null && playerReady && media.isPlaying();
        boolean canPause = playing || "loading".equals(playbackPhase);
        miniBar.addView(transportButton(canPause, 36), Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36)));
        if (!queueOpen) {
            LinearLayout.LayoutParams list = Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36)); list.leftMargin = Ui.dp(this, 8);
            miniBar.addView(iconButton("list", getString(R.string.core_queue_title), true, v -> openPlayer(true)), list);
        }
    }

    private void showMini(String source, android.graphics.Bitmap image) {
        if (image == null || miniPicture == null || miniPicture.getDrawable() != null || !source.equals(miniKey)) return;
        miniPicture.setImageBitmap(image);
    }

    private void renderBottom() {
        bottomNav.removeAllViews();
        boolean topTab = presentation.tabs;
        if (topTab && navConstraint.getVisibility() != View.VISIBLE && !still() && !suppressChromeEnter)
            PlayerMotion.enter(navConstraint, 8, 1);
        navConstraint.setVisibility(topTab ? View.VISIBLE : View.GONE);
        if (!topTab) return;
        bottomNav.setBackground(Ui.round(colors.surface, 26, this));
        String[] routes = {"home", "search", "mine"};
        String[] icons = {"compass", "search", "user"};
        int[] labels = {R.string.core_nav_home, R.string.core_search_action, R.string.core_tab_mine};
        for (int i = 0; i < routes.length; i++) {
            String route = routes[i]; boolean active = route.equals(presentation.route);
            LinearLayout b = Ui.column(this); b.setGravity(Gravity.CENTER);
            b.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
            b.setBackground(active ? Ui.round((colors.accent & 0xFFFFFF) | 0x1A000000, 21, this) : null);
            b.setFocusable(true); b.setSelected(active); b.setContentDescription(getString(labels[i]));
            b.addView(new CoreIconView(this, icons[i], active ? colors.accent : colors.muted, 21),
                Ui.lp(Ui.dp(this, 21), Ui.dp(this, 21)));
            TextView label = Ui.text(this, getString(labels[i]), 12, active ? colors.accent : colors.muted, false);
            label.setIncludeFontPadding(false);
            LinearLayout.LayoutParams textParams = Ui.lp(-2, -2); textParams.topMargin = Ui.dp(this, 4);
            b.addView(label, textParams);
            b.setOnClickListener(v -> { if (!route.equals(presentation.route)) navigate(route); });
            LinearLayout.LayoutParams lp = Ui.lp(0, -2); lp.weight = 1;
            if (i < routes.length - 1) lp.rightMargin = Ui.dp(this, 6);
            bottomNav.addView(b, lp);
        }
    }

    private void renderContent() {
        if (!renderedPane.isEmpty()) paneOffsets.put(renderedPane, scroll.getScrollY());
        renderedPane = paneContext();
        final int generation = ++renderGeneration;
        final int restoreOffset = paneOffsets.containsKey(renderedPane) ? paneOffsets.get(renderedPane) : 0;
        scroll.post(() -> { if (generation == renderGeneration) scroll.scrollTo(0, restoreOffset); });
        if (searchInput != null && searchInput.hasFocus()) {
            searchRestoreFocus = true;
            searchSelectionStart = Math.max(0, searchInput.getSelectionStart());
            searchSelectionEnd = Math.max(searchSelectionStart, searchInput.getSelectionEnd());
        }
        if (!"search".equals(presentation.pane)) searchRestoreFocus = false;
        if ("search".equals(presentation.pane)) mainPane.post(() -> {
            if (generation != renderGeneration || searchInput == null || !searchRestoreFocus) return;
            searchInput.requestFocus();
            int length = searchInput.length();
            searchInput.setSelection(Math.min(length, searchSelectionStart), Math.min(length, searchSelectionEnd));
            searchRestoreFocus = false;
        });
        searchInput = null;
        LinearLayout host = presentation.sidePlayer ? sideContent : "player".equals(presentation.pane) ? fullPlayerContent : null;
        if (playerArtwork != null && host == null) playerArtwork.setRunning(false);
        // Don't detach the animated view for a same-pane metadata, progress or palette refresh.
        for (LinearLayout pane : new LinearLayout[]{fullPlayerContent, sideContent}) {
            for (int i = pane.getChildCount() - 1; i >= 0; i--) {
                if (pane != host || pane.getChildAt(i) != playerArtwork) pane.removeViewAt(i);
            }
        }
        content.removeAllViews();
        if (!"queue".equals(presentation.pane)) { queuePane = null; queueHost.removeAllViews(); }
        if (!"lyrics".equals(presentation.pane) && lyricsPane != null) {
            lyricsPane.release(); lyricsPane = null; lyricsHost.removeAllViews(); renderedLyricKey = "";
        }
        content.setPadding(0, 0, 0, Ui.dp(this, presentation.settings ? 28 : 0)); content.setBackground(null);
        progress = null; timeLabel = null; durationLabel = null; playerLyricLine = null;
        draggingProgress = false;
        if (presentation.isImmersive) { renderImmersive(); return; }
        if (stagePane != null) { stagePane.foreground(false); mainPane.removeView(stagePane); stagePane = null; }
        if (presentation.settingsWide) {
            String key = activeSettingsKey();
            content.addView(Ui.title(this, settingsTitle(key), 19)); content.addView(Ui.spacer(this, 14));
            if ("services".equals(key)) renderServices(); else renderSettingsDetail();
            return;
        }
        String route = presentation.pane;
        if ("player".equals(route)) {
            LinearLayout browseContent = content;
            try { content = fullPlayerContent; renderPlayerExpanded(); }
            finally { content = browseContent; }
            return;
        }
        if ("search".equals(route)) { renderSearch(); return; }
        if ("mine".equals(route)) { renderMine(); return; }
        if ("local".equals(route)) { renderLocal(); return; }
        if ("library".equals(route)) { renderLibrary(); return; }
        if ("library-detail".equals(route)) { renderLibraryDetail(); return; }
        if ("local-detail".equals(route)) { renderLocalDetail(); return; }
        if ("offline".equals(route)) { renderOffline(); return; }
        if ("history".equals(route)) { renderHistory(); return; }
        if ("settings".equals(route)) { renderSettings(); return; }
        if ("lyrics".equals(route)) { renderLyrics(); return; }
        if ("queue".equals(route)) { renderQueue(); return; }
        if ("services".equals(route)) { renderServices(); return; }
        if ("settings-detail".equals(route)) { renderSettingsDetail(); return; }
        if ("home".equals(route) && (!cookie.isEmpty() || !omspToken.isEmpty())) loadDiscoveryIfNeeded();
        renderHome();
    }

    private String paneContext() {
        if (presentation.settings) return presentation.pane + ":" + activeSettingsKey();
        if ("library-detail".equals(presentation.pane)) return "detail:" + detailVisit;
        if ("local-detail".equals(presentation.pane)) return "local-detail:" + currentPlaylistId;
        if ("search".equals(presentation.pane)) return "search:" + searchKind + ":" + searchText;
        if ("history".equals(presentation.pane)) return "history:" + historyStats;
        return presentation.pane;
    }

    private String activeSettingsKey() {
        if ("services".equals(currentScreen) || "settings".equals(currentScreen)) return "services";
        return detailKey;
    }

    private void renderAuxiliaryPanes() {
        LinearLayout mainContent = content;
        try {
            settingsContent.removeAllViews();
            if (presentation.settingsWide) { content = settingsContent; renderSettings(); }
            if (presentation.sidePlayer) {
                content = sideContent; renderingSidePlayer = true; renderPlayerExpanded();
            }
        } finally { content = mainContent; renderingSidePlayer = false; }
    }

    private void openSettingsDetail(String key) {
        enterSettings("services".equals(key) ? "services" : "settings-detail", key, true);
    }

    private String detailKey = "theme";
    private String settingsTitle(String key) {
        if ("services".equals(key)) return getString(R.string.core_services);
        if ("play".equals(key)) return getString(R.string.core_settings_playback);
        if ("sound".equals(key)) return getString(R.string.core_settings_audio);
        if ("sleep".equals(key)) return getString(R.string.core_sleep_title);
        if ("theme".equals(key)) return getString(R.string.core_settings_theme);
        if ("lyrics".equals(key)) return getString(R.string.core_settings_lyrics);
        if ("visual".equals(key)) return getString(R.string.core_stage_title);
        if ("night".equals(key)) return getString(R.string.core_clock_open);
        if ("windows".equals(key)) return getString(R.string.core_window_label);
        if ("sync".equals(key)) return getString(R.string.core_sync_title);
        if ("storage".equals(key)) return getString(R.string.core_settings_storage);
        if ("backup".equals(key)) return getString(R.string.core_settings_backup);
        if ("privacy".equals(key)) return getString(R.string.core_pref_privacy);
        if ("about".equals(key)) return getString(R.string.core_pref_about);
        return getString(R.string.core_settings);
    }

    private interface SliderCommit { void apply(int value); }
    private void styleSlider(int title, int value, int minimum, int maximum, int step, SliderCommit commit) {
        styleSlider(content, title, value, minimum, maximum, step, commit);
    }
    private void styleSlider(LinearLayout parent, int title, int value, int minimum, int maximum, int step, SliderCommit commit) {
        boolean formatted = title == R.string.core_burst_count || title == R.string.core_clock_delay || title == R.string.core_clock_time;
        TextView label = Ui.label(this, formatted ? getString(title, value) : getString(title) + " · " + value);
        parent.addView(label);
        SeekBar seek = new PlaybackSlider(this, colors, still());
        seek.setMax((maximum - minimum) / step); seek.setProgress((value - minimum) / step);
        seek.setContentDescription(label.getText());
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            boolean dragging;
            @Override public void onStartTrackingTouch(SeekBar v) { dragging = true; }
            @Override public void onProgressChanged(SeekBar v, int p, boolean user) {
                int n = minimum + p * step;
                label.setText(formatted ? getString(title, n) : getString(title) + " · " + n);
                v.setContentDescription(label.getText());
                if (user && !dragging) commit.apply(n);
            }
            @Override public void onStopTrackingTouch(SeekBar v) {
                dragging = false;
                if (!PlaybackSlider.cancelled(v)) commit.apply(minimum + v.getProgress() * step);
            }
        });
        parent.addView(seek, Ui.lp(-1, Ui.dp(this, PlaybackSlider.HEIGHT_DP)));
    }

    private void renderSettingsDetail() {
        if ("services".equals(detailKey)) { renderServices(); return; }
        if ("theme".equals(detailKey)) {
            AppearancePanel panel = new AppearancePanel(this, colors, mode, accent, this::setMode, this::setAccent);
            content.addView(panel, Ui.lp(-1,-2));
            panel.option(R.string.core_match_cover, R.string.core_match_detail, matchCover, v -> { matchCover = !matchCover; persistTheme(); render(); });
            panel.option(R.string.core_rhythm, R.string.core_rhythm_detail, rhythm, v -> toggleRhythm());
            panel.option(R.string.core_burst_enabled, R.string.core_burst_help, particles, v -> {
                particles = !particles; persistTheme(); render();
            });
            if (particles) {
                LinearLayout demo = Ui.row(this), amount = Ui.column(this);
                FrameLayout target = new FrameLayout(this);
                target.addView(new CoreIconView(this,"heart",colors.accent,26),new FrameLayout.LayoutParams(Ui.dp(this,26),Ui.dp(this,26),Gravity.CENTER));
                demo.addView(amount,Ui.weight()); demo.addView(target,Ui.lp(Ui.dp(this,112),Ui.dp(this,112)));
                panel.item(demo);
                styleSlider(amount, R.string.core_burst_count, particleCount, 16, 96, 8, n -> {
                    particleCount = n; persistTheme();
                    if (!still()) PlayerMotion.burst(windowLayer, target, colors.accent, particleCount, 112);
                });
                amount.addView(Ui.ghost(this, getString(R.string.core_burst_demo), v -> {
                    if (!still()) PlayerMotion.burst(windowLayer, target, colors.accent, particleCount, 112);
                }));
            }
            panel.option(R.string.core_disc_style, 0, recordArtwork, v -> {
                recordArtwork = !recordArtwork; persistTheme(); render();
            });
            panel.option(R.string.core_player_left, 0, playerLeft, v -> {
                playerLeft = !playerLeft; persistTheme(); render();
            });
            LinearLayout artControls = Ui.column(this); panel.item(artControls);
            styleSlider(artControls, R.string.core_art_round, artworkRadius, 0, 64, 1, n -> {
                artworkRadius = n; persistTheme();
            });
            styleSlider(artControls, R.string.core_art_blur, artBlur, 0, 120, 1, n -> {
                artBlur = n; persistTheme();
                refreshBlur();
            });
            styleSlider(artControls, R.string.core_art_alpha, artOpacity, 0, 50, 1, n -> {
                artOpacity = n; persistTheme();
            });
            panel.option(R.string.core_stage_vibrate, 0, haptic, v -> {
                haptic = !haptic; feedback(v); persistTheme(); render();
            });
            panel.option(R.string.core_stage_motion, 0, reduceMotion, v -> {
                reduceMotion = !reduceMotion; persistTheme(); render();
            });
            TextView reset = Ui.button(this,getString(R.string.core_reset),false,v -> resetArtwork());
            reset.setBackground(Ui.round(colors.secondary,8,this)); reset.setTextColor(colors.secondaryForeground);
            panel.item(reset);
            panel.setSaveFailed(themeSaveFailed);
        } else if ("lyrics".equals(detailKey)) {
            content.addView(new LyricOptionsView(this, lyricStyle(), this::applyLyricStyle));
            content.addView(Ui.ghost(this, getString(R.string.core_reset), v -> {
                LyricsPane.Style reset = new LyricsPane.Style();
                reset.secondary = Integer.parseInt(lyricSecondary); reset.reduceMotion = reduceMotion;
                applyLyricStyle(reset); render();
            }));
        } else if ("play".equals(detailKey)) {
            content.addView(Ui.button(this, (autoFill ? "✓ " : "") + "推荐自动续播", autoFill, v -> { autoFill = !autoFill; saveState(); render(); }));
            content.addView(Ui.button(this, (resumeOnFocus ? "✓ " : "") + "中断后继续播放", resumeOnFocus, v -> { resumeOnFocus = !resumeOnFocus; saveState(); render(); }));
            content.addView(Ui.button(this, (fadeAudio ? "✓ " : "") + "播放与暂停时淡入淡出", fadeAudio, v -> { fadeAudio = !fadeAudio; saveState(); render(); }));
            content.addView(Ui.button(this, (mixAudio ? "✓ " : "") + "与其他应用同时播放", mixAudio, v -> { mixAudio = !mixAudio; saveState(); render(); }));
        } else if ("sound".equals(detailKey)) {
            content.addView(Ui.title(this, "播放音质", 16));
            for (String[] l : new String[][]{{"standard", "标准"}, {"higher", "较高"}, {"exhigh", "极高"}, {"lossless", "无损"}, {"hires", "Hi-Res"}}) {
                content.addView(Ui.button(this, l[1] + (l[0].equals(level) ? "  ✓" : ""), l[0].equals(level), v -> { level = l[0]; saveState(); render(); }));
            }
            content.addView(Ui.spacer(this, 12));
            content.addView(Ui.title(this, "十段均衡器", 16));
            content.addView(Ui.muted(this, "使用 Android AudioEffect Equalizer（5 段设备均衡器，映射到十段预设）。", 12));
            for (String[] p : new String[][]{{"0", "平直"}, {"1", "流行"}, {"2", "摇滚"}, {"3", "爵士"}, {"4", "古典"}, {"5", "舞曲"}, {"6", "人声"}, {"7", "电子"}}) {
                content.addView(Ui.button(this, p[1] + (p[0].equals("" + eqPreset) ? "  ✓" : ""), p[0].equals("" + eqPreset), v -> applyEq(Integer.parseInt(p[0]))));
            }
        } else if ("visual".equals(detailKey)) {
            stagePreferences(content, false);
            content.addView(Ui.button(this, "进入全屏律动", true, v -> openStage()));
            content.addView(Ui.button(this, "进入息屏时钟", false, v -> openClock()));
        } else if ("night".equals(detailKey)) {
            stagePreferences(content, true);
            content.addView(Ui.button(this, getString(R.string.core_clock_open), true, v -> openClock()));
        } else if ("storage".equals(detailKey)) {
            content.addView(Ui.muted(this, "清除临时搜索缓存，不影响已保存的歌单和播放队列。", 13));
            content.addView(Ui.button(this, "清除搜索缓存", true, v -> { currentList.clear(); setStatus("已清除临时搜索缓存"); render(); }));
            content.addView(Ui.button(this, "清除播放队列", false, v -> new AlertDialog.Builder(this)
                .setMessage("清空播放队列并停止播放？不会删除本地音频文件。")
                .setNegativeButton("取消", null).setPositiveButton("确认", (dialog, which) -> clearQueue()).show()));
        } else if ("privacy".equals(detailKey)) {
            content.addView(Ui.muted(this, "搜索词会发送到已登录的音乐服务，来源筛选仅作用于返回结果。凭证保存在本机，不随歌单同步或备份。", 13));
            content.addView(Ui.button(this, (historyEnabled ? "✓ " : "") + "记录收听历史", historyEnabled, v -> {
                flushListening();
                historyEnabled = !historyEnabled;
                listening.suppressCurrent();
                suppressedListeningTicket = playbackGeneration;
                saveState(); render();
            }));
            content.addView(Ui.muted(this, "关闭后不再记录新播放，也不再用历史排序推荐。已有记录可在历史页删除。", 12));
            content.addView(Ui.button(this, "保留最近 12 次搜索", true, v -> showInfo("数据与隐私", "搜索记录始终保存在本机，可在搜索页删除。")));
            content.addView(Ui.button(this, "清除最近搜索", true, v -> { prefs.edit().putString("recent", "").apply(); render(); }));
        } else if ("backup".equals(detailKey)) {
            content.addView(Ui.muted(this, "当前仅支持导出本机JSON，恢复与格式兼容校验尚未迁移。", 13));
            content.addView(Ui.button(this, "导出本机数据", true, v -> backupDialog()));
        } else if ("about".equals(detailKey)) {
            content.addView(Ui.title(this, "云享社 3.5", 22));
            try {
                String version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
                content.addView(Ui.muted(this, "版本 " + version + " · 开发版", 13));
            } catch (Exception ignored) { }
            content.addView(Ui.muted(this, "从第一首歌到今天，谢谢你一路陪伴。愿你每次打开这里，都能听见喜欢的音乐。", 14));
            content.addView(Ui.spacer(this, 10));
            content.addView(Ui.muted(this, "界面采用 SparkUI 风格资源，音频使用 Android MediaPlayer + MediaSession，支持网易云音乐与 OMSP。", 13));
        } else if ("sleep".equals(detailKey)) {
            content.addView(Ui.button(this, getString(R.string.core_sleep_title), true, v -> sleepDialog()));
        } else if ("windows".equals(detailKey) || "sync".equals(detailKey)) {
            content.addView(Ui.muted(this, "此页尚未迁移；当前开发构建不提供该能力，不能作为原版功能验收。", 14));
        }
    }

    private void refreshBlur() {
        Entry song = currentTrack();
        if (artFrames != null && song != null && currentArt(song, artFrames.source, artRevision))
            acceptArtwork(song, artFrames.source, artRevision, artFrames.preview);
    }

    private void resetArtwork() {
        playerLeft = haptic = reduceMotion = recordArtwork = rhythm = matchCover = false;
        neighbors = false; particles = true; playerSplit = LayoutRules.DEFAULT_SPLIT;
        artworkRadius = 24; artBlur = 78; artOpacity = 16; particleCount = 48;
        accent = "blue"; refreshBlur(); setMode("system");
    }

    /** Theme changes use commit so disk failure can surface the Core save_failed warning. */
    private boolean persistTheme() {
        boolean ok = prefs.edit()
            .putString("mode", mode).putString("accent", accent)
            .putBoolean("matchCover", matchCover).putBoolean("rhythm", rhythm)
            .putBoolean("recordArtwork", recordArtwork).putBoolean("playerLeft", playerLeft)
            .putBoolean("particles", particles).putBoolean("reduceMotion", reduceMotion)
            .putBoolean("haptic", haptic).putBoolean("neighbors", false)
            .putInt("artworkRadius", artworkRadius).putInt("artBlur", artBlur)
            .putInt("artOpacity", artOpacity).putInt("particlesCount", particleCount)
            .putFloat("playerSplit", (float)playerSplit).commit();
        themeSaveFailed = !ok;
        return ok;
    }

    private void setMode(String m) {
        mode = AppearanceRules.mode(m); colors = new Palette(AppearanceRules.dark(mode, isNight()), accent); Ui.colors = colors;
        getWindow().setStatusBarColor(Color.TRANSPARENT); getWindow().setNavigationBarColor(Color.TRANSPARENT);
        persistTheme(); render();
    }
    private void setAccent(String a) {
        accent = AppearanceRules.accent(a); colors = new Palette(AppearanceRules.dark(mode, isNight()), accent); Ui.colors = colors;
        persistTheme(); render();
    }
    private void applyEq(int preset) {
        eqPreset = preset;
        if (media != null) {
            try {
                if (equalizer == null) equalizer = new Equalizer(0, audioSession);
                equalizer.setEnabled(true);
                short bands = equalizer.getNumberOfBands();
                short[] levelRange = equalizer.getBandLevelRange();
                for (short i = 0; i < bands; i++) {
                    float center = (float) (i + 1) / (bands + 1);
                    short value = (short) (preset == 0 ? 0 : (preset % 2 == 1 ? 1 : -1) * (center - 0.5f) * 2000);
                    value = (short) Math.max(levelRange[0], Math.min(levelRange[1], value));
                    equalizer.setBandLevel(i, value);
                }
            } catch (Exception e) { setStatus("均衡器不可用：" + e.getMessage()); }
        }
        setStatus("均衡器预设已应用"); render();
    }

    private void navigate(String screen) {
        if ("services".equals(screen)) { openServices(); return; }
        if ("settings".equals(screen)) { openSettings(); return; }
        detailGeneration++; searchGeneration++; loading = false; searching = false;
        detailFrames.clear();
        if ("home".equals(currentScreen) || "search".equals(currentScreen) || "mine".equals(currentScreen)) libraryOrigin = currentScreen;
        if ("search".equals(screen) && !screen.equals(currentScreen)) currentList.clear();
        returnScreen = currentScreen;
        currentScreen = screen;
        expanded = false;
        queueOpen = false;
        queueFromLyrics = false;
        titleValue = heading(screen);
        if ("home".equals(screen) && (!cookie.isEmpty() || !omspToken.isEmpty())) loadDiscovery();
        if ("library".equals(screen)) loadPlaylists();
        if ("history".equals(screen)) refreshHistory();
        if ("mine".equals(screen)) titleValue = "我的";
        render();
    }

    private void goBack() {
        if (presentation.settings) {
            if (!directSettingsSection && !presentation.settingsWide && !"settings".equals(currentScreen)) {
                currentScreen = "settings"; titleValue = getString(R.string.core_settings);
            } else {
                currentScreen = settingsOrigin; titleValue = settingsOriginTitle; expanded = settingsOriginExpanded;
            }
            render(); return;
        }
        if ("stage".equals(currentScreen) || "clock".equals(currentScreen)) { closeImmersive(); return; }
        if (queueOpen || "queue".equals(currentScreen)) {
            toggleQueue(); return;
        }
        if ("lyrics".equals(currentScreen)) { closeLyrics(); return; }
        if (presentation.playerExpanded) {
            if (queueOpen) { queueOpen = false; render(); } else collapsePlayer();
            return;
        }
        if ("player".equals(currentScreen)) { collapsePlayer(); return; }
        if ("library-detail".equals(currentScreen) && !detailFrames.isEmpty()) {
            detailGeneration++; loading = false;
            DetailFrame frame = detailFrames.remove(detailFrames.size() - 1);
            currentScreen = frame.route; titleValue = frame.title; returnScreen = frame.back;
            currentPlaylistId = frame.playlist; currentDetailKind = frame.kind; detailParent = frame.parent;
            detailVisit = frame.visit;
            paneOffsets.put(frame.pane, frame.offset);
            QueueActions.replace(currentList, frame.entries); render(); return;
        }
        if ("library-detail".equals(currentScreen)) { navigate("library"); return; }
        if ("local-detail".equals(currentScreen)) { navigate("local"); return; }
        if ("settings-detail".equals(currentScreen)) { currentScreen = "settings"; titleValue = "设置"; render(); return; }
        String target = "search".equals(currentScreen) || "mine".equals(currentScreen) ? "home" : libraryOrigin;
        navigate(target);
    }

    private void collapsePlayer() {
        expanded = false; queueOpen = false; queueFromLyrics = false;
        currentScreen = playerOrigin; titleValue = playerOriginTitle; render();
    }

    @Override public void onBackPressed() {
        if (!presentation.playerExpanded && !queueOpen && "home".equals(currentScreen)) { super.onBackPressed(); return; }
        goBack();
    }

    private String heading(String screen) {
        if ("search".equals(screen)) return getString(R.string.core_search_action);
        if ("mine".equals(screen)) return getString(R.string.core_shelf_title);
        if ("local".equals(screen)) return getString(R.string.core_my_collection);
        if ("library".equals(screen)) return getString(R.string.core_nav_cloud);
        if ("offline".equals(screen)) return "下载与本地音乐";
        if ("history".equals(screen)) return "听歌足迹";
        if ("settings".equals(screen)) return "设置";
        if ("services".equals(screen)) return "音乐服务";
        if ("queue".equals(screen)) return "播放队列";
        if ("lyrics".equals(screen)) return "歌词";
        if ("player".equals(screen)) return "正在播放";
        return "云享社";
    }

    private void setStatus(String text) {
        boolean changed = !text.equals(status);
        status = text;
        if (statusView != null) statusView.setText(text);
        // Playback state is already visible in the bar, timeline, or system media controls.
        if (("loading".equals(playbackPhase) && text.equals(playbackHint)) || "正在播放".equals(text) || "已暂停".equals(text)) return;
        if (changed && root != null && root.hasWindowFocus() && !isFinishing()) {
            if (statusToast != null) statusToast.cancel();
            statusToast = android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_SHORT);
            statusToast.show();
        }
    }

    private void renderHome() {
        if (cookie.isEmpty() && omspToken.isEmpty()) {
            renderLanding(false);
            return;
        }
        LinearLayout card = Ui.column(this);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        card.setBackground(Ui.round(PlayerVisuals.blend(colors.card, colors.accent, colors.dark ? .18 : .10), 22, this));
        LinearLayout top = Ui.row(this);
        if (!discoverySongs.isEmpty()) top.addView(Ui.art(this, Ui.cover(discoverySongs.get(0)), 78, 14, 400));
        LinearLayout heading = Ui.column(this);
        heading.addView(Ui.text(this, getString(R.string.core_rec_tracks), 24, colors.ink, true));
        String explanation = "daily".equals(discoveryMode) ? getString(R.string.core_rec_explain_daily)
            : "fresh".equals(discoveryMode) ? getString(R.string.core_rec_explain_fresh)
            : getString(R.string.core_rec_explain_familiar);
        heading.addView(Ui.muted(this, explanation, 13));
        LinearLayout.LayoutParams headingParams = Ui.lp(0, -2); headingParams.weight = 1; headingParams.leftMargin = Ui.dp(this, 12);
        top.addView(heading, headingParams);
        if (!discoverySongs.isEmpty()) {
            FrameLayout play = new FrameLayout(this);
            play.setContentDescription(getString(R.string.core_songs_all));
            play.setFocusable(true); play.setClickable(true);
            play.setBackground(Ui.round(colors.accent, 12, this));
            play.addView(new CoreIconView(this, "play", colors.primaryForeground, 24),
                new FrameLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24), Gravity.CENTER));
            PlayerMotion.press(play, true, still());
            play.setOnClickListener(v -> playList(discoverySongs, 0));
            top.addView(play, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40)));
        }
        card.addView(top);
        if (!discoveryDaily.isEmpty() || !discoveryMix.isEmpty()) {
            card.addView(Ui.spacer(this, 12));
            LinearLayout modes = Ui.row(this);
            String[][] modeLabels = {{"daily", getString(R.string.core_rec_daily)}, {"fresh", getString(R.string.core_rec_fresh)},
                {"familiar", getString(R.string.core_rec_familiar)}};
            for (String[] mode : modeLabels) {
                TextView chip = discoveryChip(mode[1], mode[0].equals(discoveryMode), () -> {
                    discoveryMode = mode[0]; saveState(); updateDiscoveryRanking(); render();
                });
                LinearLayout.LayoutParams chipParams = Ui.lp(-2, Ui.dp(this, 32));
                chipParams.rightMargin = Ui.dp(this, 8);
                modes.addView(chip, chipParams);
            }
            card.addView(modes);
        }
        if (discoveryLoading && discoverySongs.isEmpty()) {
            card.addView(Ui.spacer(this, 12)); card.addView(Ui.muted(this, "正在加载…", 13));
        } else if (discoverySongs.isEmpty() && discoveryFailed.isEmpty() && !discoveryAuthExpired) {
            card.addView(Ui.spacer(this, 12)); card.addView(Ui.muted(this, "暂时没有更多推荐", 13));
        }
        if (discoveryAuthExpired || !discoveryFailed.isEmpty()) {
            card.addView(Ui.spacer(this, 12));
            LinearLayout alert = Ui.row(this);
            alert.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
            alert.setBackground(Ui.outline(Palette.withAlpha(0xFFF59E0B, colors.dark ? 0x26 : 0x1A), colors.border, 12, this));
            TextView message = Ui.text(this, discoveryAuthExpired ? "登录可能已过期，请重新登录" : getString(R.string.core_rec_partial), 13, colors.ink, false);
            alert.addView(message, Ui.weight());
            alert.addView(Ui.ghost(this, discoveryAuthExpired ? "重新登录" : getString(R.string.core_account_retry), v -> {
                if (discoveryAuthExpired) openServices(); else loadDiscovery();
            }), Ui.lp(-2, -2));
            card.addView(alert);
        }
        content.addView(card);
        content.addView(Ui.spacer(this, 14));

        LinearLayout listening = Ui.row(this);
        listening.setFocusable(true); listening.setClickable(true);
        listening.setOnClickListener(v -> navigate("history"));
        listening.addView(new CoreIconView(this, "chart-bar", colors.foreground, 16), Ui.lp(Ui.dp(this, 16), Ui.dp(this, 16)));
        TextView listeningTitle = Ui.text(this, getString(R.string.core_listening_title), 13, colors.foreground, false);
        listeningTitle.setPadding(Ui.dp(this, 8), 0, 0, 0); listening.addView(listeningTitle);
        listening.addView(new View(this), Ui.weight());
        if (!history.isEmpty()) {
            listening.addView(Ui.muted(this, getString(R.string.core_listening_unique), 12));
            TextView count = Ui.text(this, String.valueOf(history.size()), 14, colors.accent, false);
            count.setPadding(Ui.dp(this, 6), 0, 0, 0); listening.addView(count);
        }
        listening.setPadding(0, 0, Ui.dp(this, 12), 0);
        content.addView(listening);
        content.addView(Ui.spacer(this, 14));

        for (int i = 0; i < Math.min(3, discoverySongs.size()); i++) content.addView(songRow(discoverySongs.get(i), i));
        if (!discoveryPicks.isEmpty()) {
            discoveryCarousel(getString(R.string.core_rec_lists), discoveryPicks);
            content.addView(Ui.spacer(this, 14));
        }
        if (!discoveryCharts.isEmpty()) {
            discoveryCarousel(getString(R.string.core_rec_charts), discoveryCharts);
            content.addView(Ui.spacer(this, 14));
        }
        if (discoverySongs.size() > 3) {
            content.addView(Ui.title(this, getString(R.string.core_rec_more), 19));
            content.addView(Ui.spacer(this, 8));
        }
        for (int i = 3; i < discoverySongs.size(); i++) content.addView(songRow(discoverySongs.get(i), i));
        content.addView(Ui.spacer(this, 12));
    }

    private TextView discoveryChip(String label, boolean selected, Runnable click) {
        TextView chip = Ui.text(this, label, 14, selected ? colors.secondaryForeground : colors.foreground, false);
        chip.setGravity(Gravity.CENTER); chip.setMinHeight(Ui.dp(this, 32));
        chip.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        chip.setBackground(Ui.outline(selected ? colors.secondary : Color.TRANSPARENT, colors.input, 8, this));
        chip.setFocusable(true);
        chip.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.ToggleButton"); info.setCheckable(true); info.setChecked(selected);
            }
        });
        chip.setOnClickListener(v -> click.run());
        return chip;
    }

    private void discoveryCarousel(String title, List<Entry> items) {
        content.addView(Ui.title(this, title, 19));
        content.addView(Ui.spacer(this, 10));
        LinearLayout row = Ui.row(this); row.setGravity(Gravity.TOP);
        int count = Math.min(40, items.size());
        for (int i = 0; i < count; i++) {
            Entry entry = items.get(i);
            LinearLayout item = Ui.column(this);
            item.setFocusable(true);
            item.addView(Ui.art(this, Ui.cover(entry), 124, 22, 400));
            TextView name = Ui.text(this, entry.title, 14, colors.ink, false);
            name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            Ui.trim(name, 2);
            LinearLayout.LayoutParams nameParams = Ui.lp(Ui.dp(this, 124), -2); nameParams.topMargin = Ui.dp(this, 6);
            item.addView(name, nameParams);
            TextView provider = Ui.muted(this, "netease".equals(entry.provider)
                ? getString(R.string.core_source_ncm) : getString(R.string.core_source_omsp), 11);
            LinearLayout.LayoutParams providerParams = Ui.lp(-2, -2); providerParams.topMargin = Ui.dp(this, 4);
            item.addView(provider, providerParams);
            item.setOnClickListener(v -> openPlaylist(entry));
            LinearLayout.LayoutParams lp = Ui.lp(Ui.dp(this, 124), -2); lp.rightMargin = Ui.dp(this, 12);
            row.addView(item, lp);
        }
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false); scroll.addView(row);
        content.addView(scroll);
    }

    private void renderMine() {
        renderLanding(true);
    }

    private void renderLanding(boolean mine) {
        content.addView(new LibraryLandingView(this, colors, mine, history, new LibraryLandingView.Actions() {
            @Override public void open(String route) { navigate(route); }
            @Override public void services() { openServices(); }
            @Override public void play(List<Entry> tracks, int index) { playList(tracks, index); }
        }), Ui.lp(-1, -2));
    }

    private View shortcut(String title, String note, View.OnClickListener click) {
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12));
        LinearLayout col = Ui.column(this);
        col.addView(Ui.title(this, title, 16));
        col.addView(Ui.muted(this, note, 12));
        row.addView(col, Ui.weight());
        row.addView(Ui.text(this, "›", 22, colors.muted, false));
        row.setOnClickListener(click);
        return row;
    }

    private void renderSearch() {
        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        EditText input = new EditText(this);
        input.setHint(getString(R.string.core_search_music));
        searchInput = input;
        input.setText(searchDraft);
        final TextView searchButton = Ui.button(this, getString(R.string.core_search_action), true, v -> {
            searchText = input.getText().toString().trim();
            if (!searchText.isEmpty()) doSearch();
        });
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { searchDraft = text.toString(); }
            @Override public void afterTextChanged(android.text.Editable text) {
                boolean enabled = !searchDraft.trim().isEmpty();
                searchButton.setEnabled(enabled); searchButton.setAlpha(enabled ? 1f : .5f);
            }
        });
        input.setTextColor(colors.ink); input.setHintTextColor(colors.muted);
        input.setSingleLine(true); input.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((text, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) return false;
            searchText = searchDraft.trim(); doSearch(); return true;
        });
        input.setBackground(Ui.round(colors.surface, 14, this));
        bar.addView(input, Ui.weight());
        boolean searchEnabled = !searchDraft.trim().isEmpty();
        searchButton.setEnabled(searchEnabled); searchButton.setAlpha(searchEnabled ? 1f : .5f);
        bar.addView(searchButton);
        content.addView(bar);
        content.addView(Ui.spacer(this, 8));
        if (!searchText.isEmpty()) {
            LinearLayout kinds = Ui.row(this);
            String[][] kindsLabels = {{"songs", getString(R.string.core_songs)}, {"playlists", getString(R.string.core_playlists)},
                {"albums", getString(R.string.core_albums)}, {"artists", getString(R.string.core_artists)}};
            for (String[] k : kindsLabels) {
                TextView chip = discoveryChip(k[1], k[0].equals(searchKind), () -> {
                    searchText = searchDraft.trim(); searchKind = k[0]; doSearch();
                });
                LinearLayout.LayoutParams lp = Ui.lp(-2, Ui.dp(this, 32)); lp.rightMargin = Ui.dp(this, 8);
                kinds.addView(chip, lp);
            }
            content.addView(kinds);
            content.addView(Ui.spacer(this, 8));
        }
        if (!searchText.isEmpty() && searching) content.addView(Ui.muted(this, "正在加载…", 13));
        if (!searchText.isEmpty() && !searching && currentList.isEmpty()) content.addView(Ui.muted(this, "没有找到匹配的内容。", 14));
        for (int i = 0; i < currentList.size(); i++) content.addView(searchResultRow(currentList.get(i), i));
        if (searchText.isEmpty()) {
            LinearLayout historyHead = Ui.row(this);
            historyHead.addView(Ui.text(this, getString(R.string.core_search_history), 14, colors.ink, false), Ui.weight());
            historyHead.addView(Ui.ghost(this, getString(R.string.core_history_clear_terms), v -> {
                prefs.edit().putString("recent", "").apply(); render();
            }), Ui.lp(-2, -2));
            content.addView(historyHead);
            String recent = prefs.getString("recent", "");
            if (recent.isEmpty()) content.addView(Ui.muted(this, "还没有搜索记录", 13));
            String[] terms = recent.split("\\n");
            for (String term : terms) if (!term.isEmpty()) {
                LinearLayout row = Ui.row(this);
                row.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6));
                row.addView(Ui.text(this, term, 14, colors.ink, false), Ui.weight());
                row.addView(iconButton("trash", getString(R.string.core_delete_term), true, v -> { removeRecent(term); render(); }),
                    Ui.lp(Ui.dp(this, 32), Ui.dp(this, 32)));
                row.setOnClickListener(v -> { searchDraft = term; searchText = term; doSearch(); });
                content.addView(row);
            }
        }
    }

    private void removeRecent(String term) {
        String old = prefs.getString("recent", "");
        StringBuilder out = new StringBuilder();
        for (String s : old.split("\\n")) if (!s.isEmpty() && !s.equals(term)) { if (out.length() > 0) out.append('\n'); out.append(s); }
        prefs.edit().putString("recent", out.toString()).apply();
    }

    private void renderLocal() {
        content.addView(Ui.muted(this, "本机歌单可混合不同来源的歌曲。", 13));
        content.addView(Ui.spacer(this, 10));
        LinearLayout actions = Ui.row(this);
        actions.addView(Ui.button(this, "新建歌单", true, v -> createPlaylistDialog()), Ui.weight());
        content.addView(actions);
        content.addView(Ui.spacer(this, 10));
        for (Entry list : playlists) {
            LinearLayout row = Ui.card(this, 16);
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            LinearLayout col = Ui.column(this);
            col.addView(Ui.title(this, list.title, 16));
            col.addView(Ui.muted(this, "本机歌单", 12));
            row.addView(col, Ui.weight());
            if (!"hearts".equals(list.id)) {
                row.addView(Ui.ghost(this, "重命名", v -> renamePlaylist(list)));
                row.addView(Ui.ghost(this, "删除", v -> deletePlaylist(list)));
            }
            row.setOnClickListener(v -> openLocalPlaylist(list));
            content.addView(row);
            content.addView(Ui.spacer(this, 8));
        }
    }

    private void createPlaylistDialog() {
        EditText input = new EditText(this);
        input.setHint("歌单名称");
        new AlertDialog.Builder(this).setTitle("新建歌单").setView(input)
            .setPositiveButton("保存", (d, w) -> {
                String name = input.getText().toString().trim();
                if (!name.isEmpty()) {
                    Entry e = new Entry("local", "device", "playlists", "local-" + System.currentTimeMillis(), name, "");
                    playlists.add(e); saveState(); render();
                }
            }).setNegativeButton("取消", null).show();
    }

    private void openLocalPlaylist(Entry list) {
        currentPlaylistId = list.id;
        currentList.clear();
        try {
            currentList.addAll(Entry.fromArray(new JSONArray(prefs.getString("list_" + list.id, "[]"))));
        } catch (Exception ignored) {}
        if ("hearts".equals(list.id) && currentList.isEmpty()) {
            for (Entry e : history) if (hearts.contains(e.identity())) currentList.add(e);
        }
        navigate("local-detail");
    }

    private void saveList(String id) {
        prefs.edit().putString("list_" + id, Entry.toArray(currentList).toString()).apply();
    }

    private void renamePlaylist(Entry list) {
        EditText input = new EditText(this); input.setText(list.title);
        new AlertDialog.Builder(this).setTitle("重命名").setView(input).setPositiveButton("保存", (d, w) -> {
            String name = input.getText().toString().trim(); if (!name.isEmpty()) { list.title = name; saveState(); render(); }
        }).setNegativeButton("取消", null).show();
    }

    private void deletePlaylist(Entry list) {
        new AlertDialog.Builder(this).setMessage("删除这份本机歌单及其中所有账号的歌曲记录？此操作无法撤销。")
            .setPositiveButton("删除", (d, w) -> { playlists.remove(list); saveState(); render(); })
            .setNegativeButton("取消", null).show();
    }

    private void renderLocalDetail() {
        Entry list = null;
        for (Entry p : playlists) if (p.id.equals(currentPlaylistId)) { list = p; break; }
        if (list == null) { content.addView(Ui.muted(this, "歌单不存在", 14)); return; }
        playlistHeader(list.title, null);
        content.addView(Ui.spacer(this, 8));
        content.addView(Ui.muted(this, "从歌曲旁的更多菜单添加歌曲。", 13));
        content.addView(Ui.spacer(this, 8));
        if ("hearts".equals(currentPlaylistId) && !cookie.isEmpty()) {
            content.addView(Ui.button(this, "同步网易云全部红心", false, v -> syncNetEaseHearts()));
        }
        for (int i = 0; i < currentList.size(); i++) {
            final Entry item = currentList.get(i);
            LinearLayout row = songRow(item, i);
            row.addView(Ui.ghost(this, "移除", v -> {
                currentList.remove(item);
                saveList(currentPlaylistId);
                render();
            }), Ui.lp(-2, -2));
            content.addView(row);
        }
    }

    private void syncNetEaseHearts() {
        setStatus("正在同步网易云红心…");
        final int generation = ++detailGeneration;
        final NetEaseClient client = new NetEaseClient(cookie, directScope);
        final String uid = neteaseUid;
        pool.execute(() -> {
            try {
                List<Entry> ids = client.likedList(uid);
                List<String> list = new ArrayList<>();
                for (Entry e : ids) list.add(e.id);
                List<Entry> tracks = client.songDetails(list);
                main.post(() -> {
                    if (generation != detailGeneration) return;
                    for (Entry track : tracks) hearts.add(track.identity());
                    currentList.clear(); currentList.addAll(tracks);
                    saveList("hearts");
                    saveState(); setStatus("已同步 " + tracks.size() + " 首红心歌曲"); render();
                });
            } catch (Exception e) {
                main.post(() -> { setStatus("同步红心失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage())); render(); });
            }
        });
    }

    private void renderLibrary() {
        boolean signedOut = cookie.isEmpty() && omspToken.isEmpty();
        if (!cookie.isEmpty()) content.addView(Ui.label(this, "网易云音乐 · 直连"));
        if (!omspToken.isEmpty()) content.addView(Ui.label(this, sourceName(omspEndpoint)));
        if (loading) content.addView(Ui.muted(this, "正在加载…", 14));
        if (currentList.isEmpty() && !loading) content.addView(Ui.muted(this, signedOut ? "连接音乐服务后查看歌单。" : "暂未加载到歌单", 14));
        for (Entry e : currentList) content.addView(playlistRow(e));
    }

    private void renderOffline() {
        LinearLayout head = Ui.row(this);
        head.addView(iconButton("chevron-left", getString(R.string.core_return_results), true, v -> goBack()), Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40)));
        head.addView(Ui.title(this, heading("offline").toString(), 20), Ui.weight());
        content.addView(head); content.addView(Ui.spacer(this, 8));
        content.addView(Ui.muted(this, "通过系统选择器导入音频，原文件保持不变。下载仅显示当前账号的曲目。", 13));
        content.addView(Ui.spacer(this, 8));
        LinearLayout row = Ui.row(this);
        row.addView(Ui.button(this, "导入音乐", true, v -> pickAudio()), Ui.weight());
        row.addView(Ui.button(this, "刷新下载", false, v -> { reconcileDownloads(); render(); }), Ui.weight());
        content.addView(row);
        content.addView(Ui.spacer(this, 10));
        renderDownloadTasks();
        if (localTracks.isEmpty()) content.addView(Ui.muted(this, "没有匹配的本地音乐", 14));
        List<Entry> items = new ArrayList<>(localTracks.values());
        for (int i = 0; i < items.size(); i++) {
            final Entry item = items.get(i);
            LinearLayout localRow = songRow(item, i);
            localRow.addView(Ui.ghost(this, "删除", v -> { localTracks.remove(item.id); saveState(); render(); }), Ui.lp(-2, -2));
            content.addView(localRow);
        }
    }

    private void renderDownloadTasks() {
        try {
            DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            android.database.Cursor c = manager.query(new DownloadManager.Query());
            if (c == null) return;
            content.addView(Ui.label(this, "下载任务 · " + c.getCount()));
            try {
                while (c.moveToNext()) {
                    long id = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID));
                    String title = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE));
                    int status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    long done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                    long total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                    String state = status == DownloadManager.STATUS_SUCCESSFUL ? "已完成" :
                        status == DownloadManager.STATUS_RUNNING ? "下载中" :
                        status == DownloadManager.STATUS_PAUSED ? "已暂停" :
                        status == DownloadManager.STATUS_PENDING ? "排队中" : "下载失败";
                    LinearLayout row = Ui.card(this, 16);
                    row.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
                    LinearLayout col = Ui.column(this);
                    col.addView(Ui.title(this, title == null ? "下载任务" : title, 15));
                    col.addView(Ui.muted(this, state + (total > 0 ? " · " + (done * 100 / total) + "%" : ""), 12));
                    row.addView(col, Ui.weight());
                    row.addView(Ui.ghost(this, "取消", v -> {
                        manager.remove(id);
                        OfflineDownload.removePending(pendingDownloads, id);
                        saveState(); render();
                    }), Ui.lp(-2, -2));
                    content.addView(row);
                    content.addView(Ui.spacer(this, 6));
                }
            } finally { c.close(); }
        } catch (Exception ignored) {}
    }

    private void pickAudio() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/*");
        startActivityForResult(intent, 1001);
    }

    private void pickLyrics(Entry track) {
        if (track == null || !"local".equals(track.provider) || importingLyrics || lyricImportTarget != null) return;
        lyricImportTarget = Entry.fromJson(track.toJson());
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE); intent.setType("*/*");
        // Document providers disagree about .lrc MIME types; validate the copied contents,
        // rather than hiding valid application/x-lrc or vendor-specific documents.
        try { startActivityForResult(intent, 1002); }
        catch (android.content.ActivityNotFoundException e) { lyricImportTarget = null; setStatus("没有可用的文件选择器"); }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1002) {
            final Entry target = lyricImportTarget; lyricImportTarget = null;
            if (target == null || resultCode != RESULT_OK || data == null || data.getData() == null) return;
            final Uri uri = data.getData(); importingLyrics = true;
            pool.execute(() -> {
                boolean success = false;
                try (java.io.InputStream stream = getContentResolver().openInputStream(uri)) {
                    String text = LyricFiles.readLrc(stream);
                    lyricFiles.write(target.provider, target.owner, target.kind, target.id, text); success = true;
                } catch (Exception ignored) { }
                final boolean saved = success;
                main.post(() -> {
                    importingLyrics = false;
                    if (isFinishing() || isDestroyed()) return;
                    setStatus(saved ? "已关联本地 LRC 歌词" : "歌词关联失败：请使用有效的 UTF-8 LRC，文件不超过512 KiB");
                    if (saved && sameLyricTrack(target, currentTrack())) fetchLyrics(currentTrack());
                });
            });
            return;
        }
        if (requestCode == 1001 && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData(); getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            String name = "本地音频";
            try (android.database.Cursor c = getContentResolver().query(uri, null, null, null, null)) {
                if (c != null && c.moveToFirst()) {
                    int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (idx >= 0) name = c.getString(idx);
                }
            } catch (Exception ignored) {}
            Entry e = new Entry("local", "device", "songs", uri.toString(), name, "本地文件");
            e.playable = true; e.localPath = uri.toString(); e.subtitle = "本地文件";
            localTracks.put(e.id, e); saveState(); render(); setStatus("已导入 " + name);
        }
    }

    private void renderHistory() {
        LinearLayout head = Ui.row(this);
        head.addView(iconButton("chevron-left", getString(R.string.core_return_results), true, v -> goBack()), Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40)));
        head.addView(Ui.title(this, "听歌足迹", 21), Ui.weight());
        head.addView(Ui.ghost(this, "清空记录", v -> clearHistory()));
        content.addView(head);
        content.addView(Ui.spacer(this, 8));
        LinearLayout modeRow = Ui.row(this);
        modeRow.addView(Ui.button(this, "最近播放", !historyStats, v -> { historyStats = false; render(); }), Ui.weight());
        modeRow.addView(Ui.button(this, "听歌统计", historyStats, v -> { historyStats = true; render(); }), Ui.weight());
        content.addView(modeRow);
        content.addView(Ui.spacer(this, 8));
        if (historyStats) {
            renderHistoryStats();
            return;
        }
        content.addView(Ui.label(this, "最近播放"));
        if (history.isEmpty()) content.addView(Ui.muted(this, "完整听上几秒，这里就会出现你的听歌记录。", 14));
        for (int i = 0; i < history.size(); i++) content.addView(songRow(history.get(i), i, true));
    }

    private boolean historyStats = false;

    private void renderHistoryStats() {
        long totalPlays = 0;
        long totalMillis = 0;
        Map<String, Long> artists = new HashMap<>();
        long[] slots = new long[4];
        for (Entry e : history) {
            ListeningLedger.Record record = listening.get(e.identity());
            if (record == null) continue;
            totalPlays += record.plays;
            totalMillis += record.millis;
            for (int i = 0; i < 4; i++) slots[i] += record.slots[i];
            if (record.plays > 0 && e.artistNames != null) for (String name : new HashSet<>(java.util.Arrays.asList(e.artistNames.split("\\s*/\\s*")))) {
                if (!name.isEmpty()) artists.put(name, (artists.containsKey(name) ? artists.get(name) : 0L) + record.plays);
            }
        }
        LinearLayout tiles = Ui.row(this);
        LinearLayout a = Ui.card(this, 18); a.addView(Ui.muted(this, "播放次数", 12)); a.addView(Ui.title(this, String.valueOf(totalPlays), 26));
        LinearLayout b = Ui.card(this, 18); b.addView(Ui.muted(this, "听歌分钟", 12)); b.addView(Ui.title(this, String.format(Locale.US, "%.1f", totalMillis / 60000d), 26));
        tiles.addView(a, Ui.weight()); tiles.addView(b, Ui.weight());
        content.addView(tiles);
        content.addView(Ui.spacer(this, 10));
        content.addView(Ui.label(this, "听过的歌曲 · " + history.size()));
        content.addView(Ui.muted(this, "实际播放即留记录。听满 5 秒计一次，短于 10 秒的歌曲听满一半计一次。拖动进度、暂停和缓冲不计入听歌时长；同一条目归属保留最近 1,000 首。", 12));
        content.addView(Ui.spacer(this, 10));
        content.addView(Ui.title(this, "收听时段", 17));
        String[] slotNames = {"凌晨 00–06", "上午 06–12", "下午 12–18", "夜晚 18–24"};
        for (int i = 0; i < slots.length; i++) {
            LinearLayout row = Ui.row(this);
            row.addView(Ui.muted(this, slotNames[i], 13), Ui.weight());
            row.addView(Ui.text(this, slots[i] + " 次", 13, colors.ink, false));
            content.addView(row);
        }
        content.addView(Ui.spacer(this, 10));
        content.addView(Ui.title(this, "常听歌手", 17));
        List<Map.Entry<String, Long>> sorted = new ArrayList<>(artists.entrySet());
        Collections.sort(sorted, (x, y) -> Long.compare(y.getValue(), x.getValue()));
        for (int i = 0; i < Math.min(8, sorted.size()); i++) {
            LinearLayout row = Ui.row(this);
            row.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
            row.addView(Ui.text(this, sorted.get(i).getKey(), 14, colors.ink, false), Ui.weight());
            row.addView(Ui.muted(this, sorted.get(i).getValue() + " 次", 13));
            content.addView(row);
        }
    }

    private void clearHistory() {
        new AlertDialog.Builder(this).setMessage("清除本机保存的全部播放历史和统计？此操作无法撤销。")
            .setPositiveButton("确认删除", (d, w) -> {
                listening.clear(); history.clear(); suppressedListeningTicket = playbackGeneration; saveState(); render();
            })
            .setNegativeButton("取消", null).show();
    }

    private void renderSettings() {
        settingsGroup(R.string.core_group_music, new String[][]{{"services", "users"}, {"play", "play"}, {"sound", "sliders-horizontal"}, {"sleep", "timer"}});
        settingsGroup(R.string.core_group_preferences, new String[][]{{"theme", "palette"}, {"lyrics", "mic"}, {"visual", "activity"}, {"night", "moon"}});
        settingsGroup(R.string.core_group_device, new String[][]{{"windows", "monitor"}, {"sync", "cloud"}});
        settingsGroup(R.string.core_group_data, new String[][]{{"storage", "hard-drive"}, {"backup", "archive"}, {"privacy", "shield"}});
        settingsGroup(R.string.core_group_more, new String[][]{{"about", "info"}});
    }

    private void settingsGroup(int heading, String[][] options) {
        if (content.getChildCount() > 0) content.addView(Ui.spacer(this, 24));
        TextView label = Ui.text(this, getString(heading), 14, colors.muted, false);
        label.setPadding(Ui.dp(this, 6), 0, 0, Ui.dp(this, 10));
        content.addView(label);
        LinearLayout group = Ui.column(this);
        group.setBackground(Ui.round(colors.surface, 20, this)); group.setClipToOutline(true);
        for (int i = 0; i < options.length; i++) {
            String key = options[i][0]; boolean selected = presentation.settingsWide && key.equals(activeSettingsKey());
            LinearLayout row = Ui.row(this);
            row.setMinimumHeight(Ui.dp(this, 56));
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
            row.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(Palette.withAlpha(colors.accent, 41)),
                new android.graphics.drawable.ColorDrawable(selected ? Palette.withAlpha(colors.accent, 23) : Color.TRANSPARENT), null));
            int tone = settingsTone(key);
            FrameLayout media = new FrameLayout(this);
            media.setBackground(Ui.outline(Palette.withAlpha(tone, colors.dark ? 0x26 : 0x1A),
                Palette.withAlpha(tone, colors.dark ? 0x40 : 0x33), 8, this));
            media.addView(new CoreIconView(this, options[i][1], tone, 16),
                new FrameLayout.LayoutParams(Ui.dp(this, 16), Ui.dp(this, 16), Gravity.CENTER));
            LinearLayout.LayoutParams mediaParams = Ui.lp(Ui.dp(this, 32), Ui.dp(this, 32));
            mediaParams.rightMargin = Ui.dp(this, 12); row.addView(media, mediaParams);
            LinearLayout texts = Ui.column(this);
            texts.addView(Ui.text(this, settingsTitle(key), 16, colors.ink, false));
            if ("services".equals(key)) texts.addView(Ui.muted(this, getString(R.string.core_settings_source_detail), 13));
            row.addView(texts, Ui.weight());
            row.addView(new CoreIconView(this, "chevron-right", selected ? colors.accent : colors.muted, 17),
                Ui.lp(Ui.dp(this, 17), Ui.dp(this, 17)));
            row.setFocusable(true); row.setSelected(selected);
            row.setContentDescription(settingsTitle(key) + ("services".equals(key) ? "，" + getString(R.string.core_settings_source_detail) : ""));
            row.setOnClickListener(v -> openSettingsDetail(key)); group.addView(row, Ui.lp(-1, -2));
            if (i < options.length - 1) {
                View line = new View(this); line.setBackgroundColor(Palette.withAlpha(colors.muted, 28));
                LinearLayout.LayoutParams lineParams = Ui.lp(-1, Ui.dp(this, 1)); lineParams.leftMargin = Ui.dp(this, 62);
                group.addView(line, lineParams);
            }
        }
        content.addView(group, Ui.lp(-1, -2));
    }

    private int settingsTone(String key) {
        switch (key) {
            case "services": case "night": case "privacy": return colors.accent;
            case "play": case "theme": return colors.chart2;
            case "sound": case "lyrics": case "windows": return colors.chart4;
            case "sleep": case "visual": case "sync": case "storage": return colors.chart1;
            case "backup": case "about": return colors.chart3;
            default: return colors.accent;
        }
    }

    private View settingsRow(String title, String note, View.OnClickListener click) {
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 8), Ui.dp(this, 11), Ui.dp(this, 8), Ui.dp(this, 11));
        LinearLayout col = Ui.column(this);
        col.addView(Ui.title(this, title, 16));
        col.addView(Ui.muted(this, note, 12));
        row.addView(col, Ui.weight());
        row.addView(Ui.text(this, "›", 22, colors.muted, false));
        row.setOnClickListener(click);
        return row;
    }

    private void toggleSetting(String key) {
        if ("play".equals(key)) {
            showInfo("播放偏好", "推荐自动续播、暂停/播放时淡入淡出、与其他应用同时播放、中断后继续播放。\n\n当前：顺序播放、自动下一首。");
        } else if ("sound".equals(key)) {
            soundDialog();
        }
    }

    private void soundDialog() {
        String[] labels = {"标准", "较高", "极高", "无损", "Hi-Res"};
        String[] values = {"standard", "higher", "exhigh", "lossless", "hires"};
        int selected = 2;
        for (int i = 0; i < values.length; i++) if (values[i].equals(level)) selected = i;
        new AlertDialog.Builder(this).setTitle("播放音质").setSingleChoiceItems(labels, selected, (d, which) -> {
            level = values[which]; saveState(); setStatus("播放音质：" + labels[which]); d.dismiss();
        }).setNegativeButton("关闭", null).show();
    }

    private void themeDialog() {
        final String[] modes = {"跟随系统", "浅色", "深色"};
        final String[] accents = {"海蓝", "藤紫", "玫瑰", "松绿", "橙色", "红色", "黄色", "单色"};
        final String[] accentVals = {"blue", "violet", "rose", "green", "orange", "red", "yellow", "none"};
        new AlertDialog.Builder(this).setTitle("主题与播放器")
            .setItems(new String[]{"外观模式", "主题色", "跟随封面取色"}, (d, which) -> {
                if (which == 0) {
                    int idx = mode.equals("light") ? 1 : mode.equals("dark") ? 2 : 0;
                    new AlertDialog.Builder(this).setTitle("外观").setSingleChoiceItems(modes, idx, (dd, w) -> {
                        mode = w == 1 ? "light" : w == 2 ? "dark" : "system";
                        colors = new Palette(AppearanceRules.dark(mode, isNight()), accent); Ui.colors = colors;
                        persistTheme(); render(); dd.dismiss();
                    }).show();
                } else if (which == 1) {
                    int idx = 0; for (int i = 0; i < accentVals.length; i++) if (accentVals[i].equals(accent)) idx = i;
                    new AlertDialog.Builder(this).setTitle("主题色").setSingleChoiceItems(accents, idx, (dd, w) -> {
                        accent = accentVals[w]; colors = new Palette(AppearanceRules.dark(mode, isNight()), accent); Ui.colors = colors;
                        persistTheme(); render(); dd.dismiss();
                    }).show();
                } else {
                    matchCover = !matchCover; persistTheme(); render();
                }
            }).show();
    }

    private void lyricDialog() {
        new AlertDialog.Builder(this).setTitle("歌词与律动")
            .setItems(new String[]{"歌词原文", "歌词翻译", "歌词音译", "歌词居中", "减弱歌词动效"}, (d, which) -> {
                showInfo("歌词与律动", "歌词支持逐行时间轴、翻译与音译。当前：自动跟随播放位置。");
            }).show();
    }

    private void sleepDialog() {
        EditText input = new EditText(this); input.setHint("分钟"); input.setInputType(InputType.TYPE_CLASS_NUMBER);
        new AlertDialog.Builder(this).setTitle("定时关闭").setMessage("停止播放前保留当前进度").setView(input)
            .setPositiveButton("开始计时", (d, w) -> {
                try {
                    int minutes = Integer.parseInt(input.getText().toString().trim());
                    main.postDelayed(() -> { pausePlayback(); setStatus("定时关闭：已暂停播放"); }, minutes * 60000L);
                    setStatus("定时关闭将在 " + minutes + " 分钟后暂停");
                } catch (Exception e) { setStatus("请输入分钟数"); }
            }).setNegativeButton("取消", null).show();
    }

    private void backupDialog() {
        flushListening();
        JSONObject backup = new JSONObject();
        try {
            JSONArray lists = new JSONArray();
            for (Entry p : playlists) {
                JSONObject list = p.toJson();
                list.put("tracks", new JSONArray(prefs.getString("list_" + p.id, "[]")));
                lists.put(list);
            }
            backup.put("version", 1); backup.put("lists", lists);
            backup.put("hearts", new JSONArray(hearts)); backup.put("history", Entry.toArray(history));
            backup.put("listening", listeningJson());
        } catch (Exception ignored) {}
        new AlertDialog.Builder(this).setTitle("导出本机数据（恢复功能待迁移）")
            .setMessage("导出为明文 JSON，包含本机歌单、红心缓存和收听历史；不包含纯本地曲目、音频文件及登录凭证。")
            .setPositiveButton("导出备份", (d, w) -> {
                try {
                    java.io.File f = new java.io.File(getExternalFilesDir(null), "edgemusic-backup.json");
                    java.io.FileOutputStream out = new java.io.FileOutputStream(f);
                    out.write(backup.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8)); out.close();
                    setStatus("备份已保存：" + f.getAbsolutePath());
                } catch (Exception e) { setStatus("备份失败：" + e.getMessage()); }
            }).setNegativeButton("关闭", null).show();
    }

    private void renderServices() {
        LinearLayout omsp = Ui.card(this, 20);
        omsp.addView(Ui.title(this, "扫码登录 · OMSP", 18));
        omsp.addView(Ui.muted(this, "以下为第三方服务，会处理本次扫码授权。仅选择你信任的服务。", 13));
        if (!omspToken.isEmpty()) {
            omsp.addView(Ui.label(this, "当前连接 · " + sourceName(omspEndpoint)));
            omsp.addView(Ui.muted(this, getString(R.string.core_source_replace_note), 13));
        }
        for (String url : new String[]{QrAttempt.BALANCED, QrAttempt.RAIN, QrAttempt.QQ, QrAttempt.WECHAT}) {
            omsp.addView(Ui.spacer(this, 10));
            omsp.addView(Ui.button(this, sourceName(url), QrAttempt.BALANCED.equals(url), v ->
                beginLogin(url, null)), Ui.lp(-1, -2));
            TextView host = Ui.muted(this, url.substring(8), 12); host.setGravity(Gravity.CENTER); omsp.addView(host);
        }
        if (!omspToken.isEmpty()) omsp.addView(Ui.button(this, "退出当前 OMSP 账号", false, v -> forgetService(false)));
        content.addView(omsp);
        content.addView(Ui.spacer(this, 12));
        LinearLayout net = Ui.card(this, 20);
        net.addView(Ui.title(this, "网易云音乐 · 直连", 18));
        net.addView(Ui.muted(this, cookie.isEmpty() ? "直连与上方第三方服务的账号独立。" : "已保存直连账号 · UID " + neteaseUid, 13));
        net.addView(Ui.button(this, "直连扫码登录", false, v -> beginLogin("", null)));
        if (!cookie.isEmpty()) net.addView(Ui.button(this, "退出直连账号", false, v -> forgetService(true)));
        content.addView(net);
        content.addView(Ui.spacer(this, 12));
        LinearLayout custom = Ui.card(this, 20);
        custom.addView(Ui.title(this, "自定义 OMSP 服务", 18));
        custom.addView(Ui.muted(this, getString(R.string.core_omsp_note), 13));
        EditText address = new EditText(this); address.setHint(R.string.core_omsp_address);
        address.setTextColor(colors.ink); address.setHintTextColor(colors.muted); address.setSingleLine(true);
        custom.addView(address);
        EditText token = new EditText(this); token.setHint(R.string.core_omsp_token);
        token.setTextColor(colors.ink); token.setHintTextColor(colors.muted);
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        token.setSaveEnabled(false); custom.addView(token);
        custom.addView(Ui.button(this, "扫码或验证新 Token", false, v -> {
            String endpoint = address.getText().toString().trim();
            if (!OmspClient.validEndpoint(endpoint)) { setStatus(getString(R.string.core_omsp_address_error)); return; }
            String value = token.getText().toString().trim(); token.setText("");
            beginLogin(endpoint, value.isEmpty() ? null : value);
        }));
        content.addView(custom);
    }

    private String sourceName(String endpoint) {
        if (endpoint.isEmpty()) return "网易云音乐 · 直连";
        if (QrAttempt.BALANCED.equals(endpoint)) return "网易云音乐 · 负载均衡";
        if (QrAttempt.RAIN.equals(endpoint)) return "网易云音乐 · 雨云";
        if (QrAttempt.QQ.equals(endpoint)) return "QQ 音乐 · QQ 登录";
        if (QrAttempt.WECHAT.equals(endpoint)) return "QQ 音乐 · 微信登录";
        return "自定义 OMSP";
    }

    private void beginLogin(String endpoint, String manual) {
        if (loginSheet != null) loginSheet.dismiss();
        loginSheet = new QrLoginSheet(this, pool, endpoint, sourceName(endpoint), this::saveConnection);
        loginSheet.show(manual);
    }

    private void forgetService(boolean direct) {
        new AlertDialog.Builder(this).setMessage(R.string.core_account_forget)
            .setNegativeButton(R.string.core_account_cancel, null)
            .setPositiveButton(R.string.core_account_signout, (d, w) -> {
                if (!saveConnection(direct ? "" : omspEndpoint, "", "0")) setStatus("未能移除连接");
            }).show();
    }

    // Only the verified endpoint/credential pair is published. Draft endpoints never mutate a live session.
    private boolean saveConnection(String endpoint, String credential, String id) {
        boolean direct = endpoint.isEmpty();
        String address = credential.isEmpty() ? "" : endpoint;
        String scope = java.util.UUID.randomUUID().toString();
        String provider = direct ? "netease" : "omsp";
        String previousScope = direct ? directScope : serviceScope;
        SharedPreferences.Editor edit = prefs.edit();
        edit.putString(direct ? "directScope" : "serviceScope", scope);
        if (direct) edit.putString("cookie", credential).putString("neteaseUid", id);
        else edit.putString("omspEndpoint", address).putString("omspToken", credential).putString("omspUid", credential.isEmpty() ? "" : id);
        if (!edit.commit()) {
            // Android may already have changed the in-memory preference map on failed disk writes.
            prefs.edit().putString("cookie", cookie).putString("neteaseUid", neteaseUid)
                .putString("directScope", directScope).putString("serviceScope", serviceScope)
                .putString("omspEndpoint", omspEndpoint).putString("omspToken", omspToken).putString("omspUid", omspUid).apply();
            return false;
        }
        boolean staleQueue = SessionScope.invalidatesQueue(provider, previousScope, queue);
        boolean changedPlayer = !staleQueue && currentTrack() != null && provider.equals(currentTrack().provider);
        if (changedPlayer) {
            releasePlayer(); PlaybackService.stop(this);
            artRevision++; artFrames = null; bitrate = 0; currentDuration = 0;
            lyricLines.clear(); lyricActive = -1; currentLyricText = ""; lyricRevision++;
            NowPlayingWidget.trackChanged();
            NowPlayingWidget.update(this, "", "", "", null, false, false, false);
            if (mediaSession != null) mediaSession.setMetadata(null);
        }
        if (direct) { cookie = credential; neteaseUid = id; directScope = scope; }
        else { omspEndpoint = address; omspToken = credential; omspUid = credential.isEmpty() ? "" : id; serviceScope = scope; }
        if (changedPlayer && availableSource(currentTrack())) selectArtwork(currentTrack());
        feedGeneration++; searchGeneration++; detailGeneration++;
        discoveryRequested = false; discoveryLoading = false; searching = false; loading = false;
        discoveryDaily.clear(); discoveryMix.clear(); discoverySongs.clear(); discoveryPicks.clear(); discoveryCharts.clear();
        currentList.clear(); detailFrames.clear();
        List<Entry> staleHistory = SessionScope.retainForScope(history, provider, scope);
        List<Entry> stalePlaylists = SessionScope.retainForScope(playlists, provider, scope);
        for (Entry stale : staleHistory) listening.remove(stale.identity());
        if (!staleHistory.isEmpty() || !stalePlaylists.isEmpty()) saveState();
        if (staleQueue) {
            clearQueue();
            navigate("home");
        }
        setStatus(credential.isEmpty() ? "已移除本机登录凭证" : getString(R.string.core_account_connected));
        render(); return true;
    }

    private void clearScreenKeepOn() {
        getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void renderLyrics() {
        String key = (currentTrack() == null ? "" : currentTrack().identity()) + ":" + lyricRevision;
        boolean preserve = key.equals(renderedLyricKey) && lyricsPane != null;
        boolean browsing = preserve && lyricsPane.browsing();
        int first = preserve ? lyricsPane.firstIndex() : -1;
        int offset = preserve ? lyricsPane.firstOffset() : 0;
        if (lyricsPane != null) lyricsPane.release();
        lyricsPane = new LyricsPane(this, colors, lyricLines, currentTrack(), lyricStyle(), !presentation.sidePlayer, new LyricsPane.Actions() {
            @Override public void close() { closeLyrics(); }
            @Override public void options() { showLyricOptions(); }
            @Override public void stage() { openStage(); }
            @Override public void queue() { toggleQueue(); }
            @Override public void step(int delta) { playRelative(delta); }
            @Override public void toggle() { togglePlayback(); }
            @Override public void seek(long position) { seekTo(position); }
            @Override public void retry() { Entry track = currentTrack(); if (track != null) fetchLyrics(track); }
        });
        renderedLyricKey = key;
        lyricsPane.setRhythmGateListener(this::syncRhythmVisualizer);
        lyricsPane.setRhythm(rhythm);
        lyricsHost.removeAllViews(); lyricsHost.addView(lyricsPane, new FrameLayout.LayoutParams(-1, -1));
        lyricsPane.setBrowsing(browsing);
        if (first >= 0) lyricsPane.restore(first, offset);
        updateLyricsPane();
    }

    private LyricsPane.Style lyricStyle() {
        LyricsPane.Style style = new LyricsPane.Style();
        style.size = lyricSize; style.gap = lyricGap; style.secondary = Integer.parseInt(lyricSecondary);
        style.centered = lyricCentered; style.still = lyricStill; style.sweep = lyricSweep;
        style.reduceMotion = reduceMotion; style.mass = lyricMass;
        style.stiffness = lyricStiffness; style.damping = lyricDamping;
        return style;
    }

    private void applyLyricStyle(LyricsPane.Style style) {
        lyricSize = style.size; lyricGap = style.gap; lyricSecondary = String.valueOf(style.secondary);
        lyricCentered = style.centered; lyricStill = style.still; lyricSweep = style.sweep;
        lyricMass = style.mass; lyricStiffness = style.stiffness; lyricDamping = style.damping;
        saveState();
        if (presentation != null && "lyrics".equals(presentation.pane)) renderLyrics();
    }

    private void updateLyricsPane() {
        if (lyricsPane != null) {
            boolean playing = false;
            try { playing = media != null && playerReady && media.isPlaying(); } catch (IllegalStateException ignored) { }
            lyricsPane.setRhythm(rhythm);
            lyricsPane.updatePlaybackPhase(playbackPhase);
            lyricsPane.update(sampledPosition, currentDuration, playing, playerReady, canStep(-1), canStep(1),
                lyricState, sampledAt, foregroundVisible);
        }
        syncRhythmVisualizer();
        scheduleLyricTicker();
    }

    /** High-rate lyrics clock; the general progress ticker remains at 250ms for lightweight UI. */
    private void scheduleLyricTicker() {
        if (lyricTickerPosted || lyricsPane == null || !foregroundVisible || media == null || !playerReady
                || seeking || lyricsPane.previewing() || !"playing".equals(playbackPhase)) return;
        lyricTickerPosted = true;
        main.postDelayed(lyricTicker, LYRIC_TICK_MS);
    }

    private void stopLyricTicker() {
        main.removeCallbacks(lyricTicker);
        lyricTickerPosted = false;
    }

    private boolean hasRecordAudioPermission() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M
            || checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    /** The rhythm switch only asks for the runtime permission when the user turns it on. */
    private void toggleRhythm() {
        if (rhythm) {
            rhythm = false; rhythmPermissionNotice = false; persistTheme();
            if (lyricsPane != null) lyricsPane.setRhythm(false);
            stopRhythmVisualizer();
            render();
            return;
        }
        if (RhythmPermission.requestOnToggle(rhythm, hasRecordAudioPermission())) {
            rhythmPermissionNotice = true;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_RECORD_AUDIO);
            return;
        }
        if (!RhythmPermission.effective(true, hasRecordAudioPermission())) {
            setStatus(RhythmPermission.deniedMessage());
            return;
        }
        rhythm = true; rhythmPermissionNotice = false; persistTheme();
        if (lyricsPane != null) lyricsPane.setRhythm(true);
        render();
        updateLyricsPane();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_RECORD_AUDIO) return;
        boolean granted = grantResults != null && grantResults.length > 0
            && grantResults[0] == PackageManager.PERMISSION_GRANTED && hasRecordAudioPermission();
        if (RhythmPermission.enableAfterResult(granted)) {
            rhythm = true; rhythmPermissionNotice = false; persistTheme();
            setStatus("律动歌词已开启");
            if (lyricsPane != null) lyricsPane.setRhythm(true);
            render();
            updateLyricsPane();
        } else {
            rhythm = false; rhythmPermissionNotice = false; persistTheme();
            setStatus(RhythmPermission.deniedMessage());
            if (lyricsPane != null) lyricsPane.setRhythm(false);
            stopRhythmVisualizer();
            render();
        }
    }

    private void refreshRhythmPermission() {
        boolean granted = hasRecordAudioPermission();
        if (rhythm && !granted) {
            rhythm = false; persistTheme();
            if (lyricsPane != null) lyricsPane.setRhythm(false);
            stopRhythmVisualizer();
            setStatus(RhythmPermission.deniedMessage());
        }
        if (rhythmPermissionNotice) {
            if (!granted) setStatus(RhythmPermission.deniedMessage());
            rhythmPermissionNotice = false;
        }
    }

    /** Starts/stops the real audio source exactly with the Core LyricsPanel gate. */
    private void syncRhythmVisualizer() {
        if (lyricsPane == null || !lyricsPane.rhythmActive()) {
            stopRhythmVisualizer();
            return;
        }
        if (!hasRecordAudioPermission()) {
            disableRhythm(RhythmPermission.deniedMessage());
            return;
        }
        MediaPlayer player = media;
        int session = 0;
        if (player != null && playerReady) {
            try { session = player.getAudioSessionId(); } catch (Exception ignored) { }
        }
        if (session <= 0) {
            stopRhythmVisualizer();
            return;
        }
        if (rhythmVisualizer != null && rhythmVisualizerSession == session && rhythmVisualizer.isRunning()) return;
        stopRhythmVisualizer();
        final VisualizerRhythm[] holder = new VisualizerRhythm[1];
        VisualizerRhythm candidate = new VisualizerRhythm(session, (bass, mids, treble) -> {
            if (rhythmVisualizer != holder[0] || lyricsPane == null) return;
            lyricsPane.setBands(bass, mids, treble);
        });
        holder[0] = candidate;
        rhythmVisualizer = candidate;
        rhythmVisualizerSession = session;
        if (!candidate.start()) {
            stopRhythmVisualizer();
            disableRhythm(RhythmPermission.unsupportedMessage());
        }
    }

    private void stopRhythmVisualizer() {
        VisualizerRhythm active = rhythmVisualizer;
        rhythmVisualizer = null;
        rhythmVisualizerSession = 0;
        if (active == null) return;
        active.release();
        if (lyricsPane != null) lyricsPane.setBands(0, 0, 0);
    }

    /** Device/Visualizer failure or a revoked permission turns the switch off; no fake bands. */
    private void disableRhythm(String message) {
        boolean changed = rhythm;
        rhythm = false; rhythmPermissionNotice = false;
        stopRhythmVisualizer();
        if (lyricsPane != null) lyricsPane.setRhythm(false);
        if (changed) persistTheme();
        setStatus(message);
        if (changed) main.post(() -> { if (!isFinishing()) render(); });
    }

    private boolean canStep(int delta) {
        if (currentTrack() == null) return false;
        int target = playbackOrder.target(playMode, queue.size(), currentIndex, delta);
        return target >= 0 && target != currentIndex;
    }

    private void showLyricOptions() {
        final android.app.Dialog dialog = new android.app.Dialog(this);
        LinearLayout sheet = Ui.column(this);
        int padding = Ui.dp(this, 18); sheet.setPadding(padding, padding, padding, padding);
        sheet.setBackground(Ui.round(colors.surface, 24, this));
        LinearLayout head = Ui.row(this);
        head.addView(Ui.title(this, getString(R.string.core_settings_lyrics), 18), Ui.weight());
        head.addView(Ui.ghost(this, "×", v -> dialog.dismiss())); sheet.addView(head);
        ScrollView options = paneScroll();
        options.addView(new LyricOptionsView(this, lyricStyle(), this::applyLyricStyle));
        sheet.addView(options, new LinearLayout.LayoutParams(-1, 0, 1));
        dialog.setContentView(sheet);
        dialog.show();
        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            int height = (int) ((windowLayer.getHeight() > 0 ? windowLayer.getHeight() : getResources().getDisplayMetrics().heightPixels) * .52);
            window.setLayout(-1, Math.max(Ui.dp(this, 180), height));
        }
    }

    private void renderQueue() {
        int index = queuePane == null ? -1 : queuePane.firstIndex();
        int offset = queuePane == null ? 0 : queuePane.firstOffset();
        queuePane = new QueuePane(this, colors, queue, currentIndex, lyricStill, new QueuePane.Actions() {
            @Override public void close() { toggleQueue(); }
            @Override public void jump(Entry entry, int at) {
                if (at >= 0 && at < queue.size() && queue.get(at).identity().equals(entry.identity())) playAt(at);
            }
            @Override public void inspect(Entry entry) { songMenu(entry); }
        });
        queueHost.removeAllViews(); queueHost.addView(queuePane, new FrameLayout.LayoutParams(-1, -1));
        if (index >= 0) queuePane.restore(index, offset);
    }

    private final PlayerArtwork.Actions artworkActions = new PlayerArtwork.Actions() {
        @Override public void step(int delta) { playRelative(delta); }
        @Override public void lyrics() { openLyrics(); }
        @Override public void inspect() { if (currentTrack() != null) songMenu(currentTrack()); }
        @Override public void swipe(double x, double y) {
            String action = LayoutRules.coverAction(x, y, presentation.musicWide, presentation.playerExpanded);
            if ("next".equals(action)) playRelative(1);
            else if ("previous".equals(action)) playRelative(-1);
            else if (!queueOpen && !"lyrics".equals(currentScreen)) {
                if ("collapse".equals(action)) collapsePlayer();
                else if ("expand".equals(action)) openPlayer();
            }
        }
    };

    private String modeText() {
        return getString("loop".equals(playMode) ? R.string.core_mode_loop : "single".equals(playMode) ? R.string.core_mode_single :
            "shuffle".equals(playMode) ? R.string.core_mode_shuffle : R.string.core_mode_sequence);
    }

    private void feedback(View v) {
        if (haptic) v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
    }

    private View transportButton(boolean canPause, int size) {
        FrameLayout button = new FrameLayout(this);
        button.setContentDescription(getString(canPause ? R.string.core_pause_music : R.string.core_play_music));
        button.setFocusable(true);
        button.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x36ffffff),
            Ui.round(colors.accent, size > 40 ? 17 : 8, this), null));
        int fg = colors.primaryForeground;
        int icon = Ui.dp(this, size > 40 ? 24 : 16);
        PlayerMotion.press(button, true, still());
        if ("loading".equals(playbackPhase) && !reduceMotion) {
            android.widget.ProgressBar loading = new android.widget.ProgressBar(this);
            loading.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(fg));
            button.addView(loading, new FrameLayout.LayoutParams(icon, icon, Gravity.CENTER));
        } else button.addView(new CoreIconView(this, canPause ? "pause" : "play", fg, 24), new FrameLayout.LayoutParams(icon, icon, Gravity.CENTER));
        button.setOnClickListener(v -> { if (stagePane != null) stagePane.wake(); togglePlayback(); });
        return button;
    }

    private View favoriteButton(Entry track) {
        boolean liked = hearts.contains(track.identity()), pending = pendingHearts.contains(track.identity());
        FrameLayout heart = new FrameLayout(this);
        heart.setSelected(liked); heart.setFocusable(true);
        heart.setContentDescription(getString(pending ? R.string.core_heart_check : liked ? R.string.core_heart_yes : R.string.core_heart_no));
        heart.setBackground(Ui.round(liked ? Palette.withAlpha(colors.accent, 31) : Color.TRANSPARENT, 22, this));
        int side = Ui.dp(this, 21);
        boolean night = "clock".equals(currentScreen);
        CoreIconView glyph = new CoreIconView(this, liked ? "heart-filled" : "heart", liked ? (colors.dark || night ? 0xffff8296 : 0xffc72c52) : night ? 0xfff2ede4 : colors.ink, 21);
        float scale = pending ? .84f : liked ? 1.1f : 1;
        String key = track.identity() + (night ? ":clock" : ":player");
        float from = !still() && key.equals(heartKey) && heartGlyph != null ? heartGlyph.getScaleX() : scale;
        if (heartGlyph != null) heartGlyph.animate().cancel();
        heartKey = key; heartGlyph = glyph;
        glyph.setScaleX(from); glyph.setScaleY(from);
        if (from != scale) glyph.animate().scaleX(scale).scaleY(scale).setDuration(MotionRules.FAST).setInterpolator(PlayerMotion.EASE).start();
        heart.addView(glyph, new FrameLayout.LayoutParams(side, side, Gravity.CENTER));
        if (pending && !reduceMotion) {
            android.widget.ProgressBar spinner = new android.widget.ProgressBar(this);
            spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(colors.accent));
            heart.addView(spinner, new FrameLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34), Gravity.CENTER));
        }
        heart.setOnClickListener(v -> {
            if (stagePane != null) stagePane.wake();
            if (pending || !availableSource(track)) { toggleHeart(track); return; }
            feedback(v);
            toggleHeart(track, v);
        });
        return heart;
    }

    private void renderPlayerExpanded() {
        Entry track = currentTrack();
        int playerPadding = renderingSidePlayer ? 14 : 4;
        content.setPadding(Ui.dp(this, playerPadding), Ui.dp(this, playerPadding), Ui.dp(this, playerPadding), Ui.dp(this, playerPadding));
        content.setBackground(renderingSidePlayer ? Ui.round(PlayerVisuals.blend(colors.card, colors.accent, .10), 24, this) : null);
        if (renderingSidePlayer) {
            LinearLayout top = Ui.row(this);
            top.addView(Ui.muted(this, getString(R.string.core_now_playing), 15), Ui.weight());
            top.addView(iconButton("more-horizontal", getString(R.string.core_player_more), true,
                v -> playerMore(track)), Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36)));
            content.addView(top, 0);
        }
        boolean playing = "playing".equals(playbackPhase);
        Entry visual = track != null && availableSource(track) ? track : null;
        if (playerArtwork == null) playerArtwork = new PlayerArtwork(this, colors, visual, neighbor(-1), neighbor(1), neighbors,
            recordArtwork, artworkRadius, "paused".equals(playbackPhase), artworkActions);
        playerArtwork.bind(colors, visual, neighbor(-1), neighbor(1), neighbors, recordArtwork, artworkRadius,
            "paused".equals(playbackPhase), reduceMotion);
        if (artFrames != null && artFrames.source.equals(Ui.cover(visual))) playerArtwork.preview(artFrames.source, artFrames.preview);
        playerArtwork.setRunning(playing && !still());
        if (playerArtwork.getParent() == null) content.addView(playerArtwork, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout identity = Ui.row(this);
        LinearLayout song = Ui.column(this);
        TextView songTitle = Ui.title(this, track == null ? "" : track.title, 23); Ui.trim(songTitle, 1);
        songTitle.setIncludeFontPadding(false);
        song.addView(songTitle); song.addView(Ui.spacer(this, 5));
        nowSub = Ui.muted(this, track == null ? "从发现、搜索或歌单选择歌曲" : playbackHint.isEmpty() ? track.subtitle : playbackHint, 14);
        if (track != null && "failed".equals(playbackPhase)) nowSub.setText(track.subtitle);
        nowSub.setIncludeFontPadding(false); Ui.trim(nowSub, 1); song.addView(nowSub);
        playerArtwork.bindSwipe(song);
        LinearLayout.LayoutParams songWidth = Ui.weight(); songWidth.rightMargin = Ui.dp(this, 10);
        identity.addView(song, songWidth);
        if (bitrate > 0 && playerReady) {
            TextView badge = Ui.text(this, Math.round(bitrate / 1000f) + " kbps", 11, colors.accent, false);
            badge.setBackground(Ui.round(Palette.withAlpha(colors.accent, 23), 8, this));
            badge.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
            LinearLayout.LayoutParams pill = Ui.lp(-2, -2); pill.rightMargin = Ui.dp(this, 10); identity.addView(badge, pill);
        }
        if (track != null) identity.addView("local".equals(track.provider) ? iconButton("folder", getString(R.string.core_song_manage), true,
            v -> songMenu(track)) : favoriteButton(track), Ui.lp(Ui.dp(this, 44), Ui.dp(this, 44)));
        content.addView(identity);
        playerLyricLine = Ui.text(this, currentLyricText, 15, colors.accent, false);
        Ui.trim(playerLyricLine, 1);
        playerLyricLine.setGravity(Gravity.CENTER_VERTICAL);
        playerLyricLine.setVisibility("lyrics".equals(currentScreen) || currentLyricText.trim().isEmpty() ? View.INVISIBLE : View.VISIBLE);
        playerLyricLine.setOnClickListener(v -> openLyrics());
        content.addView(playerLyricLine, Ui.lp(-1, Ui.sp(this, 24)));
        LinearLayout timeline = Ui.row(this);
        if ("failed".equals(playbackPhase)) {
            timeline.setBackground(Ui.round(colors.accentSoft, 12, this));
            timeline.setPadding(Ui.dp(this, 10), 0, 0, 0);
            timeline.addView(Ui.text(this, playbackHint, 12, colors.ink, false), Ui.weight());
            timeline.addView(Ui.ghost(this, getString(R.string.core_account_retry), v -> resumePlayback()));
        } else {
            renderTimeline(timeline);
        }
        ((PlayerColumn)content).addTimeline(timeline, progress != null);
        renderPlayerControls(playing);
        syncProgressUi();
    }

    private void renderTimeline(LinearLayout timeline) {
        timeLabel = Ui.muted(this, "0:00", 11);
        durationLabel = Ui.muted(this, "0:00", 11);
        timeline.addView(timeLabel);
        progress = new PlaybackSlider(this, colors, still());
        progress.setMax((int)Math.max(1, Math.min(Integer.MAX_VALUE, currentDuration)));
        progress.setEnabled(playerReady && !playbackCompleted && currentDuration > 0);
        progress.setContentDescription(getString(R.string.core_now_playing));
        progress.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (fromUser && s == progress) {
                    timeLabel.setText(LyricParser.formatMillis(p));
                    if (lyricsPane != null) lyricsPane.preview(p);
                    if (!draggingProgress) seekTo(p);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) {
                draggingProgress = true;
                if (lyricsPane != null) lyricsPane.preview(s.getProgress());
            }
            @Override public void onStopTrackingTouch(SeekBar s) {
                if (s != progress) return;
                draggingProgress = false;
                if (PlaybackSlider.cancelled(s)) {
                    syncProgressUi();
                    if (lyricsPane != null) { lyricsPane.clearPreview(); scheduleLyricTicker(); }
                }
                else if (currentDuration > 0) seekTo(s.getProgress());
                if (artworkRenderPending) main.post(() -> { if (artworkRenderPending && !draggingProgress) render(); });
            }
        });
        LinearLayout.LayoutParams seekParams = new LinearLayout.LayoutParams(0, Ui.dp(this, PlaybackSlider.HEIGHT_DP), 1);
        seekParams.leftMargin = Ui.dp(this, 8); seekParams.rightMargin = Ui.dp(this, 8);
        timeline.addView(progress, seekParams); timeline.addView(durationLabel);
    }

    private void renderPlayerControls(boolean playing) {
        LinearLayout controls = Ui.row(this);
        controls.setGravity(Gravity.CENTER);
        TextView modeBtn = Ui.text(this, modeText(), 14, colors.foreground, false);
        modeBtn.setGravity(Gravity.CENTER); modeBtn.setOnClickListener(v -> { feedback(v); cycleMode(); });
        Ui.trim(modeBtn, 1); modeBtn.setMaxWidth(Ui.dp(this, 94));
        modeBtn.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        PlayerMotion.press(modeBtn, false, still());
        // Equal outer cells keep the play button exactly on the row center, even when the
        // mode label is longer than the queue icon.
        controls.addView(modeBtn, Ui.lp(Ui.dp(this, 72), Ui.dp(this, 32)));
        PlayerColumn.gap(controls);
        View previous = iconButton("skip-back", getString(R.string.core_prev_song), true, v -> playRelative(-1));
        previous.setEnabled(!"sequence".equals(playMode) || currentIndex > 0); previous.setAlpha(previous.isEnabled() ? 1 : 0.5f);
        controls.addView(previous, Ui.lp(Ui.dp(this, 32), Ui.dp(this, 32)));
        PlayerColumn.gap(controls);
        boolean canPause = playing || "loading".equals(playbackPhase);
        controls.addView(transportButton(canPause, 40), Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40)));
        PlayerColumn.gap(controls);
        View next = iconButton("skip-forward", getString(R.string.core_next_song), true, v -> playRelative(1));
        next.setEnabled(!"sequence".equals(playMode) || currentIndex + 1 < queue.size()); next.setAlpha(next.isEnabled() ? 1 : 0.5f);
        controls.addView(next, Ui.lp(Ui.dp(this, 32), Ui.dp(this, 32)));
        PlayerColumn.gap(controls);
        controls.addView(iconButton("list", getString(R.string.core_queue_title), true, v -> toggleQueue()), Ui.lp(Ui.dp(this, 72), Ui.dp(this, 32)));
        PlayerColumn.buttons(content, controls, 398, 40);
        LinearLayout actions = Ui.row(this);
        PlayerColumn.gap(actions);
        View mic = iconButton("mic", getString(R.string.core_lyrics), !"lyrics".equals(currentScreen), v -> openLyrics());
        actions.addView(mic, Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36)));
        PlayerColumn.gap(actions);
        LinearLayout stage = Ui.row(this); stage.setGravity(Gravity.CENTER); stage.setOnClickListener(v -> openStage());
        PlayerMotion.press(stage, false, still());
        stage.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        stage.addView(new CoreIconView(this, "activity", colors.foreground, 16), Ui.lp(Ui.dp(this, 16), Ui.dp(this, 16)));
        TextView caption = Ui.text(this, getString(R.string.core_stage_title), 14, colors.foreground, false);
        caption.setPadding(Ui.dp(this, 6), 0, 0, 0); Ui.trim(caption, 1); caption.setMaxWidth(Ui.dp(this, 112)); stage.addView(caption);
        actions.addView(stage, Ui.lp(-2, Ui.dp(this, 32)));
        PlayerColumn.gap(actions);
        actions.addView(iconButton("sliders-horizontal", getString(R.string.core_sound_title), true,
            v -> openSettingsDetail("sound")), Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36)));
        PlayerColumn.gap(actions);
        PlayerColumn.buttons(content, actions, 344, 36);
    }

    private Entry neighbor(int delta) {
        int next = playbackOrder.target(playMode, queue.size(), currentIndex, delta);
        return next >= 0 && next < queue.size() && next != currentIndex ? queue.get(next) : null;
    }

    private void syncProgressUi() {
        long position = pendingSeekMs;
        try { if (media != null && playerReady) position = media.getCurrentPosition(); } catch (Exception ignored) { }
        syncSlider(position);
        if (timeLabel != null && !draggingProgress) timeLabel.setText(LyricParser.formatMillis(position));
        if (durationLabel != null) durationLabel.setText(LyricParser.formatMillis(currentDuration));
    }

    private void syncSlider(long position) {
        if (progress == null || draggingProgress) return;
        progress.setMax((int)Math.max(1, Math.min(Integer.MAX_VALUE, currentDuration)));
        progress.setEnabled(playerReady && !playbackCompleted && currentDuration > 0);
        progress.setProgress((int)Math.max(0, Math.min(position, currentDuration)));
    }

    private void renderQueueBody() {
        content.addView(Ui.spacer(this, 8));
        for (int i = 0; i < queue.size(); i++) {
            final int idx = i; Entry e = queue.get(i);
            LinearLayout row = songRow(e, i);
            if (i == currentIndex) row.setBackground(Ui.round(colors.accentSoft, 16, this));
            row.setOnClickListener(v -> { queueOpen = false; playAt(idx); });
            content.addView(row);
        }
        if (queue.isEmpty()) content.addView(Ui.muted(this, "列表为空。", 14));
        content.addView(Ui.spacer(this, 10));
        content.addView(Ui.button(this, "清空队列", false, v -> clearQueue()));
    }

    private void playerOption(LinearLayout body, android.app.Dialog sheet, String icon, int title, Runnable action) {
        LinearLayout row = Ui.row(this);
        int pad = Ui.dp(this, 14); row.setPadding(pad, pad, pad, pad);
        row.addView(new CoreIconView(this, icon, colors.accent, 20), Ui.lp(Ui.dp(this, 20), Ui.dp(this, 20)));
        TextView name = Ui.text(this, getString(title), 16, colors.ink, false); name.setPadding(pad, 0, pad, 0);
        row.addView(name, Ui.weight());
        row.addView(new CoreIconView(this, "chevron-right", colors.muted, 16), Ui.lp(Ui.dp(this, 16), Ui.dp(this, 16)));
        row.setFocusable(true); row.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(colors.accentSoft), null, Ui.round(Color.WHITE, 14, this)));
        row.setOnClickListener(v -> { sheet.dismiss(); action.run(); });
        body.addView(row);
    }

    private void playerMore(Entry track) {
        if (track == null) return;
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout panel = Ui.column(this); panel.setBackground(Ui.round(colors.surface, 24, this));
        int pad = Ui.dp(this, 16); panel.setPadding(pad, pad, pad, pad);
        TextView title = Ui.title(this, getString(R.string.core_player_action), 19);
        title.setPadding(pad, 0, pad, pad); panel.addView(title);
        ScrollView options = new ScrollView(this);
        LinearLayout body = Ui.column(this); options.addView(body); panel.addView(options);
        playerOption(body, dialog, "list", R.string.core_song_manage, () -> songMenu(track));
        if (track.playable && !"local".equals(track.provider)) playerOption(body, dialog, "download", R.string.core_offline_download, () -> resolveAndDownload(track));
        playerOption(body, dialog, "moon", R.string.core_clock_open, this::openClock);
        playerOption(body, dialog, "timer", R.string.core_sleep_title, this::sleepDialog);
        playerOption(body, dialog, "palette", R.string.core_settings_theme, () -> openSettingsDetail("theme"));
        playerOption(body, dialog, "settings", R.string.core_settings, this::openSettings);
        dialog.setContentView(panel); dialog.setCanceledOnTouchOutside(true);
        android.view.Window w = dialog.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        w.setGravity(Gravity.BOTTOM); dialog.show();
        int width = Math.min(windowLayer.getWidth(), Ui.dp(this, 632));
        panel.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((int)(windowLayer.getHeight() * .66), View.MeasureSpec.AT_MOST));
        w.setLayout(width, panel.getMeasuredHeight());
        if (!reduceMotion) PlayerMotion.enter(body, 6, 1);
    }

    private void addToPlaylist(Entry track) {
        if (playlists.isEmpty()) { setStatus("还没有本机歌单"); return; }
        String[] names = new String[playlists.size()];
        for (int i = 0; i < names.length; i++) names[i] = playlists.get(i).title;
        new AlertDialog.Builder(this).setTitle("加入本机歌单").setItems(names, (d, w) -> {
            toggleLocalList(playlists.get(w), track);
        }).show();
    }

    private boolean localListContains(Entry list, Entry track) {
        try {
            JSONArray saved = new JSONArray(prefs.getString("list_" + list.id, "[]"));
            for (int i = 0; i < saved.length(); i++) {
                JSONObject row = saved.optJSONObject(i);
                if (row != null && row.optString("provider").equals(track.provider) && row.optString("id").equals(track.id)) return true;
            }
        } catch (Exception ignored) { }
        return false;
    }

    private void toggleLocalList(Entry list, Entry track) {
        try {
            JSONArray saved = new JSONArray(prefs.getString("list_" + list.id, "[]"));
            boolean exists = false;
            for (int i = 0; i < saved.length(); i++) {
                JSONObject row = saved.optJSONObject(i);
                if (row != null && row.optString("provider").equals(track.provider) && row.optString("id").equals(track.id)) { exists = true; break; }
            }
            if (!exists) { saved.put(track.toJson()); prefs.edit().putString("list_" + list.id, saved.toString()).apply(); setStatus("已加入 " + list.title); }
            else {
                for (int i = 0; i < saved.length(); i++) {
                    JSONObject row = saved.optJSONObject(i);
                    if (row != null && row.optString("provider").equals(track.provider) && row.optString("id").equals(track.id)) { saved.remove(i); break; }
                }
                prefs.edit().putString("list_" + list.id, saved.toString()).apply(); setStatus("已从 " + list.title + " 移除");
            }
            if (list.id.equals(currentPlaylistId) && "local-detail".equals(currentScreen)) {
                currentList.clear();
                try { currentList.addAll(Entry.fromArray(new JSONArray(prefs.getString("list_" + list.id, "[]")))); } catch (Exception ignored) {}
            }
            render();
        } catch (Exception e) { setStatus("保存歌单失败"); }
    }

    private void openPlayer() {
        openPlayer(false);
    }

    private void openPlayer(boolean showQueue) {
        if (showQueue) { if (!queueOpen) toggleQueue(); return; }
        rememberPlayerOrigin();
        expanded = true;
        currentScreen = playerOrigin; titleValue = playerOriginTitle; queueOpen = false; queueFromLyrics = false; render();
    }

    private void toggleQueue() {
        rememberPlayerOrigin();
        PanelState state = PanelState.toggleQueue("lyrics".equals(currentScreen), queueOpen, queueFromLyrics);
        queueOpen = state.queue; queueFromLyrics = state.queueFromLyrics;
        currentScreen = state.lyrics ? "lyrics" : playerOrigin;
        titleValue = state.lyrics ? getString(R.string.core_lyrics) : playerOriginTitle;
        render();
    }

    private void rememberPlayerOrigin() {
        if (!"player".equals(currentScreen) && !"lyrics".equals(currentScreen) &&
            !"queue".equals(currentScreen) && !"stage".equals(currentScreen) && !"clock".equals(currentScreen) &&
            !"settings".equals(currentScreen) && !"settings-detail".equals(currentScreen) && !"services".equals(currentScreen)) {
            playerOrigin = currentScreen; playerOriginTitle = titleValue;
        }
    }

    private void openPlaylist(Entry playlist) {
        openDetail(playlist);
    }

    private void playlistHeader(String title, Entry parent) {
        LinearLayout head = Ui.row(this);
        head.setBackground(Ui.round(PlayerVisuals.blend(colors.surface, colors.accent, colors.dark ? .18 : .10), 22, this));
        int pad = Ui.dp(this, 14); head.setPadding(Ui.dp(this, 4), pad, pad, pad);
        head.addView(iconButton("chevron-left", getString(R.string.core_return_results), true, v -> goBack()), Ui.lp(Ui.dp(this, 36), Ui.dp(this, 40)));
        String source = Ui.cover(parent);
        if (source.isEmpty() && !currentList.isEmpty()) {
            int n = PlayerVisuals.playlistIndex(parent == null ? "" : parent.cover, currentList.size());
            source = Ui.cover(currentList.get(n));
        }
        head.addView(Ui.art(this, source, 66, 16, 256));
        LinearLayout captions = Ui.column(this); captions.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        TextView t = Ui.title(this, title, 19); Ui.trim(t, 2); captions.addView(t); captions.addView(Ui.spacer(this, 7));
        captions.addView(Ui.muted(this, getString(R.string.core_list_total, currentList.size()), 13)); head.addView(captions, Ui.weight());
        View all = iconButton("play", getString(R.string.core_songs_all), false, v -> playList(currentList, 0));
        all.setEnabled(!currentList.isEmpty()); all.setAlpha(all.isEnabled() ? 1 : .4f);
        head.addView(all, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40)));
        content.addView(head);
    }

    private void renderLibraryDetail() {
        playlistHeader(titleValue.toString(), detailParent);
        content.addView(Ui.spacer(this, 8));
        if (loading) content.addView(Ui.muted(this, "正在加载…", 14));
        for (int i = 0; i < currentList.size(); i++) content.addView(searchResultRow(currentList.get(i), i));
        if (!loading && currentList.isEmpty()) content.addView(Ui.muted(this, "列表为空。", 14));
    }

    private LinearLayout songRow(Entry e, int index) {
        return songRow(e, index, false);
    }

    private LinearLayout searchResultRow(Entry e, int index) {
        if ("songs".equals(e.kind)) return songRow(e, index);
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7));
        row.setBackground(Ui.round(colors.surface, 16, this));
        row.addView(Ui.art(this, Ui.cover(e), 52, 14));
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 10), 0, 0, 0);
        TextView title = Ui.text(this, e.title, 15, colors.ink, true); Ui.trim(title, 1);
        col.addView(title);
        TextView sub = Ui.text(this, e.subtitle.isEmpty() ? kindLabel(e.kind) : e.subtitle, 12, colors.muted, false);
        Ui.trim(sub, 1); col.addView(sub);
        row.addView(col, Ui.weight());
        row.setOnClickListener(v -> openEntry(e));
        LinearLayout.LayoutParams lp = Ui.lp(-1, -2); lp.setMargins(0, Ui.dp(this, 3), 0, Ui.dp(this, 3)); row.setLayoutParams(lp);
        return row;
    }

    private String kindLabel(String kind) {
        if ("playlists".equals(kind)) return "歌单";
        if ("albums".equals(kind)) return "专辑";
        if ("artists".equals(kind)) return "歌手";
        return "歌曲";
    }

    private void openEntry(final Entry e) {
        if (!e.isSong()) { openDetail(e); return; }
        playList(currentList, Math.max(0, indexOfIdentity(currentList, e)));
    }

    private int indexOfIdentity(List<Entry> list, Entry target) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).identity().equals(target.identity())) return i;
        return 0;
    }

    private void openDetail(final Entry e) {
        if (!availableSource(e)) { setStatus("来源已更换，请从当前服务重新选择"); return; }
        detailFrames.add(new DetailFrame());
        detailParent = e;
        detailVisit = ++nextDetailVisit;
        searchGeneration++; searching = false;
        currentPlaylistId = e.id; returnScreen = currentScreen;
        loading = true; currentList.clear(); titleValue = e.title; currentDetailKind = e.kind;
        final int generation = ++detailGeneration;
        final NetEaseClient direct = "netease".equals(e.provider) ? new NetEaseClient(cookie, directScope) : null;
        final OmspClient service = "omsp".equals(e.provider) ? new OmspClient(omspEndpoint, omspToken, serviceScope) : null;
        currentScreen = "library-detail"; expanded = false; queueOpen = false; render();
        pool.execute(() -> {
            List<Entry> rows = new ArrayList<>();
            String error = "";
            try {
                if ("local".equals(e.provider)) {
                    rows = Entry.fromArray(new JSONArray(prefs.getString("list_" + e.id, "[]")));
                } else if ("playlists".equals(e.kind)) {
                    rows = direct != null ? direct.playlistTracks(e.id) : service.playlistTracks(e.id);
                    if (service != null) fillOmspCovers(service, rows, generation);
                } else if ("albums".equals(e.kind)) {
                    rows = direct != null ? direct.albumTracks(e.id) : service.albumTracks(e.id);
                } else if ("artists".equals(e.kind)) {
                    rows = direct != null ? direct.artistTracks(e.id) : service.artistTracks(e.id);
                }
            } catch (Exception failure) { error = "详情加载失败，请返回重试"; }
            final List<Entry> result = rows;
            final String failure = error;
            main.post(() -> {
                if (generation != detailGeneration) return;
                loading = false; currentList.clear(); currentList.addAll(result);
                if (!failure.isEmpty()) setStatus(failure);
                if ("library-detail".equals(currentScreen)) render();
            });
        });
    }

    /** OMSP playlist rows may omit artwork; fill missing covers without blocking the first render. */
    private void fillOmspCovers(final OmspClient service, final List<Entry> rows, final int generation) {
        boolean missing = false;
        for (Entry row : rows) if (row.cover == null || row.cover.isEmpty()) { missing = true; break; }
        if (!missing) return;
        final String savedUid = omspUid;
        pool.execute(() -> {
            String uid = savedUid;
            try {
                if (uid == null || uid.trim().isEmpty() || "0".equals(uid.trim()))
                    uid = QrAttempt.userId(service.status(omspToken).opt("id"));
            } catch (Exception ignored) { return; }
            int filled = 0;
            for (final Entry row : rows) {
                if (generation != detailGeneration || isFinishing()) return;
                if (row.cover != null && !row.cover.isEmpty()) continue;
                try {
                    String found = service.artwork(row.id, uid);
                    String source = CoverSource.remote(found);
                    if (source.isEmpty()) continue;
                    row.cover = source;
                    filled++;
                    if (filled % 4 == 0) main.post(() -> {
                        if (generation == detailGeneration && "library-detail".equals(currentScreen)
                                && currentList.contains(row)) render();
                    });
                } catch (Exception ignored) { }
            }
            if (filled > 0) main.post(() -> {
                if (generation == detailGeneration && "library-detail".equals(currentScreen)
                        && currentList.contains(rows.get(0))) render();
            });
        });
    }

    private final class DetailFrame {
        final Entry parent = detailParent;
        final String route = currentScreen, back = returnScreen, playlist = currentPlaylistId, kind = currentDetailKind;
        final CharSequence title = titleValue;
        final List<Entry> entries = new ArrayList<>(currentList);
        final long visit = detailVisit;
        final String pane = renderedPane;
        final int offset = scroll.getScrollY();
    }

    private String currentDetailKind = "playlists";

    private LinearLayout songRow(Entry e, int index, boolean removable) {
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
        row.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        row.setAlpha(e.playable ? 1f : .55f);
        row.addView(Ui.art(this, Ui.cover(e), 48, 9));
        LinearLayout col = Ui.column(this);
        boolean current = currentTrack() != null && currentTrack().identity().equals(e.identity());
        TextView title = Ui.text(this, e.title, 16, current ? colors.accent : colors.ink, false);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        Ui.trim(title, 1);
        col.addView(title);
        LinearLayout subRow = Ui.row(this);
        subRow.addView(Ui.text(this, providerLabel(e), 11, colors.accent, false));
        TextView sub = Ui.text(this, e.subtitle, 12, colors.muted, false);
        Ui.trim(sub, 1);
        sub.setPadding(Ui.dp(this, 6), 0, 0, 0);
        subRow.addView(sub, Ui.weight());
        col.addView(subRow);
        LinearLayout.LayoutParams colParams = Ui.lp(0, -2); colParams.weight = 1; colParams.leftMargin = Ui.dp(this, 12);
        row.addView(col, colParams);
        if (removable) {
            row.addView(Ui.ghost(this, "删除", v -> removeHistory(e)), Ui.lp(-2, -2));
        } else {
            if (!e.playable) {
                row.addView(Ui.muted(this, "不可用", 12));
            } else if (e.duration > 0) {
                row.addView(Ui.muted(this, LyricParser.formatMillis(e.duration), 12));
            }
            FrameLayout more = (FrameLayout)iconButton("ellipsis", getString(R.string.core_song_options), true, v -> songMenu(e));
            LinearLayout.LayoutParams moreParams = Ui.lp(Ui.dp(this, 32), Ui.dp(this, 32));
            moreParams.leftMargin = Ui.dp(this, 4);
            row.addView(more, moreParams);
        }
        LinearLayout.LayoutParams lp = Ui.lp(-1, -2); lp.setMargins(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
        row.setLayoutParams(lp);
        row.setOnClickListener(v -> {
            List<Entry> source = sourceForCurrent();
            if (index >= 0 && index < source.size() && source.get(index).identity().equals(e.identity())) playList(source, index);
            else { List<Entry> single = new ArrayList<>(); single.add(e); playList(single, 0); }
        });
        return row;
    }

    private String providerLabel(Entry e) {
        if ("local".equals(e.provider)) return getString(R.string.core_device_label);
        if ("netease".equals(e.provider)) return getString(R.string.core_source_ncm);
        return getString(R.string.core_source_omsp);
    }

    private List<Entry> sourceForCurrent() {
        if ("home".equals(currentScreen)) return discoverySongs;
        if ("search".equals(currentScreen)) return currentList;
        if ("library-detail".equals(currentScreen)) return currentList;
        if ("offline".equals(currentScreen)) return new ArrayList<>(localTracks.values());
        if ("history".equals(currentScreen)) return history;
        if ("queue".equals(currentScreen)) return queue;
        return currentList;
    }

    private void songMenu(Entry e) {
        final android.app.Dialog dialog = new android.app.Dialog(this);
        LinearLayout sheet = Ui.column(this);
        int pad = Ui.dp(this, 16); sheet.setPadding(pad, pad, pad, pad);
        sheet.setBackground(Ui.round(colors.surface, 24, this));
        LinearLayout head = Ui.row(this);
        head.addView(iconButton("chevron-left", getString(R.string.core_return_results), true, v -> dialog.dismiss()),
            Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36)));
        TextView heading = Ui.title(this, getString(R.string.core_song_manage), 18);
        heading.setPadding(Ui.dp(this, 8), 0, 0, 0); head.addView(heading, Ui.weight());
        sheet.addView(head);
        ScrollView options = paneScroll();
        LinearLayout body = Ui.column(this); options.addView(body); sheet.addView(options);

        LinearLayout summary = Ui.row(this);
        summary.addView(Ui.art(this, Ui.cover(e), 76, 14, 400));
        LinearLayout info = Ui.column(this); info.setPadding(Ui.dp(this, 14), 0, 0, 0);
        TextView title = Ui.text(this, e.title, 20, colors.ink, true); Ui.trim(title, 2); info.addView(title);
        TextView subtitle = Ui.muted(this, e.subtitle, 14); Ui.trim(subtitle, 2); info.addView(subtitle);
        info.addView(Ui.text(this, providerLabel(e), 12, colors.accent, false));
        summary.addView(info, Ui.weight()); body.addView(summary);

        if (!"local".equals(e.provider)) {
            body.addView(Ui.spacer(this, 12));
            LinearLayout actions = Ui.row(this);
            TextView heart = Ui.button(this, hearts.contains(e.identity())
                ? getString(R.string.core_heart_yes) : getString(R.string.core_heart_no), true, v -> {
                dialog.dismiss(); toggleHeart(e);
            });
            heart.setMinHeight(Ui.dp(this, 40)); actions.addView(heart, Ui.weight());
            TextView download = Ui.button(this, getString(R.string.core_offline_download), false, v -> {
                dialog.dismiss(); resolveAndDownload(e);
            });
            download.setMinHeight(Ui.dp(this, 40));
            LinearLayout.LayoutParams dl = Ui.lp(0, Ui.dp(this, 40)); dl.weight = 1; dl.leftMargin = Ui.dp(this, 8);
            actions.addView(download, dl);
            body.addView(actions);
        }
        body.addView(Ui.spacer(this, 12));
        LinearLayout related = Ui.row(this);
        if (e.playable && (currentTrack() == null || !currentTrack().identity().equals(e.identity()))) {
            TextView play = outlineAction(currentTrack() != null ? getString(R.string.core_play_next) : getString(R.string.core_play_music), v -> {
                dialog.dismiss();
                if (currentTrack() != null) playNext(e);
                else { List<Entry> single = new ArrayList<>(); single.add(e); playList(single, 0); }
            });
            related.addView(play, Ui.lp(-2, Ui.dp(this, 32)));
        }
        if (!e.artistId.isEmpty()) {
            TextView artist = outlineAction(getString(R.string.core_view_artist), v -> {
                dialog.dismiss();
                openDetail(new Entry(e.provider, e.owner, "artists", e.artistId, e.artistNames.isEmpty() ? e.subtitle : e.artistNames, ""));
            });
            LinearLayout.LayoutParams p = Ui.lp(-2, Ui.dp(this, 32)); p.leftMargin = Ui.dp(this, 8);
            related.addView(artist, p);
        }
        if (!e.albumId.isEmpty()) {
            TextView album = outlineAction(getString(R.string.core_view_album), v -> {
                dialog.dismiss();
                openDetail(new Entry(e.provider, e.owner, "albums", e.albumId, e.albumName, e.artistNames));
            });
            LinearLayout.LayoutParams p = Ui.lp(-2, Ui.dp(this, 32)); p.leftMargin = Ui.dp(this, 8);
            related.addView(album, p);
        }
        if (related.getChildCount() > 0) body.addView(related);

        body.addView(Ui.spacer(this, 12));
        body.addView(Ui.title(this, "本机歌单", 17));
        if (playlists.isEmpty()) body.addView(Ui.muted(this, "还没有本机歌单", 13));
        for (final Entry list : playlists) {
            if ("hearts".equals(list.id)) continue;
            LinearLayout row = Ui.row(this);
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            row.setBackground(Ui.round(colors.coverMuted, 14, this));
            row.addView(Ui.text(this, list.title, 16, colors.ink, false), Ui.weight());
            boolean contains = localListContains(list, e);
            TextView add = Ui.button(this, contains ? "移除" : "加入", !contains, v -> {
                dialog.dismiss(); toggleLocalList(list, e);
            });
            add.setMinHeight(Ui.dp(this, 32)); row.addView(add, Ui.lp(-2, Ui.dp(this, 32)));
            body.addView(row); body.addView(Ui.spacer(this, 6));
        }
        body.addView(Ui.spacer(this, 8));
        body.addView(Ui.ghost(this, "新建歌单", v -> { dialog.dismiss(); createPlaylistDialog(); }));
        if ("local".equals(e.provider)) {
            body.addView(Ui.spacer(this, 8));
            body.addView(Ui.ghost(this, getString(R.string.core_lrc_import), v -> { dialog.dismiss(); pickLyrics(e); }));
        }
        dialog.setContentView(sheet); dialog.setCanceledOnTouchOutside(true);
        android.view.Window window = dialog.getWindow();
        if (window == null) return;
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM);
        dialog.show();
        int width = Math.min(windowLayer.getWidth(), Ui.dp(this, 640));
        sheet.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec((int)(windowLayer.getHeight() * .82), View.MeasureSpec.AT_MOST));
        window.setLayout(width, sheet.getMeasuredHeight());
        if (!reduceMotion) PlayerMotion.enter(sheet, 6, 1);
    }

    private TextView outlineAction(String label, View.OnClickListener click) {
        TextView button = Ui.text(this, label, 13, colors.foreground, false);
        button.setGravity(Gravity.CENTER); button.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        button.setMinHeight(Ui.dp(this, 32));
        button.setBackground(Ui.outline(Color.TRANSPARENT, colors.input, 8, this));
        button.setOnClickListener(click); button.setClickable(true);
        return button;
    }

    private void playNext(Entry e) {
        if (e == null || !e.isSong()) return;
        int found = -1;
        for (int i = 0; i < queue.size(); i++) if (queue.get(i).identity().equals(e.identity())) { found = i; break; }
        if (found >= 0 && found == currentIndex) return;
        boolean valid = currentTrack() != null;
        currentIndex = playbackOrder.playNext(queue, currentIndex, e, Entry::identity, "shuffle".equals(playMode));
        singleNext = "single".equals(playMode);
        if (!valid) { playAt(currentIndex); return; }
        saveQueue();
        setStatus("已安排下一首播放");
        render();
    }

    private LinearLayout playlistRow(Entry e) {
        LinearLayout row = Ui.row(this);
        row.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        row.setPadding(Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7));
        row.setBackground(Ui.round(colors.surface, 16, this));
        row.addView(Ui.art(this, Ui.cover(e), 56, 14));
        LinearLayout col = Ui.column(this); col.setPadding(Ui.dp(this, 12), 0, 0, 0);
        col.addView(Ui.text(this, e.title, 16, colors.ink, true));
        col.addView(Ui.muted(this, "歌单", 12));
        row.addView(col, Ui.weight());
        row.setOnClickListener(v -> openPlaylist(e));
        LinearLayout.LayoutParams lp = Ui.lp(-1, -2); lp.setMargins(0, Ui.dp(this, 3), 0, Ui.dp(this, 3)); row.setLayoutParams(lp);
        return row;
    }

    private boolean availableSource(Entry entry) {
        return "local".equals(entry.provider)
            || ("netease".equals(entry.provider) && !cookie.isEmpty() && directScope.equals(entry.owner))
            || ("omsp".equals(entry.provider) && StreamRequest.connected(omspEndpoint, omspToken) && serviceScope.equals(entry.owner));
    }

    private void loadDiscovery() {
        discoveryLoading = true; discoveryRequested = true;
        final int generation = ++feedGeneration;
        final NetEaseClient client = cookie.isEmpty() ? null : new NetEaseClient(cookie, directScope);
        final OmspClient omsp = StreamRequest.connected(omspEndpoint, omspToken) ? new OmspClient(omspEndpoint, omspToken, serviceScope) : null;
        main.post(() -> { if (generation == feedGeneration && "home".equals(currentScreen)) render(); });
        pool.execute(() -> {
            final List<Entry> songs = new ArrayList<>();
            final List<Entry> extras = new ArrayList<>();
            final List<Entry> picks = new ArrayList<>();
            final List<Entry> charts = new ArrayList<>();
            final List<String> failed = new ArrayList<>();
            boolean directAuthExpired = false, omspAuthExpired = false;
            if (client != null) {
                try { songs.addAll(client.recommendations()); } catch (Exception e) { failed.add("网易云每日歌曲"); directAuthExpired = DiscoveryStatus.authFailure(e); }
                if (!directAuthExpired) try { extras.addAll(client.newSongs()); } catch (Exception e) { failed.add("网易云混合推荐"); directAuthExpired = DiscoveryStatus.authFailure(e); }
                if (!directAuthExpired) try { picks.addAll(client.personalPicks()); } catch (Exception e) { failed.add("网易云推荐歌单"); directAuthExpired = DiscoveryStatus.authFailure(e); }
                if (!directAuthExpired) try { charts.addAll(client.charts()); } catch (Exception e) { failed.add("网易云排行榜"); directAuthExpired = DiscoveryStatus.authFailure(e); }
            }
            if (omsp != null) {
                try { songs.addAll(omsp.feed("daily")); } catch (Exception e) { failed.add("OMSP 每日歌曲"); omspAuthExpired = DiscoveryStatus.authFailure(e); }
                if (!omspAuthExpired) try { extras.addAll(omsp.feed("mix")); } catch (Exception e) { failed.add("OMSP 混合推荐"); omspAuthExpired = DiscoveryStatus.authFailure(e); }
                if (!omspAuthExpired) try { picks.addAll(omsp.feed("picks")); } catch (Exception e) { failed.add("OMSP 推荐歌单"); omspAuthExpired = DiscoveryStatus.authFailure(e); }
                if (!omspAuthExpired) try { charts.addAll(omsp.feed("charts")); } catch (Exception e) { failed.add("OMSP 排行榜"); omspAuthExpired = DiscoveryStatus.authFailure(e); }
            }
            final boolean directAuth = directAuthExpired, omspAuth = omspAuthExpired;
            main.post(() -> {
                if (generation != feedGeneration) return;
                discoveryLoading = false;
                QueueActions.replace(discoveryDaily, songs); QueueActions.replace(discoveryMix, extras);
                QueueActions.replace(discoveryPicks, picks); QueueActions.replace(discoveryCharts, charts);
                updateDiscoveryRanking();
                boolean anyData = !songs.isEmpty() || !extras.isEmpty() || !picks.isEmpty() || !charts.isEmpty();
                discoveryFailed.clear(); discoveryFailed.addAll(failed);
                discoveryAuthExpired = directAuth || omspAuth;
                setStatus(DiscoveryStatus.message(discoveryAuthExpired, anyData, failed));
                if ("home".equals(currentScreen)) render();
            });
        });
    }

    private void updateDiscoveryRanking() {
        List<Entry> known = new ArrayList<>();
        for (Entry playlist : playlists) {
            try { known.addAll(Entry.fromArray(new JSONArray(prefs.getString("list_" + playlist.id, "[]")))); }
            catch (Exception ignored) {}
        }
        List<Recommendation.HistoryItem> recent = new ArrayList<>();
        if (historyEnabled) for (Entry song : history) {
            ListeningLedger.Record record = listening.get(song.identity());
            if (record != null && availableSource(song)) recent.add(new Recommendation.HistoryItem(song, (int) Math.min(Integer.MAX_VALUE, record.plays), record.last));
        }
        for (int i = known.size() - 1; i >= 0; i--) if (!availableSource(known.get(i))) known.remove(i);
        QueueActions.replace(discoverySongs, Recommendation.personalizedMix(discoveryDaily, discoveryMix,
            known, discoveryMode, recent, System.currentTimeMillis()));
    }

    private void loadPlaylists() {
        loading = true; currentList.clear();
        final int generation = ++detailGeneration;
        if (cookie.isEmpty() && omspToken.isEmpty()) { loading = false; render(); return; }
        final String credential = cookie, uid = neteaseUid, endpoint = omspEndpoint, token = omspToken, serviceUid = omspUid;
        final String ncmOwner = directScope, omspOwner = serviceScope;
        pool.execute(() -> {
            List<Entry> rows = new ArrayList<>();
            if (!credential.isEmpty()) try { rows.addAll(new NetEaseClient(credential, ncmOwner).playlists(Long.parseLong(uid))); }
            catch (Exception ignored) { }
            if (!token.isEmpty()) try {
                OmspClient service = new OmspClient(endpoint, token, omspOwner);
                String id = serviceUid.isEmpty() ? QrAttempt.userId(service.status(token).opt("id")) : serviceUid;
                rows.addAll(service.playlists(id));
            } catch (Exception ignored) { }
            final List<Entry> result = rows;
            main.post(() -> {
                if (generation != detailGeneration) return;
                loading = false; currentList.clear(); currentList.addAll(result); render();
            });
        });
    }

    private void doSearch() {
        String keyword = searchText.trim();
        if (keyword.isEmpty()) { searchGeneration++; currentList.clear(); searching = false; render(); return; }
        saveRecent(keyword);
        searching = true; currentList.clear(); render();
        final String kind = searchKind;
        final int generation = ++searchGeneration;
        final NetEaseClient direct = cookie.isEmpty() ? null : new NetEaseClient(cookie, directScope);
        final OmspClient service = StreamRequest.connected(omspEndpoint, omspToken) ? new OmspClient(omspEndpoint, omspToken, serviceScope) : null;
        pool.execute(() -> {
            final List<Entry> rows = new ArrayList<>();
            if (service != null) try { rows.addAll(service.search(keyword, kind, 0)); } catch (Exception ignored) { }
            if (direct != null) try { rows.addAll(direct.search(keyword, kind, 0)); } catch (Exception ignored) { }
            main.post(() -> {
                if (generation != searchGeneration) return;
                searching = false; currentList.clear(); currentList.addAll(rows); render(); setStatus("搜索完成：" + keyword);
            });
        });
    }

    private void saveRecent(String keyword) {
        String old = prefs.getString("recent", "");
        StringBuilder out = new StringBuilder(keyword);
        int count = 1;
        for (String s : old.split("\\n")) {
            if (s.isEmpty() || s.equals(keyword) || count >= 12) continue;
            out.append('\n').append(s); count++;
        }
        prefs.edit().putString("recent", out.toString()).apply();
    }

    private void loadDiscoveryIfNeeded() {
        if (!discoveryRequested && !discoveryLoading) loadDiscovery();
    }

    private void playList(List<Entry> list, int index) {
        List<Entry> songs = new ArrayList<>();
        for (Entry entry : list) if (entry.isSong()) songs.add(entry);
        if (index < 0 || index >= songs.size()) { setStatus("没有可播放的歌曲"); return; }
        releasePlayer();
        QueueActions.replace(queue, songs);
        singleNext = false;
        if ("shuffle".equals(playMode)) playbackOrder.shuffle(queue.size(), index);
        pendingSeekKey = ""; pendingSeekMs = 0; pendingSeekIndex = -1;
        playAt(index);
    }

    private void selectArtwork(Entry track) {
        final int ticket = ++artRevision;
        boolean reuse = track != null && availableSource(track) && artFrames != null
            && artProvider.equals(track.provider) && artOwner.equals(track.owner) && artFrames.source.equals(Ui.cover(track));
        if (!reuse) artFrames = null;
        artRecovery = null;
        NowPlayingWidget.trackChanged();
        if (track != null && !availableSource(track)) {
            PlaybackService.select("", "", false);
            NowPlayingWidget.update(this, "", "", "", null, false, false, false);
            if (mediaSession != null) mediaSession.setMetadata(null);
            return;
        }
        PlaybackService.select(track == null ? "" : track.title, track == null ? "" : track.subtitle, "loading".equals(playbackPhase));
        publishMetadata(); publishWidget();
        if (track == null || reuse) return;
        String source = Ui.cover(track);
        if (!"local".equals(track.provider) && "loading".equals(playbackPhase) && track.playable) {
            artRecovery = new ArtworkRecovery(source, "omsp".equals(track.provider));
        }
        if (!source.isEmpty()) { loadArtwork(track, source, ticket); return; }
        recoverArtwork(track, ticket);
    }

    private boolean currentArt(Entry track, String source, int ticket) {
        return ticket == artRevision && currentTrack() == track && availableSource(track)
            && source.equals(Ui.cover(track)) && !artWorker.isShutdown();
    }

    private boolean hasMainImage(String source) {
        return artFrames != null || (playerArtwork != null && playerArtwork.hasFullImage(source));
    }

    private void recoverArtwork(Entry track, int ticket) {
        if (artRecovery == null || !currentArt(track, artRecovery.initial, ticket)) return;
        String next = artRecovery.take(hasMainImage(artRecovery.initial));
        if (next != null) {
            if (!next.isEmpty()) tryReplacement(track, next, ticket);
            return;
        }
        StreamRequest request = streamRequest(track);
        pool.execute(() -> {
            try {
                request.validate();
                String found;
                if ("omsp".equals(request.provider)) {
                    OmspClient client = new OmspClient(request.endpoint, request.credential);
                    found = client.artwork(request.id, request.serviceUid(() -> client.status(request.credential).opt("id")));
                } else found = new NetEaseClient(request.credential).artwork(request.id);
                if (found == null || found.isEmpty()) return;
                main.post(() -> tryReplacement(track, found, ticket));
            } catch (Exception unavailable) { /* artwork is optional; do not affect playback */ }
        });
    }

    private void tryReplacement(Entry track, String found, int ticket) {
        if (artRecovery == null || !currentArt(track, artRecovery.initial, ticket) || hasMainImage(artRecovery.initial)) return;
        String source = CoverSource.remote(found);
        if (source.isEmpty() || source.equals(artRecovery.initial)) return;
        // Never replace a usable cover with an untested alternate. Recheck after BOTH network hops.
        String original = artRecovery.initial;
        Ui.requestCover(source, 480, image -> {
            if (image == null || !currentArt(track, original, ticket) || hasMainImage(original)) return;
            track.cover = source;
            if (!draggingProgress) render(); else artworkRenderPending = true;
            acceptArtwork(track, source, ticket, image);
        });
    }

    private void loadArtwork(Entry track, String source, int ticket) {
        if (source.isEmpty()) return;
        Ui.requestCover(source, 480, image -> {
            if (!currentArt(track, source, ticket)) return;
            if (image != null) acceptArtwork(track, source, ticket, image);
            else if (artRecovery != null) { artRecovery.failed(); recoverArtwork(track, ticket); }
        });
    }

    private void acceptArtwork(Entry track, String source, int ticket, android.graphics.Bitmap image) {
        if (playerArtwork != null && playerArtwork.getParent() != null) playerArtwork.preview(source, image);
        showMini(source, image);
        final int blur = artBlur;
        final float displayDp = backdropDisplayDp();
        artWorker.execute(() -> {
            final PlayerBackdrop.Frames frames;
            try { frames = new PlayerBackdrop.Frames(source, image, blur, displayDp); }
            catch (RuntimeException | OutOfMemoryError noImage) { return; }
            main.post(() -> {
                if (!currentArt(track, source, ticket)) return;
                if (blur != artBlur) { acceptArtwork(track, source, ticket, image); return; }
                if (Math.abs(displayDp - backdropDisplayDp()) > .5f) { acceptArtwork(track, source, ticket, image); return; }
                artProvider = track.provider; artOwner = track.owner;
                artFrames = frames;
                publishMetadata(); publishWidget();
                if (draggingProgress && matchCover) artworkRenderPending = true;
                int tint = matchCover ? PlayerVisuals.tone(frames.sample, colors.dark) : 0;
                if (tint != 0 && tint != colors.accent && !draggingProgress && !presentation.settings) render();
                else paintBackdrop();
            });
        });
    }

    private float backdropDisplayDp() {
        return (float)Math.max(viewportWidth, viewportHeight);
    }

    private void publishMetadata() {
        if (mediaSession == null) return;
        Entry song = currentTrack();
        if (song == null) { mediaSession.setMetadata(null); return; }
        MediaMetadata.Builder metadata = new MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, song.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, song.artistNames.isEmpty() ? song.subtitle : song.artistNames)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, song.albumName)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, currentDuration > 0 ? currentDuration : song.duration);
        if (artFrames != null) metadata.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artFrames.session);
        try { mediaSession.setMetadata(metadata.build()); }
        catch (RuntimeException oversized) {
            try { mediaSession.setMetadata(metadata.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, null).build()); }
            catch (RuntimeException ignored) { /* System media UI unavailable. */ }
        }
        PlaybackService.artwork(artFrames == null ? null : artFrames.session);
    }

    private void publishWidget() {
        Entry song = currentTrack();
        if (song != null && !availableSource(song)) song = null;
        boolean remote = song != null && !"local".equals(song.provider) && availableSource(song);
        NowPlayingWidget.update(this, song == null ? "" : song.title, song == null ? "" : song.subtitle,
            song == null ? "" : currentLyricText, artFrames == null ? null : artFrames.session,
            "playing".equals(playbackPhase) || "loading".equals(playbackPhase), remote && !pendingHearts.contains(song.identity()),
            remote && hearts.contains(song.identity()));
    }

    void widgetAction(String action) {
        Entry song = currentTrack();
        if (song == null || active != this) return;
        switch (action) {
            case "play": resumePlayback(); break;
            case "pause": pausePlayback(); break;
            case "previous": playRelative(-1); break;
            case "next": playRelative(1); break;
            case "like": case "unlike":
                if (!"local".equals(song.provider) && hearts.contains(song.identity()) != "like".equals(action)) toggleHeart(song);
                break;
        }
    }

    private StreamRequest streamRequest(Entry track) {
        return new StreamRequest(track.provider, track.id, track.owner, level, cookie, directScope,
            omspEndpoint, omspToken, omspUid, serviceScope);
    }

    private void clearDeadline() {
        Runnable previous = playbackDeadline.clear();
        if (previous != null) main.removeCallbacks(previous);
    }

    private void watchPlayback(int generation, String code, long delay) {
        clearDeadline();
        main.postDelayed(playbackDeadline.arm(() -> failPlayback(generation, code)), delay);
    }

    private void failPlayback(int generation, String code) {
        if (generation != playbackGeneration) return;
        releasePlayer(); PlaybackService.stop(this);
        playbackPhase = "failed";
        String reason = code.endsWith("_TRIAL") ? "仅提供试听" : code.endsWith("_NO_URL") ? "服务未返回地址"
            : code.endsWith("_SOURCE") || code.endsWith("_MISSING_SESSION") ? "请从当前服务重新选歌"
            : code.contains("_API_NEG_") || code.endsWith("_API_401") || code.endsWith("_API_403")
                || code.endsWith("_HTTP_401") || code.endsWith("_HTTP_403") ? "登录可能已过期，请重新登录"
            : code.endsWith("_JSON") ? "服务返回非 JSON"
            : code.endsWith("_DETAIL") ? "服务返回格式不支持"
            : code.endsWith("_CANCELLED") ? "已取消"
            : code.endsWith("_TIMEOUT") ? "超时，可重试" : "播放失败";
        playbackHint = code + " · " + reason;
        updateMediaState(false); publishWidget();
        setStatus(playbackHint); render();
    }

    private void playAt(int index) {
        if (index < 0 || index >= queue.size()) return;
        singleNext = false;
        releasePlayer();
        currentIndex = index;
        final int generation = ++playbackGeneration;
        final Entry track = queue.get(index);
        if (!track.identity().equals(pendingSeekKey)) {
            pendingSeekKey = ""; pendingSeekMs = 0; pendingSeekIndex = -1;
        }
        lyricLines.clear(); lyricActive = -1; currentLyricText = ""; currentDuration = 0;
        lyricRequest++; lyricRevision++; lyricState = "waiting"; playbackPhase = "loading";
        omspLyrics = new LyricParser.LyricText(); sampledPosition = 0; sampledAt = SystemClock.uptimeMillis();
        bitrate = 0;
        selectArtwork(track); updateMediaState(false);
        final int artworkTicket = artRevision;
        final StreamRequest request = streamRequest(track);
        if (!track.playable) { failPlayback(generation, request.label + "_UNAVAILABLE"); return; }
        playbackHint = request.label + ("local".equals(track.provider) ? " · 打开本地文件" : " · 正在获取播放地址");
        setStatus(playbackHint);
        saveQueue();
        render();
        if ("local".equals(track.provider)) { preparePlayer(track, track.localPath, request.label); return; }
        watchPlayback(generation, request.label + "_URL_TIMEOUT", StreamRequest.RESOLVE_MS);
        resolving = resolver.submit(() -> {
            try {
                StreamResolver result = new StreamResolver(request);
                LyricParser.LyricText words = LyricSources.fields(lyricMap(result.lyric));
                main.post(() -> {
                    if (generation != playbackGeneration) return;
                    resolving = null;
                    omspLyrics = words;
                    bitrate = result.bitrate;
                    preparePlayer(track, result.url, request.label);
                    if (artworkTicket == artRevision && artRecovery != null && "omsp".equals(request.provider)) {
                        artRecovery.detail(result.artwork);
                        recoverArtwork(track, artworkTicket);
                    }
                });
            } catch (Exception failure) {
                String code = request.label + "_URL_" + StreamRequest.reason(failure);
                main.post(() -> failPlayback(generation, code));
            }
        });
    }

    private void preparePlayer(final Entry track, String url, String label) {
        final int generation = playbackGeneration;
        watchPlayback(generation, label + "_PREP_TIMEOUT", StreamRequest.PREPARE_MS);
        playbackHint = label + " · 正在准备播放";
        if (miniSub != null) miniSub.setText(playbackHint);
        if (nowSub != null) nowSub.setText(playbackHint);
        setStatus(playbackHint);
        // setDataSource can block in a provider or framework binder. No UI-thread I/O.
        resolving = resolver.submit(() -> {
            MediaPlayer candidate = null;
            try {
                candidate = new MediaPlayer();
                candidate.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).setUsage(AudioAttributes.USAGE_MEDIA).build());
                if ("local".equals(track.provider)) candidate.setDataSource(this, Uri.parse(url));
                else candidate.setDataSource(url);
                final MediaPlayer ready = candidate;
                // A queued handoff must release the candidate even after onDestroy clears main's callbacks.
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (generation != playbackGeneration) { ready.release(); return; }
                    resolving = null; media = ready; startPreparing(track, label, generation);
                });
            } catch (Exception failure) {
                if (candidate != null) candidate.release();
                String code = label + "_OPEN_" + StreamRequest.reason(failure);
                main.post(() -> failPlayback(generation, code));
            }
        });
    }

    private void startPreparing(final Entry track, String label, int generation) {
        try {
            audioSession = media.getAudioSessionId();
            media.setOnPreparedListener(p -> {
                if (p != media || generation != playbackGeneration) return;
                clearDeadline(); playbackHint = "";
                try { p.start(); }
                catch (IllegalStateException failure) { failPlayback(generation, label + "_START"); return; }
                playerReady = true; playbackCompleted = false; playingEntry = track; listeningTicket = generation;
                playbackPhase = "playing";
                currentDuration = p.getDuration();
                playbackProgress.anchor(p.getCurrentPosition(), SystemClock.elapsedRealtime(), true);
                if (track.identity().equals(pendingSeekKey) && pendingSeekMs > 0) {
                    seekTo(Math.min(pendingSeekMs, Math.max(0, currentDuration - 100)));
                }
                pendingSeekKey = ""; pendingSeekMs = 0; pendingSeekIndex = -1;
                publishMetadata(); publishWidget();
                updateMediaState(true);
                PlaybackService.update(MainActivity.this, track.title, track.subtitle, true);
                if (fadeAudio) { try { p.setVolume(0.3f, 0.3f); } catch (Exception ignored) {} }
                render();
                setStatus("正在播放");
                fetchLyrics(track);
                saveQueue();
                main.removeCallbacks(progressTicker); main.post(progressTicker);
            });
            media.setOnSeekCompleteListener(p -> {
                if (p != media || generation != playbackGeneration) return;
                seeking = false;
                playbackProgress.anchor(p.getCurrentPosition(), SystemClock.elapsedRealtime(), p.isPlaying());
                updateMediaState(p.isPlaying());
                if (lyricsPane != null) lyricsPane.clearPreview();
                refreshPlaybackPosition(true);
                saveQueue();
            });
            media.setOnCompletionListener(p -> {
                if (p != media || generation != playbackGeneration) return;
                playbackCompleted = true;
                playbackPhase = "ended";
                recordListening(true); flushListening();
                main.removeCallbacks(progressTicker);
                refreshPlaybackPosition(true);
                updateMediaState(false); publishWidget();
                PlaybackService.update(MainActivity.this, track.title, track.subtitle, false);
                if ("single".equals(playMode) && !singleNext) { playAt(currentIndex); return; }
                if ("sequence".equals(playMode) && currentIndex + 1 >= queue.size()) {
                    saveQueue(); setStatus("播放队列已结束"); render(); return;
                }
                playRelative(1);
            });
            media.setOnErrorListener((p, what, extra) -> {
                if (p != media || generation != playbackGeneration) return true;
                failPlayback(generation, label + (playerReady ? "_PLAY_" : "_PREP_") + what + "/" + extra);
                return true;
            });
            media.prepareAsync();
        } catch (Exception e) { failPlayback(generation, label + "_PREP_INIT"); }
    }

    private final Runnable progressTicker = new Runnable() {
        @Override public void run() {
            if (media == null || !playerReady) return;
            try {
                recordListening(false);
                refreshPlaybackPosition(false);
            } catch (Exception ignored) {}
            if (media != null && playerReady && ("playing".equals(playbackPhase) || media.isPlaying())) {
                main.postDelayed(this, media.isPlaying() ? 250 : 500);
            }
        }
    };

    private void refreshPlaybackPosition(boolean forceLyrics) {
        if (media == null || !playerReady) return;
        long position;
        try {
            position = media.getCurrentPosition();
            long duration = media.getDuration();
            if (duration > 0) currentDuration = duration;
        } catch (IllegalStateException ignored) { return; }
        position = LyricPlaybackSample.position(position, currentDuration, playbackPhase);
        sampledPosition = position; sampledAt = SystemClock.uptimeMillis();
        syncSlider(position);
        if (timeLabel != null && !draggingProgress) timeLabel.setText(LyricParser.formatMillis(position));
        if (durationLabel != null) durationLabel.setText(LyricParser.formatMillis(currentDuration));
        int index = LyricParser.lineAt(lyricLines, position);
        LyricParser.Line held = LyricParser.heldCue(lyricLines, position);
        String text = held == null ? "" : held.text;
        if (forceLyrics || index != lyricActive || !text.equals(currentLyricText)) {
            boolean changed = !text.equals(currentLyricText);
            lyricActive = index; currentLyricText = text;
            if (changed) publishWidget();
            updatePlayerLyricPreview();
            if (stagePane != null) updateStageLine(held);
        }
        updateLyricsPane();
    }

    private void fetchLyrics(final Entry track) {
        final int generation = playbackGeneration;
        final int request = ++lyricRequest;
        final String credential = cookie;
        final LyricParser.LyricText embedded = omspLyrics;
        lyricState = "loading"; updateLyricsPane();
        pool.execute(() -> {
            final List<LyricParser.Line> lines = new ArrayList<>();
            String state;
            try {
                LyricParser.LyricText text = new LyricParser.LyricText();
                if ("local".equals(track.provider)) {
                    text = lyricFiles.readWords(track.provider, track.owner, track.kind, track.id);
                } else if ("netease".equals(track.provider)) {
                    JSONObject lrc = new NetEaseClient(credential).lyrics(track.id);
                    if (lrc.has("code") && lrc.optInt("code") != 200) throw new IllegalStateException("lyric_response");
                    text = LyricSources.netease(lyricMap(lrc));
                } else if ("omsp".equals(track.provider)) text = embedded;
                lines.addAll(LyricParser.build(text));
                state = lines.isEmpty() ? "empty" : "ready";
            } catch (Exception ignored) { state = "error"; }
            final String resultState = state;
            main.post(() -> {
                if (generation != playbackGeneration || request != lyricRequest || !sameLyricTrack(track, currentTrack())) return;
                lyricLines.clear(); lyricLines.addAll(lines); lyricActive = -1; lyricRevision++; lyricState = resultState;
                refreshPlaybackPosition(true);
                if (presentation != null && "lyrics".equals(presentation.pane)) renderLyrics();
            });
        });
    }

    /** Preserve strings only, without JSONObject.optString coercing provider numbers/nulls. */
    private static Map<String, Object> lyricMap(JSONObject object) {
        Map<String, Object> values = new HashMap<>();
        if (object == null) return values;
        java.util.Iterator<String> keys = object.keys();
        while (keys.hasNext()) {
            String key = keys.next(); Object value = object.opt(key);
            if (value instanceof String) values.put(key, value);
            else if (value instanceof JSONObject) {
                Map<String, Object> nested = new HashMap<>();
                Object text = ((JSONObject) value).opt("lyric");
                if (text instanceof String) nested.put("lyric", text);
                values.put(key, nested);
            }
        }
        return values;
    }

    private static boolean sameLyricTrack(Entry a, Entry b) {
        return a != null && b != null && a.provider.equals(b.provider) && a.owner.equals(b.owner)
            && a.kind.equals(b.kind) && a.id.equals(b.id);
    }

    private void updatePlayerLyricPreview() {
        if (playerLyricLine == null) return;
        playerLyricLine.setText(currentLyricText);
        playerLyricLine.setVisibility("lyrics".equals(currentScreen) || currentLyricText.trim().isEmpty() ? View.INVISIBLE : View.VISIBLE);
    }

    private void restoreListening() {
        List<ListeningLedger.Record> records = new ArrayList<>();
        try {
            String saved = prefs.getString("listeningLedgerV1", "");
            if (!saved.isEmpty()) {
                JSONArray rows = new JSONArray(saved);
                for (int i = 0; i < rows.length(); i++) {
                    JSONObject row = rows.getJSONObject(i);
                    JSONArray rawSlots = row.getJSONArray("slots");
                    if (rawSlots.length() != 4) throw new IllegalArgumentException("slots");
                    long[] slots = new long[4];
                    for (int j = 0; j < slots.length; j++) slots[j] = ledgerNumber(rawSlots.get(j));
                    records.add(new ListeningLedger.Record(row.getString("key"), ledgerNumber(row.get("plays")),
                        ledgerNumber(row.get("last")), ledgerNumber(row.get("millis")), slots, ledgerNumber(row.get("legacy"))));
                }
            } else {
                // Old builds incremented on prepare and fabricated five seconds. Keep their
                // recent entries, but do not import those unmeasured counters as real listens.
                HashSet<String> seen = new HashSet<>();
                for (Entry song : history) if (seen.add(song.identity())) {
                    records.add(new ListeningLedger.Record(song.identity(), 0, 0, 0, new long[4], 0));
                }
            }
            listening.hydrate(records);
            java.util.Iterator<Entry> iterator = history.iterator();
            while (iterator.hasNext()) if (listening.get(iterator.next().identity()) == null) iterator.remove();
            sortHistory();
        } catch (Exception e) {
            // Retain the saved bytes for diagnosis instead of overwriting a corrupt ledger.
            prefs.edit().putString("listeningLedgerUnreadable", prefs.getString("listeningLedgerV1", "")).apply();
            history.clear(); listening.clear(); setStatus("本机收听记录损坏，已保留原始数据副本");
        }
    }

    private long ledgerNumber(Object raw) {
        if (!(raw instanceof Number)) throw new IllegalArgumentException("ledger number");
        double value = ((Number) raw).doubleValue();
        if (!Double.isFinite(value) || value < 0 || value > 9007199254740991d || value != Math.floor(value))
            throw new IllegalArgumentException("ledger range");
        return ((Number) raw).longValue();
    }

    private JSONArray listeningJson() throws Exception {
        JSONArray result = new JSONArray();
        for (ListeningLedger.Record record : listening.records()) {
            JSONObject row = new JSONObject();
            row.put("key", record.key); row.put("plays", record.plays); row.put("last", record.last);
            row.put("millis", record.millis); row.put("legacy", record.legacy);
            JSONArray slots = new JSONArray(); for (long value : record.slots) slots.put(value);
            row.put("slots", slots); result.put(row);
        }
        return result;
    }

    private void sortHistory() {
        Collections.sort(history, (a, b) -> {
            ListeningLedger.Record left = listening.get(a.identity()), right = listening.get(b.identity());
            return Long.compare(right == null ? 0 : right.last, left == null ? 0 : left.last);
        });
    }

    private void recordListening(boolean completion) {
        if (media == null || !playerReady || seeking || playingEntry == null) return;
        try {
            long delta = playbackProgress.sample(media.getCurrentPosition(), SystemClock.elapsedRealtime(), completion || media.isPlaying());
            if (!historyEnabled || delta <= 0 || listeningTicket == suppressedListeningTicket) return;
            long now = System.currentTimeMillis();
            int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            if (listening.advance(playingEntry.identity(), delta, listeningTicket, currentDuration, now, hour)) {
                Entry song = playingEntry;
                forgetHistoryEntry(song.identity()); history.add(0, song);
                Map<String, Integer> retained = new HashMap<>();
                java.util.Iterator<Entry> it = history.iterator();
                while (it.hasNext()) {
                    Entry entry = it.next();
                    String owner = entry.provider + "\n" + entry.owner;
                    int count = (retained.containsKey(owner) ? retained.get(owner) : 0) + 1;
                    retained.put(owner, count);
                    if (count > 1000) { it.remove(); listening.remove(entry.identity()); }
                }
                saveState();
            }
        } catch (IllegalStateException ignored) { /* Renderer may have entered its error callback. */ }
    }

    private void flushListening() {
        recordListening(false);
        if (listening.flush()) saveState();
    }

    private void removeHistory(Entry song) {
        new AlertDialog.Builder(this).setTitle("删除收听记录")
            .setMessage("删除「" + song.title + "」的本机收听记录与统计？")
            .setPositiveButton("删除", (dialog, which) -> {
                flushListening(); listening.remove(song.identity());
                if (currentTrack() != null && currentTrack().identity().equals(song.identity())) suppressedListeningTicket = playbackGeneration;
                forgetHistoryEntry(song.identity()); saveState(); render();
            }).setNegativeButton("取消", null).show();
    }

    private void forgetHistoryEntry(String key) {
        java.util.Iterator<Entry> iterator = history.iterator();
        while (iterator.hasNext()) if (iterator.next().identity().equals(key)) iterator.remove();
    }

    private void clearQueue() {
        playbackGeneration++;
        releasePlayer(); queue.clear(); currentIndex = -1;
        pendingSeekKey = ""; pendingSeekMs = 0; pendingSeekIndex = -1;
        lyricLines.clear(); lyricActive = -1; currentLyricText = "";
        currentDuration = 0; queueOpen = false; queueFromLyrics = false; singleNext = false;
        expanded = false;
        if ("lyrics".equals(currentScreen) || "queue".equals(currentScreen)) { currentScreen = playerOrigin; titleValue = playerOriginTitle; }
        queueStore.clear(); PlaybackService.stop(this); selectArtwork(null); updateMediaState(false); render();
    }

    private void refreshHistory() { flushListening(); }

    private void openSettings() { enterSettings("settings", "", false); }

    private void openServices() { enterSettings("services", "services", true); }

    private void enterSettings(String route, String key, boolean direct) {
        boolean alreadySettings = "settings".equals(currentScreen) || "services".equals(currentScreen) || "settings-detail".equals(currentScreen);
        if (!alreadySettings) {
            settingsOrigin = currentScreen; settingsOriginTitle = titleValue;
            settingsOriginExpanded = expanded; directSettingsSection = direct;
        }
        currentScreen = route; detailKey = key; titleValue = settingsTitle(key); render();
    }

    private void openLyrics() {
        rememberPlayerOrigin();
        PanelState state = PanelState.toggleLyrics("lyrics".equals(currentScreen));
        currentScreen = state.lyrics ? "lyrics" : playerOrigin;
        titleValue = state.lyrics ? getString(R.string.core_lyrics) : playerOriginTitle;
        queueOpen = false; queueFromLyrics = false; render();
    }

    private void closeLyrics() {
        currentScreen = playerOrigin; titleValue = playerOriginTitle; queueOpen = false; queueFromLyrics = false; render();
    }

    private void rememberImmersiveOrigin() {
        if ("stage".equals(currentScreen) || "clock".equals(currentScreen)) return;
        immersiveOrigin = currentScreen; immersiveOriginTitle = titleValue; immersiveOriginExpanded = expanded;
    }

    private void closeImmersive() {
        clearScreenKeepOn(); currentScreen = immersiveOrigin;
        titleValue = immersiveOriginTitle; expanded = immersiveOriginExpanded; render();
    }

    private void openStage() {
        rememberImmersiveOrigin(); currentScreen = "stage"; titleValue = getString(R.string.core_stage_title); render();
    }

    private void openClock() {
        rememberImmersiveOrigin(); currentScreen = "clock"; titleValue = getString(R.string.core_clock_open);
        render();
    }

    private void renderImmersive() {
        boolean clock = "clock".equals(currentScreen);
        if (stagePane == null) {
            stagePane = new StagePane(this, prefs, clock, this::closeImmersive, this::showStageOptions, artworkActions);
            mainPane.addView(stagePane, new FrameLayout.LayoutParams(-1, -1));
        }
        Entry track = currentTrack();
        stagePane.bind(track, viewportWidth, viewportHeight, lyricSize, Integer.parseInt(lyricSecondary), reduceMotion,
            transportButton("playing".equals(playbackPhase) || "loading".equals(playbackPhase), 52),
            clock && track != null && !"local".equals(track.provider) ? favoriteButton(track) : null, artworkActions);
        updateStageLine(LyricParser.heldCue(lyricLines, sampledPosition));
        stagePane.foreground(foregroundVisible);
    }

    private void updateStageLine(LyricParser.Line held) {
        long next = lyricActive >= 0 && lyricActive + 1 < lyricLines.size() ? lyricLines.get(lyricActive + 1).start : -1;
        stagePane.update(held, !lyricLines.isEmpty(), next, lyricActive < 0, Integer.parseInt(lyricSecondary));
    }

    private void stageSwitch(LinearLayout body, int label, String key, boolean initial) {
        android.widget.Switch option = new android.widget.Switch(this);
        option.setText(getString(label)); option.setTextColor(colors.ink); option.setMinHeight(Ui.dp(this, 48));
        option.setChecked(prefs.getBoolean(key, initial));
        option.setOnCheckedChangeListener((v, on) -> prefs.edit().putBoolean(key, on).apply());
        body.addView(option, Ui.lp(-1, -2));
    }

    private void stagePreferences(LinearLayout body, boolean clock) {
        if (clock) {
            body.addView(Ui.label(this, getString(R.string.core_clock_size)));
            android.widget.RadioGroup sizes = new android.widget.RadioGroup(this);
            sizes.setOrientation(LinearLayout.HORIZONTAL);
            int[] options = {72, 96, 128};
            int[] labels = {R.string.core_text_small, R.string.core_text_normal, R.string.core_text_large};
            for (int i = 0; i < options.length; i++) {
                int value = options[i];
                android.widget.RadioButton b = new android.widget.RadioButton(this);
                b.setId(View.generateViewId()); b.setText(labels[i]); b.setTextColor(colors.ink);
                sizes.addView(b, new android.widget.RadioGroup.LayoutParams(0, Ui.dp(this, 46), 1));
                b.setChecked(value == prefs.getInt("clockSize", 96));
                b.setOnClickListener(v -> prefs.edit().putInt("clockSize", value).apply());
            }
            body.addView(sizes);
            stageSwitch(body, R.string.core_clock_minimal, "clockOnly", false);
            stageSwitch(body, R.string.core_clock_lyrics, "clockLyric", true);
            stageSwitch(body, R.string.core_clock_artist, "clockArtist", true);
            stageSwitch(body, R.string.core_clock_hide, "autoHide", true);
            styleSlider(body, R.string.core_clock_delay, prefs.getInt("hideSeconds", 4), 2, 12, 1, n -> prefs.edit().putInt("hideSeconds", n).apply());
            stageSwitch(body, R.string.core_clock_dim, "dim", true);
            styleSlider(body, R.string.core_clock_time, prefs.getInt("dimSeconds", 12), 5, 60, 1, n -> prefs.edit().putInt("dimSeconds", n).apply());
            body.addView(Ui.muted(this, getString(R.string.core_clock_notice), 13));
        } else {
            body.addView(Ui.label(this, getString(R.string.core_stage_plain)));
            stageSwitch(body, R.string.core_stage_move, "moveLines", true);
            stageSwitch(body, R.string.core_stage_dense, "softDense", true);
        }
        body.addView(Ui.muted(this, getString(R.string.core_stage_hide_note), 13));
    }

    private void showStageOptions() {
        StagePane pane = stagePane;
        if (pane == null) return;
        boolean clock = "clock".equals(currentScreen);
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout body = Ui.card(this, 24);
        body.addView(Ui.title(this, getString(clock ? R.string.core_night_settings : R.string.core_stage_style), 19));
        stagePreferences(body, clock);
        ScrollView holder = new ScrollView(this); holder.addView(body); dialog.setContentView(holder);
        android.view.Window window = dialog.getWindow(); if (window == null) return;
        window.setGravity(Gravity.BOTTOM); window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        dialog.setOnDismissListener(d -> {
            if (stagePane == pane && active == this) { renderImmersive(); pane.options(false); }
        });
        pane.options(true); dialog.setCanceledOnTouchOutside(true); dialog.show();
        int w = Math.min(Ui.dp(this, 600), windowLayer.getWidth());
        holder.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((int)(windowLayer.getHeight() * .66), View.MeasureSpec.AT_MOST));
        window.setLayout(w, holder.getMeasuredHeight());
    }

    private Entry currentTrack() { return currentIndex >= 0 && currentIndex < queue.size() ? queue.get(currentIndex) : null; }

    private void cycleMode() {
        String[] modes = {"sequence", "loop", "single", "shuffle"};
        String[] labels = {"顺序", "列表循环", "单曲循环", "随机"};
        int idx = 0; for (int i = 0; i < modes.length; i++) if (modes[i].equals(playMode)) idx = i;
        idx = (idx + 1) % modes.length; playMode = modes[idx]; singleNext = false;
        if ("shuffle".equals(playMode)) playbackOrder.shuffle(queue.size(), currentIndex);
        saveQueue(); updateMediaState("playing".equals(playbackPhase)); setStatus("播放模式：" + labels[idx]); render();
    }
    private String playMode = "sequence";

    private void playRelative(int delta) {
        if (queue.isEmpty()) return;
        int next = playbackOrder.target(playMode, queue.size(), currentIndex, delta);
        if (next >= 0) playAt(next);
    }

    private void togglePlayback() {
        if (playbackDeadline.pending()) { pausePlayback(); return; }
        if (media == null) { if (currentIndex >= 0) playAt(currentIndex); else setStatus("请先从列表选择歌曲"); return; }
        if (!playerReady) { setStatus("正在准备播放，请稍候"); return; }
        if (media.isPlaying()) pausePlayback(); else resumePlayback();
    }
    private void pausePlayback() {
        if (playbackDeadline.pending()) {
            releasePlayer(); PlaybackService.stop(this);
            setStatus("已暂停"); publishWidget(); render(); return;
        }
        if (media != null && playerReady && media.isPlaying()) {
            flushListening();
            if (fadeAudio) { try { media.setVolume(0.3f, 0.3f); } catch (Exception ignored) {} }
            media.pause(); playbackPhase = "paused"; refreshPlaybackPosition(false);
            updateMediaState(false); publishWidget(); saveQueue(); render(); setStatus("已暂停");
            playbackProgress.anchor(media.getCurrentPosition(), SystemClock.elapsedRealtime(), false);
            main.removeCallbacks(progressTicker);
            Entry current = currentTrack();
            PlaybackService.update(this, current == null ? "云享社" : current.title,
                current == null ? "已暂停" : current.subtitle, false);
        }
    }
    private void resumePlayback() {
        if (playbackDeadline.pending()) return;
        if (playbackCompleted && currentIndex >= 0) { playAt(currentIndex); return; }
        if (media != null && playerReady) {
            if (media.isPlaying()) return;
            playbackProgress.anchor(media.getCurrentPosition(), SystemClock.elapsedRealtime(), true);
            media.start(); playbackPhase = "playing"; refreshPlaybackPosition(false);
            updateMediaState(true); publishWidget(); saveQueue(); render(); setStatus("正在播放");
            main.removeCallbacks(progressTicker); main.post(progressTicker);
            Entry current = currentTrack();
            PlaybackService.update(this, current == null ? "云享社" : current.title,
                current == null ? "正在播放" : current.subtitle, true);
        } else if (media == null && currentIndex >= 0) playAt(currentIndex);
    }

    private void seekTo(long ms) {
        long target = Math.min(Integer.MAX_VALUE, Math.max(0, ms));
        if (currentDuration > 0) target = Math.min(target, currentDuration);
        if (lyricsPane != null) lyricsPane.preview(target);
        if (media != null && playerReady) {
            flushListening(); seeking = true; playbackProgress.reset();
            if (playbackCompleted && currentTrack() != null) {
                // A completed renderer is rebuilt with a new listening ticket on resume.
                // Carry the user's seek through that rebuild instead of silently starting at zero.
                pendingSeekKey = currentTrack().identity(); pendingSeekMs = target; pendingSeekIndex = currentIndex;
            }
            if ("ended".equals(playbackPhase)) playbackPhase = "paused";
            media.seekTo((int) target);
        } else if (lyricsPane != null) {
            lyricsPane.clearPreview();
        }
    }

    private void releasePlayer() {
        flushListening();
        String previousPhase = playbackPhase;
        clearDeadline(); playbackHint = "";
        if (resolving != null) { resolving.cancel(true); resolving = null; }
        playbackGeneration++; lyricRequest++; playbackPhase = "paused";
        main.removeCallbacks(progressTicker);
        playerReady = false; playbackCompleted = false; seeking = false; playingEntry = null;
        playbackProgress.reset();
        if (equalizer != null) { try { equalizer.release(); } catch (Exception ignored) {} equalizer = null; }
        if (media != null) {
            MediaPlayer old = media; media = null;
            old.setOnPreparedListener(null); old.setOnCompletionListener(null); old.setOnSeekCompleteListener(null);
            old.setOnErrorListener(null);
            if ("loading".equals(previousPhase)) resolver.execute(old::release); else old.release();
        }
        updateLyricsPane();
        updateMediaState(false);
    }

    private void updateMediaState(boolean playing) {
        if (mediaSession == null) return;
        long pos = 0; try { if (media != null && playerReady) pos = media.getCurrentPosition(); } catch (Exception ignored) {}
        int state = currentTrack() == null ? PlaybackState.STATE_STOPPED : "loading".equals(playbackPhase) ? PlaybackState.STATE_BUFFERING
            : "failed".equals(playbackPhase) ? PlaybackState.STATE_ERROR : "ended".equals(playbackPhase) ? PlaybackState.STATE_STOPPED
            : playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED;
        long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP;
        if (canStep(1)) actions |= PlaybackState.ACTION_SKIP_TO_NEXT;
        if (canStep(-1)) actions |= PlaybackState.ACTION_SKIP_TO_PREVIOUS;
        if (playerReady && currentDuration > 0) actions |= PlaybackState.ACTION_SEEK_TO;
        PlaybackState.Builder status = new PlaybackState.Builder().setActions(actions)
            .setState(state, pos, state == PlaybackState.STATE_PLAYING ? 1f : 0f);
        if (currentTrack() != null) status.addCustomAction("zone.yby.edgemusic.MODE", modeText(), R.drawable.playback_mode);
        if (state == PlaybackState.STATE_ERROR) status.setErrorMessage(playbackHint);
        try { mediaSession.setPlaybackState(status.build()); }
        catch (RuntimeException ignored) { /* A dead system session must not interrupt local playback. */ }
    }

    private void toggleHeart(Entry track) {
        toggleHeart(track, null);
    }

    private void toggleHeart(Entry track, View heart) {
        if (track == null) return;
        if (!availableSource(track)) { setStatus("来源已更换，请从当前服务重新选择"); return; }
        final String heartKey = track.identity();
        if (!pendingHearts.add(heartKey)) { setStatus(getString(R.string.core_heart_busy)); return; }
        boolean wanted = !hearts.contains(heartKey);
        publishWidget(); render();
        final Entry target = track;
        final String endpoint = omspEndpoint, token = omspToken, credential = cookie;
        pool.execute(() -> {
            boolean ok = false; String error = "";
            try {
                if ("netease".equals(target.provider)) {
                    JSONObject row = new NetEaseClient(credential).like(target.id, wanted);
                    ok = row.optInt("code", 200) == 200;
                } else if ("omsp".equals(target.provider) && OmspClient.validEndpoint(endpoint)) {
                    new OmspClient(endpoint, token).favorite(target.id, wanted);
                    ok = true;
                }
            } catch (Exception e) { error = NetEaseAuth.safeCode(e); }
            final boolean success = ok; final String reason = error;
            main.post(() -> {
                pendingHearts.remove(heartKey);
                if (active != this || !availableSource(target)) return;
                if (!success) {
                    setStatus(getString(R.string.core_heart_error) + (reason.isEmpty() ? "" : "（" + reason + "）"));
                } else {
                    if (wanted) {
                        hearts.add(heartKey);
                        if (particles && !reduceMotion && heart != null && heart.isShown())
                            PlayerMotion.burst(windowLayer, heart, colors.accent, particleCount, 104);
                    } else hearts.remove(heartKey);
                    saveState(); setStatus(getString(wanted ? R.string.core_heart_added : R.string.core_heart_removed));
                }
                publishWidget(); render();
            });
        });
    }

    private void resolveAndDownload(final Entry track) {
        if (!availableSource(track)) { setStatus("来源已更换，请从当前服务重新选择"); return; }
        setStatus("正在准备下载");
        final StreamRequest request = streamRequest(track);
        pool.execute(() -> {
            String url = "";
            try { url = new StreamResolver(request).url; } catch (Exception ignored) { }
            final String result = url;
            main.post(() -> { if (!availableSource(track) || result.isEmpty()) setStatus("该歌曲暂无可下载地址"); else downloadUrl(track, result); });
        });
    }

    private void downloadCurrent(Entry track) {
        if (track == null) return;
        resolveAndDownload(track);
    }

    private void downloadUrl(Entry track, String url) {
        try {
            String name = (track.title + " - " + track.subtitle).replaceAll("[^\\p{L}\\p{N}._ -]", "_");
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle(track.title); request.setDescription("云享社离线下载");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            if (Build.VERSION.SDK_INT >= 24) request.setAllowedOverMetered(true);
            request.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_MUSIC, name + ".mp3");
            DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            if (manager == null) { setStatus("下载服务不可用"); return; }
            long downloadId = manager.enqueue(request);
            if (downloadId < 0) { setStatus("下载失败：无法加入队列"); return; }
            OfflineDownload.putPending(pendingDownloads, downloadId, track);
            saveState();
            setStatus("已加入下载队列");
            render();
        } catch (Exception e) { setStatus("下载失败：" + e.getMessage()); }
    }

    private void registerDownloadReceiver() {
        if (downloadReceiver != null) return;
        downloadReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                if (intent == null || !DownloadManager.ACTION_DOWNLOAD_COMPLETE.equals(intent.getAction())) return;
                long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                if (id >= 0) handleDownloadComplete(id);
            }
        };
        IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        try {
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(downloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(downloadReceiver, filter);
        } catch (Exception e) {
            downloadReceiver = null;
        }
    }

    private void handleDownloadComplete(long downloadId) {
        Entry source = pendingDownloads.get(downloadId);
        if (source == null) return; // Already imported, cancelled, or unrelated to this app.
        startDownloadImport(downloadId, source);
    }

    /** Imports tasks that completed while the Activity was stopped or the process was gone. */
    private void reconcileDownloads() {
        if (pendingDownloads.isEmpty()) return;
        List<Long> ids = new ArrayList<>(pendingDownloads.keySet());
        for (Long id : ids) {
            if (id == null) continue;
            Entry source = pendingDownloads.get(id);
            if (source != null) startDownloadImport(id, source);
        }
    }

    private void startDownloadImport(final long downloadId, final Entry source) {
        if (!importingDownloads.add(downloadId)) return;
        if (isFinishing() || isDestroyed()) { importingDownloads.remove(downloadId); return; }
        final DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        try {
            pool.execute(() -> {
                final OfflineImport.Task task = OfflineImport.query(manager, downloadId);
                main.post(() -> finishDownloadImport(downloadId, source, task));
            });
        } catch (Exception e) {
            importingDownloads.remove(downloadId);
        }
    }

    private void finishDownloadImport(final long downloadId, final Entry source, final OfflineImport.Task task) {
        importingDownloads.remove(downloadId);
        if (isFinishing() || isDestroyed()) return;
        // Cancelled or already imported while the query was in flight.
        if (!pendingDownloads.containsKey(downloadId)) return;
        // Query unavailable: keep the mapping so the next resume can try again.
        if (task == null) return;
        if (!task.found) {
            OfflineDownload.removePending(pendingDownloads, downloadId);
            saveState();
            return;
        }
        if (task.status == DownloadManager.STATUS_SUCCESSFUL) {
            if (task.localUri.isEmpty()) {
                OfflineDownload.removePending(pendingDownloads, downloadId);
                saveState();
                setStatus("下载完成但无法读取本地文件");
                if ("offline".equals(currentScreen)) render();
                return;
            }
            Entry local = OfflineDownload.localEntry(downloadId, task.localUri, source);
            Entry existing = localTracks.get(local.id);
            if (existing == null) localTracks.put(local.id, local);
            else local = existing;
            OfflineDownload.removePending(pendingDownloads, downloadId);
            saveState();
            if (existing == null) {
                setStatus("已下载并导入本地：" + local.title);
                if ("offline".equals(currentScreen)) render();
                startOfflineLyrics(local, source);
                startOfflineCover(local, source);
            }
            return;
        }
        if (task.status == DownloadManager.STATUS_FAILED) {
            OfflineDownload.removePending(pendingDownloads, downloadId);
            saveState();
            setStatus("下载失败，未导入本地");
            if ("offline".equals(currentScreen)) render();
        }
        // Pending/running/paused tasks keep their mapping; a later event or resume finishes them.
    }

    private void startOfflineLyrics(final Entry local, final Entry source) {
        if (!"netease".equals(source.provider) && !"omsp".equals(source.provider)) return;
        final StreamRequest request;
        try { request = streamRequest(source); } catch (Exception e) { return; }
        try {
            pool.execute(() -> {
                boolean written = false;
                try { written = OfflineImport.writeLyrics(lyricFiles, local, source, request); } catch (Exception ignored) { }
                if (!written) return;
                main.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (sameLyricTrack(local, currentTrack())) fetchLyrics(currentTrack());
                });
            });
        } catch (Exception ignored) { }
    }

    private void startOfflineCover(final Entry local, final Entry source) {
        if (source == null || source.cover == null || source.cover.isEmpty()) return;
        Ui.requestCover(source.cover, 480, bitmap -> {
            if (bitmap == null || isFinishing() || isDestroyed()) return;
            if (!localTracks.containsKey(local.id)) return;
            final java.io.File filesDir = getFilesDir();
            try {
                pool.execute(() -> {
                    final java.io.File saved = OfflineImport.saveCover(filesDir, local.id, bitmap);
                    if (saved == null) return;
                    final String uri = OfflineDownload.fileUri(saved);
                    main.post(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        Entry current = localTracks.get(local.id);
                        if (current == null) { saved.delete(); return; }
                        current.cover = uri;
                        saveState();
                        if ("offline".equals(currentScreen)) render();
                    });
                });
            } catch (Exception ignored) { }
        });
    }

    private void showInfo(String title, String message) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("确定", null).show();
    }

    @Override protected void onDestroy() {
        stopLyricTicker();
        if (downloadReceiver != null) {
            try { unregisterReceiver(downloadReceiver); } catch (Exception ignored) { }
            downloadReceiver = null;
        }
        artRevision++; artWorker.shutdownNow();
        if (active == this) {
            NowPlayingWidget.trackChanged();
            NowPlayingWidget.update(this, "", "", "", null, false, false, false);
        }
        if (active == this) active = null;
        if (loginSheet != null) loginSheet.dismiss();
        playbackGeneration++; searchGeneration++; detailGeneration++; feedGeneration++;
        saveQueue(); stopRhythmVisualizer(); releasePlayer();
        if (lyricsPane != null) { lyricsPane.release(); lyricsPane = null; }
        if (mediaSession != null) { mediaSession.setActive(false); mediaSession.release(); mediaSession = null; }
        main.removeCallbacksAndMessages(null);
        PlaybackService.setCommands(null); PlaybackService.stop(this); pool.shutdownNow(); resolver.shutdown(); super.onDestroy();
    }
}

package zone.yby.edgemusic;

/** Pure geometry and gesture rules extracted from MusicPage/DiscArt. No Android dependency. */
public final class ArtworkRules {
    public static final float MAX_ART_DP = 392f;
    public static final float ART_BOTTOM_INSET_DP = 16f;
    public static final float NEIGHBOR_MARGIN_DP = 102f;
    public static final float NO_NEIGHBOR_MARGIN_DP = 16f;
    public static final float NEIGHBOR_MIN_WIDTH_DP = 270f;
    public static final float NEIGHBOR_MIN_HEIGHT_DP = 100f;
    public static final float NEIGHBOR_WIDTH_DP = 44f;
    public static final float NEIGHBOR_HEIGHT_DP = 48f;
    public static final float NEIGHBOR_ROW_MAX_DP = 504f;
    public static final float THUMB_SIZE_DP = 38f;
    public static final float THUMB_RADIUS_DP = 11f;
    public static final float THUMB_ALPHA = .75f;
    public static final int THUMB_PIXELS = 160, COVER_PIXELS = 800;
    public static final float SHADOW_RADIUS_DP = 16f, SHADOW_OFFSET_DP = 7f;
    public static final int SHADOW_COLOR = 0x36000000;
    public static final float ENTER_SCALE = .94f, ENTER_Y_DP = 8f;
    public static final long SLOW_MS = 300L; // SparkUI 1.3.0 SparkMotion.durationSlow
    public static final float GESTURE_THRESHOLD_DP = 32f;
    public static final float RECORD_IMAGE_PERCENT = 65f;
    public static final long ROTATION_PERIOD_MS = 30000L;
    public static final float PAUSED_SCALE = 0.92f;
    public static final float CENTER_HOLE_DP = 16f;
    public static final float CENTER_HOLE_BORDER_DP = 4f;
    public static final int RING_COUNT = 7;
    private static final int[] RING_PERCENT = {95, 91, 87, 83, 79, 75, 71};

    private ArtworkRules() { }

    /**
     * Adjacent-cover thumbnails were removed from the player. Kept for source compatibility:
     * the cover always uses the no-neighbor layout, regardless of the requested configuration.
     */
    public static boolean showNeighbors(float widthDp, float heightDp, boolean configured) {
        return false;
    }

    public static float artMargin(float widthDp, float heightDp, boolean neighbors) {
        return showNeighbors(widthDp, heightDp, neighbors) ? NEIGHBOR_MARGIN_DP : NO_NEIGHBOR_MARGIN_DP;
    }

    /** The caller owns the weight-1 remaining height; no fixed player-art height is assumed. */
    public static float artSize(float widthDp, float heightDp, boolean neighbors) {
        float margin = artMargin(widthDp, heightDp, neighbors);
        return Math.max(1f, Math.min(MAX_ART_DP,
                Math.min(widthDp - margin, heightDp - ART_BOTTOM_INSET_DP)));
    }

    /** A weight-1 Android child may temporarily have no space. Do not draw outside that slot. */
    public static int artPixels(int width, int height, float density, boolean neighbors) {
        int limit = Math.min(width, height);
        if (limit <= 0) return 0;
        return Math.min(limit, Math.max(1, Math.round(density * artSize(width / density, height / density, neighbors))));
    }

    public static int labelPixels(int side, boolean record) {
        return record && side > 0 ? Math.max(1, Math.round(rotatingImageSize(side))) : side;
    }

    public static float pausedScale(boolean paused) { return paused ? PAUSED_SCALE : 1f; }

    public static float rotatingImageSize(float artSizeDp) {
        return Math.max(0f, artSizeDp) * RECORD_IMAGE_PERCENT / 100f;
    }

    public static float ringDiameter(float artSizeDp, int index) {
        if (index < 0 || index >= RING_PERCENT.length) throw new IllegalArgumentException("ring index");
        return Math.max(0f, artSizeDp) * RING_PERCENT[index] / 100f;
    }

    public static int ringPercent(int index) {
        if (index < 0 || index >= RING_PERCENT.length) throw new IllegalArgumentException("ring index");
        return RING_PERCENT[index];
    }

    /** MusicPage's pan recognizer starts at 32vp. StageLayout decides the action at release. */
    public static boolean recognizedPan(double dxDp, double dyDp) {
        return Math.abs(dxDp) <= Double.MAX_VALUE && Math.abs(dyDp) <= Double.MAX_VALUE
                && Math.hypot(dxDp, dyDp) >= GESTURE_THRESHOLD_DP;
    }

    /** Horizontal subset of StageLayout.coverAction. The full action depends on pane state. */
    public static String swipeAction(float dxDp, float dyDp) {
        if (!recognizedPan(dxDp, dyDp)) return "";
        if (Math.abs(dxDp) < 55 || Math.abs(dxDp) <= Math.abs(dyDp) * 1.25) return "";
        return dxDp > 0f ? "previous" : "next";
    }

    public static float neighborInset(float widthDp) {
        return Math.max(0, widthDp - NEIGHBOR_ROW_MAX_DP) / 2f;
    }

    /** No previous/next thumbnail hit regions remain; always returns 0. */
    public static int neighborStep(float xDp, float yDp, float widthDp, float heightDp,
                                   boolean configured, boolean hasPrevious, boolean hasNext) {
        return 0;
    }

    /** URL-keyed ForEach: changing playback state or track metadata alone keeps the disc. */
    public static final class Binding {
        private String source;
        private boolean record, loading, full;
        private long generation;

        public boolean matches(String url) { return source != null && source.equals(url); }

        public boolean bind(String url, boolean disc) {
            String key = url == null ? "" : url;
            boolean same = matches(key);
            if (same && disc == record) return false;
            if (!same) full = false;
            source = key;
            record = disc;
            loading = false;
            generation++;
            return true;
        }

        public long ticket() { return generation; }
        public boolean current(long ticket) { return generation != 0 && generation == ticket; }

        /** Zero means no work. Each retry gets a fresh ticket, even for the same URL. */
        public long request() {
            if (source == null || source.isEmpty() || loading || full) return 0;
            loading = true;
            return ++generation;
        }

        public boolean complete(long ticket, boolean success) {
            if (!loading || !current(ticket)) return false;
            loading = false;
            full = success;
            return true;
        }

        public boolean allowsPreview(String url) {
            return !full && matches(url) && !source.isEmpty();
        }

        public boolean hasFullImage(String url) {
            return full && matches(url);
        }
    }

    public static boolean spin(boolean record, boolean requested, boolean paused,
                               boolean visible, boolean reduced) {
        return record && requested && !paused && visible && !reduced;
    }

    /**
     * What changes when the bound cover URL or the square/disc style changes.
     * Core keys DiscArt by URL: entering disc style always starts a fresh 0 degree rotation,
     * while the square branch enters with SparkAnim.enter(player slow) when the same cover
     * leaves disc style. A URL change keeps the original square-to-square outgoing image and
     * lets the new picture trigger its own entrance.
     */
    public static final class Transition {
        /** Disc rotation must restart at 0 degrees. */
        public final boolean angleReset;
        /** The old bitmap/label is no longer the current URL and must be dropped. */
        public final boolean discardImage;
        /** A visible square can hand its old bitmap to the outgoing layer. */
        public final boolean outgoingSquare;
        /** The same, already-loaded square must replay the slow entrance animation. */
        public final boolean enterSquare;

        private Transition(boolean angleReset, boolean discardImage, boolean outgoingSquare,
                           boolean enterSquare) {
            this.angleReset = angleReset;
            this.discardImage = discardImage;
            this.outgoingSquare = outgoingSquare;
            this.enterSquare = enterSquare;
        }
    }

    public static Transition transition(boolean sourceChanged, boolean oldRecord, boolean record,
                                        boolean animate, boolean visible) {
        boolean angleReset = sourceChanged || (!oldRecord && record);
        boolean discardImage = sourceChanged;
        boolean outgoingSquare = sourceChanged && !record && !oldRecord && animate && visible;
        boolean enterSquare = !sourceChanged && oldRecord && !record && animate && visible;
        return new Transition(angleReset, discardImage, outgoingSquare, enterSquare);
    }

    public static float rotationAngle(float startDegrees, long elapsedMs) {
        if (elapsedMs <= 0L) return normalizeAngle(startDegrees);
        return normalizeAngle(startDegrees + (elapsedMs % ROTATION_PERIOD_MS) * 360f / ROTATION_PERIOD_MS);
    }

    public static float normalizeAngle(float degrees) {
        if (Float.isNaN(degrees) || Float.isInfinite(degrees)) return 0f;
        float result = degrees % 360f;
        return result < 0f ? result + 360f : result;
    }
}

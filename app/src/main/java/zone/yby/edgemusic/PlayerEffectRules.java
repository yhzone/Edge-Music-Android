package zone.yby.edgemusic;

/** Pure timing and scaling rules shared by PlayerMotion and PlayerBackdrop (Core / SparkUI 1.3.0). */
final class PlayerEffectRules {
    /** SparkUI buttons switch pressed scale instantly; the spec has no tween for it. */
    static final int PRESS_MS = 0;
    /** Core's stageBackdrop gradient is a constant 0.14 opacity layer, never animated. */
    static final float BACKDROP_GRADIENT = 1f;
    static final float BLUR_REFERENCE_DP = 720f;

    private PlayerEffectRules() { }

    /** Shared-axis incoming page opacity always uses the entering interval, snapshot or not. */
    static float axisEnterAlpha(float time) {
        return MotionRules.segment(time, true);
    }

    static int pressDuration(boolean reduced) {
        return reduced ? 0 : PRESS_MS;
    }

    static float pressScale(boolean square) {
        return square ? .94f : .97f;
    }

    /** The gradient layer appears only behind an expanded player, never over the stage. */
    static float backdropGradientAlpha(boolean expanded, boolean stage) {
        return expanded && !stage ? BACKDROP_GRADIENT : 0f;
    }

    /** Incoming cover: stage enters normal, expanded player slow, collapse fast. */
    static int backdropEnterDuration(boolean stage, boolean expanded) {
        return stage ? MotionRules.NORMAL : expanded ? MotionRules.SLOW : MotionRules.FAST;
    }

    /** Outgoing cover: the stage layer leaves fast, the player backdrop leaves slow. */
    static int backdropLeaveDuration(boolean previousStage) {
        return previousStage ? MotionRules.FAST : MotionRules.SLOW;
    }

    /** Blur radius in the downsampled cover bitmap for a blur expressed in display dp. */
    static int blurRadius(int blur, int side, float displayDp) {
        if (blur <= 0 || side <= 0) return 0;
        float size = displayDp > 0 ? displayDp : BLUR_REFERENCE_DP;
        return Math.max(1, Math.round(blur * side / size));
    }
}

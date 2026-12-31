package zone.yby.edgemusic;

/** Core LyricsPanel rhythm meter: five bars from treble, mids, bass, mids, treble. */
final class RhythmRules {
    private RhythmRules() { }

    static boolean active(boolean attached, boolean rhythm, boolean browsing, boolean foreground,
                          boolean hasLines, boolean playing) {
        return attached && rhythm && !browsing && foreground && hasLines && playing;
    }

    static float level(int index, float bass, float mids, float treble) {
        float value;
        switch (index) {
            case 0: case 4: value = treble; break;
            case 1: case 3: value = mids; break;
            case 2: value = bass; break;
            default: return 0;
        }
        return clamp(value);
    }

    static float heightDp(float level) {
        return 3f + clamp(level) * 17f;
    }

    static float opacity(float level) {
        return .46f + clamp(level) * .54f;
    }

    private static float clamp(float value) {
        return Float.isNaN(value) ? 0 : Math.max(0, Math.min(1, value));
    }
}

package zone.yby.edgemusic;

/** Pure permission rules for the lyrics rhythm switch. */
final class RhythmPermission {
    private RhythmPermission() { }

    /** A saved preference is effective only while the runtime recording permission is granted. */
    static boolean effective(boolean saved, boolean granted) {
        return saved && granted;
    }

    /** Turning the switch on without permission opens the system prompt; turning it off never does. */
    static boolean requestOnToggle(boolean enabled, boolean granted) {
        return !enabled && !granted;
    }

    /** A granted result enables the switch; a denial leaves it off. */
    static boolean enableAfterResult(boolean granted) {
        return granted;
    }

    static String deniedMessage() {
        return "需要录音权限才能开启律动歌词";
    }

    static String unsupportedMessage() {
        return "当前设备不支持音频频段";
    }
}

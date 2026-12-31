package zone.yby.edgemusic;

import java.util.Map;

/** Pure six-field boundary matching Libraries.words and Sidecars.cleanLyrics. */
public final class LyricSources {
    private LyricSources() { }

    public static LyricParser.LyricText fields(Map<String, ?> source) {
        LyricParser.LyricText text = new LyricParser.LyricText();
        text.normal = string(source, "normal");
        text.wordforword = string(source, "wordforword");
        text.wordTranslation = string(source, "wordTranslation");
        text.wordTransliteration = string(source, "wordTransliteration");
        text.translation = string(source, "translation");
        text.transliteration = string(source, "transliteration");
        return text;
    }

    public static LyricParser.LyricText netease(Map<String, ?> source) {
        LyricParser.LyricText text = new LyricParser.LyricText();
        text.normal = lyric(source, "lrc");
        text.wordforword = lyric(source, "yrc");
        text.translation = lyric(source, "tlyric");
        text.wordTranslation = lyric(source, "ytlrc");
        text.wordTransliteration = lyric(source, "yromalrc");
        text.transliteration = lyric(source, "romalrc");
        return text;
    }

    private static String lyric(Map<String, ?> source, String key) {
        Object nested = source == null ? null : source.get(key);
        if (!(nested instanceof Map<?, ?>)) return "";
        Object value = ((Map<?, ?>) nested).get("lyric");
        return value instanceof String ? (String) value : "";
    }

    private static String string(Map<String, ?> source, String key) {
        Object value = source == null ? null : source.get(key);
        return value instanceof String ? (String) value : "";
    }
}

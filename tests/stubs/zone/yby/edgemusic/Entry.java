package zone.yby.edgemusic;

/**
 * javac-only TEST STUB, never part of the Android application source set.
 * Fields, defaults, constructors and identity() copy the actual Android Entry.
 * JSON/Android methods are deliberately omitted. In particular artistNames is
 * a slash-separated String, not the string[] used by the HarmonyOS model, and
 * identity() retains Android's unescaped concatenation (including collisions).
 */
public final class Entry {
    public String provider = "netease";
    public String owner = "";
    public String kind = "songs";
    public String id = "";
    public String title = "";
    public String subtitle = "";
    public String cover = "";
    public String artistId = "";
    public String albumId = "";
    public String albumName = "";
    public String artistNames = "";
    public long duration = 0;
    public boolean playable = true;
    public String localPath = "";

    public Entry() {}
    public Entry(String provider, String owner, String kind, String id, String title, String subtitle) {
        this.provider = provider; this.owner = owner; this.kind = kind;
        this.id = id; this.title = title; this.subtitle = subtitle;
    }
    public String identity() {
        return "[" + provider + "," + owner + "," + kind + "," + id + "]";
    }
}

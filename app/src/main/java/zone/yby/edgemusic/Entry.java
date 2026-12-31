package zone.yby.edgemusic;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Mirrors Catalog.Entry in the HarmonyOS 3.5 project. */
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
    public String sourceLabel() {
        if ("local".equals(provider)) return "本地文件";
        if ("netease".equals(provider)) return "网易云";
        return owner.length() > 0 ? "OMSP" : "OMSP";
    }
    public boolean isSong() { return "songs".equals(kind); }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("provider", provider); o.put("owner", owner); o.put("kind", kind);
            o.put("id", id); o.put("title", title); o.put("subtitle", subtitle);
            o.put("cover", cover); o.put("artistId", artistId); o.put("albumId", albumId);
            o.put("albumName", albumName); o.put("artistNames", artistNames);
            o.put("duration", duration); o.put("playable", playable); o.put("localPath", localPath);
        } catch (Exception ignored) {}
        return o;
    }
    public static Entry fromJson(JSONObject o) {
        Entry e = new Entry();
        e.provider = o.optString("provider", "netease");
        e.owner = o.optString("owner", ""); e.kind = o.optString("kind", "songs");
        e.id = o.optString("id", ""); e.title = o.optString("title", "");
        e.subtitle = o.optString("subtitle", ""); e.cover = o.optString("cover", "");
        e.artistId = o.optString("artistId", ""); e.albumId = o.optString("albumId", "");
        e.albumName = o.optString("albumName", ""); e.artistNames = o.optString("artistNames", "");
        e.duration = o.optLong("duration", 0); e.playable = o.optBoolean("playable", true);
        e.localPath = o.optString("localPath", "");
        return e;
    }
    public static JSONArray toArray(List<Entry> list) {
        JSONArray a = new JSONArray();
        for (Entry e : list) a.put(e.toJson());
        return a;
    }
    public static List<Entry> fromArray(JSONArray a) {
        List<Entry> list = new ArrayList<>();
        if (a == null) return list;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) list.add(fromJson(o));
        }
        return list;
    }
}

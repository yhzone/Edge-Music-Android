package zone.yby.edgemusic;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Atomic queue snapshots, aligned with QueueStore in Core 3.5. */
public final class QueueStore {
    public static final class Snapshot {
        public List<Entry> tracks = new ArrayList<>();
        public int index = -1;
        public long position = 0;
        public String mode = "sequence";
        public List<Integer> order = new ArrayList<>();
    }
    private final File file;
    public QueueStore(File directory) { this.file = new File(directory, "queue-v1.json"); }
    public Snapshot read() {
        Snapshot s = new Snapshot();
        if (!file.exists()) return s;
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] bytes = new byte[(int) file.length()];
            int read = 0;
            while (read < bytes.length) { int n = in.read(bytes, read, bytes.length - read); if (n < 0) break; read += n; }
            JSONObject root = new JSONObject(new String(bytes, 0, read, StandardCharsets.UTF_8));
            s.index = root.optInt("index", -1);
            s.position = root.optLong("position", 0);
            s.mode = root.optString("mode", "sequence");
            JSONArray order = root.optJSONArray("order");
            if (order != null) for (int i = 0; i < order.length(); i++) {
                Object raw = order.opt(i);
                double n = raw instanceof Number ? ((Number) raw).doubleValue() : -1;
                s.order.add(Double.isFinite(n) && n >= 0 && n <= Integer.MAX_VALUE && n == Math.floor(n) ? (int) n : -1);
            }
            JSONArray rows = root.optJSONArray("tracks");
            if (rows != null) for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.optJSONObject(i);
                if (row != null) s.tracks.add(Entry.fromJson(row));
            }
        } catch (Exception ignored) {}
        return s;
    }
    public void write(List<Entry> tracks, int index, long position, String mode, List<Integer> order) {
        File temp = new File(file.getParentFile(), "queue-v1.json.tmp");
        try {
            JSONObject root = new JSONObject();
            root.put("version", 1); root.put("index", index); root.put("position", position);
            root.put("mode", mode); root.put("tracks", Entry.toArray(tracks));
            root.put("order", new JSONArray(order));
            byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8);
            try (FileOutputStream out = new FileOutputStream(temp)) { out.write(bytes); out.getFD().sync(); }
            // Android uses same-filesystem rename(2), which replaces the prior snapshot atomically.
            // Never delete the good snapshot before a replacement has been committed.
            if (!temp.renameTo(file)) throw new IllegalStateException("queue_rename");
        } catch (Exception ignored) {
            if (temp.exists()) temp.delete();
        }
    }
    public void clear() { if (file.exists()) file.delete(); }
}

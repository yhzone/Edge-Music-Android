package zone.yby.edgemusic;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Mapping.orderedTracks: preserve trackIds order and fill missing detail rows/covers. */
final class PlaylistRows {
    private PlaylistRows() { }

    static List<Entry> merge(List<Entry> inline, List<String> order, List<Entry> details) {
        Map<String, Entry> byId = new LinkedHashMap<>();
        if (inline != null) for (Entry row : inline) if (row != null) byId.put(row.id, row);
        if (details != null) for (Entry row : details) {
            if (row == null) continue;
            Entry existing = byId.get(row.id);
            if (existing == null) byId.put(row.id, row);
            else fill(existing, row);
        }
        if (order == null || order.isEmpty()) return inline == null ? new ArrayList<>() : new ArrayList<>(inline);
        List<Entry> result = new ArrayList<>();
        for (String id : order) {
            Entry row = byId.get(id);
            if (row != null) result.add(row);
        }
        return result;
    }

    private static void fill(Entry target, Entry source) {
        if (target.cover == null || target.cover.isEmpty()) target.cover = source.cover;
        if (target.title == null || target.title.isEmpty()) target.title = source.title;
        if (target.subtitle == null || target.subtitle.isEmpty()) target.subtitle = source.subtitle;
        if (target.artistNames == null || target.artistNames.isEmpty()) target.artistNames = source.artistNames;
        if (target.artistId == null || target.artistId.isEmpty()) target.artistId = source.artistId;
        if (target.albumName == null || target.albumName.isEmpty()) target.albumName = source.albumName;
        if (target.albumId == null || target.albumId.isEmpty()) target.albumId = source.albumId;
        if (target.duration <= 0) target.duration = source.duration;
    }
}

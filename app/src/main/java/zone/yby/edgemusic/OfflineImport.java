package zone.yby.edgemusic;

import android.app.DownloadManager;
import android.database.Cursor;
import android.graphics.Bitmap;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;

/** Android-side helpers for completing a DownloadManager import without touching the UI. */
final class OfflineImport {
    private OfflineImport() { }

    static final class Task {
        final boolean found;
        final int status;
        final String localUri;

        Task(boolean found, int status, String localUri) {
            this.found = found;
            this.status = status;
            this.localUri = localUri == null ? "" : localUri;
        }
    }

    /** null means the task could not be queried; callers keep the pending mapping for retry. */
    static Task query(DownloadManager manager, long downloadId) {
        if (manager == null) return null;
        Cursor cursor = null;
        try {
            cursor = manager.query(new DownloadManager.Query().setFilterById(downloadId));
            if (cursor == null) return null;
            if (!cursor.moveToFirst()) return new Task(false, 0, "");
            int status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            String localUri = "";
            int index = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI);
            if (index >= 0) {
                String value = cursor.getString(index);
                localUri = value == null ? "" : value;
            }
            return new Task(true, status, localUri);
        } catch (Exception ignored) {
            return null;
        } finally {
            if (cursor != null) try { cursor.close(); } catch (Exception ignored) { }
        }
    }

    /** Saves a downloaded cover into app-private storage; failure leaves the local cover empty. */
    static File saveCover(File filesDir, String localId, Bitmap bitmap) {
        if (filesDir == null || localId == null || localId.isEmpty() || bitmap == null) return null;
        File target = OfflineDownload.coverFile(filesDir, localId);
        if (target == null) return null;
        File directory = target.getParentFile();
        if (directory == null) return null;
        File temporary = null;
        try {
            if (!directory.isDirectory() && !directory.mkdirs()) return null;
            temporary = File.createTempFile("cover-", ".tmp", directory);
            try (FileOutputStream stream = new FileOutputStream(temporary)) {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)) return null;
                stream.getFD().sync();
            }
            if (!temporary.renameTo(target)) return null;
            temporary = null;
            return target;
        } catch (Exception ignored) {
            return null;
        } finally {
            if (temporary != null && temporary.exists()) temporary.delete();
        }
    }

    /**
     * Fetches lyrics for the original remote entry and writes them under the local entry key.
     * Returns false on any failure so audio import never depends on lyrics.
     */
    static boolean writeLyrics(LyricFiles files, Entry local, Entry source, StreamRequest request) {
        if (files == null || local == null || source == null || request == null) return false;
        try {
            LyricParser.LyricText text;
            if ("netease".equals(source.provider)) {
                request.validate();
                JSONObject lrc = new NetEaseClient(request.credential).lyrics(source.id);
                if (lrc == null) return false;
                if (lrc.has("code") && lrc.optInt("code") != 200) return false;
                text = OfflineDownload.neteaseLyrics(lrc);
            } else if ("omsp".equals(source.provider)) {
                OmspClient client = new OmspClient(request.endpoint, request.credential);
                String uid = request.serviceUid(() -> client.status(request.credential).opt("id"));
                JSONObject row = client.detailRow(source.id, uid, request.bitrate());
                if (row == null) return false;
                JSONObject meta = row.optJSONObject("meta");
                if (meta == null) meta = row;
                text = OfflineDownload.omspLyrics(meta.optJSONObject("lyric"));
            } else {
                return false;
            }
            if (!OfflineDownload.hasLyrics(text)) return false;
            String[] target = OfflineDownload.lyricTarget(local);
            files.writeWords(target[0], target[1], target[2], target[3], OfflineDownload.lyricFields(text));
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }
}

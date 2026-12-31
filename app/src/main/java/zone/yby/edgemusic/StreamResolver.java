package zone.yby.edgemusic;

import org.json.JSONObject;

/** Resolve a single remote selection. No guessing a provider, falling back to a guest or following API redirects. */
final class StreamResolver {
    final String url;
    final String artwork;
    final int bitrate;
    final JSONObject lyric;
    StreamResolver(StreamRequest request) throws Exception {
        request.validate();
        if ("omsp".equals(request.provider)) {
            OmspClient client = new OmspClient(request.endpoint, request.credential);
            String uid = request.serviceUid(() -> client.status(request.credential).opt("id"));
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
            JSONObject row = client.detailRow(request.id, uid, request.bitrate());
            JSONObject meta = row.optJSONObject("meta");
            if (meta == null) meta = row;
            url = StreamRequest.mediaUrl(meta.opt("url"), !meta.isNull("freeTrialInfo") && !Boolean.FALSE.equals(meta.opt("freeTrialInfo")));
            artwork = OmspClient.detailCover(row, request.id);
            lyric = meta.optJSONObject("lyric");
            double reported = meta.optDouble("bitrate", meta.optDouble("br", 0));
            bitrate = reported > 0 && reported <= Integer.MAX_VALUE && reported == Math.floor(reported) ? (int)reported : 0;
        } else if ("netease".equals(request.provider)) {
            NetEaseClient client = new NetEaseClient(request.credential);
            url = client.playbackUrl(request.id, request.level);
            bitrate = client.playbackBitrate();
            artwork = "";
            lyric = null;
        } else throw new NetEaseAuth.Failure("INVALID_SOURCE");
    }
}

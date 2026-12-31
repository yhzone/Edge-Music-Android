package zone.yby.edgemusic;

/** One main-thread selection. Combine independently arriving stream metadata and image failure. */
final class ArtworkRecovery {
    final String initial;
    private boolean waiting, missing, used;
    private String candidate = "";
    ArtworkRecovery(String source, boolean waitForDetail) {
        initial = source; missing = source.isEmpty(); waiting = waitForDetail;
    }
    void detail(String cover) { waiting = false; candidate = cover; }
    void failed() { missing = true; }
    // Empty = wait or finished. Null = one optional metadata lookup. Otherwise use the existing reply.
    String take(boolean haveImage) {
        if (used || !missing || waiting || haveImage) return "";
        used = true;
        return candidate.isEmpty() || candidate.equals(initial) ? null : candidate;
    }
}

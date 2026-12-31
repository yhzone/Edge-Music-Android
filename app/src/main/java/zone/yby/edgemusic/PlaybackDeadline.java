package zone.yby.edgemusic;

/** Main-thread guard. A removed timer must stay harmless even if already dequeued. */
final class PlaybackDeadline {
    private Runnable active;
    boolean pending() { return active != null; }
    Runnable clear() {
        Runnable previous = active;
        active = null;
        return previous;
    }
    Runnable arm(Runnable onTimeout) {
        active = new Runnable() {
            @Override public void run() {
                if (active != this) return;
                active = null;
                onTimeout.run();
            }
        };
        return active;
    }
}

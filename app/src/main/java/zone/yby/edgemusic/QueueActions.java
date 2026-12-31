package zone.yby.edgemusic;

import java.util.ArrayList;
import java.util.List;

/** Mutation rules shared by list playback and the "play next" action. */
public final class QueueActions {
    private QueueActions() {}
    public interface Key<T> { String of(T value); }

    public static <T> void replace(List<T> target, List<T> source) {
        List<T> snapshot = new ArrayList<>(source);
        target.clear();
        target.addAll(snapshot);
    }

    public static <T> int playNext(List<T> queue, int current, T item, Key<T> key) {
        if (current < -1 || current >= queue.size()) current = -1;
        String wanted = key.of(item);
        for (int i = queue.size() - 1; i >= 0; i--) {
            // Scheduling the active song must not delete the renderer's current item.
            if (i != current && wanted.equals(key.of(queue.get(i)))) {
                queue.remove(i);
                if (i < current) current--;
            }
        }
        queue.add(current + 1, item);
        return current;
    }
}

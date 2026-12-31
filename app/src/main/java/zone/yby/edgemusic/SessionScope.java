package zone.yby.edgemusic;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Account-scope rules for persisted library state, aligned with Core MusicModel.changed:
 * a login creates a new scope, invalidating a queue that still references the old scope and
 * hiding remote history/playlists from every other account while keeping local entries.
 */
final class SessionScope {
    private SessionScope() { }

    /** Core clears the whole transport when any queued item still belongs to the previous scope. */
    static boolean invalidatesQueue(String provider, String previousScope, Iterable<Entry> queue) {
        if (provider == null || provider.isEmpty() || queue == null) return false;
        String previous = previousScope == null ? "" : previousScope;
        for (Entry item : queue) {
            String owner = item == null || item.owner == null ? "" : item.owner;
            if (item != null && provider.equals(item.provider) && previous.equals(owner)) return true;
        }
        return false;
    }

    /** Local entries and other providers always survive; this provider keeps only the current scope. */
    static boolean retains(Entry entry, String provider, String currentScope) {
        if (entry == null) return false;
        if ("local".equals(entry.provider)) return true;
        if (provider == null || !provider.equals(entry.provider)) return true;
        return currentScope != null && currentScope.equals(entry.owner);
    }

    /** Removes stale remote entries in place and returns them so callers can prune dependent state. */
    static List<Entry> retainForScope(List<Entry> entries, String provider, String currentScope) {
        List<Entry> removed = new ArrayList<>();
        if (entries == null) return removed;
        Iterator<Entry> iterator = entries.iterator();
        while (iterator.hasNext()) {
            Entry entry = iterator.next();
            if (retains(entry, provider, currentScope)) continue;
            iterator.remove();
            if (entry != null) removed.add(entry);
        }
        return removed;
    }

    /**
     * Core QueueStore.restore refuses the whole snapshot when any remote entry no longer
     * matches a connected source scope. Local entries impose no constraint.
     */
    static boolean queueRestorable(Iterable<Entry> queue, String directScope, boolean directConnected,
                                   String serviceScope, boolean serviceConnected) {
        if (queue == null) return true;
        for (Entry item : queue) {
            if (item == null) return false;
            if ("netease".equals(item.provider)) {
                if (!directConnected || directScope == null || !directScope.equals(item.owner)) return false;
            } else if ("omsp".equals(item.provider)) {
                if (!serviceConnected || serviceScope == null || !serviceScope.equals(item.owner)) return false;
            }
        }
        return true;
    }
}

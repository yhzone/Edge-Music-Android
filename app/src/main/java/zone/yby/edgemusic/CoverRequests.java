package zone.yby.edgemusic;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.Executor;

/** Coalesce identical transfers while retaining distinct thumbnail and full-size cache entries. */
final class CoverRequests<T> {
    interface Loader<T> {
        byte[] read(String address) throws Exception;
        T decode(byte[] bytes, int side);
        int bytes(T result);
    }
    interface Callback<T> { void loaded(T result); }

    /** Main-thread-only binding. Never retain a view or overwrite the application's view tag. */
    static final class Bindings<V> {
        private final Map<V, WeakReference<V>> active = new WeakHashMap<>();
        WeakReference<V> bind(V target) {
            WeakReference<V> ticket = new WeakReference<>(target);
            WeakReference<V> old = active.put(target, ticket);
            if (old != null) old.clear();
            return ticket;
        }
    }

    private static final int PLAYER = 800, SESSION = 480, THUMB = 160;
    private static final int MAX_ENTRIES = 256;

    private final class Transfer implements Runnable {
        final String address;
        final Map<Integer, List<Callback<T>>> sizes = new LinkedHashMap<>();
        boolean priority, started;
        Transfer(String address) { this.address = address; }

        @Override public void run() {
            // A player request can promote a still-queued thumbnail. Only one worker wins.
            synchronized (CoverRequests.this) {
                if (started) return;
                started = true;
            }
            load(this);
        }
    }

    private final class Cached {
        final String source;
        final int side, bytes;
        final T result;
        Cached(String source, int side, T result) {
            this.source = source; this.side = side; this.result = result;
            bytes = loader.bytes(result);
        }
    }

    private final Loader<T> loader;
    private final Executor small, large, delivery;
    private final Map<String, Transfer> pending = new HashMap<>();
    private final LinkedHashMap<String, Cached> cache = new LinkedHashMap<>(32, .75f, true);
    private final int budget;
    private int used;

    CoverRequests(Loader<T> loader, int budget, Executor small, Executor large, Executor delivery) {
        this.loader = loader; this.budget = budget;
        this.small = small; this.large = large; this.delivery = delivery;
    }

    void request(String source, int pixels, Callback<T> callback) {
        int side = CoverSource.side(pixels);
        enqueue(CoverSource.address(source, side), side, side >= SESSION, callback);
    }

    private void enqueue(String address, int side, boolean priority, Callback<T> callback) {
        if (address.isEmpty()) { delivery.execute(() -> callback.loaded(null)); return; }
        Cached hit;
        Transfer job = null;
        synchronized (this) {
            hit = cache.get(side + ":" + address);
            if (hit == null) {
                job = pending.get(address);
                boolean first = job == null;
                if (first) { job = new Transfer(address); pending.put(address, job); }
                List<Callback<T>> waiters = job.sizes.get(side);
                if (waiters == null) { waiters = new ArrayList<>(); job.sizes.put(side, waiters); }
                waiters.add(callback);
                if (!first && (!priority || job.priority || job.started)) return;
                job.priority = priority;
            }
        }
        if (hit != null) delivery.execute(() -> callback.loaded(hit.result));
        else (priority ? large : small).execute(job);
    }

    private synchronized T smaller(String source, int side) {
        // Scan only on failure, including nonstandard high-DPI thumbnail sizes.
        Cached best = null;
        for (Cached item : cache.values()) {
            if (item.side < side && (best == null || item.side > best.side) && item.source.equals(source)) best = item;
        }
        return best == null ? null : best.result;
    }

    private synchronized List<Callback<T>> take(Transfer job, int side) {
        List<Callback<T>> waiters = job.sizes.remove(side);
        if (job.sizes.isEmpty()) pending.remove(job.address);
        return waiters;
    }

    private void load(Transfer job) {
        String address = job.address;
        // Only unsigned NetEase CDN URLs normalize across sizes. Preserve the entire
        // path, other query parameters, fragment and any signed/third-party address.
        String source = CoverSource.address(address, PLAYER);
        byte[] bytes = null;
        boolean retry = true;
        try { bytes = loader.read(address); }
        catch (Exception | OutOfMemoryError unavailable) { retry = false; }
        while (true) {
            int side;
            synchronized (this) { side = job.sizes.keySet().iterator().next(); }
            T decoded = null;
            if (bytes != null) {
                try { decoded = loader.decode(bytes, side); }
                catch (RuntimeException invalid) { /* treat like an unsupported image */ }
                catch (OutOfMemoryError exhausted) { retry = false; }
            }
            Cached fresh = decoded == null ? null : new Cached(source, side, decoded);
            if (decoded == null && side >= SESSION && !source.isEmpty()) {
                decoded = smaller(source, side);
                if (decoded == null && retry && (side == PLAYER || side == SESSION)) {
                    int next = side == PLAYER ? SESSION : THUMB;
                    String resized = CoverSource.address(address, next);
                    if (!resized.equals(address) && !resized.isEmpty()) {
                        // A resized CDN address corresponds to exactly one side. Keep its
                        // waiters pending until the smaller transfer delivers on main.
                        enqueue(resized, next, true, fallback -> {
                            for (Callback<T> callback : take(job, side)) callback.loaded(fallback);
                        });
                        return;
                    }
                }
            }
            final T result = decoded;
            List<Callback<T>> waiters;
            boolean done;
            synchronized (this) {
                if (fresh != null && fresh.bytes <= budget) {
                    while (cache.size() >= MAX_ENTRIES || used > budget - fresh.bytes) {
                        String oldest = cache.keySet().iterator().next();
                        used -= cache.remove(oldest).bytes;
                    }
                    cache.put(side + ":" + address, fresh);
                    used += fresh.bytes;
                }
                waiters = take(job, side);
                done = job.sizes.isEmpty();
            }
            for (Callback<T> callback : waiters) delivery.execute(() -> callback.loaded(result));
            if (done) return;
        }
    }
}

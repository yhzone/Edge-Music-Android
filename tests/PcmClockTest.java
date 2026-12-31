import zone.yby.edgemusic.PcmClock;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigInteger;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;

/** Pure counter vectors: no Android runtime, audio files, network, decoder, or playback. */
public final class PcmClockTest {
    private static int checks;

    private static void equal(long wanted, long got) {
        checks++;
        if (wanted != got) throw new AssertionError("check " + checks + ": " + wanted + " != " + got);
    }

    private static void expect(boolean wanted, boolean got) {
        checks++;
        if (wanted != got) throw new AssertionError("check " + checks + ": " + wanted + " != " + got);
    }

    private static void rejected(Runnable action) {
        checks++;
        try { action.run(); throw new AssertionError("accepted invalid input"); }
        catch (IllegalArgumentException expected) { /* state checked by caller */ }
    }

    private static long position(long frames, int rate, long base) {
        return BigInteger.valueOf(frames).multiply(BigInteger.valueOf(1000))
            .divide(BigInteger.valueOf(rate)).add(BigInteger.valueOf(base))
            .min(BigInteger.valueOf(Long.MAX_VALUE)).longValueExact();
    }

    private static void state(PcmClock clock, long written, long played, int rate, long base) {
        equal(written, clock.writtenFrames());
        equal(played, clock.playedFrames());
        equal(position(played, rate, base), clock.positionMs());
        expect(played >= written, clock.drained());
    }

    private static void vectors() {
        PcmClock clock = new PcmClock();
        state(clock, 0, 0, 48000, 0);
        clock.reset(44100, 1234);
        equal(1234, clock.sample(0));
        clock.written(44101);
        equal(1234, clock.sample(44));
        equal(1235, clock.sample(45));
        equal(2234, clock.sample(44100));
        expect(false, clock.drained());
        equal(2234, clock.sample(44101));
        state(clock, 44101, 44101, 44100, 1234);
        clock.written(0);
        state(clock, 44101, 44101, 44100, 1234);

        // Beyond-written values must not move either played or the raw anchor.
        clock.reset(8000, 0);
        equal(0, clock.sample(1));
        clock.written(100);
        equal(6, clock.sample(50));
        equal(6, clock.sample(101));
        equal(7, clock.sample(60));
        equal(7, clock.sample(59));
        equal(10, clock.sample(80));
        equal(10, clock.sample(0));
        equal(12, clock.sample(100));
        state(clock, 100, 100, 8000, 0);

        // Two accepted sub-half-period deltas cross sign and full unsigned wrap.
        clock.reset(384000, 900);
        clock.written(10_000_000_000L);
        equal(position(2147483647L, 384000, 900), clock.sample(0x7fffffff));
        equal(position(4294967294L, 384000, 900), clock.sample(0xfffffffe));
        equal(position(4294967299L, 384000, 900), clock.sample(3));
        equal(position(4294967299L, 384000, 900), clock.sample(2));
        equal(position(4294967299L, 384000, 900), clock.sample(0x80000003));
        equal(position(4294967300L, 384000, 900), clock.sample(4));
        state(clock, 10_000_000_000L, 4294967300L, 384000, 900);

        // Exactly half a period is ambiguous and must not establish an anchor.
        clock.reset(48000, 0);
        clock.written(Long.MAX_VALUE);
        equal(0, clock.sample(0x80000000));
        equal(0, clock.sample(0xffffffff));
        equal(position(1000, 48000, 0), clock.sample(1000));
        rejected(() -> clock.written(1));
        rejected(() -> clock.written(Long.MIN_VALUE));
        state(clock, Long.MAX_VALUE, 1000, 48000, 0);
        rejected(() -> clock.reset(7999, 20));
        rejected(() -> clock.reset(384001, 20));
        rejected(() -> clock.reset(Integer.MIN_VALUE, 20));
        state(clock, Long.MAX_VALUE, 1000, 48000, 0);

        // Reset discards old counters and clears pending drain, even after wrap.
        clock.reset(8000, -1);
        state(clock, 0, 0, 8000, 0);
        clock.written(1);
        rejected(() -> clock.written(-1));
        state(clock, 1, 0, 8000, 0);
        equal(0, clock.sample(1));
        expect(true, clock.drained());
        clock.reset(8000, Long.MAX_VALUE - 1);
        clock.written(16);
        equal(Long.MAX_VALUE - 1, clock.sample(7));
        equal(Long.MAX_VALUE, clock.sample(8));
        equal(Long.MAX_VALUE, clock.sample(16));
        clock.reset(384000, Long.MAX_VALUE);
        state(clock, 0, 0, 384000, Long.MAX_VALUE);
        clock.written(384000);
        equal(Long.MAX_VALUE, clock.sample(384000));
    }

    private static void randomShortWrites() {
        Random random = new Random(0x70c10cL);
        PcmClock clock = new PcmClock();
        for (int trial = 0; trial < 80; trial++) {
            int rate = new int[]{8000, 11025, 44100, 48000, 96000, 192000, 384000}[trial % 7];
            long base = trial % 9 == 0 ? Long.MAX_VALUE - 500 : random.nextInt(100000);
            long written = 0, played = 0;
            clock.reset(rate, base);
            // Values are frame counters, not actual audio or elapsed-time guesses.
            for (int step = 0; step < 600; step++) {
                long addition = random.nextInt(900001);
                clock.written(addition);
                written += addition;
                int mode = random.nextInt(5);
                long candidate;
                if (mode == 0 && played > 0) candidate = played - 1 - random.nextInt((int)Math.min(played, 10000));
                else if (mode == 1) candidate = played + 0x80000000L;
                else if (mode == 2) candidate = written + 1 + random.nextInt(10000);
                else candidate = played + (long)(random.nextDouble() * (written - played + 1));
                long delta = (candidate - played) & 0xffffffffL;
                if (delta <= 0x7fffffffL && delta <= written - played) played += delta;
                equal(position(played, rate, base), clock.sample((int)candidate));
                state(clock, written, played, rate, base);
            }
            // Normal drain consumes only accepted forward intervals; no EOS assumption.
            equal(position(written, rate, base), clock.sample((int)written));
            state(clock, written, written, rate, base);
        }
    }

    private static void largeExactDivision() {
        PcmClock clock = new PcmClock();
        clock.reset(44100, 321);
        clock.written(Long.MAX_VALUE);
        long played = 0;
        // Pass Long.MAX_VALUE/1000 using only legal <=half-range counter steps.
        // This catches played*1000 overflow without reflecting into private state.
        for (int i = 0; i < 4_300_000; i++) {
            played += 0x7fffffffL;
            clock.sample((int)played);
        }
        expect(true, played > Long.MAX_VALUE / 1000);
        state(clock, Long.MAX_VALUE, played, 44100, 321);
        equal(position(played, 44100, 321), clock.sample((int)played));
    }

    private static void synchronization() {
        for (Method method : PcmClock.class.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) expect(true, Modifier.isSynchronized(method.getModifiers()));
        }
    }

    private static void concurrentCounters() throws InterruptedException {
        PcmClock clock = new PcmClock();
        clock.reset(48000, 700);
        AtomicReference<Throwable> failed = new AtomicReference<>();
        Thread[] threads = new Thread[5];
        for (int i = 0; i < 4; i++) {
            threads[i] = new Thread(() -> {
                try { for (int n = 0; n < 10000; n++) clock.written(1); }
                catch (Throwable error) { failed.compareAndSet(null, error); }
            });
        }
        threads[4] = new Thread(() -> {
            try {
                long previous = 700;
                for (int n = 0; n < 20000; n++) {
                    long offered = clock.writtenFrames();
                    long now = clock.sample((int)offered);
                    if (now < previous) throw new AssertionError("concurrent clock regressed");
                    previous = now;
                }
            } catch (Throwable error) { failed.compareAndSet(null, error); }
        });
        for (Thread thread : threads) thread.start();
        for (Thread thread : threads) thread.join();
        if (failed.get() != null) throw new AssertionError("concurrent clock failure", failed.get());
        equal(position(40000, 48000, 700), clock.sample(40000));
        state(clock, 40000, 40000, 48000, 700);
    }

    public static void main(String[] arguments) throws InterruptedException {
        vectors(); randomShortWrites(); largeExactDivision(); synchronization(); concurrentCounters();
        System.out.println("PcmClockTest: " + checks + " checks passed");
    }
}

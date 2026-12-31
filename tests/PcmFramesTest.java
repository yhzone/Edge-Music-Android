import zone.yby.edgemusic.PcmDynamics;
import zone.yby.edgemusic.PcmFrames;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

/** Synthetic byte/frame boundaries only; no audio files, playback, or network. */
public final class PcmFramesTest {
    private static int checks;
    private static void eq(Object wanted, Object actual) {
        checks++;
        if (!wanted.equals(actual)) throw new AssertionError("check " + checks + ": " + wanted + " != " + actual);
    }
    private static void yes(boolean condition) {
        checks++;
        if (!condition) throw new AssertionError("check " + checks);
    }
    private static void bad(Runnable action) {
        checks++;
        try { action.run(); throw new AssertionError("check " + checks + ": accepted invalid input"); }
        catch (IllegalArgumentException expected) { }
    }
    private static int oracle(long pts, long target, int rate, int frames) {
        if (frames == 0 || target <= pts) return 0;
        BigInteger delta = BigInteger.valueOf(target).subtract(BigInteger.valueOf(pts));
        BigInteger[] div = delta.multiply(BigInteger.valueOf(rate)).divideAndRemainder(BigInteger.valueOf(1_000_000));
        BigInteger count = div[1].signum() == 0 ? div[0] : div[0].add(BigInteger.ONE);
        return count.min(BigInteger.valueOf(frames)).intValueExact();
    }
    private static void sameBufferState(ByteBuffer b, int position, int limit, int markedPosition, ByteOrder order) {
        eq(Integer.valueOf(position), Integer.valueOf(b.position()));
        eq(Integer.valueOf(limit), Integer.valueOf(b.limit()));
        eq(order, b.order());
        ByteBuffer markProbe = b.duplicate();
        markProbe.reset();
        eq(Integer.valueOf(markedPosition), Integer.valueOf(markProbe.position()));
    }
    public static void main(String[] args) {
        eq(PcmFrames.Input.END, PcmFrames.classify(-1, -1, 2));
        eq(PcmFrames.Input.END, PcmFrames.classify(-1, 0, 2));
        eq(PcmFrames.Input.ENCRYPTED, PcmFrames.classify(0, 3, 2));
        eq(PcmFrames.Input.ENCRYPTED, PcmFrames.classify(1, 2, 2));
        eq(PcmFrames.Input.SAMPLE, PcmFrames.classify(0, 1, 2));
        eq(PcmFrames.Input.SAMPLE, PcmFrames.classify(1, 0, 2));
        eq(Integer.valueOf(2), Integer.valueOf(PcmFrames.bytesPerSample(2)));
        eq(Integer.valueOf(4), Integer.valueOf(PcmFrames.bytesPerSample(4)));
        eq(Integer.valueOf(PcmDynamics.FORMAT_PCM16), Integer.valueOf(PcmFrames.dynamicsFormat(2)));
        eq(Integer.valueOf(PcmDynamics.FORMAT_FLOAT32), Integer.valueOf(PcmFrames.dynamicsFormat(4)));
        for (int unsupported : new int[]{0, 1, 3, 8, 16, 0x10000000, -1, Integer.MAX_VALUE}) {
            bad(() -> PcmFrames.bytesPerSample(unsupported));
            bad(() -> PcmFrames.dynamicsFormat(unsupported));
        }
        for (int channels = 1; channels <= 2; channels++) {
            eq(Integer.valueOf(channels * 2), Integer.valueOf(PcmFrames.frameBytes(2, channels)));
            eq(Integer.valueOf(channels * 4), Integer.valueOf(PcmFrames.frameBytes(4, channels)));
        }
        for (int channels : new int[]{Integer.MIN_VALUE, -1, 0, 3, 8, Integer.MAX_VALUE}) {
            bad(() -> PcmFrames.frameBytes(2, channels));
            bad(() -> PcmFrames.frameBytes(4, channels));
        }
        for (int frame = 1; frame <= 16; frame++) for (int bytes = 0; bytes <= 300; bytes++)
            eq(Integer.valueOf(bytes - bytes % frame), Integer.valueOf(PcmFrames.wholeBytes(bytes, frame)));
        eq(Integer.valueOf(0), Integer.valueOf(PcmFrames.wholeBytes(0, 7)));
        eq(Integer.valueOf(Integer.MAX_VALUE), Integer.valueOf(PcmFrames.wholeBytes(Integer.MAX_VALUE, Integer.MAX_VALUE)));
        bad(() -> PcmFrames.wholeBytes(-1, 2));
        bad(() -> PcmFrames.wholeBytes(1, 0));
        bad(() -> PcmFrames.wholeBytes(1, -1));

        eq(Integer.valueOf(0), Integer.valueOf(PcmFrames.skipFrames(100, 100, 48000, 20)));
        eq(Integer.valueOf(0), Integer.valueOf(PcmFrames.skipFrames(200, 100, 48000, 20)));
        eq(Integer.valueOf(1), Integer.valueOf(PcmFrames.skipFrames(0, 1, 48000, 20)));
        eq(Integer.valueOf(1), Integer.valueOf(PcmFrames.skipFrames(0, 20, 48000, 20)));
        eq(Integer.valueOf(2), Integer.valueOf(PcmFrames.skipFrames(0, 21, 48000, 20)));
        eq(Integer.valueOf(20), Integer.valueOf(PcmFrames.skipFrames(0, 417, 48000, 20)));
        eq(Integer.valueOf(0), Integer.valueOf(PcmFrames.skipFrames(Long.MIN_VALUE, Long.MIN_VALUE, 8000, 1)));
        eq(Integer.valueOf(1), Integer.valueOf(PcmFrames.skipFrames(Long.MIN_VALUE, Long.MAX_VALUE, 384000, 1)));
        eq(Integer.valueOf(1), Integer.valueOf(PcmFrames.skipFrames(Long.MAX_VALUE - 1, Long.MAX_VALUE, 8000, 1)));
        bad(() -> PcmFrames.skipFrames(0, 0, 7999, 1));
        bad(() -> PcmFrames.skipFrames(0, 0, 384001, 1));
        bad(() -> PcmFrames.skipFrames(0, 0, 48000, -1));
        Random random = new Random(0x50434d46L);
        int[] rates = {8000, 11025, 22050, 44100, 48000, 96000, 192000, 384000};
        for (int i = 0; i < 15000; i++) {
            long pts = random.nextLong(), target = random.nextLong();
            int rate = rates[random.nextInt(rates.length)], frames = random.nextInt(8193);
            eq(Integer.valueOf(oracle(pts, target, rate, frames)),
                    Integer.valueOf(PcmFrames.skipFrames(pts, target, rate, frames)));
        }
        for (int rate : rates) for (int frames : new int[]{0, 1, 2, 17, 1024, Integer.MAX_VALUE}) {
            long durationCeil = ((long) frames * 1_000_000L + rate - 1) / rate;
            for (long delta : new long[]{0, 1, Math.max(0, durationCeil - 1), durationCeil, durationCeil + 1}) {
                long pts = -1000;
                long target = pts + delta;
                eq(Integer.valueOf(oracle(pts, target, rate, frames)),
                        Integer.valueOf(PcmFrames.skipFrames(pts, target, rate, frames)));
            }
        }

        ByteBuffer base = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < base.capacity(); i++) base.put(i, (byte) i);
        base.position(3); base.mark(); base.position(5); base.limit(7);
        ByteOrder originalOrder = base.order();
        ByteBuffer payload = PcmFrames.payload(base, 9, 6);
        eq(Integer.valueOf(6), Integer.valueOf(payload.remaining()));
        eq(Byte.valueOf((byte) 9), Byte.valueOf(payload.get(0)));
        eq(Byte.valueOf((byte) 14), Byte.valueOf(payload.get(5)));
        sameBufferState(base, 5, 7, 3, originalOrder);
        ByteBuffer sliceSource = ByteBuffer.allocate(20);
        for (int i = 0; i < sliceSource.capacity(); i++) sliceSource.put(i, (byte) i);
        sliceSource.position(2);
        ByteBuffer sliceView = sliceSource.slice();
        ByteBuffer sliced = PcmFrames.payload(sliceView, 2, 8);
        eq(Integer.valueOf(8), Integer.valueOf(sliced.remaining()));
        eq(Byte.valueOf((byte) 4), Byte.valueOf(sliced.get(0)));
        ByteBuffer direct = ByteBuffer.allocateDirect(12);
        for (int i = 0; i < direct.capacity(); i++) direct.put(i, (byte) (40 + i));
        direct.position(4); direct.mark(); direct.position(8); direct.limit(9);
        ByteOrder directOrder = direct.order();
        ByteBuffer directPayload = PcmFrames.payload(direct, 3, 7);
        yes(directPayload.isDirect());
        eq(Byte.valueOf((byte) 43), Byte.valueOf(directPayload.get(0)));
        sameBufferState(direct, 8, 9, 4, directOrder);
        ByteBuffer readOnly = ByteBuffer.wrap(new byte[]{4, 5, 6, 7, 8}).asReadOnlyBuffer();
        readOnly.position(4); readOnly.mark(); readOnly.limit(5);
        ByteBuffer readOnlyPayload = PcmFrames.payload(readOnly, 1, 3);
        yes(readOnlyPayload.isReadOnly());
        eq(Byte.valueOf((byte) 5), Byte.valueOf(readOnlyPayload.get(0)));
        eq(Byte.valueOf((byte) 7), Byte.valueOf(readOnlyPayload.get(2)));
        sameBufferState(readOnly, 4, 5, 4, readOnly.order());
        ByteBuffer beyondLimit = ByteBuffer.allocate(10); beyondLimit.limit(1);
        eq(Integer.valueOf(4), Integer.valueOf(PcmFrames.payload(beyondLimit, 5, 4).remaining()));
        bad(() -> PcmFrames.payload(null, 0, 0));
        bad(() -> PcmFrames.payload(ByteBuffer.allocate(4), -1, 1));
        bad(() -> PcmFrames.payload(ByteBuffer.allocate(4), 0, -1));
        bad(() -> PcmFrames.payload(ByteBuffer.allocate(4), 5, 0));
        bad(() -> PcmFrames.payload(ByteBuffer.allocate(4), 3, 2));
        bad(() -> PcmFrames.payload(ByteBuffer.allocate(4), Integer.MAX_VALUE, Integer.MAX_VALUE));
        System.out.println("PcmFramesTest: " + checks + " checks passed");
    }
}

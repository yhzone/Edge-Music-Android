package zone.yby.edgemusic;

import java.nio.ByteBuffer;

/** Pure Java PCM frame-boundary checks shared by Android decoder/output adapters. */
public final class PcmFrames {
    private PcmFrames() { }

    public enum Input { END, ENCRYPTED, SAMPLE }

    /** MediaExtractor can return -1 for both index and flags at EOS. Never mask EOS as DRM. */
    public static Input classify(int trackIndex, int flags, int encryptedFlag) {
        if (trackIndex < 0) return Input.END;
        return (flags & encryptedFlag) != 0 ? Input.ENCRYPTED : Input.SAMPLE;
    }

    /** Android AudioFormat encodings accepted by the PCM output adapter. */
    public static int bytesPerSample(int androidEncoding) {
        if (androidEncoding == 2) return 2; // AudioFormat.ENCODING_PCM_16BIT
        if (androidEncoding == 4) return 4; // AudioFormat.ENCODING_PCM_FLOAT
        throw new IllegalArgumentException("pcm_encoding");
    }

    /** This adapter deliberately supports mono/stereo only; do not invent a multichannel layout. */
    public static int frameBytes(int androidEncoding, int channels) {
        if (channels != 1 && channels != 2) throw new IllegalArgumentException("pcm_channels");
        return bytesPerSample(androidEncoding) * channels;
    }

    /** Number of bytes containing complete frames; any trailing partial frame is discarded. */
    public static int wholeBytes(int byteCount, int frameBytes) {
        if (byteCount < 0 || frameBytes <= 0) throw new IllegalArgumentException("pcm_size");
        return byteCount - byteCount % frameBytes;
    }

    /**
     * Number of leading decoded frames to discard when a codec buffer starts before targetUs.
     * The duration calculation rounds upward so the retained first frame is never earlier than
     * the requested seek target. Inputs beyond the buffer duration clamp to all frames.
     */
    public static int skipFrames(long bufferPtsUs, long targetUs, int rate, int frames) {
        if (rate < 8000 || rate > 384000 || frames < 0) throw new IllegalArgumentException("pcm_timing");
        if (frames == 0 || targetUs <= bufferPtsUs) return 0;

        // If the requested lead-in is at least the buffer duration, clamp before subtraction.
        // frames*1,000,000 fits in long (int max * 1e6 < Long.MAX_VALUE).
        long frameMicrosNumerator = (long) frames * 1_000_000L;
        long neededUs = frameMicrosNumerator / rate + (frameMicrosNumerator % rate == 0 ? 0 : 1);
        if (bufferPtsUs <= Long.MAX_VALUE - neededUs && targetUs >= bufferPtsUs + neededUs) return frames;

        // This branch guarantees a positive difference smaller than neededUs, so subtraction
        // cannot overflow. Split seconds and remainder before multiplying by rate.
        long deltaUs = targetUs - bufferPtsUs;
        long wholeSeconds = deltaUs / 1_000_000L;
        long remainderUs = deltaUs % 1_000_000L;
        long count = wholeSeconds * rate;
        long fractionalNumerator = remainderUs * (long) rate;
        count += fractionalNumerator / 1_000_000L;
        if (fractionalNumerator % 1_000_000L != 0) count++;
        return (int) Math.min((long) frames, count);
    }

    /** Maps Android encoding IDs to PcmDynamics' explicit format IDs; rejects all other IDs. */
    public static int dynamicsFormat(int androidEncoding) {
        if (androidEncoding == 2) return PcmDynamics.FORMAT_PCM16;
        if (androidEncoding == 4) return PcmDynamics.FORMAT_FLOAT32;
        throw new IllegalArgumentException("pcm_encoding");
    }

    /**
     * A capacity-bounded view of an Android BufferInfo payload. It does not use or mutate the
     * codec buffer's caller-visible position, limit, mark, or byte order.
     */
    public static ByteBuffer payload(ByteBuffer codecBuffer, int offset, int size) {
        if (codecBuffer == null || offset < 0 || size < 0 || offset > codecBuffer.capacity()
                || size > codecBuffer.capacity() - offset) throw new IllegalArgumentException("pcm_payload");
        ByteBuffer view = codecBuffer.duplicate();
        view.clear();
        view.position(offset);
        view.limit(offset + size);
        return view.slice();
    }
}

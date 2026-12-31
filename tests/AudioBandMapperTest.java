package zone.yby.edgemusic;

public final class AudioBandMapperTest {
    private static void close(float expected, float actual) {
        if (Math.abs(expected - actual) > .001f) throw new AssertionError(expected + " != " + actual);
    }
    private static void zero(float[] values) {
        for (float v : values) close(0, v);
    }
    public static void main(String[] args) {
        zero(AudioBandMapper.bands(null, 44100));
        zero(AudioBandMapper.bands(new byte[2], 44100));
        zero(AudioBandMapper.bands(new byte[1024], 0));
        byte[] fft = new byte[1024];
        // 1024 capture size at 44100Hz: ~43Hz/bin. Put a real magnitude in each band.
        int bassBin = (int) Math.ceil(100 / (44100d / 1024));
        int midsBin = (int) Math.ceil(500 / (44100d / 1024));
        int trebleBin = (int) Math.ceil(3000 / (44100d / 1024));
        fft[bassBin * 2] = 127;
        fft[midsBin * 2] = 64;
        fft[trebleBin * 2] = 32;
        float[] bands = AudioBandMapper.bands(fft, 44100);
        if (!(bands[0] > bands[1] && bands[1] > bands[2] && bands[2] > 0))
            throw new AssertionError("band ordering failed");
        for (float v : bands) if (v < 0 || v > 1 || Float.isNaN(v)) throw new AssertionError("out of range");
        System.out.println("AudioBandMapperTest: empty, invalid and three-band FFT mapping passed");
    }
}

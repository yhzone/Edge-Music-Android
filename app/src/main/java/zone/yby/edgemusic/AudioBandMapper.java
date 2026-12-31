package zone.yby.edgemusic;

/** Maps Android Visualizer FFT bins to Core's bass/mids/treble bands. */
final class AudioBandMapper {
    private AudioBandMapper() { }

    /** fft is the interleaved real/imaginary array returned by Visualizer.getFft(). */
    static float[] bands(byte[] fft, int sampleRate) {
        float[] result = new float[3];
        if (fft == null || fft.length < 4 || sampleRate <= 0) return result;
        int bins = fft.length / 2;
        double binHz = sampleRate / (double) fft.length;
        result[0] = average(fft, bins, binHz, 20, 250);
        result[1] = average(fft, bins, binHz, 250, 2000);
        result[2] = average(fft, bins, binHz, 2000, 8000);
        return result;
    }

    private static float average(byte[] fft, int bins, double binHz, int low, int high) {
        int start = Math.max(1, (int) Math.ceil(low / binHz));
        int end = Math.min(bins - 1, (int) Math.floor(high / binHz));
        if (end < start) return 0;
        double sum = 0;
        for (int bin = start; bin <= end; bin++) {
            double re = fft[bin * 2], im = fft[bin * 2 + 1];
            sum += Math.sqrt(re * re + im * im);
        }
        return (float) Math.min(1, sum / (end - start + 1) / 128d);
    }
}

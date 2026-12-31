package zone.yby.edgemusic;

/** Platform-independent parts of Palette.ets, MusicPage pane order and Index backdrop. */
final class PlayerVisuals {
    private PlayerVisuals() { }
    static int clockSize(int desired, double width, double height) {
        return Math.min(desired, Math.max(32, (int)Math.floor(Math.min(width * .30, height * .22))));
    }
    static int stageSwipe(boolean clock, double x, double y) {
        if (clock && y >= 70 && y > Math.abs(x)) return 2;
        return Math.abs(x) >= 64 && Math.abs(x) > Math.abs(y) ? (x < 0 ? 1 : -1) : 0;
    }
    static boolean denseCue(boolean softened, long start, long next) {
        return softened && start >= 0 && next > start && next - start < 1050;
    }
    static int playlistIndex(String value, int count) {
        if (value == null || !value.matches("cover://[0-9]+")) return 0;
        try {
            int n = Integer.parseInt(value.substring(8));
            return n < count ? n : 0;
        } catch (NumberFormatException huge) { return 0; }
    }
    private static final String[] PANES = {"home", "search", "mine", "local", "library", "history", "offline",
        "local-detail", "library-detail", "player", "lyrics", "queue"};
    private static int rank(String pane) {
        for (int i = 0; i < PANES.length; i++) if (PANES[i].equals(pane)) return i;
        return -1;
    }
    static int direction(String oldPane, String pane, boolean reduced) {
        int from = rank(oldPane), to = rank(pane);
        return reduced || from < 0 || to < 0 ? 0 : Integer.compare(to, from);
    }
    private static double linear(int value) {
        double s = (value & 255) / 255d;
        return s <= .04045 ? s / 12.92 : Math.pow((s + .055) / 1.055, 2.4);
    }
    static double luminance(int color) {
        return linear(color >> 16) * .2126 + linear(color >> 8) * .7152 + linear(color) * .0722;
    }
    private static int channel(int a, int b, double amount) {
        return (int) Math.round((a & 255) + ((b & 255) - (a & 255)) * amount);
    }
    static int blend(int a, int b, double amount) {
        return 0xff000000 | channel(a >> 16, b >> 16, amount) << 16 | channel(a >> 8, b >> 8, amount) << 8 | channel(a, b, amount);
    }
    static int tone(int rgb, boolean dark) {
        if (rgb == 0) return 0;
        for (int i = 0; i <= 50; i++) {
            int candidate = blend(rgb, dark ? 0xffffffff : 0xff000000, i / 50d);
            if (dark ? luminance(candidate) >= .36 : luminance(candidate) <= .13) return candidate;
        }
        return rgb;
    }
    static int select(int main, int detail) {
        for (int color : new int[]{main, detail}) {
            int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
            if (Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) >= 28) return color | 0xff000000;
        }
        return 0;
    }
    // Android replacement for effectKit's main and vivid picks. Average the dominant 4-bit bucket.
    static int sample(int[] pixels) {
        int[] count = new int[4096];
        int winner = -1, detail = 0;
        double saturation = 0;
        for (int c : pixels) {
            if ((c >>> 24) < 128) continue;
            int k = bucket(c);
            count[k]++;
            if (winner < 0 || count[k] > count[winner]) winner = k;
            int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
            int max = Math.max(r, Math.max(g, b));
            double s = (max - Math.min(r, Math.min(g, b))) / (double)Math.max(1, max);
            if (s > saturation && select(c, 0) != 0) { saturation = s; detail = c; }
        }
        if (winner < 0) return 0;
        int r = 0, g = 0, b = 0, n = count[winner];
        for (int c : pixels) if ((c >>> 24) >= 128 && bucket(c) == winner) {
            r += c >> 16 & 255; g += c >> 8 & 255; b += c & 255;
        }
        return select((r / n << 16) | (g / n << 8) | b / n, detail);
    }
    private static int bucket(int c) { return (c >> 12 & 0xf00) | (c >> 8 & 0xf0) | (c >> 4 & 15); }

    // Three separable box passes on an already downsampled square. No per-pixel allocations.
    static void soften(int[] pixels, int side, int radius) {
        if (radius <= 0 || side <= 1) return;
        int[] copy = new int[pixels.length];
        for (int i = 0; i < 3; i++) {
            transpose(pixels, copy, side, radius);
            transpose(copy, pixels, side, radius);
        }
    }
    private static void transpose(int[] in, int[] out, int side, int radius) {
        int n = 2 * radius + 1;
        for (int y = 0; y < side; y++) {
            int base = y * side, r = 0, g = 0, b = 0;
            for (int x = -radius; x < side + radius; x++) {
                int a = in[base + Math.max(0, Math.min(side - 1, x))];
                r += a >> 16 & 255; g += a >> 8 & 255; b += a & 255;
                if (x < radius) continue;
                out[(x - radius) * side + y] = 0xff000000 | (r / n << 16) | (g / n << 8) | b / n;
                int prev = in[base + Math.max(0, x - 2 * radius)];
                r -= prev >> 16 & 255; g -= prev >> 8 & 255; b -= prev & 255;
            }
        }
    }
}

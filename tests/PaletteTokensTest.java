package zone.yby.edgemusic;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Locale;

/** Frozen sRGB samples also run when neither ArkTS checkout is present. */
public final class PaletteTokensTest {
    private static String hex(int... colors) {
        StringBuilder result = new StringBuilder();
        for (int color : colors) {
            if (result.length() > 0) result.append(' ');
            result.append(String.format(Locale.ROOT, "%08X", color));
        }
        return result.toString();
    }

    private static void check(String label, String actual, String expected) {
        if (!actual.equals(expected)) throw new AssertionError(label + ": " + actual + " != " + expected);
    }

    private static void sample(PrintWriter out, Palette p, String name, String stage, String primary) {
        String id = (p.dark ? "dark " : "light ") + name + " " + stage;
        String core = hex(p.canvas, p.surface, p.ink, p.muted, p.vinyl, p.groove);
        check(id, core, p.dark ? "FF101115 FF1D1F25 FFF5F6FA FFB2B6C2 FF17171D FF52556B"
                              : "FFF5F6F8 FFFFFFFF FF181A20 FF606572 FF17171D FF52556B");
        String neutral = hex(p.background, p.foreground, p.card, p.coverMuted, p.mutedForeground,
                p.secondary, p.secondaryForeground, p.border, p.input);
        check(id, neutral, p.dark ? "FF0A0A0A FFFAFAFA FF171717 FF262626 FFA1A1A1 FF262626 FFFAFAFA 1AFFFFFF 26FFFFFF"
                                 : "FFFFFFFF FF0A0A0A FFFFFFFF FFF5F5F5 FF737373 FFF5F5F5 FF171717 FFE5E5E5 FFE5E5E5");
        String accent = hex(p.accent, p.primaryForeground, p.ring);
        check(id, accent, primary);
        check(id, hex(p.accentSoft), (p.dark ? "26" : "1A") + primary.substring(2, 8));
        String charts = hex(p.chart1, p.chart2, p.chart3, p.chart4);
        check(id, charts, p.dark ? "FF1447E6 FF00BC7D FFFD9A00 FFAD46FF"
                                 : "FFF54900 FF009689 FF104E64 FFFFBA00");
        out.println(id + " " + core + " " + neutral + " " + accent + " " + charts);
    }

    private static void test(PrintWriter out, String name, String light, String dark) {
        check(name, hex(Palette.accentColor(name)), light.substring(0, 8));
        for (boolean night : new boolean[]{false, true}) {
            Palette p = new Palette(night, name);
            String expected = night ? dark : light;
            check(name, hex(Palette.accentColor(name, night)), expected.substring(0, 8));
            sample(out, p, name, "preset", expected);
            // These two cover samples already satisfy Core's respective luminance thresholds.
            int tint = night ? 0xFFFBCD40 : 0xFF123456;
            p.applyAccent(name, tint);
            sample(out, p, name, "cover", hex(tint, night ? 0xFF000000 : 0xFFFFFFFF, tint));
            p.applyAccent(name, 0);
            sample(out, p, name, "reset", expected);
        }
    }

    public static void main(String[] args) throws IOException {
        try (PrintWriter out = new PrintWriter(args[0], "UTF-8")) {
            test(out, "none",   "FF171717 FFFAFAFA FFA1A1A1", "FFE5E5E5 FF171717 FF737373");
            test(out, "blue",   "FF155DFC FFEFF6FF FF51A2FF", "FF2B7FFF FFEFF6FF FF2B7FFF");
            test(out, "green",  "FF00A63E FFF0FDF4 FF05DF72", "FF00C950 FF032E15 FF00C950");
            test(out, "orange", "FFF54900 FFFFF7ED FFFF8904", "FFFF6900 FFFFF7ED FFFF6900");
            test(out, "red",    "FFE7000B FFFEF2F2 FFFF6467", "FFFB2C36 FFFEF2F2 FFFB2C36");
            test(out, "rose",   "FFEC003F FFFFF1F2 FFFF637E", "FFFF2056 FFFFF1F2 FFFF2056");
            test(out, "violet", "FF7F22FE FFF5F3FF FFA684FF", "FF8E51FF FFF5F3FF FF8E51FF");
            test(out, "yellow", "FFFCC800 FF733E0A FFFCC800", "FFEFB100 FF733E0A FFEFB100");
            if (out.checkError()) throw new IOException("Failed to write palette samples");
        }
        Palette p = new Palette(true, null);
        check("null", hex(p.accent), "FF2B7FFF");
        p.applyAccent("unknown", 0);
        check("fallback", hex(p.accent, p.primaryForeground), "FF2B7FFF FFEFF6FF");
        p.applyAccent("green", 0);
        check("switch", hex(p.accent, p.primaryForeground), "FF00C950 FF032E15");
        check("alpha", hex(Palette.withAlpha(0x12345678, 0)), "00345678");
        check("alpha-multiply", hex(Palette.alpha(0x26FFFFFF, .8)), "1EFFFFFF");
        check("alpha-clamp", hex(Palette.alpha(0x80FFFFFF, 2)), "FFFFFFFF");
        System.out.println("Palette: 8 accents x 2 modes x preset/cover/reset, fallback and alpha passed");
    }
}

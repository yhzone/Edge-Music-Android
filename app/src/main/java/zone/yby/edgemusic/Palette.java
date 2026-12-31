package zone.yby.edgemusic;

/** Core app colors and the separate SparkUI v1.3.0 neutral preset, in Android ARGB. */
public final class Palette {
    public boolean dark;
    public int canvas, surface, ink, muted, accent, accentSoft, vinyl, groove;
    public int background, foreground, card, coverMuted, mutedForeground, border, input;
    public int primaryForeground, secondary, secondaryForeground, ring;
    public int chart1, chart2, chart3, chart4;

    // Precomputed by SparkThemeController (OKLCh gamut mapping, not Tailwind hex approximations).
    // Each mode stores --primary, --primary-foreground and --ring, in that order.
    private static final class Accent {
        final String name;
        final int light, lightFg, lightRing, dark, darkFg, darkRing;

        Accent(String name, int light, int lightFg, int lightRing, int dark, int darkFg, int darkRing) {
            this.name = name;
            this.light = light;
            this.lightFg = lightFg;
            this.lightRing = lightRing;
            this.dark = dark;
            this.darkFg = darkFg;
            this.darkRing = darkRing;
        }
    }

    private static final Accent[] ACCENTS = {
        new Accent("blue",   0xFF155DFC, 0xFFEFF6FF, 0xFF51A2FF, 0xFF2B7FFF, 0xFFEFF6FF, 0xFF2B7FFF),
        new Accent("none",   0xFF171717, 0xFFFAFAFA, 0xFFA1A1A1, 0xFFE5E5E5, 0xFF171717, 0xFF737373),
        new Accent("green",  0xFF00A63E, 0xFFF0FDF4, 0xFF05DF72, 0xFF00C950, 0xFF032E15, 0xFF00C950),
        new Accent("orange", 0xFFF54900, 0xFFFFF7ED, 0xFFFF8904, 0xFFFF6900, 0xFFFFF7ED, 0xFFFF6900),
        new Accent("red",    0xFFE7000B, 0xFFFEF2F2, 0xFFFF6467, 0xFFFB2C36, 0xFFFEF2F2, 0xFFFB2C36),
        new Accent("rose",   0xFFEC003F, 0xFFFFF1F2, 0xFFFF637E, 0xFFFF2056, 0xFFFFF1F2, 0xFFFF2056),
        new Accent("violet", 0xFF7F22FE, 0xFFF5F3FF, 0xFFA684FF, 0xFF8E51FF, 0xFFF5F3FF, 0xFF8E51FF),
        new Accent("yellow", 0xFFFCC800, 0xFF733E0A, 0xFFFCC800, 0xFFEFB100, 0xFF733E0A, 0xFFEFB100)
    };

    public Palette(boolean dark, String accentName) {
        this.dark = dark;
        // Core resources: muted is a text color, not the SparkUI cover placeholder.
        canvas = dark ? 0xFF101115 : 0xFFF5F6F8;
        surface = dark ? 0xFF1D1F25 : 0xFFFFFFFF;
        ink = dark ? 0xFFF5F6FA : 0xFF181A20;
        muted = dark ? 0xFFB2B6C2 : 0xFF606572;
        vinyl = 0xFF17171D;
        groove = 0xFF52556B;

        background = dark ? 0xFF0A0A0A : 0xFFFFFFFF;
        foreground = dark ? 0xFFFAFAFA : 0xFF0A0A0A;
        card = dark ? 0xFF171717 : 0xFFFFFFFF;
        coverMuted = dark ? 0xFF262626 : 0xFFF5F5F5;
        mutedForeground = dark ? 0xFFA1A1A1 : 0xFF737373;
        secondary = coverMuted;
        secondaryForeground = dark ? 0xFFFAFAFA : 0xFF171717;
        border = dark ? 0x1AFFFFFF : 0xFFE5E5E5;
        input = dark ? 0x26FFFFFF : 0xFFE5E5E5;
        chart1 = dark ? 0xFF1447E6 : 0xFFF54900;
        chart2 = dark ? 0xFF00BC7D : 0xFF009689;
        chart3 = dark ? 0xFFFD9A00 : 0xFF104E64;
        chart4 = dark ? 0xFFAD46FF : 0xFFFFBA00;
        applyAccent(accentName, 0);
    }

    private static Accent tokens(String name) {
        for (Accent a : ACCENTS) if (a.name.equals(name)) return a;
        return ACCENTS[0]; // Appearance.ets defaults unknown names to blue.
    }

    public static int accentColor(String name) {
        return accentColor(name, false);
    }

    public static int accentColor(String name, boolean dark) {
        Accent a = tokens(name);
        return dark ? a.dark : a.light;
    }

    /** Core Palette.ets overrides three tokens. A zero cover tone restores the selected accent. */
    public void applyAccent(String name, int coverTone) {
        if (coverTone != 0) {
            accent = ring = coverTone;
            primaryForeground = dark ? 0xFF000000 : 0xFFFFFFFF;
        } else {
            Accent a = tokens(name);
            accent = dark ? a.dark : a.light;
            primaryForeground = dark ? a.darkFg : a.lightFg;
            ring = dark ? a.darkRing : a.lightRing;
        }
        accentSoft = withAlpha(accent, dark ? 0x26 : 0x1A);
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    /** Multiply an existing alpha channel, matching SparkColor.alpha(). */
    public static int alpha(int color, double factor) {
        int a = Math.max(0, Math.min(255, (int)Math.round((color >>> 24) * factor)));
        return (color & 0x00FFFFFF) | (a << 24);
    }
}

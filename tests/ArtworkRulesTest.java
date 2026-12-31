import zone.yby.edgemusic.ArtworkRules;

/** Offline pure geometry checks; no Android runtime, files, network or audio. */
public final class ArtworkRulesTest {
    private static int checks;

    private ArtworkRulesTest() { }

    private static void eq(String label, boolean expected, boolean actual) {
        checks++;
        if (expected != actual) throw new AssertionError(label + ": expected " + expected + ", got " + actual);
    }

    private static void eq(String label, double expected, double actual) {
        checks++;
        if (Double.compare(expected, actual) != 0 && !(Math.abs(expected - actual) < 1e-6)) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }

    private static void eq(String label, String expected, String actual) {
        checks++;
        if (!expected.equals(actual)) throw new AssertionError(label + ": expected " + expected + ", got " + actual);
    }

    private static void layout() {
        eq("neighbors never shown even when configured", false,
                ArtworkRules.showNeighbors(269.999f, 100, true));
        eq("neighbors never shown at width boundary", false, ArtworkRules.showNeighbors(270, 100, true));
        eq("neighbors never shown in large room", false, ArtworkRules.showNeighbors(1000, 1000, true));
        eq("neighbors disabled", false, ArtworkRules.showNeighbors(1000, 1000, false));
        eq("narrow margin", 16, ArtworkRules.artMargin(269, 300, true));
        eq("wide margin also stays at no-neighbor 16", 16, ArtworkRules.artMargin(1000, 1000, true));
        eq("height remains source inset", 84, ArtworkRules.artSize(270, 100, true));
        eq("width uses only the 16dp no-neighbor margin", 254, ArtworkRules.artSize(270, 300, true));
        eq("small no-neighbor art", 184, ArtworkRules.artSize(200, 200, false));
        eq("max art cap", 392, ArtworkRules.artSize(1000, 1000, false));
        eq("positive guard", 1, ArtworkRules.artSize(0, 0, false));
        eq("negative guard", 1, ArtworkRules.artSize(-10, -10, true));
        eq("weight-one tall room is not fixed 220", 392, ArtworkRules.artSize(500, 1000, false));
        eq("row max width", 504, ArtworkRules.NEIGHBOR_ROW_MAX_DP);
        eq("neighbor actual picture", 38, ArtworkRules.THUMB_SIZE_DP);
        eq("neighbor picture corners", 11, ArtworkRules.THUMB_RADIUS_DP);
        eq("remote and local picture alpha", .75, ArtworkRules.THUMB_ALPHA);
        eq("neighbor source", 160, ArtworkRules.THUMB_PIXELS);
        eq("large source", 800, ArtworkRules.COVER_PIXELS);
        eq("shadow color", 0x36000000, ArtworkRules.SHADOW_COLOR);
        eq("shadow radius", 16, ArtworkRules.SHADOW_RADIUS_DP);
        eq("shadow offset", 7, ArtworkRules.SHADOW_OFFSET_DP);
        eq("cover enter", .94, ArtworkRules.ENTER_SCALE);
        eq("cover offset", 8, ArtworkRules.ENTER_Y_DP);
        eq("SparkMotion slow", 300, ArtworkRules.SLOW_MS);
        eq("zero-height weight pass", 0, ArtworkRules.artPixels(1080, 0, 3, true));
        eq("zero-width pass", 0, ArtworkRules.artPixels(0, 1000, 3, false));
        eq("no overflow in a one-pixel slot", 1, ArtworkRules.artPixels(1055, 1, 3, false));
        eq("portrait ignores neighbor flag", 897, ArtworkRules.artPixels(1080, 945, 3, true));
        eq("portrait no neighbors", 897, ArtworkRules.artPixels(1080, 945, 3, false));
        eq("height-limited tight layout", 252, ArtworkRules.artPixels(810, 300, 3, true));
        eq("fractional dpi cap", 1029, ArtworkRules.artPixels(1500, 1500, 2.625f, false));
        eq("65 percent of measured odd side", 583, ArtworkRules.labelPixels(897, true));
        eq("same size switch back to square", 897, ArtworkRules.labelPixels(897, false));
        eq("disc on collapsed slot", 0, ArtworkRules.labelPixels(0, true));
        for (int w : new int[]{270, 271, 360, 493, 494, 503, 504, 505, 720, 1160}) {
            float side = ArtworkRules.artSize(w, 500, true);
            eq("neighbor flag ignored for art size " + w, ArtworkRules.artSize(w, 500, false), side);
            eq("art fits slot " + w, true, side <= Math.min(w - 16, 500 - 16));
            for (float x : new float[]{0, 10, 22, w / 2f, w - 22, w - 10, w - .25f}) {
                eq("no left hit at " + x + " width " + w, 0,
                        ArtworkRules.neighborStep(x, 250, w, 500, true, true, true));
                eq("no right hit at " + x + " width " + w, 0,
                        ArtworkRules.neighborStep(x, 250, w, 500, true, true, false));
            }
        }
    }

    private static void recordGeometry() {
        eq("record image ratio", 65, ArtworkRules.RECORD_IMAGE_PERCENT);
        eq("record image size", 130, ArtworkRules.rotatingImageSize(200));
        eq("seven rings", 7, ArtworkRules.RING_COUNT);
        int[] expected = {95, 91, 87, 83, 79, 75, 71};
        for (int i = 0; i < expected.length; i++) {
            eq("ring percentage " + i, expected[i], ArtworkRules.ringPercent(i));
            eq("ring diameter " + i, 2 * expected[i], ArtworkRules.ringDiameter(200, i));
        }
        eq("center hole", 16, ArtworkRules.CENTER_HOLE_DP);
        eq("center hole border", 4, ArtworkRules.CENTER_HOLE_BORDER_DP);
        eq("paused scale", .92, ArtworkRules.pausedScale(true));
        eq("playing scale", 1, ArtworkRules.pausedScale(false));
    }

    private static void gestures() {
        eq("below threshold", "", ArtworkRules.swipeAction(31.999f, 0));
        eq("32 starts pan", true, ArtworkRules.recognizedPan(32, 0));
        eq("32 vertical starts pan", true, ArtworkRules.recognizedPan(0, -32));
        eq("both axes count", true, ArtworkRules.recognizedPan(24, 24));
        eq("small movement", false, ArtworkRules.recognizedPan(19, 19));
        eq("non-finite", false, ArtworkRules.recognizedPan(55, Double.POSITIVE_INFINITY));
        eq("pan alone does not step", "", ArtworkRules.swipeAction(32, 0));
        eq("before action threshold", "", ArtworkRules.swipeAction(-54.999f, 0));
        eq("right previous", "previous", ArtworkRules.swipeAction(55, 0));
        eq("left next", "next", ArtworkRules.swipeAction(-55, 0));
        eq("axis dominance strictly greater than 1.25", "", ArtworkRules.swipeAction(-55, 44));
        eq("axis dominance just sufficient", "previous", ArtworkRules.swipeAction(55, -43.999f));
        eq("vertical not transport", "", ArtworkRules.swipeAction(0, -100));
        eq("diagonal not transport", "", ArtworkRules.swipeAction(40, 40));
        eq("NaN ignored", "", ArtworkRules.swipeAction(Float.NaN, 40));
        eq("no previous thumbnail hit region", 0, ArtworkRules.neighborStep(10, 100, 390, 200, true, true, true));
        eq("no next thumbnail hit region", 0, ArtworkRules.neighborStep(380, 100, 390, 200, true, true, true));
        eq("no center hit region", 0, ArtworkRules.neighborStep(195, 100, 390, 200, true, true, true));
        eq("no hit region when no next exists", 0, ArtworkRules.neighborStep(380, 100, 390, 200, true, true, false));
        eq("no hit region when short", 0, ArtworkRules.neighborStep(10, 50, 390, 99, true, true, true));
        eq("no hit region outside cover row", 0, ArtworkRules.neighborStep(10, 0, 390, 200, true, true, true));
    }

    private static void rotation() {
        eq("rotation period", 30000, ArtworkRules.ROTATION_PERIOD_MS);
        eq("zero angle normalized", 10, ArtworkRules.rotationAngle(370, 0));
        eq("half turn", 190, ArtworkRules.rotationAngle(10, 15000));
        eq("full turn wraps", 10, ArtworkRules.rotationAngle(10, 30000));
        eq("negative angle normalized", 350, ArtworkRules.normalizeAngle(-10));
        eq("infinite angle fallback", 0, ArtworkRules.normalizeAngle(Float.POSITIVE_INFINITY));
        eq("negative elapsed preserves", 10, ArtworkRules.rotationAngle(10, -1));
        for (int i = 0; i < 32; i++) {
            boolean disc = (i & 1) != 0, playing = (i & 2) != 0, paused = (i & 4) != 0;
            boolean visible = (i & 8) != 0, reduced = (i & 16) != 0;
            eq("spin gate " + i, i == 11, ArtworkRules.spin(disc, playing, paused, visible, reduced));
        }
        float frozen = ArtworkRules.rotationAngle(342, 2000);
        eq("freeze at pause", 6, frozen);
        eq("resume from same angle", 18, ArtworkRules.rotationAngle(frozen, 1000));
    }

    private static void binding() {
        ArtworkRules.Binding b = new ArtworkRules.Binding();
        eq("unbound never delivers", false, b.current(0));
        eq("initial fallback", true, b.bind(null, false));
        eq("same fallback", false, b.bind("", false));
        eq("incoming A", true, b.bind("A", false));
        long a = b.ticket();
        eq("metadata changes do not replay", false, b.bind("A", false));
        eq("same callback still valid", true, b.current(a));
        eq("switch to disc", true, b.bind("A", true));
        eq("ignore late square", false, b.current(a));
        long disc = b.ticket();
        eq("shared album keeps position", false, b.bind("A", true));
        eq("disc still valid", true, b.current(disc));
        eq("new cover resets position", true, b.bind("B", true));
        long other = b.ticket();
        eq("return to original cover", true, b.bind("A", true));
        eq("reject A-B-A stale completion", false, b.current(disc));
        eq("reject B stale completion", false, b.current(other));
        eq("current cover valid", true, b.current(b.ticket()));
    }

    private static void loading() {
        ArtworkRules.Binding b = new ArtworkRules.Binding();
        eq("unbound request", 0, b.request());
        eq("unbound preview", false, b.allowsPreview(null));
        b.bind(null, false);
        eq("empty source never requests", 0, b.request());
        eq("empty source never previews", false, b.allowsPreview(""));
        b.bind("A", false);
        long a = b.request();
        eq("initial main request", true, a > 0);
        eq("pending preview", true, b.allowsPreview("A"));
        eq("pending is not full", false, b.hasFullImage("A"));
        eq("foreign preview", false, b.allowsPreview("B"));
        eq("paused rebind", false, b.bind("A", false));
        eq("no duplicate request on rebind", 0, b.request());
        eq("failure acknowledged", true, b.complete(a, false));
        eq("preview remains on failure", true, b.allowsPreview("A"));
        eq("failure is not full", false, b.hasFullImage("A"));
        eq("retry same URL", false, b.bind("A", false));
        long retry = b.request();
        eq("retry renews ticket", true, retry > a);
        eq("stale result cannot retire retry", false, b.complete(a, true));
        eq("retry still owns request", 0, b.request());
        eq("main replaces preview", true, b.complete(retry, true));
        eq("current main delivered", true, b.hasFullImage("A"));
        eq("different source is not full", false, b.hasFullImage("B"));
        eq("null source is not full", false, b.hasFullImage(null));
        eq("preview cannot downgrade", false, b.allowsPreview("A"));
        eq("duplicate failure ignored", false, b.complete(retry, false));
        eq("same source stays full", 0, b.request());
        b.bind("A", true);
        eq("switch to disc retains bitmap", 0, b.request());
        eq("switch to disc retains quality", false, b.allowsPreview("A"));
        eq("switch to disc retains main", true, b.hasFullImage("A"));
        b.bind("B", true);
        eq("old layer is not current", false, b.hasFullImage("A"));
        eq("new URL starts empty", false, b.hasFullImage("B"));
        long firstB = b.request();
        b.bind("C", true);
        long c = b.request();
        b.bind("B", true);
        long secondB = b.request();
        eq("B-C-B ignores original main", false, b.complete(firstB, true));
        eq("B-C-B ignores C failure", false, b.complete(c, false));
        eq("B-C-B ignores C preview", false, b.allowsPreview("C"));
        eq("B-C-B current preview", true, b.allowsPreview("B"));
        eq("B-C-B final main", true, b.complete(secondB, true));
        eq("B-C-B final quality", false, b.allowsPreview("B"));
        b.bind("D", true);
        long d = b.request();
        b.bind("D", false);
        eq("style change while pending", false, b.complete(d, true));
        eq("style change can complete coalesced request", true, b.complete(b.request(), true));
        b.bind("", false);
        eq("drop preview on clear", false, b.allowsPreview("D"));
        eq("cleared request", 0, b.request());
    }

    private static void transitions() {
        // Same cover: square -> disc restarts the disc at 0 degrees.
        ArtworkRules.Transition toDisc = ArtworkRules.transition(false, false, true, true, true);
        eq("same URL square to disc resets angle", true, toDisc.angleReset);
        eq("same URL square to disc keeps image", false, toDisc.discardImage);
        eq("same URL square to disc has no outgoing square", false, toDisc.outgoingSquare);
        eq("same URL square to disc has no square entrance", false, toDisc.enterSquare);

        // Same cover: disc -> square replays SparkAnim.enter(player slow) on the square.
        ArtworkRules.Transition toSquare = ArtworkRules.transition(false, true, false, true, true);
        eq("same URL disc to square keeps angle state", false, toSquare.angleReset);
        eq("same URL disc to square keeps image", false, toSquare.discardImage);
        eq("same URL disc to square has no outgoing square", false, toSquare.outgoingSquare);
        eq("same URL disc to square needs entrance", true, toSquare.enterSquare);
        eq("same URL disc to square hidden has no entrance", false,
                ArtworkRules.transition(false, true, false, true, false).enterSquare);
        eq("same URL disc to square reduced motion has no entrance", false,
                ArtworkRules.transition(false, true, false, false, true).enterSquare);
        eq("same URL disc to square reduced motion still keeps image", false,
                ArtworkRules.transition(false, true, false, false, true).discardImage);

        // Same cover and same style: no work at all.
        ArtworkRules.Transition same = ArtworkRules.transition(false, false, false, true, true);
        eq("same square stays put", false, same.angleReset || same.discardImage
                || same.outgoingSquare || same.enterSquare);
        ArtworkRules.Transition sameDisc = ArtworkRules.transition(false, true, true, true, true);
        eq("same disc stays put", false, sameDisc.angleReset || sameDisc.discardImage
                || sameDisc.outgoingSquare || sameDisc.enterSquare);
        eq("same URL disc to square reduced motion has no angle reset", false,
                ArtworkRules.transition(false, true, false, false, true).angleReset);
        eq("same URL square to disc reduced motion still resets angle", true,
                ArtworkRules.transition(false, false, true, false, true).angleReset);

        // Different URL: the original square-to-square outgoing image and new-source path.
        ArtworkRules.Transition newSquare = ArtworkRules.transition(true, false, false, true, true);
        eq("new URL square to square resets angle", true, newSquare.angleReset);
        eq("new URL square to square discards old image", true, newSquare.discardImage);
        eq("new URL square to square sends old image out", true, newSquare.outgoingSquare);
        eq("new URL square to square waits for picture entrance", false, newSquare.enterSquare);
        eq("new URL square to square reduced motion has no outgoing", false,
                ArtworkRules.transition(true, false, false, false, true).outgoingSquare);
        eq("new URL square to square hidden has no outgoing", false,
                ArtworkRules.transition(true, false, false, true, false).outgoingSquare);
        eq("new URL square to square reduced motion still discards", true,
                ArtworkRules.transition(true, false, false, false, true).discardImage);

        ArtworkRules.Transition newDisc = ArtworkRules.transition(true, false, true, true, true);
        eq("new URL square to disc resets angle", true, newDisc.angleReset);
        eq("new URL square to disc discards old image", true, newDisc.discardImage);
        eq("new URL square to disc has no outgoing square", false, newDisc.outgoingSquare);
        eq("new URL square to disc has no same-cover entrance", false, newDisc.enterSquare);

        ArtworkRules.Transition discToNewDisc = ArtworkRules.transition(true, true, true, true, true);
        eq("new URL disc to disc resets angle like original", true, discToNewDisc.angleReset);
        eq("new URL disc to disc discards old image", true, discToNewDisc.discardImage);
        eq("new URL disc to disc has no square outgoing", false, discToNewDisc.outgoingSquare);
        eq("new URL disc to disc has no same-cover entrance", false, discToNewDisc.enterSquare);

        ArtworkRules.Transition discToNewSquare = ArtworkRules.transition(true, true, false, true, true);
        eq("new URL disc to square resets angle", true, discToNewSquare.angleReset);
        eq("new URL disc to square discards old image", true, discToNewSquare.discardImage);
        eq("new URL disc to square has no disc outgoing square", false, discToNewSquare.outgoingSquare);
        eq("new URL disc to square entrance comes from the new picture", false, discToNewSquare.enterSquare);

        // Exhaustive gates over every combination.
        for (int i = 0; i < 32; i++) {
            boolean changed = (i & 1) != 0, oldDisc = (i & 2) != 0, disc = (i & 4) != 0;
            boolean animate = (i & 8) != 0, visible = (i & 16) != 0;
            ArtworkRules.Transition t = ArtworkRules.transition(changed, oldDisc, disc, animate, visible);
            eq("angle reset gate " + i, changed || (!oldDisc && disc), t.angleReset);
            eq("discard gate " + i, changed, t.discardImage);
            eq("outgoing gate " + i, changed && !disc && !oldDisc && animate && visible,
                    t.outgoingSquare);
            eq("entrance gate " + i, !changed && oldDisc && !disc && animate && visible, t.enterSquare);
            eq("outgoing and entrance exclusive " + i, false,
                    t.outgoingSquare && t.enterSquare);
        }
    }

    public static void main(String[] args) {
        layout();
        recordGeometry();
        gestures();
        rotation();
        binding();
        loading();
        transitions();
        System.out.println("ArtworkRulesTest: " + checks + " checks passed");
    }
}

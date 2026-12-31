package zone.yby.edgemusic;

import java.io.PrintWriter;
import java.util.Arrays;
import java.util.Random;

public final class PlayerVisualsTest {
    private static int checks;
    private static void check(boolean ok) { if (!ok) throw new AssertionError("visuals case " + checks); checks++; }
    public static void main(String[] args) throws Exception {
        check(PlayerVisuals.clockSize(96, 360, 800) == 96);
        check(PlayerVisuals.clockSize(128, 320, 800) == 96);
        check(PlayerVisuals.clockSize(128, 800, 300) == 66);
        check(PlayerVisuals.clockSize(72, 80, 90) == 32);
        check(PlayerVisuals.stageSwipe(true, 0, 70) == 2);
        check(PlayerVisuals.stageSwipe(false, 0, 70) == 0);
        check(PlayerVisuals.stageSwipe(true, 60, 69) == 0);
        check(PlayerVisuals.stageSwipe(true, -64, 5) == 1);
        check(PlayerVisuals.stageSwipe(false, 64, 4) == -1);
        check(PlayerVisuals.denseCue(true, 0, 1049));
        check(!PlayerVisuals.denseCue(true, 10, 1060));
        check(!PlayerVisuals.denseCue(false, 0, 300));
        check(!PlayerVisuals.denseCue(true, 1, -1));
        check(PlayerVisuals.playlistIndex("cover://3", 4) == 3);
        for (String bad : new String[]{null, "", "cover://-1", "cover://4", "cover://133333333333333", "https://example.invalid/3"})
            check(PlayerVisuals.playlistIndex(bad, 4) == 0);
        String[] panes = {"home", "search", "mine", "local", "library", "history", "offline", "local-detail", "library-detail", "player", "lyrics", "queue"};
        for (int i = 0; i < panes.length; i++) for (int j = 0; j < panes.length; j++) {
            check(PlayerVisuals.direction(panes[i], panes[j], false) == Integer.compare(j, i));
            check(PlayerVisuals.direction(panes[i], panes[j], true) == 0);
        }
        check(PlayerVisuals.direction("services", "player", false) == 0);
        check(PlayerVisuals.direction(null, "home", false) == 0);
        check(PlayerVisuals.sample(new int[]{0x00ff0000, 0xff555555}) == 0);
        check(PlayerVisuals.sample(new int[]{0xffcccccc, 0xffcccccc, 0xff0050ff}) == 0xff0050ff);
        check(PlayerVisuals.sample(new int[]{0xffcc5522, 0xffcc5522, 0xffff0000}) == 0xffcc5522);
        check(PlayerVisuals.select(0x1b0000, 0) == 0);
        check(PlayerVisuals.select(0x1c0000, 0) == 0xff1c0000);
        for (int n : new int[]{1, 2, 7, 16, 48, 256, 320}) {
            int[] data = new int[n*n]; Arrays.fill(data, 0xffc79560);
            PlayerVisuals.soften(data, n, 28);
            check(Arrays.stream(data).allMatch(v -> v == 0xffc79560));
        }
        int[] point = new int[81]; Arrays.fill(point, 0xff000000); point[40] = 0xffffffff;
        PlayerVisuals.soften(point, 9, 1);
        check((point[40] & 255) > 0 && (point[40] & 255) < 255 && point[39] == point[41] && point[31] == point[49]);
        Random random = new Random(35012);
        try (PrintWriter out = new PrintWriter(args[0], "UTF-8")) {
            for (int i = 0; i < 2048; i++) {
                int a = i % 4 == 0 ? (i % 256)*0x010101 : random.nextInt(1<<24);
                int b = i % 8 == 0 ? 0x898989 : random.nextInt(1<<24);
                int color = PlayerVisuals.select(a, b);
                int light = PlayerVisuals.tone(color, false), dark = PlayerVisuals.tone(color, true);
                check(color == 0 ? light == 0 && dark == 0 : PlayerVisuals.luminance(light) <= .13 && PlayerVisuals.luminance(dark) >= .36);
                out.printf("%d %d %d %d%n", a, b, light, dark);
            }
        }
        check(MotionRules.FAST == 150 && MotionRules.NORMAL == 200 && MotionRules.SLOW == 300);
        check(MotionRules.BURST_MS == 760 && MotionRules.AXIS_DP == 30 && MotionRules.SPLIT == .30f);
        try (PrintWriter out = new PrintWriter(args[1], "UTF-8")) {
            out.println(MotionRules.FAST + " " + MotionRules.NORMAL + " " + MotionRules.SLOW + " " + MotionRules.AXIS_DP
                + " " + MotionRules.X1 + " " + MotionRules.Y1 + " " + MotionRules.X2 + " " + MotionRules.Y2);
            for (int i = 0; i <= MotionRules.NORMAL; i++) {
                float time = i / (float) MotionRules.NORMAL;
                float enter = MotionRules.segment(time, true), leave = MotionRules.segment(time, false);
                check(enter >= 0 && enter <= 1 && leave >= 0 && leave <= 1);
                check(i <= 60 ? enter == 0 : leave == 1);
                out.println(i + " " + enter + " " + leave);
            }
            for (int i = 0; i < 96; i++) {
                MotionRules.Dot dot = new MotionRules.Dot(random);
                check(!dot.at(0) && !dot.at(1));
                for (int step = 0; step <= 32; step++) {
                    double time = step / 32d;
                    if (!dot.at(time)) continue;
                    check(dot.alpha >= 0 && dot.alpha <= 1 && dot.size > 0 && Math.hypot(dot.x, dot.y) <= 1.04);
                    out.println(dot.angle+" "+dot.start+" "+dot.end+" "+dot.delay+" "+dot.life+" "+dot.radius+" "+dot.phase
                        +" "+time+" "+dot.x+" "+dot.y+" "+dot.size+" "+dot.alpha);
                }
            }
        }
        System.out.println("PlayerVisualsTest: " + checks + " checks passed");
    }
}

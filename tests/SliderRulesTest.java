package zone.yby.edgemusic;

import java.io.PrintWriter;
import java.util.Random;

public final class SliderRulesTest {
    private static int checks;

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("slider case " + checks);
        checks++;
    }

    public static void main(String[] args) throws Exception {
        check(SliderRules.THUMB == 16 && SliderRules.TRACK == 6 && SliderRules.TOUCH_EXTRA == 10);
        check(SliderRules.center(0, 100) == 8 && SliderRules.center(1, 100) == 92);
        check(SliderRules.center(.25, 100) == 29 && SliderRules.center(.5, 7) == 8);
        check(SliderRules.valueAt(0, 100, 181234) == 0);
        check(SliderRules.valueAt(92, 100, 181234) == 181234);
        check(SliderRules.valueAt(50, 100, 11) == 6); // ties snap upwards
        check(SliderRules.valueAt(29, 100, 40) == 10);
        check(SliderRules.valueAt(101, 100, Integer.MAX_VALUE) == Integer.MAX_VALUE);
        check(SliderRules.valueAt(50, 100, 0) == 0 && SliderRules.ratio(10, 0) == 0);
        check(SliderRules.horizontalPan(-2, 1) && !SliderRules.horizontalPan(1.99, 0));
        check(!SliderRules.horizontalPan(2, -5));
        check(SliderRules.nudge(0, 10, -1) == 0 && SliderRules.nudge(4, 10, 1) == 5);
        check(SliderRules.nudge(Integer.MAX_VALUE, Integer.MAX_VALUE, 1) == Integer.MAX_VALUE);

        Random random = new Random(35014);
        try (PrintWriter out = new PrintWriter(args[0], "UTF-8")) {
            for (int max : new int[]{0, 1, 10, 44, 120, 181234, Integer.MAX_VALUE}) {
                for (double width : new double[]{0, 14, 16, 16.5, 17, 120, 260.25, 480}) {
                    for (int i = 0; i < 100; i++) {
                        double x = random.nextDouble() * (width + 60) - 30;
                        int value = (int) Math.round(random.nextDouble() * max);
                        double center = SliderRules.center(SliderRules.ratio(value, max), width);
                        int snapped = SliderRules.valueAt(x, width, max);
                        check(snapped >= 0 && snapped <= max);
                        if (width >= 17) check(SliderRules.valueAt(center, width, max) == value);
                        out.println(max + " " + width + " " + value + " " + center + " " + x + " " + snapped);
                    }
                }
            }
        }
        System.out.println("SliderRulesTest: " + checks + " checks passed");
    }
}

package zone.yby.edgemusic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class PlaylistRowsTest {
    private static void eq(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }
    public static void main(String[] args) {
        Entry inline = new Entry("netease", "u", "songs", "7", "B", "");
        Entry detail9 = new Entry("netease", "u", "songs", "9", "A", "Artist");
        detail9.cover = "https://image.invalid/a";
        Entry detail7 = new Entry("netease", "u", "songs", "7", "B", "Artist B");
        detail7.cover = "https://image.invalid/b";
        List<Entry> result = PlaylistRows.merge(Arrays.asList(inline), Arrays.asList("9", "7"), Arrays.asList(detail9, detail7));
        eq(2, result.size());
        eq("9", result.get(0).id); eq("A", result.get(0).title);
        eq("7", result.get(1).id);
        eq("https://image.invalid/b", result.get(1).cover);
        eq("Artist B", result.get(1).subtitle);
        List<Entry> noOrder = PlaylistRows.merge(Arrays.asList(inline), new ArrayList<String>(), Arrays.asList(detail7));
        eq(1, noOrder.size()); eq("https://image.invalid/b", noOrder.get(0).cover);
        System.out.println("PlaylistRowsTest: order preservation and missing detail/cover merge passed");
    }
}

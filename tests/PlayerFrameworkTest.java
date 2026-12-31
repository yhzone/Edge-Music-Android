package zone.yby.edgemusic;

import android.graphics.Bitmap;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.lang.reflect.Field;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** Measures production Android view trees. No recording, network, account or audio fixture. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, qualifiers="zh-rCN-458dpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
public class PlayerFrameworkTest {
    private static Field field(Object o, String name) throws Exception {
        Field f = o.getClass().getDeclaredField(name); f.setAccessible(true); return f;
    }
    private static Object get(Object o, String name) throws Exception { return field(o,name).get(o); }
    private static void set(Object o, String name, Object value) throws Exception { field(o,name).set(o,value); }
    private static void invoke(Object o, String name) throws Exception {
        java.lang.reflect.Method method = o.getClass().getDeclaredMethod(name); method.setAccessible(true); method.invoke(o);
    }
    private static int exact(int n) { return View.MeasureSpec.makeMeasureSpec(n, View.MeasureSpec.EXACTLY); }
    private static void measure(View view, int width, int height) {
        view.measure(exact(width),exact(height)); view.layout(0,0,width,height);
    }
    private static View find(View v, String name) {
        if (name.contentEquals(v.getContentDescription()==null ? "" : v.getContentDescription())) return v;
        if (v instanceof TextView && name.contentEquals(((TextView)v).getText())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)v;
            for (int i=0;i<group.getChildCount();i++) {
                View match=find(group.getChildAt(i),name); if (match!=null) return match;
            }
        }
        return null;
    }
    private static int countText(View v, String name) {
        int count = v instanceof TextView && name.contentEquals(((TextView)v).getText()) ? 1 : 0;
        if (v instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)v;
            for (int i=0;i<group.getChildCount();i++) count += countText(group.getChildAt(i),name);
        }
        return count;
    }
    @SuppressWarnings("unchecked")
    private void render(int w, int h, boolean wide, boolean record, boolean paused) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().get();
        Entry prev = new Entry("local", "device", "songs", "prev", "上一首", "示例 · 测试专辑");
        prev.cover = "content://test.invalid/prev";
        Entry e = new Entry("local", "device", "songs", "sample", "测试曲目", "示例 · 测试专辑");
        e.cover = "content://test.invalid/art";
        Entry next = new Entry("local", "device", "songs", "next", "下一首", "示例 · 测试专辑");
        next.cover = "content://test.invalid/next";
        ((List<Entry>)get(a,"queue")).add(prev);
        ((List<Entry>)get(a,"queue")).add(e);
        ((List<Entry>)get(a,"queue")).add(next);
        set(a,"currentIndex",1); set(a,"recordArtwork",record); set(a,"reduceMotion",true);
        set(a,"currentScreen",wide ? "lyrics" : "home"); set(a,"expanded",true);
        set(a,"currentDuration",211000L); set(a,"playbackPhase",paused ? "paused" : "playing");
        set(a,"playerReady",true); set(a,"bitrate",1701000);
        float d = a.getResources().getDisplayMetrics().density;
        set(a,"viewportWidth",w/(double)d); set(a,"viewportHeight",h/(double)d);
        invoke(a,"render");
        View root = (View)get(a,"windowLayer"); measure(root,w,h);
        PlayerArtwork art=(PlayerArtwork)get(a,"playerArtwork");
        ViewGroup pane=(ViewGroup)get(a,wide ? "sideContent" : "fullPlayerContent");
        View main=pane.getChildAt(pane.getChildCount()-2), tail=pane.getChildAt(pane.getChildCount()-1);
        View sleeve=(View)get(art,"sleeve"); ImageView image=(ImageView)get(art,"picture");
        System.out.printf("%dx%d @%.3f wide=%s disc=%s paused=%s pane=%dx%d art=%dx%d sleeve=%d label=%d controls=%d..%d actions=%d..%d%n",
            w,h,d,wide,record,paused,pane.getWidth(),pane.getHeight(),art.getWidth(),art.getHeight(),sleeve.getWidth(),image.getWidth(),main.getTop(),main.getBottom(),tail.getTop(),tail.getBottom());
        if (Boolean.getBoolean("legacy.player")) {
            assertEquals(0,art.getHeight()); assertTrue(tail.getTop() > pane.getHeight()); return;
        }
        assertSame(pane,art.getParent()); assertTrue(art.getHeight() > 0); assertTrue(sleeve.getWidth() > 0);
        // No previous/next small covers are added, measured, laid out or loaded around the sleeve.
        assertEquals(1, art.getChildCount());
        assertSame(sleeve, art.getChildAt(0));
        assertEquals(ArtworkRules.artPixels(art.getWidth(), art.getHeight(), d, false), sleeve.getWidth());
        assertFalse(ArtworkRules.showNeighbors(art.getWidth()/d, art.getHeight()/d, true));
        assertEquals(sleeve.getWidth(),sleeve.getHeight());
        assertEquals(art.getWidth()/2f,sleeve.getLeft()+sleeve.getWidth()/2f,1f);
        assertEquals(art.getHeight()/2f,sleeve.getTop()+sleeve.getHeight()/2f,1f);
        assertEquals(paused ? .92f : 1,sleeve.getScaleX(),.001f);
        assertEquals(Math.round(sleeve.getWidth()*(record ? .65f : 1)),image.getWidth());
        assertEquals(Ui.dp(a,40),main.getHeight()); assertEquals(Ui.dp(a,36),tail.getHeight());
        assertEquals(pane.getHeight()-pane.getPaddingBottom(),tail.getBottom());
        assertTrue(art.getBottom()<main.getTop()); assertTrue(main.getBottom()<=tail.getTop());
        assertEquals(View.VISIBLE,((View)get(art,"fallback")).getVisibility());
        Bitmap bmp=Bitmap.createBitmap(480,480,Bitmap.Config.ARGB_8888); bmp.eraseColor(0xff804020);
        art.preview(e.cover,bmp); measure(root,w,h);
        assertNotNull(image.getDrawable()); assertEquals(1f,((View)get(art,"label")).getAlpha(),0);
        assertEquals(View.INVISIBLE,((View)get(art,"fallback")).getVisibility());
        if (wide) assertEquals(2,((ViewGroup)get(a,"lyricsPane")).getChildCount());
        invoke(a,"render"); measure(root,w,h);
        assertSame(art,get(a,"playerArtwork")); assertTrue(art.getHeight()>0); assertNotNull(image.getDrawable());
        assertEquals(1, art.getChildCount()); assertSame(sleeve, art.getChildAt(0));
        assertTrue(sleeve.performClick()); measure(root,w,h);
        if (!wide) {
            ViewGroup lyrics=(ViewGroup)get(a,"lyricsPane"); assertNotNull(lyrics);
            assertNotNull(find(lyrics,a.getString(R.string.core_queue_title)));
            invoke(a,"goBack"); measure(root,w,h);
        } else {
            assertNull(get(a,"lyricsPane"));
            invoke(a,"openLyrics"); measure(root,w,h);
        }
        assertSame(art,get(a,"playerArtwork")); assertTrue(art.getHeight()>0); assertNotNull(image.getDrawable());
        if (w>=1076) {
            java.lang.reflect.Method settings=MainActivity.class.getDeclaredMethod("openSettingsDetail",String.class);
            settings.setAccessible(true); settings.invoke(a,"theme"); measure(root,w,h);
            ViewGroup content=(ViewGroup)get(a,"content");
            assertNull("相邻封面开关应已移除", find(content,a.getString(R.string.core_art_neighbors)));
            View switcher=find(content,a.getString(R.string.core_disc_style)); assertNotNull(switcher);
            assertTrue(switcher.performClick()); measure(root,w,h);
            assertEquals(!record,get(a,"recordArtwork"));
            invoke(a,"goBack"); measure(root,w,h);
            assertSame(art,get(a,"playerArtwork")); assertNotNull(image.getDrawable());
            assertEquals(Math.round(sleeve.getWidth()*(record?1:.65f)),image.getWidth());
        }
    }
    @Test public void tallPhone() throws Exception { render(1076,2375,false,true,true); render(1076,2375,false,false,false); }
    @Test @Config(qualifiers="zh-rCN-440dpi") public void portrait() throws Exception { render(1264,1668,false,true,true); }
    @Test @Config(qualifiers="zh-rCN-320dpi") public void split() throws Exception { render(1920,1220,true,true,true); }
    @Test @Config(qualifiers="zh-rCN-320dpi") public void smallLandscape() throws Exception {
        if (!Boolean.getBoolean("legacy.player")) render(1440,680,true,false,false);
    }
    @Test public void servicesHeader() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        for (boolean wide : new boolean[]{false, true}) {
            MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
            float d=a.getResources().getDisplayMetrics().density;
            set(a,"viewportWidth",wide ? 900d : 390d); set(a,"viewportHeight",800d);
            invoke(a,"openServices");
            View root=(View)get(a,"windowLayer");
            measure(root, Math.round((wide ? 900f : 390f)*d), Math.round(800f*d));
            // Narrow has the header title only; wide keeps the settings menu row plus detail heading,
            // matching Core's preferences builder. The removed duplicate was the third heading.
            int titles=countText(root,a.getString(R.string.core_services));
            assertEquals("服务页标题数量符合 Core",wide ? 2 : 1,titles);
        }
    }
    @Test public void scrub() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        MainActivity a=Robolectric.buildActivity(MainActivity.class).create().get();
        SeekBar slider=(SeekBar)Class.forName("zone.yby.edgemusic.PlaybackSlider")
            .getDeclaredConstructor(android.content.Context.class, Palette.class,boolean.class).newInstance(a,new Palette(false,"blue"),true);
        slider.setMax(211000); slider.setProgress(1000); measure(slider,800,104);
        final int[] startsStopsChanges = {0,0,0};
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar bar) { startsStopsChanges[0]++; }
            public void onStopTrackingTouch(SeekBar bar) { startsStopsChanges[1]++; }
            public void onProgressChanged(SeekBar bar, int p,boolean user) { if (user) startsStopsChanges[2]++; }
        });
        touch(slider,0,10); touch(slider,2,400); assertEquals(105500,slider.getProgress());
        touch(slider,3,400); assertEquals(1000,slider.getProgress());
        touch(slider,0,400); touch(slider,1,400); assertEquals(105500,slider.getProgress());
        assertArrayEquals(new int[]{2,2,3},startsStopsChanges);
    }
    @Test public void artworkStyleTransitions() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
        Palette palette=new Palette(false,"blue");
        Entry e=new Entry("local","device","songs","transition","过渡曲目","示例 · 测试专辑");
        e.cover="content://test.invalid/transition";
        PlayerArtwork.Actions actions=new PlayerArtwork.Actions() {
            public void step(int delta) { }
            public void lyrics() { }
            public void inspect() { }
            public void swipe(double xDp, double yDp) { }
        };
        PlayerArtwork art=new PlayerArtwork(a,palette,e,null,null,true,false,24,false,actions);
        FrameLayout host=new FrameLayout(a);
        host.addView(art,new FrameLayout.LayoutParams(600,600));
        a.setContentView(host);
        measure(host,600,600);
        art.bind(palette,e,null,null,true,false,24,false,true);
        measure(host,600,600);
        View label=(View)get(art,"label");
        ImageView image=(ImageView)get(art,"picture");
        Bitmap bmp=Bitmap.createBitmap(480,480,Bitmap.Config.ARGB_8888); bmp.eraseColor(0xff804020);
        art.preview(e.cover,bmp);
        measure(host,600,600);
        assertNotNull(image.getDrawable());
        assertEquals(1f,label.getAlpha(),0f);
        // Same URL square -> disc: Core rebuilds DiscArt at 0 degrees and a fresh motor.
        art.setAngle(57);
        art.bind(palette,e,null,null,true,false,24,false,true);
        assertEquals(0f,label.getRotation(),0.001f);
        art.bind(palette,e,null,null,true,true,24,false,true);
        assertEquals("same URL square to disc resets angle",0f,art.angle(),0.001f);
        assertEquals("same URL square to disc clears label rotation",0f,label.getRotation(),0.001f);
        assertNull("stopped motor is replaced on demand",get(art,"motor"));
        // Same URL disc -> square in reduced motion: no entrance, image stays put.
        art.setAngle(90);
        art.bind(palette,e,null,null,true,false,24,false,true);
        assertEquals(1f,label.getAlpha(),0f);
        assertEquals(1f,label.getScaleX(),0.001f);
        assertEquals(0f,label.getTranslationY(),0.001f);
        assertNotNull(image.getDrawable());
        // Same URL disc -> square with motion: SparkAnim.enter(player slow), .94 -> 1, 8dp -> 0.
        art.bind(palette,e,null,null,true,true,24,false,true);
        art.bind(palette,e,null,null,true,false,24,false,false);
        assertEquals("same URL disc to square starts at alpha 0",0f,label.getAlpha(),0.001f);
        assertEquals("same URL disc to square starts at .94",.94f,label.getScaleX(),0.001f);
        float density=a.getResources().getDisplayMetrics().density;
        assertEquals("same URL disc to square starts 8dp low",8f*density,label.getTranslationY(),0.01f);
        ((android.animation.ValueAnimator)get(art,"entrance")).end();
        assertEquals("square entrance settles at alpha 1",1f,label.getAlpha(),0.001f);
        assertEquals("square entrance settles at scale 1",1f,label.getScaleX(),0.001f);
        assertEquals("square entrance settles at 0dp",0f,label.getTranslationY(),0.001f);
        assertNotNull(image.getDrawable());
        // Different URL still takes the original square-to-square outgoing path.
        Entry other=new Entry("local","device","songs","other","另一首","示例 · 测试专辑");
        other.cover="content://test.invalid/other";
        art.bind(palette,other,null,null,true,false,24,false,false);
        assertEquals("new URL sends the old square out",View.VISIBLE,
                ((View)get(art,"outgoing")).getVisibility());
        assertEquals(0f,label.getAlpha(),0.001f);
        assertNull(image.getDrawable());
        assertEquals(View.VISIBLE,((View)get(art,"fallback")).getVisibility());
        assertEquals("new URL still resets angle",0f,art.angle(),0.001f);
        invoke(art,"finishEntrance");
        assertEquals(View.INVISIBLE,((View)get(art,"outgoing")).getVisibility());
        assertEquals(1f,label.getAlpha(),0.001f);
        // Paused square still uses the .92 sleeve scale.
        art.bind(palette,other,null,null,true,false,24,true,true);
        assertEquals(.92f,((View)get(art,"sleeve")).getScaleX(),0.001f);
    }
    private static void touch(SeekBar bar,int action,float x) {
        android.view.MotionEvent e=android.view.MotionEvent.obtain(0,1,action,x,52,0);
        try { assertTrue(bar.onTouchEvent(e)); } finally { e.recycle(); }
    }
}

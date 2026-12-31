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
    @SuppressWarnings("unchecked")
    private void render(int w, int h, boolean wide, boolean record, boolean paused) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().get();
        Entry e = new Entry("local", "device", "songs", "sample", "测试曲目", "示例 · 测试专辑");
        e.cover = "content://test.invalid/art";
        ((List<Entry>)get(a,"queue")).add(e);
        set(a,"currentIndex",0); set(a,"recordArtwork",record); set(a,"reduceMotion",true);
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
    private static void touch(SeekBar bar,int action,float x) {
        android.view.MotionEvent e=android.view.MotionEvent.obtain(0,1,action,x,52,0);
        try { assertTrue(bar.onTouchEvent(e)); } finally { e.recycle(); }
    }
}

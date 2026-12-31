package zone.yby.edgemusic;

import android.graphics.Bitmap;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.lang.reflect.Field;
import java.util.ArrayList;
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
        ViewGroup controls=((ViewGroup)main).getChildCount()>0 && ((ViewGroup)main).getChildAt(0) instanceof ViewGroup
            ? (ViewGroup)((ViewGroup)main).getChildAt(0) : null;
        assertNotNull(controls);
        View play=find(controls,a.getString(R.string.core_pause_music));
        if (play==null) play=find(controls,a.getString(R.string.core_play_music));
        assertNotNull("应能找到主播放按钮",play);
        assertEquals("主播放按钮应位于控制行水平中心",controls.getWidth()/2f,
            play.getLeft()+play.getWidth()/2f,1f);
        assertEquals(pane.getHeight()-pane.getPaddingBottom(),tail.getBottom());
        assertTrue(art.getBottom()<main.getTop()); assertTrue(main.getBottom()<=tail.getTop());
        assertEquals(View.VISIBLE,((View)get(art,"fallback")).getVisibility());
        Bitmap bmp=Bitmap.createBitmap(480,480,Bitmap.Config.ARGB_8888); bmp.eraseColor(0xff804020);
        art.preview(e.cover,bmp); measure(root,w,h);
        assertNotNull(image.getDrawable()); assertEquals(1f,((View)get(art,"label")).getAlpha(),0);
        assertEquals(View.INVISIBLE,((View)get(art,"fallback")).getVisibility());
        // Header, hidden rhythm meter and the scrolling lyric body.
        if (wide) assertEquals(3,((ViewGroup)get(a,"lyricsPane")).getChildCount());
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
    @Test public void immersiveSystemBarsAndInsets() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
        android.view.WindowInsets bars=new android.view.WindowInsets.Builder()
            .setInsets(android.view.WindowInsets.Type.systemBars(), android.graphics.Insets.of(30,10,40,20)).build();
        SystemBars.Insets read=SystemBars.read(bars);
        assertEquals(10,read.top); assertEquals(20,read.bottom);
        assertEquals(30,read.left); assertEquals(40,read.right);
        set(a,"systemTop",24); set(a,"systemBottom",48);
        set(a,"systemLeft",6); set(a,"systemRight",7);
        set(a,"viewportWidth",390d); set(a,"viewportHeight",800d);
        invoke(a,"render");
        View root=(View)get(a,"root");
        assertEquals(24+Ui.dp(a,LayoutRules.ROOT_TOP),root.getPaddingTop());
        assertEquals(48+Ui.dp(a,LayoutRules.ROOT_BOTTOM),root.getPaddingBottom());
        assertEquals(6+Ui.dp(a,LayoutRules.horizontalInset(false)),root.getPaddingLeft());
        assertEquals(7+Ui.dp(a,LayoutRules.horizontalInset(false)),root.getPaddingRight());
        assertEquals(android.graphics.Color.TRANSPARENT,a.getWindow().getStatusBarColor());
        assertEquals(android.graphics.Color.TRANSPARENT,a.getWindow().getNavigationBarColor());
    }
    @Test public void themeSaveFailureWarning() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
        set(a,"themeSaveFailed",true);
        java.lang.reflect.Method detail=MainActivity.class.getDeclaredMethod("openSettingsDetail",String.class);
        detail.setAccessible(true); detail.invoke(a,"theme");
        View root=(View)get(a,"windowLayer"); measure(root,1080,2200);
        ViewGroup content=(ViewGroup)get(a,"content");
        assertNotNull("保存失败时应显示 Core 警告", find(content,a.getString(R.string.core_save_failed)));
    }
    @Test @SuppressWarnings("unchecked") public void discoveryLayout() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
        set(a,"cookie","stub=value"); set(a,"directScope","scope");
        set(a,"discoveryRequested",true); set(a,"discoveryLoading",false);
        set(a,"currentScreen","home"); set(a,"expanded",false);
        float d=a.getResources().getDisplayMetrics().density;
        set(a,"viewportWidth",390d); set(a,"viewportHeight",800d);
        List<Entry> songs=(List<Entry>)get(a,"discoverySongs");
        for (int i=0;i<4;i++) songs.add(new Entry("netease","scope","songs","s"+i,"歌曲"+i,"歌手"+i));
        ((List<Entry>)get(a,"discoveryDaily")).add(songs.get(0));
        ((List<Entry>)get(a,"discoveryMix")).add(songs.get(1));
        ((List<Entry>)get(a,"discoveryPicks")).add(new Entry("netease","scope","playlists","p1","推荐歌单",""));
        ((List<Entry>)get(a,"discoveryCharts")).add(new Entry("netease","scope","playlists","c1","排行榜歌单",""));
        ((List<Entry>)get(a,"history")).add(songs.get(0));
        invoke(a,"render");
        View root=(View)get(a,"windowLayer"); measure(root,Math.round(390f*d),Math.round(800f*d));
        assertNotNull(find(root,a.getString(R.string.core_rec_tracks)));
        assertNotNull(find(root,a.getString(R.string.core_songs_all)));
        assertNotNull(find(root,a.getString(R.string.core_rec_lists)));
        assertNotNull(find(root,a.getString(R.string.core_rec_charts)));
        assertNotNull(find(root,a.getString(R.string.core_rec_more)));
        assertNotNull(find(root,a.getString(R.string.core_source_ncm)));
        assertNull("发现页不应再放临时常用入口",find(root,"常用入口"));
        assertNull("发现页不应再放临时最近播放",find(root,"最近播放"));
    }
    @Test public void songMenuPanel() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
        View root=(View)get(a,"windowLayer"); measure(root,1080,2200);
        Entry e=new Entry("netease","scope","songs","menu1","菜单歌曲","歌手 · 专辑");
        java.lang.reflect.Method menu=MainActivity.class.getDeclaredMethod("songMenu",Entry.class);
        menu.setAccessible(true); menu.invoke(a,e);
        android.app.Dialog dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertNotNull("歌曲菜单应打开",dialog);
        assertTrue(dialog.isShowing());
        View decor=dialog.getWindow().getDecorView();
        measure(decor,1080,1800);
        assertNotNull(find(decor,a.getString(R.string.core_song_manage)));
        assertNotNull(find(decor,"本机歌单"));
    }
    @Test public void searchLayout() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
        set(a,"currentScreen","search"); set(a,"searchDraft",""); set(a,"searchText","");
        a.getSharedPreferences("edgemusic_android_v1",android.content.Context.MODE_PRIVATE)
            .edit().putString("recent","测试歌手").commit();
        float d=a.getResources().getDisplayMetrics().density;
        set(a,"viewportWidth",390d); set(a,"viewportHeight",800d);
        invoke(a,"render");
        View root=(View)get(a,"windowLayer"); measure(root,Math.round(390f*d),Math.round(800f*d));
        ViewGroup content=(ViewGroup)get(a,"content");
        ViewGroup bar=(ViewGroup)content.getChildAt(0);
        TextView search=(TextView)find(bar,a.getString(R.string.core_search_action));
        assertNotNull(search); assertFalse("空搜索词时搜索按钮应禁用",search.isEnabled());
        assertNotNull(find(root,a.getString(R.string.core_search_history)));
        assertNotNull(find(root,a.getString(R.string.core_history_clear_terms)));
        assertNotNull(find(root,a.getString(R.string.core_delete_term)));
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
    @SuppressWarnings("unchecked")
    private static List<Object> activeFades(PlayerMotion motion) throws Exception {
        return (List<Object>)get(motion,"active");
    }
    private static android.animation.ValueAnimator fadeAnimator(Object fade) throws Exception {
        return (android.animation.ValueAnimator)get(fade,"animator");
    }
    private static View fadeView(Object fade) throws Exception { return (View)get(fade,"view"); }
    private static void stopMotion(MainActivity a) throws Exception {
        PlayerMotion motion=(PlayerMotion)get(a,"paneMotion");
        motion.stop((ViewGroup)get(a,"mainPane"));
    }
    private static void call(MainActivity a,String name,String arg) throws Exception {
        java.lang.reflect.Method method=MainActivity.class.getDeclaredMethod(name,String.class);
        method.setAccessible(true); method.invoke(a,arg);
    }
    @Test public void transitionRulesAndCredentialGuard() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        // Index.ets pageMotion('tabs', 12, .995), MusicPage mini/detail motion.
        assertEquals(200,PlayerMotion.enterDuration());
        assertEquals(150,PlayerMotion.leaveDuration());
        assertEquals(12,PlayerMotion.SETTINGS_RISE);
        assertEquals(.995f,PlayerMotion.SETTINGS_SCALE,0.0001f);
        assertEquals(.97f,PlayerMotion.MINI_SCALE,0.0001f);
        assertEquals(10,PlayerMotion.detailEnterX(true));
        assertEquals(24,PlayerMotion.detailEnterX(false));
        assertEquals(-6,PlayerMotion.detailLeaveX(true));
        assertEquals(12,PlayerMotion.detailLeaveX(false));
        MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
        EditText plain=new EditText(a); plain.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        assertFalse(PlayerMotion.containsCredentialInput(plain));
        EditText secret=new EditText(a);
        secret.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        assertTrue("密码输入值不得进入离场快照",PlayerMotion.containsCredentialInput(secret));
        LinearLayout holder=new LinearLayout(a); holder.addView(plain); holder.addView(secret);
        assertTrue(PlayerMotion.containsCredentialInput(holder));
    }
    @Test public void settingsChromeTransitions() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        for (boolean wide : new boolean[]{false,true}) {
            MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
            set(a,"reduceMotion",false);
            float d=a.getResources().getDisplayMetrics().density;
            int w=Math.round((wide ? 900f : 390f)*d), h=Math.round(800f*d);
            set(a,"viewportWidth",(double)w/d); set(a,"viewportHeight",(double)h/d);
            invoke(a,"render");
            View root=(View)get(a,"windowLayer"); measure(root,w,h);
            // Core: the preferences root enters with .995/12dp/200ms as one unit.
            invoke(a,"openSettings"); measure(root,w,h);
            View header=(View)get(a,"headerBar"), menu=(View)get(a,"settingsScroll"), pane=(View)get(a,"mainPane");
            float rise=12f*d;
            assertEquals("设置标题栏随区域入场",0f,header.getAlpha(),.001f);
            assertEquals(rise,header.getTranslationY(),1f);
            assertEquals(.995f,header.getScaleX(),.001f);
            assertEquals("设置主内容入场",0f,pane.getAlpha(),.001f);
            assertEquals(rise,pane.getTranslationY(),1f);
            assertEquals(.995f,pane.getScaleX(),.001f);
            if (wide) {
                assertEquals(View.VISIBLE,menu.getVisibility());
                assertEquals("宽屏菜单同步入场",0f,menu.getAlpha(),.001f);
                assertEquals(rise,menu.getTranslationY(),1f);
                assertEquals(.995f,menu.getScaleX(),.001f);
            } else assertEquals(View.GONE,menu.getVisibility());
            stopMotion(a);
            // Closing settings leaves a short opacity-only copy, never an interactive form.
            invoke(a,"goBack"); measure(root,w,h);
            PlayerMotion motion=(PlayerMotion)get(a,"paneMotion");
            List<Object> fades=activeFades(motion);
            assertFalse("关闭设置保留视觉离场",fades.isEmpty());
            for (Object fade : new java.util.ArrayList<>(fades)) {
                assertEquals(MotionRules.FAST,fadeAnimator(fade).getDuration());
                assertEquals(0f,fadeView(fade).getTranslationX(),.01f);
                assertFalse("离场快照不可交互",fadeView(fade).isClickable());
            }
            for (Object fade : new java.util.ArrayList<>(fades)) fadeAnimator(fade).end();
            assertTrue(activeFades(motion).isEmpty());
            // Reduced motion enters without the transition and lands directly.
            set(a,"reduceMotion",true);
            invoke(a,"openSettings"); measure(root,w,h);
            assertEquals(1f,header.getAlpha(),.001f);
            assertEquals(0f,header.getTranslationY(),.5f);
            assertEquals(1f,header.getScaleX(),.001f);
            assertEquals(1f,pane.getAlpha(),.001f);
            assertEquals(0f,pane.getTranslationY(),.5f);
            assertEquals(1f,pane.getScaleX(),.001f);
            stopMotion(a);
        }
    }
    @Test public void settingsDetailMotion() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        for (boolean wide : new boolean[]{false,true}) {
            MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
            set(a,"reduceMotion",false);
            float d=a.getResources().getDisplayMetrics().density;
            int w=Math.round((wide ? 900f : 390f)*d), h=Math.round(800f*d);
            set(a,"viewportWidth",(double)w/d); set(a,"viewportHeight",(double)h/d);
            invoke(a,"render");
            View root=(View)get(a,"windowLayer"); measure(root,w,h);
            call(a,"openSettingsDetail","theme"); measure(root,w,h);
            stopMotion(a);
            View pane=(View)get(a,"mainPane");
            call(a,"openSettingsDetail","play"); measure(root,w,h);
            PlayerMotion motion=(PlayerMotion)get(a,"paneMotion");
            List<Object> fades=activeFades(motion);
            assertEquals("旧详情退场",1,fades.size());
            Object fade=fades.get(0); View oldCopy=fadeView(fade);
            assertEquals(MotionRules.FAST,fadeAnimator(fade).getDuration());
            assertFalse("旧详情快照不可交互",oldCopy.isClickable());
            assertEquals("新详情保持 x 入场",(wide ? 10f : 24f)*d,pane.getTranslationX(),1f);
            assertEquals(0f,pane.getAlpha(),.001f);
            fadeAnimator(fade).end();
            assertEquals("旧详情按 detailMotion 位移离场",(wide ? -6f : 12f)*d,oldCopy.getTranslationX(),1f);
            assertEquals(0f,oldCopy.getAlpha(),.001f);
            assertTrue(activeFades(motion).isEmpty());
            stopMotion(a);
        }
    }
    @Test public void lyricsRhythmGateAndVisibility() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
        Palette palette=new Palette(false,"blue");
        List<LyricParser.Line> lines=new ArrayList<>();
        lines.add(new LyricParser.Line(0,"第一行"));
        lines.add(new LyricParser.Line(1000,"第二行"));
        LyricsPane.Actions actions=new LyricsPane.Actions() {
            public void close() { }
            public void options() { }
            public void stage() { }
            public void queue() { }
            public void step(int delta) { }
            public void toggle() { }
            public void seek(long position) { }
            public void retry() { }
        };
        LyricsPane pane=new LyricsPane(a,palette,lines,null,new LyricsPane.Style(),true,actions);
        FrameLayout host=new FrameLayout(a); host.addView(pane,new FrameLayout.LayoutParams(-1,-1));
        a.setContentView(host); measure(host,800,1200);
        if (!pane.isAttachedToWindow()) set(pane,"attached",true);
        RhythmMeterView meter=(RhythmMeterView)get(pane,"rhythmMeter");
        assertEquals("律动默认关闭时不显示频段条",View.GONE,meter.getVisibility());
        pane.setRhythm(true);
        assertEquals("有歌词且未浏览时显示频段条",View.VISIBLE,meter.getVisibility());
        assertFalse("未播放时门控关闭",pane.rhythmActive());
        assertFalse((Boolean)get(meter,"active"));
        pane.update(0,10000,true,true,false,false,"ready",0,true);
        assertTrue("播放、前台、有歌词时门控打开",pane.rhythmActive());
        assertTrue((Boolean)get(meter,"active"));
        pane.setBands(.8f,.5f,.2f);
        assertEquals(.8f,(Float)get(meter,"bass"),.0001f);
        assertEquals(.5f,(Float)get(meter,"mids"),.0001f);
        assertEquals(.2f,(Float)get(meter,"treble"),.0001f);
        pane.setBrowsing(true);
        assertEquals("浏览歌词时隐藏频段条",View.GONE,meter.getVisibility());
        assertFalse("浏览时门控关闭",pane.rhythmActive());
        assertEquals("浏览时清空频段",0f,(Float)get(meter,"bass"),0f);
        pane.setBrowsing(false);
        assertEquals(View.VISIBLE,meter.getVisibility());
        assertTrue(pane.rhythmActive());
        pane.setBands(.7f,.4f,.1f);
        pane.update(0,10000,false,true,false,false,"ready",0,true);
        assertFalse("暂停时门控关闭",pane.rhythmActive());
        assertFalse((Boolean)get(meter,"active"));
        assertEquals("暂停时清空频段",0f,(Float)get(meter,"bass"),0f);
        pane.update(0,10000,true,true,false,false,"ready",0,true);
        pane.update(0,10000,true,true,false,false,"ready",0,false);
        assertFalse("后台时门控关闭",pane.rhythmActive());
        pane.update(0,10000,true,true,false,false,"ready",0,true);
        pane.updatePlaybackPhase("loading");
        assertFalse("加载时不驱动频段",pane.rhythmActive());
        pane.updatePlaybackPhase("failed");
        assertFalse("失败时不驱动频段",pane.rhythmActive());
        pane.updatePlaybackPhase("playing");
        assertTrue(pane.rhythmActive());
        pane.setRhythm(false);
        assertEquals(View.GONE,meter.getVisibility());
        assertFalse(pane.rhythmActive());
        pane.setRhythm(true);
        pane.setBands(.6f,.3f,.1f);
        pane.release();
        assertEquals("释放后隐藏频段条",View.GONE,meter.getVisibility());
        assertEquals("释放后清空频段",0f,(Float)get(meter,"bass"),0f);
        LyricsPane empty=new LyricsPane(a,palette,new ArrayList<LyricParser.Line>(),null,new LyricsPane.Style(),true,actions);
        empty.setRhythm(true);
        assertEquals("没有歌词时不显示频段条",View.GONE,((RhythmMeterView)get(empty,"rhythmMeter")).getVisibility());
        assertFalse(empty.rhythmActive());
    }
    @Test public void visualizerRhythmUnavailableDoesNotCrash() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        final int[] callbacks = {0};
        VisualizerRhythm.Listener listener = (bass, mids, treble) -> callbacks[0]++;
        VisualizerRhythm none = new VisualizerRhythm(0, listener);
        assertFalse("无音频会话不应启动",none.start());
        assertFalse(none.isRunning());
        none.stop();
        none.release();
        assertFalse("释放后不能重启",none.start());
        VisualizerRhythm invalid = new VisualizerRhythm(-1, listener);
        assertFalse("无效会话不应启动",invalid.start());
        invalid.release();
        // A non-zero session must fail cleanly or start and release cleanly; never crash.
        VisualizerRhythm candidate = new VisualizerRhythm(12345, listener);
        if (candidate.start()) {
            assertTrue(candidate.isRunning());
            candidate.stop();
            assertFalse("停止后不再运行",candidate.isRunning());
            assertNull("停止必须释放 Visualizer",get(candidate,"visualizer"));
        }
        candidate.release();
        assertEquals(0, callbacks[0]);
        assertEquals(1024,VisualizerRhythm.captureSize(new int[]{512,2048}));
        assertEquals(512,VisualizerRhythm.captureSize(new int[]{512,512}));
        assertEquals(2048,VisualizerRhythm.captureSize(new int[]{2048,4096}));
        assertEquals(1024,VisualizerRhythm.captureSize(null));
    }
    @Test public void lyricsPreviewFollowsTarget() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
        Palette palette=new Palette(false,"blue");
        List<LyricParser.Line> lines=new ArrayList<>();
        lines.add(new LyricParser.Line(0,"第一行"));
        lines.add(new LyricParser.Line(500,"第二行"));
        LyricsPane.Actions actions=new LyricsPane.Actions() {
            public void close() { }
            public void options() { }
            public void stage() { }
            public void queue() { }
            public void step(int delta) { }
            public void toggle() { }
            public void seek(long position) { }
            public void retry() { }
        };
        LyricsPane pane=new LyricsPane(a,palette,lines,null,new LyricsPane.Style(),true,actions);
        FrameLayout host=new FrameLayout(a); host.addView(pane,new FrameLayout.LayoutParams(-1,-1));
        a.setContentView(host); measure(host,800,1200);
        pane.update(0,1000,true,true,false,false,"ready",0,true);
        assertEquals(0,((Integer)get(pane,"active")).intValue());
        pane.preview(700);
        assertTrue("拖动时应进入预览",pane.previewing());
        assertEquals(1,((Integer)get(pane,"active")).intValue());
        pane.clearPreview();
        assertFalse("松手后应退出预览",pane.previewing());
        assertEquals(0,((Integer)get(pane,"active")).intValue());
        pane.release();
    }
    @Test public void rhythmPermissionDeniedKeepsSwitchOff() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
        assertFalse("启动时不自动开启律动",(Boolean)get(a,"rhythm"));
        assertNull("启动时不自动请求权限",org.robolectric.Shadows.shadowOf(a).getLastRequestedPermission());
        java.lang.reflect.Method toggle=MainActivity.class.getDeclaredMethod("toggleRhythm");
        toggle.setAccessible(true);
        toggle.invoke(a);
        org.robolectric.shadows.ShadowActivity.PermissionsRequest request=
            org.robolectric.Shadows.shadowOf(a).getLastRequestedPermission();
        assertNotNull("打开开关时才请求权限",request);
        assertEquals(MainActivity.REQUEST_RECORD_AUDIO,request.requestCode);
        assertEquals(android.Manifest.permission.RECORD_AUDIO,request.requestedPermissions[0]);
        assertFalse("授权结果前不开启设置",(Boolean)get(a,"rhythm"));
        a.onRequestPermissionsResult(MainActivity.REQUEST_RECORD_AUDIO,
            new String[]{android.Manifest.permission.RECORD_AUDIO},
            new int[]{android.content.pm.PackageManager.PERMISSION_DENIED});
        assertFalse("拒绝权限后保持关闭",(Boolean)get(a,"rhythm"));
        assertTrue("拒绝权限后提示需要权限",((String)get(a,"status")).contains("权限"));
        assertFalse("拒绝权限不写入开启设置",a.getSharedPreferences("edgemusic_android_v1",0).getBoolean("rhythm",false));
        org.robolectric.Shadows.shadowOf(a).grantPermissions(android.Manifest.permission.RECORD_AUDIO);
        toggle.invoke(a);
        assertTrue("授权后手动打开生效",(Boolean)get(a,"rhythm"));
        toggle.invoke(a);
        assertFalse("再次点击关闭律动",(Boolean)get(a,"rhythm"));
    }
    @Test public void rhythmSavedWithoutPermissionStaysOff() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        org.robolectric.RuntimeEnvironment.getApplication()
            .getSharedPreferences("edgemusic_android_v1",0).edit().putBoolean("rhythm",true).apply();
        MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
        assertFalse("已有设置但无权限时保持关闭",(Boolean)get(a,"rhythm"));
        assertTrue("提示需要权限",((String)get(a,"status")).contains("权限"));
        assertNull("启动时仍不自动请求权限",org.robolectric.Shadows.shadowOf(a).getLastRequestedPermission());
    }
    @SuppressWarnings("unchecked")
    @Test public void miniCoverTransitionAndClearQueue() throws Exception {
        if (Boolean.getBoolean("legacy.player")) return;
        MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
        float d=a.getResources().getDisplayMetrics().density;
        int w=Math.round(390f*d), h=Math.round(800f*d);
        set(a,"viewportWidth",(double)w/d); set(a,"viewportHeight",(double)h/d);
        List<Entry> queue=(List<Entry>)get(a,"queue");
        Entry first=new Entry("local","device","songs","mini1","第一首","示例 · 测试专辑");
        first.cover="content://test.invalid/mini1";
        Entry second=new Entry("local","device","songs","mini2","第二首","示例 · 测试专辑");
        second.cover="content://test.invalid/mini2";
        queue.add(first); queue.add(second);
        set(a,"currentIndex",0); set(a,"currentScreen","home");
        set(a,"expanded",false); set(a,"queueOpen",false); set(a,"reduceMotion",true);
        invoke(a,"render");
        View root=(View)get(a,"windowLayer"); measure(root,w,h);
        View oldMini=(View)get(a,"miniArt"); View summary=(View)get(a,"miniSummary");
        assertNotNull(oldMini); assertEquals(View.VISIBLE,((View)get(a,"miniBar")).getVisibility());
        assertTrue(oldMini.getWidth()>0);
        set(a,"reduceMotion",false);
        set(a,"currentIndex",1);
        invoke(a,"render"); measure(root,w,h);
        PlayerMotion motion=(PlayerMotion)get(a,"paneMotion");
        View newMini=(View)get(a,"miniArt");
        assertNotSame("源变化重建迷你封面",oldMini,newMini);
        assertNull("旧迷你封面被移除，不与新图错配",oldMini.getParent());
        assertSame(newMini,((ViewGroup)summary).getChildAt(0));
        assertEquals(2,((ViewGroup)summary).getChildCount());
        Object fade=get(motion,"miniFade");
        assertNotNull("旧迷你封面保留 150ms 淡出",fade);
        assertEquals(MotionRules.FAST,fadeAnimator(fade).getDuration());
        assertFalse("旧迷你封面快照不可交互",fadeView(fade).isClickable());
        assertEquals("新迷你封面按 .97 立即入场",.97f,newMini.getScaleX(),.001f);
        assertEquals(0f,newMini.getAlpha(),.001f);
        fadeAnimator(fade).end();
        assertNull(get(motion,"miniFade"));
        // Existing leaveBars path stays for clearing the queue from the home page.
        newMini.setAlpha(1); newMini.setScaleX(1);
        invoke(a,"clearQueue"); measure(root,w,h);
        assertTrue(queue.isEmpty());
        assertEquals(-1,get(a,"currentIndex"));
        assertEquals(View.GONE,((View)get(a,"miniBar")).getVisibility());
        assertEquals("",get(a,"miniKey"));
        assertNull(get(a,"miniArt"));
        Object chrome=get(motion,"chrome");
        assertNotNull("清空队列保留迷你栏离场",chrome);
        assertEquals(MotionRules.FAST,((android.animation.ValueAnimator)chrome).getDuration());
        ((android.animation.ValueAnimator)chrome).end();
        assertNull(get(motion,"chrome"));
        stopMotion(a);
    }
    private static void touch(SeekBar bar,int action,float x) {
        android.view.MotionEvent e=android.view.MotionEvent.obtain(0,1,action,x,52,0);
        try { assertTrue(bar.onTouchEvent(e)); } finally { e.recycle(); }
    }
}

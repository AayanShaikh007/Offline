package com.ayaanshaikh.offline;

import static org.junit.Assert.*;
import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(org.robolectric.RobolectricTestRunner.class)
@Config(sdk = {26, 35}, qualifiers = "w360dp-h800dp-xhdpi")
public class MusicUiTest {
    private View description(View root, String name) {
        if (name.contentEquals(root.getContentDescription() == null ? "" : root.getContentDescription())) return root;
        if (root instanceof ViewGroup group) for (int i=0;i<group.getChildCount();i++) { View v=description(group.getChildAt(i),name);if(v!=null)return v; }
        return null;
    }
    private boolean text(View root,String value) {
        if(root instanceof TextView t && value.contentEquals(t.getText()))return true;
        if(root instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)if(text(g.getChildAt(i),value))return true;
        return false;
    }
    @Test public void playerDisplaysActualStateAndExposesAccessibleControls() {
        try(var controller=Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity=controller.get();
            GlassPlayer player=new GlassPlayer(activity,()->null,true,()->{});
            activity.setContentView(player);
            player.render(new PlaybackService.Now("Passage","Roary","audio.m4a",65000,203000,true,true,""));
            assertTrue(text(player,"Passage"));assertTrue(text(player,"Roary"));assertTrue(text(player,"1:05"));assertTrue(text(player,"3:23"));
            assertNotNull(description(player,"Pause"));assertTrue(description(player,"Playback position").isEnabled());
            player.render(new PlaybackService.Now("Passage","Roary","audio.m4a",0,0,false,false,"Audio unavailable"));
            assertTrue(text(player,"Audio unavailable"));assertFalse(description(player,"Playback position").isEnabled());assertNotNull(description(player,"Play"));
        }
    }
    @Test public void decorativeMotionStopsWhenHiddenPausedAndDetached() {
        try(var controller=Robolectric.buildActivity(Activity.class).setup()) {
            RecordArt record=new RecordArt(controller.get(),true);controller.get().setContentView(record);
            org.robolectric.util.ReflectionHelpers.setStaticField(android.animation.ValueAnimator.class, "sDurationScale", 1f);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            // ActivityController has no real WindowManager. Model its visibility dispatch explicitly.
            Object attach = org.robolectric.util.ReflectionHelpers.getField(record, "mAttachInfo");
            org.robolectric.util.ReflectionHelpers.setField(attach, "mWindowVisibility", View.VISIBLE);
            record.dispatchWindowVisibilityChanged(View.VISIBLE);
            record.setPlayback(true,.4f);assertTrue("attached=" + record.isAttachedToWindow() + " shown=" + record.isShown() + " window=" + record.getWindowVisibility() + " enabled=" + android.animation.ValueAnimator.areAnimatorsEnabled(), record.hasMotion());
            record.setVisibility(View.GONE);assertFalse(record.hasMotion());
            record.setVisibility(View.VISIBLE);assertTrue(record.hasMotion());
            org.robolectric.util.ReflectionHelpers.setField(attach, "mWindowVisibility", View.GONE);
            record.dispatchWindowVisibilityChanged(View.GONE);assertFalse(record.hasMotion());
            org.robolectric.util.ReflectionHelpers.setField(attach, "mWindowVisibility", View.VISIBLE);
            record.dispatchWindowVisibilityChanged(View.VISIBLE);assertTrue(record.hasMotion());
            org.robolectric.util.ReflectionHelpers.setStaticField(android.animation.ValueAnimator.class, "sDurationScale", 0f);
            record.setPlayback(true,.5f);assertFalse(record.hasMotion());
            org.robolectric.util.ReflectionHelpers.setStaticField(android.animation.ValueAnimator.class, "sDurationScale", 1f);
            record.setPlayback(false,.5f);assertFalse(record.hasMotion());
            record.setPlayback(true,.6f);controller.get().setContentView(new View(controller.get()));assertFalse(record.hasMotion());
        }
    }
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = 26, qualifiers = "w360dp-h800dp-xhdpi")
    public void renderLibraryAndPlayerAtPhoneSize() throws Exception {
        var field=OfflineStore.class.getDeclaredField("instance");field.setAccessible(true);field.set(null,null);
        var service = Robolectric.buildService(PlaybackService.class).create();
        org.robolectric.Shadows.shadowOf(org.robolectric.RuntimeEnvironment.getApplication()).setComponentNameAndServiceForBindService(
                new android.content.ComponentName(org.robolectric.RuntimeEnvironment.getApplication(), PlaybackService.class),
                service.get().onBind(new android.content.Intent()));
        try(var controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity=controller.get();OfflineStore store=OfflineStore.get(activity);
            PlaylistLink link=new PlaylistLink(PlaylistLink.YOUTUBE,"PL0123456789abc");store.add(link);
            store.snapshot(link,new OfflineStore.Snapshot("Late night essentials",List.of(
                new OfflineStore.RemoteSong("abcdefghijk","Passage","Roary",203,"abcdefghijk"),
                new OfflineStore.RemoteSong("12345678901","Towards Home","Shawn Williams",232,"12345678901"))));
            View root=activity.getWindow().getDecorView();description(root,"Discover").performClick();
            screenshot(root,"discover");
            for (String label : List.of("Discover","Library","Activity","Settings")) {
                android.view.ViewGroup tab = (android.view.ViewGroup) description(root, label);
                View icon = tab.getChildAt(0), caption = tab.getChildAt(1);
                assertTrue(tab.getWidth() > 0);
                assertEquals(icon.getLeft()+icon.getRight(),caption.getLeft()+caption.getRight(),1);
                assertTrue(caption.getTop() >= icon.getBottom());
            }
            description(root,"Library").performClick();screenshot(root,"library-empty");
            store.ensureAudioDir();
            for (OfflineStore.Song song : store.songs(link.key())) {
                String filename = song.video() + ".m4a";
                assertTrue(store.file(filename).createNewFile());
                store.saved(song, song.video(), filename);
            }
            description(root,"Discover").performClick();screenshot(root,"discover");
            description(root,"Library").performClick();screenshot(root,"library");
            android.widget.EditText query = (android.widget.EditText) description(root, "Search library");
            query.setText("SHAWN");assertTrue(text(root,"Towards Home"));assertFalse(text(root,"Passage"));
            query.setText("not in collection");assertTrue(text(root,"No songs found"));
            query.setText("");assertTrue(text(root,"Passage"));
            description(root,"Activity").performClick();assertTrue(text(root,"Activity"));
            var order = store.songs(link.key());
            org.robolectric.util.ReflectionHelpers.setField(service.get(), "original", order);
            org.robolectric.util.ReflectionHelpers.setField(service.get(), "queue", order);
            assertEquals(List.of(order.get(1)), service.get().upNext());
            service.get().toggleShuffle();
            assertTrue(service.get().shuffled());
            assertEquals(order.get(0).file(), service.get().now().file());
            service.get().toggleShuffle();
            service.get().toggleRepeat();
            assertEquals(List.of(order.get(1), order.get(0)), service.get().upNext());
            service.get().toggleRepeat();
            GlassPlayer player=new GlassPlayer(activity,()->service.get(),true,()->{});
            player.render(new PlaybackService.Now("Passage","Roary","audio.m4a",65000,203000,false,true,""));
            activity.setContentView(player);assertTrue(text(player,"Towards Home"));screenshot(player,"now-playing");
            store.close();
        } finally { service.destroy(); }
    }
    private void screenshot(View view,String name) throws Exception {
        int w=720,h=1600;view.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));view.layout(0,0,w,h);
        // Finish entrance motion so exported evidence represents a settled page.
        view.animate().cancel();view.setAlpha(1);view.setTranslationY(0);
        if(view instanceof ViewGroup g)settle(g);
        Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);view.invalidate();view.draw(new Canvas(bitmap));
        File directory=new File("build/reports/ui");assertTrue(directory.isDirectory()||directory.mkdirs());
        try(FileOutputStream out=new FileOutputStream(new File(directory,name+"-api"+android.os.Build.VERSION.SDK_INT+".png"))){assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,out));}bitmap.recycle();
    }
    private void settle(ViewGroup group){for(int i=0;i<group.getChildCount();i++){View v=group.getChildAt(i);v.animate().cancel();v.setAlpha(1);v.setTranslationY(0);if(v instanceof ViewGroup g)settle(g);}}
}

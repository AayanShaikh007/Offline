package com.ayaanshaikh.offline;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.*;
import java.util.function.*;

/** Compact dock and full player share the same real playback state and controls. */
final class GlassPlayer extends LinearLayout {
    private final Supplier<PlaybackService> playback;
    private final boolean expanded;
    private final TextView title, artist, elapsed, duration;
    private final ImageButton play, previous, next;
    private final SeekBar seek;
    private final RecordArt artwork;
    private final LinearLayout queue;
    private final View openDetails;
    private boolean dragging;
    private String renderedFile="";
    private ImageButton shuffle, repeat;
    private List<OfflineStore.Song> renderedQueue;

    GlassPlayer(Context context,Supplier<PlaybackService> playback,boolean expanded,Runnable changeView){
        super(context);this.playback=playback;this.expanded=expanded;
        setOrientation(VERTICAL);setPadding(dp(expanded?26:12),dp(expanded?18:8),dp(expanded?26:12),dp(expanded?30:4));
        setBackground(expanded?MusicStyle.atmosphere():surface(context));
        title=text(expanded?30:14,MusicStyle.TEXT,true);title.setMaxLines(expanded?2:1);title.setEllipsize(TextUtils.TruncateAt.END);
        artist=text(expanded?15:12,MusicStyle.MUTED,false);artist.setMaxLines(1);artist.setEllipsize(TextUtils.TruncateAt.END);
        elapsed=text(11,MusicStyle.MUTED,false);duration=text(11,MusicStyle.MUTED,false);
        play=control("play","Play",true,()->withPlayback(PlaybackService::toggle));
        previous=control("previous","Previous track",false,()->withPlayback(PlaybackService::previous));
        next=control("next","Next track",false,()->withPlayback(PlaybackService::next));
        artwork=new RecordArt(context,expanded);
        if (expanded) {
            android.view.GestureDetector gestures = new android.view.GestureDetector(context,
                    new android.view.GestureDetector.SimpleOnGestureListener() {
                @Override public boolean onDown(android.view.MotionEvent e) { return true; }
                @Override public boolean onFling(android.view.MotionEvent start, android.view.MotionEvent end, float vx, float vy) {
                    if (start == null || end == null) return false;
                    float dx = end.getX() - start.getX(), dy = end.getY() - start.getY();
                    if (Math.abs(dx) < dp(64) || Math.abs(dx) < Math.abs(dy)) return false;
                    withPlayback(dx < 0 ? PlaybackService::next : PlaybackService::previous);
                    return true;
                }
            });
            artwork.setOnTouchListener((view, event) -> {
                if (event.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) view.getParent().requestDisallowInterceptTouchEvent(true);
                if (event.getActionMasked() == android.view.MotionEvent.ACTION_UP || event.getActionMasked() == android.view.MotionEvent.ACTION_CANCEL) view.getParent().requestDisallowInterceptTouchEvent(false);
                boolean handled = gestures.onTouchEvent(event);
                if (event.getActionMasked() == android.view.MotionEvent.ACTION_UP) view.performClick();
                return handled;
            });
        }
        seek=new SeekBar(context);seek.setProgressTintList(ColorStateList.valueOf(MusicStyle.ACCENT));
        seek.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF363445));seek.setThumbTintList(ColorStateList.valueOf(MusicStyle.TEXT));seek.setContentDescription("Playback position");
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onProgressChanged(SeekBar b,int value,boolean user){if(user){elapsed.setText(time(value));if(!dragging)withPlayback(s->s.seek(value));}}
            @Override public void onStartTrackingTouch(SeekBar b){dragging=true;}
            @Override public void onStopTrackingTouch(SeekBar b){dragging=false;withPlayback(s->s.seek(b.getProgress()));}
        });
        if(expanded){
            openDetails=null;
            LinearLayout top=row();top.addView(control("down","Close now playing",false,changeView),new LayoutParams(dp(48),dp(48)));
            TextView caption=text(11,MusicStyle.MUTED,true);caption.setText("NOW PLAYING");caption.setLetterSpacing(.16f);caption.setGravity(Gravity.CENTER);
            top.addView(caption,weight());top.addView(new View(context),new LayoutParams(dp(48),dp(48)));addView(top);
            title.setPadding(0,dp(28),0,dp(5));addView(title);addView(artist);
            FrameLayout stage=new FrameLayout(context);
            int size=Math.min(290,context.getResources().getConfiguration().screenWidthDp-52);
            stage.addView(artwork,new FrameLayout.LayoutParams(dp(size),dp(size),Gravity.CENTER));
            LayoutParams artParams=new LayoutParams(-1,dp(size+24));artParams.topMargin=dp(14);addView(stage,artParams);
            addView(seek,new LayoutParams(-1,dp(40)));
            LinearLayout times=row();times.addView(elapsed,weight());times.addView(duration);addView(times);
            LinearLayout controls=row();controls.setGravity(Gravity.CENTER);
            shuffle=control("shuffle","Shuffle",false,()->withPlayback(PlaybackService::toggleShuffle));
            repeat=control("repeat","Repeat queue",false,()->withPlayback(PlaybackService::toggleRepeat));
            for(ImageButton button:new ImageButton[]{shuffle,previous,play,next,repeat}){
                LayoutParams params=button==play ? new LayoutParams(dp(60),dp(60)) : new LayoutParams(0,dp(48),1);
                params.setMargins(0,dp(18),0,dp(18));
                controls.addView(button,params);
            }
            addView(controls);
            TextView nextLabel=text(19,MusicStyle.TEXT,true);nextLabel.setText("Up next");nextLabel.setPadding(0,dp(12),0,dp(14));addView(nextLabel);
            queue=new LinearLayout(context);queue.setOrientation(VERTICAL);addView(queue);
        }else{
            queue=null;LinearLayout line=row();
            LinearLayout detail=row();openDetails=detail;
            detail.addView(artwork,new LayoutParams(dp(48),dp(48)));
            LinearLayout meta=new LinearLayout(context);meta.setOrientation(VERTICAL);meta.setPadding(dp(10),0,dp(4),0);meta.addView(title);meta.addView(artist);detail.addView(meta,weight());
            detail.setMinimumHeight(dp(48));detail.setContentDescription("Open now playing");detail.setFocusable(true);detail.setOnClickListener(v->changeView.run());
            line.addView(detail,weight());line.addView(play,new LayoutParams(dp(48),dp(48)));line.addView(next,new LayoutParams(dp(48),dp(48)));addView(line);
            addView(seek,new LayoutParams(-1,dp(24)));
        }
    }
    void render(PlaybackService.Now state){
        boolean changed=!renderedFile.equals(state.file());renderedFile=state.file();
        title.setText(state.title().isEmpty()?"Playback unavailable":state.title());
        if(openDetails!=null)openDetails.setContentDescription("Open now playing: "+title.getText());
        artist.setText(state.error().isEmpty()?state.artist():state.error());
        play.setImageDrawable(new MusicIcon(state.playing()?"pause":"play",expanded?0xFF10101A:MusicStyle.TEXT));
        play.setContentDescription(state.playing()?"Pause":"Play");
        boolean hasTrack=!state.file().isEmpty();play.setEnabled(hasTrack);previous.setEnabled(hasTrack);next.setEnabled(hasTrack);seek.setEnabled(state.ready());
        duration.setText(time(state.duration()));
        if(!dragging){elapsed.setText(time(state.position()));seek.setMax(Math.max(1,state.duration()));seek.setProgress(state.position());}
        artwork.setTrack(state.title());artwork.setPlayback(state.playing(),state.duration()>0?(float)state.position()/state.duration():0);
        if(changed&&expanded){MusicStyle.enter(artwork);MusicStyle.enter(title);MusicStyle.enter(artist);}
        if(queue!=null){
            PlaybackService service=playback.get();List<OfflineStore.Song> songs=service==null?List.of():service.upNext();
            if(service!=null){
                mode(shuffle,service.shuffled());
                mode(repeat,service.repeating());
            }
            if(!songs.equals(renderedQueue)){renderedQueue=songs;queue.removeAllViews();
                if(songs.isEmpty()){TextView end=text(13,MusicStyle.MUTED,false);end.setText("End of queue");queue.addView(end);}
                for(OfflineStore.Song song:songs){
                    LinearLayout line=row();line.setPadding(0,dp(7),0,dp(7));RecordArt art=new RecordArt(getContext(),false);art.setTrack(song.title());line.addView(art,new LayoutParams(dp(44),dp(44)));
                    LinearLayout meta=new LinearLayout(getContext());meta.setOrientation(VERTICAL);meta.setPadding(dp(12),0,0,0);
                    TextView name=text(14,MusicStyle.TEXT,true);name.setText(song.title());name.setMaxLines(1);name.setEllipsize(TextUtils.TruncateAt.END);meta.addView(name);
                    TextView by=text(12,MusicStyle.MUTED,false);by.setText(song.artist());meta.addView(by);line.addView(meta,weight());
                    line.setMinimumHeight(dp(56));line.setBackground(MusicStyle.ripple(getContext(),0,12));line.setFocusable(true);line.setContentDescription("Play "+song.title());
                    line.setOnClickListener(v->withPlayback(current->current.jumpTo(song)));queue.addView(line);
                }
            }
        }
    }
    private void mode(ImageButton button, boolean active) {
        if(button.isSelected()==active) return;
        button.setSelected(active);
        button.setBackground(MusicStyle.ripple(getContext(),active?0x554E4099:0,40));
        button.setColorFilter(active?MusicStyle.ACCENT:MusicStyle.TEXT);
    }

    private ImageButton control(String icon,String description,boolean primary,Runnable action){
        ImageButton b=new ImageButton(getContext());b.setImageDrawable(new MusicIcon(icon,primary&&expanded?0xFF10101A:MusicStyle.TEXT));b.setContentDescription(description);
        b.setBackground(MusicStyle.ripple(getContext(),primary&&expanded?MusicStyle.TEXT:0,40));int pad=dp(primary&&expanded?20:13);b.setPadding(pad,pad,pad,pad);
        MusicStyle.pressFeedback(b);b.setOnClickListener(v->action.run());return b;
    }
    private void withPlayback(Consumer<PlaybackService> action){PlaybackService s=playback.get();if(s!=null){action.accept(s);render(s.now());}}
    static GradientDrawable surface(Context c){return MusicStyle.glass(c,true);}
    private TextView text(int size,int color,boolean bold){TextView t=new TextView(getContext());t.setTextSize(size);t.setTextColor(color);t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));return t;}
    private LinearLayout row(){LinearLayout r=new LinearLayout(getContext());r.setGravity(Gravity.CENTER_VERTICAL);return r;}
    private static LayoutParams weight(){return new LayoutParams(0,-2,1);}
    private int dp(int n){return MusicStyle.dp(getContext(),n);}
    private static String time(int ms){int s=Math.max(0,ms)/1000;return String.format(Locale.ROOT,"%d:%02d",s/60,s%60);}
}

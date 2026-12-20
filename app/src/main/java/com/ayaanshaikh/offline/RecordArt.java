package com.ayaanshaikh.offline;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Generative cover artwork until the library supplies real covers. No fabricated album images. */
final class RecordArt extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean record;
    private ValueAnimator animator;
    private boolean playing;
    private float turn, progress;
    private int seed;
    private int cachedSeed, cachedWidth, cachedHeight;
    private boolean cached;
    private Shader coverShader, vinylShader, reflectionShader;
    private final Shader[] orbShaders = new Shader[10];
    private final float[] orbX = new float[10], orbY = new float[10];
    private final Path coverClip = new Path();
    RecordArt(Context c) { this(c, false); }
    @Override public boolean performClick() { super.performClick(); return true; }
    RecordArt(Context c, boolean record) { super(c);this.record=record;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
    void setTrack(String key) { int next=key.hashCode();if(seed!=next){seed=next;invalidate();} }
    void setPlayback(boolean value,float progress) { this.progress=Math.max(0,Math.min(1,progress));playing=value;motion();invalidate(); }
    private void motion() {
        boolean run=record&&playing&&isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE&&ValueAnimator.areAnimatorsEnabled();
        if(run&&animator==null){animator=ValueAnimator.ofFloat(turn,turn+360);animator.setDuration(24000);animator.setRepeatCount(ValueAnimator.INFINITE);animator.setInterpolator(new LinearInterpolator());animator.addUpdateListener(a->{turn=(float)a.getAnimatedValue();invalidate();});animator.start();}
        else if(!run&&animator!=null){animator.cancel();animator=null;}
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();motion();}
    @Override protected void onDetachedFromWindow(){if(animator!=null){animator.cancel();animator=null;}super.onDetachedFromWindow();}
    @Override protected void onVisibilityChanged(View v,int visibility){super.onVisibilityChanged(v,visibility);motion();}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);motion();}
    boolean hasMotion(){return animator!=null;}
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);float cx=getWidth()/2f,cy=getHeight()/2f,r=Math.min(cx,cy)*.91f;
        if(r<=0)return;
        cache(cx, cy, r);
        p.setShader(null);p.setStyle(Paint.Style.FILL);
        if(record){p.setShader(vinylShader);c.drawCircle(cx,cy,r,p);p.setShader(null);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,r*.004f));p.setColor(0x507F829C);c.drawCircle(cx,cy,r,p);c.drawCircle(cx,cy,r*.84f,p);
            p.setColor(0x308A8EA7);c.drawCircle(cx,cy,r*.73f,p);
            p.setShader(reflectionShader);
            c.save();c.rotate(turn,cx,cy);c.drawCircle(cx,cy,r*.94f,p);c.restore();p.setShader(null);
            p.setColor(0xFF151621);p.setStrokeWidth(r*.018f);c.drawCircle(cx,cy,r*.98f,p);
            p.setColor(MusicStyle.ACCENT);c.drawArc(cx-r*.98f,cy-r*.98f,cx+r*.98f,cy+r*.98f,-90,progress*360,false,p);
        }
        float cover=record?r*.67f:r;
        c.save();c.clipPath(coverClip);
        p.setStyle(Paint.Style.FILL);p.setShader(coverShader);c.drawCircle(cx,cy,cover,p);p.setShader(null);
        c.rotate(record?turn*.12f:18,cx,cy);
        for(int i=0;i<10;i++){
            p.setShader(orbShaders[i]);c.drawCircle(orbX[i],orbY[i],cover*(.22f+i*.012f),p);
        }
        p.setShader(null);c.restore();
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,r*.008f));p.setColor(0x50FFFFFF);c.drawCircle(cx,cy,cover,p);p.setStyle(Paint.Style.FILL);
    }
    private void cache(float cx, float cy, float r) {
        if (cached && cachedSeed == seed && cachedWidth == getWidth() && cachedHeight == getHeight()) return;
        cached = true; cachedSeed = seed; cachedWidth = getWidth(); cachedHeight = getHeight();
        float hue = 245 + Math.floorMod(seed, 65);
        int a = Color.HSVToColor(new float[]{hue, .40f, .95f});
        int b = Color.HSVToColor(new float[]{(hue + 70) % 360, .56f, .95f});
        float cover = record ? r * .67f : r;
        coverClip.reset(); coverClip.addCircle(cx, cy, cover, Path.Direction.CW);
        coverShader = new LinearGradient(cx-cover, cy-cover, cx+cover, cy+cover, new int[]{a, 0xFF504087, b}, null, Shader.TileMode.CLAMP);
        vinylShader = new RadialGradient(cx, cy, r, new int[]{0xFF171722,0xFF222330,0xFF0F1019}, null, Shader.TileMode.CLAMP);
        reflectionShader = new SweepGradient(cx, cy, new int[]{0x00FFFFFF,0x60E8E5FF,0x00FFFFFF,0x3078AFFF,0x00FFFFFF}, null);
        for (int i=0;i<10;i++) {
            orbX[i] = cx + (float)Math.sin(i*.72+seed%7)*cover*.43f;
            orbY[i] = cy - cover*.95f+i*cover*.22f;
            orbShaders[i] = new RadialGradient(orbX[i]-cover*.14f, orbY[i]-cover*.15f, cover*.48f,
                    new int[]{0xFFF4E2FF,a,0xFF35265E}, null, Shader.TileMode.CLAMP);
        }
    }

}

package com.ayaanshaikh.offline;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Shared native surfaces and motion. No bitmaps, network requests or background render loop. */
final class MusicStyle {
    static final int BACKGROUND = 0xFF080910, TEXT = 0xFFF5F4FB, MUTED = 0xFFAAA9BF;
    static final int ACCENT = 0xFFC6B4FF, LINE = 0xFF292A3B;
    static int dp(Context c, float n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }
    static GradientDrawable glass(Context c, boolean strong) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                strong ? new int[]{0xEE292336, 0xF0121421, 0xF01C2033}
                       : new int[]{0xBB242333, 0xBB12131E});
        d.setCornerRadius(dp(c, 24));
        d.setStroke(dp(c, 1), 0x45B3ADC9);
        return d;
    }
    static RippleDrawable ripple(Context c, int fill, int radius) {
        GradientDrawable b = new GradientDrawable(); b.setColor(fill); b.setCornerRadius(dp(c, radius));
        GradientDrawable mask = new GradientDrawable(); mask.setColor(Color.WHITE); mask.setCornerRadius(dp(c, radius));
        return new RippleDrawable(ColorStateList.valueOf(0x44C6B4FF), b, mask);
    }
    static void enter(View view) {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        view.animate().cancel(); view.setAlpha(0); view.setTranslationY(dp(view.getContext(), 14));
        view.animate().alpha(1).translationY(0).setDuration(280).setInterpolator(new DecelerateInterpolator()).start();
    }
    static void pressFeedback(View view) {
        android.animation.StateListAnimator states = new android.animation.StateListAnimator();
        android.animation.ObjectAnimator down = android.animation.ObjectAnimator.ofPropertyValuesHolder(view,
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, .96f),
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, .96f));
        down.setDuration(90);
        android.animation.ObjectAnimator up = android.animation.ObjectAnimator.ofPropertyValuesHolder(view,
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, 1f),
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f));
        up.setDuration(180);
        states.addState(new int[]{android.R.attr.state_pressed}, down);
        states.addState(new int[]{}, up);
        view.setStateListAnimator(states);
    }
    static Drawable atmosphere() {
        return new Drawable() {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(Canvas c) {
                Rect b = getBounds(); c.drawColor(BACKGROUND);
                float w = b.width(), h = b.height();
                p.setShader(new RadialGradient(w*.73f, 0, Math.max(w,1)*.95f,
                        new int[]{0x886B397E, 0x222C2A56, Color.TRANSPARENT}, null, Shader.TileMode.CLAMP));
                c.drawRect(b,p);
                p.setShader(new RadialGradient(w*.02f,h*.65f,Math.max(w,1)*.8f,
                        new int[]{0x30254270,Color.TRANSPARENT},null,Shader.TileMode.CLAMP));
                c.drawRect(b,p); p.setShader(null);
            }
            @Override public void setAlpha(int a) { }
            @Override public void setColorFilter(ColorFilter f) { }
            @Override public int getOpacity() { return PixelFormat.OPAQUE; }
        };
    }
}

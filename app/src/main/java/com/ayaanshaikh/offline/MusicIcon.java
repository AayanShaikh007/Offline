package com.ayaanshaikh.offline;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Resolution-independent control icons; avoids platform-dependent text glyphs. */
final class MusicIcon extends Drawable {
    private final String name;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    MusicIcon(String name, int color) { this.name=name; p.setColor(color); }
    @Override public void draw(Canvas c) {
        Rect b=getBounds(); c.save(); c.translate(b.left,b.top); c.scale(b.width()/24f,b.height()/24f);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.65f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        Path path=new Path();
        switch(name) {
            case "shuffle" -> {
                for(int i=0;i<2;i++){
                    path.reset();path.moveTo(3,6);path.cubicTo(12,6,12,18,20,18);
                    path.moveTo(17,15);path.lineTo(20,18);path.lineTo(17,21);
                    c.drawPath(path,p);c.translate(0,24);c.scale(1,-1);
                }
            }
            case "repeat" -> {
                for(int i=0;i<2;i++){
                    path.reset();path.moveTo(3,13);path.lineTo(3,10);path.quadTo(3,6,7,6);
                    path.lineTo(18,6);path.moveTo(15,3);path.lineTo(18,6);path.lineTo(15,9);
                    c.drawPath(path,p);c.rotate(180,12,12);
                }
            }
            case "play" -> {p.setStyle(Paint.Style.FILL);path.moveTo(9,5);path.lineTo(19,12);path.lineTo(9,19);path.close();c.drawPath(path,p);}
            case "pause" -> {p.setStyle(Paint.Style.FILL);c.drawRoundRect(7,5,10,19,1,1,p);c.drawRoundRect(14,5,17,19,1,1,p);}
            case "next", "previous" -> {if(name.equals("previous")){c.translate(24,0);c.scale(-1,1);}p.setStyle(Paint.Style.FILL);path.moveTo(6,6);path.lineTo(16,12);path.lineTo(6,18);path.close();c.drawPath(path,p);c.drawRoundRect(17,6,19,18,1,1,p);}
            case "home" -> {path.moveTo(4,10);path.lineTo(12,3);path.lineTo(20,10);path.lineTo(20,21);path.lineTo(15,21);path.lineTo(15,14);path.lineTo(9,14);path.lineTo(9,21);path.lineTo(4,21);path.close();c.drawPath(path,p);}
            case "library" -> {c.drawRoundRect(4,4,9,20,1,1,p);c.drawLine(13,4,13,20,p);c.drawLine(17,4,21,19,p);}
            case "activity" -> {for(int i=0;i<5;i++){float h=new float[]{5,12,18,10,4}[i];c.drawLine(4+i*4,12-h/2,4+i*4,12+h/2,p);}}
            case "settings" -> {c.drawCircle(12,12,4,p);for(int i=0;i<8;i++){c.save();c.rotate(i*45,12,12);c.drawLine(12,2,12,5,p);c.restore();}c.drawCircle(12,12,8,p);}
            case "search" -> {c.drawCircle(10,10,6,p);c.drawLine(15,15,21,21,p);}
            case "plus" -> {c.drawLine(5,12,19,12,p);c.drawLine(12,5,12,19,p);}
            case "down" -> {path.moveTo(6,9);path.lineTo(12,15);path.lineTo(18,9);c.drawPath(path,p);}
            case "back" -> {path.moveTo(14,5);path.lineTo(7,12);path.lineTo(14,19);c.drawPath(path,p);}
            case "download" -> {c.drawLine(12,3,12,16,p);path.moveTo(7,11);path.lineTo(12,16);path.lineTo(17,11);c.drawPath(path,p);path.moveTo(4,17);path.lineTo(4,21);path.lineTo(20,21);path.lineTo(20,17);c.drawPath(path,p);}
            default -> {c.drawCircle(12,12,8,p);c.drawLine(12,7,12,12,p);c.drawLine(12,12,16,14,p);}
        }
        c.restore();
    }
    @Override public void setAlpha(int a){p.setAlpha(a);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}

package com.pianyu.notes;
import android.view.View;
import android.graphics.*;
final class FeatherMark extends View {
    private final Design d; private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG); private final Path path=new Path();
    FeatherMark(android.content.Context c,Design d){super(c);this.d=d;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    void enter(){if(d.motion())AppMotion.appear(this,480,-d.dp(8),0f);}
    @Override protected void onDraw(Canvas c){super.onDraw(c);c.save();c.scale(getWidth()/40f,getHeight()/48f);path.reset();path.moveTo(32,5);path.cubicTo(12,3,5,20,12,34);path.cubicTo(28,33,37,17,32,5);paint.setStyle(Paint.Style.FILL);paint.setColor(DesignTokens.GREEN_BAR);c.drawPath(path,paint);paint.setColor(DesignTokens.ACCENT);paint.setStrokeWidth(1.3f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStyle(Paint.Style.STROKE);path.reset();path.moveTo(7,43);path.quadTo(17,24,29,10);c.drawPath(path,paint);c.drawLine(16,29,14,19,paint);c.drawLine(22,22,29,20,paint);c.restore();}
}

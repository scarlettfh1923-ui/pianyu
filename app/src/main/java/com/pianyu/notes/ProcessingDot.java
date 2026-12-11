package com.pianyu.notes;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;
import static com.pianyu.notes.DesignTokens.*;
/** Local AI processing indicator. No animation on text or the reading card. */
final class ProcessingDot extends View {
    private final Design d;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    ProcessingDot(android.content.Context c,Design d){super(c);this.d=d;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    @Override protected void onDraw(Canvas c){super.onDraw(c);boolean move=d.motion()&&isShown()&&getWindowVisibility()==VISIBLE;long now=SystemClock.uptimeMillis();float step=getWidth()/4f;paint.setColor(AI_INK);for(int i=0;i<3;i++){float b=move?MotionRules.breath(now+i*180L,STATE_BREATH_MS,true):0;paint.setAlpha(150+Math.round(105*b));c.drawCircle(step*(i+1),getHeight()/2f-d.dp(3)*b,Math.min(d.dp(2),step*.35f),paint);}if(move)postInvalidateDelayed(GLASS_REFRESH_MS);}
}

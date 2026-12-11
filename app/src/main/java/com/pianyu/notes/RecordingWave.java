package com.pianyu.notes;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
/** Real microphone envelope; no perpetual decorative animation. */
final class RecordingWave extends View {
    private final float[] values=new float[27];private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private final Design d;private float smooth;
    RecordingWave(Context c,Design d){super(c);this.d=d;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);p.setColor(d.accent());p.setStrokeCap(Paint.Cap.ROUND);}
    void sample(float level){smooth=QuietMotion.smooth(smooth,level);System.arraycopy(values,1,values,0,values.length-1);values[values.length-1]=smooth;invalidate();}
    void clear(){smooth=0;java.util.Arrays.fill(values,0);invalidate();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        int count=values.length;
        float step=getWidth()/(float)count;
        float center=getHeight()/2f;
        p.setStrokeWidth(d.dp(2.8f));
        for(int i=0;i<count;i++){
            float edge=1f-Math.abs((i-(count-1)/2f)/((count-1)/2f));
            int alpha=(int)(95+160*Math.pow(edge,0.65));
            p.setColor((d.accent()&0x00FFFFFF)|(alpha<<24));
            float h=d.dp(2.5f)+values[i]*getHeight()*.40f*(0.55f+0.45f*edge);
            c.drawLine((i+.5f)*step,center-h,(i+.5f)*step,center+h,p);
        }
    }
}

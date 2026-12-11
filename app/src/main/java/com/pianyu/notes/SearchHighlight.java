package com.pianyu.notes;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.Layout;
import android.text.style.LineBackgroundSpan;
import android.widget.TextView;

/** Paint only within the font box, never the extra inter-line spacing. */
final class SearchHighlight implements LineBackgroundSpan {
    private final TextView view;
    private final int from,to,color;
    SearchHighlight(TextView view,int from,int to,int color){
        this.view=view;this.from=from;this.to=to;this.color=color;
    }
    @Override public void drawBackground(Canvas canvas,Paint paint,int left,int right,
            int top,int baseline,int bottom,CharSequence text,int start,int end,int line){
        Layout layout=view.getLayout();
        if(layout==null||line>=layout.getLineCount())return;
        int a=Math.max(from,start), b=Math.min(to,layout.getLineVisibleEnd(line));
        if(a>=b)return;
        Path selection=new Path();
        layout.getSelectionPath(a,b,selection);
        Paint.FontMetrics metrics=paint.getFontMetrics();
        float upper=Math.max(top,baseline+metrics.ascent);
        float lower=Math.min(bottom,baseline+metrics.descent);
        if(lower<=upper)return;
        int saved=canvas.save();
        int originalColor=paint.getColor();
        Paint.Style originalStyle=paint.getStyle();
        try{
            canvas.clipRect(Math.max(left,layout.getLineLeft(line)),upper,
                            Math.min(right,layout.getLineRight(line)),lower);
            paint.setColor(color);paint.setStyle(Paint.Style.FILL);
            canvas.drawPath(selection,paint);
        }finally{
            paint.setColor(originalColor);paint.setStyle(originalStyle);
            canvas.restoreToCount(saved);
        }
    }
}

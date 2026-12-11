package com.pianyu.notes;
import android.content.Context;
import android.widget.LinearLayout;
/** Centered readable column on wide screens. Phone widths are unchanged. */
final class ReadingColumn extends LinearLayout {
    private final int maxWidth;
    ReadingColumn(Context c,int maxWidth){super(c);this.maxWidth=maxWidth;setOrientation(VERTICAL);}
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        int mode=MeasureSpec.getMode(widthSpec);
        int size=mode==MeasureSpec.UNSPECIFIED?maxWidth:ReadingRules.width(MeasureSpec.getSize(widthSpec),maxWidth);
        super.onMeasure(MeasureSpec.makeMeasureSpec(size,MeasureSpec.EXACTLY),heightSpec);
    }
}

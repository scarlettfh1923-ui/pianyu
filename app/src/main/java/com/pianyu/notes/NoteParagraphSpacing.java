package com.pianyu.notes;
import android.graphics.Paint;
import android.text.Editable;
import android.text.Spannable;
import android.text.Spanned;
import android.text.style.LineHeightSpan;
import android.widget.TextView;
/** Adds space only after explicit newline boundaries, not soft-wrapped visual lines. */
final class NoteParagraphSpacing {
    static final int GAP_DP=8;
    static void apply(TextView view) {
        CharSequence source=view.getText();
        if(!(source instanceof Spannable))return;
        apply((Spannable)source,view.getResources().getDisplayMetrics().density);
    }
    static void apply(Spannable text,float density) {
        int gap=Math.round(GAP_DP*density);
        java.util.BitSet retained=new java.util.BitSet();
        for(Gap span:text.getSpans(0,text.length(),Gap.class)){
            int i=text.getSpanStart(span);
            if(gap>0&&span.pixels==gap&&i>=0&&i<text.length()-1&&text.getSpanEnd(span)==i+1
                    &&text.charAt(i)=='\n'&&!retained.get(i))retained.set(i);
            else text.removeSpan(span);
        }
        if(gap<=0)return;
        for(int i=0;i<text.length()-1;i++)if(text.charAt(i)=='\n'&&!retained.get(i))
            text.setSpan(new Gap(gap),i,i+1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
    private static final class Gap implements LineHeightSpan {
        private final int pixels;
        Gap(int pixels){this.pixels=pixels;}
        @Override public void chooseHeight(CharSequence text,int start,int end,int spanstartv,int v,Paint.FontMetricsInt fm){
            // The span is on the newline, so only the preceding hard-broken line gains height.
            if(end>start && text.charAt(end-1)=='\n'){
                fm.descent+=pixels;
                fm.bottom=Math.max(fm.bottom,fm.descent);
            }
        }
    }
    private NoteParagraphSpacing(){}
}

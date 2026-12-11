package com.pianyu.notes;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
/** Natural-size chips and labels. Wrap only when measured content needs a new line. */
final class WrappingRow extends ViewGroup {
    private final int horizontal,vertical;
    WrappingRow(Context c,int horizontal,int vertical){super(c);this.horizontal=horizontal;this.vertical=vertical;}
    @Override protected LayoutParams generateDefaultLayoutParams(){return new LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT);}
    @Override protected void onMeasure(int w,int h){
        int inset=getPaddingLeft()+getPaddingRight(), mode=MeasureSpec.getMode(w);
        int limit=mode==MeasureSpec.UNSPECIFIED?Integer.MAX_VALUE/4:SpaceRules.remaining(MeasureSpec.getSize(w),inset);
        int used=0,lineHeight=0,completed=0,widest=0;
        for(int i=0;i<getChildCount();i++){
            View child=getChildAt(i);if(child.getVisibility()==GONE)continue;
            child.measure(MeasureSpec.makeMeasureSpec(limit,MeasureSpec.AT_MOST),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
            int cw=child.getMeasuredWidth(),ch=child.getMeasuredHeight();
            if(SpaceRules.wraps(used,cw,horizontal,limit)){widest=Math.max(widest,used);completed+=lineHeight+vertical;used=0;lineHeight=0;}
            used+= (used==0?0:horizontal)+cw;lineHeight=Math.max(lineHeight,ch);
        }
        setMeasuredDimension(resolveSize(Math.max(widest,used)+inset,w),resolveSize(completed+lineHeight+getPaddingTop()+getPaddingBottom(),h));
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        int width=SpaceRules.remaining(r-l,getPaddingLeft(),getPaddingRight()),y=getPaddingTop();
        int start=0;
        while(start<getChildCount()){
            int end=start,used=0,lineHeight=0;
            for(;end<getChildCount();end++){
                View child=getChildAt(end);if(child.getVisibility()==GONE)continue;
                int cw=child.getMeasuredWidth();
                if(SpaceRules.wraps(used,cw,horizontal,width))break;
                used+=(used==0?0:horizontal)+cw;lineHeight=Math.max(lineHeight,child.getMeasuredHeight());
            }
            if(end==start)end++; // Defensive progress for a constrained parent.
            used=0;
            for(int i=start;i<end;i++){
                View child=getChildAt(i);if(child.getVisibility()==GONE)continue;
                int cw=child.getMeasuredWidth(),ch=child.getMeasuredHeight();
                int offset=used+(used==0?0:horizontal);
                int x=getLayoutDirection()==LAYOUT_DIRECTION_RTL?r-l-getPaddingRight()-offset-cw:getPaddingLeft()+offset;
                int top=y+PolishRules.centeredOffset(lineHeight,ch);
                child.layout(x,top,x+cw,top+ch);used=offset+cw;
            }
            y+=lineHeight+vertical;start=end;
        }
    }
}

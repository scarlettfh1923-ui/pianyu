package com.pianyu.notes;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;

/** Named secondary screens have a fixed center axis, independent of the side actions' widths. */
final class BalancedToolbar extends LinearLayout {
    private View center; private final int maxWidth;
    BalancedToolbar(Context c,int maxWidth){super(c);this.maxWidth=maxWidth;setOrientation(HORIZONTAL);setGravity(android.view.Gravity.CENTER_VERTICAL);}
    void center(View v){center=v;requestLayout();}
    private int side(boolean before){int result=0;boolean passed=false;for(int i=0;i<getChildCount();i++){View child=getChildAt(i);if(child==center){passed=true;continue;}if(child.getVisibility()!=GONE&&before!=passed)result+=outerWidth(child);}return result;}
    private int outerWidth(View child){LinearLayout.LayoutParams p=(LinearLayout.LayoutParams)child.getLayoutParams();return child.getMeasuredWidth()+p.leftMargin+p.rightMargin;}
    @Override protected void onMeasure(int w,int h){int mode=MeasureSpec.getMode(w);int widthLimit=mode==MeasureSpec.UNSPECIFIED?maxWidth:ReadingRules.width(MeasureSpec.getSize(w),maxWidth);super.onMeasure(MeasureSpec.makeMeasureSpec(widthLimit,MeasureSpec.EXACTLY),h);if(center==null||center.getVisibility()==GONE)return;int usable=getMeasuredWidth()-getPaddingLeft()-getPaddingRight();int width=PolishRules.symmetricWidth(usable,side(true),side(false));center.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));int needed=center.getMeasuredHeight()+getPaddingTop()+getPaddingBottom();setMeasuredDimension(getMeasuredWidth(),resolveSize(Math.max(needed,getMeasuredHeight()),h));}
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){if(center==null||center.getVisibility()==GONE){super.onLayout(changed,l,t,r,b);return;}int x=getPaddingLeft(),end=r-l-getPaddingRight(),height=b-t-getPaddingTop()-getPaddingBottom();boolean passed=false;for(int i=0;i<getChildCount();i++){View child=getChildAt(i);if(child==center){passed=true;continue;}if(child.getVisibility()==GONE||passed)continue;place(child,x+((LinearLayout.LayoutParams)child.getLayoutParams()).leftMargin,height);x+=outerWidth(child);}for(int i=getChildCount()-1;i>=0;i--){View child=getChildAt(i);if(child==center)break;if(child.getVisibility()==GONE)continue;end-=outerWidth(child);place(child,end+((LinearLayout.LayoutParams)child.getLayoutParams()).leftMargin,height);}place(center,getPaddingLeft()+PolishRules.centeredOffset(r-l-getPaddingLeft()-getPaddingRight(),center.getMeasuredWidth()),height);}
    private void place(View v,int x,int height){int top=getPaddingTop()+Math.max(0,(height-v.getMeasuredHeight())/2);v.layout(x,top,x+v.getMeasuredWidth(),top+v.getMeasuredHeight());}
}

package com.pianyu.notes;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
/** Keep playback on one line when possible; otherwise put the timing above a full-width seek area. */
final class AudioStrip extends ViewGroup {
    private final int control,gap,minSeek;private final View play,seek,time;private boolean inline;
    AudioStrip(Context c,int control,int gap,int minSeek,View play,View seek,View time){super(c);this.control=control;this.gap=gap;this.minSeek=minSeek;this.play=play;this.seek=seek;this.time=time;addView(play);addView(seek);addView(time);}
    @Override protected LayoutParams generateDefaultLayoutParams(){return new LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT);}
    private int exact(int n){return MeasureSpec.makeMeasureSpec(Math.max(0,n),MeasureSpec.EXACTLY);}
    @Override protected void onMeasure(int w,int h){
        int width=MeasureSpec.getMode(w)==MeasureSpec.UNSPECIFIED?control+minSeek+2*gap+control*2:MeasureSpec.getSize(w);
        int available=SpaceRules.remaining(width,getPaddingLeft(),getPaddingRight());int playWidth=Math.min(control,available);
        play.measure(exact(playWidth),exact(control));
        time.measure(MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
        int natural=time.getMeasuredWidth();inline=SpaceRules.audioInline(available,playWidth,natural,gap,minSeek);
        int right=SpaceRules.remaining(available,playWidth,gap);int height;
        if(inline){seek.measure(exact(SpaceRules.remaining(right,natural,gap)),exact(control));height=Math.max(control,time.getMeasuredHeight());}
        else{time.measure(MeasureSpec.makeMeasureSpec(right,MeasureSpec.AT_MOST),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));seek.measure(exact(right),exact(control));height=Math.max(control,gap+time.getMeasuredHeight()+control);}
        setMeasuredDimension(resolveSize(width,w),resolveSize(height+getPaddingTop()+getPaddingBottom(),h));
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        int height=b-t-getPaddingTop()-getPaddingBottom(),x=getPaddingLeft(),end=r-l-getPaddingRight(),top=getPaddingTop();
        center(play,x,top,height);int start=x+play.getMeasuredWidth()+gap;
        if(inline){center(seek,start,top,height);center(time,end-time.getMeasuredWidth(),top,height);}
        else{int labelTop=top+gap;time.layout(start,labelTop,start+time.getMeasuredWidth(),labelTop+time.getMeasuredHeight());int sy=labelTop+time.getMeasuredHeight();seek.layout(start,sy,start+seek.getMeasuredWidth(),sy+seek.getMeasuredHeight());}
    }
    private static void center(View v,int x,int y,int h){int top=y+Math.max(0,(h-v.getMeasuredHeight())/2);v.layout(x,top,x+v.getMeasuredWidth(),top+v.getMeasuredHeight());}
}

package com.pianyu.notes;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import static com.pianyu.notes.DesignTokens.*;

/** Reversible disclosure. The current animated height is the next animation's starting point. */
final class FoldMotion {
    private final LinearLayout block; private ValueAnimator animator; private boolean expanded;
    FoldMotion(LinearLayout block){this.block=block;block.setVisibility(View.GONE);block.setClipChildren(true);block.setClipToPadding(true);}
    boolean expanded(){return expanded;}
    private void height(int h){ViewGroup.LayoutParams p=block.getLayoutParams();p.height=h;block.setLayoutParams(p);}
    private void cancel(){if(animator!=null){ValueAnimator old=animator;animator=null;old.cancel();}}
    void set(boolean open,boolean animate){
        int start=block.getVisibility()==View.GONE?0:(animator!=null?Math.max(0,block.getLayoutParams().height):block.getHeight());
        cancel();expanded=open;
        if(!open)block.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if(!animate||!(block.getParent() instanceof View)||((View)block.getParent()).getWidth()==0){finish(open);return;}
        block.setVisibility(View.VISIBLE);
        View parent=(View)block.getParent();int width=Math.max(0,parent.getWidth()-parent.getPaddingLeft()-parent.getPaddingRight());
        block.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        int target=open?block.getMeasuredHeight():0;
        // Expanding very long articles should not trigger a large relayout on every frame.
        if(Math.abs((long)target-start)>block.getResources().getDisplayMetrics().heightPixels||start==target){finish(open);return;}
        height(start);block.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        ValueAnimator next=ValueAnimator.ofInt(start,target);animator=next;next.setDuration(STATE);next.setInterpolator(AppMotion.easing());
        next.addUpdateListener(a->{if(animator==a)height((Integer)a.getAnimatedValue());});
        next.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator a){if(animator==a){animator=null;finish(open);}}});next.start();
    }
    private void finish(boolean open){height(ViewGroup.LayoutParams.WRAP_CONTENT);block.setVisibility(open?View.VISIBLE:View.GONE);block.setImportantForAccessibility(open?View.IMPORTANT_FOR_ACCESSIBILITY_AUTO:View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);}
    void detach(){cancel();finish(expanded);}
}

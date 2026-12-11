package com.pianyu.notes;

import android.animation.ValueAnimator;
import android.text.StaticLayout;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Set;
import static com.pianyu.notes.DesignTokens.*;

/** In-place reading with subtle spring expansion, independent of selectable TextView ellipsis behavior. */
final class ReadOnlyPreview {
    private final TextView body, control;
    private final Set<Long> expanded;
    private final long id;
    private final Design d;
    private ValueAnimator animation;
    ReadOnlyPreview(Design d,TextView body,Set<Long> expanded,long id){
        this.d=d;this.body=body;this.expanded=expanded;this.id=id;
        control=d.text("展开全文",13,d.accent(),true);
        control.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        d.pad(control,0,PREVIEW_GAP,MD,XS);
        control.setFocusable(true);
        control.setOnClickListener(v->toggle());
        AppMotion.press(control,d::motion);
        control.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        control.setVisibility(View.GONE);
        apply();
        body.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->refresh());
        body.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){public void onViewAttachedToWindow(View v){refresh();}public void onViewDetachedFromWindow(View v){if(animation!=null)animation.cancel();}});
    }
    View control(){return control;}
    private void toggle(){
        if(animation!=null)animation.cancel();
        int start=body.getHeight();boolean open=!expanded.contains(id);
        if(!open&&start>0)keepCollapsedCardVisible(start);
        if(open)expanded.add(id);else expanded.remove(id);
        apply();
        if(!d.motion()||body.getWidth()<=0)return;
        body.measure(View.MeasureSpec.makeMeasureSpec(body.getWidth(),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        int end=body.getMeasuredHeight();
        if(start==end)return;
        animation=ValueAnimator.ofInt(start,end);
        animation.setDuration(open?320:220);
        animation.setInterpolator(open?AppMotion.spring(MotionRules.Spring.SOFT):AppMotion.easing());
        animation.addUpdateListener(a->{ViewGroup.LayoutParams p=body.getLayoutParams();p.height=Math.max(1,(int)a.getAnimatedValue());body.setLayoutParams(p);});
        animation.addListener(new android.animation.AnimatorListenerAdapter(){@Override public void onAnimationEnd(android.animation.Animator a){animation=null;ViewGroup.LayoutParams p=body.getLayoutParams();p.height=ViewGroup.LayoutParams.WRAP_CONTENT;body.setLayoutParams(p);refresh();}});
        animation.start();
    }
    /** Compensate for rows removed above the viewport while a long note folds. */
    private void keepCollapsedCardVisible(int start){
        android.view.ViewParent ancestor=body.getParent();
        while(ancestor!=null&&!(ancestor instanceof android.widget.ScrollView))ancestor=ancestor.getParent();
        if(ancestor==null)return;
        android.widget.ScrollView scroll=(android.widget.ScrollView)ancestor;
        int original=scroll.getScrollY();
        android.graphics.Rect rect=new android.graphics.Rect();
        body.getDrawingRect(rect);scroll.offsetDescendantRectToMyCoords(body,rect);
        int top=Math.max(0,rect.top-scroll.getPaddingTop()-d.dp(SM));
        if(original<=top)return;
        View.OnLayoutChangeListener follow=new View.OnLayoutChangeListener(){
            @Override public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob){
                if(expanded.contains(id)||!v.isAttachedToWindow()){v.removeOnLayoutChangeListener(this);return;}
                scroll.scrollTo(0,Math.max(top,original-Math.max(0,start-(b-t))));
                if(animation==null)v.removeOnLayoutChangeListener(this);
            }
        };
        body.addOnLayoutChangeListener(follow);
        body.postDelayed(()->body.removeOnLayoutChangeListener(follow),500);
    }
    private void apply(){boolean open=expanded.contains(id);body.setMaxLines(open?Integer.MAX_VALUE:PREVIEW_LINES);body.setEllipsize(open?null:TextUtils.TruncateAt.END);control.setText(open?"收起":"展开全文");}
    void refresh(){body.post(()->{
        if(animation!=null)return;
        if(body.getVisibility()!=View.VISIBLE){control.setVisibility(View.GONE);return;}
        int width=body.getWidth()-body.getCompoundPaddingLeft()-body.getCompoundPaddingRight();if(width<=0)return;
        CharSequence text=body.getText();
        StaticLayout full=StaticLayout.Builder.obtain(text,0,text.length(),body.getPaint(),width).setIncludePad(body.getIncludeFontPadding()).setLineSpacing(body.getLineSpacingExtra(),body.getLineSpacingMultiplier()).setBreakStrategy(body.getBreakStrategy()).setHyphenationFrequency(body.getHyphenationFrequency()).setJustificationMode(body.getJustificationMode()).setMaxLines(PREVIEW_LINES+1).build();
        boolean overflow=full.getLineCount()>PREVIEW_LINES;if(!overflow&&expanded.remove(id))apply();int visibility=overflow?View.VISIBLE:View.GONE;if(control.getVisibility()!=visibility)control.setVisibility(visibility);
    });}
}

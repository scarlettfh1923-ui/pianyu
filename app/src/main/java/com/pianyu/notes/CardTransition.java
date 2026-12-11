package com.pianyu.notes;
import android.animation.*;
import android.graphics.Rect;
import android.graphics.Point;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import static com.pianyu.notes.DesignTokens.*;
/** Container-only spatial morph. No screenshots, text scaling, or bitmap capture. */
final class CardTransition {
    static Rect capture(View source){Rect r=new Rect();Point global=new Point();if(source==null||!source.getGlobalVisibleRect(r,global)||r.isEmpty())return null;int[] screen=new int[2];source.getLocationOnScreen(screen);r.offset(screen[0]-global.x,screen[1]-global.y);return r;}
    static void enter(ViewGroup root,View target,View content,Rect origin,Design d){
        if(origin==null||!d.motion()){return;}
        // Run only once the replacement screen is laid out; retain the simple fallback if geometry is unusable.
        AppMotion.afterLayout(target,()->{
            if(!target.isAttachedToWindow()||!root.isAttachedToWindow())return;
            Rect end=capture(target),bounds=capture(root);if(end==null||bounds==null||!origin.intersect(bounds)||!ReadingRules.transitionBounds(origin.width(),origin.height(),bounds.width(),bounds.height()))return;
            int[] location=new int[2];root.getLocationOnScreen(location);origin.offset(-location[0],-location[1]);end.offset(-location[0],-location[1]);
            GradientDrawable surface=d.shape(d.cardColor(),RADIUS);surface.setBounds(origin);root.getOverlay().add(surface);
            AppMotion.reset(content);content.setAlpha(0);ValueAnimator animator=ValueAnimator.ofFloat(0,1);animator.setDuration(DETAIL_MOTION);animator.setInterpolator(AppMotion.easing());RectEvaluator evaluator=new RectEvaluator();
            animator.addUpdateListener(a->{float f=(Float)a.getAnimatedValue();surface.setBounds(evaluator.evaluate(f,origin,end));surface.setCornerRadius(d.dp(RADIUS)*(1-f));surface.setAlpha(Math.round(255*(1-f)));content.setAlpha(f);});
            View.OnAttachStateChangeListener detach=new View.OnAttachStateChangeListener(){public void onViewAttachedToWindow(View v){}public void onViewDetachedFromWindow(View v){animator.cancel();}};
            animator.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator a){root.getOverlay().remove(surface);content.setAlpha(1);target.removeOnAttachStateChangeListener(detach);}});target.addOnAttachStateChangeListener(detach);animator.start();
        });
    }
    private CardTransition(){}
}

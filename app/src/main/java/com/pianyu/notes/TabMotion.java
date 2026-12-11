package com.pianyu.notes;
import android.view.View;
import android.content.Context;
import android.view.MotionEvent;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import static com.pianyu.notes.DesignTokens.*;
/** Only content layers animate. The fixed navigation is never inside this host. */
final class TabMotion {
    static final class Layer extends LinearLayout {boolean visualOnly;Layer(Context context){super(context);setOrientation(VERTICAL);}@Override public boolean dispatchTouchEvent(MotionEvent event){return visualOnly||super.dispatchTouchEvent(event);}}
    private final FrameLayout host;private final Design d;private View current;private View outgoing;
    TabMotion(FrameLayout host,Design d){this.host=host;this.d=d;host.setClipChildren(true);}
    void finish(){if(outgoing!=null){View stale=outgoing;outgoing=null;stale.animate().cancel();host.removeView(stale);}if(current!=null)AppMotion.reset(current);}
    void clear(){if(outgoing!=null){View stale=outgoing;outgoing=null;stale.animate().cancel();host.removeView(stale);}if(current!=null){current.animate().cancel();host.removeView(current);current=null;}}
    void present(View next,boolean transition,boolean enabled,int direction){
        if(outgoing!=null){View stale=outgoing;outgoing=null;stale.animate().cancel();host.removeView(stale);}
        View old=current;current=next;
        if(old!=null)old.animate().cancel();
        host.addView(next,new FrameLayout.LayoutParams(-1,-1));
        if(old==null||!transition||!enabled){if(old!=null)host.removeView(old);AppMotion.reset(next);return;}
        outgoing=old;if(old instanceof Layer)((Layer)old).visualOnly=true;old.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);old.clearFocus();
        // Incoming layer takes input immediately; old layer is visual only. No queued transitions.
        next.setClickable(true);next.setAlpha(0f);next.setTranslationX(d.dp(TAB_SHIFT)*direction);
        old.animate().alpha(0f).translationX(-d.dp(TAB_SHIFT)*direction).setDuration(TAB_OUT).setInterpolator(AppMotion.easing()).withEndAction(()->{if(outgoing==old){host.removeView(old);outgoing=null;}}).start();
        next.animate().alpha(1f).translationX(0f).setDuration(TAB_IN).setInterpolator(AppMotion.spring(MotionRules.Spring.QUICK)).start();
    }
}

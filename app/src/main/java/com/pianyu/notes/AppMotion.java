package com.pianyu.notes;
import android.view.View;
import android.graphics.Rect;
import android.animation.TimeInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import static com.pianyu.notes.DesignTokens.*;
/** Shared interruptible motion with origin-anchored linear expansion and subtle spring physics. */
final class AppMotion {
    static PathInterpolator easing(){return new PathInterpolator(EASE_X1,EASE_Y1,EASE_X2,EASE_Y2);}
    static LinearInterpolator linear(){return new LinearInterpolator();}
    static void reset(View v){v.animate().cancel();v.setAlpha(1);v.setTranslationY(0);v.setTranslationX(0);v.setScaleX(1);v.setScaleY(1);}
    static void appear(View v,int duration,int shift,float alpha){reset(v);v.setAlpha(alpha);v.setTranslationY(shift);v.animate().alpha(1).translationY(0).setDuration(duration).setInterpolator(easing()).start();}
    static void settle(View v,float y,int duration,boolean enabled,Runnable end){v.animate().cancel();if(!enabled){reset(v);v.setTranslationY(y);if(end!=null)end.run();return;}v.animate().translationY(y).scaleX(1).scaleY(1).alpha(1).setDuration(duration).setInterpolator(easing()).withEndAction(end).start();}
    static TimeInterpolator spring(MotionRules.Spring type){return t->MotionRules.spring(t,type);}
    static void pop(View v,int duration,int shift,float scale,MotionRules.Spring type){
        reset(v);v.setScaleX(scale);v.setScaleY(scale);v.setTranslationY(shift);v.setAlpha(.72f);
        v.animate().scaleX(1).scaleY(1).translationY(0).alpha(1).setDuration(duration).setInterpolator(spring(type)).start();
    }
    static void press(View v,java.util.function.BooleanSupplier enabled){
        v.setOnTouchListener((view,event)->{int action=event.getActionMasked();if(!enabled.getAsBoolean()){view.animate().cancel();view.setScaleX(1);view.setScaleY(1);return false;}if(action==android.view.MotionEvent.ACTION_DOWN||action==android.view.MotionEvent.ACTION_UP||action==android.view.MotionEvent.ACTION_CANCEL){view.animate().cancel();float scale=action==android.view.MotionEvent.ACTION_DOWN?PRESS_SCALE:1;view.animate().scaleX(scale).scaleY(scale).setDuration(MICRO).setInterpolator(spring(MotionRules.Spring.QUICK)).start();}return false;});
    }
    static void pulse(View v,boolean enabled){
        reset(v);if(!enabled)return;v.setScaleX(.96f);v.setScaleY(.96f);
        v.animate().scaleX(NAV_PULSE_PEAK).scaleY(NAV_PULSE_PEAK).setDuration(NAV_PULSE_MS/2).setInterpolator(easing()).withEndAction(()->{
            if(v.isAttachedToWindow())v.animate().scaleX(1).scaleY(1).setDuration(NAV_PULSE_MS/2).setInterpolator(easing()).start();
        }).start();
    }
    static Rect screenBounds(View v){if(v==null||!v.isAttachedToWindow()||v.getWidth()==0||v.getHeight()==0)return null;int[] xy=new int[2];v.getLocationOnScreen(xy);return new Rect(xy[0],xy[1],xy[0]+v.getWidth(),xy[1]+v.getHeight());}
    /** Direct linear expansion anchored to the exact trigger origin (e.g. bottom-right '+' FAB). */
    static void fromOriginLinear(View v,Rect source,int duration){
        reset(v);
        Rect target=screenBounds(v);
        boolean validOrigin=source!=null&&target!=null&&v.getWidth()>0&&v.getHeight()>0&&source.width()<v.getWidth()&&source.height()<v.getHeight();
        if(validOrigin){
            float px=Math.max(0f,Math.min(v.getWidth(),source.centerX()-target.left));
            float py=Math.max(0f,Math.min(v.getHeight(),source.centerY()-target.top));
            v.setPivotX(px);v.setPivotY(py);
            float dx=Math.max(-v.getWidth()*.35f,Math.min(v.getWidth()*.35f,source.centerX()-(target.left+px)));
            float dy=Math.max(-v.getHeight()*.35f,Math.min(v.getHeight()*.35f,source.centerY()-(target.top+py)));
            v.setTranslationX(dx);v.setTranslationY(dy);
        }else{
            v.setPivotX(v.getWidth());v.setPivotY(v.getHeight());
        }
        v.setScaleX(.18f);v.setScaleY(.18f);v.setAlpha(0f);
        v.animate().scaleX(1f).scaleY(1f).translationX(0f).translationY(0f).alpha(1f)
            .setDuration(duration).setInterpolator(linear()).start();
    }
    /** Direct linear collapse back into the exact trigger origin. */
    static void toOriginLinear(View v,Rect source,int duration,Runnable end){
        v.animate().cancel();
        Rect target=screenBounds(v);
        float dx=0f,dy=0f;
        boolean validOrigin=source!=null&&target!=null&&v.getWidth()>0&&v.getHeight()>0&&source.width()<v.getWidth()&&source.height()<v.getHeight();
        if(validOrigin){
            float px=Math.max(0f,Math.min(v.getWidth(),source.centerX()-target.left));
            float py=Math.max(0f,Math.min(v.getHeight(),source.centerY()-target.top));
            v.setPivotX(px);v.setPivotY(py);
            dx=Math.max(-v.getWidth()*.35f,Math.min(v.getWidth()*.35f,source.centerX()-(target.left+px)));
            dy=Math.max(-v.getHeight()*.35f,Math.min(v.getHeight()*.35f,source.centerY()-(target.top+py)));
        }else{
            v.setPivotX(v.getWidth());v.setPivotY(v.getHeight());
        }
        v.animate().scaleX(.18f).scaleY(.18f).translationX(dx).translationY(dy).alpha(0f)
            .setDuration(duration).setInterpolator(linear()).withEndAction(end).start();
    }
    static void fromSource(View v,Rect source,int duration,int fallbackShift){
        fromOriginLinear(v,source,duration);
    }
    static void afterLayout(View v,Runnable task){
        if(v.isLaidOut()&&!v.isLayoutRequested()){task.run();return;}
        v.addOnLayoutChangeListener(new View.OnLayoutChangeListener(){public void onLayoutChange(View view,int l,int t,int r,int b,int ol,int ot,int or,int ob){view.removeOnLayoutChangeListener(this);task.run();}});
    }
    static void grow(View v,Design d,boolean vertical,int delay){
        if(!d.motion())return;
        if(vertical)v.setScaleY(0);else v.setScaleX(0);
        afterLayout(v,()->{if(!v.isAttachedToWindow()||!d.motion()){v.setScaleX(1);v.setScaleY(1);return;}v.setPivotX(vertical?v.getWidth()/2f:0);v.setPivotY(vertical?v.getHeight():v.getHeight()/2f);v.animate().scaleX(1).scaleY(1).setStartDelay(delay).setDuration(CHART_GROW_MS).setInterpolator(easing()).start();});
    }
    static void reveal(View v,Design d,int delay){if(!d.motion())return;v.setAlpha(0);afterLayout(v,()->{if(!v.isAttachedToWindow()||!d.motion()){v.setAlpha(1);return;}v.animate().alpha(1).setStartDelay(delay).setDuration(180).setInterpolator(easing()).start();});}
    private AppMotion(){}
}

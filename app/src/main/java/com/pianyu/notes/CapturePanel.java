package com.pianyu.notes;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.os.SystemClock;
import static com.pianyu.notes.DesignTokens.*;

/** Dedicated foreground recording surface expanding linearly from the exact bottom-right trigger origin. */
final class CapturePanel {
    private final Design d; private final Dialog dialog; private final TextView time,state,pause,finish,cancel;
    private final RecordingWave wave; private final Orb orb; private final LinearLayout surface;
    private final Rect origin;
    private boolean closing;
    CapturePanel(Activity host,Design d,Rect source,Runnable onFinish,Runnable onPause,Runnable onCancel){
        this.d=d;this.origin=source;dialog=new Dialog(host,R.style.PianyuDialog);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);dialog.setCancelable(false);dialog.setCanceledOnTouchOutside(false);
        LinearLayout outer=d.col();d.pad(outer,0,0,0,LG);
        surface=d.col();surface.setGravity(Gravity.CENTER_HORIZONTAL);MaterialSurface.apply(surface,d,DIALOG_RADIUS,GlassGrade.CAPTURE,d.windowBlur());d.pad(surface,XL,LG,XL,LG);
        state=d.text("●  正在录音",ACTION,d.errorColor(),true);state.setGravity(Gravity.CENTER);d.add(surface,state);d.gap(surface,SM);
        orb=new Orb(host,d);surface.addView(orb,new LinearLayout.LayoutParams(d.dp(CAPTURE_ORB),d.dp(CAPTURE_ORB)));
        time=d.text("00:00",CAPTURE_TIMER,d.ink(),true);d.digits(time);time.setGravity(Gravity.CENTER);d.add(surface,time);d.gap(surface,SM);
        wave=new RecordingWave(host,d);surface.addView(wave,new LinearLayout.LayoutParams(-1,d.dp(CAPTURE_WAVE)));d.gap(surface,LG);
        LinearLayout controls=d.row();cancel=d.captureAction("取消",false,onCancel);pause=d.captureAction("暂停",false,onPause);finish=d.captureAction("完成",true,onFinish);d.weighted(controls,cancel);d.hgap(controls,SM);d.weighted(controls,finish);d.hgap(controls,SM);d.weighted(controls,pause);d.add(surface,controls);
        d.add(outer,surface);
        ScrollView scroll=new ScrollView(host);scroll.setFillViewport(false);scroll.addView(outer,new ScrollView.LayoutParams(-1,-2));dialog.setContentView(scroll);
        Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setGravity(Gravity.BOTTOM|Gravity.END);d.styleOverlay(w,GlassGrade.CAPTURE);w.setWindowAnimations(0);w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
        dialog.show();if(w!=null){int width=host.getResources().getDisplayMetrics().widthPixels-d.dp(LG*2);int height=host.getResources().getDisplayMetrics().heightPixels-d.dp(XL*3);w.setLayout(Math.max(1,Math.min(width,d.dp(CAPTURE_MAX))),WindowManager.LayoutParams.WRAP_CONTENT);WindowManager.LayoutParams attrs=w.getAttributes();attrs.x=d.dp(LG);w.setAttributes(attrs);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);surface.measure(View.MeasureSpec.makeMeasureSpec(Math.max(1,Math.min(width,d.dp(CAPTURE_MAX))),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));if(surface.getMeasuredHeight()>height)w.setLayout(Math.max(1,Math.min(width,d.dp(CAPTURE_MAX))),Math.max(1,height));}
        if(d.motion()){surface.setAlpha(0);AppMotion.afterLayout(surface,()->{if(!closing&&dialog.isShowing())AppMotion.fromOriginLinear(surface,origin,220);});}
    }
    void update(long duration,float level,boolean paused){if(closing)return;d.updateText(time,Core.duration(duration));d.updateText(state,paused?"录音已暂停":"●  正在录音");d.updateText(pause,paused?"继续":"暂停");wave.sample(paused?0:level);orb.sample(level,paused);}
    void finishing(){closing=true;finish.setEnabled(false);pause.setEnabled(false);cancel.setEnabled(false);state.setText("正在保存录音…");wave.clear();orb.sample(0,true);}
    void close(boolean animate,Runnable after){closing=true;if(animate&&d.motion()&&surface.isAttachedToWindow()){AppMotion.toOriginLinear(surface,origin,180,()->{dialog.dismiss();after.run();});}else{surface.animate().cancel();dialog.dismiss();after.run();}}
    private static final class Orb extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);private final Design d;private float smooth;private boolean paused;private RadialGradient halo;
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);float r=Math.min(w,h)/2f;halo=r>0?new RadialGradient(w/2f,h/2f,r,new int[]{d.trackOn(), d.tint(), android.graphics.Color.TRANSPARENT},new float[]{0,.65f,1},Shader.TileMode.CLAMP):null;}
        Orb(Activity c,Design d){super(c);this.d=d;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        void sample(float level,boolean paused){this.paused=paused;smooth=QuietMotion.smooth(smooth,paused?0:level);invalidate();}
        @Override protected void onDraw(Canvas c){float x=getWidth()/2f,y=getHeight()/2f,r=Math.min(x,y);float pulse=paused||!d.motion()?0:MotionRules.breath(SystemClock.elapsedRealtime(),BREATH_MS,true);float amp=paused||!d.motion()?0:smooth;paint.setStyle(Paint.Style.FILL);paint.setColor(d.softSurface());paint.setShader(halo);c.drawCircle(x,y,r*(.86f+.04f*pulse+.07f*amp),paint);paint.setShader(null);paint.setColor(d.tint());c.drawCircle(x,y,r*(.70f+.05f*pulse+.10f*amp),paint);paint.setColor(d.trackOn());c.drawCircle(x,y,r*(.52f+.10f*amp),paint);paint.setColor(d.accent());c.drawCircle(x,y,r*.38f,paint);paint.setColor(WHITE);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(d.dp(2));paint.setStrokeCap(Paint.Cap.ROUND);float u=r/12f;c.drawRoundRect(x-1.2f*u,y-2.5f*u,x+1.2f*u,y+.9f*u,u,u,paint);c.drawArc(x-2.2f*u,y-1.3f*u,x+2.2f*u,y+2.5f*u,0,180,false,paint);c.drawLine(x,y+2.5f*u,x,y+3.5f*u,paint);c.drawLine(x-u,y+3.5f*u,x+u,y+3.5f*u,paint);}
    }
}

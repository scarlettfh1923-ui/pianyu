package com.pianyu.notes;

import android.app.Dialog;
import android.content.Context;
import android.view.*;
import android.widget.*;
import android.graphics.Color;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import static com.pianyu.notes.DesignTokens.*;

/** Streamlined bottom action sheet: 4-tile quick grid + compact list + custom rich sheets with unified bottom glide-up spring motion. */
@SuppressWarnings("deprecation")
final class AppSheet {
    static void show(Context c,Design d,String[] items,IntConsumer action){
        Dialog dialog=new Dialog(c,R.style.PianyuDialog);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);dialog.setCancelable(true);dialog.setCanceledOnTouchOutside(true);
        LinearLayout frame=d.col();d.pad(frame,MD,0,MD,MD);
        LinearLayout panel=d.col();MaterialSurface.apply(panel,d,DIALOG_RADIUS,GlassGrade.MENU,d.windowBlur());d.pad(panel,LG,XS,LG,LG);d.add(frame,panel);
        FrameLayout handle=new FrameLayout(c);handle.setContentDescription("下滑关闭菜单");handle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        View line=new View(c);line.setBackground(d.shape(d.line(),2));FrameLayout.LayoutParams handleParams=new FrameLayout.LayoutParams(d.dp(SHEET_HANDLE_WIDTH),d.dp(SHEET_HANDLE_HEIGHT),Gravity.CENTER);handle.addView(line,handleParams);panel.addView(handle,new LinearLayout.LayoutParams(-1,d.dp(24)));
        final boolean[] closing={false};
        Runnable cancel=()->{if(closing[0])return;closing[0]=true;close(d,dialog,panel,null);};
        java.util.function.IntConsumer pick=index->{if(closing[0])return;closing[0]=true;dialog.setCancelable(false);dialog.setCanceledOnTouchOutside(false);close(d,dialog,panel,()->action.accept(index));};

        // Note contextual menu: compact 3-tier layout (4 quick icon tiles + 5 actions + separate danger pill).
        boolean noteActions=(items.length==10||items.length==11)&&"编辑笔记".equals(items[0])&&"管理本则标签".equals(items[9]);
        if(noteActions){
            d.gap(panel,XS);
            LinearLayout grid=d.row();
            boolean starred=items[1].contains("取消");
            int[] quickIdx={0,1,5,6};
            int[] quickGlyph={17,18,19,20};
            String[] quickLabel={"编辑",starred?"已收藏":"收藏","复制","分享"};
            for(int q=0;q<4;q++){
                final int targetIdx=quickIdx[q];
                boolean highlight=q==1&&starred;
                LinearLayout tile=d.col();tile.setGravity(Gravity.CENTER);
                tile.setMinimumHeight(d.dp(58));
                tile.setBackground(d.ripple(highlight?d.warmTint():d.softNeutral(),12f));
                d.pad(tile,XS,SM,XS,SM);
                Glyph g=new Glyph(c,quickGlyph[q],highlight?d.warmInk():d.ink(),19);
                tile.addView(g,new LinearLayout.LayoutParams(d.dp(22),d.dp(22)));
                d.gap(tile,XS);
                TextView t=d.text(quickLabel[q],11,highlight?d.warmInk():d.second(),highlight);
                t.setGravity(Gravity.CENTER);t.setSingleLine(true);
                d.add(tile,t);
                tile.setContentDescription(items[targetIdx]);tile.setFocusable(true);
                tile.setOnClickListener(v->pick.accept(targetIdx));
                AppMotion.press(tile,d::motion);
                d.weighted(grid,tile);
                if(q<3)d.hgap(grid,SM);
            }
            d.add(panel,grid);
            d.gap(panel,MD);
            LinearLayout listBox=d.col();
            listBox.setBackground(d.shape(d.softSurface(),14f));
            d.pad(listBox,MD,XS,MD,XS);
            int[] middleIdx=items.length==11?new int[]{10,2,3,8,9,4}:new int[]{2,3,8,9,4};
            for(int m=0;m<middleIdx.length;m++){
                final int targetIdx=middleIdx[m];
                TextView row=d.text(items[targetIdx],ACTION,d.ink(),false);
                row.setGravity(Gravity.CENTER_VERTICAL);row.setMinHeight(d.dp(44));
                d.pad(row,XS,SM,XS,SM);row.setBackground(d.ripple(Color.TRANSPARENT,SMALL_RADIUS));
                row.setFocusable(true);row.setOnClickListener(v->pick.accept(targetIdx));
                d.add(listBox,row);
                if(m+1<middleIdx.length)d.divider(listBox);
            }
            d.add(panel,listBox);
            d.gap(panel,MD);
            TextView danger=d.text(items[7],ACTION,d.errorColor(),true);
            danger.setGravity(Gravity.CENTER);danger.setMinHeight(d.dp(46));
            danger.setBackground(d.ripple(d.errorTint(),12f));
            danger.setFocusable(true);danger.setOnClickListener(v->pick.accept(7));
            AppMotion.press(danger,d::motion);
            d.add(panel,danger);
        }else{
            ScrollView scroll=new ScrollView(c){@Override protected void onMeasure(int w,int h){int max=Math.max(d.dp(CONTROL),(int)(getResources().getDisplayMetrics().heightPixels*.72f));super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(Math.min(max,View.MeasureSpec.getMode(h)==View.MeasureSpec.UNSPECIFIED?max:View.MeasureSpec.getSize(h)),View.MeasureSpec.AT_MOST));}};
            scroll.setVerticalScrollBarEnabled(false);LinearLayout rows=d.col();scroll.addView(rows,new ScrollView.LayoutParams(-1,-2));d.add(panel,scroll);
            for(int i=0;i<items.length;i++){
                final int index=i;TextView row=d.text(items[i],ACTION,d.ink(),false);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinHeight(d.dp(CONTROL));d.pad(row,SM,SM,SM,SM);row.setBackground(d.ripple(Color.TRANSPARENT,SMALL_RADIUS));row.setFocusable(true);row.setOnClickListener(v->pick.accept(index));d.add(rows,row);if(i+1<items.length)d.divider(rows);
            }
        }
        attachSheetChrome(c,d,dialog,frame,panel,handle,closing,cancel);
    }

    /** Unified custom bottom sheet sharing identical drag physics, glass surface, and Spring.SOFT glide-up animation. */
    static void custom(Context c,Design d,String title,String subtitle,BiConsumer<LinearLayout,java.util.function.Consumer<Runnable>> builder){
        Dialog dialog=new Dialog(c,R.style.PianyuDialog);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);dialog.setCancelable(true);dialog.setCanceledOnTouchOutside(true);
        LinearLayout frame=d.col();d.pad(frame,MD,0,MD,MD);
        LinearLayout panel=d.col();MaterialSurface.apply(panel,d,DIALOG_RADIUS,GlassGrade.MENU,d.windowBlur());d.pad(panel,LG,XS,LG,LG);d.add(frame,panel);
        FrameLayout handle=new FrameLayout(c);handle.setContentDescription("下滑关闭面板");handle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        View line=new View(c);line.setBackground(d.shape(d.line(),2));handle.addView(line,new FrameLayout.LayoutParams(d.dp(SHEET_HANDLE_WIDTH),d.dp(SHEET_HANDLE_HEIGHT),Gravity.CENTER));panel.addView(handle,new LinearLayout.LayoutParams(-1,d.dp(24)));
        final boolean[] closing={false};
        Runnable cancel=()->{if(closing[0])return;closing[0]=true;close(d,dialog,panel,null);};
        java.util.function.Consumer<Runnable> dismissThen=after->{if(closing[0])return;closing[0]=true;dialog.setCancelable(false);dialog.setCanceledOnTouchOutside(false);close(d,dialog,panel,after);};
        if(title!=null&&!title.isEmpty()){
            d.add(panel,d.text(title,DIALOG_TITLE,d.ink(),true));
            if(subtitle!=null&&!subtitle.isEmpty()){d.gap(panel,XS);d.add(panel,d.label(subtitle));}
            d.gap(panel,MD);
        }
        ScrollView scroll=new ScrollView(c){@Override protected void onMeasure(int w,int h){int max=Math.max(d.dp(120),(int)(getResources().getDisplayMetrics().heightPixels*.74f));super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(Math.min(max,View.MeasureSpec.getMode(h)==View.MeasureSpec.UNSPECIFIED?max:View.MeasureSpec.getSize(h)),View.MeasureSpec.AT_MOST));}};
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body=d.col();
        scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        d.add(panel,scroll);
        builder.accept(body,dismissThen);
        attachSheetChrome(c,d,dialog,frame,panel,handle,closing,cancel);
    }

    private static void attachSheetChrome(Context c,Design d,Dialog dialog,LinearLayout frame,LinearLayout panel,FrameLayout handle,boolean[] closing,Runnable cancel){
        handle.setOnTouchListener(new View.OnTouchListener(){float start,base;VelocityTracker velocity;boolean drag;int pointer=-1;final int slop=ViewConfiguration.get(c).getScaledTouchSlop();
            void release(){if(velocity!=null){velocity.recycle();velocity=null;}pointer=-1;}
            @Override public boolean onTouch(View v,android.view.MotionEvent e){if(closing[0]){release();return true;}switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN: release();pointer=e.getPointerId(0);panel.animate().cancel();base=panel.getTranslationY();start=e.getRawY();drag=false;velocity=VelocityTracker.obtain();velocity.addMovement(e);return true;
                case MotionEvent.ACTION_MOVE: if(pointer!=e.getPointerId(0)){release();AppMotion.settle(panel,0,STATE,d.motion(),null);return true;}if(velocity!=null)velocity.addMovement(e);float dy=e.getRawY()-start;if(Math.abs(dy)>slop)drag=true;if(drag)panel.setTranslationY(InteractionRules.sheetOffset(base+dy,panel.getHeight()));return true;
                case MotionEvent.ACTION_POINTER_DOWN: release();drag=false;AppMotion.settle(panel,0,STATE,d.motion(),null);return true;
                case MotionEvent.ACTION_UP: if(velocity!=null){velocity.addMovement(e);velocity.computeCurrentVelocity(1000);float speed=velocity.getYVelocity(pointer);boolean dismiss=drag&&InteractionRules.dismissSheet(panel.getTranslationY(),panel.getHeight(),d.dp(SHEET_DISMISS_DISTANCE),speed,d.dp(SHEET_FLING),slop);release();if(dismiss){cancel.run();return true;}}AppMotion.settle(panel,0,STATE,d.motion(),null);return true;
                case MotionEvent.ACTION_CANCEL: release();AppMotion.settle(panel,0,STATE,d.motion(),null);return true;
                default:return true;}}});
        frame.setOnApplyWindowInsetsListener((v,insets)->{
            int navB=android.os.Build.VERSION.SDK_INT>=30?insets.getInsets(WindowInsets.Type.navigationBars()|WindowInsets.Type.ime()).bottom:insets.getSystemWindowInsetBottom();
            int targetB=d.dp(MD)+navB;
            if(v.getPaddingBottom()!=targetB)v.setPadding(v.getPaddingLeft(),v.getPaddingTop(),v.getPaddingRight(),targetB);
            return insets;
        });
        dialog.setContentView(frame);Window w=dialog.getWindow();if(w==null)return;w.setBackgroundDrawableResource(android.R.color.transparent);w.setGravity(Gravity.BOTTOM);d.styleOverlay(w,GlassGrade.MENU);w.setWindowAnimations(0);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();w.setLayout(Math.min(d.dp(SHEET_MAX_WIDTH+LG*2),c.getResources().getDisplayMetrics().widthPixels),WindowManager.LayoutParams.WRAP_CONTENT);
        dialog.setOnDismissListener(a->{closing[0]=true;panel.animate().cancel();});
        if(d.motion()){
            panel.setAlpha(0f);
            panel.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
                @Override public boolean onPreDraw(){
                    panel.getViewTreeObserver().removeOnPreDrawListener(this);
                    if(dialog.isShowing()&&!closing[0]){
                        panel.setTranslationY(d.dp(56));panel.setScaleX(0.98f);panel.setScaleY(0.98f);
                        panel.animate().translationY(0f).scaleX(1f).scaleY(1f).alpha(1f)
                            .setDuration(260).setInterpolator(AppMotion.spring(MotionRules.Spring.SOFT)).start();
                    }
                    return true;
                }
            });
        }
    }

    private static void close(Design d,Dialog dialog,View panel,Runnable action){
        if(!d.motion()){if(dialog.isShowing()){dialog.dismiss();if(action!=null)action.run();}return;}
        panel.animate().cancel();
        Window w=dialog.getWindow();
        if(w!=null){
            float startDim=d.isDark()?0.48f:DIM;
            android.animation.ValueAnimator dimAnim=android.animation.ValueAnimator.ofFloat(startDim,0f);
            dimAnim.setDuration(170L);
            dimAnim.setInterpolator(AppMotion.easing());
            dimAnim.addUpdateListener(a->{if(dialog.isShowing()){try{w.setDimAmount((Float)a.getAnimatedValue());}catch(Exception ignored){}}});
            dimAnim.start();
        }
        panel.animate().translationY(d.dp(64)).alpha(0f).setDuration(170).setInterpolator(AppMotion.easing())
            .withEndAction(()->{if(dialog.isShowing()){dialog.dismiss();if(action!=null)action.run();}}).start();
    }
    private AppSheet(){}
}

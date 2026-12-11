package com.pianyu.notes;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.*;
import android.os.Build;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import static com.pianyu.notes.DesignTokens.*;

/** Independent composer: continuous prefiltered backdrop, no optical displacement, sharp controls. */
final class GlassDock extends FrameLayout {
    private final ScrollView scroll;
    private final LinearLayout content,controls;
    private final View composer;
    private final FrameLayout overlay;
    private final Sample sample;
    private final Design d;
    private final Rect lensRect=new Rect();
    private final int[] a=new int[2],b=new int[2];
    private boolean enabled,dirty=true;
    private long last;
    private int oldY=Integer.MIN_VALUE,oldTop=-1,oldWidth=-1,oldHeight=-1,oldContentHeight=-1;
    private final ViewTreeObserver.OnPreDrawListener predraw=this::beforeDraw;
    GlassDock(Context context,Design d,ScrollView scroll,LinearLayout content,LinearLayout controls,View composer){
        super(context);setClipChildren(false);setClipToPadding(false);this.d=d;this.scroll=scroll;this.content=content;this.controls=controls;this.composer=composer;
        ActivityManager am=(ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);
        enabled=Build.VERSION.SDK_INT>=31&&am!=null&&!am.isLowRamDevice();
        addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        overlay=new FrameLayout(context){@Override protected void onMeasure(int widthSpec,int heightSpec){
            int w=MeasureSpec.getSize(widthSpec),max=MeasureSpec.getSize(heightSpec);
            controls.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(max,MeasureSpec.AT_MOST));
            int h=controls.getMeasuredHeight();setMeasuredDimension(w,h);sample.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
        }};overlay.setClipChildren(false);overlay.setClipToPadding(false);overlay.setClickable(false);
        sample=new Sample(context);sample.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);overlay.addView(sample,new FrameLayout.LayoutParams(-1,-1));
        controls.setClipChildren(false);controls.setClipToPadding(false);overlay.addView(controls,new FrameLayout.LayoutParams(-1,-2));addView(overlay,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        setMaterial(enabled);
    }
    View controls(){return overlay;}
    void dirty(){dirty=true;invalidate();}
    private void setMaterial(boolean blur){sample.setVisibility(blur?VISIBLE:GONE);if(composer!=null)MaterialSurface.apply(composer,d,CAPSULE,GlassGrade.COMPOSER,blur);}
    @Override protected void onMeasure(int w,int h){
        if(overlay.getVisibility()==VISIBLE)overlay.measure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(w),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(h),MeasureSpec.AT_MOST));
        int inset=MaterialRules.bottomInset(overlay.getVisibility()==VISIBLE,overlay.getMeasuredHeight(),MeasureSpec.getSize(h));
        if(scroll.getPaddingBottom()!=inset)scroll.setPadding(scroll.getPaddingLeft(),scroll.getPaddingTop(),scroll.getPaddingRight(),inset);
        super.onMeasure(w,h);
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();dirty=true;getViewTreeObserver().addOnPreDrawListener(predraw);}
    @Override protected void onDetachedFromWindow(){getViewTreeObserver().removeOnPreDrawListener(predraw);sample.release();super.onDetachedFromWindow();}
    private void fallback(){enabled=false;sample.release();setMaterial(false);invalidate();}
    private boolean beforeDraw(){
        if(!enabled||getWindowVisibility()!=VISIBLE||!isShown()||overlay.getVisibility()!=VISIBLE||sample.getWidth()<=0||sample.getHeight()<=0)return true;
        if(!isHardwareAccelerated()){fallback();return true;}
        composer.getLocationInWindow(a);sample.getLocationInWindow(b);int l=a[0]-b[0],t=a[1]-b[1],r=l+composer.getWidth(),bottom=t+composer.getHeight();
        if(lensRect.left!=l||lensRect.top!=t||lensRect.right!=r||lensRect.bottom!=bottom){lensRect.set(l,t,r,bottom);sample.invalidateOutline();dirty=true;}
        int y=scroll.getScrollY(),top=overlay.getTop(),width=sample.getWidth(),height=sample.getHeight(),ch=content.getHeight();
        if(!dirty&&y==oldY&&top==oldTop&&width==oldWidth&&height==oldHeight&&ch==oldContentHeight)return true;
        long now=SystemClock.uptimeMillis();if(now-last<GLASS_REFRESH_MS){postInvalidateDelayed(GLASS_REFRESH_MS-(now-last));return true;}
        try{sample.update(content,scroll.getLeft()+content.getLeft()-overlay.getLeft(),scroll.getTop()+content.getTop()-y-top,width,height,d.dp(GlassGrade.COMPOSER.blur*2));oldY=y;oldTop=top;oldWidth=width;oldHeight=height;oldContentHeight=ch;last=now;dirty=false;}
        catch(RuntimeException|OutOfMemoryError failure){fallback();}return true;
    }
    private final class Sample extends View {
        private Bitmap bitmap,rawBackdrop;private LiquidLens lens;private int pad;private int[] pixels,scratch;private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);private final Rect dest=new Rect();
        Sample(Context c){super(c);setOutlineProvider(new ViewOutlineProvider(){public void getOutline(View v,Outline o){if(lensRect.isEmpty())o.setEmpty();else o.setRoundRect(lensRect,d.dp(CAPSULE));}});setClipToOutline(true);}
        void update(View source,int x,int y,int w,int h,int extra){
            pad=extra;int bw=MaterialRules.sampleSize(w),bh=Math.max(1,Math.round((h+2*pad)*bw/(float)w));
            if(bitmap==null||bitmap.getWidth()!=bw||bitmap.getHeight()!=bh){release();bitmap=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);rawBackdrop=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);pixels=new int[bw*bh];scratch=new int[bw*bh];}
            bitmap.eraseColor(PAPER);Canvas c=new Canvas(bitmap);c.scale((float)bw/w,(float)bh/(h+2*pad));c.translate(x,y+pad);source.draw(c);
            if(rawBackdrop!=null){Canvas raw=new Canvas(rawBackdrop);raw.drawBitmap(bitmap,0,0,null);}bitmap.getPixels(pixels,0,bw,0,0,bw,bh);FrostRules.blur(pixels,scratch,bw,bh,FrostRules.radius(d.dp(GlassGrade.COMPOSER.blur),w,bw));bitmap.setPixels(pixels,0,bw,0,0,bw,bh);invalidate();
        }
        @Override protected void onDraw(Canvas c){
            if(bitmap==null)return;
            if(Build.VERSION.SDK_INT>=33 && c.isHardwareAccelerated() && rawBackdrop!=null && !lensRect.isEmpty()){
                try{
                    if(lens==null)lens=new LiquidLens();
                    // The lens samples unblurred reading content. Its shader masks to the composer bounds.
                    // Controls and text are rendered later as separate foreground children.
                    lens.draw(c,rawBackdrop,getWidth(),getHeight(),pad,lensRect,getResources().getDisplayMetrics().density,
                        lensRect.exactCenterX(),lensRect.exactCenterY(),0f);
                    return;
                }catch(RuntimeException|LinkageError ex){lens=null; /* preserve frosted fallback */}
            }
            dest.set(0,-pad,getWidth(),getHeight()+pad);c.drawBitmap(bitmap,null,dest,paint);
        }
        void release(){bitmap=null;rawBackdrop=null;lens=null;pixels=null;scratch=null;}
    }
}

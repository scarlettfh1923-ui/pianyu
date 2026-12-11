package com.pianyu.notes;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.ShapeDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import java.io.File;
import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Decode on first draw. Offscreen cards retain their geometry but can release the bitmap. */
final class NoteImageView extends ImageView implements ViewTreeObserver.OnScrollChangedListener {
    private static final ExecutorService DECODER=Executors.newFixedThreadPool(2);
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final int BUDGET=(int)Math.min(12L*1024*1024,Runtime.getRuntime().maxMemory()/16);
    private static final LruCache<String,Bitmap> CACHE=new LruCache<String,Bitmap>(BUDGET){
        @Override protected int sizeOf(String key,Bitmap value){return value.getAllocationByteCount();}
    };
    private static final LruCache<String,Point> SIZES=new LruCache<>(160);
    private final Rect visible=new Rect();
    private File file;
    private String key;
    private int width,height;
    private Drawable placeholder;
    private boolean loaded,failed,watching;
    private Request pending;

    NoteImageView(Context context){super(context);}

    static void trim(){CACHE.evictAll();SIZES.evictAll();}

    void load(File source,int w,int h){
        release();
        file=source;
        width=w;
        height=h;
        failed=false;
        key=source.getAbsolutePath()+"|"+source.lastModified()+"|"+source.length()+"|"+w+"x"+h;
        placeholder=null;
        Bitmap cached=CACHE.get(key);
        if(getAdjustViewBounds()){
            // Preserve the original wrap_content height while pixel data is being decoded.
            Point size=SIZES.get(key);
            if(size==null){
                size=cached==null?NoteImages.sampledSize(source,w,h):new Point(cached.getWidth(),cached.getHeight());
                if(size!=null)SIZES.put(key,size);
            }
            if(size!=null){
                ShapeDrawable space=new ShapeDrawable();
                space.getPaint().setColor(Color.TRANSPARENT);
                space.setIntrinsicWidth(size.x);
                space.setIntrinsicHeight(size.y);
                placeholder=space;
            }
        }
        setImageDrawable(placeholder);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        if(!isAttachedToWindow()||file==null||failed||loaded||pending!=null)return;
        watch();
        if(getLocalVisibleRect(visible))schedule();
    }
    private void schedule(){
        pending=new Request(this,file,key,width,height);
        // Keep drawable changes outside the drawing pass.
        MAIN.post(pending);
    }

    private void watch(){
        if(!watching){
            getViewTreeObserver().addOnScrollChangedListener(this);
            watching=true;
        }
    }

    private void release(){
        if(pending!=null){pending.cancelled=true;pending=null;}
        if(loaded){loaded=false;setImageDrawable(placeholder);}
    }

    @Override public void onScrollChanged(){
        if(file==null||failed)return;
        if(!getLocalVisibleRect(visible))release();
        else if(!loaded&&pending==null)schedule();
    }

    @Override protected void onDetachedFromWindow(){
        release();
        if(watching){
            ViewTreeObserver observer=getViewTreeObserver();
            if(observer.isAlive())observer.removeOnScrollChangedListener(this);
            watching=false;
        }
        super.onDetachedFromWindow();
    }

    private static final class Request implements Runnable {
        final WeakReference<NoteImageView> owner;
        final File file;
        final String key;
        final int width,height;
        volatile boolean cancelled;
        Request(NoteImageView view,File file,String key,int width,int height){
            owner=new WeakReference<>(view);
            this.file=file;this.key=key;this.width=width;this.height=height;
        }
        @Override public void run(){
            NoteImageView view=owner.get();
            if(cancelled||view==null||view.pending!=this)return;
            Bitmap hit=CACHE.get(key);
            if(hit!=null){deliver(hit);return;}
            DECODER.execute(this::decode);
        }
        private void decode(){
            if(cancelled)return;
            Bitmap image=CACHE.get(key);
            if(image==null)image=NoteImages.decodeSampled(file,width,height);
            if(cancelled)return;
            final Bitmap result=image;
            MAIN.post(()->deliver(result));
        }
        private void deliver(Bitmap result){
            NoteImageView view=owner.get();
            if(cancelled||view==null||view.pending!=this||!view.isAttachedToWindow())return;
            view.pending=null;
            if(result==null){view.failed=true;view.release();return;}
            if(result.getAllocationByteCount()<=BUDGET)CACHE.put(key,result);
            view.loaded=true;
            view.setImageBitmap(result);
        }
    }
}

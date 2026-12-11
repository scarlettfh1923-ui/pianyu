package com.pianyu.notes;

import android.os.Build;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsAnimation;
import java.util.List;

/** Applies the animated IME inset instead of jumping to its target before the IME moves. */
@SuppressWarnings("deprecation")
final class QuietInsets {
    static void install(View root,boolean animate){install(root,animate,false);}
    static void install(View root,boolean animate,boolean immersiveTop){
        if(Build.VERSION.SDK_INT>=30){Api30.install(root,animate,immersiveTop);}
        else root.setOnApplyWindowInsetsListener((v,i)->{
            // adjustResize already accounts for the visible keyboard on older Android.
            int bottom=i.getStableInsetBottom();
            int safe=i.getSystemWindowInsetBottom();
            v.setPadding(i.getSystemWindowInsetLeft(),immersiveTop?0:i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),Math.min(bottom,safe));
            return i;
        });
        root.requestApplyInsets();
    }
    @android.annotation.TargetApi(30)
    private static final class Api30 extends WindowInsetsAnimation.Callback {
        final View root; final boolean animate; final boolean immersiveTop; int imeAnimations; WindowInsets target;
        Api30(View root,boolean animate,boolean immersiveTop){super(DISPATCH_MODE_CONTINUE_ON_SUBTREE);this.root=root;this.animate=animate;this.immersiveTop=immersiveTop;}
        static void install(View root,boolean animate,boolean immersiveTop){
            Api30 callback=new Api30(root,animate,immersiveTop);
            root.setOnApplyWindowInsetsListener((v,i)->{callback.target=i;if(!animate||callback.imeAnimations==0)callback.apply(i);return i;});
            root.setWindowInsetsAnimationCallback(animate?callback:null);
        }
        void apply(WindowInsets i){
            android.graphics.Insets s=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            int b=InteractionRules.bottomInset(s.bottom,i.getInsets(WindowInsets.Type.ime()).bottom);
            if(root.getPaddingLeft()!=s.left||root.getPaddingTop()!=(immersiveTop?0:s.top)||root.getPaddingRight()!=s.right||root.getPaddingBottom()!=b)root.setPadding(s.left,immersiveTop?0:s.top,s.right,b);
        }
        @Override public void onPrepare(WindowInsetsAnimation a){if((a.getTypeMask()&WindowInsets.Type.ime())!=0)imeAnimations++;}
        @Override public WindowInsets onProgress(WindowInsets insets,List<WindowInsetsAnimation> running){if(animate)apply(insets);return insets;}
        @Override public void onEnd(WindowInsetsAnimation a){if((a.getTypeMask()&WindowInsets.Type.ime())!=0)imeAnimations=Math.max(0,imeAnimations-1);if(imeAnimations==0&&target!=null)apply(target);}
    }
    private QuietInsets(){}
}

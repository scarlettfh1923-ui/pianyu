package com.pianyu.notes;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.View;
import static com.pianyu.notes.DesignTokens.*;
/** Neutral frosted cover supporting both light and dark surface themes. */
final class MaterialSurface {
    static Drawable surface(Design d,int radius,GlassGrade grade,boolean translucent){
        GradientDrawable fill=new GradientDrawable();
        fill.setCornerRadius(d.dp(radius));
        fill.setColor(grade.color(d.isDark(),translucent));
        if(d.isDark())fill.setStroke(Math.max(1,d.dp(0.75f)),d.noteBorder());
        return fill;
    }
    static void apply(View v,Design d,int radius,GlassGrade grade,boolean backdrop){
        v.setBackground(surface(d,radius,grade,backdrop));v.setElevation(d.dp(grade.elevation));
        v.setOutlineProvider(new android.view.ViewOutlineProvider(){public void getOutline(View view,Outline outline){outline.setRoundRect(0,0,view.getWidth(),view.getHeight(),d.dp(radius));outline.setAlpha(.35f);}});
        if(android.os.Build.VERSION.SDK_INT>=28){v.setOutlineAmbientShadowColor(MATERIAL_SHADOW);v.setOutlineSpotShadowColor(MATERIAL_SHADOW);}
    }
    private MaterialSurface(){}
}

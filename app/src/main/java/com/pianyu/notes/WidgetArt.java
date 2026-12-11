package com.pianyu.notes;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.*;
import static com.pianyu.notes.DesignTokens.*;

/** Off-screen high-DPI Canvas renderer for crisp widget arcs, progress rings, and rounded heatmaps synced with active theme accent. */
final class WidgetArt {
    static boolean isDark(Context c){
        int mode=c.getSharedPreferences("appearance",0).getInt("theme_mode",0);
        if(mode==1)return false;
        if(mode==2)return true;
        return (c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
    }

    static int accentMode(Context c){
        return Math.max(0,Math.min(4,c.getSharedPreferences("appearance",0).getInt("accent_mode",0)));
    }

    static int accentColor(Context c,boolean dark){
        int[] light={ACCENT,0xFF0E8A5F,0xFFD94A26,0xFF6B3FE0,0xFF1F2430};
        int[] night={D_ACCENT,0xFF3CD49F,0xFFFF7B57,0xFFA182FF,0xFFCBD3E3};
        int m=accentMode(c);
        return dark?night[m]:light[m];
    }

    static int tintColor(Context c,boolean dark){
        int[] light={TINT,0xFFE2F6EE,0xFFFFECE6,0xFFF1EBFF,0xFFEAEDF3};
        int[] night={D_TINT,0xFF133328,0xFF3D1E18,0xFF281E47,0xFF262C38};
        int m=accentMode(c);
        return dark?night[m]:light[m];
    }

    static int[] heatPalette(Context c,boolean dark){
        int m=accentMode(c);
        if(dark){
            return switch(m){
                case 1->new int[]{D_SOFT_NEUTRAL,0xFF133328,0xFF1A5440,0xFF288B68,0xFF3CD49F};
                case 2->new int[]{D_SOFT_NEUTRAL,0xFF3D1E18,0xFF6B2E22,0xFFB54931,0xFFFF7B57};
                case 3->new int[]{D_SOFT_NEUTRAL,0xFF281E47,0xFF43307A,0xFF6E51C2,0xFFA182FF};
                case 4->new int[]{D_SOFT_NEUTRAL,0xFF2A303D,0xFF4A5366,0xFF838FA6,0xFFCBD3E3};
                default->new int[]{D_SOFT_NEUTRAL,D_TINT,D_HEAT_2,D_HEAT_3,D_HEAT_4};
            };
        }
        return switch(m){
            case 1->new int[]{0xFFE6F4EE,0xFFB3E5D1,0xFF6ACBA7,0xFF2EAD7F,0xFF0E8A5F};
            case 2->new int[]{0xFFFAECE8,0xFFFAC6B8,0xFFF5977F,0xFFE86A4A,0xFFD94A26};
            case 3->new int[]{0xFFF0ECFA,0xFFD3C4FA,0xFFB096F5,0xFF8D68EB,0xFF6B3FE0};
            case 4->new int[]{0xFFEBEEF3,0xFFCFD5DF,0xFF9AA3B5,0xFF566074,0xFF1F2430};
            default->new int[]{0xFFE6ECFA,0xFFBACBFF,0xFF7FA0FF,0xFF436BFF,ACCENT};
        };
    }

    /** Crisp rounded-cap theme-accent circular arc progress ring with centered tabular digits. */
    static Bitmap actionRing(Context c,int done,int total,boolean dark){
        float d=Math.max(2f,c.getResources().getDisplayMetrics().density);
        int size=Math.round(92*d);
        Bitmap bmp=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bmp);
        float stroke=9.5f*d;
        float pad=stroke/2f+4f*d;
        RectF oval=new RectF(pad,pad,size-pad,size-pad);

        Paint track=new Paint(Paint.ANTI_ALIAS_FLAG);
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(stroke);
        track.setColor(dark?D_SOFT_NEUTRAL:tintColor(c,false));
        canvas.drawArc(oval,0,360,false,track);

        float frac=total<=0?0f:Math.max(0f,Math.min(1f,(float)done/total));
        if(frac>0f){
            Paint prog=new Paint(Paint.ANTI_ALIAS_FLAG);
            prog.setStyle(Paint.Style.STROKE);
            prog.setStrokeWidth(stroke);
            prog.setStrokeCap(Paint.Cap.ROUND);
            prog.setColor(accentColor(c,dark));
            canvas.drawArc(oval,-90f,Math.max(10f,360f*frac),false,prog);
        }

        Paint text=new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
        text.setColor(dark?D_INK:INK);
        text.setTextSize(20f*d);
        String label=total<=0?"0/0":(done+"/"+total);
        Paint.FontMetrics fm=text.getFontMetrics();
        float cy=size/2f-(fm.ascent+fm.descent)/2f;
        canvas.drawText(label,size/2f,cy,text);
        return bmp;
    }

    /** 4-shade theme-accent rounded-square contribution heatmap adapted to widget width. */
    static Bitmap heatmap(Context c,int[] dailyCounts,int cols,boolean dark){
        float d=Math.max(2f,c.getResources().getDisplayMetrics().density);
        int rows=3;
        boolean showLabels=cols>=10;
        int labelW=showLabels?Math.round(18*d):0;
        int gap=Math.round(4f*d);
        int cell=Math.round((cols>=12?14.5f:17f)*d);
        int w=labelW+cols*cell+(cols-1)*gap+Math.round(2*d);
        int h=rows*cell+(rows-1)*gap+Math.round(2*d);
        Bitmap bmp=Bitmap.createBitmap(Math.max(1,w),Math.max(1,h),Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bmp);

        int[] palette=heatPalette(c,dark);

        if(showLabels){
            Paint lp=new Paint(Paint.ANTI_ALIAS_FLAG);
            lp.setColor(dark?D_MUTED:MUTED);
            lp.setTextSize(9.5f*d);
            lp.setTextAlign(Paint.Align.LEFT);
            String[] wk={"一","三","五"};
            Paint.FontMetrics fm=lp.getFontMetrics();
            for(int r=0;r<rows;r++){
                float cy=r*(cell+gap)+cell/2f-(fm.ascent+fm.descent)/2f;
                canvas.drawText(wk[r],0,cy,lp);
            }
        }

        Paint box=new Paint(Paint.ANTI_ALIAS_FLAG);
        float radius=4.2f*d;
        int totalCells=cols*rows;
        int offset=Math.max(0,dailyCounts.length-totalCells);
        for(int col=0;col<cols;col++){
            for(int row=0;row<rows;row++){
                int idx=offset+col*rows+row;
                int count=(idx>=0&&idx<dailyCounts.length)?dailyCounts[idx]:0;
                int level=count<=0?0:(count==1?1:(count==2?2:(count<=4?3:4)));
                box.setColor(palette[level]);
                float left=labelW+col*(cell+gap);
                float top=row*(cell+gap);
                canvas.drawRoundRect(left,top,left+cell,top+cell,radius,radius,box);
            }
        }
        return bmp;
    }

    /** Solid rounded-pill Bitmap tinted with active theme accent for RemoteViews ImageView backgrounds. */
    static Bitmap accentPill(Context c,int wDp,int hDp,int radiusDp,boolean dark){
        float d=Math.max(2f,c.getResources().getDisplayMetrics().density);
        int w=Math.max(2,Math.round(wDp*d)), h=Math.max(2,Math.round(hDp*d));
        Bitmap bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bmp);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(accentColor(c,dark));
        float r=Math.min(h/2f,radiusDp*d);
        canvas.drawRoundRect(0,0,w,h,r,r,p);
        return bmp;
    }

    private WidgetArt(){}
}

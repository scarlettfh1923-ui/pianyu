package com.pianyu.notes;
import android.app.AlertDialog;
import android.graphics.drawable.InsetDrawable;
import android.view.*;
import android.widget.*;
import static com.pianyu.notes.DesignTokens.*;

/** Preserve the native buttons and their callbacks, but replace their shared layout with the same symmetric action area. */
final class DialogActions {
    static void install(AlertDialog dialog,Design d,boolean danger){
        Button negative=dialog.getButton(AlertDialog.BUTTON_NEGATIVE), positive=dialog.getButton(AlertDialog.BUTTON_POSITIVE), neutral=dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
        boolean n=visible(negative),p=visible(positive),u=visible(neutral);
        int[] order=PolishRules.actionOrder(n,p,u);if(order.length==0)return;
        ViewGroup parent=null;boolean common=true;
        for(int key:order){Button b=dialog.getButton(key);style(b,d,key,danger);if(!(b.getParent() instanceof ViewGroup)){common=false;continue;}if(parent==null)parent=(ViewGroup)b.getParent();else if(b.getParent()!=parent)common=false;}
        if(!common||!(parent instanceof LinearLayout))return;
        LinearLayout host=(LinearLayout)parent;
        for(int i=0;i<host.getChildCount();i++){View v=host.getChildAt(i);if(v!=negative&&v!=positive&&v!=neutral&&v.getClass()!=View.class&&!(v instanceof Space))return;}
        for(int key:order)host.removeView(dialog.getButton(key));
        host.removeAllViews();host.setOrientation(LinearLayout.VERTICAL);host.setGravity(Gravity.CENTER);d.pad(host,DIALOG_PAD,SM,DIALOG_PAD,MD);
        LinearLayout stack=d.col();host.addView(stack,new LinearLayout.LayoutParams(-1,-2));
        if(u&&(n||p)){stack.addView(neutral,new LinearLayout.LayoutParams(-1,-2));d.gap(stack,XS);}
        LinearLayout row=d.row();row.setGravity(Gravity.CENTER);d.add(stack,row);if(n&&p&&host.getResources().getConfiguration().fontScale>1.3f){row.setOrientation(LinearLayout.VERTICAL);row.addView(negative,new LinearLayout.LayoutParams(-1,-2));d.gap(row,XS);row.addView(positive,new LinearLayout.LayoutParams(-1,-2));return;}
        if(n){add(row,negative);if(p)d.hgap(row,MD);}
        if(p)add(row,positive);
        if(u&&!n&&!p)add(row,neutral);
    }
    private static boolean visible(Button b){return b!=null&&b.getVisibility()==View.VISIBLE;}
    private static void add(LinearLayout row,Button b){row.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
    private static void style(Button b,Design d,int key,boolean danger){
        boolean positive=key==AlertDialog.BUTTON_POSITIVE;
        int bg=positive?(danger?d.errorTint():d.tint()):d.softNeutral();
        int fg=positive?(danger?d.errorColor():d.softAccentInk()):d.second();
        b.setTextColor(fg);b.setTextSize(ACTION);b.setTypeface(d.fonts.get(positive));b.setAllCaps(false);b.setGravity(Gravity.CENTER);
        b.setMinHeight(d.dp(CONTROL));b.setMinimumHeight(d.dp(CONTROL));b.setMinWidth(0);b.setMinimumWidth(0);
        b.setSingleLine(false);b.setMaxLines(Integer.MAX_VALUE);
        int inset=d.dp((CONTROL-DIALOG_BUTTON_VISIBLE)/2f);b.setBackground(new InsetDrawable(d.ripple(bg,SMALL_RADIUS),0,inset,0,inset));
        d.pad(b,SM,SM,SM,SM);b.setStateListAnimator(null);b.setElevation(0);
    }
    private DialogActions(){}
}

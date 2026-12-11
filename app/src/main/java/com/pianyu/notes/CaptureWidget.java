package com.pianyu.notes;
import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
public final class CaptureWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){
        for(int id:ids){
            android.os.Bundle opts=m.getAppWidgetOptions(id);
            int width=opts==null?0:opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,0);
            int height=opts==null?0:opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,0);
            boolean compact=(width>0&&width<190)||(height>0&&height<52);
            RemoteViews v=new RemoteViews(c.getPackageName(),compact?R.layout.capture_widget_compact:R.layout.capture_widget);
            if(android.os.Build.VERSION.SDK_INT>=31){v.setColorStateList(R.id.quick_text,"setBackgroundTintList",android.content.res.ColorStateList.valueOf(WidgetArt.accentColor(c,WidgetArt.isDark(c))));}
            v.setOnClickPendingIntent(R.id.quick_text,open(c,id*2,"com.pianyu.notes.WRITE"));
            v.setOnClickPendingIntent(R.id.quick_voice,open(c,id*2+1,"com.pianyu.notes.VOICE"));
            m.updateAppWidget(id,v);
        }
    }
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,android.os.Bundle options){super.onAppWidgetOptionsChanged(c,m,id,options);onUpdate(c,m,new int[]{id});}
    static PendingIntent open(Context c,int code,String action){return PendingIntent.getActivity(c,code,new Intent(c,DesktopCapture.class).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
}

package com.pianyu.notes;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Full 6-widget suite: QuickCard, Actions (arc ring), Footprint (heatmap), Insight (editorial card), Revisit (shuffleable quote). */
public class DesktopWidgets extends AppWidgetProvider {
    static final String ACTION_SHUFFLE="com.pianyu.notes.WIDGET_SHUFFLE_REVISIT";

    public static final class QuickCard extends DesktopWidgets {}
    public static final class Actions extends DesktopWidgets {}
    public static final class Revisit extends DesktopWidgets {}
    public static final class SuperIcon extends DesktopWidgets {}
    public static final class Footprint extends DesktopWidgets {}
    public static final class Insight extends DesktopWidgets {}

    @Override public void onReceive(Context c,Intent intent){
        if(ACTION_SHUFFLE.equals(intent.getAction())&&this instanceof Revisit){
            int id=intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);
            if(id!=AppWidgetManager.INVALID_APPWIDGET_ID){
                SharedPreferences sp=c.getSharedPreferences("widget_revisit",0);
                sp.edit().putInt("idx_"+id,sp.getInt("idx_"+id,0)+1).apply();
                onUpdate(c,AppWidgetManager.getInstance(c),new int[]{id});
                return;
            }
        }
        super.onReceive(c,intent);
    }

    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle options){
        super.onAppWidgetOptionsChanged(c,m,id,options);
        onUpdate(c,m,new int[]{id});
    }

    static void refresh(Context c){
        AppWidgetManager m=AppWidgetManager.getInstance(c);
        for(Class<?> type:new Class<?>[]{CaptureWidget.class,QuickCard.class,Actions.class,Revisit.class,Footprint.class,Insight.class,SuperIcon.class}){
            ComponentName name=new ComponentName(c,type);
            int[] ids=m.getAppWidgetIds(name);
            if(ids.length>0)c.sendBroadcast(new Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setComponent(name).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS,ids));
        }
    }

    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){
        boolean dark=WidgetArt.isDark(c);
        for(int id:ids){
            Bundle opts=m.getAppWidgetOptions(id);
            int width=opts==null?0:opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,0);
            if(this instanceof QuickCard){
                RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_quick_card);
                v.setOnClickPendingIntent(R.id.quick_card_write,CaptureWidget.open(c,id*4+1000,"com.pianyu.notes.WRITE"));
                v.setOnClickPendingIntent(R.id.quick_card_voice,CaptureWidget.open(c,id*4+1001,"com.pianyu.notes.VOICE"));
                m.updateAppWidget(id,v);
                continue;
            }
            if(this instanceof Actions){
                updateActions(c,m,id,dark);
                continue;
            }
            if(this instanceof SuperIcon){updateSuperIcon(c,m,id);continue;}
            if(this instanceof Footprint){
                updateFootprint(c,m,id,width,dark);
                continue;
            }
            if(this instanceof Insight){
                updateInsight(c,m,id);
                continue;
            }
            updateRevisit(c,m,id);
        }
    }

    private void updateActions(Context c,AppWidgetManager m,int id,boolean dark){
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_actions);
        int done=0,total=0;
        List<String> pending=new ArrayList<>();
        try{
            Store store=VoiceJobs.get(c).store;
            List<Store.Task> tasks=store.tasks();
            total=tasks.size();
            for(Store.Task t:tasks){
                if(t.done)done++;
                else if(pending.size()<2)pending.add(t.text);
            }
        }catch(Exception ignored){}
        v.setImageViewBitmap(R.id.widget_ring,WidgetArt.actionRing(c,done,total,dark));
        v.setTextViewText(R.id.widget_sub,total==0?"暂无待办":(done==total?"全部已完成":"今日行动"));
        v.setTextViewText(R.id.widget_task_1,pending.size()>0?"☐  "+pending.get(0):(total==0?"在回顾页添加第一条行动":"✓  所有行动已完成"));
        if(pending.size()>1){
            v.setViewVisibility(R.id.widget_task_2,View.VISIBLE);
            v.setTextViewText(R.id.widget_task_2,"☐  "+pending.get(1));
        }else{
            v.setViewVisibility(R.id.widget_task_2,View.GONE);
        }
        Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("actions",true);
        v.setOnClickPendingIntent(R.id.widget_root,PendingIntent.getActivity(c,id+2000,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id,v);
    }

    private void updateSuperIcon(Context c,AppWidgetManager m,int id){
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_super_icon);
        Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        v.setOnClickPendingIntent(R.id.super_icon_root,PendingIntent.getActivity(c,9200+id,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id,v);
    }
    private void updateFootprint(Context c,AppWidgetManager m,int id,int width,boolean dark){
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_footprint);
        int cols=width>=250?14:(width>=175?10:6);
        int daysCount=cols*3;
        int[] daily=new int[daysCount];
        long total90=0;
        int streak=0;
        try{
            Store store=VoiceJobs.get(c).store;
            long now=System.currentTimeMillis();
            java.util.Set<Long> excluded=WeReadSync.excludedReviewNoteIds(c);
            ZoneId z=ZoneId.systemDefault();
            LocalDate today=LocalDate.now(z);
            LocalDate startDate=today.minusDays(daysCount-1L);
            long from=startDate.atStartOfDay(z).toInstant().toEpochMilli();
            long to=today.plusDays(1).atStartOfDay(z).toInstant().toEpochMilli();
            List<Store.Note> notes=store.between(Math.min(from,now-90L*86400000L),to,5000);
            long cut90=now-90L*86400000L;
            for(Store.Note n:notes){
                if(!excluded.isEmpty()&&excluded.contains(n.id))continue;
                if(n.created>=cut90)total90++;
                if(n.created>=from){
                    LocalDate nd=Instant.ofEpochMilli(n.created).atZone(z).toLocalDate();
                    int idx=(int)java.time.temporal.ChronoUnit.DAYS.between(startDate,nd);
                    if(idx>=0&&idx<daysCount)daily[idx]++;
                }
            }
            for(int i=daysCount-1;i>=0;i--){
                if(daily[i]>0)streak++;
                else if(i<daysCount-1)break;
            }
        }catch(Exception ignored){}
        v.setTextViewText(R.id.widget_body,total90+" 则");
        v.setTextViewText(R.id.widget_sub,"连续 "+streak+" 天");if(android.os.Build.VERSION.SDK_INT>=31){v.setColorStateList(R.id.widget_sub,"setBackgroundTintList",android.content.res.ColorStateList.valueOf(WidgetArt.accentColor(c,dark)));}
        v.setImageViewBitmap(R.id.widget_heatmap,WidgetArt.heatmap(c,daily,cols,dark));
        Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("revisit",true);
        v.setOnClickPendingIntent(R.id.widget_root,PendingIntent.getActivity(c,id+3000,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id,v);
    }

    private void updateInsight(Context c,AppWidgetManager m,int id){
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_insight);
        Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("review",true);
        String badge="最新洞察",date="",title="尚未生成洞察",body="在片羽洞察页选一条笔记、一个念头或一段时光，慢慢聊开。";
        try{
            Store store=VoiceJobs.get(c).store;
            List<Store.Insight> reports=store.insights(1);
            if(!reports.isEmpty()){
                Store.Insight last=reports.get(0);
                InsightPresentation.Presentation p=InsightPresentation.parse(last.text);
                badge=InsightPresentation.modeLabel(last.period,p.automatic());
                date=Instant.ofEpochMilli(last.created).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("M月d日"));
                title=Core.blank(p.title())?"思想洞察":p.title();
                body=Core.blank(p.summary())?"点击阅读全文":p.summary();
                open.putExtra("review_id",last.id);
            }
        }catch(Exception e){title="片羽";body="暂时无法读取";}
        v.setTextViewText(R.id.widget_badge,badge);
        v.setTextViewText(R.id.widget_sub,date);
        v.setTextViewText(R.id.widget_title,title);
        v.setTextViewText(R.id.widget_body,body);
        v.setOnClickPendingIntent(R.id.widget_root,PendingIntent.getActivity(c,id+4000,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id,v);
    }

    private void updateRevisit(Context c,AppWidgetManager m,int id){
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_revisit);
        Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("revisit",true);
        String pill="时光片羽",body="写下几则笔记后，这里会陪你重温过去的片刻。",date="";
        try{
            Store store=VoiceJobs.get(c).store;
            List<Store.Note> all=store.notes(0,"",false,false,300);
            List<Store.Note> pool=new ArrayList<>();
            for(Store.Note n:all){
                String clean=PlainNoteTypography.display(NoteImages.stripImageLines(n.body));
                if(StabilityRules.meaningful(clean))pool.add(n);
            }
            if(!pool.isEmpty()){
                ZoneId z=ZoneId.systemDefault();
                LocalDate today=LocalDate.now(z);
                List<Store.Note> anniversary=new ArrayList<>();
                for(Store.Note n:pool){
                    LocalDate d=Instant.ofEpochMilli(n.created).atZone(z).toLocalDate();
                    if(d.equals(today.minusYears(1))||d.equals(today.minusMonths(1))||d.equals(today.minusWeeks(1)))anniversary.add(n);
                }
                int offset=c.getSharedPreferences("widget_revisit",0).getInt("idx_"+id,0);
                List<Store.Note> source=(offset==0&&!anniversary.isEmpty())?anniversary:pool;
                Store.Note chosen=source.get(Math.floorMod(offset,source.size()));
                LocalDate cd=Instant.ofEpochMilli(chosen.created).atZone(z).toLocalDate();
                if(cd.equals(today.minusYears(1)))pill="时光片羽 · 去年今日";
                else if(cd.equals(today.minusMonths(1)))pill="时光片羽 · 上月今日";
                else pill="时光片羽 · 偶遇旧记";
                body=PlainNoteTypography.display(NoteImages.stripImageLines(chosen.body)).replace('\n',' ');
                date=cd.format(DateTimeFormatter.ofPattern("yyyy.MM.dd"));
                open.putExtra("revisit_note_id",chosen.id);
            }
        }catch(Exception e){body="暂时无法读取";}
        v.setTextViewText(R.id.widget_title,pill);
        v.setTextViewText(R.id.widget_body,body);
        v.setTextViewText(R.id.widget_sub,date);
        v.setOnClickPendingIntent(R.id.widget_root,PendingIntent.getActivity(c,id+5000,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        Intent shuffle=new Intent(c,Revisit.class).setAction(ACTION_SHUFFLE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);
        v.setOnClickPendingIntent(R.id.widget_refresh,PendingIntent.getBroadcast(c,id+6000,shuffle,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id,v);
    }
}

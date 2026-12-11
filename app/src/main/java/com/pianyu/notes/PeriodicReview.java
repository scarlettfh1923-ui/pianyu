package com.pianyu.notes;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

/** Best-effort background reviews. Off by default; enabling explicitly authorizes uploads. */
public final class PeriodicReview extends JobService {
    static final int JOB=1102; static final String PREF="periodic_review"; private volatile JobRun current;
    // A failed registration must never leave an enabled-looking switch or crash the Activity.
    static synchronized boolean configure(Context c,boolean enabled){
        SharedPreferences prefs=c.getSharedPreferences(PREF,MODE_PRIVATE);
        if(!enabled){setConsent(prefs,false);return cancel(c,JOB);}
        if(!schedule(c,JOB)){setConsent(prefs,false);cancel(c,JOB);return false;}
        setConsent(prefs,true);return true;
    }
    private static void setConsent(SharedPreferences prefs,boolean enabled){
        if(prefs.getBoolean("enabled",false)!=enabled||!prefs.contains("consent_version"))
            prefs.edit().putBoolean("enabled",enabled).putString("consent_version",UUID.randomUUID().toString()).apply();
    }
    static boolean enabled(Context c){return c.getSharedPreferences(PREF,MODE_PRIVATE).getBoolean("enabled",false);}
    static String consentVersion(Context c){return c.getSharedPreferences(PREF,MODE_PRIVATE).getString("consent_version","");}
    static boolean authorized(Context c,String consent){Map<String,?> state=c.getSharedPreferences(PREF,MODE_PRIVATE).getAll();Object version=state.get("consent_version");return Boolean.TRUE.equals(state.get("enabled"))&&consent.equals(version==null?"":version);}
    static boolean schedule(Context c,int id){
        try{JobScheduler scheduler=c.getSystemService(JobScheduler.class);if(scheduler==null)return false;
            JobInfo job=new JobInfo.Builder(id,new ComponentName(c,PeriodicReview.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(12*60*60*1000L).setPersisted(true).build();
            return scheduler.schedule(job)==JobScheduler.RESULT_SUCCESS;
        }catch(RuntimeException e){log("schedule",e);return false;}
    }
    static boolean cancel(Context c,int id){try{JobScheduler scheduler=c.getSystemService(JobScheduler.class);if(scheduler==null)return false;scheduler.cancel(id);return true;}catch(RuntimeException e){log("cancel",e);return false;}}
    // Recover a previous enabled-but-unscheduled preference (e.g. after the v2.8 crash).
    static synchronized boolean ensureScheduled(Context c){
        if(!enabled(c))return true;
        try{JobScheduler scheduler=c.getSystemService(JobScheduler.class);if(scheduler!=null&&scheduler.getPendingJob(JOB)!=null){setConsent(c.getSharedPreferences(PREF,MODE_PRIVATE),true);return true;}}
        catch(RuntimeException e){log("check",e);}
        return configure(c,true);
    }
    private static void log(String action,Exception e){android.util.Log.w("PianyuReview",action+": "+e.getClass().getSimpleName());}
    @Override public boolean onStartJob(JobParameters params){if(params.getJobId()!=JOB)return false;JobRun old=current;if(old!=null)old.cancel();JobRun run=new JobRun(params);current=run;run.executor.execute(()->{try{perform(run);}catch(Exception e){log("run",e);}finally{run.executor.shutdown();new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{if(current==run&&!run.stopped()){current=null;jobFinished(params,false);}});}});return true;}
    @Override public boolean onStopJob(JobParameters params){if(params.getJobId()!=JOB)return false;JobRun run=current;if(run!=null){current=null;run.cancel();}return false;}
    @Override public void onDestroy(){JobRun run=current;current=null;if(run!=null)run.cancel();super.onDestroy();}
    private void perform(JobRun run)throws Exception{
        String consent=consentVersion(this);if(run.stopped()||!authorized(this,consent))return;
        KeyVault vault=new KeyVault(this);if(!vault.configured())return;
        LocalDate today=LocalDate.now();LocalDate week=today.minusDays(today.getDayOfWeek().getValue()-1),month=today.withDayOfMonth(1);
        SharedPreferences prefs=getSharedPreferences(PREF,MODE_PRIVATE);
        try(Store store=new Store(this)){
            String credential=vault.credentialVersion();DeepSeek api=new DeepSeek(vault.get(),vault.model());if(!valid(run,vault,credential,consent))return;
            // One failed weekly request should not starve the independent monthly summary.
            try{generate(run,vault,credential,consent,store,api,prefs,0,week.minusWeeks(1),week);}catch(Exception e){log("weekly",e);}
            if(valid(run,vault,credential,consent))try{generate(run,vault,credential,consent,store,api,prefs,1,month.minusMonths(1),month);}catch(Exception e){log("monthly",e);}
        }
    }
    private boolean valid(JobRun run,KeyVault vault,String credential,String consent){return !run.stopped()&&authorized(this,consent)&&credential.equals(vault.credentialVersion());}
    private void generate(JobRun run,KeyVault vault,String credential,String consent,Store store,DeepSeek api,android.content.SharedPreferences prefs,int period,LocalDate start,LocalDate end)throws Exception{if(!valid(run,vault,credential,consent))return;String marker="done_"+period;if(end.toString().equals(prefs.getString(marker,"")))return;String attempt="attempt_"+period;if(LocalDate.now().toString().equals(prefs.getString(attempt,"")))return;ZoneId z=ZoneId.systemDefault();long from=start.atStartOfDay(z).toInstant().toEpochMilli(), to=end.atStartOfDay(z).toInstant().toEpochMilli();List<Store.Note> notes=store.between(from,to,2147483647);List<Store.Note> selected=new ArrayList<>();long chars=0;for(Store.Note n:notes){if(n.created>=to||!StabilityRules.meaningful(n.body))continue;selected.add(n);chars+=Core.count(n.body);}int count=selected.size();if(count==0){if(!valid(run,vault,credential,consent))return;prefs.edit().putString(marker,end.toString()).apply();return;}List<String> plan;try{plan=Memory.plan(selected);}catch(IllegalArgumentException e){if(!valid(run,vault,credential,consent))return;prefs.edit().putString(attempt,LocalDate.now().toString()).apply();notifyReady(period,"周期回顾暂未生成","笔记超过分析容量，请手动选择较短周期。");return;}int budget=MemoryPlan.estimatedCalls(plan.size());if(!valid(run,vault,credential,consent))return;if(budget>12){notifyReady(period,"周期回顾需要手动生成","超过后台 12 次请求预算，请在洞察页手动确认。");prefs.edit().putString(marker,end.toString()).apply();return;}prefs.edit().putString(attempt,LocalDate.now().toString()).apply();String prompt=DeepSeek.INSIGHT+InsightPresentation.FORMAT+(period==0?" 额外列出明确的未完成行动建议，不编造日期；这些只是建议。":" 这是完整自然月的月度总结，重点梳理关注主题及变化。");String response=Memory.analyze(store,api,plan,api.model(),prompt,(calls,hits)->{if(!valid(run,vault,credential,consent))throw new IllegalStateException("自动回顾已停止");},budget);if(!valid(run,vault,credential,consent))return;Set<Long> allowed=new HashSet<>();for(Store.Note n:selected)allowed.add(n.id);long reportId=store.insight(period,"周期回顾 · "+start+" 至 "+end.minusDays(1)+"\n"+count+" 则笔记 · "+chars+" 字\n\n"+InsightPresentation.verified(response,allowed));prefs.edit().putString(marker,end.toString()).apply();notifyReady(period,period==0?"每周回顾已生成":"月度总结已生成","在片羽的思想洞察中阅读。 ",reportId);}
    private void notifyReady(int period,String title,String message){notifyReady(period,title,message,-1);}
    private void notifyReady(int period,String title,String message,long reportId){try{if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;NotificationManager n=getSystemService(NotificationManager.class);if(n==null||!n.areNotificationsEnabled())return;n.createNotificationChannel(new NotificationChannel("review","周期回顾",NotificationManager.IMPORTANCE_DEFAULT));PendingIntent pi=PendingIntent.getActivity(this,20+period,new Intent(this,MainActivity.class).putExtra("review",true).putExtra("review_period",period).putExtra("review_id",reportId),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);Notification notice=new Notification.Builder(this,"review").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(message).setContentIntent(pi).setAutoCancel(true).build();n.notify("periodic-review",period,notice);}catch(RuntimeException e){log("notification",e);}}
}

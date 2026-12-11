package com.pianyu.notes;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Best-effort outbound-only sync, coalesced after local changes and retried on connectivity. */
public final class NotionAutoSync extends JobService {
    private static final int JOB_ID=0x504e31;
    private volatile JobRun active;

    static boolean changed(Context context){
        try{
            Context app=context.getApplicationContext();
            NotionCredentials nc=new NotionCredentials(app);
            if(!nc.configured()||!nc.autoSync())return false;
            JobScheduler scheduler=app.getSystemService(JobScheduler.class);
            if(scheduler==null)return false;
            JobInfo.Builder b=new JobInfo.Builder(JOB_ID,new ComponentName(app,NotionAutoSync.class))
                .setMinimumLatency(3000)
                .setBackoffCriteria(30000,JobInfo.BACKOFF_POLICY_EXPONENTIAL);
            if(nc.autoSyncWifiOnly()&&android.os.Build.VERSION.SDK_INT>=28){
                b.setRequiredNetwork(new android.net.NetworkRequest.Builder()
                        .addTransportType(android.net.NetworkCapabilities.TRANSPORT_WIFI)
                        .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET).build());
            }else b.setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY);
            return scheduler.schedule(b.build())==JobScheduler.RESULT_SUCCESS;
        }catch(RuntimeException unavailable){
            // A scheduler failure must never turn a committed save into an apparent write error.
            return false;
        }
    }
    static void cancel(Context context){
        try{
            JobScheduler scheduler=context.getSystemService(JobScheduler.class);
            if(scheduler!=null)scheduler.cancel(JOB_ID);
        }catch(RuntimeException ignored){ /* each outgoing request also checks consent */ }
    }
    @Override public boolean onStartJob(JobParameters params){
        NotionCredentials nc=new NotionCredentials(this);
        if(!nc.configured()||!nc.autoSync())return false;
        String version=nc.revision();
        JobRun run=new JobRun(params);
        if(active!=null)active.cancel();
        active=run;
        run.executor.execute(()->{
            boolean retry=false;
            try{
                Store store=VoiceJobs.get(getApplicationContext()).store;
                NotionSync sync=new NotionSync(getApplicationContext(),store,new Knowledge(store));
                int result=sync.trySync(message->{},()->run.stopped()||!nc.configured()
                        ||!nc.autoSync()||!nc.revision().equals(version));
                retry=result<0;
            }catch(Exception failure){retry=true;}
            finally{
                run.executor.shutdown();
                boolean reschedule=retry&&nc.autoSync()&&version.equals(nc.revision());
                new android.os.Handler(getMainLooper()).post(()->{
                    if(active==run&&!run.stopped()){active=null;jobFinished(params,reschedule);}
                });
            }
        });
        return true;
    }
    @Override public boolean onStopJob(JobParameters params){
        JobRun run=active;
        if(run!=null&&run.params.getJobId()==params.getJobId()){run.cancel();active=null;}
        return new NotionCredentials(this).autoSync();
    }
    @Override public void onDestroy(){if(active!=null)active.cancel();active=null;super.onDestroy();}
}

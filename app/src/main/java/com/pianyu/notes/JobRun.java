package com.pianyu.notes;
import android.app.job.JobParameters;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
/** A cancelled run can never be revived by starting another scheduled job. */
final class JobRun {
    final JobParameters params;
    final ExecutorService executor=Executors.newSingleThreadExecutor();
    private volatile boolean cancelled;
    JobRun(JobParameters p){params=p;}
    boolean stopped(){return cancelled||Thread.currentThread().isInterrupted();}
    void cancel(){cancelled=true;executor.shutdownNow();}
}

package com.example.sudoku;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class DailyUpdateService extends JobService {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Future<?> running;
    static void schedule(Context context) {
        try {
            JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (scheduler == null) return;
            for (JobInfo pending : scheduler.getAllPendingJobs()) if (pending.getId() == 1902) return;
            JobInfo job = new JobInfo.Builder(1902, new ComponentName(context, DailyUpdateService.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(24 * 60 * 60 * 1000L).setPersisted(true).build();
            scheduler.schedule(job);
        } catch (RuntimeException e) {
            android.util.Log.w("NeriInformation", "No se pudo programar la actualización diaria", e);
        }
    }
    @Override public boolean onStartJob(JobParameters params) {
        running = worker.submit(() -> {
            int failed = new InformationRepository(getApplicationContext()).refresh(false);
            if (!Thread.currentThread().isInterrupted()) jobFinished(params, failed > 0);
        });
        return true;
    }
    @Override public boolean onStopJob(JobParameters params) {
        if (running != null) running.cancel(true);
        return true;
    }
    @Override public void onDestroy() { worker.shutdownNow(); super.onDestroy(); }
}

package com.storm.atvupdater;

import android.app.job.JobParameters;
import android.app.job.JobService;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Background JobService that runs TimeRegionSync whenever network becomes available
 * or on periodic schedule.
 */
public class TimeSyncJobService extends JobService {
    private static final class WorkerState {
        final AtomicBoolean stopped = new AtomicBoolean(false);
        volatile Thread thread;
    }

    private final ConcurrentHashMap<Integer, WorkerState> workers = new ConcurrentHashMap<>();

    @Override
    public boolean onStartJob(final JobParameters params) {
        final int jobId = params.getJobId();
        final WorkerState state = new WorkerState();
        Thread t = new Thread(() -> {
            boolean ok = false;
            try {
                boolean force = jobId == TimeRegionSync.JOB_ID_TIME_PERIODIC;
                ok = TimeRegionSync.syncNow(getApplicationContext(), force);
                // Ensure periodic schedule exists without cancelling the currently executing oneshot job.
                if (ok && jobId != TimeRegionSync.JOB_ID_TIME_ONESHOT) {
                    TimeRegionSync.scheduleJobs(getApplicationContext(), false);
                } else if (ok) {
                    TimeRegionSync.ensurePeriodicJob(getApplicationContext());
                }
            } finally {
                workers.remove(jobId, state);
                if (!state.stopped.get()) {
                    boolean reschedule = !ok
                            && jobId == TimeRegionSync.JOB_ID_TIME_ONESHOT
                            && TimeRegionSync.consumeOneshotRetry();
                    jobFinished(params, reschedule);
                }
            }
        }, "StormTimeJob");
        t.setDaemon(true);
        state.thread = t;
        WorkerState prev = workers.put(jobId, state);
        if (prev != null) {
            prev.stopped.set(true);
            Thread prevThread = prev.thread;
            if (prevThread != null) prevThread.interrupt();
        }
        t.start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        int jobId = params != null ? params.getJobId() : -1;
        WorkerState state = workers.remove(jobId);
        if (state != null) {
            state.stopped.set(true);
            Thread t = state.thread;
            if (t != null) t.interrupt();
        }
        return state != null && jobId == TimeRegionSync.JOB_ID_TIME_ONESHOT;
    }
}

package com.ironassistant.session;

import java.util.UUID;

/** Persisted remaining time. No wall-clock deadline can consume time while logged out. */
public final class SessionTimerState
{
    public String entryId;
    public String runId;
    public String revision;
    public long durationMillis;
    public long remainingMillis;
    public boolean running;
    public boolean alerted;
    public String pauseReason = "";

    public static SessionTimerState start(SessionPlan.Entry entry)
    {
        SessionTimerState state = new SessionTimerState();
        state.entryId = entry.id;
        state.runId = UUID.randomUUID().toString();
        state.revision = UUID.randomUUID().toString();
        state.durationMillis = entry.minutes * 60_000L;
        state.remainingMillis = state.durationMillis;
        state.running = true;
        return state;
    }

    public SessionTimerState copy()
    {
        SessionTimerState copy = new SessionTimerState();
        copy.entryId = entryId;
        copy.runId = runId;
        copy.revision = revision;
        copy.durationMillis = durationMillis;
        copy.remainingMillis = remainingMillis;
        copy.running = running;
        copy.alerted = alerted;
        copy.pauseReason = pauseReason;
        return copy;
    }

    public SessionTimerState after(long elapsedMillis)
    {
        SessionTimerState result = copy();
        if (running && durationMillis > 0)
            result.remainingMillis = Math.max(0, remainingMillis - Math.max(0, elapsedMillis));
        return result;
    }
}

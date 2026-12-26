package com.ironassistant.session;

import java.util.Locale;
import java.util.function.LongSupplier;

/** Immutable snapshot shared by Swing and the overlay. Reading it never writes configuration. */
public final class SessionTimerView
{
    public enum Action { START, PAUSE, RESUME, ADD_FIVE, STOP, FINISH }
    public enum Phase { IDLE, RUNNING, PAUSED, UNTIMED, TIME_UP }
    public static final SessionTimerView EMPTY = new SessionTimerView(null, null, null, null, System::nanoTime);

    public final String profile;
    public final String entryId;
    public final String title;
    public final String note;
    public final String nextTitle;
    public final String runId;
    public final int plannedMinutes;
    public final long durationMillis;
    public final String pauseReason;
    private final long remainingMillis;
    private final boolean running;
    private final long capturedAtNanos;
    private final LongSupplier nanoTime;

    SessionTimerView(String profile, SessionPlan.Entry entry, SessionPlan.Entry next,
                     SessionTimerState timer, LongSupplier nanoTime)
    {
        this.profile = profile;
        this.entryId = entry == null ? null : entry.id;
        this.title = entry == null ? "" : entry.title;
        this.note = entry == null ? "" : entry.note;
        this.nextTitle = next == null ? "" : next.title;
        this.plannedMinutes = entry == null ? 0 : entry.minutes;
        this.runId = timer == null ? null : timer.runId;
        this.durationMillis = timer == null ? plannedMinutes * 60_000L : timer.durationMillis;
        this.remainingMillis = timer == null ? durationMillis : timer.remainingMillis;
        this.running = timer != null && timer.running;
        this.pauseReason = timer == null ? "" : timer.pauseReason;
        this.nanoTime = nanoTime;
        this.capturedAtNanos = nanoTime.getAsLong();
    }

    public boolean hasTask() { return entryId != null; }
    public boolean isStarted() { return runId != null; }
    public boolean isRunning() { return running && phase() != Phase.TIME_UP; }

    public long remainingMillis()
    {
        long elapsed = running && durationMillis > 0 ? Math.max(0, (nanoTime.getAsLong() - capturedAtNanos) / 1_000_000L) : 0;
        return Math.max(0, remainingMillis - elapsed);
    }

    public Phase phase()
    {
        if (!isStarted()) return Phase.IDLE;
        if (durationMillis > 0 && remainingMillis() == 0) return Phase.TIME_UP;
        if (!running) return Phase.PAUSED;
        return durationMillis == 0 ? Phase.UNTIMED : Phase.RUNNING;
    }

    public String label()
    {
        if (!hasTask()) return "No session task";
        switch (phase())
        {
            case TIME_UP: return "Time reached · 00:00";
            case PAUSED: return durationMillis == 0 ? "Paused · untimed" : "Paused · " + timeText();
            case UNTIMED: return "Untimed · Finish when ready";
            case RUNNING: return timeText() + " remaining";
            default: return plannedMinutes > 0 ? plannedMinutes + " min · ready to start" : "Untimed · ready to start";
        }
    }

    public String timeText()
    {
        long seconds = (remainingMillis() + 999L) / 1000L;
        return seconds >= 3600L
            ? String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
            : String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }
}

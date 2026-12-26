package com.ironassistant.session;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.ironassistant.tasks.TaskMethod;
import com.ironassistant.tasks.TaskRecommendation;
import java.time.Instant;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;

/** Explicit profile keys keep delayed UI actions attached to the account that opened them. */
@Singleton
public final class SessionPlanService
{
    public static final int MAX_ENTRIES = 8;
    public static final int MAX_NOTE_LENGTH = 240;
    private static final String GROUP = "ironassistant";
    private static final String KEY = "sessionPlanV1";
    private final ConfigManager config;
    private final Gson gson;
    private final LongSupplier nanoTime;
    private static final long CHECKPOINT_NANOS = 15_000_000_000L;
    private static final long MAX_TIMER_MILLIS = 24 * 60 * 60_000L;
    private String runtimeProfile;
    private SessionTimerState runtimeTimer;
    private String storedTimerJson;
    private long runtimeAtNanos;
    private long checkpointAtNanos;
    private boolean resumeAfterReconnect;

    @Inject
    public SessionPlanService(ConfigManager config, Gson gson)
    {
        this(config, gson, System::nanoTime);
    }

    public SessionPlanService(ConfigManager config, Gson gson, LongSupplier nanoTime)
    {
        this.config = config;
        this.gson = gson;
        this.nanoTime = nanoTime;
    }

    public synchronized SessionPlan load(String profile)
    {
        SessionPlan plan = read(profile);
        if (Objects.equals(profile, runtimeProfile) && matchesRuntime(plan.timer))
            plan.timer = currentTimer();
        else if (plan.timer != null && plan.timer.running)
        {
            // A timer loaded from disk has no live monotonic anchor. Never count offline time.
            plan.timer.running = false;
            plan.timer.pauseReason = "Resume when ready";
        }
        return plan;
    }

    private SessionPlan read(String profile)
    {
        if (profile == null) return new SessionPlan();
        String saved = config.getConfiguration(GROUP, profile, KEY);
        if (saved == null || saved.isEmpty()) return new SessionPlan();
        JsonObject data = gson.fromJson(saved, JsonObject.class);
        if (data == null || !data.has("version") || !data.has("entries"))
            throw new IllegalStateException("Session plan could not be read. Saved data was kept.");
        SessionPlan plan = gson.fromJson(data, SessionPlan.class);
        // Fail closed: a damaged or newer plan must never become an empty replacement.
        if (plan == null || plan.version != 1 || plan.entries == null || plan.entries.size() > MAX_ENTRIES)
            throw new IllegalStateException("Session plan could not be read. Saved data was kept.");
        Set<String> ids = new HashSet<>();
        for (SessionPlan.Entry entry : plan.entries)
        {
            validate(entry);
            if (!ids.add(entry.id)) throw new IllegalStateException("Duplicate saved session step.");
        }
        if (plan.lastRemoved != null) validate(plan.lastRemoved);
        validateTiming(plan);
        return plan;
    }

    /** Bind a character, resuming only a brief same-client hop/reconnect. */
    public synchronized void connect(String profile)
    {
        requireProfile(profile);
        if (profile.equals(runtimeProfile))
        {
            if (resumeAfterReconnect)
            {
                SessionPlan plan = read(profile);
                if (matchesRuntime(plan.timer) && plan.timer != null)
                {
                    plan.timer.running = plan.timer.durationMillis == 0 || plan.timer.remainingMillis > 0;
                    plan.timer.pauseReason = "";
                    save(profile, plan);
                }
                resumeAfterReconnect = false;
            }
            return;
        }
        disconnect();
        SessionPlan plan = read(profile);
        if (plan.timer != null && plan.timer.running)
        {
            plan.timer.running = false;
            plan.timer.pauseReason = "Paused after login";
            save(profile, plan);
        }
        else attach(profile, plan.timer);
    }

    /** Persist to the original profile even if RuneLite has already selected another character. */
    public synchronized void disconnect()
    {
        try
        {
            if (runtimeProfile != null && runtimeTimer != null)
            {
                SessionPlan plan = read(runtimeProfile);
                if (matchesRuntime(plan.timer))
                {
                    plan.timer = currentTimer();
                    plan.timer.running = false;
                    plan.timer.pauseReason = "Paused after logout";
                    saveInternal(runtimeProfile, plan, false);
                }
            }
        }
        finally
        {
            runtimeProfile = null;
            runtimeTimer = null;
            storedTimerJson = null;
            resumeAfterReconnect = false;
        }
    }

    public synchronized void suspendForConnection()
    {
        if (runtimeProfile == null || runtimeTimer == null || !runtimeTimer.running) return;
        SessionPlan plan = read(runtimeProfile);
        if (!matchesRuntime(plan.timer)) return;
        plan.timer = currentTimer();
        resumeAfterReconnect = plan.timer.durationMillis == 0 || plan.timer.remainingMillis > 0;
        plan.timer.running = false;
        plan.timer.pauseReason = "Reconnecting";
        saveInternal(runtimeProfile, plan, false);
    }

    /** Returns a title only for a newly reached budget. Checkpointing is independent of UI visibility. */
    public synchronized String tick(String profile)
    {
        requireProfile(profile);
        if (!profile.equals(runtimeProfile)) connect(profile);
        SessionPlan stored = read(profile);
        if (!matchesRuntime(stored.timer))
        {
            // An external config update must not silently start another client’s countdown.
            resumeAfterReconnect = false;
            if (stored.timer != null && stored.timer.running)
            {
                stored.timer.running = false;
                stored.timer.pauseReason = "Resume when ready";
                save(profile, stored);
            }
            else attach(profile, stored.timer);
        }
        SessionPlan plan = load(profile);
        if (plan.timer == null) return null;
        if (plan.timer.durationMillis > 0 && plan.timer.remainingMillis == 0 && !plan.timer.alerted)
        {
            plan.timer.alerted = true;
            plan.timer.running = false;
            plan.timer.pauseReason = "";
            save(profile, plan);
            return plan.entries.get(0).title;
        }
        if (plan.timer.running && nanoTime.getAsLong() - checkpointAtNanos >= CHECKPOINT_NANOS)
            save(profile, plan);
        return null;
    }

    public synchronized SessionTimerView timerView(String profile)
    {
        SessionPlan plan = load(profile);
        if (plan.entries.isEmpty()) return SessionTimerView.EMPTY;
        return new SessionTimerView(profile, plan.entries.get(0), plan.entries.size() > 1 ? plan.entries.get(1) : null,
            plan.timer, nanoTime);
    }

    public synchronized void timerAction(String profile, String id, String runId, SessionTimerView.Action action)
    {
        requireProfile(profile);
        SessionPlan plan = load(profile);
        if (plan.entries.isEmpty() || !plan.entries.get(0).id.equals(id)
            || !Objects.equals(runId, plan.timer == null ? null : plan.timer.runId))
            throw new IllegalStateException("The current task changed. Use its updated controls.");
        resumeAfterReconnect = false;
        if (action == SessionTimerView.Action.FINISH) { finish(profile, id); return; }
        if (action == SessionTimerView.Action.START)
        {
            if (plan.timer != null) throw new IllegalStateException("This task is already started.");
            plan.timer = SessionTimerState.start(plan.entries.get(0));
        }
        else
        {
            if (plan.timer == null) throw new IllegalStateException("Start the current task first.");
            switch (action)
            {
                case PAUSE:
                    plan.timer.running = false;
                    plan.timer.pauseReason = "Paused";
                    break;
                case RESUME:
                    if (plan.timer.durationMillis > 0 && plan.timer.remainingMillis == 0)
                        throw new IllegalArgumentException("Time reached. Add 5 minutes or finish this step.");
                    plan.timer.running = true;
                    plan.timer.pauseReason = "";
                    break;
                case ADD_FIVE:
                    if (plan.timer.durationMillis == 0) throw new IllegalArgumentException("Set a time budget on this untimed task first.");
                    if (plan.timer.durationMillis + 300_000L > MAX_TIMER_MILLIS)
                        throw new IllegalArgumentException("This timer has reached its 24-hour limit.");
                    boolean expired = plan.timer.remainingMillis == 0;
                    plan.timer.durationMillis += 300_000L;
                    plan.timer.remainingMillis += 300_000L;
                    plan.timer.alerted = false;
                    if (expired) { plan.timer.running = true; plan.timer.pauseReason = ""; }
                    break;
                case STOP:
                    plan.timer = null;
                    break;
                default: throw new IllegalArgumentException("Choose a session timer action.");
            }
        }
        save(profile, plan);
    }

    public synchronized void add(String profile, TaskRecommendation task, TaskMethod method)
    {
        add(profile, task, method, null);
    }

    public synchronized void add(String profile, TaskRecommendation task, TaskMethod method, String loadoutId)
    {
        requireProfile(profile);
        if (loadoutId != null && (task == null || task.getCombatLoadouts().stream().noneMatch(l -> loadoutId.equals(l.getId()))))
            throw new IllegalArgumentException("Choose a current combat loadout.");
        if (task == null || task.getId() == null) throw new IllegalArgumentException("Choose a current task.");
        if (method != null && task.getMethods().stream().noneMatch(m -> m.getId().equals(method.getId())))
            throw new IllegalArgumentException("Choose a current method.");
        SessionPlan plan = load(profile);
        SessionPlan.Entry entry = plan.find(task.getId());
        if (entry == null)
        {
            requireSpace(plan);
            entry = new SessionPlan.Entry();
            entry.id = task.getId();
            entry.taskId = task.getId();
            entry.queuedCurrent = task.getCurrent();
            entry.queuedTarget = task.getTarget();
            entry.addedAtUtc = Instant.now().toString();
            plan.entries.add(entry);
        }
        entry.combatLoadoutId = loadoutId;
        entry.title = task.getTitle();
        entry.methodId = method == null ? null : method.getId();
        entry.methodTitle = method == null ? null : method.getTitle();
        save(profile, plan);
    }

    public synchronized void addCustom(String profile, String title)
    {
        requireProfile(profile);
        title = title == null ? "" : title.trim();
        if (title.isEmpty() || title.length() > 80) throw new IllegalArgumentException("Use a goal name of 1–80 characters.");
        SessionPlan plan = load(profile);
        requireSpace(plan);
        SessionPlan.Entry entry = new SessionPlan.Entry();
        entry.id = "session:" + UUID.randomUUID();
        entry.title = title;
        entry.addedAtUtc = Instant.now().toString();
        plan.entries.add(entry);
        save(profile, plan);
    }

    public synchronized void edit(String profile, String id, String note, int minutes)
    {
        requireProfile(profile);
        note = note == null ? "" : note.trim();
        if (note.length() > MAX_NOTE_LENGTH) throw new IllegalArgumentException("Keep the next step to 240 characters.");
        if (minutes < 0 || minutes > 480) throw new IllegalArgumentException("Use 0–480 minutes; 0 leaves time open.");
        SessionPlan plan = load(profile);
        SessionPlan.Entry entry = requireEntry(plan, id);
        if (plan.timer != null && id.equals(plan.timer.entryId) && minutes != entry.minutes)
        {
            SessionTimerState timer = plan.timer;
            if (entry.minutes == 0 || minutes == 0)
            {
                timer.durationMillis = minutes * 60_000L;
                timer.remainingMillis = timer.durationMillis;
            }
            else
            {
                long delta = (minutes - entry.minutes) * 60_000L;
                if (timer.durationMillis + delta > MAX_TIMER_MILLIS)
                    throw new IllegalArgumentException("This timer would exceed 24 hours.");
                timer.durationMillis += delta;
                timer.remainingMillis = Math.max(0, timer.remainingMillis + delta);
            }
            timer.alerted = false;
        }
        entry.note = note;
        entry.minutes = minutes;
        save(profile, plan);
    }

    public synchronized void saveProduction(String profile, com.ironassistant.production.ProductionPlan production)
    {
        requireProfile(profile);
        if (production == null) throw new IllegalArgumentException("Choose a production batch.");
        SessionPlan plan = load(profile);
        String id = "session:make:" + production.recipe.id;
        SessionPlan.Entry entry = plan.find(id);
        if (entry == null)
        {
            requireSpace(plan);
            entry = new SessionPlan.Entry();
            entry.id = id;
            entry.addedAtUtc = Instant.now().toString();
            plan.entries.add(entry);
        }
        entry.title = production.sessionTitle();
        entry.note = production.sessionNote();
        entry.productionRecipeId = production.recipe.id;
        entry.productionBatches = production.batches;
        entry.productionIncludeGroup = production.includeGroup;
        entry.productionRespectBudgets = production.respectBudgets;
        save(profile, plan);
    }

    public synchronized void saveRoadmap(String profile, String key, String title, String note)
    {
        requireProfile(profile);
        if (key == null || !key.matches("quest:[A-Z0-9_]{1,120}|skill:[A-Za-z ]{1,30}:[1-9][0-9]?|diary:[A-Z_]{1,50}")
            || title == null || title.trim().isEmpty()) throw new IllegalArgumentException("Choose a roadmap step.");
        SessionPlan plan = load(profile);
        String id = "session:roadmap:" + key;
        SessionPlan.Entry entry = plan.find(id);
        if (entry == null)
        {
            requireSpace(plan);
            entry = new SessionPlan.Entry(); entry.id = id; entry.roadmapKey = key;
            entry.addedAtUtc = Instant.now().toString(); entry.title = title;
            String text = note == null ? "" : note;
            entry.note = text.length() <= MAX_NOTE_LENGTH ? text : text.substring(0, MAX_NOTE_LENGTH - 1) + "…";
            plan.entries.add(entry);
        }
        // Existing personal notes, queue position and countdown are kept when saving again.
        save(profile, plan);
    }

    public synchronized void move(String profile, String id, int direction)
    {
        requireProfile(profile);
        if (direction != -1 && direction != 1) throw new IllegalArgumentException("Move one step up or down.");
        SessionPlan plan = load(profile);
        SessionPlan.Entry entry = requireEntry(plan, id);
        int from = plan.entries.indexOf(entry);
        int to = Math.max(0, Math.min(plan.entries.size() - 1, from + direction));
        if (from == to) return;
        if (plan.timer != null && (from == 0 || to == 0))
            throw new IllegalArgumentException("Stop the session before changing the current task. Upcoming tasks can still move.");
        plan.entries.remove(from);
        plan.entries.add(to, entry);
        save(profile, plan);
    }

    public synchronized void finish(String profile, String id)
    {
        requireProfile(profile);
        SessionPlan plan = load(profile);
        SessionPlan.Entry entry = requireEntry(plan, id);
        plan.lastRemoved = entry;
        plan.lastRemovedIndex = plan.entries.indexOf(entry);
        plan.lastRemovedWasCurrent = plan.lastRemovedIndex == 0;
        plan.lastRemovedTimer = plan.lastRemovedWasCurrent && plan.timer != null ? plan.timer.copy() : null;
        plan.entries.remove(entry);
        if (plan.lastRemovedWasCurrent)
        {
            resumeAfterReconnect = false;
            plan.timer = plan.entries.isEmpty() ? null : SessionTimerState.start(plan.entries.get(0));
        }
        save(profile, plan);
    }

    public synchronized void undo(String profile)
    {
        requireProfile(profile);
        SessionPlan plan = load(profile);
        if (plan.lastRemoved == null) return;
        requireSpace(plan);
        if (plan.find(plan.lastRemoved.id) != null)
            throw new IllegalArgumentException("That goal is already in your session.");
        plan.entries.add(Math.max(0, Math.min(plan.lastRemovedIndex, plan.entries.size())), plan.lastRemoved);
        if (plan.lastRemovedWasCurrent || plan.lastRemovedIndex == 0)
        {
            resumeAfterReconnect = false;
            plan.timer = plan.lastRemovedTimer == null ? SessionTimerState.start(plan.lastRemoved) : plan.lastRemovedTimer.copy();
            plan.timer.runId = UUID.randomUUID().toString();
            plan.timer.running = false;
            plan.timer.pauseReason = "Restored by Undo";
        }
        plan.lastRemoved = null;
        plan.lastRemovedTimer = null;
        plan.lastRemovedWasCurrent = false;
        save(profile, plan);
    }

    private void save(String profile, SessionPlan plan)
    {
        saveInternal(profile, plan, true);
    }

    private void saveInternal(String profile, SessionPlan plan, boolean requireActive)
    {
        if (requireActive) requireProfile(profile);
        for (SessionPlan.Entry entry : plan.entries) validate(entry);
        validateTiming(plan);
        if (plan.timer != null) plan.timer.revision = UUID.randomUUID().toString();
        // Capture the destination explicitly, even if the active profile changes during this call.
        config.setConfiguration(GROUP, profile, KEY, gson.toJson(plan));
        // A normal goal edit must not take over another profile's running clock.
        if (runtimeProfile == null || profile.equals(runtimeProfile) || plan.timer != null)
            attach(profile, plan.timer);
    }

    private void attach(String profile, SessionTimerState timer)
    {
        runtimeProfile = profile;
        runtimeTimer = timer == null ? null : timer.copy();
        storedTimerJson = gson.toJson(timer);
        runtimeAtNanos = nanoTime.getAsLong();
        checkpointAtNanos = runtimeAtNanos;
    }

    private boolean matchesRuntime(SessionTimerState timer)
    {
        return storedTimerJson != null && storedTimerJson.equals(gson.toJson(timer));
    }

    private SessionTimerState currentTimer()
    {
        return runtimeTimer == null ? null : runtimeTimer.after((nanoTime.getAsLong() - runtimeAtNanos) / 1_000_000L);
    }

    private static void validateTiming(SessionPlan plan)
    {
        if (plan.timer != null)
        {
            validateTimer(plan.timer);
            if (plan.entries.isEmpty() || !plan.entries.get(0).id.equals(plan.timer.entryId))
                throw new IllegalStateException("Saved timer does not match the current task. Saved data was kept.");
        }
        if (plan.lastRemovedTimer != null)
        {
            validateTimer(plan.lastRemovedTimer);
            if (plan.lastRemoved == null || !plan.lastRemoved.id.equals(plan.lastRemovedTimer.entryId))
                throw new IllegalStateException("Saved undo timer could not be read. Saved data was kept.");
        }
    }

    private static void validateTimer(SessionTimerState timer)
    {
        if (timer.entryId == null || timer.runId == null || timer.revision == null || timer.pauseReason == null
            || timer.durationMillis < 0 || timer.durationMillis > MAX_TIMER_MILLIS
            || timer.remainingMillis < 0 || timer.remainingMillis > timer.durationMillis)
            throw new IllegalStateException("Saved session timer could not be read. Saved data was kept.");
    }

    private void requireProfile(String profile)
    {
        if (profile == null || !profile.equals(config.getRSProfileKey()))
            throw new IllegalStateException("Account changed. Reopen your session before editing.");
    }

    private static void requireSpace(SessionPlan plan)
    {
        if (plan.entries.size() >= MAX_ENTRIES) throw new IllegalArgumentException("Your session has 8 goals. Finish a step before adding another.");
    }

    private static SessionPlan.Entry requireEntry(SessionPlan plan, String id)
    {
        SessionPlan.Entry entry = plan.find(id);
        if (entry == null) throw new IllegalStateException("This step changed. Reopen your session.");
        return entry;
    }

    private static void validate(SessionPlan.Entry entry)
    {
        if (entry == null || entry.id == null || entry.id.trim().isEmpty() || entry.title == null || entry.title.trim().isEmpty()
            || entry.note == null || entry.note.length() > MAX_NOTE_LENGTH || entry.minutes < 0 || entry.minutes > 480
            || (entry.taskId != null && !entry.taskId.equals(entry.id))
            || (entry.combatLoadoutId != null && (entry.taskId == null || !entry.combatLoadoutId.matches("[a-z]{1,20}")))
            || (entry.methodId != null && (entry.taskId == null || entry.methodTitle == null)))
            throw new IllegalStateException("Session step could not be read. Saved data was kept.");
        if (entry.isRoadmap() && (entry.taskId != null || entry.isProduction() || entry.roadmapKey.isEmpty() || entry.roadmapKey.length() > 180))
            throw new IllegalStateException("Roadmap step could not be read. Saved data was kept.");
        if (entry.isProduction() && (entry.taskId != null || entry.productionRecipeId.isEmpty()
            || entry.productionBatches < 1 || entry.productionBatches > 1_000_000))
            throw new IllegalStateException("Production step could not be read. Saved data was kept.");
    }
}

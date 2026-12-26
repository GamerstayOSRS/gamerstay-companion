package com.ironassistant.progress;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.progress.ProgressJournal.*;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.LongSupplier;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Quest;
import net.runelite.client.config.ConfigManager;

/** All observations are supplied by the client thread; UI reads receive detached copies. */
@Singleton
public final class ProgressJournalService
{
    static final String GROUP = "ironassistant";
    static final String KEY = "progressJournalV1";
    private static final long SAVE_INTERVAL = 60_000_000_000L;
    private static final int MAX_HISTORY = 5;
    private static final Map<String, Integer> QUEST_IDS = new HashMap<>();
    private static final Map<Integer, String> QUEST_NAMES = new HashMap<>();
    static
    {
        for (Quest quest : Quest.values())
        {
            QUEST_IDS.put(quest.getName(), quest.getId());
            QUEST_NAMES.put(quest.getId(), quest.getName());
        }
    }

    private final ConfigManager config;
    private final Gson gson;
    private final LongSupplier clock;
    private final LongSupplier nanoTime;
    private String profile;
    private String stored;
    private ProgressJournal journal;
    private long savedAt;
    private boolean dirty;
    private String problem;

    @Inject public ProgressJournalService(ConfigManager config, Gson gson)
    {
        this(config, gson, System::currentTimeMillis, System::nanoTime);
    }

    public ProgressJournalService(ConfigManager config, Gson gson, LongSupplier clock, LongSupplier nanoTime)
    {
        this.config = config;
        this.gson = gson;
        this.clock = clock;
        this.nanoTime = nanoTime;
    }

    public synchronized void observe(String expectedProfile, AccountSnapshot snapshot)
    {
        if (expectedProfile == null || !expectedProfile.equals(config.getRSProfileKey())) return;
        Point point = capture(snapshot);
        if (point == null) return;
        if (!expectedProfile.equals(profile)) connect(expectedProfile);
        if (problem != null || journal == null) return;
        boolean newVisit = journal.active == null;
        if (journal.active != null)
        {
            Point latest = journal.active.latest;
            // Do not turn a partial login/reset packet into lost XP and then false gains.
            if (regressed(latest, point)) return;
            point.at = Math.max(point.at, latest.at);
        }
        else
        {
            journal.active = new Visit();
            journal.active.start = point;
            if (journal.checkpoint == null) journal.checkpoint = point;
            dirty = true;
        }
        journal.active.latest = point;
        dirty = true;
        if (newVisit || nanoTime.getAsLong() - savedAt >= SAVE_INTERVAL) flush();
    }

    private void connect(String expectedProfile)
    {
        disconnect();
        profile = expectedProfile;
        savedAt = nanoTime.getAsLong();
        try
        {
            stored = config.getConfiguration(GROUP, profile, KEY);
            if (stored == null || stored.isEmpty()) journal = new ProgressJournal();
            else
            {
                JsonObject object = gson.fromJson(stored, JsonObject.class);
                if (object == null || !object.has("version") || !object.has("history")) throw new IllegalArgumentException();
                journal = gson.fromJson(object, ProgressJournal.class);
                validate(journal);
            }
            // A running record from another process has no reliable logout time.
            if (journal.active != null) archive(true);
        }
        catch (RuntimeException ex)
        {
            journal = null;
            problem = "Journal data could not be read. Your saved data was kept; tracking is paused.";
        }
    }

    public synchronized void tick()
    {
        if (dirty && problem == null && nanoTime.getAsLong() - savedAt >= SAVE_INTERVAL) flush();
    }

    /** Always save to the original profile, even after RuneLite switches its active profile. */
    public synchronized void disconnect()
    {
        try
        {
            if (journal != null && problem == null)
            {
                archive(false);
                flush();
            }
        }
        finally
        {
            profile = null;
            journal = null;
            stored = null;
            problem = null;
            dirty = false;
        }
    }

    private void archive(boolean recovered)
    {
        if (journal.active == null) return;
        Summary summary = difference(journal.active.start, journal.active.latest);
        summary.recovered = recovered;
        journal.history.add(0, summary);
        while (journal.history.size() > MAX_HISTORY) journal.history.remove(journal.history.size() - 1);
        journal.active = null;
        dirty = true;
    }

    public synchronized void setCheckpoint(String expectedProfile)
    {
        requireActive(expectedProfile);
        journal.previousCheckpoint = journal.checkpoint;
        journal.checkpoint = journal.active.latest;
        dirty = true;
        flush();
    }

    public synchronized void undoCheckpoint(String expectedProfile)
    {
        requireActive(expectedProfile);
        if (journal.previousCheckpoint == null) throw new IllegalStateException("No checkpoint to undo.");
        journal.checkpoint = journal.previousCheckpoint;
        journal.previousCheckpoint = null;
        dirty = true;
        flush();
    }

    private void requireActive(String expectedProfile)
    {
        if (expectedProfile == null || !expectedProfile.equals(profile) || !expectedProfile.equals(config.getRSProfileKey()))
            throw new IllegalStateException("This account changed. Reopen the journal.");
        if (problem != null) throw new IllegalStateException(problem);
        if (journal == null || journal.active == null) throw new IllegalStateException("Refresh your plan before setting a checkpoint.");
    }

    private void flush()
    {
        if (!dirty || journal == null || profile == null || problem != null) return;
        if (!Objects.equals(stored, config.getConfiguration(GROUP, profile, KEY)))
        {
            problem = "Journal changed in another client. Tracking is paused; log out and back in to reload it.";
            return;
        }
        String json = gson.toJson(journal);
        try { config.setConfiguration(GROUP, profile, KEY, json); }
        catch (RuntimeException ex)
        {
            problem = "The journal could not be saved. Tracking is paused; log out and back in to retry.";
            return;
        }
        stored = json;
        dirty = false;
        savedAt = nanoTime.getAsLong();
    }

    public synchronized View view(String expectedProfile)
    {
        View view = new View();
        if (expectedProfile == null || !expectedProfile.equals(profile) || !expectedProfile.equals(config.getRSProfileKey())) return view;
        view.profile = profile;
        if (problem != null) { view.message = problem; return view; }
        if (journal == null || journal.active == null) return view;
        view.message = "";
        view.current = difference(journal.active.start, journal.active.latest);
        view.checkpoint = difference(journal.checkpoint, journal.active.latest);
        for (Summary summary : journal.history) view.history.add(gson.fromJson(gson.toJson(summary), Summary.class));
        view.canSetCheckpoint = true;
        view.canUndo = journal.previousCheckpoint != null;
        return view;
    }

    private Point capture(AccountSnapshot snapshot)
    {
        if (snapshot == null || snapshot.skills == null || snapshot.skills.isEmpty()) return null;
        Point point = new Point();
        point.at = Math.max(1L, clock.getAsLong());
        snapshot.skills.forEach((name, skill) ->
        {
            if (name != null && name.matches("[a-z_]{1,32}") && skill != null
                && skill.level >= 1 && skill.level <= 99 && skill.experience >= 0 && skill.experience <= 200_000_000)
                point.skills.put(name, new Stat(skill.level, skill.experience));
        });
        if (point.skills.isEmpty()) return null;
        if (snapshot.quests != null)
        {
            addQuests(point.finished, snapshot.quests.finished);
            addQuests(point.unfinished, snapshot.quests.inProgress);
            addQuests(point.unfinished, snapshot.quests.notStarted);
            point.unfinished.removeAll(point.finished);
        }
        return point;
    }

    private static void addQuests(Set<Integer> target, java.util.List<String> names)
    {
        if (names != null) for (String name : names)
        {
            Integer id = QUEST_IDS.get(name);
            if (id != null) target.add(id);
        }
    }

    private static boolean regressed(Point before, Point after)
    {
        for (Map.Entry<String, Stat> skill : before.skills.entrySet())
        {
            Stat now = after.skills.get(skill.getKey());
            if (now == null || now.xp < skill.getValue().xp || now.level < skill.getValue().level) return true;
        }
        return !after.finished.containsAll(before.finished);
    }

    static Summary difference(Point before, Point after)
    {
        Summary summary = new Summary();
        if (before == null || after == null) return summary;
        summary.startedAt = before.at;
        summary.observedAt = after.at;
        before.skills.forEach((name, stat) ->
        {
            Stat now = after.skills.get(name);
            if (now == null || now.xp < stat.xp || now.level < stat.level) return;
            if (now.xp == stat.xp && now.level == stat.level) return;
            SkillGain gain = new SkillGain();
            gain.skill = name;
            gain.fromLevel = stat.level;
            gain.toLevel = now.level;
            gain.xp = now.xp - stat.xp;
            summary.skills.add(gain);
        });
        summary.skills.sort((a, b) -> { int order = Integer.compare(b.xp, a.xp); return order == 0 ? a.skill.compareTo(b.skill) : order; });
        for (Integer quest : after.finished) if (before.unfinished.contains(quest)) summary.quests.add(quest);
        summary.quests.sort((a, b) -> questName(a).compareTo(questName(b)));
        return summary;
    }

    public static String questName(int id) { return QUEST_NAMES.getOrDefault(id, "Quest " + id); }

    private static void validate(ProgressJournal data)
    {
        if (data == null || data.version != 1 || data.history == null || data.history.size() > MAX_HISTORY)
            throw new IllegalArgumentException();
        if (data.checkpoint != null) validatePoint(data.checkpoint);
        if (data.previousCheckpoint != null) validatePoint(data.previousCheckpoint);
        if (data.active != null)
        {
            validatePoint(data.active.start);
            validatePoint(data.active.latest);
            if (data.checkpoint == null || data.active.latest.at < data.active.start.at || regressed(data.active.start, data.active.latest)) throw new IllegalArgumentException();
        }
        for (Summary summary : data.history)
        {
            if (summary == null || summary.startedAt < 1 || summary.observedAt < summary.startedAt
                || summary.skills == null || summary.skills.size() > 64 || summary.quests == null || summary.quests.size() > 512)
                throw new IllegalArgumentException();
            Set<String> names = new HashSet<>();
            for (SkillGain gain : summary.skills)
                if (gain == null || gain.skill == null || !gain.skill.matches("[a-z_]{1,32}") || !names.add(gain.skill)
                    || gain.xp < 0 || gain.xp > 200_000_000 || gain.fromLevel < 1 || gain.toLevel < gain.fromLevel || gain.toLevel > 99)
                    throw new IllegalArgumentException();
            if (summary.quests.contains(null) || new HashSet<>(summary.quests).size() != summary.quests.size()) throw new IllegalArgumentException();
        }
    }

    private static void validatePoint(Point point)
    {
        if (point == null || point.at < 1 || point.skills == null || point.skills.isEmpty() || point.skills.size() > 64
            || point.finished == null || point.unfinished == null || point.finished.size() > 512 || point.unfinished.size() > 512
            || point.finished.contains(null) || point.unfinished.contains(null) || !Collections.disjoint(point.finished, point.unfinished))
            throw new IllegalArgumentException();
        point.skills.forEach((name, stat) ->
        {
            if (name == null || !name.matches("[a-z_]{1,32}") || stat == null || stat.level < 1 || stat.level > 99
                || stat.xp < 0 || stat.xp > 200_000_000) throw new IllegalArgumentException();
        });
    }
}

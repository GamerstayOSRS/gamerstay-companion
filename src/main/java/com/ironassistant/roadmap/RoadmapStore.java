package com.ironassistant.roadmap;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import javax.inject.Inject;
import net.runelite.client.config.ConfigManager;

/** Only the player's chosen goal IDs are persisted; requirements always come from live data. */
public final class RoadmapStore
{
    public static final int MAX_GOALS = 3;
    private static final String KEY = "unlockRoadmapV1";
    private final ConfigManager config;
    private final Gson gson;
    private static final class State { int version = 1; List<String> targets = new ArrayList<>(); }
    @Inject public RoadmapStore(ConfigManager config, Gson gson) { this.config = config; this.gson = gson; }
    public synchronized List<String> load(String profile)
    {
        if (profile == null) return new ArrayList<>();
        String json = config.getConfiguration("ironassistant", profile, KEY);
        if (json == null || json.isEmpty()) return new ArrayList<>();
        try
        {
            JsonObject object = gson.fromJson(json, JsonObject.class);
            if (object == null || !object.has("version") || !object.has("targets")
                || !object.get("version").isJsonPrimitive() || !object.get("version").getAsJsonPrimitive().isNumber()
                || object.get("version").getAsDouble() != 1.0) throw new IllegalArgumentException();
            State state = gson.fromJson(object, State.class);
            if (state.version != 1 || state.targets == null || state.targets.size() > MAX_GOALS
                || new HashSet<>(state.targets).size() != state.targets.size()) throw new IllegalArgumentException();
            for (String id : state.targets) if (!validId(id)) throw new IllegalArgumentException();
            return new ArrayList<>(state.targets);
        }
        catch (RuntimeException ex) { throw new IllegalStateException("Could not read this roadmap. Saved goals were kept."); }
    }
    public synchronized void change(String profile, List<String> expected, String id, boolean add)
    {
        if (profile == null || !profile.equals(config.getRSProfileKey())) throw new IllegalStateException("Account changed. Reopen the roadmap.");
        if (!validId(id)) throw new IllegalArgumentException("Choose a quest goal.");
        List<String> current = load(profile);
        if (!current.equals(expected)) throw new IllegalStateException("Your goals changed. Refresh the roadmap before editing.");
        if (add)
        {
            if (current.contains(id)) return;
            if (current.size() >= MAX_GOALS) throw new IllegalArgumentException("Keep up to three goals in your roadmap.");
            current.add(id);
        }
        else current.remove(id);
        State state = new State(); state.targets = current;
        if (!profile.equals(config.getRSProfileKey())) throw new IllegalStateException("Account changed. Reopen the roadmap.");
        config.setConfiguration("ironassistant", profile, KEY, gson.toJson(state));
    }
    private static boolean validId(String id) { return id != null && id.matches("[A-Z0-9_]{1,120}"); }
}

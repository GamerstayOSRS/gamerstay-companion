package com.ironassistant.supplies;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;

/** Saved per RuneScape profile, including game mode. No teammate data is transmitted. */
@Singleton
public final class SupplyPlanService
{
    private static final String GROUP = "ironassistant";
    private static final String KEY = "supplyPlanV1";
    private final ConfigManager config;
    private final Gson gson;

    @Inject
    public SupplyPlanService(ConfigManager config, Gson gson)
    {
        this.config = config;
        this.gson = gson;
    }

    public synchronized SupplyPlan load(String profile)
    {
        if (profile == null) return new SupplyPlan();
        String saved = config.getConfiguration(GROUP, profile, KEY);
        if (saved == null || saved.isEmpty()) return new SupplyPlan();
        // Do not overwrite an unreadable/newer file with a blank plan.
        JsonObject data = gson.fromJson(saved, JsonObject.class);
        if (data == null || !data.has("version") || !data.has("goals"))
            throw new IllegalStateException("Supply plan could not be read. Saved data was kept.");
        SupplyPlan plan = gson.fromJson(data, SupplyPlan.class);
        if (plan == null || plan.version != 1 || plan.goals == null) throw new IllegalStateException("Supply plan version not supported");
        Set<String> ids = new HashSet<>();
        for (SupplyPlan.Goal goal : plan.goals)
        {
            if (goal == null || goal.id == null || goal.title == null || goal.items == null || !ids.add(goal.id)
                || goal.items.entrySet().stream().anyMatch(item -> SupplyLedger.key(item.getKey()).isEmpty()
                    || item.getValue() == null || item.getValue() < 1 || item.getValue() > 1_000_000))
                throw new IllegalStateException("Supply budget could not be read. Saved data was kept.");
        }
        return plan;
    }

    private void save(String profile, SupplyPlan plan)
    {
        requireProfile(profile);
        config.setConfiguration(GROUP, profile, KEY, gson.toJson(plan));
    }

    private void requireProfile(String profile)
    {
        if (profile == null || !profile.equals(config.getRSProfileKey()))
            throw new IllegalStateException("Account changed. Reopen supply plans before editing.");
    }

    public synchronized void put(String profile, String id, String title, String item, long quantity)
    {
        String key = SupplyLedger.key(item);
        if (id == null || id.isEmpty() || title == null || title.trim().isEmpty() || key.isEmpty()
            || quantity < 1 || quantity > 1_000_000) throw new IllegalArgumentException("Enter an item and a quantity from 1 to 1,000,000.");
        requireProfile(profile);
        SupplyPlan plan = load(profile);
        SupplyPlan.Goal goal = plan.goals.stream().filter(g -> id.equals(g.id)).findFirst().orElse(null);
        if (goal == null)
        {
            goal = new SupplyPlan.Goal(id, title);
            plan.goals.add(goal);
        }
        goal.items.put(key, quantity);
        save(profile, plan);
    }

    public synchronized void remove(String profile, String id, String item)
    {
        requireProfile(profile);
        SupplyPlan plan = load(profile);
        if (item == null) plan.goals.removeIf(goal -> id.equals(goal.id));
        else for (SupplyPlan.Goal goal : plan.goals) if (id.equals(goal.id)) goal.items.remove(SupplyLedger.key(item));
        plan.goals.removeIf(goal -> goal.items.isEmpty());
        save(profile, plan);
    }

    public synchronized void replaceGoal(String profile, String id, String title, Map<String, Long> items)
    {
        requireProfile(profile);
        SupplyPlan plan = load(profile);
        plan.goals.removeIf(goal -> id.equals(goal.id));
        SupplyPlan.Goal goal = new SupplyPlan.Goal(id, title);
        for (Map.Entry<String, Long> item : items.entrySet())
            if (item.getValue() != null && item.getValue() > 0) goal.items.merge(SupplyLedger.key(item.getKey()), item.getValue(), Long::sum);
        if (!goal.items.isEmpty()) plan.goals.add(goal);
        save(profile, plan);
    }

    public synchronized void includeGroup(String profile, boolean include)
    {
        requireProfile(profile);
        SupplyPlan plan = load(profile);
        plan.includeGroupStorage = include;
        save(profile, plan);
    }
}

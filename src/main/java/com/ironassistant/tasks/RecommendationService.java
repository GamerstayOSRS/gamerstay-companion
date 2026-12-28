package com.ironassistant.tasks;

import com.ironassistant.Catalog;
import com.google.gson.JsonObject;
import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.roadmap.AccountQuestGoals;
import com.ironassistant.model.ItemNames;
import com.ironassistant.model.ItemStackSnapshot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.inject.Inject;

/**
 * Local, authored Ironman recommendations. No account data leaves RuneLite.
 *
 * V0.4 keeps beginner-readable task explanations and several
 * concrete methods per goal. The OSRS Wiki links are contextual references;
 * the plugin does not scrape Wiki pages or upload account state.
 */
public class RecommendationService
{
    private static final String WIKI = "https://oldschool.runescape.wiki/w/";
    private static final java.util.Map<String, Plan> PLANS = new java.util.LinkedHashMap<>();

    static
    {
        Catalog.read("tasks/plans.json").entrySet().forEach(entry ->
            PLANS.put(entry.getKey(), new Plan(entry.getValue().getAsJsonObject())));
    }

    // Parse authored guides once. Only immutable methods are shared between accounts.
    private static final class Plan
    {
        final String id, title, why, payoff, wiki, summary;
        final TaskCategory category;
        final TaskPriority priority;
        final String[] items, hints;
        final List<TaskMethod> methods = new ArrayList<>();

        Plan(JsonObject data)
        {
            id = data.get("id").getAsString();
            title = data.get("title").getAsString();
            why = data.get("whyNow").getAsString();
            payoff = data.has("payoff") ? data.get("payoff").getAsString() : "";
            summary = Catalog.text(data, "summary");
            wiki = data.has("wikiUrl") ? WIKI + data.get("wikiUrl").getAsString() : null;
            category = TaskCategory.valueOf(data.get("category").getAsString());
            priority = TaskPriority.valueOf(data.get("priority").getAsString());
            items = strings(data, "itemMatchers");
            hints = strings(data, "itemHints");
            data.getAsJsonArray("methods").forEach(element -> {
                JsonObject m = element.getAsJsonObject();
                methods.add(TaskMethod.builder(m.get("id").getAsString(), m.get("title").getAsString())
                    .summary(m.get("summary").getAsString())
                    .goodFor(m.has("goodFor") ? m.get("goodFor").getAsString() : "")
                    .wiki(WIKI + m.get("wikiUrl").getAsString())
                    .destination(Catalog.point(m), Catalog.text(m, "destinationLabel"))
                    .steps(strings(m, "steps")).items(strings(m, "itemMatchers"))
                    .itemHints(strings(m, "itemHints")).build());
            });
        }

        private static String[] strings(JsonObject data, String field)
        {
            return Catalog.strings(data, field).toArray(new String[0]);
        }
    }

    private static TaskRecommendation.Builder plan(String id, AccountSnapshot account)
    {
        Plan plan = PLANS.get(id);
        TaskRecommendation.Builder task = TaskRecommendation.builder(id, plan.title, plan.category)
            .priority(plan.priority).wiki(plan.wiki).whyNow(plan.why).payoff(plan.payoff)
            .items(plan.items).itemHints(plan.hints);
        if (plan.summary != null) task.summary(plan.summary);
        for (TaskMethod method : plan.methods)
        {
            switch (method.getId())
            {
                case "tithe": if (level(account, "farming") < 34) continue; break;
                case "hardwood":
                    if (level(account, "farming") < 35 || level(account, "hunter") < 5
                        || !containsQuest(account.quests.finished, "Bone Voyage")) continue;
                    break;
                case "nieve": if (account.account.combatLevel < 85) continue; break;
                case "konar": if (account.account.combatLevel < 75) continue; break;
            }
            task.method(method);
        }
        return task;
    }

    @Inject
    public RecommendationService()
    {
    }

    public List<TaskRecommendation> recommend(AccountSnapshot snapshot)
    {
        List<TaskRecommendation> tasks = new ArrayList<>();
        if (snapshot == null)
        {
            return tasks;
        }

        int farming = level(snapshot, "farming");
        int slayer = level(snapshot, "slayer");
        int ranged = level(snapshot, "ranged");
        int prayer = level(snapshot, "prayer");
        int construction = level(snapshot, "construction");
        int sailing = level(snapshot, "sailing");
        int hunter = level(snapshot, "hunter");
        int magic = level(snapshot, "magic");
        boolean birdhouseRunsUnlocked = hunter >= 5 && containsQuest(snapshot.quests.finished, "Bone Voyage");
        boolean farmingRunsUnlocked = farming >= 9;
        boolean farmingContractsUnlocked = farming >= 45;

        boolean planTrees = farming > 0 && farming < 45;
        boolean planPrayer = prayer > 0 && prayer < 70;
        boolean planHouse = construction > 0 && construction < 50;
        GoalSupplies stock = new GoalSupplies();
        if (planTrees || planPrayer || planHouse)
        {
            stock.add(snapshot.inventory);
            stock.add(snapshot.equipment);
            if (snapshot.bank != null) stock.add(snapshot.bank.items);
            if (snapshot.groupStorage != null) stock.add(snapshot.groupStorage.items);
        }

        if (planTrees)
        {
            String supplies = "You have " + stock.willow + " willow, " + stock.curry + " curry and "
                + stock.teak + " teak seeds/saplings.";

            tasks.add(plan("farming_45", snapshot)
                .summary("Reach 45 Farming (" + (45 - farming) + " levels to go) to enter the Farming Guild and begin Farming Contracts. " + supplies)
                .progress("farming", farming, 45).build());
        }

        if (slayer > 0 && slayer < 58)
        {
            tasks.add(plan("slayer_58", snapshot)
                .progress("slayer", slayer, 58).build());
        }

        if (ranged > 0 && ranged < 70)
        {
            tasks.add(plan("ranged_70", snapshot)
                .summary("Ranged " + ranged + " → 70. Train on suitable Slayer tasks or work on quest combat.")
                .progress("ranged", ranged, 70).build());
        }

        if (planPrayer)
        {
            tasks.add(plan("prayer_70", snapshot)
                .summary("70 Prayer is your long-term target for Piety. Tracked supplies: " + stock.shards + " blessed bone shards and " + stock.dragonBones + " dragon bones.")
                .progress("prayer", prayer, 70).build());
        }

        if (planHouse)
        {
            tasks.add(plan("construction_50", snapshot)
                .summary("Train Construction from " + construction + " to 50. Tracked supplies: " + stock.oakPlanks + " oak planks.")
                .progress("construction", construction, 50).build());
        }

        if (sailing > 0 && sailing < 40)
        {
            tasks.add(plan("sailing_40", snapshot)
                .progress("sailing", sailing, 40).build());
        }

        if (snapshot.account.combatLevel >= 60 && (ranged > 0 && ranged < 70 || slayer > 0 && slayer < 58))
        {
            int kc = score(snapshot, "Scurrius");
            tasks.add(plan("pvm_scurrius", snapshot)
                .summary("Kill Scurrius for an approachable PvM session." + (kc > 0 ? " Recorded KC: " + kc + "." : "") + " This is optional combat practice, not a required Slayer assignment.").build());
        }

        if (magic >= 50 && level(snapshot, "defence") >= 40 && prayer >= 43)
        {
            int kc = score(snapshot, "Barrows Chests");
            tasks.add(plan("pvm_barrows", snapshot)
                .summary("Try a small Barrows session." + (kc > 0 ? " Recorded chests: " + kc + "." : "") + " This is a gear/progression option, not something you need to camp all day.").build());
        }

        if (birdhouseRunsUnlocked || farmingRunsUnlocked || farmingContractsUnlocked)
        {
            List<String> runTypes = new ArrayList<>();
            if (birdhouseRunsUnlocked) runTypes.add("birdhouses");
            if (farmingContractsUnlocked) runTypes.add("Farming Contracts");
            if (farmingRunsUnlocked) runTypes.add("Smart Farming / patch runs");

            tasks.add(plan("maintenance_runs", snapshot)
                .summary("Open Runs to check " + String.join(", ", runTypes) + ", timers and anything ready for attention.").build());
        }

        tasks.addAll(ProgressionGoals.recommend(snapshot));
        tasks.addAll(AccountQuestGoals.recommend(snapshot));
        addUnlockedCombatGoals(tasks, snapshot);

        tasks.sort(Comparator
            .comparing((TaskRecommendation t) -> t.getPriority().getWeight()).reversed()
            .thenComparingInt(t -> t.hasProgress() ? Math.max(0, t.getTarget() - t.getCurrent()) : 0)
            .thenComparing(TaskRecommendation::getTitle));
        return tasks;
    }

    private static void addUnlockedCombatGoals(List<TaskRecommendation> tasks, AccountSnapshot a)
    {
        if (containsQuest(a.quests.finished, "Perilous Moons"))
            tasks.add(plan("pvm_moons", a).build());
        if (containsQuest(a.quests.finished, "Song of the Elves") && level(a, "magic") >= 80 && level(a, "ranged") >= 80)
            tasks.add(plan("pvm_gauntlet", a).build());
    }

    // Only valid for this recommendation pass. Never reuse counts across scans or profiles.
    private static final class GoalSupplies
    {
        long willow, curry, teak, shards, dragonBones, oakPlanks;

        void add(List<ItemStackSnapshot> items)
        {
            if (items == null) return;
            for (ItemStackSnapshot item : items)
            {
                if (item == null || item.name == null || item.quantity <= 0) continue;
                // Match the whole name: babydragon bones and superior dragon bones are separate items.
                switch (ItemNames.normalize(item.name))
                {
                    case "willow seed": case "willow sapling": willow += item.quantity; break;
                    case "curry tree seed": case "curry sapling": curry += item.quantity; break;
                    case "teak seed": case "teak sapling": teak += item.quantity; break;
                    case "blessed bone shards": shards += item.quantity; break;
                    case "dragon bones": dragonBones += item.quantity; break;
                    case "oak plank": oakPlanks += item.quantity; break;
                }
            }
        }
    }

    private static int level(AccountSnapshot snapshot, String key)
    {
        AccountSnapshot.SkillSnapshot skill = snapshot.skills == null ? null : snapshot.skills.get(key);
        return skill == null ? 0 : skill.level;
    }

    private static int score(AccountSnapshot snapshot, String key)
    {
        for (var entry : snapshot.bosses.entrySet())
        {
            if (entry.getKey().equalsIgnoreCase(key))
            {
                return entry.getValue().score;
            }
        }
        return 0;
    }

    private static boolean containsQuest(List<String> quests, String text)
    {
        if (quests == null)
        {
            return false;
        }
        for (String quest : quests)
        {
            if (quest != null && quest.toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT)))
            {
                return true;
            }
        }
        return false;
    }
}

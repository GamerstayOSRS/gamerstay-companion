package com.ironassistant.production;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.supplies.SupplyLedger;
import com.ironassistant.supplies.SupplyPlan;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.runelite.api.Experience;

/** Pure planning from observed stock. No item consumption, generated stock, or team reservations. */
public final class ProductionPlanner
{
    public static final int MAX_BATCH = 1_000_000;
    private ProductionPlanner() { }

    public static ProductionPlan calculate(AccountSnapshot snapshot, SupplyPlan budgets, ProductionRecipe recipe,
                                           int batches, boolean includeGroup, boolean respectBudgets)
    {
        if (recipe == null) throw new IllegalArgumentException("Choose a supported recipe.");
        if (batches < 1 || batches > MAX_BATCH) throw new IllegalArgumentException("Use 1–1,000,000 items per batch.");
        Map<String, Long> own = SupplyLedger.stock(snapshot, false);
        Map<String, Long> stock = includeGroup ? SupplyLedger.stock(snapshot, true) : own;
        Map<String, Long> reserved = new LinkedHashMap<>();
        if (respectBudgets && budgets != null && budgets.goals != null)
            for (SupplyPlan.Goal goal : budgets.goals)
                for (Map.Entry<String, Long> item : goal.items.entrySet())
                    if (item.getValue() != null && item.getValue() > 0)
                        reserved.merge(SupplyLedger.key(item.getKey()), item.getValue(), Long::sum);
        List<ProductionPlan.Material> materials = new ArrayList<>();
        long grimy = 0;
        if (recipe.doses > 0)
        {
            long unfinished = Math.min(batches, available(stock, reserved, recipe.unfinished));
            if (unfinished > 0) materials.add(material(recipe.unfinished, unfinished, stock, reserved, false, recipe.unfinished));
            long raw = batches - unfinished;
            if (raw > 0)
            {
                materials.add(material(recipe.herb + " / grimy", raw, stock, reserved, false, recipe.herb, recipe.grimy));
                materials.add(material("Vial of water", raw, stock, reserved, false, "Vial of water"));
                grimy = Math.min(Math.max(0, raw - available(stock, reserved, recipe.herb)), available(stock, reserved, recipe.grimy));
            }
        }
        materials.add(material(recipe.secondary, batches, stock, reserved, false, recipe.secondary));
        List<String> requirements = new ArrayList<>();
        AccountSnapshot.SkillSnapshot skill = snapshot == null ? null : snapshot.skills.get(recipe.skill.toLowerCase(Locale.ROOT));
        int level = skill == null ? 0 : skill.level;
        if (level < recipe.level) requirements.add(skill == null ? "Refresh to read " + recipe.skill : "Need " + recipe.level + " " + recipe.skill);
        if (recipe.doses > 0 && (snapshot == null || snapshot.quests == null || snapshot.quests.finished == null
            || snapshot.quests.finished.stream().noneMatch(q -> "Druidic Ritual".equalsIgnoreCase(q))))
            requirements.add("Druidic Ritual must be complete");
        if (recipe.tool != null)
        {
            // A reusable tool can serve more than one goal; consumable budgets do not consume it.
            ProductionPlan.Material tool = material(recipe.tool, 1, stock, java.util.Collections.emptyMap(), true, recipe.tool);
            materials.add(tool);
            if (tool.available < 1) requirements.add("Need a " + recipe.tool.toLowerCase(Locale.ROOT));
        }
        int projectedLevel = skill == null || skill.experience < 0 ? 0 : projectedLevel(skill.experience + batches * recipe.xp);
        return new ProductionPlan(recipe, batches, includeGroup, respectBudgets,
            SupplyLedger.hasCompleteScan(snapshot, includeGroup), capacity(recipe, own, reserved), capacity(recipe, stock, reserved),
            level, projectedLevel, materials, requirements, grimy);
    }

    private static int projectedLevel(double xp)
    {
        int level = 1;
        while (level < 99 && xp >= Experience.getXpForLevel(level + 1)) level++;
        return level;
    }

    private static long capacity(ProductionRecipe recipe, Map<String, Long> stock, Map<String, Long> reserved)
    {
        long secondary = available(stock, reserved, recipe.secondary);
        if (recipe.doses == 0) return secondary;
        long herbs = available(stock, reserved, recipe.herb) + available(stock, reserved, recipe.grimy);
        long prepared = available(stock, reserved, recipe.unfinished);
        return Math.min(secondary, prepared + Math.min(herbs, available(stock, reserved, "Vial of water")));
    }

    private static long available(Map<String, Long> stock, Map<String, Long> reserved, String name)
    {
        String key = SupplyLedger.key(name);
        return Math.max(0, stock.getOrDefault(key, 0L) - reserved.getOrDefault(key, 0L));
    }

    private static ProductionPlan.Material material(String name, long needed, Map<String, Long> stock,
                                                    Map<String, Long> reserved, boolean tool, String... keys)
    {
        long seen = 0, budget = 0, free = 0;
        for (String value : keys)
        {
            String key = SupplyLedger.key(value);
            seen += stock.getOrDefault(key, 0L);
            budget += reserved.getOrDefault(key, 0L);
            free += available(stock, reserved, key);
        }
        return new ProductionPlan.Material(name, needed, seen, budget, free, tool);
    }

    public static ProductionRecipe forProduct(String item)
    {
        for (ProductionRecipe recipe : ProductionRecipe.ALL)
            if (SupplyLedger.key(recipe.name).equals(SupplyLedger.key(item))) return recipe;
        return null;
    }

    public static int batchesForShortage(ProductionRecipe recipe, long units)
    {
        if (units < 1) return 1;
        long count = recipe.doses > 0 ? units / recipe.doses + (units % recipe.doses == 0 ? 0 : 1) : units;
        return (int) Math.min(MAX_BATCH, count);
    }

    public static int batchesForLevel(AccountSnapshot snapshot, ProductionRecipe recipe, int targetLevel)
    {
        if (targetLevel < 1 || targetLevel > 99) throw new IllegalArgumentException("Choose a level from 1 to 99.");
        AccountSnapshot.SkillSnapshot skill = snapshot == null ? null : snapshot.skills.get(recipe.skill.toLowerCase(Locale.ROOT));
        if (skill == null || skill.experience < 0) throw new IllegalStateException("Refresh your account to read current XP.");
        double remaining = Experience.getXpForLevel(targetLevel) - skill.experience;
        return remaining <= 0 ? 0 : (int) Math.ceil(remaining / recipe.xp);
    }
}

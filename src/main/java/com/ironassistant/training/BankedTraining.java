package com.ironassistant.training;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.production.ProductionPlanner;
import com.ironassistant.production.ProductionRecipe;
import com.ironassistant.supplies.SupplyLedger;
import com.ironassistant.supplies.SupplyPlan;
import java.util.*;
import net.runelite.api.Experience;

/** A reproducible training order over one shared stock pool. No generated items or real reservations. */
public final class BankedTraining
{
    public static final String AUTO = "auto";
    private BankedTraining() { }

    public static final class Step
    {
        public final ProductionRecipe recipe;
        public final int batches, fromLevel, toLevel;
        public final double xp;
        public final Map<String, Long> ingredients;
        Step(ProductionRecipe recipe, int batches, int fromLevel, int toLevel, double xp, Map<String, Long> ingredients)
        {
            this.recipe = recipe; this.batches = batches; this.fromLevel = fromLevel; this.toLevel = toLevel;
            this.xp = xp; this.ingredients = Collections.unmodifiableMap(new LinkedHashMap<>(ingredients));
        }
        @Override public String toString() { return batches + " × " + recipe.name; }
    }

    public static final class Opportunity
    {
        public final ProductionRecipe recipe;
        public final long primary;
        public final Map<String, Long> missing;
        public final String gate;
        Opportunity(ProductionRecipe recipe, long primary, Map<String, Long> missing, String gate)
        {
            this.recipe = recipe; this.primary = primary;
            this.missing = Collections.unmodifiableMap(missing); this.gate = gate;
        }
        @Override public String toString() { return recipe.name; }
    }

    public static final class Forecast
    {
        public final String skill, priority;
        public final boolean includeGroup, respectBudgets, completeScan;
        public int currentLevel, projectedLevel;
        public long currentXp;
        public double gainedXp;
        public String blocked = "";
        public boolean limited, xpCapped;
        private final List<Step> mutableSteps = new ArrayList<>();
        private final List<Opportunity> mutableOpportunities = new ArrayList<>();
        public final List<Step> steps = Collections.unmodifiableList(mutableSteps);
        public final List<Opportunity> opportunities = Collections.unmodifiableList(mutableOpportunities);
        private final Map<String, Long> mutableReserved = new LinkedHashMap<>();
        public final Map<String, Long> reserved = Collections.unmodifiableMap(mutableReserved);
        Forecast(String skill, String priority, boolean group, boolean budgets, boolean complete)
        { this.skill = skill; this.priority = priority; includeGroup = group; respectBudgets = budgets; completeScan = complete; }
        public long xpToNextLevel()
        { return projectedLevel >= 99 ? 0 : Math.max(0, (long)Math.ceil(Experience.getXpForLevel(projectedLevel + 1) - currentXp - gainedXp)); }
    }

    public static Forecast calculate(AccountSnapshot account, SupplyPlan budgets, String skill, String priority,
                                     boolean includeGroup, boolean respectBudgets)
    {
        if (!"Herblore".equals(skill) && !"Crafting".equals(skill)) throw new IllegalArgumentException("Choose Herblore or Crafting.");
        if (priority == null) priority = AUTO;
        final String preferred = priority;
        List<ProductionRecipe> recipes = new ArrayList<>();
        for (ProductionRecipe recipe : ProductionRecipe.ALL) if (skill.equals(recipe.skill)) recipes.add(recipe);
        if (!AUTO.equals(priority) && recipes.stream().noneMatch(r -> preferred.equals(r.id)))
            throw new IllegalArgumentException("Choose a recipe for this skill.");
        recipes.sort(Comparator.comparing((ProductionRecipe r) -> !r.id.equals(preferred))
            .thenComparing(Comparator.comparingDouble((ProductionRecipe r) -> r.xp).reversed()).thenComparing(r -> r.id));
        Forecast result = new Forecast(skill, priority, includeGroup, respectBudgets, SupplyLedger.hasCompleteScan(account, includeGroup));
        AccountSnapshot.SkillSnapshot level = account == null || account.skills == null ? null : account.skills.get(skill.toLowerCase(Locale.ROOT));
        if (level == null || level.level < 1 || level.level > 99 || level.experience < 0)
        { result.blocked = "Refresh your account to read " + skill + " XP."; return result; }
        if (levelForXp(level.experience) != level.level)
        { result.blocked = "Level and XP are still updating. Refresh your account."; return result; }
        result.currentLevel = result.projectedLevel = level.level; result.currentXp = level.experience;
        if ("Herblore".equals(skill) && (account.quests == null || account.quests.finished == null
            || account.quests.finished.stream().noneMatch(q -> "Druidic Ritual".equalsIgnoreCase(q))))
        { result.blocked = "Complete Druidic Ritual before training Herblore."; return result; }

        Map<String, Long> stock = new LinkedHashMap<>(SupplyLedger.stock(account, includeGroup));
        Set<String> relevant = new HashSet<>();
        for (ProductionRecipe recipe : recipes)
        {
            for (String item : new String[]{recipe.herb, recipe.grimy, recipe.unfinished, recipe.secondary, recipe.doses > 0 ? "Vial of water" : null})
                if (item != null) relevant.add(SupplyLedger.key(item));
        }
        if (respectBudgets && budgets != null && budgets.goals != null)
            for (SupplyPlan.Goal goal : budgets.goals)
            {
                if (goal == null || goal.items == null) continue;
                for (Map.Entry<String, Long> item : goal.items.entrySet())
                    if (item.getValue() != null && item.getValue() > 0 && relevant.contains(SupplyLedger.key(item.getKey())))
                        result.mutableReserved.merge(SupplyLedger.key(item.getKey()), item.getValue(), Long::sum);
            }
        result.mutableReserved.forEach((item, quantity) -> stock.computeIfPresent(item, (k, owned) -> Math.max(0, owned - quantity)));
        Map<String, Integer> made = new HashMap<>();
        double xp = level.experience;
        while (true)
        {
            if (xp >= 200_000_000) { result.xpCapped = true; break; }
            int current = levelForXp(xp);
            ProductionRecipe chosen = null;
            long count = 0;
            for (ProductionRecipe recipe : recipes)
            {
                long possible = capacity(recipe, stock);
                if (possible > 0 && made.getOrDefault(recipe.id, 0) == ProductionPlanner.MAX_BATCH) result.limited = true;
                if (recipe.level > current || (recipe.tool != null && quantity(stock, recipe.tool) < 1)) continue;
                possible = Math.min(possible, ProductionPlanner.MAX_BATCH - made.getOrDefault(recipe.id, 0));
                if (possible > 0) { chosen = recipe; count = possible; break; }
            }
            if (chosen == null) break;
            // Stop at an unlock before choosing the next batch; a better/new preferred recipe may now be usable.
            int next = 100;
            for (ProductionRecipe recipe : recipes)
                if (recipe.level > current && capacity(recipe, stock) > 0 && (recipe.tool == null || quantity(stock, recipe.tool) > 0)
                    && made.getOrDefault(recipe.id, 0) < ProductionPlanner.MAX_BATCH) next = Math.min(next, recipe.level);
            if (next <= 99) count = Math.min(count, Math.max(1, (long)Math.ceil((Experience.getXpForLevel(next) - xp) / chosen.xp)));
            count = Math.min(count, Math.max(1, (long)Math.ceil((200_000_000 - xp) / chosen.xp)));
            int batches = (int) count;
            Map<String, Long> used = consume(chosen, batches, stock);
            double earned = Math.min(chosen.xp * batches, 200_000_000 - xp);
            xp += earned;
            int toLevel = levelForXp(xp);
            // Combine adjacent runs of the same product; non-adjacent steps retain the unlock order.
            if (!result.mutableSteps.isEmpty() && result.mutableSteps.get(result.mutableSteps.size() - 1).recipe == chosen)
            {
                Step previous = result.mutableSteps.remove(result.mutableSteps.size() - 1);
                Map<String, Long> merged = new LinkedHashMap<>(previous.ingredients);
                used.forEach((name, amount) -> merged.merge(name, amount, Long::sum));
                result.mutableSteps.add(new Step(chosen, previous.batches + batches, previous.fromLevel, toLevel, previous.xp + earned, merged));
            }
            else result.mutableSteps.add(new Step(chosen, batches, current, toLevel, earned, used));
            made.merge(chosen.id, batches, Integer::sum);
        }
        result.gainedXp = xp - result.currentXp; result.projectedLevel = levelForXp(xp);
        for (ProductionRecipe recipe : recipes)
        {
            long primary = recipe.doses == 0 ? quantity(stock, recipe.secondary)
                : quantity(stock, recipe.herb) + quantity(stock, recipe.grimy) + quantity(stock, recipe.unfinished);
            if (primary < 1) continue;
            Map<String, Long> missing = new LinkedHashMap<>();
            if (recipe.doses > 0)
            {
                shortage(missing, recipe.secondary, primary, stock);
                shortage(missing, "Vial of water", primary - quantity(stock, recipe.unfinished), stock);
            }
            if (recipe.tool != null) shortage(missing, recipe.tool, 1, stock);
            String gate = result.xpCapped ? "200m XP cap reached" : recipe.level > result.projectedLevel ? "Needs " + recipe.level + " " + recipe.skill : "";
            result.mutableOpportunities.add(new Opportunity(recipe, primary, missing, gate));
        }
        result.mutableOpportunities.sort(Comparator.comparing(o -> o.recipe.level > result.projectedLevel));
        return result;
    }

    private static int levelForXp(double xp)
    {
        int level = 1; while (level < 99 && xp >= Experience.getXpForLevel(level + 1)) level++; return level;
    }
    private static long quantity(Map<String, Long> stock, String name) { return stock.getOrDefault(SupplyLedger.key(name), 0L); }
    private static long capacity(ProductionRecipe recipe, Map<String, Long> stock)
    {
        long secondary = quantity(stock, recipe.secondary);
        if (recipe.doses == 0) return secondary;
        return Math.min(secondary, quantity(stock, recipe.unfinished)
            + Math.min(quantity(stock, recipe.herb) + quantity(stock, recipe.grimy), quantity(stock, "Vial of water")));
    }
    private static void shortage(Map<String, Long> missing, String name, long need, Map<String, Long> stock)
    { long gap = Math.max(0, need - quantity(stock, name)); if (gap > 0) missing.put(name, gap); }
    private static void take(Map<String, Long> stock, Map<String, Long> used, String name, long count)
    {
        if (count == 0) return;
        String key = SupplyLedger.key(name);
        if (count < 0 || quantity(stock, name) < count) throw new IllegalStateException("Training allocation exceeds stock.");
        stock.put(key, quantity(stock, name) - count); used.merge(name, count, Long::sum);
    }
    private static Map<String, Long> consume(ProductionRecipe recipe, int count, Map<String, Long> stock)
    {
        Map<String, Long> used = new LinkedHashMap<>();
        if (recipe.doses > 0)
        {
            long unfinished = Math.min(count, quantity(stock, recipe.unfinished)); take(stock, used, recipe.unfinished, unfinished);
            long raw = count - unfinished;
            long clean = Math.min(raw, quantity(stock, recipe.herb)); take(stock, used, recipe.herb, clean);
            take(stock, used, recipe.grimy, raw - clean); take(stock, used, "Vial of water", raw);
        }
        take(stock, used, recipe.secondary, count); return used;
    }
}

package com.ironassistant.production;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import com.ironassistant.supplies.SupplyPlan;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.Experience;
import net.runelite.client.plugins.skillcalculator.skills.CraftingAction;
import net.runelite.client.plugins.skillcalculator.skills.HerbloreAction;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProductionPlannerTest
{
    private final AccountSnapshot snapshot = new AccountSnapshot();
    private final SupplyPlan budgets = new SupplyPlan();
    public ProductionPlannerTest()
    {
        snapshot.bank = new ContainerSnapshot("bank", "2026-09-25T00:00:00Z");
        snapshot.quests.finished.add("Druidic Ritual");
        snapshot.skills.put("herblore", new AccountSnapshot.SkillSnapshot(81, 90, Experience.getXpForLevel(81)));
        snapshot.skills.put("crafting", new AccountSnapshot.SkillSnapshot(87, 87, Experience.getXpForLevel(87)));
    }
    private void stock(String name, int count) { snapshot.bank.items.add(new ItemStackSnapshot(0, 1, name, count)); }
    private ProductionPlan plan(String id, int count) { return ProductionPlanner.calculate(snapshot, budgets, ProductionRecipe.find(id), count, false, true); }
    private ProductionPlan.Material material(ProductionPlan plan, String name)
    {
        return plan.materials.stream().filter(m -> m.name.equals(name)).findFirst().orElse(null);
    }
    private void budget(String item, long quantity)
    {
        SupplyPlan.Goal goal = new SupplyPlan.Goal("other" + budgets.goals.size(), "Other goal");
        goal.items.put(item, quantity); budgets.goals.add(goal);
    }

    @Test public void unfinishedPotionsUseNoAdditionalHerbsOrVials()
    {
        stock("Ranarr potion (unf)", 20); stock("Snape grass", 20);
        ProductionPlan p = plan("prayer", 20);
        assertEquals(20, p.ready()); assertEquals(1750, p.batchXp, 0.001);
        assertEquals("20 potions · 60 doses", p.outputLabel());
        assertNull(material(p, "Vial of water")); assertEquals(2, p.materials.size());
    }

    @Test public void mixedHerbsAndUnfinishedPotionsRespectTheLimitingIngredient()
    {
        stock("Ranarr potion (unf)", 5); stock("Ranarr weed", 6); stock("Grimy ranarr weed", 4);
        stock("Vial of water", 7); stock("Snape grass", 20);
        ProductionPlan p = plan("prayer", 20);
        assertEquals(12, p.ready()); assertEquals(4, p.grimyToClean);
        assertEquals(15, material(p, "Vial of water").needed);
        assertEquals(8, material(p, "Vial of water").missing());
        assertEquals(5, material(p, "Ranarr weed / grimy").missing());
        assertEquals(1750, p.batchXp, 0.001); // Explicit full-batch XP, not a false ready-stock total.
    }

    @Test public void everySupplyBudgetIsDeductedAndOverBudgetedVariantsCannotConsumeAlternatives()
    {
        stock("Ranarr weed", 1); stock("Grimy ranarr weed", 10); stock("Vial of water", 20); stock("Snape grass", 20);
        budget("Ranarr weed", 5); budget("Snape grass", 3); budget("Snape grass", 9);
        ProductionPlan p = plan("prayer", 10);
        assertEquals(8, p.ready());
        assertEquals(10, material(p, "Ranarr weed / grimy").available);
        assertEquals(12, material(p, "Snape grass").budgeted);
        assertEquals(10, ProductionPlanner.calculate(snapshot, budgets, ProductionRecipe.find("prayer"), 10, false, false).ready());
        assertEquals(3, budgets.goals.size()); // Calculation never edits budgets or observed stock.
        assertEquals(1, snapshot.bank.items.get(0).quantity);
    }

    @Test public void exactNamesDoNotCountSeedsFinishedPotionsOrEmptyPlaceholderQuantities()
    {
        stock("Ranarr seed", 500); stock("Prayer potion(4)", 50); stock("Ranarr weed", 0);
        stock("Vial of water", 20); stock("Snape grass", 20);
        assertEquals(0, plan("prayer", 10).ready());
        assertEquals(10, material(plan("prayer", 10), "Ranarr weed / grimy").missing());
    }

    @Test public void groupStockIsOptInAndItsOwnScanMustBePresent()
    {
        stock("Ranarr potion (unf)", 3); stock("Snape grass", 10);
        snapshot.groupStorage = new ContainerSnapshot("group", "2026-09-25T00:00:00Z");
        snapshot.groupStorage.items.add(new ItemStackSnapshot(0, 2, "Ranarr potion (unf)", 7));
        assertEquals(3, plan("prayer", 10).ready());
        ProductionPlan shared = ProductionPlanner.calculate(snapshot, budgets, ProductionRecipe.find("prayer"), 10, true, true);
        assertEquals(10, shared.ready()); assertEquals(3, shared.personalCapacity); assertTrue(shared.completeScan);
        snapshot.groupStorage = null;
        assertFalse(ProductionPlanner.calculate(snapshot, budgets, ProductionRecipe.find("prayer"), 10, true, true).completeScan);
        snapshot.bank = null;
        snapshot.inventory.add(new ItemStackSnapshot(0, 2, "Ranarr potion (unf)", 2));
        snapshot.inventory.add(new ItemStackSnapshot(1, 3, "Snape grass", 2));
        assertEquals(2, plan("prayer", 5).ready()); assertFalse(plan("prayer", 5).completeScan);
    }

    @Test public void boostedLevelsNeverUnlockRecipesAndQuestCompletionIsRequired()
    {
        stock("Ranarr potion (unf)", 10); stock("Snape grass", 10);
        snapshot.skills.get("herblore").level = 37;
        assertEquals(0, plan("prayer", 10).ready());
        assertTrue(plan("prayer", 10).requirements.contains("Need 38 Herblore"));
        snapshot.skills.get("herblore").level = 38;
        snapshot.quests.finished.clear();
        assertEquals(0, plan("prayer", 10).ready());
        assertTrue(plan("prayer", 10).requirements.contains("Druidic Ritual must be complete"));
    }

    @Test public void glassblowingNeedsOneReusablePipeAndNeverConsumesOnePerItem()
    {
        stock("Molten glass", 200);
        assertEquals(0, plan("unpowered_orb", 100).ready());
        stock("Glassblowing pipe", 1); budget("Glassblowing pipe", 1);
        ProductionPlan p = plan("unpowered_orb", 100);
        assertEquals(100, p.ready()); assertEquals(5250, p.batchXp, 0.001);
        assertEquals(1, material(p, "Glassblowing pipe").needed);
        assertEquals(0, material(p, "Glassblowing pipe").missing());
    }

    @Test public void planningALevelRoundsUpByWholeActionsAndDoesNotForecastVirtualLevels()
    {
        snapshot.skills.get("crafting").experience = Experience.getXpForLevel(88) - 71;
        assertEquals(2, ProductionPlanner.batchesForLevel(snapshot, ProductionRecipe.find("light_orb"), 88));
        assertEquals(88, plan("light_orb", 2).projectedLevel);
        assertEquals(0, ProductionPlanner.batchesForLevel(snapshot, ProductionRecipe.find("light_orb"), 80));
        assertEquals(99, plan("light_orb", 1_000_000).projectedLevel);
        snapshot.skills.clear();
        assertEquals(0, plan("light_orb", 1).projectedLevel);
    }

    @Test public void potionShortagesUseDosesAndAlwaysRoundUp()
    {
        ProductionRecipe recipe = ProductionPlanner.forProduct("Prayer potion(4)");
        assertEquals("prayer", recipe.id);
        assertEquals(4, ProductionPlanner.batchesForShortage(recipe, 10));
        assertEquals(3, ProductionPlanner.batchesForShortage(recipe, 9));
        assertNull(ProductionPlanner.forProduct("Stamina potion"));
        assertEquals(1_000_000, ProductionPlanner.batchesForShortage(recipe, Long.MAX_VALUE));
    }

    @Test public void notesFitSessionLimitsAndEachRecipeOptionIsIndependent()
    {
        stock("Lantadyme", 100); stock("Vial of water", 100); stock("Dragon scale dust", 100); stock("Potato cactus", 100);
        assertEquals(100, plan("antifire", 100).ready());
        assertEquals(100, plan("magic", 100).ready());
        assertEquals(100, snapshot.bank.items.get(0).quantity);
        assertTrue(plan("magic", 1_000_000).sessionNote().length() <= 240);
    }

    @Test public void invalidBatchSizesFailBeforeCalculation()
    {
        for (int n : new int[]{-1, 0, 1_000_001})
        {
            try { plan("prayer", n); fail(); } catch (IllegalArgumentException expected) { }
        }
    }

    @Test public void catalogueLevelsAndXpMatchRuneLiteSkillCalculatorData()
    {
        Map<String, HerbloreAction> herbs = new HashMap<>();
        herbs.put("attack", HerbloreAction.ATTACK_POTION_3); herbs.put("antipoison", HerbloreAction.ANTIPOISON_3);
        herbs.put("strength", HerbloreAction.STRENGTH_POTION_3); herbs.put("energy", HerbloreAction.ENERGY_POTION_3);
        herbs.put("prayer", HerbloreAction.PRAYER_POTION_3); herbs.put("super_attack", HerbloreAction.SUPER_ATTACK_3);
        herbs.put("super_energy", HerbloreAction.SUPER_ENERGY_3); herbs.put("super_strength", HerbloreAction.SUPER_STRENGTH_3);
        herbs.put("super_restore", HerbloreAction.SUPER_RESTORE_3); herbs.put("super_defence", HerbloreAction.SUPER_DEFENCE_3);
        herbs.put("antifire", HerbloreAction.ANTIFIRE_POTION_3); herbs.put("ranging", HerbloreAction.RANGING_POTION_3);
        herbs.put("magic", HerbloreAction.MAGIC_POTION_3); herbs.put("saradomin_brew", HerbloreAction.SARADOMIN_BREW_3);
        Map<String, CraftingAction> glass = new HashMap<>();
        glass.put("beer_glass", CraftingAction.BEER_GLASS); glass.put("candle_lantern", CraftingAction.EMPTY_CANDLE_LANTERN);
        glass.put("oil_lamp", CraftingAction.EMPTY_OIL_LAMP); glass.put("vial", CraftingAction.VIAL);
        glass.put("fishbowl", CraftingAction.FISHBOWL); glass.put("unpowered_orb", CraftingAction.UNPOWERED_ORB);
        glass.put("lantern_lens", CraftingAction.LANTERN_LENS); glass.put("light_orb", CraftingAction.LIGHT_ORB);
        assertEquals(herbs.size() + glass.size(), ProductionRecipe.ALL.size());
        for (ProductionRecipe recipe : ProductionRecipe.ALL)
        {
            if (herbs.containsKey(recipe.id))
            {
                assertEquals(recipe.id, herbs.get(recipe.id).getLevel(), recipe.level);
                assertEquals(recipe.id, herbs.get(recipe.id).getXp(), recipe.xp, 0.001);
            }
            else
            {
                assertEquals(recipe.id, glass.get(recipe.id).getLevel(), recipe.level);
                assertEquals(recipe.id, glass.get(recipe.id).getXp(), recipe.xp, 0.001);
            }
        }
    }
}

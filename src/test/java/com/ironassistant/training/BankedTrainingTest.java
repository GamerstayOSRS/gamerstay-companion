package com.ironassistant.training;

import com.ironassistant.model.*;
import com.ironassistant.supplies.*;
import com.ironassistant.production.ProductionPlanner;
import net.runelite.api.Experience;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class BankedTrainingTest
{
    private final AccountSnapshot account = new AccountSnapshot();
    private final SupplyPlan budgets = new SupplyPlan();
    public BankedTrainingTest()
    {
        account.bank = new ContainerSnapshot("bank", "2026-09-27T17:00:00Z");
        account.quests.finished.add("Druidic Ritual"); level("Herblore", 80); level("Crafting", 80);
    }
    private void level(String skill, int level) { xp(skill, level, Experience.getXpForLevel(level)); }
    private void xp(String skill, int level, int xp) { account.skills.put(skill.toLowerCase(Locale.ROOT), new AccountSnapshot.SkillSnapshot(level, level, xp)); }
    private void stock(String item, int count) { account.bank.items.add(new ItemStackSnapshot(0, 1, item, count)); }
    private void reserve(String item, long count) { SupplyPlan.Goal g = new SupplyPlan.Goal("goal"+budgets.goals.size(), "Goal");g.items.put(item,count);budgets.goals.add(g); }
    private BankedTraining.Forecast plan(String skill) { return BankedTraining.calculate(account,budgets,skill,"auto",false,true); }
    private long batches(BankedTraining.Forecast p,String recipe) { return p.steps.stream().filter(s->s.recipe.id.equals(recipe)).mapToLong(s->s.batches).sum(); }
    private long used(BankedTraining.Forecast p,String item) { return p.steps.stream().mapToLong(s->s.ingredients.getOrDefault(item,0L)).sum(); }

    @Test public void sharedLantadymeIsNeverSpentTwice()
    {
        stock("Lantadyme",100);stock("Vial of water",100);stock("Potato cactus",100);stock("Dragon scale dust",100);
        BankedTraining.Forecast p=plan("Herblore");assertEquals(100,batches(p,"magic"));assertEquals(0,batches(p,"antifire"));assertEquals(17250,p.gainedXp,0);
    }
    @Test public void priorityChangesAllocationWithoutIncreasingStock()
    {
        stock("Lantadyme",100);stock("Vial of water",100);stock("Potato cactus",100);stock("Dragon scale dust",100);
        BankedTraining.Forecast p=BankedTraining.calculate(account,budgets,"Herblore","antifire",false,true);
        assertEquals(100,batches(p,"antifire"));assertEquals(0,batches(p,"magic"));assertEquals(15750,p.gainedXp,0);
    }
    @Test public void sharedSecondariesAndVialsAreAllocatedAcrossHerbs()
    {
        stock("Guam leaf",100);stock("Irit leaf",100);stock("Eye of newt",120);stock("Vial of water",110);
        BankedTraining.Forecast p=plan("Herblore");assertEquals(100,batches(p,"super_attack"));assertEquals(10,batches(p,"attack"));
        assertEquals(110,used(p,"Eye of newt"));assertEquals(110,used(p,"Vial of water"));
    }
    @Test public void unfinishedThenCleanThenGrimyUsesOnlyRequiredVials()
    {
        stock("Ranarr potion (unf)",4);stock("Ranarr weed",5);stock("Grimy ranarr weed",6);stock("Vial of water",8);stock("Snape grass",20);
        BankedTraining.Forecast p=plan("Herblore");assertEquals(12,batches(p,"prayer"));assertEquals(4,used(p,"Ranarr potion (unf)"));
        assertEquals(5,used(p,"Ranarr weed"));assertEquals(3,used(p,"Grimy ranarr weed"));assertEquals(8,used(p,"Vial of water"));assertEquals(1050,p.gainedXp,0);
    }
    @Test public void glassSwitchesRecipeAtNewLevelWithoutCountingItTwice()
    {
        xp("Crafting",48,Experience.getXpForLevel(49)-100);stock("Molten glass",10);stock("Glassblowing pipe",1);
        BankedTraining.Forecast p=plan("Crafting");assertEquals(2,p.steps.size());assertEquals(2,batches(p,"unpowered_orb"));assertEquals(8,batches(p,"lantern_lens"));
        assertEquals(10,used(p,"Molten glass"));assertEquals(545,p.gainedXp,0);assertEquals(49,p.projectedLevel);
    }
    @Test public void glassPreferenceCanKeepUsefulOrbsAfterLevelUnlock()
    {
        xp("Crafting",48,Experience.getXpForLevel(49)-100);stock("Molten glass",10);stock("Glassblowing pipe",1);
        BankedTraining.Forecast p=BankedTraining.calculate(account,budgets,"Crafting","unpowered_orb",false,true);
        assertEquals(1,p.steps.size());assertEquals(10,batches(p,"unpowered_orb"));assertEquals(525,p.gainedXp,0);
    }
    @Test public void futurePreferredRecipeRequiresEarlierTraining()
    {
        xp("Herblore",44,Experience.getXpForLevel(45)-30);stock("Ranarr potion (unf)",3);stock("Snape grass",3);
        stock("Irit potion (unf)",4);stock("Eye of newt",4);
        BankedTraining.Forecast p=BankedTraining.calculate(account,budgets,"Herblore","super_attack",false,true);
        assertEquals("prayer",p.steps.get(0).recipe.id);assertEquals(1,p.steps.get(0).batches);
        assertEquals("super_attack",p.steps.get(1).recipe.id);assertEquals(45,p.steps.get(1).fromLevel);
        assertEquals(3,batches(p,"prayer"));assertEquals(4,batches(p,"super_attack"));
    }
    @Test public void cannotUseLockedSuppliesToBootstrapTheirOwnLevel()
    {
        level("Herblore",37);stock("Ranarr potion (unf)",100);stock("Snape grass",100);
        BankedTraining.Forecast p=plan("Herblore");assertTrue(p.steps.isEmpty());assertEquals(0,p.gainedXp,0);
        assertEquals("Needs 38 Herblore",p.opportunities.get(0).gate);
    }
    @Test public void budgetsProtectEverySharedIngredientOnce()
    {
        stock("Ranarr weed",100);stock("Snape grass",100);stock("Vial of water",100);reserve("Ranarr weed",20);reserve("Snape grass",30);reserve("Vial of water",40);
        BankedTraining.Forecast p=plan("Herblore");assertEquals(60,batches(p,"prayer"));assertEquals(3,p.reserved.size());
        assertEquals(100,batches(BankedTraining.calculate(account,budgets,"Herblore","auto",false,false),"prayer"));
    }
    @Test public void overBudgetNeverMakesNegativeStock()
    {
        stock("Molten glass",10);stock("Glassblowing pipe",1);reserve("Molten glass",100);
        assertTrue(plan("Crafting").steps.isEmpty());
    }
    @Test public void sharedStorageIsExplicitlyOptIn()
    {
        stock("Snape grass",5);account.groupStorage=new ContainerSnapshot();account.groupStorage.items.add(new ItemStackSnapshot(0,1,"Ranarr potion (unf)",5));
        assertEquals(0,batches(plan("Herblore"),"prayer"));
        assertEquals(5,batches(BankedTraining.calculate(account,budgets,"Herblore","auto",true,true),"prayer"));
    }
    @Test public void missingSecondaryIsShownAgainstRemainingPrimaryOnly()
    {
        stock("Ranarr potion (unf)",10);stock("Snape grass",4);
        BankedTraining.Forecast p=plan("Herblore");assertEquals(4,batches(p,"prayer"));
        BankedTraining.Opportunity o=p.opportunities.get(0);assertEquals(6,o.primary);assertEquals(Long.valueOf(6),o.missing.get("Snape grass"));assertFalse(o.missing.containsKey("Vial of water"));
    }
    @Test public void pipeIsRequiredButNeverConsumedOrBlockedByBudgets()
    {
        stock("Molten glass",10);assertTrue(plan("Crafting").steps.isEmpty());stock("Glassblowing pipe",1);reserve("Glassblowing pipe",1);
        BankedTraining.Forecast p=plan("Crafting");assertEquals(10,used(p,"Molten glass"));assertEquals(0,used(p,"Glassblowing pipe"));
    }
    @Test public void questAndUnknownXpFailClosed()
    {
        account.quests.finished.clear();assertTrue(plan("Herblore").blocked.contains("Druidic Ritual"));
        account.skills.clear();assertTrue(plan("Crafting").blocked.contains("Refresh"));
        assertFalse(BankedTraining.calculate(null,budgets,"Crafting","auto",false,true).blocked.isEmpty());
    }
    @Test public void inconsistentXpCannotInventUnlocks()
    {
        xp("Crafting",50,0);stock("Molten glass",10);stock("Glassblowing pipe",1);
        assertTrue(plan("Crafting").blocked.contains("still updating"));assertTrue(plan("Crafting").steps.isEmpty());
    }
    @Test public void itemNamesAreExactAndFinishedPotionsDoNotBecomeXp()
    {
        stock("Prayer potion(4)",100);stock("Ranarr seed",100);stock("Snape grass seed",100);
        assertEquals(0,plan("Herblore").gainedXp,0);
    }
    @Test public void noMutationAndDeterministicOrder()
    {
        stock("Molten glass",15);stock("Glassblowing pipe",1);reserve("Molten glass",2);
        BankedTraining.Forecast a=plan("Crafting"),b=plan("Crafting");
        assertEquals(a.steps.toString(),b.steps.toString());assertEquals(15,account.bank.items.get(0).quantity);assertEquals(Long.valueOf(2),budgets.goals.get(0).items.get("Molten glass"));
    }
    @Test public void largeStocksAreBoundedAndUseSafeArithmetic()
    {
        level("Crafting",99);stock("Molten glass",Integer.MAX_VALUE);stock("Glassblowing pipe",1);
        BankedTraining.Forecast p=plan("Crafting");assertTrue(p.limited);assertEquals(99,p.projectedLevel);
        assertTrue(p.steps.stream().allMatch(s->s.batches<=ProductionPlanner.MAX_BATCH));assertTrue(p.gainedXp>0);
    }
    @Test public void xpCapStopsConsumptionAndClipsTheLastActionsXp()
    {
        xp("Crafting",99,199_999_990);stock("Molten glass",100);stock("Glassblowing pipe",1);
        BankedTraining.Forecast p=plan("Crafting");assertTrue(p.xpCapped);assertEquals(10,p.gainedXp,0);assertEquals(1,used(p,"Molten glass"));
        assertEquals(10,p.steps.get(0).xp,0);
        xp("Crafting",99,200_000_000);assertTrue(plan("Crafting").steps.isEmpty());
    }

    @Test public void missingBankStillUsesObservedInventoryWithAnIncompleteLabel()
    {
        account.bank=null;account.inventory.add(new ItemStackSnapshot(0,1,"Molten glass",2));account.equipment.add(new ItemStackSnapshot(0,2,"Glassblowing pipe",1));
        BankedTraining.Forecast p=plan("Crafting");assertFalse(p.completeScan);assertEquals(2,used(p,"Molten glass"));
    }
    @Test public void crossSkillPriorityIsRejected()
    {
        try { BankedTraining.calculate(account,budgets,"Crafting","prayer",false,true);fail(); }catch(IllegalArgumentException expected){}
    }
}

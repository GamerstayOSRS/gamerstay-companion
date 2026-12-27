package com.ironassistant.slayer;

import com.ironassistant.model.*;
import com.ironassistant.tasks.*;
import java.util.*;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class SlayerSpellPlannerTest
{
    private final SlayerSpellPlanner planner = new SlayerSpellPlanner();
    private AccountSnapshot account(int magic)
    {
        AccountSnapshot a = new AccountSnapshot(); a.spellbook = 0;
        for (String skill : new String[]{"magic", "attack", "strength", "defence", "ranged", "slayer"})
            a.skills.put(skill, new AccountSnapshot.SkillSnapshot(magic, magic, 0));
        a.bank = new ContainerSnapshot("bank", "2026-09-26T00:00:00Z"); return a;
    }
    private void rune(AccountSnapshot a, int id, int count) { a.bank.items.add(new ItemStackSnapshot(0, id, "Rune", count)); }
    private SlayerSpellPlanner.Advice blue(AccountSnapshot a, String weapon)
    { return planner.advise(a, "blue dragons", SlayerTarget.find("blue dragons", null), weapon); }

    @Test public void waterWaveUsesUnlockedSameTierDamageAndOnlySelectedStaffSuppliesRunes()
    {
        AccountSnapshot a = account(67); rune(a, 556, 100); rune(a, 565, 10);
        a.bank.items.add(new ItemStackSnapshot(1, 1383, "Staff of water", 1));
        SlayerSpellPlanner.Advice advice = blue(a, "Staff of water");
        assertEquals("Water Wave", advice.spell); assertEquals(18, advice.baseMax);
        assertEquals(50, advice.elementBonus); assertEquals(10, advice.stockCasts);
        assertEquals(0, advice.carriedCasts); assertTrue(advice.eligible);
        assertFalse(blue(a, "Ancient staff").eligible); // an unselected staff in the bank supplies nothing
        a.skills.put("magic", new AccountSnapshot.SkillSnapshot(75, 75, 0));
        assertEquals(20, blue(a, "Staff of water").baseMax);
    }
    @Test public void aFundedLowerTierBeatsAnUnfundedUnlockedTier()
    {
        AccountSnapshot a = account(99); rune(a, 556, 300); rune(a, 560, 7);
        SlayerSpellPlanner.Advice advice = blue(a, "Staff of water");
        assertEquals("Water Blast", advice.spell); assertEquals(7, advice.stockCasts);
        assertTrue(advice.text.contains("Water Surge")); assertTrue(advice.text.contains("not observed"));
    }
    @Test public void wrongOrUnknownBookNeverClaimsStandardSpellReadiness()
    {
        AccountSnapshot a = account(80); rune(a, 556, 300); rune(a, 565, 100);
        a.spellbook = null; assertFalse(blue(a, "Staff of water").eligible);
        a.spellbook = 2; assertTrue(blue(a, "Staff of water").text.contains("Lunar"));
        a.spellbook = 3; assertFalse(blue(a, "Staff of water").eligible);
    }
    @Test public void combinationRunesSupplyBothElementsWithoutInventingExtraCasts()
    {
        AccountSnapshot a = account(67); rune(a, 4695, 14); rune(a, 565, 100);
        SlayerSpellPlanner.Advice advice = blue(a, "Ancient staff");
        assertEquals(2, advice.stockCasts); // 7 mist per cast satisfies both 7 water and 5 air
        assertTrue(SlayerSpellPlanner.infinite("Mystic steam staff", "water"));
        assertTrue(SlayerSpellPlanner.infinite("Mystic steam staff", "fire"));
        assertFalse(SlayerSpellPlanner.infinite("Mystic steam staff", "air"));
    }
    @Test public void notesAndGroupStorageDoNotBecomeCastableLooseRunes()
    {
        AccountSnapshot a = account(67); rune(a, 556, 100);
        a.inventory.add(new ItemStackSnapshot(0, 566, "Blood rune", 100)); // noted ID
        a.groupStorage = new ContainerSnapshot(); a.groupStorage.items.add(new ItemStackSnapshot(0, 565, "Blood rune", 100));
        assertEquals(0, blue(a, "Staff of water").stockCasts);
        a.inventory.add(new ItemStackSnapshot(1, 565, "Blood rune", 5));
        a.inventory.add(new ItemStackSnapshot(2, 556, "Air rune", 25));
        assertEquals(5, blue(a, "Staff of water").carriedCasts);
    }
    @Test public void drainedMagicCannotUseTheHigherSpellAndBoostsAreNotAssumed()
    {
        AccountSnapshot a = account(67); a.skills.get("magic").boostedLevel = 40;
        rune(a, 556, 100); rune(a, 565, 100); rune(a, 562, 100);
        assertEquals("Water Bolt", blue(a, "Staff of water").spell);
        a.skills.get("magic").boostedLevel = 99;
        assertEquals("Water Wave", blue(a, "Staff of water").spell);
    }
    @Test public void poweredSpellsDoNotGainElementalBonusOrRequireTheStandardBook()
    {
        AccountSnapshot a = account(80); a.spellbook = 2;
        SlayerSpellPlanner.Advice advice = blue(a, "Trident of the seas");
        assertTrue(advice.eligible); assertEquals(0, advice.elementBonus); assertTrue(advice.readiness.contains("charges"));
        assertFalse(blue(a, "Trident of the seas (uncharged)").eligible);
        assertFalse(blue(account(70), "Trident of the seas").eligible);
    }
    @Test public void ibanNeedsItsQuestBookAndRunesAndIsNotAFireSpell()
    {
        AccountSnapshot a = account(70); rune(a, 554, 25); rune(a, 560, 8);
        assertFalse(blue(a, "Iban's staff").eligible);
        a.quests.finished.add("Underground Pass");
        SlayerSpellPlanner.Advice advice = planner.advise(a, "blue dragons", SlayerTarget.find("blue dragons", "14103"), "Iban's staff (u)");
        assertEquals("Iban Blast", advice.spell); assertEquals(5, advice.stockCasts); assertEquals(0, advice.elementBonus);
        a.spellbook = 1; assertFalse(blue(a, "Iban's staff").eligible);
    }
    @Test public void ancientsCheckQuestAndNeverTreatIceAsWaterWeakness()
    {
        AccountSnapshot a = account(70); a.spellbook = 1;
        rune(a, 555, 40); rune(a, 562, 40); rune(a, 560, 20);
        assertFalse(blue(a, "Ancient staff").eligible);
        a.quests.finished.add("Desert Treasure I");
        SlayerSpellPlanner.Advice advice = blue(a, "Ancient staff");
        assertEquals("Ice Burst", advice.spell); assertEquals(10, advice.stockCasts); assertEquals(0, advice.elementBonus);
        assertTrue(advice.text.contains("multicombat"));
    }
    @Test public void leafCreaturesRequireMagicDartEvenWhenOtherSpellsHaveRunes()
    {
        AccountSnapshot a = account(60); rune(a, 558, 40); rune(a, 560, 20);
        SlayerTarget target = SlayerTarget.find("kurasks", null);
        SlayerSpellPlanner.Advice advice = planner.advise(a, "kurasks", target, "Slayer's staff");
        assertEquals("Magic Dart", advice.spell); assertEquals(10, advice.stockCasts);
        assertFalse(planner.advise(a, "kurasks", target, "Staff of water").eligible);
        a.spellbook = 1; assertFalse(planner.advise(a, "kurasks", target, "Slayer's staff").eligible);
    }
    @Test public void realWeaponRankingDoesNotRewardAnElementalStaffWithoutAUsableSpell()
    {
        AccountSnapshot a = account(80); a.spellbook = 2;
        a.bank.items.add(new ItemStackSnapshot(0, 1, "Water battlestaff", 1));
        a.bank.items.add(new ItemStackSnapshot(1, 2, "Trident of the seas", 1));
        a.bank.items.add(new ItemStackSnapshot(2, 3, "Anti-dragon shield", 1));
        ItemManager items = mock(ItemManager.class);
        when(items.canonicalize(anyInt())).thenAnswer(i -> i.getArgument(0));
        when(items.getItemStats(1)).thenReturn(new ItemStats(true, 0, 0, ItemEquipmentStats.builder().slot(3).amagic(80).aspeed(4).build()));
        when(items.getItemStats(2)).thenReturn(new ItemStats(true, 0, 0, ItemEquipmentStats.builder().slot(3).amagic(15).aspeed(4).build()));
        CombatLoadout magic = new SlayerTaskService(null, new RecommendationService(), items)
            .buildLoadouts(a, "blue dragons", SlayerTaskProfileRegistry.find("blue dragons")).get(3);
        assertTrue(magic.getGear().stream().anyMatch(g -> g.getItem().equals("Trident of the seas")));
        assertFalse(magic.getGear().stream().anyMatch(g -> g.getItem().equals("Water battlestaff")));
        assertTrue(magic.getAdvice().contains("no") || magic.getAdvice().contains("not"));
    }
    @Test public void noSpellSuppliesCannotWinSuggestedStyleOverACompleteMeleeSetup()
    {
        AccountSnapshot a = account(70); a.skills.put("magic", new AccountSnapshot.SkillSnapshot(99,99,0));
        a.bank.items.add(new ItemStackSnapshot(0, 1, "Dragon scimitar", 1));
        a.bank.items.add(new ItemStackSnapshot(1, 2, "Staff of water", 1));
        a.quests.finished.add("Monkey Madness I");
        List<CombatLoadout> styles = new SlayerTaskService(null, new RecommendationService())
            .buildLoadouts(a, "fire giants", SlayerTaskProfileRegistry.find("fire giants"));
        assertEquals("Melee", styles.get(0).getStyle()); assertTrue(styles.get(3).getReadiness().contains("supplies"));
    }
    @Test public void variantsKeepTheirDistinctElementAndDefenceTypes()
    {
        assertEquals(41, SlayerTarget.ALL.size());
        assertEquals(4501, SlayerTarget.find("Brine rats", null).npcId);
        assertEquals("water", SlayerTarget.find("blue dragons", "265").element);
        assertEquals("fire", SlayerTarget.find("blue dragons", "14103").element);
        assertEquals("", SlayerTarget.find("hellhounds", "3133").element);
        assertEquals("earth", SlayerTarget.find("iron dragons", null).element);
        assertEquals("crush", SlayerTarget.find("gargoyles", null).meleeType());
        assertEquals("heavy", SlayerTarget.find("gargoyles", null).rangedType());
        assertNull(SlayerTarget.find("unknown monsters", null));
    }
    @Test public void targetSelectionIsBoundToTheDisplayedAccountAndAssignment()
    {
        ConfigManager config = mock(ConfigManager.class); when(config.getRSProfileKey()).thenReturn("a");
        when(config.getRSProfileConfiguration("slayer", "taskName")).thenReturn("Blue dragons");
        when(config.getRSProfileConfiguration("slayer", "amount")).thenReturn("40");
        when(config.getRSProfileConfiguration("slayer", "initialAmount")).thenReturn("50");
        when(config.getRSProfileConfiguration("slayer", "streak")).thenReturn("10");
        SlayerTaskService service = new SlayerTaskService(config, new RecommendationService());
        service.selectTarget("a", "current_slayer_task_blue_dragons_10_50", "Blue dragons", "14103");
        verify(config).setConfiguration("ironassistant", "a", "slayerTarget.blue_dragons", "14103");
        try { service.selectTarget("b", "current_slayer_task_blue_dragons_10_50", "Blue dragons", "265"); fail(); }
        catch (IllegalStateException expected) { }
        try { service.selectTarget("a", "current_slayer_task_blue_dragons_9_50", "Blue dragons", "265"); fail(); }
        catch (IllegalStateException expected) { }
        try { service.selectTarget("a", "current_slayer_task_blue_dragons_10_50", "Blue dragons", "999999"); fail(); }
        catch (IllegalArgumentException expected) { }
        verify(config, times(1)).setConfiguration(anyString(), anyString(), anyString(), anyString());
    }

    @Test public void icyBlueDragonsDoNotGuideToTaverleyUnlessRestricted()
    {
        ConfigManager config=mock(ConfigManager.class);
        when(config.getRSProfileConfiguration("slayer","taskName")).thenReturn("Blue dragons");
        when(config.getRSProfileConfiguration("slayer","amount")).thenReturn("40");
        when(config.getRSProfileConfiguration("ironassistant","slayerTarget.blue_dragons")).thenReturn("14103");
        SlayerTaskService service=new SlayerTaskService(config,new RecommendationService());
        TaskMethod method=service.buildCurrentTask(account(70)).getDefaultMethod();
        assertTrue(method.getTitle().contains("Tapoyauik"));
        assertNull(method.getDestination());
        when(config.getRSProfileConfiguration("slayer","taskLocation")).thenReturn("Taverley Dungeon");
        assertTrue(service.buildCurrentTask(account(70)).getDefaultMethod().getTitle().contains("Taverley"));
    }
}

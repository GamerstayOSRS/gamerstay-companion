package com.ironassistant.slayer;

import com.ironassistant.model.*;
import com.ironassistant.tasks.*;
import java.util.List;
import net.runelite.client.game.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.anyInt;

public class SlayerReadinessTest
{
    private AccountSnapshot account(String... names)
    {
        AccountSnapshot s = new AccountSnapshot();
        for (String skill : new String[]{"attack", "strength", "defence", "ranged", "magic", "slayer", "agility", "hunter", "hitpoints"})
            s.skills.put(skill, new AccountSnapshot.SkillSnapshot(80, 80, 0));
        s.quests.finished.add("Roving Elves");
        s.bank = new ContainerSnapshot("bank", "2026-09-24T12:00:00Z");
        int id = 1;
        for (String name : names) s.bank.items.add(new ItemStackSnapshot(id, id++, name, 1));
        return s;
    }
    private CombatLoadout loadout(AccountSnapshot s, String task, String id)
    {
        return new SlayerTaskService(null, new RecommendationService()).buildLoadouts(s, task,
            SlayerTaskProfileRegistry.find(task)).stream().filter(l -> id.equals(l.getId())).findFirst().get();
    }
    private boolean has(CombatLoadout l, String name)
    {
        return l.getGear().stream().anyMatch(g -> name.equalsIgnoreCase(g.getItem()) && g.isOwned());
    }
    @Test public void magicShortbowDoesNotUseDragonArrows()
    {
        CombatLoadout l = loadout(account("Magic shortbow", "Dragon arrow", "Rune arrow"), "bloodvelds", "ranged");
        assertTrue(has(l, "Rune arrow"));
        assertFalse(has(l, "Dragon arrow"));
        assertTrue(SlayerAmmunition.candidates("Magic shortbow (i)", false).contains("amethyst arrow"));
    }
    @Test public void noAmmoSetupCannotWinBestAvailable()
    {
        AccountSnapshot s = account("Rune crossbow", "Dragon scimitar", "Dragon bolts");
        s.skills.put("ranged", new AccountSnapshot.SkillSnapshot(99, 99, 0));
        CombatLoadout ranged = loadout(s, "bloodvelds", "ranged");
        assertTrue(ranged.getReadiness().contains("Missing"));
        assertEquals("Melee", loadout(s, "bloodvelds", "best").getStyle());
    }
    @Test public void leafyTargetsKeepEachStyleAndItsAmmoCompatible()
    {
        AccountSnapshot s = account("Leaf-bladed battleaxe", "Slayer's staff", "Rune crossbow", "Broad bolts", "Dragon bolts", "Abyssal whip");
        assertTrue(has(loadout(s, "kurasks", "melee"), "Leaf-bladed battleaxe"));
        CombatLoadout ranged = loadout(s, "kurasks", "ranged");
        assertTrue(has(ranged, "Rune crossbow"));
        assertTrue(has(ranged, "Broad bolts"));
        assertFalse(has(ranged, "Leaf-bladed battleaxe"));
        assertFalse(has(ranged, "Dragon bolts"));
        CombatLoadout magic = loadout(s, "kurasks", "magic");
        assertTrue(has(magic, "Slayer's staff"));
        assertTrue(magic.getReadiness().contains("spell"));
    }
    @Test public void leafyFallbackChoosesACompleteWeaponAmmoPair()
    {
        AccountSnapshot s = account("Rune crossbow", "Magic shortbow", "Broad arrows");
        CombatLoadout ranged = loadout(s, "kurasks", "ranged");
        assertTrue(has(ranged, "Magic shortbow"));
        assertTrue(has(ranged, "Broad arrows"));
        assertFalse(has(ranged, "Rune crossbow"));
    }

    @Test public void unfinishedWeaponsAndArrowheadsDoNotCountAsEquipment()
    {
        CombatLoadout l = loadout(account("Rune crossbow (u)", "Broad arrowheads"), "bloodvelds", "ranged");
        assertFalse(has(l, "Rune crossbow"));
        assertTrue(l.getReadiness().contains("Missing"));
    }
    @Test public void requiredShieldPreventsTwoHandedFallback()
    {
        CombatLoadout l = loadout(account("Crystal bow", "Rune crossbow", "Broad bolts", "Anti-dragon shield"), "black dragons", "ranged");
        assertTrue(has(l, "Rune crossbow"));
        assertTrue(has(l, "Anti-dragon shield"));
        assertFalse(has(l, "Crystal bow"));
    }
    @Test public void actualStatScorerRejectsUnusableCrystalBowBeforeRanking()
    {
        AccountSnapshot s = account("Crystal bow", "Rune crossbow", "Broad bolts");
        s.skills.put("ranged", new AccountSnapshot.SkillSnapshot(63, 63, 0));
        ItemManager manager = mock(ItemManager.class);
        when(manager.canonicalize(anyInt())).thenAnswer(i -> i.getArgument(0));
        when(manager.getItemStats(1)).thenReturn(new ItemStats(true, 0, 0,
            ItemEquipmentStats.builder().slot(3).isTwoHanded(true).arange(1000).rstr(1000).aspeed(4).build()));
        when(manager.getItemStats(2)).thenReturn(new ItemStats(true, 0, 0,
            ItemEquipmentStats.builder().slot(3).arange(90).aspeed(6).build()));
        SlayerTaskService service = new SlayerTaskService(null, new RecommendationService(), manager);
        CombatLoadout ranged = service.buildLoadouts(s, "bloodvelds", SlayerTaskProfileRegistry.find("bloodvelds")).get(2);
        assertTrue(has(ranged, "Rune crossbow"));
        assertFalse(has(ranged, "Crystal bow"));
    }
    @Test public void statScorerChoosesOwnedWeaponWithCompatibleAmmo()
    {
        AccountSnapshot s = account("Magic shortbow", "Rune crossbow", "Broad bolts");
        ItemManager manager = mock(ItemManager.class);
        when(manager.canonicalize(anyInt())).thenAnswer(i -> i.getArgument(0));
        when(manager.getItemStats(1)).thenReturn(new ItemStats(true, 0, 0,
            ItemEquipmentStats.builder().slot(3).arange(1000).aspeed(3).isTwoHanded(true).build()));
        when(manager.getItemStats(2)).thenReturn(new ItemStats(true, 0, 0,
            ItemEquipmentStats.builder().slot(3).arange(90).aspeed(6).build()));
        CombatLoadout ranged = new SlayerTaskService(null, new RecommendationService(), manager)
            .buildLoadouts(s, "bloodvelds", SlayerTaskProfileRegistry.find("bloodvelds")).get(2);
        assertTrue(has(ranged, "Rune crossbow"));
        assertFalse(has(ranged, "Magic shortbow"));
    }
    @Test public void dragonHunterLanceRequires78AttackAndLeavesTrainingUnlockForReview()
    {
        AccountSnapshot s = account("Dragon hunter lance", "Dragon scimitar", "Anti-dragon shield");
        s.skills.put("attack", new AccountSnapshot.SkillSnapshot(77, 99, 0));
        assertFalse(has(loadout(s, "black dragons", "melee"), "Dragon hunter lance"));
        s.skills.get("attack").level = 78;
        CombatLoadout ready = loadout(s, "black dragons", "melee");
        assertTrue(has(ready, "Dragon hunter lance"));
        assertTrue(ready.getReadiness().contains("Barbarian Training"));
    }
    @Test public void emberlightAndArclightHaveDifferentAttackRequirements()
    {
        AccountSnapshot s = account("Emberlight", "Arclight", "Dragon scimitar");
        s.skills.put("attack", new AccountSnapshot.SkillSnapshot(75, 99, 0));
        CombatLoadout early = loadout(s, "greater demons", "melee");
        assertFalse(has(early, "Emberlight")); assertTrue(has(early, "Arclight"));
        s.skills.get("attack").level = 77;
        assertTrue(has(loadout(s, "greater demons", "melee"), "Emberlight"));
    }
    @Test public void basicWaterStaffCanBeRecommendedBelow30Magic()
    {
        AccountSnapshot s = account("Staff of water");
        s.skills.put("magic", new AccountSnapshot.SkillSnapshot(20, 20, 0));
        s.skills.put("attack", new AccountSnapshot.SkillSnapshot(1, 1, 0));
        assertTrue(has(loadout(s, "fire giants", "magic"), "Staff of water"));
    }
}

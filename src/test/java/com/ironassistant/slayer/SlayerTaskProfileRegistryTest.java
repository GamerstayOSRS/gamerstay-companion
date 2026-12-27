package com.ironassistant.slayer;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import com.ironassistant.tasks.GearSuggestion;
import com.ironassistant.tasks.CombatLoadout;
import com.ironassistant.tasks.RecommendationService;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class SlayerTaskProfileRegistryTest
{
    @Test public void brineRatsRouteToTheDigSpotEvenWithPartialQuestProgress()
    {
        var config=org.mockito.Mockito.mock(net.runelite.client.config.ConfigManager.class);
        org.mockito.Mockito.when(config.getRSProfileConfiguration("slayer","taskName")).thenReturn("Brine rats");
        org.mockito.Mockito.when(config.getRSProfileConfiguration("slayer","amount")).thenReturn("26");
        var service=new SlayerTaskService(config,new RecommendationService());
        var account=new AccountSnapshot();
        var task=service.buildCurrentTask(account);
        var route=task.getDefaultMethod();
        assertEquals("Brine Rat Cavern",route.getTitle());
        assertEquals(new net.runelite.api.coords.WorldPoint(2748,3732,0),route.getDestination());
        assertTrue(route.getSummary().contains("windswept tree"));
        assertTrue(route.getSummary().contains("Olaf"));
        assertTrue(route.getItemHints().contains("MISSING: Spade"));
        assertTrue(task.getWikiUrl().endsWith("/Brine_rat"));
        org.mockito.Mockito.when(config.getRSProfileConfiguration("slayer","taskLocation")).thenReturn("the Brine Rat Cavern");
        account.inventory.add(new ItemStackSnapshot(0,952,"Spade",1));
        var assigned=service.buildCurrentTask(account).getDefaultMethod();
        assertEquals(route.getDestination(),assigned.getDestination());
        assertTrue(assigned.getItemHints().contains("Bring: Spade"));
    }

    @Test public void scabariteAssignmentAliasesResolveSophanemDungeonAndWiki()
    {
        for (String task : new String[]{"Scabarites", "Scarabites", "Minions of Scabaras"})
        {
            SlayerTaskLocation location = SlayerTaskProfileRegistry.find(task).unlockedLocations(new AccountSnapshot()).get(0);
            assertEquals("Sophanem Dungeon", location.getLabel());
            assertEquals(new net.runelite.api.coords.WorldPoint(2166, 4409, 2), location.getDestination());
            assertEquals("Slayer_task/Scabarites", SlayerTaskProfileRegistry.canonicalWikiPage(task));
        }
        assertEquals("sophanem", SlayerTaskProfileRegistry.recordedLocation("Sophanem Dungeon").getId());
    }

    @Test public void blackDragonDefaultUsesUpperSlayerStepsWithoutDustyKeyRequirement()
    {
        SlayerTaskProfile profile = SlayerTaskProfileRegistry.find("Black dragons");
        SlayerTaskLocation route = SlayerTaskProfileRegistry.recordedLocationForTask("Taverley Dungeon", profile);
        assertEquals(new net.runelite.api.coords.WorldPoint(2880, 9825, 1), route.getDestination());
        assertNull(route.requiredAccessItem(new AccountSnapshot()));
        assertTrue(route.getReason().contains("black-dragon assignment"));
        assertEquals(route, SlayerTaskProfileRegistry.recordedLocationForTask("Taverly Dungeon", profile));
    }

    @Test public void lowerBlackDragonAlternativeKeepsItsAccessRequirement()
    {
        List<SlayerTaskLocation> routes = SlayerTaskProfileRegistry.find("Black dragons").unlockedLocations(new AccountSnapshot());
        assertEquals(2, routes.size());
        assertEquals("taverley_black_dragons", routes.get(1).getId());
        assertEquals(new net.runelite.api.coords.WorldPoint(2841, 9824, 0), routes.get(1).getDestination());
        assertEquals("Dusty key", routes.get(1).requiredAccessItem(new AccountSnapshot()));
    }

    @Test
    public void bloodveldsPreferStrongholdAndExposeNeutralWeakness()
    {
        SlayerTaskProfile profile = SlayerTaskProfileRegistry.find("Bloodvelds");
        List<SlayerTaskLocation> locations = profile.unlockedLocations(new AccountSnapshot());

        assertEquals("None noted", profile.getWeakness());
        assertEquals("Stronghold Slayer Cave", locations.get(0).getLabel());
        assertTrue(locations.get(0).getReason().startsWith("Compact spawns"));
    }

    @Test
    public void questLockedLocationIsNotRecommendedUntilUnlocked()
    {
        SlayerTaskProfile profile = SlayerTaskProfileRegistry.find("Banshees");
        AccountSnapshot snapshot = new AccountSnapshot();
        assertEquals("Catacombs of Kourend", profile.unlockedLocations(snapshot).get(0).getLabel());

        snapshot.quests.finished.add("Priest in Peril");
        assertEquals("Slayer Tower", profile.unlockedLocations(snapshot).get(0).getLabel());
    }

    @Test
    public void unknownAssignedAreaKeepsItsNameButDoesNotInventCoordinates()
    {
        SlayerTaskLocation location = SlayerTaskProfileRegistry.recordedLocation("New future dungeon");
        assertEquals("New future dungeon", location.getLabel());
        assertNull(location.getDestination());
    }

    @Test
    public void loadoutUsesBestOwnedItemsAndRequiredProtectionOverridesOffhand()
    {
        AccountSnapshot snapshot = snapshotWithBank(
            "Abyssal whip", "Dragon scimitar", "Dragon defender", "Mirror shield",
            "Fighter torso", "Rune platebody", "Barrows gloves", "Dragon boots", "Fire cape", "Shark");
        SlayerTaskService service = new SlayerTaskService(null, new RecommendationService());
        SlayerTaskProfile profile = SlayerTaskProfileRegistry.find("Cockatrices");

        List<GearSuggestion> gear = service.buildGear(snapshot, "cockatrices", profile, "Melee");

        assertTrue(has(gear, "Required", "Mirror shield"));
        assertTrue(has(gear, "Weapon", "Abyssal Whip"));
        assertTrue(has(gear, "Body", "Fighter Torso"));
        assertFalse(hasItem(gear, "Dragon Defender"));
    }

    @Test
    public void loadoutSkipsOwnedGearThePlayerCannotEquip()
    {
        AccountSnapshot snapshot = snapshotWithBank("Abyssal whip", "Dragon scimitar", "Shark");
        snapshot.skills.put("attack", new AccountSnapshot.SkillSnapshot(60, 60, 0));
        SlayerTaskService service = new SlayerTaskService(null, new RecommendationService());
        SlayerTaskProfile profile = SlayerTaskProfileRegistry.find("Bloodvelds");

        List<GearSuggestion> gear = service.buildGear(snapshot, "bloodvelds", profile, "Melee");

        assertTrue(hasItem(gear, "Dragon Scimitar"));
        assertFalse(hasItem(gear, "Abyssal Whip"));
    }

    @Test
    public void pluralAssignmentsUseCanonicalSingularWikiPages()
    {
        assertEquals("Black_dragon", SlayerTaskProfileRegistry.canonicalWikiPage("Black dragons"));
        assertEquals("Cave_horror", SlayerTaskProfileRegistry.canonicalWikiPage("Cave horrors"));
        assertEquals("Elf", SlayerTaskProfileRegistry.canonicalWikiPage("Elves"));
        assertEquals("Zombie", SlayerTaskProfileRegistry.canonicalWikiPage("Zombies"));
        assertEquals("Aviansie", SlayerTaskProfileRegistry.canonicalWikiPage("Aviansies"));
    }

    @Test
    public void taverleyBlueDragonRouteTargetsRoomAndRequiresDustyKeyBelowSeventyAgility()
    {
        AccountSnapshot snapshot = new AccountSnapshot();
        snapshot.skills.put("agility", new AccountSnapshot.SkillSnapshot(69, 69, 0));
        SlayerTaskProfile profile = SlayerTaskProfileRegistry.find("Blue dragons");
        SlayerTaskLocation location = SlayerTaskProfileRegistry.recordedLocationForTask("Taverley Dungeon", profile);

        assertEquals("Taverley blue dragons", location.getLabel());
        assertEquals(2908, location.getDestination().getX());
        assertEquals(9790, location.getDestination().getY());
        assertEquals("Dusty key", location.requiredAccessItem(snapshot));

        snapshot.skills.put("agility", new AccountSnapshot.SkillSnapshot(70, 70, 0));
        assertNull(location.requiredAccessItem(snapshot));
        assertEquals("70 Agility shortcut", location.accessSummary(snapshot));
    }

    @Test
    public void slayerExposesBestAndEveryCombatStyle()
    {
        AccountSnapshot snapshot = snapshotWithBank("Dragon scimitar", "Rune crossbow", "Iban's staff", "Shark");
        SlayerTaskService service = new SlayerTaskService(null, new RecommendationService());
        List<CombatLoadout> loadouts = service.buildLoadouts(snapshot, "bloodvelds",
            SlayerTaskProfileRegistry.find("Bloodvelds"));

        assertEquals(4, loadouts.size());
        assertEquals("best", loadouts.get(0).getId());
        assertEquals("melee", loadouts.get(1).getId());
        assertEquals("ranged", loadouts.get(2).getId());
        assertEquals("magic", loadouts.get(3).getId());
    }

    @Test
    public void steelKeyRingSatisfiesDustyKeyAccessAndBecomesTheHighlightTarget()
    {
        AccountSnapshot snapshot = snapshotWithBank("Steel key ring");
        SlayerTaskService service = new SlayerTaskService(null, new RecommendationService());
        assertTrue(service.hasAccessItem(snapshot, "Dusty key"));
        assertEquals("steel key ring", service.accessItemMatcher(snapshot, "Dusty key"));
    }

    @Test
    public void steelKeyRingIdWorksWhenCachedItemNameIsMissing()
    {
        AccountSnapshot snapshot = snapshotWithBank("");
        snapshot.bank.items.clear();
        snapshot.bank.items.add(new ItemStackSnapshot(0, SlayerTaskService.STEEL_KEY_RING_ITEM_ID, "", 1));
        SlayerTaskService service = new SlayerTaskService(null, new RecommendationService());

        assertTrue(service.hasAccessItem(snapshot, "Dusty key"));
        assertEquals("steel key ring", service.accessItemMatcher(snapshot, "Dusty key"));
    }

    @Test
    public void crystalBowIsRejectedBelowItsRealRangedRequirement()
    {
        AccountSnapshot snapshot = snapshotWithBank("Crystal bow", "Rune crossbow", "Anti-dragon shield", "Broad bolts");
        snapshot.skills.put("ranged", new AccountSnapshot.SkillSnapshot(65, 65, 0));
        snapshot.skills.put("agility", new AccountSnapshot.SkillSnapshot(61, 61, 0));
        snapshot.quests.finished.add("Roving Elves");
        SlayerTaskService service = new SlayerTaskService(null, new RecommendationService());

        List<GearSuggestion> gear = service.buildGear(snapshot, "black dragons",
            SlayerTaskProfileRegistry.find("Black dragons"), "Ranged");

        assertTrue(hasItem(gear, "Rune Crossbow"));
        assertFalse(hasItem(gear, "Crystal Bow"));
    }

    private static AccountSnapshot snapshotWithBank(String... names)
    {
        AccountSnapshot snapshot = new AccountSnapshot();
        snapshot.skills.put("attack", new AccountSnapshot.SkillSnapshot(99, 99, 0));
        snapshot.skills.put("strength", new AccountSnapshot.SkillSnapshot(99, 99, 0));
        snapshot.skills.put("defence", new AccountSnapshot.SkillSnapshot(99, 99, 0));
        snapshot.skills.put("ranged", new AccountSnapshot.SkillSnapshot(99, 99, 0));
        snapshot.skills.put("magic", new AccountSnapshot.SkillSnapshot(99, 99, 0));
        snapshot.skills.put("slayer", new AccountSnapshot.SkillSnapshot(99, 99, 0));
        snapshot.bank = new ContainerSnapshot("Bank", "now");
        int slot = 0;
        for (String name : names)
        {
            snapshot.bank.items.add(new ItemStackSnapshot(slot++, slot, name, 1));
        }
        return snapshot;
    }

    private static boolean has(List<GearSuggestion> gear, String slot, String item)
    {
        for (GearSuggestion suggestion : gear)
        {
            if (slot.equals(suggestion.getSlot()) && item.equals(suggestion.getItem()))
            {
                return true;
            }
        }
        return false;
    }

    private static boolean hasItem(List<GearSuggestion> gear, String item)
    {
        for (GearSuggestion suggestion : gear)
        {
            if (item.equals(suggestion.getItem()))
            {
                return true;
            }
        }
        return false;
    }
}

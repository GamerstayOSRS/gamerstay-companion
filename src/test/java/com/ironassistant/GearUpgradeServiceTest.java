package com.ironassistant;

import com.ironassistant.gear.GearStyle;
import com.ironassistant.gear.GearUpgrade;
import com.ironassistant.gear.GearUpgradePlan;
import com.ironassistant.gear.GearUpgradeService;
import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import org.junit.Test;
import static org.junit.Assert.*;

public class GearUpgradeServiceTest
{
    @Test
    public void findsOwnedUpgradeWithoutCallingUnknownGearWorse()
    {
        GearUpgradeService service = new GearUpgradeService();
        AccountSnapshot snapshot = baseSnapshot();
        equip(snapshot, 2, "Amulet of strength");
        bank(snapshot, "Amulet of glory");

        GearUpgradePlan plan = service.analyze(snapshot, GearStyle.MELEE);
        assertTrue(plan.getEquipNow().stream().anyMatch(x -> "Amulet of glory".equals(x.getTargetItem())));

        AccountSnapshot unknown = baseSnapshot();
        equip(unknown, 2, "Some future neck item");
        bank(unknown, "Amulet of glory");
        GearUpgradePlan unknownPlan = service.analyze(unknown, GearStyle.MELEE);
        assertFalse(unknownPlan.getEquipNow().stream().anyMatch(x -> "Amulet of glory".equals(x.getTargetItem())));
    }

    @Test
    public void keepsNearMilestonesSeparateFromFarMilestones()
    {
        GearUpgradeService service = new GearUpgradeService();
        AccountSnapshot snapshot = baseSnapshot();
        skill(snapshot, "slayer", 56);
        skill(snapshot, "crafting", 61);
        equip(snapshot, 0, "Helm of neitiznot");

        GearUpgradePlan plan = service.analyze(snapshot, GearStyle.MELEE);
        boolean found = plan.getNextTargets().stream().anyMatch(x -> "Slayer helmet".equals(x.getTargetItem()))
            || plan.getLater().stream().anyMatch(x -> "Slayer helmet".equals(x.getTargetItem()));
        assertTrue(found);
    }

    private final GearUpgradeService gear = new GearUpgradeService();

    @Test public void everyStyleHasOneVisibleWeaponGoalEvenAtTheOldEndpoints()
    {
        String[] worn = {"Abyssal whip", "Rune crossbow", "Trident of the seas (full)"};
        String[] next = {"Osmumten's fang", "Toxic blowpipe", "Trident of the swamp"};
        int i = 0;
        for (GearStyle style : GearStyle.values())
        {
            assertNull(gear.analyze(null, style).getWeaponGoal());
            assertNotNull(gear.analyze(new AccountSnapshot(), style).getWeaponGoal());
            AccountSnapshot s = baseSnapshot();
            skill(s, "magic", 75);
            equip(s, 3, worn[i]);
            GearUpgradePlan plan = gear.analyze(s, style);
            assertEquals(next[i++], plan.getWeaponGoal().getTargetItem());
            assertFalse(plan.getWeaponGoal().getBlockers().isEmpty());
            assertTrue(plan.getNextTargets().size() <= 5);
            assertTrue(plan.getNextTargets().stream().noneMatch(x -> x.getSlot().equals("Weapon")));
            assertTrue(plan.getLater().stream().noneMatch(x -> x.getSlot().equals("Weapon")));
            assertNull(ownedWeapon(plan));
        }
    }

    @Test public void bankedWeaponShowsRealLevelAndQuestInsteadOfSkippingIt()
    {
        AccountSnapshot s = baseSnapshot();
        s.quests.finished.clear();
        s.skills.put("attack", new AccountSnapshot.SkillSnapshot(58, 65, 0));
        equip(s, 3, "Rune scimitar");
        bank(s, "Dragon scimitar (or)");
        GearUpgradePlan plan = gear.analyze(s, null);
        GearUpgrade goal = plan.getWeaponGoal();
        assertEquals(GearUpgrade.State.OWNED_LOCKED, goal.getState());
        assertEquals("Dragon scimitar (or)", goal.getTargetItem());
        assertTrue(goal.getBlockers().contains("Attack 58 → 60"));
        assertTrue(goal.getBlockers().contains("Monkey Madness I"));
        assertTrue(goal.getSource().isEmpty());
        assertNull(ownedWeapon(plan));
        skill(s, "attack", 60);
        s.quests.finished.add("Monkey Madness I");
        plan = gear.analyze(s, null);
        assertEquals("Dragon scimitar (or)", ownedWeapon(plan).getTargetItem());
        assertEquals("Zombie axe", plan.getWeaponGoal().getTargetItem());
    }

    @Test public void groupWeaponNeedsWieldLevelNotTheSlayerLevelToFarmIt()
    {
        AccountSnapshot s = baseSnapshot();
        s.groupStorage = new ContainerSnapshot("group", "test");
        s.groupStorage.items.add(new ItemStackSnapshot(0, 4151, "Abyssal whip", 1));
        bank(s, "Osmumten’s fang");
        GearUpgradePlan plan = gear.analyze(s, GearStyle.MELEE);
        GearUpgrade owned = ownedWeapon(plan);
        assertEquals("Abyssal whip", owned.getTargetItem());
        assertTrue(owned.matchesOwnedItem(4151, "Abyssal whip"));
        assertFalse(owned.matchesOwnedItem(-1, "Abyssal whip ornament kit"));
        assertEquals(GearUpgrade.State.OWNED_LOCKED, plan.getWeaponGoal().getState());
        assertFalse(plan.getWeaponGoal().matchesOwnedItem(-1, "Osmumten's fang"));
        assertTrue(plan.getWeaponGoal().getBlockers().contains("Attack 70 → 82"));
    }

    @Test public void partsAndPlaceholdersDoNotCountAndChargedCopyWins()
    {
        AccountSnapshot s = baseSnapshot();
        skill(s, "ranged", 75);
        bank(s, "Twisted bow");
        s.bank.items.get(0).quantity = 0;
        bank(s, "Magic shortbow (u)");
        bank(s, "Rune crossbow (u)");
        bank(s, "Bow of faerdhinen ornament kit");
        bank(s, "Toxic blowpipe (empty)");
        GearUpgradePlan plan = gear.analyze(s, GearStyle.RANGED);
        assertNull(ownedWeapon(plan));
        assertTrue(plan.getWeaponGoal().getBlockers().get(0).contains("darts"));
        bank(s, "Toxic blowpipe");
        plan = gear.analyze(s, GearStyle.RANGED);
        assertEquals("Bow of faerdhinen", plan.getWeaponGoal().getTargetItem());
        assertTrue(plan.getWeaponGoal().getBlockers().contains("Song of the Elves"));
        assertTrue(plan.getWeaponGoal().getBlockers().contains("Agility 70"));
        assertTrue(ownedWeapon(plan).matchesOwnedItem(12926, "Toxic blowpipe"));
        assertFalse(ownedWeapon(plan).matchesOwnedItem(12924, "Toxic blowpipe (empty)"));
        bank(s, "Bow of faerdhinen (c)");
        skill(s, "agility", 70);
        skill(s, "ranged", 80);
        assertEquals(GearUpgrade.State.OWNED_LOCKED, gear.analyze(s, GearStyle.RANGED).getWeaponGoal().getState());
        s.quests.finished.add("Song of the Elves");
        assertEquals("Twisted bow", gear.analyze(s, GearStyle.RANGED).getWeaponGoal().getTargetItem());
    }

    @Test public void unknownWeaponGetsAStyleGoalButNoDowngradeClaim()
    {
        AccountSnapshot s = baseSnapshot();
        equip(s, 3, "A future staff");
        bank(s, "Warped sceptre");
        GearUpgradePlan plan = gear.analyze(s, GearStyle.MAGIC);
        assertNull(ownedWeapon(plan));
        assertEquals("Trident of the seas", plan.getWeaponGoal().getTargetItem());
        assertTrue(plan.getWeaponGoal().isComparisonUncertain());
        assertTrue(plan.getWeaponGoal().getSource().contains("87 Slayer"));
    }

    @Test public void brokenAndUnchargedStavesShowPreparationNotNewDrops()
    {
        AccountSnapshot s = baseSnapshot();
        s.quests.finished.add("Underground Pass");
        s.inventory.add(new ItemStackSnapshot(0, 1410, "Iban's staff", 1));
        GearUpgradePlan plan = gear.analyze(s, GearStyle.MAGIC);
        assertNull(ownedWeapon(plan));
        assertTrue(plan.getWeaponGoal().getBlockers().get(0).contains("Repair"));
        s.inventory.clear();
        skill(s, "magic", 75);
        bank(s, "Uncharged trident (e)");
        plan = gear.analyze(s, GearStyle.MAGIC);
        assertNull(ownedWeapon(plan));
        assertEquals(GearUpgrade.State.OWNED_LOCKED, plan.getWeaponGoal().getState());
        assertTrue(plan.getWeaponGoal().getBlockers().get(0).contains("Charge"));
        bank(s, "Trident of the seas (e)");
        plan = gear.analyze(s, GearStyle.MAGIC);
        assertEquals("Trident of the seas (e)", ownedWeapon(plan).getTargetItem());
        assertEquals("Trident of the swamp", plan.getWeaponGoal().getTargetItem());
    }

    @Test public void topTiersRetainTheNamedMilestoneWithoutRecommendingADowngrade()
    {
        String[] top = {"Scythe of vitur", "Twisted bow", "Tumeken's shadow"};
        int i = 0;
        for (GearStyle style : GearStyle.values())
        {
            AccountSnapshot s = baseSnapshot();
            for (String skill : s.skills.keySet()) skill(s, skill, 99);
            equip(s, 3, top[i]);
            GearUpgradePlan plan = gear.analyze(s, style);
            assertNull(ownedWeapon(plan));
            assertEquals(top[i++], plan.getWeaponGoal().getTargetItem());
            assertEquals(GearUpgrade.State.PATH_COMPLETE, plan.getWeaponGoal().getState());
        }
    }

    private static GearUpgrade ownedWeapon(GearUpgradePlan plan)
    {
        return plan.getEquipNow().stream().filter(x -> "Weapon".equals(x.getSlot())).findFirst().orElse(null);
    }

    private static AccountSnapshot baseSnapshot()
    {
        AccountSnapshot s = new AccountSnapshot();
        s.account.combatLevel = 88;
        skill(s, "attack", 70);
        skill(s, "strength", 74);
        skill(s, "defence", 70);
        skill(s, "ranged", 61);
        skill(s, "prayer", 50);
        skill(s, "magic", 69);
        skill(s, "slayer", 56);
        skill(s, "crafting", 61);
        s.quests.finished.add("Monkey Madness I");
        s.quests.finished.add("The Fremennik Isles");
        s.quests.finished.add("Dragon Slayer I");
        s.quests.finished.add("Animal Magnetism");
        return s;
    }

    private static void skill(AccountSnapshot s, String name, int level)
    {
        s.skills.put(name, new AccountSnapshot.SkillSnapshot(level, level, 0));
    }

    private static void equip(AccountSnapshot s, int slot, String name)
    {
        s.equipment.add(new ItemStackSnapshot(slot, 1, name, 1));
    }

    private static void bank(AccountSnapshot s, String name)
    {
        if (s.bank == null) s.bank = new ContainerSnapshot("bank", "test");
        s.bank.items.add(new ItemStackSnapshot(s.bank.items.size(), 1, name, 1));
    }
}

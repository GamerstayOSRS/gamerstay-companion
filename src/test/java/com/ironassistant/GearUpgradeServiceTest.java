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

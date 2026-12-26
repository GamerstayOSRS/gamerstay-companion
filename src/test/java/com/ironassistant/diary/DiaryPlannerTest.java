package com.ironassistant.diary;

import com.ironassistant.model.AccountSnapshot;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.runelite.api.Experience;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import org.junit.Test;
import static org.junit.Assert.*;

public class DiaryPlannerTest
{
    private final List<DiaryCatalog.Tier> tiers = new DiaryCatalog().tiers();
    private final Map<String, Boolean> claimed = new HashMap<>();
    private final AccountSnapshot account = new AccountSnapshot();
    public DiaryPlannerTest()
    {
        for (DiaryCatalog.Tier tier : tiers) claimed.put(tier.id, false);
        for (Skill skill : Skill.values()) if (skill != Skill.OVERALL)
            account.skills.put(skill.getName().toLowerCase(Locale.ROOT).replace(' ', '_'), new AccountSnapshot.SkillSnapshot(1, 1, 0));
        for (Quest quest : Quest.values()) account.quests.notStarted.add(quest.getName());
    }
    private DiaryPlan plan() { return DiaryPlanner.build("a", account, tiers, claimed); }

    @Test public void catalogueHasFourTiersInEachAreaAndUniqueRewardFlags()
    {
        assertEquals(48, tiers.size());
        Map<String, Integer> regions = new HashMap<>(); HashSet<Integer> flags = new HashSet<>();
        for (DiaryCatalog.Tier tier : tiers)
        {
            regions.merge(tier.region, 1, Integer::sum); assertTrue(flags.add(tier.varbit));
            assertFalse(tier.requirements.isEmpty()); assertFalse(tier.rewards.isEmpty());
        }
        assertEquals(12, regions.size()); assertTrue(regions.values().stream().allMatch(count -> count == 4));
        assertEquals(4499, plan().find("ARDOUGNE_EASY").tier.varbit);
        assertEquals(3577, plan().find("KARAMJA_EASY").tier.varbit);
    }

    @Test public void nextTierAdvancesOnlyAfterTheEarlierRewardIsClaimed()
    {
        assertEquals(12, plan().rows.stream().filter(r -> r.next).count());
        assertTrue(plan().find("ARDOUGNE_EASY").next);
        claimed.put("ARDOUGNE_EASY", true);
        assertFalse(plan().find("ARDOUGNE_EASY").next); assertTrue(plan().find("ARDOUGNE_MEDIUM").next);
        assertTrue(plan().find("ARDOUGNE_EASY").requirements.isEmpty());
    }

    @Test public void wholeTierTrainingDeduplicatesSharedSkillsAndExcludesClaimedLowerTiers()
    {
        DiaryPlan.Row row = plan().find("ARDOUGNE_MEDIUM");
        assertEquals(1, row.requirements.stream().filter(l -> l.text.startsWith("Thieving:")).count());
        assertTrue(row.requirements.stream().anyMatch(l -> l.text.startsWith("Thieving: 1 / 38")));
        assertTrue(row.requirements.stream().anyMatch(l -> l.text.equals("Claim the easy tier reward first.")));
        claimed.put("ARDOUGNE_EASY", true);
        assertFalse(plan().find("ARDOUGNE_MEDIUM").requirements.stream().anyMatch(l -> l.text.equals("Claim the easy tier reward first.")));
    }

    @Test public void boostsStayLabelledWhileXpUsesBaseLevels()
    {
        account.skills.put("thieving", new AccountSnapshot.SkillSnapshot(4, 10, Experience.getXpForLevel(4)));
        DiaryPlan.Row row = plan().find("ARDOUGNE_EASY");
        assertEquals(1, row.skillGaps);
        assertEquals(Experience.getXpForLevel(5) - Experience.getXpForLevel(4), row.trainingXp);
        assertTrue(row.requirements.stream().anyMatch(l -> l.text.contains("Thieving: 4 / 5 · boostable") && !l.met));
    }

    @Test public void questCompletionClearsOnlyKnownQuestGaps()
    {
        assertEquals(2, plan().find("ARDOUGNE_EASY").questGaps);
        assertTrue(plan().find("ARDOUGNE_EASY").requirements.stream().anyMatch(l -> l.text.equals("Complete Rune Mysteries") && !l.met));
        account.quests.finished.add(Quest.RUNE_MYSTERIES.getName());
        account.quests.notStarted.remove(Quest.RUNE_MYSTERIES.getName());
        DiaryPlan.Row row = plan().find("ARDOUGNE_EASY");
        assertEquals(1, row.questGaps);
        assertTrue(row.requirements.stream().anyMatch(l -> l.text.equals("Finished Rune Mysteries") && l.met));
    }

    @Test public void alternativesRemainChecksRatherThanInventedMandatoryLevels()
    {
        DiaryPlan.Row row = plan().find("MORYTANIA_EASY");
        assertTrue(row.requirements.stream().anyMatch(l -> l.manual && l.text.contains("47 Farming OR Finished Troubled Tortugans")));
        assertTrue(row.requirements.stream().anyMatch(l -> l.text.startsWith("Farming: 1 / 23")));
        assertTrue(plan().find("LUMBRIDGE_ELITE").requirements.stream().anyMatch(l -> l.manual && l.text.contains("Raiments of the Eye")));
    }

    @Test public void missingStateAndStatsRemainUnknown()
    {
        account.skills.remove("thieving"); claimed.remove("ARDOUGNE_EASY"); account.quests.notStarted.clear();
        DiaryPlan.Row row = plan().find("ARDOUGNE_EASY");
        assertNull(row.claimed); assertFalse(row.xpKnown); assertTrue(row.next);
        assertTrue(row.requirements.stream().anyMatch(l -> l.text.contains("progress unknown") && !l.met));
        assertTrue(plan().status.contains("1 unknown"));
    }

    @Test public void completedAccountHasNoNextTiersAndLoggedOutViewsAreEmpty()
    {
        claimed.replaceAll((id, state) -> true);
        assertEquals(0, plan().rows.stream().filter(r -> r.next).count());
        assertEquals("48 / 48 diary rewards claimed", plan().status);
        assertTrue(DiaryPlanner.build(null, account, tiers, claimed).rows.isEmpty());
        assertTrue(DiaryPlanner.build("a", null, tiers, claimed).rows.isEmpty());
    }
}

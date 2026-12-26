package com.ironassistant.roadmap;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.roadmap.Roadmap.*;
import java.util.*;
import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class QuestRoadmapReaderTest
{
    private AccountSnapshot account()
    {
        AccountSnapshot a = new AccountSnapshot(); a.spellbook = 0;
        for (Quest q : Quest.values()) a.quests.notStarted.add(q.getName());
        for (Skill s : Skill.values()) a.skills.put(s.getName().toLowerCase(Locale.ROOT).replace(' ', '_'), new AccountSnapshot.SkillSnapshot(30,30,13363));
        return a;
    }
    private Plan read(AccountSnapshot a, String... goals)
    { return new QuestRoadmapReader(mock(Client.class)).readCatalog(a, Arrays.asList(goals), 0, 50); }
    @Test public void entireCatalogueResolvesToPublicRuneLiteEnumsAndHasNoDependencyLoops()
    {
        Map<String,Node> nodes = RoadmapCatalog.nodes(); assertEquals(208, nodes.size());
        for (Node n : nodes.values())
        {
            assertNotNull(Quest.valueOf(n.id));
            for (String d : n.dependencies) assertTrue(n.id + " missing " + d, nodes.containsKey(d));
            Plan plan = read(account(), n.id); assertTrue(n.id, plan.warnings.isEmpty());
            for (int required : n.levels.values()) assertTrue(required >= 1 && required <= 99);
        }
    }
    @Test public void largeGoalsSharePrerequisitesAndCompletedBranchesArePruned()
    {
        AccountSnapshot a = account();
        Plan plan = read(a, "DRAGON_SLAYER_II", "SONG_OF_THE_ELVES");
        Set<String> ids = new HashSet<>(); for (Step step : plan.steps) assertTrue(ids.add(step.quest.id));
        assertTrue(plan.steps.size() > 30); assertNotNull(plan.findStep("UNDERGROUND_PASS"));
        a.quests.finished.add(Quest.SONG_OF_THE_ELVES.getName());
        assertTrue(read(a, "SONG_OF_THE_ELVES").steps.isEmpty());
    }
    @Test public void partialQuestStageDoesNotRequireFullLegendsCompletion()
    {
        AccountSnapshot a = account(); Plan plan = read(a, "RECIPE_FOR_DISASTER__SIR_AMIK_VARZE");
        assertNull(plan.findStep("LEGENDS_QUEST"));
        assertTrue(plan.findStep("RECIPE_FOR_DISASTER__SIR_AMIK_VARZE").blockers.stream().anyMatch(b -> b.contains("Start Legends")));
        a.quests.inProgress.add(Quest.LEGENDS_QUEST.getName());
        assertFalse(read(a, "RECIPE_FOR_DISASTER__SIR_AMIK_VARZE").findStep("RECIPE_FOR_DISASTER__SIR_AMIK_VARZE")
            .blockers.stream().anyMatch(b -> b.contains("Start Legends")));
    }
    @Test public void recipeForDisasterIncludesTheFinalBattleAndAllSubquests()
    {
        Plan plan = read(account(), "RECIPE_FOR_DISASTER");
        assertNotNull(plan.findStep("RECIPE_FOR_DISASTER__CULINAROMANCER"));
        assertNotNull(plan.findStep("RECIPE_FOR_DISASTER__KING_AWOWOGEI"));
        assertNotNull(plan.findStep("DESERT_TREASURE_I"));
        assertNotNull(plan.findStep("HORROR_FROM_THE_DEEP"));
        assertEquals(70, plan.findTraining("Cooking").target);
        assertTrue(plan.findStep("RECIPE_FOR_DISASTER__CULINAROMANCER").blockers.contains("Quest points: 0 / 175"));
    }
    @Test public void alternativeRequirementsRemainReviewGatesWithoutInventedTraining()
    {
        Plan plan = read(account(), "RECIPE_FOR_DISASTER__PIRATE_PETE");
        assertNull(plan.findStep("RUM_DEAL")); assertNull(plan.findTraining("Crafting"));
        assertTrue(plan.findStep("RECIPE_FOR_DISASTER__PIRATE_PETE").blockers.stream().anyMatch(b -> b.contains("42 Crafting or start Rum Deal")));
    }
    @Test public void unknownQuestStateOrGoalIsNotMarkedReady()
    {
        AccountSnapshot a = account(); a.quests.notStarted.clear();
        Plan plan = read(a, "COOKS_ASSISTANT", "FUTURE_QUEST");
        assertFalse(plan.findStep("COOKS_ASSISTANT").canWorkOn());
        assertFalse(plan.findStep("FUTURE_QUEST").quest.known);
        assertEquals(2, plan.targets.size());
    }
    @Test public void questPointsCombatAndSpellbookGatesUseTheObservedAccount()
    {
        AccountSnapshot a = account(); Plan plan = read(a, "DREAM_MENTOR", "THE_GIANT_DWARF");
        assertTrue(plan.findStep("DREAM_MENTOR").blockers.contains("Combat level: 50 / 85"));
        a.spellbook = 1;
        assertTrue(read(a,"THE_GIANT_DWARF").findStep("THE_GIANT_DWARF").blockers.contains("Use the Standard spellbook."));
    }
    @Test public void noSnapshotKeepsSavedGoalIdsForLater()
    {
        Plan plan = new QuestRoadmapReader(mock(Client.class)).read(null, Arrays.asList("DRAGON_SLAYER_II"));
        assertFalse(plan.available); assertEquals(Arrays.asList("DRAGON_SLAYER_II"), plan.targets);
    }
}

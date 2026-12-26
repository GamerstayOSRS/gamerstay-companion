package com.ironassistant.roadmap;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.roadmap.Roadmap.*;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import net.runelite.api.Experience;
import org.junit.Test;
import static org.junit.Assert.*;

public class RoadmapPlannerTest
{
    private AccountSnapshot account(int crafting)
    {
        AccountSnapshot account = new AccountSnapshot();
        account.skills.put("crafting", new AccountSnapshot.SkillSnapshot(crafting, crafting + 5, Experience.getXpForLevel(crafting)));
        return account;
    }
    private Node quest(Map<String, Node> nodes, String id, int crafting, String... dependencies)
    {
        Node node = new Node(id, id); node.dependencies.addAll(Arrays.asList(dependencies));
        if (crafting > 0) node.levels.put("Crafting", crafting);
        nodes.put(id, node); return node;
    }
    @Test public void sharedPrerequisitesAreOrderedOnceAndTrainingUsesMaximumWithoutDoubleCounting()
    {
        Map<String, Node> nodes = new LinkedHashMap<>();
        quest(nodes, "A", 60, "COMMON"); quest(nodes, "B", 50, "COMMON"); quest(nodes, "COMMON", 40);
        Plan plan = RoadmapPlanner.build(Arrays.asList("A", "B"), nodes, account(30));
        assertEquals(3, plan.steps.size()); assertEquals("COMMON", plan.steps.get(0).quest.id);
        assertEquals(2, plan.steps.get(0).goals.size()); assertEquals(1, plan.training.size());
        Training gap = plan.training.get(0);
        assertEquals(60, gap.target); assertEquals(40, gap.nextLevel);
        assertEquals(Experience.getXpForLevel(60) - Experience.getXpForLevel(30), gap.xpRemaining);
        assertEquals(3, gap.quests.size()); assertEquals(2, gap.goals.size());
    }
    @Test public void completedBranchesDoNotDemandOldSkillsOrAncestors()
    {
        Map<String, Node> nodes = new LinkedHashMap<>(); quest(nodes, "GOAL", 40, "DONE");
        quest(nodes, "DONE", 90, "ANCIENT").complete = true;
        quest(nodes, "ANCIENT", 99);
        Plan plan = RoadmapPlanner.build(Arrays.asList("GOAL"), nodes, account(40));
        assertEquals(1, plan.steps.size()); assertEquals(1, plan.completedPrerequisites);
        assertTrue(plan.steps.get(0).canWorkOn()); assertTrue(plan.training.isEmpty());
    }
    @Test public void baseLevelsDoNotTreatTemporaryBoostsAsPermanentTrainingProgress()
    {
        Map<String, Node> nodes = new LinkedHashMap<>(); quest(nodes, "A", 35).boostable.add("Crafting");
        Plan plan = RoadmapPlanner.build(Arrays.asList("A"), nodes, account(30));
        assertFalse(plan.steps.get(0).canWorkOn()); assertTrue(plan.steps.get(0).blockers.get(0).contains("boost allowed"));
        assertEquals(35, plan.training.get(0).nextLevel);
    }
    @Test public void unknownNodesMissingSkillsAndReviewConditionsNeverAppearReady()
    {
        Map<String, Node> nodes = new LinkedHashMap<>(); quest(nodes, "A", 40, "MISSING").checks.add("Review branch choice");
        Plan plan = RoadmapPlanner.build(Arrays.asList("A"), nodes, new AccountSnapshot());
        assertEquals(2, plan.steps.size()); assertFalse(plan.steps.get(0).canWorkOn()); assertFalse(plan.steps.get(1).canWorkOn());
        assertTrue(plan.training.isEmpty());
    }
    @Test public void cyclicDataStopsSafelyAndIndependentQuestsRemainUsable()
    {
        Map<String, Node> nodes = new LinkedHashMap<>(); quest(nodes, "A", 0, "B"); quest(nodes, "B", 0, "A"); quest(nodes, "C", 0);
        Plan plan = RoadmapPlanner.build(Arrays.asList("A", "C"), nodes, account(30));
        assertFalse(plan.warnings.isEmpty()); assertFalse(plan.findStep("A").canWorkOn()); assertTrue(plan.findStep("C").canWorkOn());
    }
    @Test public void finishedGoalsAreVisibleWithoutCreatingNewSteps()
    {
        Map<String, Node> nodes = new LinkedHashMap<>(); quest(nodes, "A", 90).complete = true;
        Plan plan = RoadmapPlanner.build(Arrays.asList("A"), nodes, account(30));
        assertEquals(Arrays.asList("A"), plan.completedGoals); assertTrue(plan.steps.isEmpty()); assertTrue(plan.training.isEmpty());
    }
}

package com.ironassistant.tasks;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import java.util.*;
import net.runelite.api.Experience;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProgressionGoalsTest
{
    private final RecommendationService service = new RecommendationService();
    @Test public void supplySummariesUseCurrentLevelsAndExcludeSimilarItems()
    {
        AccountSnapshot a = account(35);
        a.bank = new ContainerSnapshot();
        a.groupStorage = new ContainerSnapshot();
        a.inventory.add(new ItemStackSnapshot(0, 0, "Willow seed", 5));
        a.inventory.add(new ItemStackSnapshot(1, 0, "Babydragon bones", 70));
        a.equipment.add(new ItemStackSnapshot(0, 0, "Oak plank", 2));
        a.bank.items.add(new ItemStackSnapshot(0, 0, "Willow sapling", 3));
        a.bank.items.add(new ItemStackSnapshot(1, 0, "Superior dragon bones", 11));
        a.bank.items.add(new ItemStackSnapshot(2, 0, "Dragon bones", 7));
        a.bank.items.add(new ItemStackSnapshot(3, 0, "Curry tree seed", 4));
        a.groupStorage.items.add(new ItemStackSnapshot(0, 0, "Teak sapling", 8));
        a.groupStorage.items.add(new ItemStackSnapshot(1, 0, "Oak plank", 10));
        a.groupStorage.items.add(new ItemStackSnapshot(2, 0, " Blessed   bone shards ", 30));
        Map<String, String> summaries = new HashMap<>();
        for (TaskRecommendation task : service.recommend(a)) summaries.put(task.getId(), task.getSummary());
        assertTrue(summaries.get("farming_45").contains("8 willow, 4 curry and 8 teak"));
        assertTrue(summaries.get("prayer_70").contains("30 blessed bone shards and 7 dragon bones"));
        assertTrue(summaries.get("construction_50").contains("from 35 to 50"));
        assertTrue(summaries.get("construction_50").contains("12 oak planks"));
        a.groupStorage = null;
        a.bank.items.clear();
        for (TaskRecommendation task : service.recommend(a)) summaries.put(task.getId(), task.getSummary());
        assertTrue(summaries.get("prayer_70").contains("0 blessed bone shards and 0 dragon bones"));
        assertTrue(summaries.get("farming_45").contains("5 willow, 0 curry and 0 teak"));
    }

    private AccountSnapshot account(int level)
    {
        AccountSnapshot a = new AccountSnapshot(); a.account.combatLevel = 100;
        for (Skill s : Skill.values()) if (s != Skill.OVERALL) set(a, s.getName().toLowerCase(Locale.ROOT).replace(' ', '_'), level);
        return a;
    }
    private void set(AccountSnapshot a, String skill, int level) { a.skills.put(skill, new AccountSnapshot.SkillSnapshot(level, level, Experience.getXpForLevel(level))); }
    private Set<String> ids(List<TaskRecommendation> tasks)
    {
        Set<String> ids = new HashSet<>(); for (TaskRecommendation task : tasks) assertTrue("Duplicate " + task.getId(), ids.add(task.getId())); return ids;
    }
    @Test public void accountPastTheOriginalCapsStillHasVariedProgression()
    {
        List<TaskRecommendation> tasks = service.recommend(account(70));
        Set<String> ids = ids(tasks);
        assertTrue(ids.contains("progress_slayer_75")); assertTrue(ids.contains("progress_herblore_72"));
        assertTrue(ids.contains("progress_construction_80")); assertTrue(ids.contains("progress_crafting_80"));
        assertTrue(ids.contains("progress_ranged_80")); assertTrue(ids.contains("progress_farming_85"));
        assertFalse(ids.contains("slayer_58")); assertFalse(ids.contains("construction_50"));
        assertTrue(tasks.stream().filter(t -> !t.getId().equals("maintenance_runs")).count() >= 10);
    }
    @Test public void eachTrackReplacesItsGoalWhenTheBaseLevelIsReached()
    {
        AccountSnapshot a = account(70); set(a, "slayer", 74);
        assertTrue(ids(service.recommend(a)).contains("progress_slayer_75"));
        set(a, "slayer", 75);
        Set<String> next = ids(service.recommend(a));
        assertFalse(next.contains("progress_slayer_75")); assertTrue(next.contains("progress_slayer_80"));
        a.skills.get("slayer").boostedLevel = 90;
        assertTrue(ids(service.recommend(a)).contains("progress_slayer_80"));
    }
    @Test public void unknownSkillsDoNotInventBeginnerGoals()
    {
        assertTrue(service.recommend(new AccountSnapshot()).isEmpty());
        AccountSnapshot a = account(99);
        assertTrue(service.recommend(a).stream().noneMatch(t -> t.getId().startsWith("progress_")));
    }
    @Test public void unlockedBossSuggestionsRequireObservedQuestAccess()
    {
        AccountSnapshot a = account(80);
        assertFalse(ids(service.recommend(a)).contains("pvm_gauntlet"));
        a.quests.finished.add(Quest.SONG_OF_THE_ELVES.getName());
        assertTrue(ids(service.recommend(a)).contains("pvm_gauntlet"));
        set(a, "magic", 70); assertFalse(ids(service.recommend(a)).contains("pvm_gauntlet"));
    }
    @Test public void todayPromotesAnotherGoalAndMoreIdeasDoesNotDeleteAnything()
    {
        List<TaskRecommendation> tasks = service.recommend(account(70));
        Set<String> first = TodayTaskSelector.select(tasks, Collections.emptySet(), 0);
        assertEquals(6, first.size()); assertTrue(first.contains("maintenance_runs"));
        String done = first.stream().filter(id -> !id.equals("maintenance_runs")).findFirst().get();
        Set<String> replacement = TodayTaskSelector.select(tasks, Collections.singleton(done), 0);
        assertEquals(6, replacement.size()); assertFalse(replacement.contains(done));
        assertFalse(first.containsAll(replacement));
        Set<String> more = TodayTaskSelector.select(tasks, Collections.emptySet(), 5);
        assertNotEquals(first, more); assertTrue(ids(tasks).containsAll(first)); assertTrue(ids(tasks).containsAll(more));
    }
    @Test public void todayIncludesQuestSkillAndCombatAndPinsTheCurrentAssignment()
    {
        List<TaskRecommendation> tasks = new ArrayList<>();
        for (int i = 0; i < 12; i++) tasks.add(TaskRecommendation.builder("skill" + i, "Skill", TaskCategory.SKILLING).build());
        tasks.add(TaskRecommendation.builder("quest", "Quest", TaskCategory.QUESTING).build());
        tasks.add(TaskRecommendation.builder("pvm", "PvM", TaskCategory.PVM).build());
        tasks.add(TaskRecommendation.builder("current_slayer_task_test", "Slayer", TaskCategory.SKILLING).build());
        Set<String> ids = TodayTaskSelector.select(tasks, Collections.emptySet(), 0);
        assertEquals(6, ids.size()); assertTrue(ids.containsAll(Arrays.asList("quest", "pvm", "skill0", "current_slayer_task_test")));
        assertTrue(TodayTaskSelector.select(tasks, new HashSet<>(Arrays.asList("quest", "pvm", "current_slayer_task_test", "skill0", "skill1", "skill2", "skill3", "skill4", "skill5", "skill6", "skill7", "skill8", "skill9", "skill10", "skill11")), 0).isEmpty());
    }
    @Test public void todayAvoidsMultipleTrainingCardsForTheSameSkillWithoutRemovingLongTermGoals()
    {
        List<TaskRecommendation> tasks = Arrays.asList(
            TaskRecommendation.builder("magic55", "Magic 55", TaskCategory.SKILLING).progress("magic", 50, 55).build(),
            TaskRecommendation.builder("magic65", "Magic 65", TaskCategory.SKILLING).progress("magic", 50, 65).build(),
            TaskRecommendation.builder("crafting", "Crafting", TaskCategory.SKILLING).progress("crafting", 50, 61).build());
        Set<String> selected = TodayTaskSelector.select(tasks, Collections.emptySet(), 0);
        assertEquals(new HashSet<>(Arrays.asList("magic55", "crafting")), selected);
        assertEquals(3, tasks.size());
        assertTrue(TodayTaskSelector.select(tasks, Collections.singleton("magic55"), 0).contains("magic65"));
    }
}

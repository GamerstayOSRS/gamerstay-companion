package com.ironassistant.roadmap;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.tasks.TaskRecommendation;
import java.util.*;
import net.runelite.api.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class AccountQuestGoalsTest
{
    private AccountSnapshot account()
    {
        AccountSnapshot a = new AccountSnapshot();
        for (Skill skill : Skill.values()) if (skill != Skill.OVERALL)
            a.skills.put(skill.getName().toLowerCase(Locale.ROOT).replace(' ', '_'), new AccountSnapshot.SkillSnapshot(99,99,13034431));
        for (Quest q : Quest.values()) a.quests.finished.add(q.getName());
        return a;
    }
    private void unfinished(AccountSnapshot a, Quest quest)
    {
        a.quests.finished.remove(quest.getName()); a.quests.notStarted.add(quest.getName());
    }
    @Test public void recommendsAnUnstartedUsefulUnlockAndRemovesItOnCompletion()
    {
        AccountSnapshot a = account(); unfinished(a, Quest.SONG_OF_THE_ELVES);
        List<TaskRecommendation> tasks = AccountQuestGoals.recommend(a);
        assertEquals(1, tasks.size()); assertEquals("SONG_OF_THE_ELVES", tasks.get(0).getQuestGoalId());
        assertTrue(tasks.get(0).getPayoff().contains("Prifddinas"));
        a.quests.finished.add(Quest.SONG_OF_THE_ELVES.getName());
        assertTrue(AccountQuestGoals.recommend(a).isEmpty());
    }
    @Test public void unfinishedPrerequisiteAppearsBeforeTheFinalUnlock()
    {
        AccountSnapshot a = account(); unfinished(a, Quest.SONG_OF_THE_ELVES); unfinished(a, Quest.MOURNINGS_END_PART_II);
        List<TaskRecommendation> tasks = AccountQuestGoals.recommend(a);
        assertEquals(1, tasks.size()); assertTrue(tasks.get(0).getTitle().contains(Quest.MOURNINGS_END_PART_II.getName()));
        a.quests.finished.add(Quest.MOURNINGS_END_PART_II.getName());
        assertTrue(AccountQuestGoals.recommend(a).get(0).getTitle().contains(Quest.SONG_OF_THE_ELVES.getName()));
    }
    @Test public void turnsTheNextPrerequisitesSkillGapIntoAnActionableGoal()
    {
        AccountSnapshot a = account(); unfinished(a, Quest.SONG_OF_THE_ELVES);
        a.skills.put("smithing", new AccountSnapshot.SkillSnapshot(68,75,Experience.getXpForLevel(68)));
        TaskRecommendation task = AccountQuestGoals.recommend(a).get(0);
        assertEquals(68,task.getCurrent()); assertEquals(70,task.getTarget());
        assertTrue(task.getTitle().contains("Smithing")); assertEquals("SONG_OF_THE_ELVES",task.getQuestGoalId());
        a.skills.put("smithing",new AccountSnapshot.SkillSnapshot(70,70,Experience.getXpForLevel(70)));
        assertFalse(AccountQuestGoals.recommend(a).get(0).hasProgress());
    }
    @Test public void missingQuestDataIsNotTreatedAsAnUnfinishedQuest()
    {
        AccountSnapshot a = account(); a.quests = new AccountSnapshot.QuestSnapshot();
        assertTrue(AccountQuestGoals.recommend(a).isEmpty());
        assertTrue(AccountQuestGoals.recommend(null).isEmpty());
    }
    @Test public void existingGenericQuestSessionBookmarksRetainTheirTaskIds()
    {
        AccountSnapshot a = account();
        Quest[] quests = {Quest.RECIPE_FOR_DISASTER, Quest.PERILOUS_MOONS, Quest.FAIRYTALE_II__CURE_A_QUEEN};
        for (Quest q : quests) { unfinished(a,q); a.quests.inProgress.add(q.getName()); }
        Set<String> ids = new HashSet<>();
        for (TaskRecommendation task : AccountQuestGoals.recommend(a)) ids.add(task.getId());
        assertTrue(ids.containsAll(Arrays.asList("quest_rfd", "quest_perilous_moons", "quest_fairytale_2")));
    }
    @Test public void allEarlyGoalsHaveValidTargetsUniqueStepsAndHonestGateChecks()
    {
        AccountSnapshot a = account(); a.quests.finished.clear();
        for (Quest q : Quest.values()) a.quests.notStarted.add(q.getName());
        Set<String> ids = new HashSet<>();
        for (TaskRecommendation task : AccountQuestGoals.recommend(a))
        {
            assertTrue(ids.add(task.getId())); assertNotNull(Quest.valueOf(task.getQuestGoalId()));
            assertFalse(task.getPayoff().isEmpty());
            assertTrue(task.getDefaultMethod().getSteps().stream().anyMatch(step -> step.contains("Review remaining")));
        }
        assertTrue(ids.size() >= 5);
    }
}

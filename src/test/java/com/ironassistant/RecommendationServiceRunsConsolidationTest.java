package com.ironassistant;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.tasks.RecommendationService;
import com.ironassistant.tasks.TaskRecommendation;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class RecommendationServiceRunsConsolidationTest
{
    @Test
    public void consolidatesRecurringRunsIntoOnePlanShortcut()
    {
        RecommendationService service = new RecommendationService();
        AccountSnapshot snapshot = baseSnapshot();
        skill(snapshot, "farming", 63);
        skill(snapshot, "hunter", 63);
        snapshot.quests.finished.add("Bone Voyage");

        List<TaskRecommendation> tasks = service.recommend(snapshot);

        assertNotNull(find(tasks, "maintenance_runs"));
        assertNull(find(tasks, "maintenance_birdhouse"));
        assertNull(find(tasks, "maintenance_herbs"));
        assertNull(find(tasks, "farming_contract"));

        String summary = find(tasks, "maintenance_runs").getSummary();
        assertTrue(summary.contains("birdhouses"));
        assertTrue(summary.contains("Farming Contracts"));
        assertTrue(summary.contains("Smart Farming"));
    }

    @Test
    public void keepsFarmingProgressionGoalSeparateFromRunsShortcut()
    {
        RecommendationService service = new RecommendationService();
        AccountSnapshot snapshot = baseSnapshot();
        skill(snapshot, "farming", 10);
        skill(snapshot, "hunter", 1);

        List<TaskRecommendation> tasks = service.recommend(snapshot);

        assertNotNull(find(tasks, "farming_45"));
        assertNotNull(find(tasks, "maintenance_runs"));
        assertNull(find(tasks, "maintenance_herbs"));
    }

    private static AccountSnapshot baseSnapshot()
    {
        AccountSnapshot snapshot = new AccountSnapshot();
        skill(snapshot, "farming", 1);
        skill(snapshot, "hunter", 1);
        skill(snapshot, "slayer", 58);
        skill(snapshot, "ranged", 70);
        skill(snapshot, "prayer", 70);
        skill(snapshot, "construction", 70);
        skill(snapshot, "sailing", 70);
        skill(snapshot, "magic", 70);
        return snapshot;
    }

    private static void skill(AccountSnapshot snapshot, String name, int level)
    {
        snapshot.skills.put(name, new AccountSnapshot.SkillSnapshot(level, level, 0));
    }

    private static TaskRecommendation find(List<TaskRecommendation> tasks, String id)
    {
        for (TaskRecommendation task : tasks)
        {
            if (id.equals(task.getId()))
            {
                return task;
            }
        }
        return null;
    }
}

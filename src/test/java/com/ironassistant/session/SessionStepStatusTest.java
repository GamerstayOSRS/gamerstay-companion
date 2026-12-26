package com.ironassistant.session;

import com.ironassistant.tasks.TaskCategory;
import com.ironassistant.tasks.TaskMethod;
import com.ironassistant.tasks.TaskRecommendation;
import java.util.Collections;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;
import static org.junit.Assert.*;

public class SessionStepStatusTest
{
    private SessionPlan.Entry entry(String id)
    {
        SessionPlan.Entry entry = new SessionPlan.Entry();
        entry.id = id;
        entry.taskId = id;
        entry.title = "Saved goal";
        entry.methodId = "method";
        entry.methodTitle = "Saved method";
        entry.queuedCurrent = 63;
        entry.queuedTarget = 70;
        return entry;
    }

    @Test public void resumeUsesCurrentMethodAndProgressInsteadOfAStoredDestination()
    {
        SessionPlan.Entry entry = entry("ranged_70");
        TaskMethod method = TaskMethod.builder("method", "Updated method").destination(new WorldPoint(3000, 3000, 0), "Current destination").build();
        TaskRecommendation task = TaskRecommendation.builder(entry.id, "Ranged", TaskCategory.SKILLING).progress(65, 70).method(method).build();
        SessionStepStatus state = SessionStepStatus.resolve(entry, Collections.singletonList(task));
        assertSame(task, state.task);
        assertSame(method, state.method);
        assertEquals("Now 65 / 70 · queued at 63", state.text);
    }

    @Test public void disappearedGoalStaysAvailableForReviewWithoutBeingAssumedComplete()
    {
        SessionPlan.Entry entry = entry("ranged_70");
        SessionStepStatus state = SessionStepStatus.resolve(entry, Collections.emptyList());
        assertFalse(state.canResume());
        assertTrue(state.text.contains("No longer"));
        assertEquals("ranged_70", entry.taskId);
    }

    @Test public void missingMethodRequiresAReviewRatherThanSilentlyReusingTheOldRoute()
    {
        SessionPlan.Entry entry = entry("goal");
        TaskRecommendation task = TaskRecommendation.builder(entry.id, "Goal", TaskCategory.PVM)
            .method(TaskMethod.builder("new", "Different method").build()).build();
        SessionStepStatus state = SessionStepStatus.resolve(entry, Collections.singletonList(task));
        assertTrue(state.canResume());
        assertNull(state.method);
        assertTrue(state.text.contains("Choose a method"));
    }

    @Test public void repeatedSlayerAssignmentsDoNotClaimProgressSinceTheOldAssignment()
    {
        SessionPlan.Entry entry = entry("current_slayer_task_bloodvelds");
        entry.methodId = null;
        TaskRecommendation task = TaskRecommendation.builder(entry.id, "Bloodvelds", TaskCategory.PVM).progress(65, 70).build();
        assertEquals("Now 65 / 70", SessionStepStatus.resolve(entry, Collections.singletonList(task)).text);
    }
}

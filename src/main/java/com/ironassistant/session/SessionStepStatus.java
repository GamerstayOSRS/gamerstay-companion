package com.ironassistant.session;

import com.ironassistant.tasks.TaskMethod;
import com.ironassistant.tasks.TaskRecommendation;
import java.util.List;

/** Resolve bookmarks against current recommendations; never save old routes or gear. */
public final class SessionStepStatus
{
    public final TaskRecommendation task;
    public final TaskMethod method;
    public final String text;

    private SessionStepStatus(TaskRecommendation task, TaskMethod method, String text)
    {
        this.task = task;
        this.method = method;
        this.text = text;
    }

    public boolean canResume() { return task != null; }

    public static SessionStepStatus resolve(SessionPlan.Entry entry, List<TaskRecommendation> tasks)
    {
        if (entry.isCustom()) return new SessionStepStatus(null, null, entry.isDiary() ? "Diary goal · recheck tasks and requirements" : entry.isRoadmap() ? "Saved goal · check prerequisites in the guide" : entry.isProduction() ? "Production batch · recheck current stock" : "Personal goal");
        TaskRecommendation task = tasks.stream().filter(t -> entry.taskId.equals(t.getId())).findFirst().orElse(null);
        if (task == null) return new SessionStepStatus(null, null, "No longer in the current plan. Refresh or finish this step.");
        TaskMethod method = entry.methodId == null ? null : task.getMethods().stream()
            .filter(m -> entry.methodId.equals(m.getId())).findFirst().orElse(null);
        if (entry.methodId != null && method == null)
            return new SessionStepStatus(task, null, "Saved method changed. Choose a method in Details.");
        String progress = "Ready to continue";
        if (task.hasProgress())
        {
            progress = "Now " + task.getCurrent() + " / " + task.getTarget();
            // Assignments can repeat under the same monster ID, so never infer kills since queuing.
            if (!task.getId().startsWith("current_slayer_task_") && entry.queuedTarget == task.getTarget()
                && entry.queuedCurrent >= 0 && entry.queuedCurrent < task.getCurrent())
                progress += " · queued at " + entry.queuedCurrent;
        }
        return new SessionStepStatus(task, method, progress);
    }
}

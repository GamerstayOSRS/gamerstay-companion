package com.ironassistant.tasks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** A small, varied shortlist. Completing a card draws another from the remaining account goals. */
public final class TodayTaskSelector
{
    private TodayTaskSelector() { }
    public static Set<String> select(List<TaskRecommendation> tasks, Set<String> done, int page)
    {
        Set<String> result = new LinkedHashSet<>();
        List<TaskRecommendation> pool = new ArrayList<>();
        for (TaskRecommendation task : tasks)
        {
            if (done.contains(task.getId())) continue;
            if (task.getId().equals("maintenance_runs") || task.getId().startsWith("current_slayer_task_"))
                result.add(task.getId());
            else pool.add(task);
        }
        // Round-robin categories, preserving priority/order within each category.
        List<TaskRecommendation> varied = new ArrayList<>();
        TaskCategory[] categories = {TaskCategory.QUESTING, TaskCategory.SKILLING, TaskCategory.PVM, TaskCategory.MAINTENANCE};
        while (!pool.isEmpty())
        {
            int before = pool.size();
            for (TaskCategory category : categories)
                for (int i = 0; i < pool.size(); i++)
                    if (pool.get(i).getCategory() == category) { varied.add(pool.remove(i)); break; }
            if (pool.size() == before) { varied.addAll(pool); pool.clear(); }
        }
        if (!varied.isEmpty()) Collections.rotate(varied, -Math.floorMod(page, varied.size()));
        Set<String> skills = new LinkedHashSet<>();
        int goals = 0;
        for (TaskRecommendation task : varied)
        {
            if (task.getProgressSkill() != null && !skills.add(task.getProgressSkill())) continue;
            result.add(task.getId());
            if (++goals == 5) break;
        }
        return result;
    }
}

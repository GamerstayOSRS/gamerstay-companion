package com.ironassistant.tasks;

import com.ironassistant.ProfileFiles;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.inject.Inject;

public class TaskStateService
{
    private static final String FILE_NAME = "daily_tasks.json";
    private static final String TASK_ORDER_FILE_NAME = "task_order.json";
    private final ProfileFiles files;

    @Inject
    public TaskStateService(ProfileFiles files)
    {
        this.files = files;
    }

    public Set<String> loadCompletedToday(String profile)
    {
        DailyTaskState state = files.read(profile, FILE_NAME, DailyTaskState.class);
        if (state == null || !LocalDate.now().toString().equals(state.date) || state.completedTaskIds == null)
            return new LinkedHashSet<>();
        return new LinkedHashSet<>(state.completedTaskIds);
    }

    public void saveCompletedToday(String profile, Set<String> completed) throws IOException
    {
        DailyTaskState state = new DailyTaskState();
        state.date = LocalDate.now().toString();
        state.completedTaskIds.addAll(completed);

        files.save(profile, FILE_NAME, state);
    }

    /** Card order is independent of recommendation priority. */
    public List<String> loadTaskOrder(String profile)
    {
        TaskOrderState state = files.read(profile, TASK_ORDER_FILE_NAME, TaskOrderState.class);
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        if (state != null && state.taskIds != null)
            for (String id : state.taskIds)
                if (id != null && !id.isBlank()) unique.add(id.trim());
        return new ArrayList<>(unique);
    }

    public void saveTaskOrder(String profile, List<String> taskIds) throws IOException
    {
        TaskOrderState state = new TaskOrderState();
        if (taskIds != null)
        {
            LinkedHashSet<String> unique = new LinkedHashSet<>();
            for (String id : taskIds)
            {
                if (id != null && !id.trim().isEmpty())
                {
                    unique.add(id.trim());
                }
            }
            state.taskIds.addAll(unique);
        }

        files.save(profile, TASK_ORDER_FILE_NAME, state);
    }
}

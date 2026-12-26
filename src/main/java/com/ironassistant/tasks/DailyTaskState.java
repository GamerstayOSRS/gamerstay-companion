package com.ironassistant.tasks;

import java.util.LinkedHashSet;
import java.util.Set;

public class DailyTaskState
{
    public String date;
    public Set<String> completedTaskIds = new LinkedHashSet<>();
}

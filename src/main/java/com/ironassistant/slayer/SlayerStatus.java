package com.ironassistant.slayer;

public class SlayerStatus
{
    public String taskName;
    public String location;
    public int amount;
    public int initialAmount;
    public int streak;
    public int points;

    public boolean hasTask()
    {
        return taskName != null && !taskName.trim().isEmpty() && amount > 0;
    }
}

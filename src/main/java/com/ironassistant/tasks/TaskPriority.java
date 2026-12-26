package com.ironassistant.tasks;

public enum TaskPriority
{
    HIGH(3, "High"),
    MEDIUM(2, "Medium"),
    LOW(1, "Low");

    private final int weight;
    private final String label;

    TaskPriority(int weight, String label)
    {
        this.weight = weight;
        this.label = label;
    }

    public int getWeight()
    {
        return weight;
    }

    public String getLabel()
    {
        return label;
    }
}

package com.ironassistant.tasks;

public enum TaskCategory
{
    TODAY("Today"),
    SKILLING("Skilling"),
    PVM("PvM"),
    QUESTING("Questing"),
    MAINTENANCE("Maintenance"),
    ALL("All");

    private final String label;

    TaskCategory(String label)
    {
        this.label = label;
    }

    public String getLabel()
    {
        return label;
    }

    @Override
    public String toString()
    {
        return label;
    }
}

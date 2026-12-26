package com.ironassistant.gear;

public enum GearStyle
{
    MELEE("Melee"),
    RANGED("Ranged"),
    MAGIC("Magic");

    private final String label;

    GearStyle(String label)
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

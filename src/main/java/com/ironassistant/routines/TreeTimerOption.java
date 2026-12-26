package com.ironassistant.routines;

public enum TreeTimerOption
{
    WILLOW("Willow tree", 30, 240),
    MAPLE("Maple tree", 45, 320),
    YEW("Yew tree", 60, 400),
    MAGIC("Magic tree", 75, 480),
    FRUIT("Fruit tree (orange/curry/etc.)", 27, 960),
    TEAK("Teak hardwood", 35, 4480),
    MAHOGANY("Mahogany hardwood", 55, 5120);

    private final String label;
    private final int farmingLevel;
    private final int minutes;

    TreeTimerOption(String label, int farmingLevel, int minutes)
    {
        this.label = label;
        this.farmingLevel = farmingLevel;
        this.minutes = minutes;
    }

    public String getLabel() { return label; }
    public int getFarmingLevel() { return farmingLevel; }
    public int getMinutes() { return minutes; }

    @Override
    public String toString()
    {
        return label;
    }
}

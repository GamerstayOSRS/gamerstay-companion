package com.ironassistant.routines;

public class RoutineTimerState
{
    public long birdhouseReadyAtMillis;
    public long herbReadyAtMillis;
    public long treeReadyAtMillis;
    public String treeLabel;

    public RoutineTimerState copy()
    {
        RoutineTimerState copy = new RoutineTimerState();
        copy.birdhouseReadyAtMillis = birdhouseReadyAtMillis;
        copy.herbReadyAtMillis = herbReadyAtMillis;
        copy.treeReadyAtMillis = treeReadyAtMillis;
        copy.treeLabel = treeLabel;
        return copy;
    }
}

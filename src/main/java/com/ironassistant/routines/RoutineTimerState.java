package com.ironassistant.routines;

public class RoutineTimerState
{
    public long birdhouseReadyAtMillis;

    public RoutineTimerState copy()
    {
        RoutineTimerState copy = new RoutineTimerState();
        copy.birdhouseReadyAtMillis = birdhouseReadyAtMillis;
        return copy;
    }
}

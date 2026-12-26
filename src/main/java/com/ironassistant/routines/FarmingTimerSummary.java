package com.ironassistant.routines;

public class FarmingTimerSummary
{
    public enum State
    {
        UNKNOWN,
        EMPTY,
        GROWING,
        READY
    }

    private final String label;
    private final State state;
    private final long readyAtMillis;

    public FarmingTimerSummary(String label, State state, long readyAtMillis)
    {
        this.label = label;
        this.state = state;
        this.readyAtMillis = readyAtMillis;
    }

    public String getLabel()
    {
        return label;
    }

    public State getState()
    {
        return state;
    }

    public long getReadyAtMillis()
    {
        return readyAtMillis;
    }
}

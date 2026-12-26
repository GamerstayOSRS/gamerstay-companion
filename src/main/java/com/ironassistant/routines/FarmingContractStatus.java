package com.ironassistant.routines;

/** Authoritative contract state. Crop timers never imply that a reward is claimable. */
public final class FarmingContractStatus
{
    public enum State { UNKNOWN, NONE, ACTIVE, COMPLETE }

    private final State state;
    private final int cropId;
    private final String crop;

    private FarmingContractStatus(State state, int cropId, String crop)
    {
        this.state = state;
        this.cropId = cropId;
        this.crop = crop == null ? "" : crop.trim();
    }

    public static FarmingContractStatus unknown()
    {
        return new FarmingContractStatus(State.UNKNOWN, 0, "");
    }

    public static FarmingContractStatus observed(int complete, int type, String name)
    {
        if (complete < 0 || type < 0) return unknown();
        return new FarmingContractStatus(complete > 0 ? State.COMPLETE : type > 0 ? State.ACTIVE : State.NONE,
            type, name);
    }

    public State getState() { return state; }
    public int getCropId() { return cropId; }
    public String getCrop() { return crop; }
    public boolean isKnown() { return state != State.UNKNOWN; }
    public boolean hasContract() { return state == State.ACTIVE || state == State.COMPLETE; }
    public boolean isComplete() { return state == State.COMPLETE; }

    public String summary()
    {
        switch (state)
        {
            case ACTIVE: return "Active contract: " + (crop.isEmpty() ? "crop not identified" : crop);
            case COMPLETE: return "Ready to turn in" + (crop.isEmpty() ? "" : ": " + crop) + " · Return to Jane";
            case NONE: return "No active contract";
            default: return "Contract: checking after login";
        }
    }
}

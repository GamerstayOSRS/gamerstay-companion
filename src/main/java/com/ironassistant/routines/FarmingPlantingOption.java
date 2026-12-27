package com.ironassistant.routines;

/** One unlocked planting option ordered by Gamerstay Assistant's utility preference. */
public final class FarmingPlantingOption
{
    private final String seedName;
    private final String cropName;
    private final int requiredFarmingLevel;
    private final int seedsPerPatch;
    private final int totalOwned;
    private final String reason;

    public FarmingPlantingOption(String seedName, String cropName, int requiredFarmingLevel,
                                 int seedsPerPatch, int totalOwned, String reason)
    {
        this.seedName = seedName == null ? "" : seedName;
        this.cropName = cropName == null ? "" : cropName;
        this.requiredFarmingLevel = Math.max(1, requiredFarmingLevel);
        this.seedsPerPatch = Math.max(1, seedsPerPatch);
        this.totalOwned = Math.max(0, totalOwned);
        this.reason = reason == null ? "" : reason;
    }

    public String getSeedName() { return seedName; }
    public String getCropName() { return cropName; }
    public int getRequiredFarmingLevel() { return requiredFarmingLevel; }
    public int getSeedsPerPatch() { return seedsPerPatch; }
    public int getTotalOwned() { return totalOwned; }
    public String getReason() { return reason; }
    public int getPatchCapacity() { return totalOwned / seedsPerPatch; }
}

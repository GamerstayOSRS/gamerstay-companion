package com.ironassistant.routines;

/**
 * Bank-aware planting advice for a Farming patch.
 *
 * The recommendation intentionally keeps two ideas separate:
 * - preferred: the crop Gamerstay Assistant would ideally choose for the account;
 * - best available: the strongest sensible unlocked option currently detected
 *   in inventory, bank, or Group Storage.
 */
public final class PlantingRecommendation
{
    private final String seedName;
    private final String cropName;
    private final int requiredFarmingLevel;
    private final int seedsPerPatch;
    private final int bankCount;
    private final int groupStorageCount;
    private final int inventoryCount;
    private final String reason;
    private final String nerLookupName;
    private final boolean patchTypeKnown;

    private final String preferredSeedName;
    private final String preferredCropName;
    private final String preferredReason;
    private final boolean ownedChoiceAvailable;

    public PlantingRecommendation(String seedName,
                                  String cropName,
                                  int requiredFarmingLevel,
                                  int seedsPerPatch,
                                  int bankCount,
                                  int groupStorageCount,
                                  int inventoryCount,
                                  String reason,
                                  String nerLookupName,
                                  boolean patchTypeKnown,
                                  String preferredSeedName,
                                  String preferredCropName,
                                  String preferredReason,
                                  boolean ownedChoiceAvailable)
    {
        this.seedName = seedName == null ? "" : seedName;
        this.cropName = cropName == null ? "" : cropName;
        this.requiredFarmingLevel = requiredFarmingLevel;
        this.seedsPerPatch = Math.max(1, seedsPerPatch);
        this.bankCount = Math.max(0, bankCount);
        this.groupStorageCount = Math.max(0, groupStorageCount);
        this.inventoryCount = Math.max(0, inventoryCount);
        this.reason = reason == null ? "" : reason;
        this.nerLookupName = nerLookupName == null || nerLookupName.trim().isEmpty() ? this.cropName : nerLookupName;
        this.patchTypeKnown = patchTypeKnown;
        this.preferredSeedName = preferredSeedName == null ? "" : preferredSeedName;
        this.preferredCropName = preferredCropName == null ? "" : preferredCropName;
        this.preferredReason = preferredReason == null ? "" : preferredReason;
        this.ownedChoiceAvailable = ownedChoiceAvailable;
    }

    /** Best sensible option actually available now, or preferred target when no suitable seed is owned. */
    public String getSeedName() { return seedName; }
    public String getCropName() { return cropName; }
    public int getRequiredFarmingLevel() { return requiredFarmingLevel; }
    public int getSeedsPerPatch() { return seedsPerPatch; }
    public int getBankCount() { return bankCount; }
    public int getGroupStorageCount() { return groupStorageCount; }
    public int getInventoryCount() { return inventoryCount; }
    public String getReason() { return reason; }
    public String getNerLookupName() { return nerLookupName; }
    public boolean isPatchTypeKnown() { return patchTypeKnown; }

    /** Ideal account-oriented target, independent of current seed stock. */
    public String getPreferredSeedName() { return preferredSeedName; }
    public String getPreferredCropName() { return preferredCropName; }
    public String getPreferredReason() { return preferredReason; }
    public boolean hasOwnedChoiceAvailable() { return ownedChoiceAvailable; }

    public int getTotalAvailable()
    {
        return bankCount + groupStorageCount + inventoryCount;
    }

    public boolean hasEnoughForPatch()
    {
        return ownedChoiceAvailable && getTotalAvailable() >= seedsPerPatch;
    }

    public boolean preferredMatchesBestAvailable()
    {
        return preferredSeedName != null && preferredSeedName.equalsIgnoreCase(seedName);
    }

    public String getAvailabilityLabel()
    {
        if (seedName == null || seedName.isEmpty())
        {
            return "";
        }
        StringBuilder out = new StringBuilder();
        if (inventoryCount > 0)
        {
            out.append(inventoryCount).append(" inventory");
        }
        if (bankCount > 0)
        {
            if (out.length() > 0) out.append(" • ");
            out.append(bankCount).append(" bank");
        }
        if (groupStorageCount > 0)
        {
            if (out.length() > 0) out.append(" • ");
            out.append(groupStorageCount).append(" Group Storage");
        }
        if (out.length() == 0)
        {
            out.append("none");
        }
        return out.toString();
    }
}

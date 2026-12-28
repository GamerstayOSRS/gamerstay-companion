package com.ironassistant.routines;

import com.ironassistant.Catalog;
import com.google.gson.JsonObject;
import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import javax.inject.Singleton;
import net.runelite.client.plugins.timetracking.Tab;

/**
 * Local, bank-aware planting advice for Ironman/GIM accounts.
 *
 * The ordering is intentionally utility-first rather than pure GE value. Herbs
 * prefer high-impact Herblore supplies; allotments/flowers prefer useful
 * secondaries; normal and fruit trees prefer the best XP seed the account can
 * actually plant and currently owns.
 */
@Singleton
public class FarmingPlantingRecommendationService
{
    private static final java.util.Map<Tab, List<Candidate>> CROPS = new java.util.EnumMap<>(Tab.class);

    static
    {
        Catalog.read("routines/planting.json").entrySet().forEach(entry -> {
            List<Candidate> crops = new java.util.ArrayList<>();
            entry.getValue().getAsJsonArray().forEach(item -> {
                JsonObject row = item.getAsJsonObject();
                crops.add(c(row.get("seedName").getAsString(), row.get("cropName").getAsString(),
                    row.get("requiredFarmingLevel").getAsInt(), row.get("seedsPerPatch").getAsInt(),
                    row.get("reason").getAsString()));
            });
            CROPS.put(Tab.valueOf(entry.getKey()), List.copyOf(crops));
        });
    }

    /**
     * Return every unlocked planting option in authored utility order with live
     * inventory/bank/GIM stock. Smart Run Prep uses this to build mixed-stock
     * circuits instead of requiring one seed type to cover every patch.
     */
    public List<FarmingPlantingOption> getUnlockedOptions(Tab tab,
                                                           FarmingPatchSnapshot patch,
                                                           int farmingLevel,
                                                           ContainerSnapshot bank,
                                                           ContainerSnapshot groupStorage,
                                                           List<ItemStackSnapshot> inventory)
    {
        List<Candidate> candidates = candidatesFor(tab, patch);
        if (candidates.isEmpty())
        {
            return Collections.emptyList();
        }

        List<FarmingPlantingOption> out = new ArrayList<>();
        for (Candidate candidate : candidates)
        {
            if (farmingLevel < candidate.requiredFarmingLevel)
            {
                continue;
            }
            out.add(new FarmingPlantingOption(
                candidate.seedName, candidate.cropName, candidate.requiredFarmingLevel,
                candidate.seedsPerPatch, totalOwned(candidate, bank, groupStorage, inventory),
                candidate.reason));
        }
        return Collections.unmodifiableList(out);
    }

    public PlantingRecommendation recommend(Tab tab,
                                             FarmingPatchSnapshot patch,
                                             int farmingLevel,
                                             int herbloreLevel,
                                             ContainerSnapshot bank,
                                             ContainerSnapshot groupStorage,
                                             List<ItemStackSnapshot> inventory)
    {
        return recommend(tab, patch, farmingLevel, herbloreLevel, bank, groupStorage, inventory, null);
    }

    public PlantingRecommendation recommend(Tab tab,
                                             FarmingPatchSnapshot patch,
                                             int farmingLevel,
                                             int herbloreLevel,
                                             ContainerSnapshot bank,
                                             ContainerSnapshot groupStorage,
                                             List<ItemStackSnapshot> inventory,
                                             String farmingContractName)
    {
        List<Candidate> candidates = candidatesFor(tab, patch);
        if (tab == Tab.SPECIAL && isFarmingGuildPatch(patch))
        {
            List<Candidate> contractSpecial = specialContractCandidates(farmingContractName);
            if (!contractSpecial.isEmpty())
            {
                candidates = contractSpecial;
            }
        }
        if (candidates.isEmpty())
        {
            return new PlantingRecommendation(
                "", "", 1, 1, 0, 0, 0,
                specialUnknownReason(tab, patch), "", false,
                "", "", "", false);
        }

        List<Candidate> unlocked = new ArrayList<>();
        for (Candidate candidate : candidates)
        {
            if (farmingLevel >= candidate.requiredFarmingLevel)
            {
                unlocked.add(candidate);
            }
        }

        if (unlocked.isEmpty())
        {
            Candidate first = lowestRequirement(candidates);
            String reason = "Requires " + first.requiredFarmingLevel
                + " Farming; no plantable option in this category is unlocked yet.";
            return build(first, first, bank, groupStorage, inventory, reason, false, true);
        }

        // At the Farming Guild, an active Farming Contract should take priority
        // over the generic account preference. Do not recommend filling that
        // contract patch with some other crop merely because its seed is abundant.
        Candidate contractCandidate = findContractCandidate(unlocked, farmingContractName);
        Candidate contractTarget = isFarmingGuildPatch(patch) ? contractCandidate : null;

        // Preferred is otherwise the authored account-oriented choice independent
        // of stock. This remains stable as seeds move between inventory/bank/GIM.
        Candidate preferred = contractTarget != null ? contractTarget : unlocked.get(0);

        // Best available is the strongest sensible unlocked option that can fill
        // the patch. On the Farming Guild contract patch, only the contract crop
        // qualifies as the practical choice; planting a fallback would delay it.
        Candidate bestAvailable = null;
        if (contractTarget != null)
        {
            if (totalOwned(contractTarget, bank, groupStorage, inventory) >= contractTarget.seedsPerPatch)
            {
                bestAvailable = contractTarget;
            }
        }
        else
        {
            for (Candidate candidate : unlocked)
            {
                int available = totalOwned(candidate, bank, groupStorage, inventory);
                // If this same crop is needed for an active Farming Contract,
                // keep one planting's worth in reserve at non-Guild patches.
                // This prevents an earlier herb stop from consuming the only
                // seed Gamerstay Assistant just told the player to save for the Guild.
                if (contractCandidate != null && candidate == contractCandidate)
                {
                    available = Math.max(0, available - contractCandidate.seedsPerPatch);
                }
                if (available >= candidate.seedsPerPatch)
                {
                    bestAvailable = candidate;
                    break;
                }
            }
        }

        if (bestAvailable == null)
        {
            String missingReason = contractTarget != null
                ? "Farming Contract: " + farmingContractName + ". Save this Farming Guild patch for the contract; you do not currently have the required seed."
                : preferred.reason + ". You do not currently have a usable seed in your inventory, bank, or Group Storage.";
            return build(preferred, preferred, bank, groupStorage, inventory, missingReason, false, true);
        }

        String chosenReason = contractTarget != null
            ? "Farming Contract: " + farmingContractName + ". Plant the contract crop here before using a general recommendation."
            : bestAvailable.reason + (contractCandidate != null && bestAvailable == contractCandidate
                ? ". One planting's worth is being kept in reserve for your active Farming Contract." : "");
        return build(bestAvailable, preferred, bank, groupStorage, inventory,
            chosenReason, true, true);
    }

    private static PlantingRecommendation build(Candidate bestAvailable,
                                                 Candidate preferred,
                                                 ContainerSnapshot bank,
                                                 ContainerSnapshot groupStorage,
                                                 List<ItemStackSnapshot> inventory,
                                                 String reason,
                                                 boolean ownedChoiceAvailable,
                                                 boolean known)
    {
        return new PlantingRecommendation(
            bestAvailable.seedName,
            bestAvailable.cropName,
            bestAvailable.requiredFarmingLevel,
            bestAvailable.seedsPerPatch,
            count(bestAvailable.seedName, bank),
            count(bestAvailable.seedName, groupStorage),
            count(bestAvailable.seedName, inventory),
            reason,
            bestAvailable.cropName,
            known,
            preferred.seedName,
            preferred.cropName,
            preferred.reason,
            ownedChoiceAvailable);
    }

    private static int totalOwned(Candidate candidate,
                                  ContainerSnapshot bank,
                                  ContainerSnapshot groupStorage,
                                  List<ItemStackSnapshot> inventory)
    {
        return count(candidate.seedName, bank)
            + count(candidate.seedName, groupStorage)
            + count(candidate.seedName, inventory);
    }

    private static boolean isFarmingGuildPatch(FarmingPatchSnapshot patch)
    {
        return patch != null && normalize(patch.getTitle()).contains("farming guild");
    }

    private static Candidate findContractCandidate(List<Candidate> candidates, String contractName)
    {
        String contract = normalize(farmingContractNameClean(contractName));
        if (contract.isEmpty())
        {
            return null;
        }
        for (Candidate candidate : candidates)
        {
            String seed = normalize(candidate.seedName).replace(" seed", "");
            String crop = normalize(candidate.cropName).replace(" tree", "").replace(" weed", "");
            if (contract.contains(seed) || seed.contains(contract) || contract.contains(crop) || crop.contains(contract))
            {
                return candidate;
            }
        }
        return null;
    }

    private static String farmingContractNameClean(String value)
    {
        if (value == null) return "";
        String out = value.trim();
        if (out.toLowerCase(Locale.ROOT).startsWith("farming contract:"))
        {
            out = out.substring("farming contract:".length()).trim();
        }
        int dash = out.indexOf('—');
        return dash >= 0 ? out.substring(0, dash).trim() : out;
    }

    private static List<Candidate> candidatesFor(Tab tab, FarmingPatchSnapshot patch)
    {
        if (tab == null)
        {
            return Collections.emptyList();
        }
        return tab == Tab.SPECIAL ? specialCandidates(patch) : CROPS.getOrDefault(tab, List.of());
    }

    private static List<Candidate> specialContractCandidates(String contractName)
    {
        String contract = normalize(farmingContractNameClean(contractName));
        if (contract.isEmpty())
        {
            return Collections.emptyList();
        }
        if (contract.contains("potato cactus"))
        {
            return Collections.singletonList(c("Potato cactus seed", "Potato cactus", 64, 1, "Farming Contract crop"));
        }
        if (contract.contains("cactus"))
        {
            return Collections.singletonList(c("Cactus seed", "Cactus", 55, 1, "Farming Contract crop"));
        }
        if (contract.contains("redwood"))
        {
            return Collections.singletonList(c("Redwood tree seed", "Redwood tree", 90, 1, "Farming Contract crop"));
        }
        if (contract.contains("celastrus"))
        {
            return Collections.singletonList(c("Celastrus seed", "Celastrus tree", 85, 1, "Farming Contract crop"));
        }
        return Collections.emptyList();
    }

    private static List<Candidate> specialCandidates(FarmingPatchSnapshot patch)
    {
        String title = patch == null || patch.getTitle() == null ? "" : patch.getTitle().toLowerCase(Locale.ROOT);
        String crop = patch == null || patch.getCrop() == null ? "" : patch.getCrop().toLowerCase(Locale.ROOT);
        String combined = title + " " + crop;

        if (combined.contains("seaweed"))
        {
            return Collections.singletonList(c("Seaweed spore", "Giant seaweed", 23, 1, "Excellent Ironman Crafting supply through molten glass"));
        }
        if (combined.contains("mahogany") || combined.contains("teak") || combined.contains("hardwood"))
        {
            return Arrays.asList(
                c("Mahogany seed", "Mahogany tree", 55, 1, "Best classic hardwood-tree XP"),
                c("Teak seed", "Teak tree", 35, 1, "Excellent long-cycle Farming XP from hardwood patches"));
        }
        if (combined.contains("potato cactus"))
        {
            return Collections.singletonList(c("Potato cactus seed", "Potato cactus", 64, 1, "Useful Herblore secondary supply"));
        }
        if (combined.contains("cactus") || title.contains("al kharid"))
        {
            return Collections.singletonList(c("Cactus seed", "Cactus", 55, 1, "Cactus spines are useful tree-protection/payment items"));
        }
        if (combined.contains("mushroom"))
        {
            return Collections.singletonList(c("Mushroom spore", "Mushroom", 53, 1, "Useful specialty Farming XP and mushroom supply"));
        }
        if (combined.contains("belladonna") || title.contains("draynor manor"))
        {
            return Collections.singletonList(c("Belladonna seed", "Nightshade", 63, 1, "Specialty crop used in several niche recipes/activities"));
        }
        if (combined.contains("calquat") || title.contains("tai bwo wannai"))
        {
            return Collections.singletonList(c("Calquat tree seed", "Calquat tree", 72, 1, "Excellent long-cycle specialty-tree Farming XP"));
        }
        if (combined.contains("celastrus"))
        {
            return Collections.singletonList(c("Celastrus seed", "Celastrus tree", 85, 1, "High Farming XP and celastrus bark supply"));
        }
        if (combined.contains("redwood"))
        {
            return Collections.singletonList(c("Redwood tree seed", "Redwood tree", 90, 1, "Very high long-cycle Farming XP"));
        }
        if (combined.contains("spirit"))
        {
            return Collections.singletonList(c("Spirit seed", "Spirit tree", 83, 1, "Major transportation unlock and strong Farming XP"));
        }
        if (combined.contains("crystal"))
        {
            return Collections.singletonList(c("Crystal acorn", "Crystal tree", 74, 1, "Large Farming XP drop when a crystal patch is available"));
        }

        return Collections.emptyList();
    }

    private static String specialUnknownReason(Tab tab, FarmingPatchSnapshot patch)
    {
        if (tab == Tab.SPECIAL)
        {
            String where = patch == null || patch.getTitle() == null ? "this Special patch" : patch.getTitle();
            return "Gamerstay Assistant cannot identify the exact Special patch at " + where
                + " while it is empty or unknown. Check the patch, NER, or the Wiki before choosing a seed.";
        }
        return "No planting suggestion is available for this patch type yet.";
    }

    private static Candidate lowestRequirement(List<Candidate> candidates)
    {
        Candidate best = candidates.get(0);
        for (Candidate c : candidates)
        {
            if (c.requiredFarmingLevel < best.requiredFarmingLevel)
            {
                best = c;
            }
        }
        return best;
    }

    private static int count(String name, ContainerSnapshot container)
    {
        if (container == null)
        {
            return 0;
        }
        return count(name, container.items);
    }

    private static int count(String name, List<ItemStackSnapshot> items)
    {
        if (name == null || items == null)
        {
            return 0;
        }
        String target = normalize(name);
        int total = 0;
        for (ItemStackSnapshot item : items)
        {
            if (item != null && target.equals(normalize(item.name)))
            {
                total += Math.max(0, item.quantity);
            }
        }
        return total;
    }

    private static String normalize(String text)
    {
        return text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
    }

    private static Candidate c(String seedName, String cropName, int level, int seedsPerPatch, String reason)
    {
        return new Candidate(seedName, cropName, level, seedsPerPatch, reason);
    }

    private static final class Candidate
    {
        private final String seedName;
        private final String cropName;
        private final int requiredFarmingLevel;
        private final int seedsPerPatch;
        private final String reason;

        private Candidate(String seedName, String cropName, int requiredFarmingLevel, int seedsPerPatch, String reason)
        {
            this.seedName = seedName;
            this.cropName = cropName;
            this.requiredFarmingLevel = requiredFarmingLevel;
            this.seedsPerPatch = seedsPerPatch;
            this.reason = reason;
        }
    }
}

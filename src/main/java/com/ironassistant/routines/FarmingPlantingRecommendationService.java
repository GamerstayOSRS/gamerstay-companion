package com.ironassistant.routines;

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
    private static final List<Candidate> HERBS = Arrays.asList(
        c("Snapdragon seed", "Snapdragon", 62, 1, "High-value super restore supply for later Herblore"),
        c("Ranarr seed", "Ranarr weed", 32, 1, "Prayer potion supply is one of the most useful Ironman herb sinks"),
        c("Toadflax seed", "Toadflax", 38, 1, "Useful now for agility potions and later for Saradomin brews"),
        c("Kwuarm seed", "Kwuarm", 56, 1, "Super strength potion supply"),
        c("Avantoe seed", "Avantoe", 50, 1, "Super energy potion supply and useful Herblore XP"),
        c("Irit seed", "Irit leaf", 44, 1, "Easy super attack secondaries make these efficient Herblore XP"),
        c("Cadantine seed", "Cadantine", 67, 1, "Super defence potion supply"),
        c("Lantadyme seed", "Lantadyme", 73, 1, "Antifire and magic potion supply"),
        c("Dwarf weed seed", "Dwarf weed", 79, 1, "Ranging potion supply"),
        c("Torstol seed", "Torstol", 85, 1, "Late-game super combat and high-level Herblore supply"),
        c("Harralander seed", "Harralander", 26, 1, "Good early Herblore XP with common secondaries"),
        c("Tarromin seed", "Tarromin", 19, 1, "Early Herblore XP when better herb seeds are scarce"),
        c("Guam seed", "Guam leaf", 9, 1, "Useful early herb option"),
        c("Marrentill seed", "Marrentill", 14, 1, "Useful early herb option")
    );

    private static final List<Candidate> ALLOTMENTS = Arrays.asList(
        c("Snape grass seed", "Snape grass", 61, 3, "Excellent Prayer potion secondary supply"),
        c("Watermelon seed", "Watermelon", 47, 3, "Strong Farming XP and excellent supercompost/ultracompost material"),
        c("Strawberry seed", "Strawberry", 31, 3, "Best useful mid-level allotment when watermelons are locked"),
        c("Sweetcorn seed", "Sweetcorn", 20, 3, "Useful food ingredient and solid mid-level Farming XP"),
        c("Tomato seed", "Tomato", 12, 3, "Useful early allotment option"),
        c("Cabbage seed", "Cabbage", 7, 3, "Useful early allotment option"),
        c("Onion seed", "Onion", 5, 3, "Useful early allotment option"),
        c("Potato seed", "Potato", 1, 3, "Useful early allotment option")
    );

    private static final List<Candidate> FLOWERS = Arrays.asList(
        c("Limpwurt seed", "Limpwurt root", 26, 1, "Very useful Strength potion secondary for Ironmen"),
        c("White lily seed", "White lily", 58, 1, "Useful protection crop when you have spare rare seeds"),
        c("Nasturtium seed", "Nasturtium", 24, 1, "Useful allotment protection crop"),
        c("Woad seed", "Woad", 25, 1, "Farming Contract / dye crop when requested"),
        c("Rosemary seed", "Rosemary", 11, 1, "Useful early flower option"),
        c("Marigold seed", "Marigold", 2, 1, "Useful early flower option")
    );

    private static final List<Candidate> HOPS = Arrays.asList(
        c("Wildblood seed", "Wildblood hops", 28, 4, "Highest standard hop tier for Farming XP"),
        c("Krandorian seed", "Krandorian hops", 21, 4, "Good hop XP if Wildblood seeds are unavailable"),
        c("Yanillian seed", "Yanillian hops", 16, 4, "Useful mid-level hop and common quest/payment item"),
        c("Jute seed", "Jute fibre", 13, 3, "Useful for drift nets and a reasonable low-level hop patch use"),
        c("Asgarnian seed", "Asgarnian hops", 8, 4, "Useful low-level hop option"),
        c("Hammerstone seed", "Hammerstone hops", 4, 4, "Useful low-level hop option"),
        c("Barley seed", "Barley", 3, 4, "Useful low-level hop option")
    );

    private static final List<Candidate> BUSHES = Arrays.asList(
        c("Whiteberry seed", "White berries", 59, 1, "Important Super defence potion secondary supply"),
        c("Poison ivy seed", "Poison ivy berries", 70, 1, "Useful protection/payment crop and strong bush XP"),
        c("Jangerberry seed", "Jangerberries", 48, 1, "Useful potion/quest ingredient and good bush XP"),
        c("Dwellberry seed", "Dwellberries", 36, 1, "Best standard bush tier available in the mid 30s"),
        c("Cadavaberry seed", "Cadava berries", 22, 1, "Useful mid-level bush option"),
        c("Redberry seed", "Redberries", 10, 1, "Useful low-level bush option")
    );

    private static final List<Candidate> TREES = Arrays.asList(
        c("Magic seed", "Magic tree", 75, 1, "Best standard tree XP when you can spare the seed"),
        c("Yew seed", "Yew tree", 60, 1, "Excellent tree XP"),
        c("Maple seed", "Maple tree", 45, 1, "Big XP upgrade over willow once 45 Farming is reached"),
        c("Willow seed", "Willow tree", 30, 1, "Best standard tree XP available before maple"),
        c("Acorn", "Oak tree", 15, 1, "Useful early tree XP")
    );

    private static final List<Candidate> FRUIT_TREES = Arrays.asList(
        c("Dragonfruit tree seed", "Dragonfruit tree", 81, 1, "Best standard fruit-tree XP"),
        c("Palm tree seed", "Palm tree", 68, 1, "Excellent fruit-tree XP and coconuts are useful protection/payment items"),
        c("Papaya tree seed", "Papaya tree", 57, 1, "Strong fruit-tree XP"),
        c("Pineapple seed", "Pineapple tree", 51, 1, "Strong XP and pineapples are useful for supercompost"),
        c("Curry tree seed", "Curry tree", 42, 1, "Best standard fruit-tree XP from 42 Farming"),
        c("Orange tree seed", "Orange tree", 39, 1, "Best standard fruit-tree XP before curry"),
        c("Banana tree seed", "Banana tree", 33, 1, "Good early fruit-tree XP"),
        c("Apple tree seed", "Apple tree", 27, 1, "Entry-level fruit-tree XP")
    );

    private static final List<Candidate> GRAPES = Collections.singletonList(
        c("Grape seed", "Grapes", 36, 1, "Useful Cooking supply and worthwhile vinery XP when you have seeds")
    );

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
        switch (tab)
        {
            case HERB: return HERBS;
            case ALLOTMENT: return ALLOTMENTS;
            case FLOWER: return FLOWERS;
            case HOPS: return HOPS;
            case BUSH: return BUSHES;
            case TREE: return TREES;
            case FRUIT_TREE: return FRUIT_TREES;
            case GRAPE: return GRAPES;
            case SPECIAL: return specialCandidates(patch);
            default: return Collections.emptyList();
        }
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

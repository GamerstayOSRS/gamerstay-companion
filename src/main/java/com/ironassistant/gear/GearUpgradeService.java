package com.ironassistant.gear;

import com.ironassistant.Catalog;
import com.google.gson.JsonObject;
import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Curated Ironman gear milestone advisor.
 *
 * This is intentionally not a BIS calculator. It only compares audited,
 * broadly useful upgrade paths where a simple tier comparison is meaningful.
 * Task-specific gear (for example Slayer protection items) stays in the task
 * detail system instead of being duplicated here.
 */
@Singleton
public class GearUpgradeService
{
    private static final String WIKI = "https://oldschool.runescape.wiki/w/";

    private static final Map<GearStyle, List<Path>> PATHS = new java.util.EnumMap<>(GearStyle.class);

    static
    {
        Catalog.read("gear/armour.json").entrySet().forEach(entry -> {
            List<Path> paths = new ArrayList<>();
            entry.getValue().getAsJsonArray().forEach(row -> paths.add(new Path(row.getAsJsonObject())));
            PATHS.put(GearStyle.valueOf(entry.getKey()), List.copyOf(paths));
        });
    }

    @Inject public GearUpgradeService() {}

    public GearUpgradePlan analyze(AccountSnapshot snapshot, GearStyle style)
    {
        GearStyle chosen = style == null ? GearStyle.MELEE : style;
        if (snapshot == null)
        {
            return GearUpgradePlan.empty(chosen, "Press Refresh account to compare your equipped gear with your bank and Group Storage.");
        }

        List<GearUpgrade> equipNow = new ArrayList<>();
        List<GearUpgrade> next = new ArrayList<>();
        List<GearUpgrade> later = new ArrayList<>();

        GearUpgrade weaponGoal = WeaponPath.forStyle(chosen).analyze(snapshot, equipNow);
        for (Path path : PATHS.getOrDefault(chosen, Collections.emptyList()))
        {
            evaluatePath(snapshot, path, equipNow, next, later);
        }

        Comparator<GearUpgrade> byScore = Comparator
            .comparingInt(GearUpgrade::getScore).reversed()
            .thenComparing(GearUpgrade::getSlot, String.CASE_INSENSITIVE_ORDER);
        equipNow.sort(byScore);
        next.sort(byScore);
        later.sort(byScore);

        // Keep the normal view decision-focused. The complete audited path can
        // grow later without turning the sidebar into another wall of text.
        if (next.size() > 5)
        {
            later.addAll(next.subList(5, next.size()));
            next = new ArrayList<>(next.subList(0, 5));
        }

        String status = equipNow.size() + " ready • " + next.size() + " other goal" + (next.size() == 1 ? "" : "s");
        return new GearUpgradePlan(chosen, weaponGoal, equipNow, next, later, status);
    }

    private void evaluatePath(AccountSnapshot snapshot, Path path,
                              List<GearUpgrade> equipNow, List<GearUpgrade> next,
                              List<GearUpgrade> later)
    {
        String equipped = equippedAt(snapshot, path.slotIndex);
        int equippedTier = path.indexOf(equipped);

        // Unknown equipped gear is never called worse than one of our curated
        // items. We can still use known banked tiers to reason about the next
        // milestone for the selected combat style.
        int bestOwned = -1;
        for (int i = 0; i < path.tiers.size(); i++)
        {
            if (owns(snapshot, path.tiers.get(i)))
            {
                bestOwned = i;
            }
        }

        // Only call something an immediate equipment upgrade if the current
        // item is either empty or part of this audited path. Unknown gear may
        // be stronger than our curated list, so we refuse to guess.
        if (bestOwned >= 0 && bestOwned > equippedTier && (equipped.isEmpty() || equippedTier >= 0))
        {
            Tier owned = path.tiers.get(bestOwned);
            List<String> blockers = blockers(snapshot, owned);
            if (blockers.isEmpty())
            {
                equipNow.add(toUpgrade(path, equipped, owned, actualOwnedMatcher(snapshot, owned),
                    GearUpgrade.State.EQUIP_NOW, path.value + 100, blockers, false));
            }
        }

        boolean comparisonUncertain = !equipped.isEmpty() && equippedTier < 0;
        String comparisonItem = equippedTier >= 0 ? equipped
            : (bestOwned >= 0 ? path.tiers.get(bestOwned).name : equipped);
        int baseline = Math.max(equippedTier, bestOwned);
        for (int i = baseline + 1; i < path.tiers.size(); i++)
        {
            Tier target = path.tiers.get(i);
            if (owns(snapshot, target))
            {
                continue;
            }
            if (!target.recommendable)
            {
                continue;
            }
            List<String> blockers = blockers(snapshot, target);
            int gap = blockerGap(snapshot, target);
            int score = path.value + target.value - Math.min(90, gap * 4) - blockers.size() * 6;
            GearUpgrade.State state = gap <= 8 && blockers.size() <= 2
                ? GearUpgrade.State.NEXT_TARGET : GearUpgrade.State.LATER;
            GearUpgrade upgrade = toUpgrade(path, comparisonItem, target, target.primaryMatcher(),
                state, score, blockers, comparisonUncertain);
            if (state == GearUpgrade.State.NEXT_TARGET)
            {
                next.add(upgrade);
            }
            else
            {
                later.add(upgrade);
            }
            // One missing target per slot is enough for the normal advisor.
            break;
        }
    }

    private GearUpgrade toUpgrade(Path path, String equipped, Tier target, String itemMatcher,
                                  GearUpgrade.State state, int score, List<String> blockers,
                                  boolean comparisonUncertain)
    {
        String current = equipped.isEmpty() ? "Nothing equipped" : equipped;
        return new GearUpgrade(path.slot, current, target.name, itemMatcher,
            target.reason, target.requirementText(), target.source,
            WIKI + target.wikiSlug, state, score, blockers, comparisonUncertain);
    }

    private static String equippedAt(AccountSnapshot snapshot, int slot)
    {
        if (snapshot.equipment == null) return "";
        for (ItemStackSnapshot item : snapshot.equipment)
        {
            if (item != null && item.slot == slot && item.name != null)
            {
                return item.name.trim();
            }
        }
        return "";
    }

    private static boolean owns(AccountSnapshot snapshot, Tier tier)
    {
        return contains(snapshot.inventory, tier.matchers)
            || contains(snapshot.equipment, tier.matchers)
            || contains(snapshot.bank == null ? null : snapshot.bank.items, tier.matchers)
            || contains(snapshot.groupStorage == null ? null : snapshot.groupStorage.items, tier.matchers);
    }

    private static String actualOwnedMatcher(AccountSnapshot snapshot, Tier tier)
    {
        for (String matcher : tier.matchers)
        {
            if (contains(snapshot.inventory, Collections.singletonList(matcher))
                || contains(snapshot.equipment, Collections.singletonList(matcher))
                || contains(snapshot.bank == null ? null : snapshot.bank.items, Collections.singletonList(matcher))
                || contains(snapshot.groupStorage == null ? null : snapshot.groupStorage.items, Collections.singletonList(matcher)))
            {
                return matcher;
            }
        }
        return tier.primaryMatcher();
    }

    private static boolean contains(List<ItemStackSnapshot> items, List<String> matchers)
    {
        if (items == null) return false;
        for (ItemStackSnapshot item : items)
        {
            if (item == null || item.name == null || item.quantity <= 0) continue;
            String name = normalize(item.name);
            for (String matcher : matchers)
            {
                if (name.equals(normalize(matcher)) || name.contains(normalize(matcher)))
                {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<String> blockers(AccountSnapshot snapshot, Tier tier)
    {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Integer> requirement : tier.skills.entrySet())
        {
            int level = level(snapshot, requirement.getKey());
            if (level < requirement.getValue())
            {
                out.add(title(requirement.getKey()) + " " + requirement.getValue()
                    + " (you: " + level + ")");
            }
        }
        for (String quest : tier.quests)
        {
            if (!questFinished(snapshot, quest))
            {
                out.add("Quest: " + quest);
            }
        }
        if ("Dragon defender".equals(tier.name))
        {
            int attack = level(snapshot, "attack");
            int strength = level(snapshot, "strength");
            if (attack < 99 && strength < 99 && attack + strength < 130)
            {
                out.add("Warriors' Guild: Attack + Strength 130 (you: " + (attack + strength) + ")");
            }
        }
        if (tier.recommendedCombat > 0 && snapshot.account != null
            && snapshot.account.combatLevel < tier.recommendedCombat)
        {
            out.add("Recommended around combat " + tier.recommendedCombat
                + " (you: " + snapshot.account.combatLevel + ")");
        }
        return out;
    }

    private static int blockerGap(AccountSnapshot snapshot, Tier tier)
    {
        int gap = 0;
        for (Map.Entry<String, Integer> requirement : tier.skills.entrySet())
        {
            gap += Math.max(0, requirement.getValue() - level(snapshot, requirement.getKey()));
        }
        // A missing quest is a meaningful blocker but not treated like 50 skill levels.
        for (String quest : tier.quests)
        {
            if (!questFinished(snapshot, quest)) gap += 4;
        }
        if ("Dragon defender".equals(tier.name))
        {
            int sum = level(snapshot, "attack") + level(snapshot, "strength");
            if (level(snapshot, "attack") < 99 && level(snapshot, "strength") < 99)
            {
                gap += Math.max(0, 130 - sum) / 3;
            }
        }
        if (tier.recommendedCombat > 0 && snapshot.account != null)
        {
            gap += Math.max(0, tier.recommendedCombat - snapshot.account.combatLevel) / 2;
        }
        return gap;
    }

    static int level(AccountSnapshot snapshot, String skill)
    {
        AccountSnapshot.SkillSnapshot value = snapshot.skills == null ? null : snapshot.skills.get(skill.toLowerCase(Locale.ROOT));
        return value == null ? 0 : value.level;
    }

    static boolean questFinished(AccountSnapshot snapshot, String quest)
    {
        if (snapshot.quests == null || snapshot.quests.finished == null) return false;
        for (String finished : snapshot.quests.finished)
        {
            if (finished != null && finished.equalsIgnoreCase(quest)) return true;
        }
        return false;
    }

    static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replace('’', '\'').trim();
    }

    static String title(String value)
    {
        if (value == null || value.isEmpty()) return "Skill";
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private static final class Path
    {
        private final String slot;
        private final int slotIndex;
        private final int value;
        private final List<Tier> tiers;

        private Path(JsonObject row)
        {
            slot = row.get("slot").getAsString();
            slotIndex = row.get("slotIndex").getAsInt();
            value = row.get("value").getAsInt();
            tiers = new ArrayList<>();
            row.getAsJsonArray("tiers").forEach(tier -> tiers.add(new Tier(tier.getAsJsonObject())));
        }

        private int indexOf(String itemName)
        {
            if (itemName == null || itemName.trim().isEmpty()) return -1;
            String name = normalize(itemName);
            for (int i = 0; i < tiers.size(); i++)
            {
                for (String matcher : tiers.get(i).matchers)
                {
                    if (name.equals(normalize(matcher)) || name.contains(normalize(matcher)))
                    {
                        return i;
                    }
                }
            }
            return -1;
        }
    }

    private static final class Tier
    {
        private final String name;
        private final List<String> matchers;
        private final int value;
        private final String reason;
        private final String source;
        private final String wikiSlug;
        private final Map<String, Integer> skills;
        private final List<String> quests;
        private final int recommendedCombat;
        private final boolean recommendable;

        private Tier(JsonObject row)
        {
            name = row.get("name").getAsString();
            matchers = Catalog.strings(row, "matchers");
            value = row.get("value").getAsInt();
            reason = row.get("reason").getAsString();
            source = row.get("source").getAsString();
            wikiSlug = row.get("wikiSlug").getAsString();
            skills = Catalog.levels(row.getAsJsonObject("skills"));
            quests = Catalog.strings(row, "quests");
            recommendedCombat = row.get("recommendedCombat").getAsInt();
            recommendable = row.get("recommendable").getAsBoolean();
        }

        private String primaryMatcher()
        {
            return matchers.isEmpty() ? name : matchers.get(0);
        }

        private String requirementText()
        {
            List<String> parts = new ArrayList<>();
            for (Map.Entry<String, Integer> requirement : skills.entrySet())
            {
                parts.add(title(requirement.getKey()) + " " + requirement.getValue());
            }
            parts.addAll(quests);
            if (recommendedCombat > 0) parts.add("recommended combat " + recommendedCombat);
            return parts.isEmpty() ? "No hard skill/quest blocker" : String.join(" • ", parts);
        }
    }
}

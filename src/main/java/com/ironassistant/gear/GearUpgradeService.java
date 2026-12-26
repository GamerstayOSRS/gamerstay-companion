package com.ironassistant.gear;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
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

    // Equipment container slot indexes used by the OSRS equipment interface.
    private static final int HEAD = 0;
    private static final int CAPE = 1;
    private static final int NECK = 2;
    private static final int WEAPON = 3;
    private static final int BODY = 4;
    private static final int OFFHAND = 5;
    private static final int LEGS = 7;
    private static final int GLOVES = 9;
    private static final int BOOTS = 10;
    private static final int RING = 12;

    private final Map<GearStyle, List<Path>> paths = new LinkedHashMap<>();

    @Inject
    public GearUpgradeService()
    {
        paths.put(GearStyle.MELEE, meleePaths());
        paths.put(GearStyle.RANGED, rangedPaths());
        paths.put(GearStyle.MAGIC, magicPaths());
    }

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

        for (Path path : paths.getOrDefault(chosen, Collections.emptyList()))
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

        String status = "Curated " + chosen.getLabel().toLowerCase(Locale.ROOT)
            + " milestones • " + equipNow.size() + " owned upgrade"
            + (equipNow.size() == 1 ? "" : "s") + " ready • " + next.size() + " realistic target"
            + (next.size() == 1 ? "" : "s");
        return new GearUpgradePlan(chosen, equipNow, next, later, status);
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

    private static int level(AccountSnapshot snapshot, String skill)
    {
        AccountSnapshot.SkillSnapshot value = snapshot.skills.get(skill.toLowerCase(Locale.ROOT));
        return value == null ? 0 : value.level;
    }

    private static boolean questFinished(AccountSnapshot snapshot, String quest)
    {
        if (snapshot.quests == null || snapshot.quests.finished == null) return false;
        for (String finished : snapshot.quests.finished)
        {
            if (finished != null && finished.equalsIgnoreCase(quest)) return true;
        }
        return false;
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replace('’', '\'').trim();
    }

    private static String title(String value)
    {
        if (value == null || value.isEmpty()) return "Skill";
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private static List<Path> meleePaths()
    {
        List<Path> out = new ArrayList<>();
        out.add(new Path("Weapon", WEAPON, 100,
            tier("Rune scimitar", 5, "Reliable early melee weapon.", "Smithing or monster drops", "Rune_scimitar", skills("attack", 40)).baseline(),
            tier("Dragon scimitar", 45, "A major general-purpose melee weapon milestone before later Slayer weapons.", "Ape Atoll weapon shop after Monkey Madness I", "Dragon_scimitar", skills("attack", 60), "Monkey Madness I"),
            tier("Zombie axe", 55, "Strong midgame crush/slash option and a substantial step above early dragon weapons for many targets.", "Armoured zombies after Defender of Varrock access", "Zombie_axe", skills("attack", 65), "Defender of Varrock"),
            tier("Abyssal whip", 80, "Core fast melee weapon for a large part of Ironman progression.", "Abyssal demons", "Abyssal_whip", skills("attack", 70, "slayer", 85))));
        out.add(new Path("Off-hand", OFFHAND, 95,
            tier("Rune kiteshield", 5, "Basic defensive off-hand.", "Smithing or drops", "Rune_kiteshield", skills("defence", 40)).baseline(),
            tier("Rune defender", 20, "Strong offensive defender milestone.", "Warriors' Guild cyclopes", "Rune_defender", skills("attack", 40, "defence", 40)).baseline(),
            tier("Dragon defender", 85, "High-value offensive off-hand for ordinary melee where a special shield is not required.", "Warriors' Guild cyclopes", "Dragon_defender", skills("attack", 60, "defence", 60))));
        out.add(new Path("Body", BODY, 80,
            tier("Rune platebody", 5, "Solid early melee defence.", "Smithing, shops or drops", "Rune_platebody", skills("defence", 40), "Dragon Slayer I").baseline(),
            tier("Fighter torso", 70, "Excellent Strength bonus for no item-drop RNG; one of the best-value midgame melee upgrades.", "Barbarian Assault", "Fighter_torso", skills("defence", 40))));
        out.add(new Path("Cape", CAPE, 90,
            tierAliases("Ardougne cloak", Arrays.asList("ardougne cloak 1", "ardougne cloak 2", "ardougne cloak 3", "ardougne cloak 4"), 5,
                "Useful early utility cape.", "Ardougne Diary", "Ardougne_cloak_1", Collections.emptyMap()).baseline(),
            tier("Fire cape", 80, "One of the most meaningful permanent melee upgrades and worth pursuing once your combat setup is comfortable.", "TzHaar Fight Cave", "Fire_cape", Collections.emptyMap()).atCombat(70)));
        out.add(new Path("Gloves", GLOVES, 85,
            tierAliases("Rune gloves", Arrays.asList("rune gloves"), 5, "Strong Recipe for Disaster milestone.", "Culinaromancer's Chest", "Rune_gloves", Collections.emptyMap()).baseline(),
            tier("Barrows gloves", 80, "Excellent all-round gloves for melee, ranged and magic; a major account-wide unlock.", "Complete Recipe for Disaster", "Barrows_gloves", Collections.emptyMap(), "Recipe for Disaster")));
        out.add(new Path("Boots", BOOTS, 55,
            tier("Climbing boots", 5, "Useful early Strength-bonus boots.", "Tenzing after Death Plateau", "Climbing_boots", Collections.emptyMap()).baseline(),
            tier("Dragon boots", 55, "Straightforward permanent melee boot upgrade once Spiritual mages are available.", "Spiritual mages", "Dragon_boots", skills("defence", 60, "slayer", 83))));
        out.add(new Path("Neck", NECK, 65,
            tier("Amulet of strength", 5, "Strong early melee damage option.", "Crafting or drops", "Amulet_of_strength", Collections.emptyMap()).baseline(),
            tier("Amulet of glory", 35, "Useful all-round combat stats plus teleports.", "Craft dragonstone jewellery", "Amulet_of_glory", Collections.emptyMap()),
            tier("Amulet of fury", 55, "Strong all-round offensive and defensive neck upgrade.", "Craft an onyx amulet and enchant it", "Amulet_of_fury", skills("crafting", 90, "magic", 87))));
        out.add(new Path("Ring", RING, 45,
            tierAliases("Explorer's ring", Arrays.asList("explorer's ring 1", "explorer's ring 2", "explorer's ring 3", "explorer's ring 4"), 5,
                "Useful utility ring.", "Lumbridge & Draynor Diary", "Explorer's_ring_1", Collections.emptyMap()).baseline(),
            tier("Berserker ring", 40, "Meaningful melee Strength upgrade before late-game rings.", "Dagannoth Rex", "Berserker_ring", Collections.emptyMap()).atCombat(70)));
        out.add(new Path("Head", HEAD, 90,
            tier("Helm of neitiznot", 20, "Strong general midgame melee head slot.", "The Fremennik Isles", "Helm_of_neitiznot", skills("defence", 55), "The Fremennik Isles"),
            tierAliases("Slayer helmet", Arrays.asList("slayer helmet", "slayer helmet (i)"), 80,
                "Major on-task upgrade that consolidates Slayer head protection with black-mask damage bonuses.", "Black mask + Slayer reward unlock + Crafting", "Slayer_helmet", skills("crafting", 55, "slayer", 58))));
        return out;
    }

    private static List<Path> rangedPaths()
    {
        List<Path> out = new ArrayList<>();
        out.add(new Path("Cape", CAPE, 95,
            tier("Ava's attractor", 5, "Early ammunition-saving cape.", "Animal Magnetism", "Ava%27s_attractor", Collections.emptyMap(), "Animal Magnetism").baseline(),
            tier("Ava's accumulator", 65, "Large quality-of-life ranged milestone with better ammunition recovery and bonuses.", "Upgrade through Ava after Animal Magnetism", "Ava%27s_accumulator", skills("ranged", 50), "Animal Magnetism"),
            tier("Ava's assembler", 80, "Major ranged cape upgrade used throughout later PvM.", "Vorkath's head after Dragon Slayer II", "Ava%27s_assembler", skills("ranged", 70), "Dragon Slayer II")));
        out.add(new Path("Body", BODY, 70,
            tier("Green d'hide body", 5, "Reliable early ranged body armour.", "Crafting, shops or drops", "Green_d%27hide_body", skills("ranged", 40, "defence", 40), "Dragon Slayer I").baseline(),
            tier("Black d'hide body", 45, "Strong, accessible ranged armour milestone.", "Crafting, clues or monster drops", "Black_d%27hide_body", skills("ranged", 70, "defence", 40)),
            tier("Karil's leathertop", 55, "Strong ranged defence/offence option obtained from Barrows.", "Barrows", "Karil%27s_leathertop", skills("ranged", 70, "defence", 70))));
        out.add(new Path("Legs", LEGS, 55,
            tier("Green d'hide chaps", 5, "Reliable early ranged leg armour.", "Crafting or shops", "Green_d%27hide_chaps", skills("ranged", 40)).baseline(),
            tier("Black d'hide chaps", 35, "Strong, accessible ranged leg upgrade.", "Crafting, clues or monster drops", "Black_d%27hide_chaps", skills("ranged", 70)),
            tier("Karil's leatherskirt", 45, "Strong Barrows ranged leg armour.", "Barrows", "Karil%27s_leatherskirt", skills("ranged", 70, "defence", 70))));
        out.add(new Path("Weapon", WEAPON, 85,
            tier("Magic shortbow", 5, "Fast general ranged weapon for early/mid progression.", "Fletching or hard clues", "Magic_shortbow", skills("ranged", 50)).baseline(),
            tier("Rune crossbow", 60, "Important Ironman ranged weapon milestone with access to strong enchanted bolt options.", "Crazy archaeologist, smithing or fletching route", "Rune_crossbow", skills("ranged", 61))));
        out.add(new Path("Gloves", GLOVES, 55,
            tierAliases("Rune gloves", Arrays.asList("rune gloves"), 5, "Useful all-style gloves.", "Culinaromancer's Chest", "Rune_gloves", Collections.emptyMap()).baseline(),
            tier("Barrows gloves", 50, "Excellent ranged gloves until much later specialized upgrades.", "Complete Recipe for Disaster", "Barrows_gloves", Collections.emptyMap(), "Recipe for Disaster")));
        return out;
    }

    private static List<Path> magicPaths()
    {
        List<Path> out = new ArrayList<>();
        out.add(new Path("Weapon", WEAPON, 90,
            tier("Iban's staff", 25, "Excellent early questing/bossing magic weapon because Iban Blast hits hard before powered staves.", "Underground Pass", "Iban%27s_staff", skills("magic", 50), "Underground Pass"),
            tierAliases("Trident of the seas", Arrays.asList("trident of the seas", "trident of the seas (full)"), 75,
                "Major powered-staff milestone that frees you from manual spell casting for many PvM encounters.", "Kraken cave monsters", "Trident_of_the_seas", skills("magic", 75, "slayer", 87))));
        out.add(new Path("Body", BODY, 60,
            tier("Mystic robe top", 10, "Core accessible magic accuracy body.", "Magic Guild / Slayer drops", "Mystic_robe_top", skills("magic", 40, "defence", 20)),
            tier("Ahrim's robetop", 45, "Strong Barrows magic armour milestone.", "Barrows", "Ahrim%27s_robetop", skills("magic", 70, "defence", 70))));
        out.add(new Path("Legs", LEGS, 50,
            tier("Mystic robe bottom", 10, "Core accessible magic accuracy legs.", "Magic Guild / Slayer drops", "Mystic_robe_bottom", skills("magic", 40, "defence", 20)),
            tier("Ahrim's robeskirt", 40, "Strong Barrows magic leg armour milestone.", "Barrows", "Ahrim%27s_robeskirt", skills("magic", 70, "defence", 70))));
        out.add(new Path("Cape", CAPE, 70,
            tierAliases("God cape", Arrays.asList("saradomin cape", "guthix cape", "zamorak cape"), 15,
                "Useful early magic damage cape.", "Mage Arena", "God_capes", skills("magic", 60)),
            tierAliases("Imbued god cape", Arrays.asList("imbued saradomin cape", "imbued guthix cape", "imbued zamorak cape"), 55,
                "Important magic-damage cape upgrade for later PvM.", "Mage Arena II", "God_capes#Imbued_capes", skills("magic", 75))));
        out.add(new Path("Neck", NECK, 45,
            tier("Amulet of glory", 5, "Useful general-purpose neck slot.", "Craft dragonstone jewellery", "Amulet_of_glory", Collections.emptyMap()).baseline(),
            tier("Amulet of fury", 20, "Good all-round magic and defensive neck upgrade.", "Craft an onyx amulet and enchant it", "Amulet_of_fury", skills("crafting", 90, "magic", 87)),
            tier("Occult necklace", 55, "Powerful dedicated magic-damage neck upgrade.", "Smoke devils", "Occult_necklace", skills("magic", 70, "slayer", 93))));
        out.add(new Path("Gloves", GLOVES, 40,
            tierAliases("Rune gloves", Arrays.asList("rune gloves"), 5, "Useful all-style gloves.", "Culinaromancer's Chest", "Rune_gloves", Collections.emptyMap()).baseline(),
            tier("Barrows gloves", 35, "Excellent magic gloves until later specialized upgrades.", "Complete Recipe for Disaster", "Barrows_gloves", Collections.emptyMap(), "Recipe for Disaster")));
        return out;
    }

    private static Tier tier(String name, int value, String reason, String source, String wikiSlug,
                             Map<String, Integer> skills, String... quests)
    {
        return new Tier(name, Collections.singletonList(name), value, reason, source, wikiSlug,
            skills, quests == null ? Collections.emptyList() : Arrays.asList(quests));
    }

    private static Tier tierAliases(String name, List<String> aliases, int value, String reason,
                                    String source, String wikiSlug, Map<String, Integer> skills,
                                    String... quests)
    {
        return new Tier(name, aliases, value, reason, source, wikiSlug, skills,
            quests == null ? Collections.emptyList() : Arrays.asList(quests));
    }

    private static Map<String, Integer> skills(Object... pairs)
    {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2)
        {
            out.put(String.valueOf(pairs[i]).toLowerCase(Locale.ROOT), (Integer) pairs[i + 1]);
        }
        return out;
    }


    private static final class Path
    {
        private final String slot;
        private final int slotIndex;
        private final int value;
        private final List<Tier> tiers;

        private Path(String slot, int slotIndex, int value, Tier... tiers)
        {
            this.slot = slot;
            this.slotIndex = slotIndex;
            this.value = value;
            this.tiers = Arrays.asList(tiers);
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
        private int recommendedCombat;
        private boolean recommendable = true;

        private Tier(String name, List<String> matchers, int value, String reason, String source,
                     String wikiSlug, Map<String, Integer> skills, List<String> quests)
        {
            this.name = name;
            this.matchers = matchers == null ? Collections.singletonList(name) : matchers;
            this.value = value;
            this.reason = reason;
            this.source = source;
            this.wikiSlug = wikiSlug;
            this.skills = skills == null ? Collections.emptyMap() : skills;
            this.quests = quests == null ? Collections.emptyList() : quests;
        }

        private Tier atCombat(int combat)
        {
            this.recommendedCombat = Math.max(0, combat);
            return this;
        }

        private Tier baseline()
        {
            this.recommendable = false;
            return this;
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

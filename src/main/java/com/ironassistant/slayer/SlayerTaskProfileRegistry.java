package com.ironassistant.slayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.runelite.api.coords.WorldPoint;

final class SlayerTaskProfileRegistry
{
    private static final SlayerTaskLocation STRONGHOLD_CAVE = location("stronghold", "Stronghold Slayer Cave",
        2430, 3424, "Compact spawns near Nieve");
    private static final SlayerTaskLocation FREMENNIK_DUNGEON = location("fremennik", "Fremennik Slayer Dungeon",
        2807, 3614, "Reliable task-specific spawns");
    private static final SlayerTaskLocation BRINE_RAT_CAVERN = accessLocation("brine_rat_cavern",
        "Brine Rat Cavern", 2748, 3732, 0,
        "North of fairy ring DKS, east of Rellekka. Dig south of the windswept tree. Go east, then north and look west for rats. Reach the dig step in Olaf’s Quest first",
        "Spade", null, 0);
    private static final SlayerTaskLocation SLAYER_TOWER = location("tower", "Slayer Tower",
        3428, 3537, "Dense Slayer spawns", "Priest in Peril");
    private static final SlayerTaskLocation CATACOMBS = location("catacombs", "Catacombs of Kourend",
        1665, 3672, "Multi-combat with shard and totem drops");
    private static final SlayerTaskLocation TAVERLEY_DUNGEON = location("taverley", "Taverley Dungeon",
        2881, 9826, "Dungeon interior");
    private static final SlayerTaskLocation TAVERLEY_BLUE_DRAGONS = accessLocation("taverley_blue_dragons",
        "Taverley blue dragons", 2908, 9790, 0, "Blue-dragon room", "Dusty key", "Agility", 70);
    private static final SlayerTaskLocation TAVERLEY_BLACK_DRAGONS = accessLocation("taverley_black_dragons",
        "Taverley black dragons · lower room", 2841, 9824, 0, "Lower black-dragon room, by the ladder", "Dusty key", "Agility", 70);
    private static final SlayerTaskLocation TAVERLEY_BLACK_DRAGONS_TASK = new SlayerTaskLocation(
        "taverley_black_dragons_task", "Taverley black dragons · Slayer area",
        new WorldPoint(2880, 9825, 1), "Upper Slayer-area steps near the dungeon entrance. Climb the steps on your black-dragon assignment; no Dusty key or Agility shortcut needed");
    private static final SlayerTaskLocation SOPHANEM_DUNGEON = new SlayerTaskLocation(
        "sophanem", "Sophanem Dungeon", new WorldPoint(2166, 4409, 2),
        "Dungeon entrance below the north-east temple/bank. Access through Contact!; bring a lit light source. Review traps and protection prayers before proceeding to the scabarites");
    private static final SlayerTaskLocation KALPHITE_LAIR = location("kalphite", "Kalphite Lair",
        3226, 3108, "Large number of task-valid variants");
    private static final SlayerTaskLocation CHASM_OF_FIRE = location("chasm", "Chasm of Fire",
        1435, 3671, "Convenient demon spawns");
    private static final SlayerTaskLocation BRIMHAVEN_DUNGEON = location("brimhaven", "Brimhaven Dungeon",
        2744, 3152, "Reliable metal-dragon spawns");
    private static final SlayerTaskLocation LIGHTHOUSE = location("lighthouse", "Lighthouse basement",
        2509, 3637, "Fast multi-combat Dagannoth task", "Horror from the Deep");
    private static final SlayerTaskLocation LUMBRIDGE_CAVES = location("lumbridge_caves", "Lumbridge Swamp Caves",
        3169, 3171, "Task monster's standard cave");
    private static final SlayerTaskLocation KARAMJA_VOLCANO = location("karamja_volcano", "Karamja Volcano entrance",
        2854, 3167, "Direct access to TzHaar");
    private static final SlayerTaskLocation GOD_WARS = location("god_wars", "God Wars Dungeon entrance",
        2917, 3746, "Required area for spiritual creatures", "Troll Stronghold");
    private static final SlayerTaskLocation KARUULM_DUNGEON = location("karuulm", "Karuulm Slayer Dungeon",
        1311, 3795, "Assigned area from RuneLite");

    private static final List<SlayerTaskProfile> PROFILES = buildProfiles();

    private SlayerTaskProfileRegistry()
    {
    }

    static SlayerTaskProfile find(String task)
    {
        String normalized = normalize(task);
        for (SlayerTaskProfile profile : PROFILES)
        {
            if (profile.matches(normalized))
            {
                return profile;
            }
        }
        return SlayerTaskProfile.generic();
    }

    static SlayerTaskLocation recordedLocation(String value)
    {
        String normalized = normalize(value);
        if (normalized.isEmpty())
        {
            return null;
        }
        if (containsAny(normalized, "stronghold slayer cave", "gnome stronghold")) return STRONGHOLD_CAVE;
        if (containsAny(normalized, "fremennik slayer dungeon", "rellekka slayer")) return FREMENNIK_DUNGEON;
        if (containsAny(normalized, "brine rat", "sven's cave", "sven’s cave")) return BRINE_RAT_CAVERN;
        if (normalized.contains("slayer tower")) return SLAYER_TOWER;
        if (containsAny(normalized, "catacombs of kourend", "kourend catacombs")) return CATACOMBS;
        if (normalized.contains("sophanem")) return SOPHANEM_DUNGEON;
        if (containsAny(normalized, "taverley dungeon", "taverly dungeon")) return TAVERLEY_DUNGEON;
        if (containsAny(normalized, "kalphite cave", "kalphite lair")) return KALPHITE_LAIR;
        if (normalized.contains("chasm of fire")) return CHASM_OF_FIRE;
        if (normalized.contains("brimhaven dungeon")) return BRIMHAVEN_DUNGEON;
        if (normalized.contains("lighthouse")) return LIGHTHOUSE;
        if (normalized.contains("lumbridge swamp caves")) return LUMBRIDGE_CAVES;
        if (containsAny(normalized, "tzhaar", "mor ul rek")) return KARAMJA_VOLCANO;
        if (containsAny(normalized, "god wars dungeon", "god wars")) return GOD_WARS;
        if (containsAny(normalized, "karuulm slayer dungeon", "mount karuulm")) return KARUULM_DUNGEON;
        return new SlayerTaskLocation("assigned", value.trim(), null, "Assigned area from RuneLite");
    }

    static SlayerTaskLocation recordedLocationForTask(String value, SlayerTaskProfile profile)
    {
        SlayerTaskLocation recorded = recordedLocation(value);
        if (recorded == TAVERLEY_DUNGEON && profile != null)
        {
            for (SlayerTaskLocation candidate : profile.unlockedLocations(null))
            {
                if (candidate.getId().startsWith("taverley_"))
                {
                    return candidate;
                }
            }
        }
        return recorded;
    }

    static String canonicalWikiPage(String task)
    {
        String normalized = normalize(task);
        if (normalized.isEmpty()) return "Slayer_task";
        // Slayer's assignment text is usually plural, while the Wiki's
        // creature pages are normally singular. Keep irregular forms explicit
        // instead of relying on an English-plural heuristic ("zombies" would
        // otherwise become the invalid page "Zomby").
        if (containsAny(normalized, "scabarit", "scarabit", "minions of scabaras")) return "Slayer_task/Scabarites";
        if (normalized.equals("elves")) return "Elf";
        if (normalized.equals("dwarves")) return "Dwarf";
        if (normalized.equals("wolves")) return "Wolf";
        if (normalized.equals("zombies")) return "Zombie";
        if (normalized.equals("jellies")) return "Jelly";
        if (normalized.equals("aviansies")) return "Aviansie";
        if (normalized.equals("tzhaar")) return "TzHaar";
        if (normalized.equals("dagannoth")) return "Dagannoth";
        if (normalized.equals("ankou")) return "Ankou";
        if (normalized.endsWith("ies")) normalized = normalized.substring(0, normalized.length() - 3) + "y";
        else if (normalized.endsWith("ches") || normalized.endsWith("shes") || normalized.endsWith("xes"))
            normalized = normalized.substring(0, normalized.length() - 2);
        else if (normalized.endsWith("s") && !normalized.endsWith("ss"))
            normalized = normalized.substring(0, normalized.length() - 1);
        String[] words = normalized.split(" ");
        StringBuilder page = new StringBuilder();
        for (String word : words)
        {
            if (word.isEmpty()) continue;
            if (page.length() > 0) page.append('_');
            page.append(page.length() == 0 ? Character.toUpperCase(word.charAt(0)) : word.charAt(0));
            page.append(word.substring(1));
        }
        return page.toString();
    }

    private static List<SlayerTaskProfile> buildProfiles()
    {
        List<SlayerTaskProfile> profiles = new ArrayList<>();
        profiles.add(profile("Best owned style", "No elemental weakness listed", false, false,
            locations(BRINE_RAT_CAVERN), "brine rat"));
        profiles.add(profile("Best owned style", "Varies by scabarite; check the creature you choose", true, false,
            locations(SOPHANEM_DUNGEON), "scabarit", "scarabit", "minions of scabaras"));
        profiles.add(profile("Melee · crush", "Crush", true, false, locations(), "waterfiend"));
        profiles.add(profile("Melee · crush", "Crush", true, false, locations(SLAYER_TOWER), "gargoyle"));
        profiles.add(profile("Melee · stab", "Keris / stab", false, false, locations(KALPHITE_LAIR), "kalphite"));
        profiles.add(profile("Required Slayer weapon", "Leaf-bladed weapon or broad ammo", false, false,
            locations(FREMENNIK_DUNGEON), "turoth", "kurask"));
        profiles.add(profile("Best owned style", "Water spells +50%; stab for melee", true, false,
            locations(TAVERLEY_BLUE_DRAGONS), "blue dragon"));
        profiles.add(profile("Best owned style", "Water spells +50%; stab for melee", true, false,
            locations(TAVERLEY_BLACK_DRAGONS_TASK, TAVERLEY_BLACK_DRAGONS), "black dragon"));
        profiles.add(profile("Melee · stab", "Stab; dragonfire protection", true, false,
            locations(BRIMHAVEN_DUNGEON), "iron dragon", "steel dragon"));
        profiles.add(profile("Best owned style", "Demonbane", true, false,
            locations(CHASM_OF_FIRE, CATACOMBS, TAVERLEY_DUNGEON), "black demon", "greater demon", "lesser demon"));
        profiles.add(profile("Magic · burst/barrage", "None noted", true, false,
            locations(CATACOMBS), "dust devil", "nechryael"));
        profiles.add(profile("Best owned style", "None noted", false, false,
            locations(STRONGHOLD_CAVE, CATACOMBS), "bloodveld", "hellhound", "ankou", "fire giant"));
        profiles.add(profile("Best owned style", "None noted", true, false,
            locations(STRONGHOLD_CAVE, SLAYER_TOWER), "aberrant spectre"));
        profiles.add(profile("Best owned style", "None noted", false, false,
            locations(FREMENNIK_DUNGEON), "basilisk", "cockatrice", "pyrefiend", "rockslug"));
        profiles.add(profile("Best owned style", "None noted", false, false,
            locations(SLAYER_TOWER, CATACOMBS), "banshee"));
        profiles.add(profile("Best owned style", "None noted", false, false,
            locations(SLAYER_TOWER), "crawling hand"));
        profiles.add(profile("Best owned style", "None noted", false, false,
            locations(LUMBRIDGE_CAVES), "wall beast"));
        profiles.add(profile("Best owned style", "None noted", false, true,
            locations(FREMENNIK_DUNGEON), "cave crawler"));
        profiles.add(profile("Best owned style", "None noted", true, false,
            locations(LIGHTHOUSE, CATACOMBS), "dagannoth"));
        profiles.add(profile("Best owned style", "None noted", true, false,
            locations(GOD_WARS), "spiritual creature", "spiritual mage", "spiritual ranger", "spiritual warrior"));
        profiles.add(profile("Best owned style", "None noted", false, false,
            locations(KARAMJA_VOLCANO), "tzhaar"));
        return Collections.unmodifiableList(profiles);
    }

    private static SlayerTaskProfile profile(String style, String weakness, boolean prayerUseful, boolean poisonRisk,
                                             List<SlayerTaskLocation> locations, String... matchers)
    {
        return new SlayerTaskProfile(style, weakness, prayerUseful, poisonRisk, locations, matchers);
    }

    private static List<SlayerTaskLocation> locations(SlayerTaskLocation... values)
    {
        return Arrays.asList(values);
    }

    private static SlayerTaskLocation location(String id, String label, int x, int y, String reason)
    {
        return new SlayerTaskLocation(id, label, new WorldPoint(x, y, 0), reason);
    }

    private static SlayerTaskLocation location(String id, String label, int x, int y, String reason, String quest)
    {
        return new SlayerTaskLocation(id, label, new WorldPoint(x, y, 0), reason, quest);
    }

    private static SlayerTaskLocation accessLocation(String id, String label, int x, int y, int plane,
                                                     String reason, String item, String skill, int level)
    {
        return new SlayerTaskLocation(id, label, new WorldPoint(x, y, plane), reason, null, item, skill, level);
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replace('\u00a0',' ').replaceAll("\\s+", " ").trim();
    }

    private static boolean containsAny(String value, String... needles)
    {
        for (String needle : needles)
        {
            if (value.contains(needle)) return true;
        }
        return false;
    }
}

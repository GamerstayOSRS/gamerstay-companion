package com.ironassistant.slayer;

import java.util.Locale;
import net.runelite.api.gameval.NpcID;
import net.runelite.client.util.Text;

/** Assignment families include bosses, alternate forms and superior monsters.
 * Match whole words so, for example, a rat task never collects pirate loot. */
final class SlayerLootSource
{
    private SlayerLootSource() {}

    static String name(int id, String source)
    {
        // The actor may no longer have a composition when RuneLite reports its death.
        if (id == NpcID.OLAF2_BRINE_RATS) return "brine rat";
        return source == null ? "" : clean(source);
    }

    static boolean matches(String assignment, String source)
    {
        if (assignment == null || source == null) return false;
        String task = clean(assignment);
        String npc = clean(source);
        if (task.isEmpty() || npc.isEmpty()) return false;
        String base = clean(SlayerTaskProfileRegistry.canonicalWikiPage(task).replace('_', ' '));
        if (has(npc, task, base)) return true;
        switch (base)
        {
            case "blue dragon": return npc.equals("vorkath");
            case "black demon": return has(npc, "demonic gorilla", "skotizo", "balfrug kreeyath", "porazdir");
            case "greater demon": return has(npc, "tormented demon", "k'ril tsutsaroth", "skotizo", "tstanon karlak");
            case "lesser demon": return npc.equals("zakl'n gritch");
            case "green dragon": return npc.equals("elvarg");
            case "abyssal demon": return has(npc, "abyssal sire");
            case "hellhound": return npc.equals("cerberus");
            case "gargoyle": case "grotesque guardian": return has(npc, "dawn", "dusk", "marble gargoyle");
            case "cave kraken": case "cave kraken boss": return npc.equals("kraken");
            case "dagannoth king": return has(npc, "dagannoth prime", "dagannoth rex", "dagannoth supreme");
            case "metal dragon": return has(npc, "bronze dragon", "iron dragon", "steel dragon",
                "mithril dragon", "adamant dragon", "rune dragon");
            case "fossil island wyvern": return has(npc, "ancient wyvern", "taloned wyvern", "spitting wyvern", "long-tailed wyvern");
            case "slayer task/scabarites": return has(npc, "locust rider", "scarab swarm", "scarab mage", "small scarab", "scabarite");
            case "warped creature": return has(npc, "warped terrorbird", "warped tortoise", "mutated terrorbird", "mutated tortoise");
            case "spiritual creature": return has(npc, "spiritual mage", "spiritual ranger", "spiritual warrior");
            case "aviansie": return has(npc, "kree'arra", "flight kilisa", "flockleader geerin", "wingman skree");
            case "lizardmen": return has(npc, "lizardman");
            case "elf": return has(npc, "iorwerth warrior", "iorwerth archer");
            case "dwarf": return has(npc, "black guard");
            case "werewolve": return has(npc, "werewolf");
            case "vampyre": return has(npc, "vyrewatch", "vampire");
            case "tzhaar": return npc.startsWith("tzhaar-") || has(npc, "tztok-jad", "tzkal-zuk");
            case "aberrant spectre": return has(npc, "spectre");
            case "nechryael": return has(npc, "nechryarch");
            case "bloodveld": return has(npc, "bloodvelds");
            case "dust devil": return has(npc, "choke devil");
            case "dark beast": return has(npc, "night beast");
            case "cave crawler": return has(npc, "chasm crawler");
            case "cave horror": return has(npc, "cave abomination");
            case "cockatrice": return has(npc, "cockathrice");
            case "crawling hand": return has(npc, "crushing hand");
            case "infernal mage": return has(npc, "malevolent mage");
            case "pyrefiend": return has(npc, "flaming pyrelord");
            case "wyrm": return has(npc, "wyrmling", "strykewyrm");
            case "mutated zygomite": return has(npc, "zygomite", "fungi");
            case "fleshcrawler": return has(npc, "flesh crawler");
            case "araxyte": return has(npc, "araxxor");
            case "spider": return has(npc, "sarachnis", "venenatis", "spindel", "araxxor", "araxyte", "kalrag");
            case "scorpion": return has(npc, "scorpia", "lobstrosity");
            case "bear": return has(npc, "callisto", "artio");
            case "bird": return has(npc, "chicken", "rooster", "terrorbird", "duck", "seagull", "vulture", "penguin", "baby roc");
            case "dog": return has(npc, "jackal", "temple guardian");
            case "cow": return has(npc, "buffalo", "brutus", "calf");
            case "lesser nagua": return has(npc, "sulphur nagua", "frost nagua", "amoxliatl");
            case "hill giant": return has(npc, "cyclops", "obor", "reanimated giant");
            case "moss giant": return has(npc, "bryophyta");
            case "fire giant": return has(npc, "branda the fire queen");
            case "ice giant": return has(npc, "eldric the ice king");
            case "ice warrior": return has(npc, "icelord");
            case "bandit": return has(npc, "black heather", "donny the lad", "speedy keith");
            case "custodian stalker": return has(npc, "ancient custodian");
            case "bat": return has(npc, "death wing");
            case "goblin": return has(npc, "sergeant strongstack", "sergeant grimspike", "sergeant steelwill");
            case "troll": return has(npc, "dad", "arrg", "stick", "kraka", "pee hat", "rock", "twig", "berry");
            case "monkey": return has(npc, "demonic gorilla", "tortured gorilla", "padulah");
            case "skeleton": return has(npc, "vet'ion", "calvar'ion", "skeletal mystic");
            case "ghost": return has(npc, "revenant", "tortured soul", "forgotten soul", "death wing");
            case "zombie": return has(npc, "undead", "vorkath", "zogre");
            case "ogre": return has(npc, "ogress", "mogre", "skogre", "zogre", "enclave guard");
            case "shade": return has(npc, "loar", "phrin", "riyl", "asyn", "fiyr", "urium");
            default: return false;
        }
    }

    private static String clean(String value)
    {
        return Text.removeTags(value).replace('\u00a0', ' ').replace('’', '\'').replaceAll("\\s+", " ")
            .trim().toLowerCase(Locale.ROOT).replaceFirst("^the ", "");
    }

    private static boolean has(String name, String... words)
    {
        String padded = " " + name + " ";
        for (String word : words)
            if (!word.isEmpty() && padded.contains(" " + word + " ")) return true;
        return false;
    }
}

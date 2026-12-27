package com.ironassistant.slayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Selected factual defence/weakness data; provenance and coverage are in COMBAT-DATA.md. */
public final class SlayerTarget
{
    public final String group, label, element;
    public final int npcId, weaknessPercent;
    private final int[] defence;
    private SlayerTarget(String group, int npcId, String label, String element, int percent, int... defence)
    { this.group = group; this.npcId = npcId; this.label = label; this.element = element; weaknessPercent = percent; this.defence = defence; }
    @Override public String toString() { return label; }
    public String meleeType() { return lowest(0, new String[]{"stab", "slash", "crush"}); }
    public String rangedType() { return lowest(3, new String[]{"light", "standard", "heavy"}); }
    private String lowest(int start, String[] names)
    {
        int min = Math.min(defence[start], Math.min(defence[start + 1], defence[start + 2]));
        if (defence[start] == defence[start + 1] && defence[start] == defence[start + 2]) return "tied";
        List<String> best = new ArrayList<>();
        for (int i = 0; i < 3; i++) if (defence[start + i] == min) best.add(names[i]);
        return String.join(" / ", best);
    }
    public String weaknessText()
    {
        return (element.isEmpty() ? "No elemental weakness listed" : title(element) + " spells +" + weaknessPercent + "%")
            + "\nLowest melee defence: " + meleeType() + " · Ranged: " + rangedType();
    }
    public static String title(String value) { return value.isEmpty() ? "" : value.substring(0, 1).toUpperCase(Locale.ROOT) + value.substring(1); }
    public static List<SlayerTarget> choices(String task)
    {
        String key = SlayerTaskProfileRegistry.canonicalWikiPage(task).replace('_', ' ').toLowerCase(Locale.ROOT);
        List<SlayerTarget> result = new ArrayList<>();
        for (SlayerTarget target : ALL) if (target.group.equals(key)) result.add(target);
        return result;
    }
    public static SlayerTarget find(String task, String selected)
    {
        List<SlayerTarget> choices = choices(task);
        for (SlayerTarget target : choices) if (Integer.toString(target.npcId).equals(selected)) return target;
        return choices.isEmpty() ? null : choices.get(0);
    }
    public static final List<SlayerTarget> ALL;
    static
    {
        List<SlayerTarget> rows = new ArrayList<>();
        rows.add(new SlayerTarget("brine rat", 4501, "Brine rat", "", 0, 0, 0, 0, 0, 0, 0));
        rows.add(new SlayerTarget("blue dragon", 265, "Blue dragon · Standard", "water", 50, 0, 70, 70, 50, 50, 10));
        rows.add(new SlayerTarget("blue dragon", 14103, "Blue dragon · Icy (Tapoyauik)", "fire", 50, 0, 70, 70, 50, 50, 15));
        rows.add(new SlayerTarget("blue dragon", 5878, "Blue dragon · Task-only area", "water", 50, 0, 70, 70, 50, 50, 15));
        rows.add(new SlayerTarget("black dragon", 252, "Black dragon · Level 227", "water", 50, 0, 70, 70, 50, 50, 10));
        rows.add(new SlayerTarget("green dragon", 260, "Green dragon · Level 79", "water", 50, 0, 40, 40, 50, 50, 10));
        rows.add(new SlayerTarget("red dragon", 247, "Red dragon · Standard", "water", 50, 0, 70, 70, 50, 50, 10));
        rows.add(new SlayerTarget("bronze dragon", 270, "Bronze dragon · Standard", "earth", 50, 0, 70, 70, 90, 90, 10));
        rows.add(new SlayerTarget("iron dragon", 272, "Iron dragon · Standard", "earth", 50, 0, 70, 70, 90, 90, 10));
        rows.add(new SlayerTarget("steel dragon", 274, "Steel dragon · Level 246", "earth", 50, 0, 70, 70, 90, 90, 10));
        rows.add(new SlayerTarget("fire giant", 2075, "Fire giant · Level 86", "water", 100, 0, 3, 2, 0, 0, 0));
        rows.add(new SlayerTarget("fire giant", 7252, "Fire giant · Level 104", "water", 100, 20, 10, 10, -10, -10, -10));
        rows.add(new SlayerTarget("hellhound", 104, "Hellhound · Level 122", "water", 50, 0, 0, 0, 0, 0, 0));
        rows.add(new SlayerTarget("hellhound", 3133, "Hellhound · God Wars Dungeon", "", 0, 0, 0, 0, 0, 0, 0));
        rows.add(new SlayerTarget("bloodveld", 484, "Bloodveld · Normal", "", 0, 0, 0, 0, 0, 0, 0));
        rows.add(new SlayerTarget("bloodveld", 7276, "Mutated Bloodveld", "", 0, 0, 0, 0, 0, 0, 0));
        rows.add(new SlayerTarget("gargoyle", 412, "Gargoyle · Upstairs", "earth", 40, 50, 60, -20, 20, 20, -20));
        rows.add(new SlayerTarget("waterfiend", 2916, "Waterfiend · Normal", "earth", 100, 100, 100, 10, 100, 100, 20));
        rows.add(new SlayerTarget("lesser demon", 2005, "Lesser demon · Level 82", "water", 40, 0, 0, 0, 0, 0, 0));
        rows.add(new SlayerTarget("greater demon", 2025, "Greater demon · Level 92", "water", 40, 0, 0, 0, 0, 0, 0));
        rows.add(new SlayerTarget("black demon", 240, "Black demon · Level 172", "water", 40, 0, 0, 0, 0, 0, 0));
        rows.add(new SlayerTarget("black demon", 7243, "Black demon · Level 178", "water", 40, 0, 0, 0, 0, 0, 0));
        rows.add(new SlayerTarget("dust devil", 423, "Dust devil · Smoke Dungeon", "air", 35, 0, 0, 0, 0, 0, 0));
        rows.add(new SlayerTarget("nechryael", 8, "Nechryael · Normal", "", 0, 20, 20, 20, 20, 20, 20));
        rows.add(new SlayerTarget("nechryael", 7278, "Greater Nechryael · Regular", "", 0, 50, 50, 50, 50, 50, 50));
        rows.add(new SlayerTarget("aberrant spectre", 2, "Aberrant spectre", "air", 50, 20, 20, 20, 15, -15, 15));
        rows.add(new SlayerTarget("aberrant spectre", 7279, "Deviant spectre", "air", 30, 80, 80, 80, 85, 85, 20));
        rows.add(new SlayerTarget("banshee", 414, "Banshee", "air", 30, 5, 5, 5, 5, 5, 5));
        rows.add(new SlayerTarget("banshee", 7272, "Twisted Banshee", "air", 25, 15, 15, 15, 15, 15, 15));
        rows.add(new SlayerTarget("cave crawler", 406, "Cave crawler · Standard", "", 0, 10, 10, 5, 10, 10, 10));
        rows.add(new SlayerTarget("cave crawler", 13800, "Cave crawler · Icy", "fire", 50, 10, 10, 5, 10, 10, 10));
        rows.add(new SlayerTarget("cockatrice", 419, "Cockatrice", "", 0, 10, 10, 0, 0, 0, 0));
        rows.add(new SlayerTarget("basilisk", 417, "Basilisk", "earth", 40, 20, 20, 0, 0, 0, 0));
        rows.add(new SlayerTarget("pyrefiend", 433, "Pyrefiend · Level 43", "water", 100, 10, 10, 10, 10, 10, 10));
        rows.add(new SlayerTarget("rockslug", 421, "Rockslug · Adult", "earth", 25, 0, 0, 0, 0, 0, 0));
        rows.add(new SlayerTarget("ankou", 2514, "Ankou · Level 75", "air", 40, 0, 0, 0, 0, 0, 0));
        rows.add(new SlayerTarget("kalphite", 955, "Kalphite Worker", "fire", 40, 5, 5, 1, 10, 10, 10));
        rows.add(new SlayerTarget("kalphite", 958, "Kalphite Soldier · Task-only cave", "fire", 40, 25, 25, 5, 50, 30, 50));
        rows.add(new SlayerTarget("kalphite", 960, "Kalphite Guardian", "fire", 40, 25, 25, 5, 50, 30, 50));
        rows.add(new SlayerTarget("turoth", 430, "Turoth · Baby", "", 0, 0, 20, 20, 0, 0, 0));
        rows.add(new SlayerTarget("kurask", 410, "Kurask · Normal", "", 0, 0, 20, 20, 0, 0, 0));
        ALL = Collections.unmodifiableList(rows);
    }
}

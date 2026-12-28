package com.ironassistant.slayer;

import com.ironassistant.Catalog;
import com.google.gson.JsonObject;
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
        Catalog.read("slayer/targets.json").getAsJsonArray("targets").forEach(item -> {
            JsonObject row = item.getAsJsonObject();
            int[] stats = new int[6];
            for (int i = 0; i < stats.length; i++) stats[i] = row.getAsJsonArray("defence").get(i).getAsInt();
            rows.add(new SlayerTarget(row.get("group").getAsString(), row.get("npcId").getAsInt(),
                row.get("label").getAsString(), row.get("element").getAsString(), row.get("weaknessPercent").getAsInt(), stats));
        });
        ALL = Collections.unmodifiableList(rows);
    }
}

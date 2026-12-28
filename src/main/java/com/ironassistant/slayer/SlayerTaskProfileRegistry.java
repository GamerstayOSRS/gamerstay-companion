package com.ironassistant.slayer;

import com.ironassistant.Catalog;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class SlayerTaskProfileRegistry
{
    private static final java.util.Map<String, SlayerTaskLocation> ALIASES = new java.util.LinkedHashMap<>();
    private static final List<SlayerTaskProfile> PROFILES = new ArrayList<>();

    static
    {
        JsonObject data = Catalog.read("slayer/routes.json");
        java.util.Map<String, SlayerTaskLocation> routes = new java.util.HashMap<>();
        data.getAsJsonArray("locations").forEach(item -> {
            JsonObject row = item.getAsJsonObject();
            String id = row.get("id").getAsString();
            SlayerTaskLocation route = new SlayerTaskLocation(id, row.get("label").getAsString(),
                Catalog.point(row), row.get("reason").getAsString(), Catalog.text(row, "requiredQuest"),
                Catalog.text(row, "accessItem"), Catalog.text(row, "bypassSkill"), row.get("bypassLevel").getAsInt());
            routes.put(id, route);
            for (String alias : Catalog.strings(row, "aliases")) ALIASES.put(alias, route);
        });
        data.getAsJsonArray("profiles").forEach(item -> {
            JsonObject row = item.getAsJsonObject();
            List<SlayerTaskLocation> choices = new ArrayList<>();
            for (String id : Catalog.strings(row, "locations")) choices.add(java.util.Objects.requireNonNull(routes.get(id), id));
            PROFILES.add(new SlayerTaskProfile(row.get("preferredStyle").getAsString(), row.get("weakness").getAsString(),
                row.get("prayerUseful").getAsBoolean(), row.get("poisonRisk").getAsBoolean(),
                choices, Catalog.strings(row, "taskMatchers").toArray(new String[0])));
        });
    }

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
        for (var entry : ALIASES.entrySet())
            if (normalized.contains(entry.getKey())) return entry.getValue();
        return new SlayerTaskLocation("assigned", value.trim(), null, "Assigned area from RuneLite");
    }

    static SlayerTaskLocation recordedLocationForTask(String value, SlayerTaskProfile profile)
    {
        SlayerTaskLocation recorded = recordedLocation(value);
        if (recorded != null && "taverley".equals(recorded.getId()) && profile != null)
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

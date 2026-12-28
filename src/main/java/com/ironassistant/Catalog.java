package com.ironassistant;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Bundled, read-only game facts. Call once from the owning class at initialization. */
public final class Catalog
{
    private Catalog() {}

    public static JsonObject read(String name)
    {
        try (InputStream input = Catalog.class.getResourceAsStream(name))
        {
            if (input == null) throw new IllegalStateException("Missing bundled data: " + name);
            return new JsonParser().parse(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        catch (IOException e) { throw new IllegalStateException("Could not load " + name, e); }
    }

    public static String text(JsonObject row, String key)
    {
        return row.has(key) ? row.get(key).getAsString() : null;
    }

    public static java.util.Map<String, Integer> levels(JsonObject data)
    {
        java.util.Map<String, Integer> levels = new java.util.LinkedHashMap<>();
        data.entrySet().forEach(e -> levels.put(e.getKey(), e.getValue().getAsInt()));
        return levels;
    }

    public static net.runelite.api.coords.WorldPoint point(JsonObject row)
    {
        JsonObject d = row.getAsJsonObject("destination");
        return d == null ? null : new net.runelite.api.coords.WorldPoint(
            d.get("x").getAsInt(), d.get("y").getAsInt(), d.get("plane").getAsInt());
    }

    public static List<String> strings(JsonObject data, String field)
    {
        List<String> items = new ArrayList<>();
        if (data.has(field)) data.getAsJsonArray(field).forEach(item -> items.add(item.getAsString()));
        return List.copyOf(items);
    }
}

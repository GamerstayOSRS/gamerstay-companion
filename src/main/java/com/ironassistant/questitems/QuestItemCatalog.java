package com.ironassistant.questitems;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.inject.Singleton;

/** Bundled data only. Quest Helper is not loaded or inspected at runtime. */
@Singleton
public final class QuestItemCatalog
{
    private List<Entry> cached;

    public synchronized List<Entry> entries()
    {
        if (cached != null) return cached;
        try (InputStream stream = QuestItemCatalog.class.getResourceAsStream("catalog.json"))
        {
            if (stream == null) throw new IllegalStateException("Quest item catalogue is missing");
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8))
            {
                cached = parse(reader);
                return cached;
            }
        }
        catch (IOException ex) { throw new IllegalStateException("Quest item catalogue could not be read", ex); }
    }

    static List<Entry> parse(Reader reader)
    {
        JsonObject root = new JsonParser().parse(reader).getAsJsonObject();
        if (root.get("schema").getAsInt() != 1) throw new IllegalStateException("Unsupported quest item catalogue");
        List<Entry> entries = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (JsonElement element : root.getAsJsonArray("quests"))
        {
            JsonObject object = element.getAsJsonObject();
            String id = object.get("id").getAsString();
            if (id.isEmpty() || !seen.add(id)) throw new IllegalStateException("Duplicate quest item entry");
            entries.add(new Entry(id, object.get("order").getAsInt(),
                readItems(object, "required"), readItems(object, "recommended")));
        }
        if (entries.isEmpty()) throw new IllegalStateException("Empty quest item catalogue");
        return Collections.unmodifiableList(entries);
    }

    private static List<Requirement> readItems(JsonObject quest, String field)
    {
        List<Requirement> rows = new ArrayList<>();
        for (JsonElement element : quest.getAsJsonArray(field))
        {
            JsonObject item = element.getAsJsonObject();
            List<Integer> ids = new ArrayList<>();
            for (JsonElement value : item.getAsJsonArray("ids"))
            {
                int id = value.getAsInt();
                if (id <= 0 || ids.contains(id)) throw new IllegalStateException("Invalid quest item ID");
                ids.add(id);
            }
            String name = item.get("name").getAsString();
            int quantity = item.get("quantity").getAsInt();
            boolean check = item.get("check").getAsBoolean();
            if (name.trim().isEmpty() || quantity < 0 || (!check && (quantity == 0 || ids.isEmpty())))
                throw new IllegalStateException("Invalid quest item requirement");
            rows.add(new Requirement(name, quantity, item.get("consumed").getAsBoolean(), check,
                ids, item.get("note").getAsString(), item.get("wiki").getAsString()));
        }
        return Collections.unmodifiableList(rows);
    }

    static final class Entry
    {
        final String id;
        final int order;
        final List<Requirement> required, recommended;
        Entry(String id, int order, List<Requirement> required, List<Requirement> recommended)
        { this.id = id; this.order = order; this.required = required; this.recommended = recommended; }
    }

    static final class Requirement
    {
        final String name, note, wiki;
        final int quantity;
        final boolean consumed, check;
        final List<Integer> ids;
        Requirement(String name, int quantity, boolean consumed, boolean check, List<Integer> ids, String note, String wiki)
        {
            this.name = name; this.quantity = quantity; this.consumed = consumed; this.check = check;
            this.ids = Collections.unmodifiableList(new ArrayList<>(ids)); this.note = note; this.wiki = wiki;
        }
    }
}

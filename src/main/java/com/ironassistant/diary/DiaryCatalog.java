package com.ironassistant.diary;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import javax.inject.Singleton;

/** Bundled whole-tier requirements; source and limits are in DIARY-DATA.md. */
@Singleton
public final class DiaryCatalog
{
    private List<Tier> cached;

    public synchronized List<Tier> tiers()
    {
        if (cached != null) return cached;
        try (InputStream stream = DiaryCatalog.class.getResourceAsStream("catalog.json"))
        {
            if (stream == null) throw new IllegalStateException("Diary catalogue is missing.");
            JsonObject root = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            if (root.get("schema").getAsInt() != 1) throw new IllegalStateException("Unsupported diary catalogue.");
            List<Tier> result = new ArrayList<>();
            HashSet<String> ids = new HashSet<>();
            for (JsonElement value : root.getAsJsonArray("diaries"))
            {
                Tier tier = new Tier(value.getAsJsonObject());
                if (!ids.add(tier.id) || tier.rank < 0 || tier.varbit <= 0 || tier.completeValue != 1)
                    throw new IllegalStateException("Invalid diary catalogue entry.");
                result.add(tier);
            }
            if (result.size() != 48) throw new IllegalStateException("Diary catalogue is incomplete.");
            cached = Collections.unmodifiableList(result);
            return cached;
        }
        catch (Exception ex) { throw new IllegalStateException("Could not load diary requirements.", ex); }
    }

    public static final class Tier
    {
        public final String id, name, region, difficulty;
        public final int rank, varbit, completeValue;
        public final List<Requirement> requirements;
        public final List<String> rewards, combat;
        private Tier(JsonObject o)
        {
            id = string(o, "id"); name = string(o, "name"); region = string(o, "region");
            difficulty = string(o, "tier"); rank = java.util.Arrays.asList("Easy", "Medium", "Hard", "Elite").indexOf(difficulty);
            varbit = o.get("varbit").getAsInt(); completeValue = o.get("completeValue").getAsInt();
            List<Requirement> reqs = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("requirements")) reqs.add(new Requirement(e.getAsJsonObject()));
            requirements = Collections.unmodifiableList(reqs);
            rewards = strings(o, "rewards"); combat = strings(o, "combat");
        }
        @Override public String toString() { return name.replace(" Diary", ""); }
    }

    public static final class Requirement
    {
        public final String type, text, skill, state;
        public final int level, gameId;
        public final boolean boostable;
        private Requirement(JsonObject o)
        {
            type = string(o, "type"); text = string(o, "text"); skill = string(o, "skill"); state = string(o, "state");
            level = o.has("level") ? o.get("level").getAsInt() : 0;
            gameId = o.has("gameId") ? o.get("gameId").getAsInt() : -1;
            boostable = o.has("boostable") && o.get("boostable").getAsBoolean();
            if (!java.util.Arrays.asList("skill", "quest", "check").contains(type)
                || "skill".equals(type) && (level < 1 || level > 99 || skill.isEmpty()))
                throw new IllegalStateException("Invalid diary requirement.");
        }
    }

    private static String string(JsonObject o, String key) { return o.has(key) ? o.get(key).getAsString() : ""; }
    private static List<String> strings(JsonObject o, String key)
    {
        List<String> result = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray(key)) result.add(e.getAsString());
        return Collections.unmodifiableList(result);
    }
}

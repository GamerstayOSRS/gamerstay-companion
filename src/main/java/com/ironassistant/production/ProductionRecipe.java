package com.ironassistant.production;

import com.ironassistant.Catalog;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

/** Small audited catalogue. Every calculation uses one recipe, so alternatives never share XP totals. */
public final class ProductionRecipe
{
    public static final List<ProductionRecipe> ALL;
    public final String id, name, skill, herb, grimy, unfinished, secondary, tool;
    public final int level, doses;
    public final double xp;

    private ProductionRecipe(String id, String name, int level, double xp,
                             String herb, String grimy, String unfinished, String secondary)
    {
        this.id = id;
        this.name = name;
        this.level = level;
        this.xp = xp;
        this.herb = herb;
        this.grimy = grimy;
        this.unfinished = unfinished;
        this.secondary = secondary;
        this.skill = herb == null ? "Crafting" : "Herblore";
        this.doses = herb == null ? 0 : 3;
        this.tool = herb == null ? "Glassblowing pipe" : null;
    }

    static
    {
        List<ProductionRecipe> recipes = new ArrayList<>();
        Catalog.read("production/recipes.json").entrySet().forEach(e ->
        {
            JsonObject r = e.getValue().getAsJsonObject();
            recipes.add(new ProductionRecipe(e.getKey(), r.get("name").getAsString(),
                r.get("level").getAsInt(), r.get("xp").getAsDouble(), Catalog.text(r, "herb"),
                Catalog.text(r, "grimy"), Catalog.text(r, "unfinished"), r.get("secondary").getAsString()));
        });
        ALL = List.copyOf(recipes);
    }

    public static ProductionRecipe find(String id)
    {
        for (ProductionRecipe recipe : ALL) if (recipe.id.equals(id)) return recipe;
        throw new IllegalArgumentException("Choose a supported recipe.");
    }

    public String wikiUrl()
    {
        return "https://oldschool.runescape.wiki/w/" + name.replace(' ', '_');
    }

    @Override public String toString() { return name + " · " + level; }
}

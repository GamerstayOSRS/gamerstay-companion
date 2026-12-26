package com.ironassistant.production;

import java.util.ArrayList;
import java.util.Collections;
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
        recipes.add(potion("attack", "Attack potion", 3, 25, "Guam leaf", "Grimy guam leaf", "Guam", "Eye of newt"));
        recipes.add(potion("antipoison", "Antipoison", 5, 37.5, "Marrentill", "Grimy marrentill", "Marrentill", "Unicorn horn dust"));
        recipes.add(potion("strength", "Strength potion", 12, 50, "Tarromin", "Grimy tarromin", "Tarromin", "Limpwurt root"));
        recipes.add(potion("energy", "Energy potion", 26, 67.5, "Harralander", "Grimy harralander", "Harralander", "Chocolate dust"));
        recipes.add(potion("prayer", "Prayer potion", 38, 87.5, "Ranarr weed", "Grimy ranarr weed", "Ranarr", "Snape grass"));
        recipes.add(potion("super_attack", "Super attack", 45, 100, "Irit leaf", "Grimy irit leaf", "Irit", "Eye of newt"));
        recipes.add(potion("super_energy", "Super energy", 52, 117.5, "Avantoe", "Grimy avantoe", "Avantoe", "Mort myre fungus"));
        recipes.add(potion("super_strength", "Super strength", 55, 125, "Kwuarm", "Grimy kwuarm", "Kwuarm", "Limpwurt root"));
        recipes.add(potion("super_restore", "Super restore", 63, 142.5, "Snapdragon", "Grimy snapdragon", "Snapdragon", "Red spiders' eggs"));
        recipes.add(potion("super_defence", "Super defence", 66, 150, "Cadantine", "Grimy cadantine", "Cadantine", "White berries"));
        recipes.add(potion("antifire", "Antifire potion", 69, 157.5, "Lantadyme", "Grimy lantadyme", "Lantadyme", "Dragon scale dust"));
        recipes.add(potion("ranging", "Ranging potion", 72, 162.5, "Dwarf weed", "Grimy dwarf weed", "Dwarf weed", "Wine of zamorak"));
        recipes.add(potion("magic", "Magic potion", 76, 172.5, "Lantadyme", "Grimy lantadyme", "Lantadyme", "Potato cactus"));
        recipes.add(potion("saradomin_brew", "Saradomin brew", 81, 180, "Toadflax", "Grimy toadflax", "Toadflax", "Crushed nest"));
        recipes.add(glass("beer_glass", "Beer glass", 1, 17.5));
        recipes.add(glass("candle_lantern", "Empty candle lantern", 4, 19));
        recipes.add(glass("oil_lamp", "Empty oil lamp", 12, 25));
        recipes.add(glass("vial", "Vial", 33, 35));
        recipes.add(glass("fishbowl", "Empty fishbowl", 42, 42.5));
        recipes.add(glass("unpowered_orb", "Unpowered orb", 46, 52.5));
        recipes.add(glass("lantern_lens", "Lantern lens", 49, 55));
        recipes.add(glass("light_orb", "Empty light orb", 87, 70));
        ALL = Collections.unmodifiableList(recipes);
    }

    private static ProductionRecipe potion(String id, String name, int level, double xp,
                                           String herb, String grimy, String unfinished, String secondary)
    {
        return new ProductionRecipe(id, name, level, xp, herb, grimy, unfinished + " potion (unf)", secondary);
    }

    private static ProductionRecipe glass(String id, String name, int level, double xp)
    {
        return new ProductionRecipe(id, name, level, xp, null, null, null, "Molten glass");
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

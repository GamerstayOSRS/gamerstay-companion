package com.ironassistant.production;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class ProductionPlan
{
    public final ProductionRecipe recipe;
    public final int batches;
    public final boolean includeGroup, respectBudgets, completeScan;
    public final long personalCapacity, selectedCapacity;
    public final int currentLevel, projectedLevel;
    public final double batchXp;
    public final List<Material> materials;
    public final List<String> requirements;
    public final long grimyToClean;

    ProductionPlan(ProductionRecipe recipe, int batches, boolean includeGroup, boolean respectBudgets,
                   boolean completeScan, long personalCapacity, long selectedCapacity, int currentLevel,
                   int projectedLevel, List<Material> materials, List<String> requirements, long grimyToClean)
    {
        this.recipe = recipe;
        this.batches = batches;
        this.includeGroup = includeGroup;
        this.respectBudgets = respectBudgets;
        this.completeScan = completeScan;
        this.personalCapacity = personalCapacity;
        this.selectedCapacity = selectedCapacity;
        this.currentLevel = currentLevel;
        this.projectedLevel = projectedLevel;
        this.batchXp = batches * recipe.xp;
        this.materials = Collections.unmodifiableList(new ArrayList<>(materials));
        this.requirements = Collections.unmodifiableList(new ArrayList<>(requirements));
        this.grimyToClean = grimyToClean;
    }

    public long ready() { return requirements.isEmpty() ? Math.min(batches, selectedCapacity) : 0; }
    public String outputLabel() { return recipe.doses > 0 ? batches + " potions · " + (batches * 3L) + " doses" : batches + " items"; }
    public String xpLabel() { return number(batchXp) + " " + recipe.skill + " XP"; }
    public static String number(double value)
    {
        return new DecimalFormat("#,##0.#", DecimalFormatSymbols.getInstance(Locale.ENGLISH)).format(value);
    }

    public String sessionTitle() { return "Make " + batches + " × " + recipe.name; }
    public String sessionNote()
    {
        StringBuilder note = new StringBuilder(outputLabel()).append(". ");
        if (!requirements.isEmpty()) note.append(String.join("; ", requirements)).append(". ");
        for (Material material : materials)
            if (material.missing() > 0) note.append("Need ").append(material.missing()).append(' ').append(material.name).append("; ");
        if (grimyToClean > 0) note.append("Clean ").append(grimyToClean).append(" herbs first. ");
        if (includeGroup) note.append("Recheck shared stock. ");
        note.append("Review Make supplies before crafting.");
        return note.length() <= 240 ? note.toString() : note.substring(0, 239) + "…";
    }

    public static final class Material
    {
        public final String name;
        public final long needed, seen, budgeted, available;
        public final boolean reusable;
        Material(String name, long needed, long seen, long budgeted, long available, boolean reusable)
        {
            this.name = name;
            this.needed = needed;
            this.seen = seen;
            this.budgeted = budgeted;
            this.available = available;
            this.reusable = reusable;
        }
        public long missing() { return Math.max(0, needed - available); }
    }
}

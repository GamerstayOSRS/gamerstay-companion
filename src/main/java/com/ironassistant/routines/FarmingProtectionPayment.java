package com.ironassistant.routines;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Authored, optional gardener payments. Basket quantities mean full baskets, not loose fruit. */
public final class FarmingProtectionPayment
{
    public static final class Ingredient
    {
        public final String itemName, label;
        public final int quantity;
        public final boolean basket;
        private Ingredient(String itemName, String label, int quantity, boolean basket)
        { this.itemName = itemName; this.label = label; this.quantity = quantity; this.basket = basket; }
        public String describe(long amount) { return amount + " × " + label; }
    }
    public static final class Payment
    {
        public final String crop;
        public final List<Ingredient> ingredients;
        private Payment(String crop, Ingredient... items)
        { this.crop = crop; ingredients = Collections.unmodifiableList(Arrays.asList(items)); }
        public boolean isFree() { return ingredients.isEmpty(); }
        public String describe(int trees)
        {
            return isFree() ? "No payment — immune to disease" : ingredients.stream()
                .map(i -> i.describe((long)i.quantity * trees)).collect(Collectors.joining(" + "));
        }
    }
    private static final Map<String, Payment> PAYMENTS = new LinkedHashMap<>();
    static
    {
        add("Oak", basket("Tomatoes(5)", "full tomato basket", 1));
        add("Willow", basket("Apples(5)", "full apple basket", 1));
        add("Maple", basket("Oranges(5)", "full orange basket", 1));
        add("Yew", item("Cactus spine", "cactus spines", 10));
        add("Magic", item("Coconut", "coconuts", 25));
        add("Apple", item("Sweetcorn", "sweetcorn", 9));
        add("Banana", basket("Apples(5)", "full apple basket", 4));
        add("Orange", basket("Strawberries(5)", "full strawberry basket", 3));
        add("Curry", basket("Bananas(5)", "full banana basket", 5));
        add("Pineapple", item("Watermelon", "watermelons", 10));
        add("Papaya", item("Pineapple", "pineapples", 10));
        add("Palm", item("Papaya fruit", "papaya fruit", 15));
        add("Dragonfruit", item("Coconut", "coconuts", 15));
        add("Teak", item("Limpwurt root", "limpwurt roots", 15));
        add("Mahogany", item("Yanillian hops", "Yanillian hops", 25));
        add("Camphor", item("White berries", "white berries", 10));
        add("Ironwood", item("Curry leaf", "curry leaves", 10));
        add("Rosewood", item("Dragonfruit", "dragonfruit", 8));
        add("Calquat", item("Poison ivy berries", "poison ivy berries", 8));
        add("Crystal");
        add("Spirit", item("Monkey nuts", "monkey nuts", 5), item("Monkey bar", "monkey bar", 1), item("Ground tooth", "ground tooth", 1));
        add("Celastrus", item("Potato cactus", "potato cactus", 8));
        add("Redwood", item("Dragonfruit", "dragonfruit", 6));
    }
    private FarmingProtectionPayment() { }
    private static Ingredient item(String name, String label, int quantity) { return new Ingredient(name,label,quantity,false); }
    private static Ingredient basket(String name, String label, int quantity) { return new Ingredient(name,label,quantity,true); }
    private static void add(String crop, Ingredient... ingredients)
    { PAYMENTS.put(crop.toLowerCase(Locale.ROOT), new Payment(crop + " tree", ingredients)); }
    public static Payment lookup(String crop)
    {
        String key = crop == null ? "" : crop.trim().toLowerCase(Locale.ROOT);
        key = key.replaceFirst(" (tree seed|tree|sapling|seed)$", "");
        if (key.equals("acorn")) key = "oak";
        if (key.equals("crystal acorn")) key = "crystal";
        return PAYMENTS.get(key);
    }
    public static String forCrop(String crop)
    {
        Payment payment = lookup(crop);
        return payment == null ? "" : payment.describe(1);
    }
}

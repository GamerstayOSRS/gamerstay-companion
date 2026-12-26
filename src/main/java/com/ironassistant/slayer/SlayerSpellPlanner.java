package com.ironassistant.slayer;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Conservative spell planning from observed account state, not a DPS calculator. */
public final class SlayerSpellPlanner
{
    private static final String[] ELEMENTS = {"air", "water", "earth", "fire"};
    private static final String[] TIERS = {"Strike", "Bolt", "Blast", "Wave", "Surge"};
    private static final String[] CATALYST = {"mind", "chaos", "death", "blood", "wrath"};
    private static final int[][] LEVELS = {{1,5,9,13}, {17,23,29,35}, {41,47,53,59}, {62,65,70,75}, {81,85,90,95}};
    private static final int[][] DAMAGE = {{2,4,6,8}, {9,10,11,12}, {13,14,15,16}, {17,18,19,20}, {21,22,23,24}};
    private static final int[] AIR_COST = {1,2,3,5,7};
    private static final int[][] ELEMENT_COST = {{0,0,0,0,0}, {1,2,3,7,10}, {2,3,4,7,10}, {3,4,5,7,10}};
    private static final String[] RUNES = {"air", "water", "earth", "fire", "mind", "chaos", "death", "blood", "wrath"};
    private static final int[] RUNE_IDS = {556,555,557,554,558,562,560,565,21880};
    private static final String[] COMBOS = {"mist", "dust", "mud", "smoke", "steam", "lava"};
    private static final int[] COMBO_IDS = {4695,4696,4698,4697,4694,4699};
    private static final int[][] PAIRS = {{0,1},{0,2},{1,2},{0,3},{1,3},{2,3}};

    public static final class Advice
    {
        public String spell = "", text = "", readiness = "";
        public boolean eligible;
        public int elementBonus, baseMax;
        public long stockCasts, carriedCasts;
        /** Relative planning weight; does not represent damage per second. */
        double score() { return eligible ? baseMax * 5.0 + elementBonus * 2.0 : -5000; }
    }

    private static final class Spell
    {
        String name, element = "";
        int level, base;
        boolean charges;
        final Map<String, Integer> runes = new LinkedHashMap<>();
        Spell(String name, int level, int base) { this.name = name; this.level = level; this.base = base; }
        Spell rune(String name, int amount) { runes.put(name, amount); return this; }
    }

    public Advice advise(AccountSnapshot account, String task, SlayerTarget target, String selectedWeapon)
    {
        String weapon = selectedWeapon == null ? "" : selectedWeapon.toLowerCase(Locale.ROOT);
        int magic = level(account, "magic");
        if (account != null && account.skills != null) for (Map.Entry<String, AccountSnapshot.SkillSnapshot> e : account.skills.entrySet())
            if (e.getKey().equalsIgnoreCase("magic") && e.getValue() != null)
                magic = Math.min(magic, Math.max(0, e.getValue().boostedLevel));
        boolean leafy = task.contains("kurask") || task.contains("turoth");
        if (weapon.isEmpty()) return blocked("Select a usable Magic weapon before choosing a spell.");
        if (weapon.contains("uncharged") || weapon.contains("(empty)")) return blocked("Selected weapon is empty; charge it before using its spell.");
        if (leafy && (!weapon.contains("slayer's staff") || magic < 50 || level(account, "slayer") < 55))
            return blocked("These creatures require Magic Dart: 50 Magic, 55 Slayer and a supported Slayer's staff.");

        if (!leafy && powered(weapon))
        {
            int required = weapon.contains("warped") ? 56 : weapon.contains("swamp") ? 78
                : weapon.contains("sanguinesti") ? 82 : weapon.contains("shadow") ? 85 : 75;
            if (magic < required) return blocked("This powered spell needs " + required + " Magic. Restore drained levels or choose another weapon.");
            Advice a = new Advice();
            a.spell = "Built-in powered spell";
            a.eligible = true;
            // Only used as a conservative ranking hint, never shown as an exact max hit.
            a.baseMax = weapon.contains("shadow") ? magic / 3 + 1 : weapon.contains("warped") ? Math.max(1, (magic * 8 + 96) / 37)
                : Math.max(1, magic / 3 - (weapon.contains("swamp") ? 2 : weapon.contains("sanguinesti") ? 1 : 5));
            a.readiness = "Check weapon charges · powered spell";
            a.text = "Use the weapon's built-in spell on any spellbook. Check its charges before leaving."
                + "\nPowered spells do not receive elemental weakness bonuses. Damage depends on the weapon and setup.";
            return a;
        }
        if (account == null || account.spellbook == null) return blocked("Current spellbook is unknown. Refresh while logged in to check spell access.");
        List<Spell> candidates = new ArrayList<>();
        String context;
        if (leafy)
        {
            if (account.spellbook != 0) return blocked("Switch to the Standard spellbook for Magic Dart; other spells cannot damage this task.");
            Spell dart = new Spell("Magic Dart", 50, 10 + magic / 10).rune("mind", 4).rune("death", 1);
            if (weapon.contains("(e)")) { dart.charges = true; dart.base = 13 + magic / 6; }
            candidates.add(dart);
            context = "Task-restricted spell; elemental spells cannot damage this creature.";
        }
        else if (weapon.contains("iban"))
        {
            if (account.spellbook != 0 || magic < 50 || !quest(account, "Underground Pass"))
                return blocked("Iban Blast needs 50 Magic, Underground Pass and the Standard spellbook.");
            Spell iban = new Spell("Iban Blast", 50, 25).rune("fire", 5).rune("death", 1);
            iban.charges = true;
            candidates.add(iban);
            context = "Iban Blast has no elemental weakness bonus; fire rune cost does not make it a fire spell.";
        }
        else if (account.spellbook == 1)
        {
            if (!quest(account, "Desert Treasure I")) return blocked("Ancient spells require Desert Treasure I. Quest completion is not recorded.");
            candidates.add(new Spell("Smoke Burst", 62, 17).rune("air", 2).rune("fire", 2).rune("chaos", 4).rune("death", 2));
            candidates.add(new Spell("Ice Burst", 70, 22).rune("water", 4).rune("chaos", 4).rune("death", 2));
            candidates.add(new Spell("Ice Barrage", 94, 30).rune("water", 6).rune("death", 4).rune("blood", 2));
            context = "Multi-target option: use only where monsters can be grouped in multicombat. Ancient spells receive no elemental weakness bonus.";
        }
        else if (account.spellbook == 0)
        {
            String element = target == null || target.element.isEmpty() ? "air" : target.element;
            int e = 0;
            for (int i = 0; i < ELEMENTS.length; i++) if (ELEMENTS[i].equals(element)) e = i;
            for (int tier = 0; tier < TIERS.length; tier++)
            {
                int base = DAMAGE[tier][0];
                for (int i = 0; i < 4; i++) if (magic >= LEVELS[tier][i]) base = DAMAGE[tier][i];
                Spell s = new Spell((e == 0 ? "Wind" : SlayerTarget.title(element)) + " " + TIERS[tier], LEVELS[tier][e], base);
                s.element = element;
                s.rune("air", AIR_COST[tier] + (e == 3 && tier < 3 ? 1 : 0));
                if (e > 0) s.rune(element, ELEMENT_COST[e][tier]);
                s.rune(CATALYST[tier], 1);
                candidates.add(s);
            }
            context = target == null || target.element.isEmpty()
                ? "Wind spell baseline: no audited elemental advantage for this target. Other setups may be better."
                : "Matches this variant's " + element + " weakness. Same-tier base damage scales with unlocked elemental spells.";
        }
        else return blocked("Current spellbook is " + (account.spellbook == 2 ? "Lunar" : "Arceuus")
            + ". This planner checks Standard, selected Ancient and powered spells; choose a spell manually or switch books.");

        Spell highest = null, funded = null;
        for (Spell s : candidates)
        {
            if (s.level > magic) continue;
            highest = s;
            if (casts(account, s.runes, weapon, true) > 0) funded = s;
        }
        if (highest == null) return blocked("No supported spell is available on this spellbook at your current Magic level (temporary boosts excluded).");
        Spell selected = funded == null ? highest : funded;
        Advice a = new Advice();
        a.spell = selected.name; a.baseMax = selected.base;
        a.stockCasts = casts(account, selected.runes, weapon, true);
        a.carriedCasts = casts(account, selected.runes, weapon, false);
        a.eligible = a.stockCasts > 0;
        a.elementBonus = target != null && !selected.element.isEmpty() && target.element.equals(selected.element) ? target.weaknessPercent : 0;
        a.readiness = a.stockCasts == 0 ? "Check spell supplies · no casts in observed loose runes"
            : selected.charges ? "Check staff charges · spell runes observed"
            : "Spell runes observed · " + number(a.stockCasts) + " casts";
        List<String> costs = new ArrayList<>();
        for (Map.Entry<String, Integer> cost : selected.runes.entrySet())
            costs.add(infinite(weapon, cost.getKey()) ? cost.getKey() + " supplied by staff" : cost.getValue() + " " + cost.getKey());
        a.text = selected.name + " · " + selected.level + " Magic\n" + context
            + "\nPer cast: " + String.join(", ", costs) + "."
            + "\nObserved stock: " + number(a.stockCasts) + " casts; carried runes: " + number(a.carriedCasts) + " with this weapon."
            + (funded != null && funded != highest ? "\nHigher tier unlocked: " + highest.name + "; its runes were not observed." : "")
            + (account.bank == null ? "\nBank not scanned." : "\nBank scan: " + scanDate(account.bank.capturedAtUtc) + ".")
            + "\nRune pouch contents and tome pages are not counted. Check autocast support and select the spell in game.";
        return a;
    }

    private static String number(long value) { return String.format(Locale.US, "%,d", value); }
    private static String scanDate(String value)
    {
        try { return java.time.Instant.parse(value).atZone(java.time.ZoneOffset.UTC).format(java.time.format.DateTimeFormatter.ofPattern("MMM d, HH:mm 'UTC'", Locale.US)); }
        catch (RuntimeException ex) { return "date unknown"; }
    }

    private static Advice blocked(String reason)
    {
        Advice a = new Advice(); a.readiness = "Check spell access"; a.text = reason; return a;
    }
    static boolean powered(String weapon)
    {
        return weapon.contains("trident of") || weapon.contains("warped sceptre") || weapon.contains("sanguinesti") || weapon.contains("tumeken's shadow");
    }
    private static int level(AccountSnapshot a, String skill)
    {
        if (a != null && a.skills != null) for (Map.Entry<String, AccountSnapshot.SkillSnapshot> e : a.skills.entrySet())
            if (e.getKey().equalsIgnoreCase(skill) && e.getValue() != null) return e.getValue().level;
        return 0;
    }
    private static boolean quest(AccountSnapshot a, String name)
    {
        if (a == null || a.quests == null || a.quests.finished == null) return false;
        for (String q : a.quests.finished) if (name.equalsIgnoreCase(q) || (name.equals("Desert Treasure I") && "Desert Treasure".equalsIgnoreCase(q))) return true;
        return false;
    }
    static boolean infinite(String weapon, String element)
    {
        if (!weapon.contains("staff")) return false;
        if (weapon.contains("staff of " + element) || weapon.contains(element + " battlestaff") || weapon.contains(element + " staff")) return true;
        for (int i = 0; i < COMBOS.length; i++)
            if ((weapon.contains(COMBOS[i] + " battlestaff") || weapon.contains(COMBOS[i] + " staff"))
                && (ELEMENTS[PAIRS[i][0]].equals(element) || ELEMENTS[PAIRS[i][1]].equals(element))) return true;
        return false;
    }
    static long casts(AccountSnapshot a, Map<String, Integer> costs, String weapon, boolean bank)
    {
        if (a == null) return 0;
        long[] quantities = new long[RUNES.length];
        count(a.inventory, quantities); count(a.equipment, quantities);
        if (bank && a.bank != null) count(a.bank.items, quantities);
        long total = Long.MAX_VALUE;
        for (Map.Entry<String, Integer> cost : costs.entrySet())
        {
            if (infinite(weapon, cost.getKey())) continue;
            for (int i = 0; i < RUNES.length; i++) if (RUNES[i].equals(cost.getKey())) total = Math.min(total, quantities[i] / cost.getValue());
        }
        return total == Long.MAX_VALUE ? 0 : total;
    }
    private static void count(List<ItemStackSnapshot> items, long[] quantities)
    {
        if (items == null) return;
        for (ItemStackSnapshot item : items)
        {
            if (item == null || item.quantity <= 0) continue;
            for (int i = 0; i < RUNE_IDS.length; i++) if (item.id == RUNE_IDS[i]) quantities[i] += item.quantity;
            // Supported spells consume at most two elemental types. A combination rune
            // supplies both in one cast, so taking the minimum capacity is exact here.
            for (int i = 0; i < COMBO_IDS.length; i++) if (item.id == COMBO_IDS[i])
            { quantities[PAIRS[i][0]] += item.quantity; quantities[PAIRS[i][1]] += item.quantity; }
        }
    }
}

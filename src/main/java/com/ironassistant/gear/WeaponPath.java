package com.ironassistant.gear;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.ItemID;

import static com.ironassistant.gear.GearUpgradeService.level;
import static com.ironassistant.gear.GearUpgradeService.normalize;
import static com.ironassistant.gear.GearUpgradeService.questFinished;
import static com.ironassistant.gear.GearUpgradeService.title;

/**
 * One progression lane per style, independent of the armour shortlist. Order is
 * a suggested collection route, not a damage ranking against a particular NPC.
 * Only wield requirements gate owned items. Drop and crafting levels belong to
 * the acquisition route, since e.g. another group member can supply the item.
 */
final class WeaponPath
{
    private static final int WEAPON_SLOT = 3;
    private static final WeaponPath MELEE = new WeaponPath("attack", 60,
        new Step("Mithril scimitar", 20, "Fast early slash weapon.", "Al Kharid scimitar shop."),
        new Step("Rune scimitar", 40, "Fast slash for training.", "Fire giants or Zamorak warriors.")
            .alias("Rune scimitar (guthix)", "Rune scimitar (saradomin)", "Rune scimitar (zamorak)"),
        new Step("Dragon scimitar", 60, "Good for Strength training.", "Ape Atoll scimitar shop.")
            .quest("Monkey Madness I").alias("Dragon scimitar (or)"),
        new Step("Zombie axe", 65, "Slower hits with a crush option.", "Armoured zombies during Defender of Varrock. Repair at 70 Smithing."),
        new Step("Abyssal whip", 70, "Fast slash for general Slayer.", "Abyssal demons at 85 Slayer.")
            .alias("Abyssal whip (or)", "Volcanic abyssal whip", "Frozen abyssal whip"),
        new Step("Osmumten's fang", 82, "Accurate stab against high Defence.", "Tombs of Amascut.")
            .alias("Osmumten's fang (or)"),
        new Step("Scythe of vitur", 80, "Multiple hits on large targets.", "Theatre of Blood.")
            .needs("strength", 90).alias("Holy scythe of vitur", "Sanguine scythe of vitur")
            .charge("Charge for full damage", "Scythe of vitur (uncharged)", "Holy scythe of vitur (uncharged)", "Sanguine scythe of vitur (uncharged)"));

    private static final WeaponPath RANGED = new WeaponPath("ranged", 61,
        new Step("Oak shortbow", 5, "Fast early Ranged training.", "Lowe's Archery Emporium in Varrock."),
        new Step("Willow shortbow", 20, "Fast training with up to mithril arrows.", "Lowe's Archery Emporium in Varrock."),
        new Step("Maple shortbow", 30, "Fast training with up to adamant arrows.", "Lowe's Archery Emporium in Varrock."),
        new Step("Yew shortbow", 40, "Can fire rune arrows.", "Fletch and string a yew shortbow."),
        new Step("Magic shortbow", 50, "Fast attacks against low Defence.", "Hard clues or Fletching.")
            .alias("Magic shortbow (i)"),
        new Step("Rune crossbow", 61, "Use enchanted bolts and an off-hand.", "Crazy archaeologist in the Wilderness, or fletch one."),
        new Step("Toxic blowpipe", 75, "Fast damage against low Defence.", "Zulrah's tanzanite fang and 78 Fletching.")
            .charge("Load darts and Zulrah's scales", "Toxic blowpipe (empty)"),
        new Step("Bow of faerdhinen", 80, "Accurate at range with crystal armour.", "Enhanced crystal weapon seed from the Gauntlet.")
            .needs("agility", 70).quest("Song of the Elves").alias("Bow of faerdhinen (c)")
            .charge("Charge with crystal shards", "Bow of faerdhinen (inactive)"),
        new Step("Twisted bow", 85, "Excels against targets with high Magic.", "Chambers of Xeric."));

    private static final WeaponPath MAGIC = new WeaponPath("magic", 62,
        new Step("Staff of fire", 1, "Saves fire runes while casting.", "Zaff's staff shop in Varrock."),
        new Step("Iban's staff", 50, "Unlock Iban Blast for early bosses.", "Underground Pass quest reward.")
            .needs("attack", 50).quest("Underground Pass").alias("Iban's staff (u)"),
        new Step("Warped sceptre", 62, "A powered staff for any spellbook.", "Warped creatures during The Path of Glouphrie, 56 Slayer.")
            .charge("Charge with chaos and earth runes", "Warped sceptre (uncharged)"),
        new Step("Trident of the seas", 75, "A stronger built-in spell.", "Cave krakens on task at 87 Slayer.")
            .alias("Trident of the seas (full)", "Trident of the seas (e)", "Trident of the seas (o)", "Trident of the seas (full) (o)", "Trident of the seas (e) (o)")
            .charge("Charge with runes and coins", "Uncharged trident", "Uncharged trident (e)", "Uncharged trident (o)", "Uncharged trident (e) (o)"),
        new Step("Trident of the swamp", 78, "More damage and a chance to venom.", "Add Zulrah's magic fang to an uncharged trident at 59 Crafting.")
            .alias("Trident of the swamp (e)", "Trident of the swamp (o)", "Trident of the swamp (e) (o)")
            .charge("Charge with runes and Zulrah's scales", "Uncharged toxic trident", "Uncharged toxic trident (e)", "Uncharged toxic trident (o)", "Uncharged toxic trident (e) (o)"),
        new Step("Sanguinesti staff", 82, "A powered staff that can heal you.", "Theatre of Blood.")
            .alias("Holy sanguinesti staff")
            .charge("Charge with blood runes", "Sanguinesti staff (uncharged)", "Holy sanguinesti staff (uncharged)"),
        new Step("Tumeken's shadow", 85, "Amplifies the magic bonuses on your gear.", "Tombs of Amascut.")
            .charge("Charge with soul and chaos runes", "Tumeken's shadow (uncharged)"));

    static WeaponPath forStyle(GearStyle style)
    {
        switch (style)
        {
            case RANGED: return RANGED;
            case MAGIC: return MAGIC;
            default: return MELEE;
        }
    }

    private final String skill;
    private final int ceiling;
    private final Step[] steps;
    private final Map<String, Integer> index = new HashMap<>();

    private WeaponPath(String skill, int ceiling, Step... steps)
    {
        this.skill = skill;
        this.ceiling = ceiling;
        this.steps = steps;
        for (int i = 0; i < steps.length; i++)
        {
            for (String name : steps[i].names) index.put(normalize(name), i);
            for (String name : steps[i].empty) index.put(normalize(name), i);
        }
    }

    GearUpgrade analyze(AccountSnapshot snapshot, List<GearUpgrade> equipNow)
    {
        // Match complete item names only, once per container. Parts, unstrung
        // bows, upgrade kits and bank placeholders are not weapons.
        ItemStackSnapshot[] owned = new ItemStackSnapshot[steps.length];
        String equipped = scan(owned, snapshot.equipment, true);
        scan(owned, snapshot.inventory, false);
        if (snapshot.bank != null) scan(owned, snapshot.bank.items, false);
        if (snapshot.groupStorage != null) scan(owned, snapshot.groupStorage.items, false);

        int worn = index.getOrDefault(normalize(equipped), -1);
        boolean uncertain = worn < 0 && !equipped.isEmpty();
        int usable = -1;
        int locked = -1;
        for (int i = 0; i < steps.length; i++)
        {
            if (owned[i] == null) continue;
            if (blockers(snapshot, i, owned[i]).isEmpty())
            {
                usable = i;
                locked = -1;
            }
            else if (locked < 0) locked = i;
        }
        if (usable > worn && !uncertain)
        {
            Step step = steps[usable];
            equipNow.add(new GearUpgrade("Weapon", equipped.isEmpty() ? "Nothing equipped" : equipped,
                owned[usable].name, owned[usable].name, step.reason, step.requirement(skill), "",
                step.wiki(), GearUpgrade.State.EQUIP_NOW, 200, List.of(), false));
        }

        // Always keep one goal, even when the wearable weapon was banked
        // or the next drop is months away. Do not send owners back to farm it.
        boolean complete = usable == steps.length - 1;
        int target = usable < 0 ? startingPoint(snapshot) : usable + 1;
        if (locked >= 0) target = locked;
        if (complete) target = usable;
        Step step = steps[target];
        GearUpgrade.State state = locked >= 0 ? GearUpgrade.State.OWNED_LOCKED
            : complete ? GearUpgrade.State.PATH_COMPLETE : GearUpgrade.State.NEXT_TARGET;
        String current = usable >= 0 ? owned[usable].name : equipped;
        return new GearUpgrade("Weapon", current, owned[target] == null ? step.name : owned[target].name,
            "", step.reason, step.requirement(skill), owned[target] == null ? step.source : "",
            step.wiki(), state, 0, blockers(snapshot, target, owned[target]), uncertain);
    }

    // Without a recognised weapon start near the player's base level, but
    // don't jump straight to rare boss drops just because a skill is high.
    private int startingPoint(AccountSnapshot snapshot)
    {
        int base = level(snapshot, skill);
        int target = 0;
        while (target + 1 < steps.length && steps[target + 1].level <= Math.min(base, ceiling)) target++;
        return target;
    }

    private String scan(ItemStackSnapshot[] owned, List<ItemStackSnapshot> items, boolean equipment)
    {
        String worn = "";
        if (items == null) return worn;
        for (ItemStackSnapshot item : items)
        {
            if (item == null || item.name == null || item.quantity <= 0) continue;
            if (equipment)
            {
                if (item.slot != WEAPON_SLOT) continue;
                worn = item.name.trim();
            }
            Integer i = index.get(normalize(item.name));
            if (i == null) continue;
            if (owned[i] == null || steps[i].setup(owned[i]) != null && steps[i].setup(item) == null)
                owned[i] = item;
        }
        return worn;
    }

    private List<String> blockers(AccountSnapshot snapshot, int i, ItemStackSnapshot item)
    {
        Step step = steps[i];
        List<String> missing = new ArrayList<>();
        checkLevel(missing, snapshot, skill, step.level);
        if (step.extra != null) checkLevel(missing, snapshot, step.extra, step.extraLevel);
        if (step.quest != null && !questFinished(snapshot, step.quest)) missing.add(step.quest);
        String setup = item == null ? null : step.setup(item);
        if (setup != null) missing.add(setup);
        return missing;
    }

    private static void checkLevel(List<String> out, AccountSnapshot snapshot, String skill, int goal)
    {
        int actual = level(snapshot, skill);
        if (actual < goal) out.add(title(skill) + " " + (actual > 0 ? actual + " → " : "") + goal);
    }

    private static final class Step
    {
        final String name, reason, source;
        final int level;
        final List<String> names = new ArrayList<>();
        List<String> empty = List.of();
        String quest, extra, charge;
        int extraLevel;

        Step(String name, int level, String reason, String source)
        {
            this.name = name;
            this.level = level;
            this.reason = reason;
            this.source = source;
            names.add(name);
        }

        Step alias(String... aliases) { names.addAll(List.of(aliases)); return this; }
        Step quest(String quest) { this.quest = quest; return this; }
        Step needs(String skill, int value) { extra = skill; extraLevel = value; return this; }

        Step charge(String action, String... depleted)
        {
            charge = action;
            empty = new ArrayList<>();
            for (String name : depleted) empty.add(normalize(name));
            return this;
        }

        String setup(ItemStackSnapshot item)
        {
            // The broken quest item shares its display name with the usable staff.
            if (item.id == ItemID.BROKENIBANSTAFF) return "Repair with the Dark Mage";
            if (empty.contains(normalize(item.name))) return charge;
            return item.noted ? "Unnote at a bank" : null;
        }

        String requirement(String skill)
        {
            return title(skill) + " " + level + (extra == null ? "" : " • " + title(extra) + " " + extraLevel)
                + (quest == null ? "" : " • " + quest);
        }

        String wiki()
        {
            return "https://oldschool.runescape.wiki/w/" + name.replace(' ', '_').replace("'", "%27");
        }
    }
}

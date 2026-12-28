package com.ironassistant.gear;

import com.ironassistant.Catalog;
import com.google.gson.JsonObject;
import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.ItemID;

import com.ironassistant.Catalog;
import com.google.gson.JsonObject;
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
    private static final Map<GearStyle, WeaponPath> PATHS = new java.util.EnumMap<>(GearStyle.class);
    static
    {
        Catalog.read("gear/weapons.json").entrySet().forEach(entry -> {
            JsonObject row = entry.getValue().getAsJsonObject();
            List<Step> steps = new ArrayList<>();
            row.getAsJsonArray("steps").forEach(item -> steps.add(new Step(item.getAsJsonObject())));
            PATHS.put(GearStyle.valueOf(entry.getKey()), new WeaponPath(row.get("skill").getAsString(),
                row.get("ceiling").getAsInt(), steps.toArray(new Step[0])));
        });
    }

    static WeaponPath forStyle(GearStyle style) { return PATHS.get(style); }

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
        final List<String> names, empty;
        final String quest, extra, charge;
        final int extraLevel;

        Step(JsonObject row)
        {
            name = row.get("name").getAsString();
            level = row.get("level").getAsInt();
            reason = row.get("reason").getAsString();
            source = row.get("source").getAsString();
            names = Catalog.strings(row, "names");
            empty = Catalog.strings(row, "empty");
            quest = Catalog.text(row, "quest");
            extra = Catalog.text(row, "extra");
            charge = Catalog.text(row, "charge");
            extraLevel = row.get("extraLevel").getAsInt();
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

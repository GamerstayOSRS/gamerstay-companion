package com.ironassistant.slayer;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import com.ironassistant.tasks.CombatLoadout;
import com.ironassistant.tasks.GearSuggestion;
import com.ironassistant.tasks.RecommendationService;
import com.ironassistant.tasks.TaskCategory;
import com.ironassistant.tasks.TaskMethod;
import com.ironassistant.tasks.TaskPriority;
import com.ironassistant.tasks.TaskRecommendation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemEquipmentStats;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStats;

/** Reads RuneLite's Slayer state and turns it into compact, account-aware task advice. */
@Singleton
public class SlayerTaskService
{
    private static final String SLAYER_GROUP = "slayer";
    private static final String WIKI = "https://oldschool.runescape.wiki/w/";
    private static final String IRON_ASSISTANT_GROUP = "ironassistant";
    /** Stable OSRS item id; bank snapshots can occasionally lack a resolved name. */
    public static final int STEEL_KEY_RING_ITEM_ID = 4446;
    private static final String[] MELEE_WEAPONS = {"osmumten's fang", "dragon hunter lance", "abyssal whip", "zombie axe",
        "saradomin sword", "dragon scimitar", "dragon mace", "leaf-bladed battleaxe", "leaf-bladed sword", "rune scimitar"};
    private static final String[] RANGED_WEAPONS = {"twisted bow", "bow of faerdhinen", "zaryte crossbow", "venator bow",
        "scorching bow", "toxic blowpipe", "crystal bow", "webweaver bow", "craw's bow", "eclipse atlatl",
        "dragon hunter crossbow", "armadyl crossbow", "karil's crossbow", "dragon crossbow", "hunters' sunlight crossbow",
        "hunters' crossbow", "rune crossbow", "magic shortbow (i)", "magic shortbow", "dorgeshuun crossbow"};
    private static final String[] MAGIC_WEAPONS = {"tumeken's shadow", "sanguinesti staff", "trident of the swamp",
        "trident of the seas", "dragon hunter wand", "warped sceptre", "ancient sceptre", "ancient staff", "iban's staff",
        "slayer's staff", "purging staff", "mystic water staff", "water battlestaff", "staff of water",
        "staff of air", "staff of earth", "staff of fire", "air battlestaff", "earth battlestaff", "fire battlestaff",
        "smoke battlestaff", "mist battlestaff", "dust battlestaff", "mud battlestaff", "steam battlestaff", "lava battlestaff"};

    private final ConfigManager configManager;
    private final RecommendationService recommendationService;
    private final ItemManager itemManager;
    private final SlayerSpellPlanner spells = new SlayerSpellPlanner();

    private SlayerTarget target(String task)
    {
        String id = configManager == null ? null : configManager.getRSProfileConfiguration(IRON_ASSISTANT_GROUP, "slayerTarget." + slug(task));
        return SlayerTarget.find(task, id);
    }

    public void selectTarget(String profile, String assignmentId, String task, String id)
    {
        SlayerStatus status = readStatus();
        String currentId = "current_slayer_task_" + slug(status.taskName) + "_" + status.streak + "_" + status.initialAmount;
        if (profile == null || !profile.equals(configManager.getRSProfileKey()) || !status.hasTask()
            || !status.taskName.equalsIgnoreCase(task) || !currentId.equals(assignmentId))
            throw new IllegalStateException("Account or assignment changed. Reopen Slayer details.");
        if (SlayerTarget.choices(task).stream().noneMatch(t -> Integer.toString(t.npcId).equals(id)))
            throw new IllegalArgumentException("Choose a listed creature variant.");
        configManager.setConfiguration(IRON_ASSISTANT_GROUP, profile, "slayerTarget." + slug(task), id);
    }


    @Inject
    public SlayerTaskService(ConfigManager configManager, RecommendationService recommendationService,
                             ItemManager itemManager)
    {
        this.configManager = configManager;
        this.recommendationService = recommendationService;
        this.itemManager = itemManager;
    }

    SlayerTaskService(ConfigManager configManager, RecommendationService recommendationService)
    {
        this(configManager, recommendationService, null);
    }


    public SlayerStatus readStatus()
    {
        SlayerStatus status = new SlayerStatus();
        status.taskName = clean(configManager.getRSProfileConfiguration(SLAYER_GROUP, "taskName"));
        status.location = clean(configManager.getRSProfileConfiguration(SLAYER_GROUP, "taskLocation"));
        status.amount = parseInt(configManager.getRSProfileConfiguration(SLAYER_GROUP, "amount"));
        status.initialAmount = parseInt(configManager.getRSProfileConfiguration(SLAYER_GROUP, "initialAmount"));
        status.streak = parseInt(configManager.getRSProfileConfiguration(SLAYER_GROUP, "streak"));
        status.points = parseInt(configManager.getRSProfileConfiguration(SLAYER_GROUP, "points"));
        return status;
    }

    public TaskRecommendation buildCurrentTask(AccountSnapshot snapshot)
    {
        SlayerStatus status = readStatus();
        if (!status.hasTask() || snapshot == null)
        {
            return null;
        }

        String task = status.taskName;
        String normalized = task.toLowerCase(Locale.ROOT);
        SlayerTarget target = target(task);
        SlayerTaskProfile profile = SlayerTaskProfileRegistry.find(normalized);
        List<CombatLoadout> loadouts = buildLoadouts(snapshot, normalized, profile);
        CombatLoadout bestLoadout = loadouts.get(0);
        String combatStyle = bestLoadout.getStyle();
        List<GearSuggestion> gear = bestLoadout.getGear();
        List<String> matchers = new ArrayList<>();
        List<String> hints = new ArrayList<>();
        for (GearSuggestion suggestion : gear)
        {
            matchers.add(suggestion.getItem());
            if (suggestion.isRequired())
            {
                hints.add((suggestion.isOwned() ? "Required: " : "MISSING: ") + suggestion.getItem());
            }
        }

        String wiki = WIKI + SlayerTaskProfileRegistry.canonicalWikiPage(task);

        String assignmentId = "current_slayer_task_" + slug(task) + "_" + status.streak + "_" + status.initialAmount;
        TaskRecommendation.Builder b = TaskRecommendation.builder(assignmentId, "Slayer: " + task, TaskCategory.PVM)
            .summary(status.amount + " remaining · Streak " + status.streak + " • " + status.points + " pts")
            .wiki(wiki)
            .priority(TaskPriority.HIGH)
            .today(true)
            .combat(combatStyle, target == null ? profile.getWeakness() + " · variant not audited" : target.weaknessText())
            .combatTarget(task, target == null ? "" : Integer.toString(target.npcId))
            .items(matchers.toArray(new String[0]))
            .itemHints(hints.toArray(new String[0]));

        for (TaskMethod location : buildLocationMethods(snapshot, status, profile, wiki))
        {
            b.method(location);
        }

        if (status.initialAmount > 0 && status.initialAmount >= status.amount)
        {
            b.progress(status.initialAmount - status.amount, status.initialAmount);
        }
        for (GearSuggestion suggestion : gear)
        {
            b.gear(suggestion);
        }
        for (CombatLoadout loadout : loadouts)
        {
            b.loadout(loadout);
        }
        return b.build();
    }

    private List<TaskMethod> buildLocationMethods(AccountSnapshot snapshot, SlayerStatus status,
                                                   SlayerTaskProfile profile, String wiki)
    {
        List<TaskMethod> methods = new ArrayList<>();
        SlayerTaskLocation assigned = SlayerTaskProfileRegistry.recordedLocationForTask(status.location, profile);
        List<SlayerTaskLocation> locations = assigned == null
            ? profile.unlockedLocations(snapshot) : java.util.Collections.singletonList(assigned);

        // Both black-dragon options remain inside the assigned Taverley Dungeon.
        if (assigned != null && assigned.getId().equals("taverley_black_dragons_task"))
            locations = profile.unlockedLocations(snapshot);

        SlayerTarget selected = target(status.taskName);
        if (assigned == null && selected != null && selected.npcId == 14103)
        {
            // Do not send an icy-dragon setup to the standard Taverley room.
            methods.add(TaskMethod.builder("slayer_location_tapoyauik", "Tapoyauik · icy dragons")
                .summary("Requires The Heart of Darkness. Travel manually; no verified route endpoint.")
                .wiki(WIKI + "Tapoyauik").build());
            return methods;
        }
        int index = 0;
        for (SlayerTaskLocation location : locations)
        {
            TaskMethod.Builder method = TaskMethod.builder("slayer_location_" + location.getId(), location.getLabel())
                .summary((index == 0 ? "Recommended • " : "Alternative • ") + location.getReason()
                    + (location.accessSummary(snapshot).isEmpty() ? "" : " • " + location.accessSummary(snapshot)))
                .wiki(wiki);
            String accessItem = location.requiredAccessItem(snapshot);
            if (accessItem != null)
            {
                boolean hasItem = hasAccessItem(snapshot, accessItem);
                String matcher = accessItemMatcher(snapshot, accessItem);
                String display = matcher.equalsIgnoreCase("steel key ring")
                    ? "Steel key ring · check Dusty key is stored" : accessItem;
                method.items(matcher).itemHints((hasItem ? "Bring: " : "MISSING: ") + display);
            }
            if (location.getDestination() != null)
            {
                method.destination(location.getDestination(), location.getLabel());
            }
            methods.add(method.build());
            index++;
        }
        return methods;
    }

    List<CombatLoadout> buildLoadouts(AccountSnapshot snapshot, String task, SlayerTaskProfile profile)
    {
        SlayerTarget target = target(task);
        if (target != null) profile = profile.withWeakness(target.meleeType().equals("tied") ? "" : target.meleeType().split(" / ")[0]);
        List<CombatLoadout> styles = new ArrayList<>();
        List<GearSuggestion> melee = improveWithItemStats(snapshot, task, profile,
            buildGear(snapshot, task, profile, "Melee"), "Melee");
        List<GearSuggestion> ranged = improveWithItemStats(snapshot, task, profile,
            buildGear(snapshot, task, profile, "Ranged"), "Ranged");
        List<GearSuggestion> magic = improveWithItemStats(snapshot, task, profile,
            buildGear(snapshot, task, profile, "Magic"), "Magic");

        enforceHandCompatibility(melee);
        enforceHandCompatibility(ranged);
        enforceHandCompatibility(magic);
        addCompatibleAmmunition(ranged, snapshot, "Ranged", task);
        SlayerSpellPlanner.Advice spell = spells.advise(snapshot, task, target, weapon(magic));
        double meleeScore = loadoutScore(snapshot, task, profile, melee, "Melee");
        double rangedScore = loadoutScore(snapshot, task, profile, ranged, "Ranged");
        double magicScore = !spell.eligible || hasMissingRequired(magic) ? -1_000_001
            : loadoutScore(snapshot, task, profile, magic, "Magic") + spell.score();
        List<GearSuggestion> best = melee;
        String bestStyle = "Melee";
        if (rangedScore > meleeScore && rangedScore >= magicScore)
        {
            best = ranged;
            bestStyle = "Ranged";
        }
        else if (magicScore > meleeScore && magicScore > rangedScore)
        {
            best = magic;
            bestStyle = "Magic";
        }
        String meleeAdvice = target == null ? "Check the creature's attack-style defences in the Wiki."
            : "Lowest melee defence: " + target.meleeType() + ". Choose that attack type if your weapon offers it; a defence tie has no inherent style advantage.";
        String rangedAdvice = target == null ? "Use ammunition compatible with this weapon."
            : "Lowest Ranged defence: " + target.rangedType() + ". Light includes darts and other thrown weapons; standard includes bows; heavy includes crossbows. Weapon speed, strength and special effects also matter.";
        String bestAdvice = bestStyle.equals("Magic") ? spell.text : bestStyle.equals("Melee") ? meleeAdvice : rangedAdvice;
        bestAdvice += "\nSuggested from levels, usable owned gear, task effects and checked spells; this is not a full DPS calculation.";
        if (!bestStyle.equals("Magic") && !spell.eligible) bestAdvice += "\nMagic needs checking: " + spell.readiness + ". Open Magic for details.";
        styles.add(new CombatLoadout("best", (hasMissingRequired(best) ? "Needs gear · " : "Suggested · ") + bestStyle,
            bestStyle, best, bestStyle.equals("Magic") ? spell.readiness : readiness(best, bestStyle), bestAdvice));
        styles.add(new CombatLoadout("melee", "Melee", "Melee", melee, readiness(melee, "Melee"), meleeAdvice));
        styles.add(new CombatLoadout("ranged", "Ranged", "Ranged", ranged, readiness(ranged, "Ranged"), rangedAdvice));
        styles.add(new CombatLoadout("magic", "Magic", "Magic", magic,
            hasMissingRequired(magic) ? readiness(magic, "Magic") : spell.readiness, spell.text));
        return styles;
    }

    private static String weapon(List<GearSuggestion> gear)
    {
        for (GearSuggestion g : gear) if (normalizeSlot(g).equals("Weapon") && g.isOwned()) return g.getItem();
        return "";
    }

    private double loadoutScore(AccountSnapshot snapshot, String task, SlayerTaskProfile profile,
                                List<GearSuggestion> gear, String style)
    {
        if (hasMissingRequired(gear)) return -1_000_000;
        int combatLevel = style.equals("Ranged") ? level(snapshot, "ranged")
            : style.equals("Magic") ? level(snapshot, "magic")
            : (level(snapshot, "attack") + level(snapshot, "strength")) / 2;
        double score = combatLevel * 4.0;
        String preferred = profile.getPreferredStyle().toLowerCase(Locale.ROOT);
        String weakness = profile.getWeakness().toLowerCase(Locale.ROOT);
        if (!style.equals("Magic") && preferred.contains(style.toLowerCase(Locale.ROOT))) score += 140;
        if (style.equals("Melee") && containsAny(weakness, "stab", "crush", "slash", "keris")) score += 100;

        if (itemManager == null)
        {
            return score + (suggestedStyle(snapshot, profile).toLowerCase(Locale.ROOT).contains(style.toLowerCase(Locale.ROOT)) ? 80 : 0);
        }
        Map<String, ItemStackSnapshot> owned = new LinkedHashMap<>();
        for (ItemStackSnapshot item : allItems(snapshot))
        {
            if (item != null && item.name != null) owned.put(item.name.toLowerCase(Locale.ROOT), item);
        }
        boolean hasWeapon = false;
        for (GearSuggestion suggestion : gear)
        {
            if (suggestion.isRequired() && !suggestion.isOwned()) score -= 500;
            ItemStackSnapshot item = owned.get(suggestion.getItem().toLowerCase(Locale.ROOT));
            if (item == null) continue;
            try
            {
                ItemStats stats = itemManager.getItemStats(itemManager.canonicalize(item.id));
                if (stats == null || stats.getEquipment() == null) continue;
                String slot = equipmentSlot(stats.getEquipment().getSlot());
                if (slot == null) continue;
                score += equipmentScore(stats.getEquipment(), item.name, task, profile, style, slot) * 0.35;
                if ("Weapon".equals(slot)) hasWeapon = true;
            }
            catch (RuntimeException ex)
            {
                // Keep the level/profile portion of the score when metadata is refreshing.
            }
        }
        return score + (hasWeapon ? 0 : -250);
    }

    /**
     * Replace the curated fallback picks with the strongest usable owned item
     * in every equipment slot. RuneLite's live equipment stats supply the base
     * score; known Slayer, dragonbane, demonbane and weapon-speed effects add
     * task-aware meta weighting that raw item stats do not expose.
     */
    private List<GearSuggestion> improveWithItemStats(AccountSnapshot snapshot, String task,
                                                   SlayerTaskProfile profile,
                                                   List<GearSuggestion> fallback, String style)
    {
        if (itemManager == null)
        {
            return fallback;
        }

        Map<String, ScoredItem> bestBySlot = new LinkedHashMap<>();
        boolean requiredOffhand = hasRequiredOffhand(fallback);
        boolean salveReplacesSlayerHelm = isUndead(task) && ownsUsableSalve(snapshot, style);
        Set<Integer> seen = new LinkedHashSet<>();
        for (ItemStackSnapshot item : allItems(snapshot))
        {
            if (item == null || item.id <= 0 || item.quantity <= 0 || item.name == null || !seen.add(item.id) || !canUse(snapshot, item.name))
            {
                continue;
            }
            try
            {
                int canonicalId = itemManager.canonicalize(item.id);
                ItemStats stats = itemManager.getItemStats(canonicalId);
                if (stats == null || !stats.isEquipable() || stats.getEquipment() == null)
                {
                    continue;
                }
                ItemEquipmentStats equipment = stats.getEquipment();
                String slot = equipmentSlot(equipment.getSlot());
                if (slot == null)
                {
                    continue;
                }
                String normalizedName = item.name.toLowerCase(Locale.ROOT);
                if (("Weapon".equals(slot) && containsAny(task, "kurask", "turoth")
                    && !taskWeaponValid(normalizedName, style))
                    || ("Weapon".equals(slot) && style.equals("Ranged")
                        && !hasCompatibleAmmo(snapshot, normalizedName, task))
                    || !styleCompatible(equipment, normalizedName, style, slot)
                    || (requiredOffhand && "Weapon".equals(slot) && equipment.isTwoHanded())
                    || (salveReplacesSlayerHelm && "Head".equals(slot)
                        && containsAny(normalizedName, "slayer helmet", "black mask")))
                {
                    continue;
                }
                double score = equipmentScore(equipment, item.name, task, profile, style, slot);
                if (style.equals("Magic") && slot.equals("Weapon"))
                    score += spells.advise(snapshot, task, target(task), item.name).score();
                ScoredItem previous = bestBySlot.get(slot);
                if (previous == null || score > previous.score)
                {
                    bestBySlot.put(slot, new ScoredItem(item.name, score, equipment.isTwoHanded()));
                }
            }
            catch (RuntimeException ex)
            {
                // Item metadata can be unavailable briefly while RuneLite refreshes.
            }
        }
        if (bestBySlot.isEmpty())
        {
            return fallback;
        }
        ScoredItem selectedWeapon = bestBySlot.get("Weapon");
        if (selectedWeapon != null && selectedWeapon.twoHanded)
        {
            bestBySlot.remove("Off-hand");
        }

        List<GearSuggestion> result = new ArrayList<>();
        Set<String> lockedSlots = new LinkedHashSet<>();
        for (GearSuggestion suggestion : fallback)
        {
            if (suggestion.isRequired())
            {
                String slot = normalizeSlot(suggestion);
                ScoredItem taskWeapon = bestBySlot.get("Weapon");
                if (slot.equals("Weapon") && containsAny(task, "kurask", "turoth") && taskWeapon != null)
                    result.add(new GearSuggestion("Required weapon", taskWeapon.name,
                        style.equals("Magic") ? "Cast Magic Dart; verify runes and spell selection" : "Task-compatible owned weapon", true, true));
                else result.add(suggestion);
                lockedSlots.add(slot);
            }
        }
        for (Map.Entry<String, ScoredItem> entry : bestBySlot.entrySet())
        {
            if (!lockedSlots.contains(entry.getKey()))
            {
                result.add(new GearSuggestion(entry.getKey(), entry.getValue().name,
                    "Highest usable task-adjusted " + style + " score", true, false));
            }
        }
        for (GearSuggestion suggestion : fallback)
        {
            if (suggestion.isRequired() || isEquipmentSlot(suggestion.getSlot()))
            {
                continue;
            }
            result.add(suggestion);
        }
        addCompatibleAmmunition(result, snapshot, style, task);
        return result;
    }

    private static boolean styleCompatible(ItemEquipmentStats e, String item, String style, String slot)
    {
        if (!"Weapon".equals(slot))
        {
            if (style.equalsIgnoreCase("Ranged")) return e.getArange() >= 0;
            if (style.equalsIgnoreCase("Magic")) return e.getAmagic() >= 0;
            return Math.max(e.getAstab(), Math.max(e.getAslash(), e.getAcrush())) >= 0;
        }
        if (style.equalsIgnoreCase("Ranged"))
        {
            return e.getArange() > 0 || containsAny(item, "bow", "crossbow", "blowpipe", "atlatl");
        }
        if (style.equalsIgnoreCase("Magic"))
        {
            return e.getAmagic() > 0 || containsAny(item, "staff", "wand", "sceptre", "trident");
        }
        return Math.max(e.getAstab(), Math.max(e.getAslash(), e.getAcrush())) > 0
            && !containsAny(item, "bow", "crossbow", "blowpipe", "staff", "wand", "sceptre", "trident");
    }

    private boolean ownsUsableSalve(AccountSnapshot snapshot, String style)
    {
        String[] salves = style.equalsIgnoreCase("Melee")
            ? new String[]{"salve amulet(ei)", "salve amulet (ei)", "salve amulet(i)", "salve amulet (i)",
                "salve amulet(e)", "salve amulet (e)", "salve amulet"}
            : new String[]{"salve amulet(ei)", "salve amulet (ei)", "salve amulet(i)", "salve amulet (i)"};
        return hasUsableOwned(snapshot, salves);
    }

    private void addCompatibleAmmunition(List<GearSuggestion> gear, AccountSnapshot snapshot, String style, String task)
    {
        if (!style.equalsIgnoreCase("Ranged")) return;
        gear.removeIf(g -> normalizeSlot(g).equals("Ammo"));
        String weapon = "";
        for (GearSuggestion suggestion : gear)
            if (normalizeSlot(suggestion).equals("Weapon") && suggestion.isOwned())
                weapon = suggestion.getItem().toLowerCase(Locale.ROOT);
        if (weapon.isEmpty()) return;
        List<String> candidates = SlayerAmmunition.candidates(weapon, containsAny(task, "kurask", "turoth"));
        for (String candidate : candidates)
        {
            if (ownedExact(snapshot, candidate) && canUse(snapshot, candidate))
            {
                gear.add(new GearSuggestion("Ammo", title(candidate), "Compatible owned ammunition; enchanted effects are situational", true, true));
                return;
            }
        }
        if (!candidates.isEmpty()) gear.add(new GearSuggestion("Ammo", "Compatible ammunition",
            "None of the audited ammunition types were found for " + weapon, false, true));
    }

    private static boolean hasCompatibleAmmo(AccountSnapshot snapshot, String weapon, String task)
    {
        List<String> candidates = SlayerAmmunition.candidates(weapon, containsAny(task, "kurask", "turoth"));
        if (candidates.isEmpty()) return true; // Charged/unmapped weapons get an explicit Needs checking label.
        for (String candidate : candidates) if (ownedExact(snapshot, candidate) && canUse(snapshot, candidate)) return true;
        return false;
    }

    private void enforceHandCompatibility(List<GearSuggestion> gear)
    {
        boolean twoHanded = false;
        for (GearSuggestion item : gear)
        {
            if (!normalizeSlot(item).equals("Weapon") || !item.isOwned()) continue;
            twoHanded = knownTwoHanded(item.getItem());
        }
        if (twoHanded)
        {
            if (hasRequiredOffhand(gear))
            {
                gear.removeIf(g -> normalizeSlot(g).equals("Weapon"));
                gear.add(new GearSuggestion("Weapon", "One-handed weapon", "Required shield occupies the off-hand", false, true));
            }
            else gear.removeIf(g -> normalizeSlot(g).equals("Off-hand"));
        }
    }

    private static boolean knownTwoHanded(String item)
    {
        String name = item.toLowerCase(Locale.ROOT);
        return containsAny(name, "shortbow", "longbow", "crystal bow", "faerdhinen", "twisted bow", "venator bow",
            "scorching bow", "craw's bow", "webweaver bow", "dark bow", "blowpipe", "atlatl", "karil's crossbow",
            "saradomin sword", "abyssal bludgeon", "leaf-bladed spear", "tumeken's shadow", "halberd", "2h sword");
    }

    private static boolean hasMissingRequired(List<GearSuggestion> gear)
    {
        for (GearSuggestion item : gear) if (item.isRequired() && !item.isOwned()) return true;
        return false;
    }

    private static String readiness(List<GearSuggestion> gear, String style)
    {
        if (hasMissingRequired(gear)) return "Missing required gear / ammunition";
        if (style.equals("Magic")) return "Needs checking · spell, runes and charges";
        String weapon = "";
        for (GearSuggestion item : gear)
            if (normalizeSlot(item).equals("Weapon")) weapon = item.getItem().toLowerCase(Locale.ROOT);
        if (containsAny(weapon, "dragon hunter lance", "zamorakian hasta"))
            return "Needs checking · Barbarian Training unlock";
        if (containsAny(weapon, "blowpipe", "crystal bow", "faerdhinen", "webweaver", "craw's", "arclight"))
            return "Needs checking · weapon charges / loaded ammo";
        if (style.equals("Ranged") && SlayerAmmunition.candidates(weapon, false).isEmpty())
            return "Needs checking · ammunition compatibility";
        return "Estimate · known requirements checked";
    }

    private static boolean taskWeaponValid(String weapon, String style)
    {
        if (style.equalsIgnoreCase("Melee")) return weapon.contains("leaf-bladed");
        if (style.equalsIgnoreCase("Magic")) return weapon.contains("slayer's staff");
        return SlayerAmmunition.leafyWeapon(weapon);
    }

    private static boolean ownedExact(AccountSnapshot snapshot, String name)
    {
        for (ItemStackSnapshot item : allItems(snapshot))
            if (item != null && item.quantity > 0 && name.equalsIgnoreCase(item.name)) return true;
        return false;
    }

    private static boolean hasAmmoSuggestion(List<GearSuggestion> gear)
    {
        for (GearSuggestion suggestion : gear)
        {
            if (suggestion == null) continue;
            String slot = suggestion.getSlot() == null ? "" : suggestion.getSlot();
            String item = suggestion.getItem() == null ? "" : suggestion.getItem().toLowerCase(Locale.ROOT);
            if (slot.equalsIgnoreCase("Ammo") || isAmmoLike(item)) return true;
        }
        return false;
    }

    private static List<ItemStackSnapshot> allItems(AccountSnapshot snapshot)
    {
        List<ItemStackSnapshot> result = new ArrayList<>();
        if (snapshot == null) return result;
        if (snapshot.inventory != null) result.addAll(snapshot.inventory);
        if (snapshot.equipment != null) result.addAll(snapshot.equipment);
        addContainer(result, snapshot.bank);
        addContainer(result, snapshot.groupStorage);
        return result;
    }

    private static void addContainer(List<ItemStackSnapshot> items, ContainerSnapshot container)
    {
        if (container != null && container.items != null) items.addAll(container.items);
    }

    private static String equipmentSlot(int slotIndex)
    {
        for (EquipmentInventorySlot slot : EquipmentInventorySlot.values())
        {
            if (slot.getSlotIdx() != slotIndex) continue;
            switch (slot)
            {
                case HEAD: return "Head";
                case CAPE: return "Cape";
                case AMULET: return "Neck";
                case WEAPON: return "Weapon";
                case BODY: return "Body";
                case SHIELD: return "Off-hand";
                case LEGS: return "Legs";
                case GLOVES: return "Gloves";
                case BOOTS: return "Boots";
                case RING: return "Ring";
                case AMMO: return null; // Ammo must be matched to the chosen weapon; do not guess.
                default: return null;
            }
        }
        return null;
    }

    private static double equipmentScore(ItemEquipmentStats e, String itemName, String task,
                                         SlayerTaskProfile profile, String style, String slot)
    {
        String item = itemName.toLowerCase(Locale.ROOT);
        String weakness = profile.getWeakness().toLowerCase(Locale.ROOT);
        double defence = (e.getDstab() + e.getDslash() + e.getDcrush() + e.getDmagic() + e.getDrange()) * 0.025;
        double score;
        if (style.equalsIgnoreCase("Ranged"))
        {
            score = e.getArange() + e.getRstr() * 2.4 + defence + e.getPrayer() * 0.2;
        }
        else if (style.equalsIgnoreCase("Magic"))
        {
            score = e.getAmagic() + e.getMdmg() * 100.0 * 2.5 + defence + e.getPrayer() * 0.2;
        }
        else
        {
            int attack = weakness.contains("crush") ? e.getAcrush()
                : weakness.contains("stab") || weakness.contains("keris") ? e.getAstab()
                : Math.max(e.getAstab(), Math.max(e.getAslash(), e.getAcrush()));
            score = attack + e.getStr() * 2.4 + defence + e.getPrayer() * 0.2;
        }
        score += metaEffectBonus(item, task, style);
        if (!style.equalsIgnoreCase("Magic") && "Weapon".equals(slot) && e.getAspeed() > 0)
        {
            score *= 4.0 / e.getAspeed();
        }
        return score;
    }

    private static double metaEffectBonus(String item, String task, String style)
    {
        double bonus = 0;
        boolean ranged = style.equalsIgnoreCase("Ranged");
        boolean magic = style.equalsIgnoreCase("Magic");
        boolean melee = style.equalsIgnoreCase("Melee");
        if (item.contains("slayer helmet") || item.contains("black mask"))
        {
            if (melee || item.contains("(i)")) bonus += 180;
        }
        if (isUndead(task) && item.contains("salve amulet"))
        {
            boolean imbued = item.contains("(i)") || item.contains("(ei)");
            // The unimbued Salve bonus is melee-only. Ranged and Magic need
            // the (i)/(ei) variant; do not let a cheaper amulet win those
            // styles simply because the name contains "salve".
            if (melee || imbued)
            {
                bonus += item.contains("ei") ? 220 : 180;
            }
        }
        if (task.contains("dragon") && containsAny(item, "dragon hunter lance", "dragon hunter crossbow")) bonus += 260;
        if (task.contains("dragon") && item.contains("dragon hunter wand")) bonus += 260;
        if (task.contains("demon") && containsAny(item, "emberlight", "arclight", "scorching bow", "purging staff")) bonus += 260;
        if (task.contains("kalphite") && containsAny(item, "keris partisan", "keris")) bonus += 220;
        if (ranged && item.contains("bow of faerdhinen")) bonus += 180;
        if (ranged && item.contains("toxic blowpipe")) bonus += 150;
        if (ranged && item.contains("rune crossbow")) bonus += 75;
        if (magic && containsAny(item, "trident of the swamp", "trident of the seas")) bonus += 170;
        if (magic && item.contains("warped sceptre")) bonus += 105;
        if (magic && item.contains("iban's staff")) bonus += 80;
        return bonus;
    }

    private static boolean isEquipmentSlot(String slot)
    {
        return containsAny(slot, "Head", "Cape", "Neck", "Weapon", "Body", "Off-hand", "Legs", "Gloves", "Boots", "Ring", "Ammo");
    }

    private static String normalizeSlot(GearSuggestion suggestion)
    {
        String slot = suggestion.getSlot() == null ? "" : suggestion.getSlot();
        String item = suggestion.getItem() == null ? "" : suggestion.getItem().toLowerCase(Locale.ROOT);
        if (slot.equalsIgnoreCase("Required off-hand")) return "Off-hand";
        if (slot.toLowerCase(Locale.ROOT).contains("weapon"))
        {
            // Broad bolts are a task-restricted ammunition requirement, not a
            // second weapon slot. Leave the real weapon slot available so the
            // stat pass can still choose the strongest compatible crossbow/bow.
            return isAmmoLike(item) ? "Ammo" : "Weapon";
        }
        if (slot.equalsIgnoreCase("Required"))
        {
            if (containsAny(item, "helmet", "mask", "earmuff", "nose peg", "spiny helmet")) return "Head";
            if (containsAny(item, "mirror shield", "dragonfire shield", "dragonfire ward", "wyvern shield",
                "mind shield", "elemental shield")) return "Off-hand";
            if (containsAny(item, "witchwood icon", "salve amulet")) return "Neck";
            if (containsAny(item, "slayer gloves")) return "Gloves";
        }
        return slot;
    }

    private static boolean isAmmoLike(String item)
    {
        return containsAny(item, "broad bolts", "bone bolts", "dragon bolts", "diamond bolts", "runite bolts",
            "adamant bolts", "antler bolts", "arrows", "arrow", "bolts");
    }

    private static final class ScoredItem
    {
        private final String name;
        private final double score;
        private final boolean twoHanded;

        private ScoredItem(String name, double score, boolean twoHanded)
        {
            this.name = name;
            this.score = score;
            this.twoHanded = twoHanded;
        }
    }

    List<GearSuggestion> buildGear(AccountSnapshot snapshot, String task, SlayerTaskProfile profile, String combatStyle)
    {
        List<GearSuggestion> gear = new ArrayList<>();

        // Monster-specific Slayer protection/finishing items. These are shown first.
        if (containsAny(task, "basilisk", "cockatrice"))
        {
            add(gear, snapshot, "Required", "Mirror shield", "Protects you from the monster's special stat-draining gaze. Use it instead of a defender.", true, "mirror shield");
        }
        if (isDesertLizardTask(task))
        {
            add(gear, snapshot, "Required", "Ice cooler", "Used to finish desert lizards when they are at very low Hitpoints.", true, "ice cooler");
        }
        if (containsAny(task, "rockslug", "rock slug"))
        {
            add(gear, snapshot, "Required", "Bag of salt", "Salt is used to finish rockslugs at very low Hitpoints.", true, "bag of salt");
        }
        if (containsAny(task, "gargoyle"))
        {
            add(gear, snapshot, "Required", "Rock hammer", "Gargoyles must be finished with a rock hammer near death unless an unlock automates the finishing hit.", true, "rock hammer");
        }
        if (containsAny(task, "zygomite"))
        {
            add(gear, snapshot, "Required", "Fungicide spray", "Zygomites require fungicide to finish them near death.", true, "fungicide spray");
        }
        if (containsAny(task, "harpie bug"))
        {
            add(gear, snapshot, "Required", "Lit bug lantern", "A lit bug lantern is required to damage harpie bug swarms.", true, "lit bug lantern");
        }
        if (containsAny(task, "killerwatt"))
        {
            add(gear, snapshot, "Required", "Insulated boots", "Insulated boots protect you from the killerwatt area's electrical effect.", true, "insulated boots");
        }
        if (containsAny(task, "wall beast"))
        {
            add(gear, snapshot, "Required", "Spiny helmet", "Prevents wall beasts from grabbing and heavily damaging you.", true, "spiny helmet");
        }
        if (containsAny(task, "aberrant spectre"))
        {
            addFirstOwnedOrMissing(gear, snapshot, "Required", new String[]{"slayer helmet", "nose peg"}, "Protects against aberrant spectres' stat-draining effect.", true);
        }
        if (containsAny(task, "dust devil", "smoke devil"))
        {
            addFirstOwnedOrMissing(gear, snapshot, "Required", new String[]{"slayer helmet", "face mask"}, "Protects you from the dust/smoke effect that otherwise causes rapid damage/stat drain.", true);
        }
        if (containsAny(task, "banshee"))
        {
            addFirstOwnedOrMissing(gear, snapshot, "Required", new String[]{"slayer helmet", "earmuffs"}, "Protects against the banshee scream and its stat drain.", true);
        }
        if (containsAny(task, "fever spider"))
        {
            add(gear, snapshot, "Required", "Slayer gloves", "Protect against the fever spiders' disease effect and are the standard Slayer protection item for this task.", true, "slayer gloves");
        }
        if (containsAny(task, "cave horror"))
        {
            add(gear, snapshot, "Required", "Witchwood icon", "Protects against cave horrors' scream. It occupies the neck slot, so do not plan around a normal combat amulet for this task.", true, "witchwood icon");
        }
        if (containsAny(task, "mogre"))
        {
            add(gear, snapshot, "Required", "Fishing explosive", "Used on the ominous fishing spots to lure mogres out so you can kill them.", true, "fishing explosive");
        }
        if (containsAny(task, "molanisk"))
        {
            add(gear, snapshot, "Required", "Slayer bell", "Used near the molanisk to knock it from the wall before it can be attacked.", true, "slayer bell");
        }
        String style = combatStyle.toLowerCase(Locale.ROOT);
        if (containsAny(task, "turoth", "kurask"))
        {
            String[] weapons = style.contains("magic") ? new String[]{"slayer's staff (e)", "slayer's staff"}
                : style.contains("ranged") ? new String[]{"zaryte crossbow", "armadyl crossbow", "dragon crossbow", "rune crossbow", "magic shortbow (i)", "magic shortbow"}
                : new String[]{"leaf-bladed battleaxe", "leaf-bladed sword", "leaf-bladed spear"};
            boolean foundPair = false;
            if (style.contains("ranged"))
            {
                for (String weapon : weapons)
                {
                    if (ownedExact(snapshot, weapon) && canUse(snapshot, weapon) && hasCompatibleAmmo(snapshot, weapon, task))
                    {
                        gear.add(new GearSuggestion("Required weapon", title(weapon), "Task-compatible weapon and ammunition", true, true));
                        foundPair = true;
                        break;
                    }
                }
            }
            if (!foundPair) addFirstOwnedOrMissing(gear, snapshot, "Required weapon", weapons,
                style.contains("magic") ? "Cast Magic Dart; verify runes and spell selection" : "Task-compatible weapon", true);
        }

        boolean dragonTask = task.contains("dragon") && !task.contains("wyvern");
        boolean wyvernTask = task.contains("wyvern");
        if (dragonTask)
        {
            String[] protection = style.contains("ranged")
                ? new String[]{"dragonfire ward", "dragonfire shield", "anti-dragon shield"}
                : style.contains("magic")
                    ? new String[]{"anti-dragon shield", "dragonfire ward", "dragonfire shield", "anti-dragon shield"}
                    : new String[]{"dragonfire shield", "anti-dragon shield"};
            addFirstOwnedOrMissing(gear, snapshot, "Required off-hand", protection,
                "Dragonfire protection", true);
        }
        if (wyvernTask)
        {
            addFirstOwnedOrMissing(gear, snapshot, "Required off-hand", new String[]{"ancient wyvern shield", "dragonfire shield", "mind shield", "elemental shield"}, "Wyvern icy breath requires elemental-style shielding; an anti-dragon shield does NOT provide the needed icy-breath protection.", true);
        }

        // Task-specific damage options always win over generic loadouts.
        if (!hasRequiredWeapon(gear))
        {
            boolean weaponAdded = false;
            if (hasRequiredAmmo(gear))
            {
                if (style.contains("ranged"))
                {
                    weaponAdded = addFirstOwned(gear, snapshot, "Weapon", RANGED_WEAPONS,
                        "Compatible ranged weapon for the required broad bolts");
                }
                else if (style.contains("magic"))
                {
                    weaponAdded = addFirstOwned(gear, snapshot, "Weapon", MAGIC_WEAPONS,
                        "Magic Dart / compatible Slayer weapon");
                }
                else
                {
                    weaponAdded = addFirstOwned(gear, snapshot, "Weapon",
                        new String[]{"leaf-bladed battleaxe", "leaf-bladed sword", "leaf-bladed spear"},
                        "Compatible leaf-bladed melee weapon");
                }
            }
            else if (style.contains("melee") && containsAny(task, "kalphite"))
            {
                weaponAdded = addFirstOwned(gear, snapshot, "Weapon", new String[]{"keris partisan", "keris"},
                    "Task weapon: Keris / stab weakness");
            }
            else if (style.contains("melee") && containsAny(task, "waterfiend", "gargoyle"))
            {
                weaponAdded = addFirstOwned(gear, snapshot, "Weapon",
                    new String[]{"inquisitor's mace", "abyssal bludgeon", "zombie axe", "sarachnis cudgel", "dragon mace"},
                    "Best owned crush option");
            }
            else if (dragonTask)
            {
                if (style.contains("ranged"))
                {
                    weaponAdded = addFirstOwned(gear, snapshot, "Weapon",
                        new String[]{"dragon hunter crossbow", "bow of faerdhinen", "crystal bow", "hunters' sunlight crossbow", "rune crossbow", "magic shortbow (i)", "magic shortbow"},
                        "Best usable owned Ranged option");
                }
                else if (style.contains("magic"))
                {
                    weaponAdded = addFirstOwned(gear, snapshot, "Weapon",
                        new String[]{"dragon hunter wand", "mystic water staff", "water battlestaff", "staff of water", "trident of the swamp", "trident of the seas", "warped sceptre", "iban's staff"},
                        "Best usable owned Magic option");
                }
                else
                {
                    weaponAdded = addFirstOwned(gear, snapshot, "Weapon",
                        new String[]{"dragon hunter lance", "osmumten's fang", "zamorakian hasta", "dragon sword", "leaf-bladed sword"},
                        "Best usable owned stab option");
                }
            }
            else if (task.contains("demon")
                && (style.contains("melee") || style.contains("best")))
            {
                weaponAdded = addFirstOwned(gear, snapshot, "Weapon",
                    new String[]{"emberlight", "arclight", "silverlight"}, "Best owned demonbane option");
            }
            else if (style.contains("magic"))
            {
                weaponAdded = addFirstOwned(gear, snapshot, "Weapon",
                    MAGIC_WEAPONS,
                    "Best owned Magic option");
            }
            else if (style.contains("ranged"))
            {
                weaponAdded = addFirstOwned(gear, snapshot, "Weapon",
                    RANGED_WEAPONS,
                    "Best owned Ranged option");
            }
            if (!weaponAdded)
            {
                if (hasRequiredAmmo(gear))
                {
                    String missing = style.contains("ranged") ? "Ranged weapon for broad bolts"
                        : style.contains("magic") ? "Slayer's staff for Magic Dart" : "Leaf-bladed weapon";
                    gear.add(new GearSuggestion("Weapon", missing,
                        "No task-valid weapon was found for the selected style", false, true));
                }
                else if (style.contains("ranged"))
                {
                    gear.add(new GearSuggestion("Weapon", "Usable Ranged weapon", "No usable owned Ranged weapon was found", false, true));
                }
                else if (style.contains("magic"))
                {
                    gear.add(new GearSuggestion("Weapon", "Usable Magic weapon", "No usable owned Magic weapon was found", false, true));
                }
                else if (!addFirstOwned(gear, snapshot, "Weapon", MELEE_WEAPONS, "Best owned melee option"))
                {
                    gear.add(new GearSuggestion("Weapon", "Usable melee weapon", "No usable owned melee weapon was found", false, true));
                }
            }
        }

        if (!dragonTask && !wyvernTask && !hasRequiredOffhand(gear))
        {
            if (style.contains("melee") || style.contains("required slayer"))
            {
                addFirstOwned(gear, snapshot, "Off-hand",
                    new String[]{"avernic defender", "dragon defender", "rune defender"}, "Best owned melee off-hand");
            }
            else if (style.contains("magic"))
            {
                addFirstOwned(gear, snapshot, "Off-hand",
                    new String[]{"malediction ward", "mage's book", "book of darkness", "book of the dead", "tome of fire"},
                    "Best owned Magic off-hand");
            }
        }

        boolean specialHead = hasRequiredHead(gear);
        if (!specialHead)
        {
            addFirstOwned(gear, snapshot, "Head",
                new String[]{"slayer helmet (i)", "slayer helmet", "black mask (i)", "black mask", "helm of neitiznot", "berserker helm", "dragon med helm", "rune full helm"},
                "Best owned task headgear");
        }

        if (!hasRequiredNeck(gear))
        {
            if (isUndead(task))
            {
                addFirstOwned(gear, snapshot, "Neck",
                    new String[]{"salve amulet(ei)", "salve amulet (ei)", "salve amulet(i)", "salve amulet (i)",
                        "salve amulet(e)", "salve amulet (e)", "salve amulet"},
                    "Undead target bonus");
            }
            else
            {
                addFirstOwned(gear, snapshot, "Neck",
                    new String[]{"amulet of torture", "amulet of fury", "amulet of glory", "amulet of strength", "amulet of accuracy"},
                    "Best owned combat amulet");
            }
        }

        if (style.contains("magic"))
        {
            addFirstOwned(gear, snapshot, "Body", new String[]{"ancestral robe top", "ahrim's robetop", "blue moon chestplate", "mystic robe top", "splitbark body"}, "Best owned Magic body");
            addFirstOwned(gear, snapshot, "Legs", new String[]{"ancestral robe bottom", "ahrim's robeskirt", "blue moon tassets", "mystic robe bottom", "splitbark legs"}, "Best owned Magic legs");
            addFirstOwned(gear, snapshot, "Gloves", new String[]{"tormented bracelet", "barrows gloves", "mystic gloves"}, "Best owned Magic gloves");
            addFirstOwned(gear, snapshot, "Boots", new String[]{"eternal boots", "infinity boots", "mystic boots"}, "Best owned Magic boots");
            addFirstOwned(gear, snapshot, "Cape", new String[]{"imbued god cape", "god cape", "ardougne cloak"}, "Best owned Magic cape");
        }
        else if (style.contains("ranged"))
        {
            addFirstOwned(gear, snapshot, "Body", new String[]{"armadyl chestplate", "karil's leathertop", "zamorak d'hide body", "saradomin d'hide body", "guthix d'hide body", "ancient d'hide body", "armadyl d'hide body", "bandos d'hide body", "black d'hide body", "red d'hide body", "blue d'hide body", "green d'hide body"}, "Best owned Ranged body");
            addFirstOwned(gear, snapshot, "Legs", new String[]{"armadyl chainskirt", "karil's leatherskirt", "zamorak d'hide chaps", "saradomin d'hide chaps", "guthix d'hide chaps", "ancient d'hide chaps", "armadyl d'hide chaps", "bandos d'hide chaps", "black d'hide chaps", "red d'hide chaps", "blue d'hide chaps", "green d'hide chaps"}, "Best owned Ranged legs");
            addFirstOwned(gear, snapshot, "Gloves", new String[]{"zaryte vambraces", "barrows gloves", "black d'hide vambraces", "green d'hide vambraces"}, "Best owned Ranged gloves");
            addFirstOwned(gear, snapshot, "Boots", new String[]{"pegasian boots", "ranger boots", "blessed boots", "snakeskin boots"}, "Best owned Ranged boots");
            addFirstOwned(gear, snapshot, "Cape", new String[]{"ava's assembler", "ava's accumulator", "ava's attractor"}, "Best owned Ranged cape");
        }
        else
        {
            addFirstOwned(gear, snapshot, "Body", new String[]{"torva platebody", "bandos chestplate", "fighter torso", "blood moon chestplate", "dharok's platebody", "torag's platebody", "guthan's platebody", "verac's brassard", "rune platebody", "proselyte hauberk"}, "Best owned melee body");
            addFirstOwned(gear, snapshot, "Legs", new String[]{"torva platelegs", "bandos tassets", "blood moon tassets", "dharok's platelegs", "torag's platelegs", "guthan's chainskirt", "verac's plateskirt", "dragon platelegs", "rune platelegs", "proselyte cuisse"}, "Best owned melee legs");
            addFirstOwned(gear, snapshot, "Gloves", new String[]{"ferocious gloves", "barrows gloves", "dragon gloves", "rune gloves", "combat bracelet"}, "Best owned melee gloves");
            addFirstOwned(gear, snapshot, "Boots", new String[]{"primordial boots", "dragon boots", "climbing boots"}, "Best owned melee boots");
            addFirstOwned(gear, snapshot, "Cape", new String[]{"infernal cape", "fire cape", "ardougne cloak"}, "Best owned melee cape");
        }
        addFirstOwned(gear, snapshot, "Ring", new String[]{"berserker ring (i)", "berserker ring", "brimstone ring", "warrior ring", "explorer's ring"}, "Best owned combat ring");

        if (profile.isPoisonRisk())
        {
            addFirstOwned(gear, snapshot, "Supply", new String[]{"antidote++", "antidote+", "superantipoison", "antipoison"}, "Poison protection");
        }
        if (profile.isPrayerUseful())
        {
            addFirstOwned(gear, snapshot, "Supply", new String[]{"prayer potion", "super restore", "moonlight moth mix"}, "Protection-prayer support");
        }
        addFirstOwned(gear, snapshot, "Food", new String[]{"anglerfish", "manta ray", "shark", "karambwan", "monkfish", "swordfish", "lobster"}, "Best food seen in storage");
        return gear;
    }

    private String suggestedStyle(AccountSnapshot snapshot, SlayerTaskProfile profile)
    {
        if (!SlayerTaskProfile.BEST_OWNED.equals(profile.getPreferredStyle()))
        {
            if (profile.getPreferredStyle().toLowerCase(Locale.ROOT).contains("magic")
                && !hasUsableOwned(snapshot, MAGIC_WEAPONS))
            {
                return hasUsableOwned(snapshot, RANGED_WEAPONS) ? "Ranged" : "Melee";
            }
            return profile.getPreferredStyle();
        }

        int attack = level(snapshot, "attack");
        int strength = level(snapshot, "strength");
        int ranged = level(snapshot, "ranged");
        int magic = level(snapshot, "magic");
        int melee = (attack + strength) / 2;
        if (ranged > melee && ranged >= magic && hasUsableOwned(snapshot, RANGED_WEAPONS))
        {
            return "Ranged";
        }
        if (magic > melee && magic > ranged && hasUsableOwned(snapshot, MAGIC_WEAPONS))
        {
            return "Magic";
        }
        return "Melee";
    }

    private boolean hasUsableOwned(AccountSnapshot snapshot, String[] candidates)
    {
        for (String candidate : candidates)
        {
            if (owned(snapshot, candidate) && canUse(snapshot, candidate))
            {
                return true;
            }
        }
        return false;
    }

    private void add(List<GearSuggestion> list, AccountSnapshot snapshot, String slot, String displayItem,
                     String reason, boolean required, String matcher)
    {
        list.add(new GearSuggestion(slot, displayItem, reason, owned(snapshot, matcher), required));
    }

    private boolean addFirstOwned(List<GearSuggestion> list, AccountSnapshot snapshot, String slot, String[] candidates, String reason)
    {
        for (String candidate : candidates)
        {
            if (owned(snapshot, candidate) && canUse(snapshot, candidate)
                && !(slot.toLowerCase(Locale.ROOT).contains("weapon") && hasRequiredOffhand(list) && knownTwoHanded(candidate)))
            {
                list.add(new GearSuggestion(slot, title(candidate), reason, true, false));
                return true;
            }
        }
        return false;
    }

    private static boolean canUse(AccountSnapshot snapshot, String item)
    {
        String value = item.toLowerCase(Locale.ROOT);
        if (containsAny(value, "(uncharged)", "(empty)", "(broken)", "(u)")) return false;
        int attack = level(snapshot, "attack");
        int defence = level(snapshot, "defence");
        int strength = level(snapshot, "strength");
        int ranged = level(snapshot, "ranged");
        int magic = level(snapshot, "magic");
        int agility = level(snapshot, "agility");
        int hunter = level(snapshot, "hunter");
        int slayer = level(snapshot, "slayer");
        int hitpoints = level(snapshot, "hitpoints");

        if (containsAny(value, "avernic defender")) return attack >= 70 && defence >= 70;
        if (containsAny(value, "inquisitor's mace")) return attack >= 80;
        if (containsAny(value, "osmumten's fang")) return attack >= 82;
        if (containsAny(value, "dragon hunter lance")) return attack >= 78;
        if (containsAny(value, "zamorakian hasta", "abyssal whip", "abyssal bludgeon", "saradomin sword")) return attack >= 70;
        if (containsAny(value, "emberlight")) return attack >= 77;
        if (containsAny(value, "arclight")) return attack >= 75;
        if (containsAny(value, "zombie axe", "sarachnis cudgel", "keris partisan")) return attack >= 65;
        if (containsAny(value, "dragon scimitar", "dragon mace", "dragon sword")) return attack >= 60;
        if (containsAny(value, "leaf-bladed battleaxe")) return attack >= 65 && slayer >= 55;
        if (containsAny(value, "leaf-bladed spear")) return attack >= 55 && slayer >= 55;
        if (containsAny(value, "leaf-bladed sword")) return attack >= 50 && slayer >= 55;
        if (containsAny(value, "dragon defender")) return attack >= 60 && defence >= 60;
        if (containsAny(value, "rune scimitar")) return attack >= 40;
        if (containsAny(value, "rune defender")) return attack >= 40 && defence >= 40;

        if (containsAny(value, "twisted bow")) return ranged >= 85;
        if (containsAny(value, "bow of faerdhinen")) return ranged >= 80 && questFinished(snapshot, "song of the elves");
        if (containsAny(value, "zaryte crossbow", "venator bow")) return ranged >= 80;
        if (containsAny(value, "scorching bow")) return ranged >= 77;
        if (containsAny(value, "toxic blowpipe")) return ranged >= 75;
        if (containsAny(value, "crystal bow")) return ranged >= 70 && agility >= 50 && questFinished(snapshot, "roving elves");
        if (containsAny(value, "webweaver bow")) return ranged >= 70;
        if (containsAny(value, "craw's bow")) return ranged >= 60;
        if (containsAny(value, "eclipse atlatl")) return ranged >= 70;
        if (containsAny(value, "karil's crossbow")) return ranged >= 70;
        if (containsAny(value, "dragon hunter crossbow", "armadyl crossbow")) return ranged >= 70;
        if (containsAny(value, "hunters' sunlight crossbow", "hunter's sunlight crossbow", "sunlight hunter's crossbow")) return ranged >= 66 && hunter >= 50;
        if (containsAny(value, "hunters' crossbow", "hunter's crossbow")) return ranged >= 50;
        if (containsAny(value, "dragon crossbow")) return ranged >= 64;
        if (containsAny(value, "rune crossbow")) return ranged >= 61;
        if (containsAny(value, "magic shortbow")) return ranged >= 50;
        if (containsAny(value, "dorgeshuun crossbow")) return ranged >= 28;
        if (containsAny(value, "amethyst broad bolts")) return ranged >= 61 && slayer >= 65;
        if (containsAny(value, "broad bolts")) return ranged >= 61 && slayer >= 55;
        if (containsAny(value, "broad arrows")) return ranged >= 50 && slayer >= 55;

        if (containsAny(value, "tumeken's shadow")) return magic >= 85;
        if (containsAny(value, "sanguinesti staff")) return magic >= 82;
        if (containsAny(value, "trident of the swamp")) return magic >= 78;
        if (containsAny(value, "trident of the seas")) return magic >= 75;
        if (containsAny(value, "dragon hunter wand")) return magic >= 65;
        if (containsAny(value, "warped sceptre")) return magic >= 62;
        if (containsAny(value, "ancient sceptre")) return magic >= 70 && attack >= 50;
        if (containsAny(value, "ancient staff", "iban's staff")) return magic >= 50 && attack >= 50;
        if (containsAny(value, "slayer's staff")) return magic >= 50 && slayer >= 55;
        if (containsAny(value, "mystic water staff", "mystic fire staff")) return magic >= 40 && attack >= 40;
        if (containsAny(value, "water battlestaff")) return magic >= 30 && attack >= 30;
        if (containsAny(value, "staff of water")) return true;
        if (containsAny(value, "malediction ward")) return magic >= 60 && defence >= 60;
        if (containsAny(value, "mage's book")) return magic >= 60;

        if (value.startsWith("torva ")) return defence >= 80;
        if (containsAny(value, "crystal helm", "crystal body", "crystal legs")) return defence >= 70 && ranged >= 70;
        if (containsAny(value, "masori mask (f)", "masori body (f)", "masori chaps (f)")) return defence >= 80 && ranged >= 80;
        if (containsAny(value, "masori mask", "masori body", "masori chaps")) return defence >= 30 && ranged >= 80;
        if (containsAny(value, "dragonfire shield")) return defence >= 75;
        if (containsAny(value, "dragonfire ward")) return defence >= 70 && ranged >= 75;
        if (containsAny(value, "ancient wyvern shield")) return defence >= 70 && magic >= 75;
        if (containsAny(value, "helm of neitiznot")) return defence >= 55 && questFinished(snapshot, "fremennik isles");
        if (containsAny(value, "berserker helm")) return defence >= 45;
        if (containsAny(value, "dragon med helm")) return defence >= 60;
        if (containsAny(value, "bandos chestplate", "bandos tassets")) return defence >= 65;
        if (containsAny(value, "blood moon")) return defence >= 50 && strength >= 75;
        if (containsAny(value, "fighter torso", "rune platebody", "rune platelegs")) return defence >= 40;
        if (containsAny(value, "proselyte hauberk", "proselyte cuisse")) return defence >= 30;
        if (containsAny(value, "ahrim's")) return defence >= 70 && magic >= 70;
        if (containsAny(value, "karil's")) return defence >= 70 && ranged >= 70;
        if (containsAny(value, "dharok's", "torag's", "guthan's", "verac's")) return defence >= 70;
        if (containsAny(value, "ancestral robe")) return magic >= 75 && defence >= 65;
        if (containsAny(value, "blue moon")) return magic >= 70 && defence >= 50;
        if (containsAny(value, "occult necklace")) return magic >= 70;
        if (containsAny(value, "eternal boots")) return magic >= 75 && defence >= 60;
        if (containsAny(value, "pegasian boots")) return ranged >= 75 && defence >= 70;
        if (containsAny(value, "armadyl chestplate", "armadyl chainskirt")) return defence >= 70 && ranged >= 70;
        if (containsAny(value, "zaryte vambraces")) return ranged >= 80;
        if (containsAny(value, "tormented bracelet")) return hitpoints >= 75;
        if (containsAny(value, "ferocious gloves")) return attack >= 80 && defence >= 80;
        if (containsAny(value, "barrows gloves")) return questFinished(snapshot, "recipe for disaster");
        if (containsAny(value, "black d'hide")) return defence >= 40 && ranged >= 70;
        if (containsAny(value, "red d'hide")) return defence >= 40 && ranged >= 60;
        if (containsAny(value, "blue d'hide")) return defence >= 40 && ranged >= 50;
        if (containsAny(value, "green d'hide")) return defence >= 40 && ranged >= 40;
        if (containsAny(value, "dragon boots")) return defence >= 60;
        if (containsAny(value, "primordial boots")) return attack >= 75 && defence >= 75;
        if (containsAny(value, "ava's assembler")) return ranged >= 70 && questFinished(snapshot, "dragon slayer ii");
        if (containsAny(value, "ava's accumulator")) return ranged >= 50 && questFinished(snapshot, "animal magnetism");
        if (containsAny(value, "ava's attractor")) return ranged >= 30 && questFinished(snapshot, "animal magnetism");
        return true;
    }

    private static boolean questFinished(AccountSnapshot snapshot, String questName)
    {
        if (snapshot == null || snapshot.quests == null || snapshot.quests.finished == null) return false;
        String needle = questName.toLowerCase(Locale.ROOT);
        for (String quest : snapshot.quests.finished)
        {
            if (quest != null && quest.toLowerCase(Locale.ROOT).contains(needle)) return true;
        }
        return false;
    }

    private void addFirstOwnedOrMissing(List<GearSuggestion> list, AccountSnapshot snapshot, String slot, String[] candidates,
                                        String reason, boolean required)
    {
        for (String candidate : candidates)
        {
            if (owned(snapshot, candidate) && canUse(snapshot, candidate)
                && !(slot.toLowerCase(Locale.ROOT).contains("weapon") && hasRequiredOffhand(list) && knownTwoHanded(candidate)))
            {
                list.add(new GearSuggestion(slot, title(candidate), reason, true, required));
                return;
            }
        }
        list.add(new GearSuggestion(slot, title(candidates[candidates.length - 1]), reason, false, required));
    }

    private boolean owned(AccountSnapshot snapshot, String matcher)
    {
        if (isSteelKeyRingMatcher(matcher))
        {
            return hasSteelKeyRing(snapshot);
        }
        for (ItemStackSnapshot item : allItems(snapshot))
        {
            if (item == null || item.quantity <= 0 || item.name == null) continue;
            String actual = item.name.toLowerCase(Locale.ROOT).trim();
            String wanted = matcher.toLowerCase(Locale.ROOT).trim();
            if (actual.equals(wanted) || actual.replaceAll("\\s*\\([1-4]\\)$", "").equals(wanted)) return true;
        }
        return false;
    }

    boolean hasAccessItem(AccountSnapshot snapshot, String item)
    {
        return owned(snapshot, accessItemMatcher(snapshot, item));
    }

    String accessItemMatcher(AccountSnapshot snapshot, String item)
    {
        if (item != null && item.equalsIgnoreCase("Dusty key") && hasSteelKeyRing(snapshot))
        {
            // Contents are not represented in this snapshot. Highlight the ring but
            // keep a visible reminder to verify that the Dusty key is stored.
            return "steel key ring";
        }
        return item == null ? "" : item;
    }

    private static boolean isSteelKeyRingMatcher(String matcher)
    {
        return matcher != null && matcher.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim()
            .equals("steel key ring");
    }

    /**
     * A Steel key ring is a single item, not a collection of separate key
     * entries. Prefer its stable id, then fall back to the resolved name so
     * cached snapshots from older RuneLite sessions still work.
     */
    private static boolean hasSteelKeyRing(AccountSnapshot snapshot)
    {
        for (ItemStackSnapshot item : allItems(snapshot))
        {
            if (item == null || item.quantity <= 0)
            {
                continue;
            }
            if (item.id == STEEL_KEY_RING_ITEM_ID)
            {
                return true;
            }
            if (item.name != null && item.name.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim()
                .contains("steel key ring"))
            {
                return true;
            }
        }
        return false;
    }

    private static boolean isDesertLizardTask(String task)
    {
        return "lizards".equals(task) || task.contains("desert lizard");
    }

    private static boolean containsAny(String value, String... needles)
    {
        for (String needle : needles)
        {
            if (value.contains(needle)) return true;
        }
        return false;
    }

    private static boolean hasRequiredOffhand(List<GearSuggestion> list)
    {
        for (GearSuggestion g : list)
        {
            if (g.isRequired() && (g.getSlot().equalsIgnoreCase("Off-hand") || g.getItem().toLowerCase(Locale.ROOT).contains("shield"))) return true;
        }
        return false;
    }

    private static boolean hasRequiredWeapon(List<GearSuggestion> list)
    {
        for (GearSuggestion g : list)
        {
            if (g.isRequired() && g.getSlot().toLowerCase(Locale.ROOT).contains("weapon")
                && !isAmmoLike(g.getItem().toLowerCase(Locale.ROOT))) return true;
        }
        return false;
    }

    private static boolean hasRequiredAmmo(List<GearSuggestion> list)
    {
        for (GearSuggestion g : list)
        {
            if (g != null && g.isRequired() && isAmmoLike(g.getItem().toLowerCase(Locale.ROOT)))
            {
                return true;
            }
        }
        return false;
    }

    private static boolean hasRequiredNeck(List<GearSuggestion> list)
    {
        for (GearSuggestion g : list)
        {
            if (g.isRequired() && (g.getSlot().equalsIgnoreCase("Neck")
                || g.getItem().toLowerCase(Locale.ROOT).contains("witchwood icon"))) return true;
        }
        return false;
    }

    private static boolean hasRequiredHead(List<GearSuggestion> list)
    {
        for (GearSuggestion g : list)
        {
            if (g.isRequired() && (g.getSlot().equalsIgnoreCase("Required") || g.getSlot().equalsIgnoreCase("Head"))
                && containsAny(g.getItem().toLowerCase(Locale.ROOT), "helmet", "peg", "mask", "earmuff")) return true;
        }
        return false;
    }

    private static boolean isUndead(String task)
    {
        return containsAny(task, "ankou", "skeleton", "zombie", "ghost", "shade", "spectre", "vampyre");
    }

    private static int level(AccountSnapshot snapshot, String key)
    {
        AccountSnapshot.SkillSnapshot s = snapshot.skills.get(key);
        return s == null ? 0 : s.level;
    }

    private static int parseInt(String value)
    {
        if (value == null) return 0;
        try { return Integer.parseInt(value.trim()); }
        catch (NumberFormatException ex) { return 0; }
    }

    private static String clean(String value)
    {
        return value == null ? null : value.trim();
    }

    private static String slug(String value)
    {
        if (value == null) return "unknown";
        String slug = value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        slug = slug.replaceAll("^_+|_+$", "");
        return slug.isEmpty() ? "unknown" : slug;
    }

    private static String title(String value)
    {
        String[] parts = value.split(" ");
        StringBuilder b = new StringBuilder();
        for (String part : parts)
        {
            if (part.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return b.toString();
    }
}

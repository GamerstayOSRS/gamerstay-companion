package com.ironassistant.questitems;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import com.ironassistant.questitems.QuestItemCatalog.Entry;
import com.ironassistant.questitems.QuestItemCatalog.Requirement;
import java.util.*;
import javax.inject.Inject;
import net.runelite.api.ItemComposition;
import net.runelite.api.Quest;
import net.runelite.client.game.ItemManager;

/** Cross-quest budgets from bundled data and observed account state. Call on the client thread. */
public class QuestItemService
{
    private static final String SOURCE = "Bundled quest catalogue (Quest Helper 4.17.1)";
    private final QuestItemCatalog catalog;
    private final ItemManager itemManager;

    @Inject
    public QuestItemService(QuestItemCatalog catalog, ItemManager itemManager)
    { this.catalog = catalog; this.itemManager = itemManager; }

    public QuestItemPlan analyze(AccountSnapshot snapshot) { return analyze(snapshot, false); }

    public QuestItemPlan analyze(AccountSnapshot snapshot, boolean includeGroup)
    {
        if (snapshot == null || snapshot.quests == null)
            return QuestItemPlan.empty("Refresh your account to read quest progress.");
        try { return build(snapshot, includeGroup, catalog.entries()); }
        catch (RuntimeException ex)
        {
            // Never leave stale green/red markers active after a catalogue failure.
            return QuestItemPlan.empty("Quest item data could not be read. Refresh or reinstall this release; cleanup markers are unavailable.");
        }
    }

    QuestItemPlan build(AccountSnapshot snapshot, boolean includeGroup, List<Entry> entries)
    {
        OwnedIndex owned = owned(snapshot, includeGroup);
        Set<String> finished = questNames(snapshot.quests.finished);
        Set<String> started = questNames(snapshot.quests.inProgress);
        Set<String> unstarted = questNames(snapshot.quests.notStarted);
        Set<String> known = new HashSet<>(finished); known.addAll(started); known.addAll(unstarted);
        Set<String> covered = new HashSet<>();
        Set<String> unknownNames = new LinkedHashSet<>();
        Map<Entry, String> names = new LinkedHashMap<>();
        Map<String, Integer> order = new HashMap<>();
        List<String> next = new ArrayList<>();
        int unknown = 0;
        for (Entry entry : entries)
        {
            String name;
            try { name = Quest.valueOf(entry.id).getName(); }
            catch (IllegalArgumentException ex) { unknown++; unknownNames.add(entry.id.replace('_', ' ')); continue; }
            String key = normalizeQuest(name);
            names.put(entry, name); covered.add(key); order.put(key, entry.order);
            if (!known.contains(key)) { unknown++; unknownNames.add(name); }
            else if (!finished.contains(key) && next.size() < 5) next.add(name);
        }
        // The parent RFD state is covered by its ten public subquest states.
        covered.add(normalizeQuest(Quest.RECIPE_FOR_DISASTER.getName()));
        Set<String> unfinished = new HashSet<>(started); unfinished.addAll(unstarted); unfinished.removeAll(finished);
        for (String key : unfinished) if (!covered.contains(key)) { unknown++; unknownNames.add(key); }
        Set<String> near = new HashSet<>(started);
        for (String name : next) near.add(normalizeQuest(name));

        Map<String, Aggregate> budgets = new LinkedHashMap<>();
        Map<String, Aggregate> protectedItems = new LinkedHashMap<>();
        Set<Integer> futureIds = new HashSet<>();
        List<QuestItemAdvice> checks = new ArrayList<>();
        for (Map.Entry<Entry, String> mapped : names.entrySet())
        {
            Entry entry = mapped.getKey(); String quest = mapped.getValue(); String key = normalizeQuest(quest);
            if (finished.contains(key)) continue;
            boolean observed = known.contains(key);
            List<Requirement> all = new ArrayList<>(entry.required); all.addAll(entry.recommended);
            for (Requirement requirement : all)
            {
                futureIds.addAll(requirement.ids);
                if (requirement.ids.isEmpty()) continue;
                Aggregate keep = protectedItems.computeIfAbsent(requirement.ids.toString(), ignored -> new Aggregate(requirement));
                keep.quests.add(quest);
            }
            if (!observed) continue; // Unknown progress protects items but never invents shopping quantities.
            for (Requirement requirement : entry.required)
            {
                if (requirement.check)
                {
                    checks.add(new QuestItemAdvice(QuestItemAdviceType.CHECK, requirement.name, owned.count(requirement.ids), 0,
                        owned.highlightIds(requirement.ids), Collections.singletonList(quest),
                        requirement.note.isEmpty() ? "Check this requirement in your walkthrough; no fixed item count is assumed." : requirement.note,
                        SOURCE, requirement.wiki));
                    continue;
                }
                Aggregate budget = budgets.computeIfAbsent(requirement.ids.toString(), ignored -> new Aggregate(requirement));
                budget.quests.add(quest);
                if (near.contains(key)) budget.nearQuests.add(quest);
                budget.add(requirement, near.contains(key));
            }
        }
        List<QuestItemAdvice> keep = new ArrayList<>(), soon = new ArrayList<>(), later = new ArrayList<>();
        for (Aggregate item : protectedItems.values())
        {
            int have = owned.count(item.ids);
            if (have > 0) keep.add(advice(QuestItemAdviceType.KEEP, item, owned, have, 0,
                "Listed for unfinished or unobserved quests; may be an alternative or recommended item. Review requirements before gathering extras."));
        }
        for (Aggregate item : budgets.values())
        {
            int have = owned.count(item.ids);
            int target = add(item.consumed, item.reusable);
            int nearTarget = add(item.nearConsumed, item.nearReusable);
            if (have < nearTarget) soon.add(advice(QuestItemAdviceType.GRAB_SOON, item, owned, have, nearTarget,
                "Whole-quest budget for in-progress quests and the next five guide entries. Items already handed in are not subtracted."));
            else if (have < target) later.add(advice(QuestItemAdviceType.MISSING_LATER, item, owned, have, target,
                "Whole-quest budget across unfinished quests. Consumables add together; reusable tools are reserved once. Alternative item pools may overlap."));
        }
        Comparator<QuestItemAdvice> byOrder = Comparator.comparingInt((QuestItemAdvice item) ->
            item.getQuests().stream().mapToInt(q -> order.getOrDefault(normalizeQuest(q), Integer.MAX_VALUE)).min().orElse(Integer.MAX_VALUE))
            .thenComparing(QuestItemAdvice::getItemName, String.CASE_INSENSITIVE_ORDER);
        keep.sort(byOrder); soon.sort(byOrder); later.sort(byOrder); checks.sort(byOrder);
        List<QuestItemAdvice> noUse = new ArrayList<>(), review = new ArrayList<>();
        cleanup(owned, finished, futureIds, noUse, review);
        if (unknown > 0)
        {
            for (QuestItemAdvice item : noUse) review.add(new QuestItemAdvice(QuestItemAdviceType.REVIEW_REMOVE,
                item.getItemName(), item.getOwned(), 0, item.getItemIds(), item.getQuests(),
                "Completed-quest cleanup note, but future-use coverage is incomplete. Check with the Wise Old Man before removing.", item.getSource(), item.getWikiUrl()));
            noUse.clear();
            checks.add(new QuestItemAdvice(QuestItemAdviceType.CHECK, "Quest coverage", 0, 0, Collections.emptyList(),
                new ArrayList<>(unknownNames), "These quests have unknown progress or no bundled item entry. Red cleanup markers are withheld; review notes remain available.", SOURCE, null));
        }
        String status = entries.size() + " quest/stage entries • "
            + (includeGroup ? "shared stock included. " : "personal stock. ")
            + (snapshot.bank == null ? "Open your bank to count its items. " : "Uses last observed bank. ")
            + (includeGroup ? (snapshot.groupStorage == null ? "Open Group Storage to count shared items. " : "Teammates may have used shared items. ") : "")
            + (unknown == 0 ? "Whole-quest budgets; check alternatives below." : "Cleanup withheld: " + unknown + " quests need coverage. Review notes below.");
        return new QuestItemPlan(true, status, next, keep, soon, later, stockpile(owned, unfinished), noUse, review, checks, budgets.size());
    }

    private static QuestItemAdvice advice(QuestItemAdviceType type, Aggregate item, OwnedIndex owned, int have, int target, String reason)
    {
        return new QuestItemAdvice(type, item.name, have, target, owned.highlightIds(item.ids),
            new ArrayList<>(type == QuestItemAdviceType.GRAB_SOON ? item.nearQuests : item.quests), reason, SOURCE, item.wiki);
    }

    private void cleanup(OwnedIndex owned, Set<String> finished, Set<Integer> futureIds,
                         List<QuestItemAdvice> noUse, List<QuestItemAdvice> review)
    {
        for (NoKnownUseRule rule : NoKnownUseRule.rules())
        {
            if (!finished.contains(normalizeQuest(rule.completedQuest))) continue;
            if (rule.itemId <= 0)
            {
                // Legacy name-only rules can be reviewed but can never create red item markers.
                int have = 0;
                for (String name : rule.matchNames) have = Math.max(have, owned.countByName(name));
                if (have > 0) review.add(new QuestItemAdvice(QuestItemAdviceType.REVIEW_REMOVE, rule.displayName, have, 0,
                    Collections.emptyList(), Collections.singletonList(rule.completedQuest),
                    "Name-only match: verify the exact item and any other uses with the Wise Old Man before removing it.",
                    "Legacy cleanup note", rule.wikiUrl));
                continue;
            }
            if (futureIds.contains(rule.itemId)) continue;
            int have = owned.count(Collections.singletonList(rule.itemId));
            if (have == 0) continue;
            noUse.add(new QuestItemAdvice(QuestItemAdviceType.NO_KNOWN_USE, rule.displayName, have, 0,
                owned.highlightIds(Collections.singletonList(rule.itemId)), Collections.singletonList(rule.completedQuest),
                rule.reason, "Curated cleanup rule + bundled future-use check", rule.wikiUrl));
        }
        noUse.sort(Comparator.comparing(QuestItemAdvice::getItemName, String.CASE_INSENSITIVE_ORDER));
        review.sort(Comparator.comparing(QuestItemAdvice::getItemName, String.CASE_INSENSITIVE_ORDER));
    }

    private List<QuestItemAdvice> stockpile(OwnedIndex owned, Set<String> unfinished)
    {
        List<QuestItemAdvice> result = new ArrayList<>();
        for (StockpileRule rule : StockpileRule.rules())
        {
            List<String> quests = new ArrayList<>();
            for (String quest : rule.quests) if (unfinished.contains(normalizeQuest(quest))) quests.add(quest);
            int have = owned.countByName(rule.itemName);
            if (!quests.isEmpty() && have < rule.target) result.add(new QuestItemAdvice(QuestItemAdviceType.STOCKPILE,
                rule.itemName, have, rule.target, Collections.emptyList(), quests, rule.reason, "Ironman guide stockpile note", null));
        }
        return result;
    }

    private OwnedIndex owned(AccountSnapshot snapshot, boolean includeGroup)
    {
        OwnedIndex index = new OwnedIndex();
        addItems(index, snapshot.inventory); addItems(index, snapshot.equipment);
        addContainer(index, snapshot.bank);
        if (includeGroup) addContainer(index, snapshot.groupStorage);
        return index;
    }

    private void addContainer(OwnedIndex index, ContainerSnapshot container)
    { if (container != null) addItems(index, container.items); }

    private void addItems(OwnedIndex index, List<ItemStackSnapshot> items)
    {
        if (items == null) return;
        for (ItemStackSnapshot item : items)
        {
            if (item == null || item.id <= 0 || item.quantity <= 0) continue;
            ItemComposition composition = itemManager.getItemComposition(item.id);
            if (composition != null && composition.getPlaceholderTemplateId() != -1) continue;
            int id = itemManager.canonicalize(item.id);
            if (id <= 0) id = item.id;
            index.byId.merge(id, item.quantity, QuestItemService::add);
            index.observedIds.computeIfAbsent(id, ignored -> new HashSet<>()).add(item.id);
            if (item.name != null) index.byName.merge(normalizeItem(item.name), item.quantity, QuestItemService::add);
        }
    }

    private static Set<String> questNames(List<String> names)
    {
        Set<String> result = new HashSet<>();
        if (names != null) for (String name : names) result.add(normalizeQuest(name));
        return result;
    }
    private static String normalizeQuest(String value)
    {
        String key = value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
        return key.startsWith("the ") ? key.substring(4) : key;
    }
    private static String normalizeItem(String value)
    { return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim(); }
    private static int add(int left, int right) { return (int) Math.min(Integer.MAX_VALUE, (long) left + right); }

    private static final class Aggregate
    {
        final String name, wiki;
        final List<Integer> ids;
        final Set<String> quests = new LinkedHashSet<>(), nearQuests = new LinkedHashSet<>();
        int consumed, reusable, nearConsumed, nearReusable;
        Aggregate(Requirement requirement) { name = requirement.name; wiki = requirement.wiki; ids = requirement.ids; }
        void add(Requirement requirement, boolean near)
        {
            if (requirement.consumed)
            {
                consumed = QuestItemService.add(consumed, requirement.quantity);
                if (near) nearConsumed = QuestItemService.add(nearConsumed, requirement.quantity);
            }
            else
            {
                reusable = Math.max(reusable, requirement.quantity);
                if (near) nearReusable = Math.max(nearReusable, requirement.quantity);
            }
        }
    }

    private static final class OwnedIndex
    {
        final Map<Integer, Integer> byId = new HashMap<>();
        final Map<String, Integer> byName = new HashMap<>();
        final Map<Integer, Set<Integer>> observedIds = new HashMap<>();
        int count(Collection<Integer> ids)
        {
            int total = 0;
            for (int id : new HashSet<>(ids)) total = add(total, byId.getOrDefault(id, 0));
            return total;
        }
        int countByName(String name) { return byName.getOrDefault(normalizeItem(name), 0); }
        List<Integer> highlightIds(List<Integer> ids)
        {
            Set<Integer> result = new LinkedHashSet<>(ids);
            for (int id : ids) result.addAll(observedIds.getOrDefault(id, Collections.emptySet()));
            return new ArrayList<>(result);
        }
    }
    private static final class NoKnownUseRule
    {
        final String displayName;
        final int itemId;
        final String completedQuest;
        final String reason;
        final String wikiUrl;
        final List<String> matchNames;

        NoKnownUseRule(String displayName, int itemId, String completedQuest, String reason,
                       String wikiUrl, String... aliases)
        {
            this.displayName = displayName;
            this.itemId = itemId;
            this.completedQuest = completedQuest;
            this.reason = reason;
            this.wikiUrl = wikiUrl;
            List<String> names = new ArrayList<>();
            names.add(displayName);
            if (aliases != null) Collections.addAll(names, aliases);
            this.matchNames = Collections.unmodifiableList(names);
        }

        static List<NoKnownUseRule> rules()
        {
            final String cleanup = "https://oldschool.runescape.wiki/w/Wise_Old_Man/Recycling_Centre";
            final String reason = "Audited quest leftover: the OSRS Wiki Wise Old Man Recycling Centre lists this as removable after the quest, and the bundled catalogue lists no future requirement for it.";
            List<NoKnownUseRule> r = new ArrayList<>();

            // Rune Mysteries
            r.add(new NoKnownUseRule("Research package", 290, "Rune Mysteries", reason, cleanup));
            r.add(new NoKnownUseRule("Research notes", 291, "Rune Mysteries", reason, cleanup, "Notes"));

            // Pirate's Treasure / early quest documents
            r.add(new NoKnownUseRule("Pirate message", 0, "Pirate's Treasure", reason, cleanup));

            // The Grand Tree. Exact IDs avoid colliding with other keys/books/orders.
            r.add(new NoKnownUseRule("Hazelmere's scroll", 786, "The Grand Tree", reason, cleanup));
            r.add(new NoKnownUseRule("Glough's key", 788, "The Grand Tree", reason, cleanup));
            r.add(new NoKnownUseRule("Glough's journal", 785, "The Grand Tree", reason, cleanup));
            r.add(new NoKnownUseRule("Translation book", 784, "The Eyes of Glouphrie", reason, cleanup));
            r.add(new NoKnownUseRule("Lumber order", 0, "The Grand Tree", reason, cleanup));

            // Hazeel Cult
            r.add(new NoKnownUseRule("Hazeel scroll", 0, "Hazeel Cult", reason, cleanup));

            // Heroes' Quest
            r.add(new NoKnownUseRule("Id papers", 0, "Heroes' Quest", reason, cleanup, "ID papers"));

            // Tai Bwo Wannai Trio
            r.add(new NoKnownUseRule("Crafting manual", 0, "Tai Bwo Wannai Trio", reason, cleanup));

            // The Golem. Numeric IDs are used where the in-game name is generic.
            r.add(new NoKnownUseRule("Letter (The Golem)", 4615, "The Golem", reason, cleanup, "Letter"));
            r.add(new NoKnownUseRule("Varmen's notes", 4616, "The Golem", reason, cleanup));
            r.add(new NoKnownUseRule("Display cabinet key", 4617, "The Golem", reason, cleanup));
            r.add(new NoKnownUseRule("Statuette (The Golem)", 4618, "The Golem", reason, cleanup, "Statuette"));
            r.add(new NoKnownUseRule("Golem program", 4624, "The Golem", reason, cleanup));

            // The Dig Site / early quest documents. Invitation letter has an exact ID because
            // letter-style display names are easy to collide with unrelated quests.
            r.add(new NoKnownUseRule("Invitation letter", 696, "The Dig Site", reason, cleanup));

            // Biohazard
            r.add(new NoKnownUseRule("Medical gown", 430, "Biohazard", reason, cleanup));

            // Holy Grail / Eagles' Peak / Legends' Quest quest-only leftovers.
            r.add(new NoKnownUseRule("Magic gold feather", 18, "Holy Grail", reason, cleanup));
            r.add(new NoKnownUseRule("Metal feather", 10174, "Eagles' Peak", reason, cleanup));
            r.add(new NoKnownUseRule("Sketch", 720, "Legends' Quest",
                "Audited quest leftover: this Legends' Quest sketch is no longer required after the quest, and the bundled catalogue lists no future requirement for it.", cleanup));

            // In Aid of the Myreque
            r.add(new NoKnownUseRule("Dusty scroll", 7629, "In Aid of the Myreque", reason, cleanup));

            // Creature of Fenkenstrain / Shadow of the Storm quest-only moulds.
            r.add(new NoKnownUseRule("Conductor mould", 4200, "Creature of Fenkenstrain", reason, cleanup));
            r.add(new NoKnownUseRule("Demonic sigil mould", 6747, "Shadow of the Storm", reason, cleanup));

            // The Tourist Trap. Keep functional/cosmetic desert clothing out of the automatic list;
            // these entries are the quest-only paperwork/tools called out by the Wiki cleanup data.
            r.add(new NoKnownUseRule("Technical plans", 0, "The Tourist Trap", reason, cleanup));
            r.add(new NoKnownUseRule("Prototype dart", 0, "The Tourist Trap", reason, cleanup));
            r.add(new NoKnownUseRule("Prototype dart tip", 0, "The Tourist Trap", reason, cleanup));

            // Shilo Village quest-only documents/remains. These legacy name matches are review-only;
            // The bundled future-use data is still checked before any entry is shown.
            r.add(new NoKnownUseRule("Locating crystal", 0, "Shilo Village", reason, cleanup));
            r.add(new NoKnownUseRule("Bervirius notes", 0, "Shilo Village", reason, cleanup));
            r.add(new NoKnownUseRule("Tattered scroll", 0, "Shilo Village", reason, cleanup));
            r.add(new NoKnownUseRule("Crumpled scroll", 0, "Shilo Village", reason, cleanup));
            r.add(new NoKnownUseRule("Stone-plaque", 0, "Shilo Village", reason, cleanup));
            r.add(new NoKnownUseRule("Rashiliyia corpse", 0, "Shilo Village", reason, cleanup));
            r.add(new NoKnownUseRule("Zadimus corpse", 0, "Shilo Village", reason, cleanup));

            // The Giant Dwarf
            r.add(new NoKnownUseRule("Meeting notes", 5066, "The Giant Dwarf", reason, cleanup));

            // Ratcatchers
            r.add(new NoKnownUseRule("Music scroll", 6769, "Ratcatchers", reason, cleanup));

            // Ghosts Ahoy quest-only leftovers. Bone key 4272 is the Ghosts Ahoy key, not the
            // distinct Shilo Village bone key.
            r.add(new NoKnownUseRule("Bone key (Ghosts Ahoy)", 4272, "Ghosts Ahoy", reason, cleanup, "Bone key"));
            r.add(new NoKnownUseRule("Treasure map", 4277, "Ghosts Ahoy", reason, cleanup));

            // Monkey Madness I seal is no longer required once that quest is finished.
            r.add(new NoKnownUseRule("Gnome royal seal", 4004, "Monkey Madness I",
                "Audited quest leftover: the royal seal is no longer required after Monkey Madness I, and the bundled catalogue lists no future requirement for it.", cleanup));

            // Elf-chain item that is retained through later quest steps. Only call it junk once
            // Mourning's End Part I is complete, rather than immediately after Regicide.
            r.add(new NoKnownUseRule("Big book of bangs", 3230, "Mourning's End Part I",
                "Audited quest-chain leftover: its relevant elf-quest use is finished by this point, and the bundled catalogue lists no future requirement for it.", cleanup));

            // Rag and Bone Man II consumes the reason to bank this skull from the earlier route.
            r.add(new NoKnownUseRule("Cave goblin skull", 17546, "Rag and Bone Man II",
                "Audited quest-only leftover: Rag and Bone Man II is complete and the bundled catalogue lists no future requirement for this skull.", cleanup));

            // Darkness of Hallowvale. The generic Message items use exact IDs so
            // another quest's letter/message can never be swept in by name alone.
            r.add(new NoKnownUseRule("Message (Vertida)", 9633, "Darkness of Hallowvale", reason, cleanup, "Message"));
            r.add(new NoKnownUseRule("Castle sketch 1", 9646, "Darkness of Hallowvale", reason, cleanup));
            r.add(new NoKnownUseRule("Castle sketch 2", 9647, "Darkness of Hallowvale", reason, cleanup));
            r.add(new NoKnownUseRule("Castle sketch 3", 9648, "Darkness of Hallowvale", reason, cleanup));
            r.add(new NoKnownUseRule("Message (fireplace)", 9649, "Darkness of Hallowvale", reason, cleanup, "Message"));
            r.add(new NoKnownUseRule("Sealed message", 9653, "Darkness of Hallowvale", reason, cleanup));

            // Fairy Tale II
            r.add(new NoKnownUseRule("Nuff's certificate", 0, "Fairytale II - Cure a Queen", reason, cleanup));

            // The Great Brain Robbery leftovers listed by the Wiki cleanup page.
            r.add(new NoKnownUseRule("Crate part", 0, "The Great Brain Robbery", reason, cleanup));
            r.add(new NoKnownUseRule("Shipping order", 0, "The Great Brain Robbery", reason, cleanup));
            r.add(new NoKnownUseRule("Wolf whistle", 0, "The Great Brain Robbery", reason, cleanup));
            r.add(new NoKnownUseRule("Brain tongs", 0, "The Great Brain Robbery", reason, cleanup));
            r.add(new NoKnownUseRule("Cranial clamp", 0, "The Great Brain Robbery", reason, cleanup));
            r.add(new NoKnownUseRule("Skull staple", 0, "The Great Brain Robbery", reason, cleanup));

            return r;
        }
    }

    private static final class StockpileRule
    {
        final String itemName;
        final int target;
        final String reason;
        final List<String> quests;

        StockpileRule(String itemName, int target, String reason, String... quests)
        {
            this.itemName = itemName;
            this.target = target;
            this.reason = reason;
            this.quests = java.util.Arrays.asList(quests);
        }

        static List<StockpileRule> rules()
        {
            List<StockpileRule> r = new ArrayList<>();
            r.add(new StockpileRule("Pie dish", 4, "The Ironman guide deliberately banks extras early to avoid later backtracking.",
                "The Knight's Sword", "The Giant Dwarf", "Prying Times", "Mourning's End Part II"));
            r.add(new StockpileRule("Bucket of milk", 7, "The Culinaromancer's Chest is an efficient place to stock several future quest supplies.",
                "Ghosts Ahoy", "A Tail of Two Cats", "Ratcatchers", "Mourning's End Part II"));
            r.add(new StockpileRule("Pot of flour", 7, "The Ironman guide recommends buying enough for multiple later pies and quest recipes.",
                "Prince Ali Rescue", "The Knight's Sword", "The Giant Dwarf", "Prying Times", "Mourning's End Part II"));
            r.add(new StockpileRule("Egg", 3, "Useful to bank together for later Recipe for Disaster steps and the MEP2 item list.",
                "Mourning's End Part II"));
            r.add(new StockpileRule("Cake tin", 3, "Bank several together when the guide brings you past the Culinaromancer's Chest.",
                "Troll Romance", "Mourning's End Part II"));
            r.add(new StockpileRule("Redberry pie", 3, "The guide recommends making several in one batch rather than repeating the trip later.",
                "The Knight's Sword", "The Giant Dwarf", "Prying Times"));
            r.add(new StockpileRule("Empty sack", 10, "Buy sacks together while at Sarah so Enlightened Journey and MEP2 prep is already handled.",
                "Enlightened Journey", "Mourning's End Part II"));
            r.add(new StockpileRule("Ball of wool", 11, "The Ironman route recommends buying a batch in Ardougne for several future quests.",
                "Enlightened Journey", "Prince Ali Rescue", "Monkey Madness I", "Regicide", "Mourning's End Part II"));
            r.add(new StockpileRule("Papyrus", 12, "Buy the batch once while the route has you nearby; several later quests consume it.",
                "The Golem", "Enlightened Journey", "Legends' Quest", "While Guthix Sleeps"));
            r.add(new StockpileRule("Swamp paste", 14, "The guide explicitly recommends buying a batch at Mort'ton for several later quests.",
                "Sea Slug", "The Slug Menace", "Dragon Slayer I", "Mourning's End Part II"));
            r.add(new StockpileRule("Rotten tomato", 2, "Pick up two while already in Yanille instead of returning later.",
                "Mourning's End Part II"));
            r.add(new StockpileRule("Bronze med helm", 2, "One is used earlier and an extra is banked for the MEP2 item list.",
                "Black Knights' Fortress", "Mourning's End Part II"));
            r.add(new StockpileRule("Gold ring", 1, "Keep the Pirate's Treasure reward item for the MEP2 item list.",
                "Mourning's End Part II"));
            r.add(new StockpileRule("White apron", 1, "Keep it after Pirate's Treasure for the MEP2 item list.",
                "Mourning's End Part II"));
            r.add(new StockpileRule("Iron axe", 1, "The guide specifically banks one for the MEP2 item list.",
                "Mourning's End Part II"));
            r.add(new StockpileRule("Potato cactus", 1, "Keep one when the Desert route provides it for the MEP2 item list.",
                "Mourning's End Part II"));
            r.add(new StockpileRule("White berries", 1, "Pick them up while already in Tirannwn for the MEP2 item list.",
                "Mourning's End Part II"));
            r.add(new StockpileRule("Ogre bow", 1, "Keep the quest bow for Freeing Skrach Uglogwee rather than reacquiring one.",
                "Recipe for Disaster/Freeing Skrach Uglogwee"));
            return r;
        }
    }
}

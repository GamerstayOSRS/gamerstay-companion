package com.ironassistant.questitems;

import com.ironassistant.model.*;
import com.ironassistant.questitems.QuestItemCatalog.*;
import java.util.*;
import net.runelite.api.ItemComposition;
import net.runelite.api.Quest;
import net.runelite.client.game.ItemManager;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class QuestItemServiceTest
{
    private final ItemManager items = mock(ItemManager.class);
    private final QuestItemCatalog catalog = new QuestItemCatalog();
    private final QuestItemService service = new QuestItemService(catalog, items);
    @Before public void setup() { when(items.canonicalize(anyInt())).thenAnswer(call -> call.getArgument(0)); }
    private static Requirement item(String name, int quantity, boolean consumed, Integer... ids)
    { return new Requirement(name, quantity, consumed, false, Arrays.asList(ids), "", ""); }
    private static Entry entry(Quest quest, Requirement... requirements)
    { return new Entry(quest.name(), 0, Arrays.asList(requirements), Collections.emptyList()); }
    private static AccountSnapshot account(Quest... unfinished)
    {
        AccountSnapshot snapshot = new AccountSnapshot();
        for (Quest quest : unfinished) snapshot.quests.notStarted.add(quest.getName());
        snapshot.bank = new ContainerSnapshot("bank", "2026-09-29T12:00:00Z");
        return snapshot;
    }
    private static void own(AccountSnapshot snapshot, int id, String name, int quantity)
    { snapshot.bank.items.add(new ItemStackSnapshot(0, id, name, quantity)); }
    private AccountSnapshot catalogAccount(Quest... unfinished)
    {
        AccountSnapshot snapshot = account(unfinished);
        Set<String> open = new HashSet<>(snapshot.quests.notStarted);
        for (Entry entry : catalog.entries())
        {
            try {
                String name = Quest.valueOf(entry.id).getName();
                if (!open.contains(name)) snapshot.quests.finished.add(name);
            } catch (IllegalArgumentException ex) { /* Older RuneLite may not yet expose a new quest. */ }
        }
        return snapshot;
    }
    @Test public void worksWithoutAnyQuestHelperPluginOrItsSettings()
    {
        QuestItemPlan plan = service.analyze(catalogAccount(Quest.COOKS_ASSISTANT));
        assertTrue(plan.isCatalogueAvailable());
        assertEquals(3, plan.getGrabSoon().size());
        assertTrue(plan.getGrabSoon().stream().anyMatch(a -> a.getItemIds().contains(1944) && a.getMissing() == 1));
        assertEquals(Collections.singletonList(Quest.COOKS_ASSISTANT.getName()), plan.getNextGuideSteps());
    }
    @Test public void reusableToolsAndConsumedUnitsAreOrderIndependent()
    {
        AccountSnapshot snapshot = account(Quest.COOKS_ASSISTANT, Quest.SHEEP_SHEARER);
        Entry consume = entry(Quest.COOKS_ASSISTANT, item("Rope", 2, true, 954));
        Entry reuse = entry(Quest.SHEEP_SHEARER, item("Rope", 3, false, 954));
        for (List<Entry> rows : Arrays.asList(Arrays.asList(consume, reuse), Arrays.asList(reuse, consume)))
            assertEquals(5, service.build(snapshot, false, rows).getGrabSoon().get(0).getTarget());
    }
    @Test public void multipleQuestsCanReuseOneTool()
    {
        AccountSnapshot snapshot = account(Quest.COOKS_ASSISTANT, Quest.SHEEP_SHEARER);
        own(snapshot, 946, "Knife", 1);
        QuestItemPlan plan = service.build(snapshot, false, Arrays.asList(
            entry(Quest.COOKS_ASSISTANT, item("Knife", 1, false, 946)), entry(Quest.SHEEP_SHEARER, item("Knife", 1, false, 946))));
        assertTrue(plan.getGrabSoon().isEmpty()); assertEquals(1, plan.getKeep().size());
    }
    @Test public void similarlyNamedItemsCannotSatisfyExactRequirements()
    {
        AccountSnapshot snapshot = account(Quest.COOKS_ASSISTANT); own(snapshot, 12345, "Letter", 3);
        QuestItemPlan plan = service.build(snapshot, false, Collections.singletonList(entry(Quest.COOKS_ASSISTANT, item("Letter", 1, true, 4615))));
        assertEquals(0, plan.getGrabSoon().get(0).getOwned()); assertTrue(plan.getKeep().isEmpty());
    }
    @Test public void alternativesAreOnePoolAndNotedItemsUseTheirCanonicalId()
    {
        AccountSnapshot snapshot = account(Quest.COOKS_ASSISTANT);
        own(snapshot, 1945, "Egg", 1); own(snapshot, 1944, "Egg", 1); own(snapshot, 999, "Alternative", 1);
        when(items.canonicalize(1945)).thenReturn(1944);
        QuestItemPlan plan = service.build(snapshot, false, Collections.singletonList(entry(Quest.COOKS_ASSISTANT, item("Egg or alternative", 4, true, 1944, 999))));
        assertEquals(3, plan.getGrabSoon().get(0).getOwned());
        assertTrue(plan.getKeep().get(0).getItemIds().contains(1945));
    }
    @Test public void stalePositivePlaceholderQuantitiesAreStillExcluded()
    {
        AccountSnapshot snapshot = account(Quest.COOKS_ASSISTANT); own(snapshot, 999, "Egg", 8);
        ItemComposition placeholder = mock(ItemComposition.class); when(placeholder.getPlaceholderTemplateId()).thenReturn(14401);
        when(items.getItemComposition(999)).thenReturn(placeholder); when(items.canonicalize(999)).thenReturn(1944);
        QuestItemPlan plan = service.build(snapshot, false, Collections.singletonList(entry(Quest.COOKS_ASSISTANT, item("Egg", 1, true, 1944))));
        assertEquals(1, plan.getGrabSoon().get(0).getMissing());
    }
    @Test public void sharedStorageRequiresOptIn()
    {
        AccountSnapshot snapshot = account(Quest.COOKS_ASSISTANT);
        snapshot.groupStorage = new ContainerSnapshot("group", "2020-01-01T00:00:00Z");
        snapshot.groupStorage.items.add(new ItemStackSnapshot(0, 1944, "Egg", 1));
        List<Entry> data = Collections.singletonList(entry(Quest.COOKS_ASSISTANT, item("Egg", 1, true, 1944)));
        assertEquals(1, service.build(snapshot, false, data).getGrabSoon().size());
        QuestItemPlan shared = service.build(snapshot, true, data);
        assertTrue(shared.getGrabSoon().isEmpty()); assertTrue(shared.getSourceStatus().toLowerCase(Locale.ROOT).contains("teammates"));
    }
    @Test public void largeStacksAndBudgetsSaturateWithoutOverflow()
    {
        AccountSnapshot snapshot = account(Quest.COOKS_ASSISTANT, Quest.SHEEP_SHEARER);
        own(snapshot, 995, "Coins", Integer.MAX_VALUE); own(snapshot, 995, "Coins", Integer.MAX_VALUE);
        QuestItemPlan plan = service.build(snapshot, false, Arrays.asList(entry(Quest.COOKS_ASSISTANT, item("Coins", Integer.MAX_VALUE, true, 995)),
            entry(Quest.SHEEP_SHEARER, item("Coins", Integer.MAX_VALUE, true, 995))));
        assertTrue(plan.getGrabSoon().isEmpty()); assertEquals(Integer.MAX_VALUE, plan.getKeep().get(0).getOwned());
    }
    @Test public void unknownProgressProtectsItemsButDoesNotInventShoppingOrCleanup()
    {
        AccountSnapshot snapshot = account(); own(snapshot, 946, "Knife", 1); own(snapshot, 291, "Notes", 1);
        snapshot.quests.finished.add(Quest.RUNE_MYSTERIES.getName());
        QuestItemPlan plan = service.build(snapshot, false, Collections.singletonList(entry(Quest.COOKS_ASSISTANT, item("Knife", 1, false, 946))));
        assertEquals(1, plan.getKeep().size()); assertTrue(plan.getGrabSoon().isEmpty());
        assertTrue(plan.getNoKnownUse().isEmpty()); assertTrue(plan.getSourceStatus().contains("Cleanup withheld"));
    }
    @Test public void unknownFutureQuestDisablesCleanup()
    {
        AccountSnapshot snapshot = account(Quest.COOKS_ASSISTANT);
        snapshot.quests.finished.add(Quest.RUNE_MYSTERIES.getName()); snapshot.quests.notStarted.add("A newly released quest");
        own(snapshot, 291, "Notes", 1);
        QuestItemPlan plan = service.build(snapshot, false, Collections.singletonList(entry(Quest.COOKS_ASSISTANT)));
        assertTrue(plan.getNoKnownUse().isEmpty());
    }
    @Test public void cleanupRequiresExactIdAndFinishedQuest()
    {
        AccountSnapshot snapshot = account(Quest.COOKS_ASSISTANT); snapshot.quests.finished.add(Quest.RUNE_MYSTERIES.getName());
        own(snapshot, 12345, "Notes", 1);
        List<Entry> rows = Collections.singletonList(entry(Quest.COOKS_ASSISTANT));
        assertTrue(service.build(snapshot, false, rows).getNoKnownUse().isEmpty());
        own(snapshot, 291, "Notes", 1);
        assertEquals(1, service.build(snapshot, false, rows).getNoKnownUse().size());
        snapshot.quests.finished.clear();
        assertTrue(service.build(snapshot, false, rows).getNoKnownUse().isEmpty());
    }
    @Test public void conditionalAndRecommendedFutureUsesBlockCleanupMarkers()
    {
        AccountSnapshot snapshot = account(Quest.COOKS_ASSISTANT); snapshot.quests.finished.add(Quest.RUNE_MYSTERIES.getName());
        own(snapshot, 291, "Notes", 1);
        Requirement check = new Requirement("Notes or another document", 0, false, true, Collections.singletonList(291), "Choose one", "");
        QuestItemPlan plan = service.build(snapshot, false, Collections.singletonList(entry(Quest.COOKS_ASSISTANT, check)));
        assertEquals(1, plan.getChecks().size()); assertTrue(plan.getGrabSoon().isEmpty()); assertTrue(plan.getNoKnownUse().isEmpty());
        Entry recommended = new Entry(Quest.COOKS_ASSISTANT.name(), 0, Collections.emptyList(), Collections.singletonList(check));
        assertTrue(service.build(snapshot, false, Collections.singletonList(recommended)).getNoKnownUse().isEmpty());
    }
    @Test public void rfdStagesDoNotShareTheParentCompletionState()
    {
        Quest open = Quest.RECIPE_FOR_DISASTER__PIRATE_PETE;
        AccountSnapshot snapshot = catalogAccount(open);
        QuestItemPlan plan = service.analyze(snapshot);
        assertEquals(Collections.singletonList(open.getName()), plan.getNextGuideSteps());
        assertFalse(plan.getGrabSoon().isEmpty());
        assertTrue(plan.getGrabSoon().stream().allMatch(a -> a.getQuests().equals(Collections.singletonList(open.getName()))));
    }
    @Test public void requiredGroupsAndAccountRoutesDoNotBecomeMandatoryPurchases()
    {
        AccountSnapshot snapshot = catalogAccount(Quest.HEROES_QUEST, Quest.THE_FREMENNIK_ISLES, Quest.GHOSTS_AHOY);
        QuestItemPlan plan = service.analyze(snapshot);
        assertTrue(plan.getChecks().stream().anyMatch(a -> a.getItemName().equals("Black full helm")));
        assertTrue(plan.getChecks().stream().anyMatch(a -> a.getItemName().equals("Coal")));
        assertTrue(plan.getChecks().stream().anyMatch(a -> a.getReason().contains(" OR ")));
        assertFalse(plan.getGrabSoon().stream().anyMatch(a -> a.getItemName().equals("Black full helm") || a.getItemName().equals("Coal")));
        assertTrue(plan.getGrabSoon().stream().anyMatch(a -> a.getItemName().equals("Rope") && a.getTarget() >= 9));
    }
}

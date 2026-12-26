package com.ironassistant;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.ItemComposition;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.client.game.ItemManager;
import net.runelite.client.hiscore.HiscoreResult;
import net.runelite.client.hiscore.HiscoreSkill;
import net.runelite.client.hiscore.HiscoreSkillType;
import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.model.ItemStackSnapshot;

public class SnapshotService
{

    private final Client client;
    private final ItemManager itemManager;
    private final ProfileFiles files;

    @Inject
    public SnapshotService(Client client, ItemManager itemManager, ProfileFiles files)
    {
        this.client = client;
        this.itemManager = itemManager;
        this.files = files;
    }

    /**
     * Must be called on the RuneLite client thread.
     */
    public AccountSnapshot captureLocal()
    {
        if (client.getGameState() != GameState.LOGGED_IN || client.getLocalPlayer() == null)
        {
            throw new IllegalStateException("Log into OSRS before refreshing your plan.");
        }

        AccountSnapshot snapshot = new AccountSnapshot();
        snapshot.generatedAtUtc = Instant.now().toString();
        snapshot.spellbook = client.getVarbitValue(net.runelite.api.Varbits.SPELLBOOK);
        snapshot.account.username = client.getLocalPlayer().getName();
        snapshot.account.combatLevel = client.getLocalPlayer().getCombatLevel();

        int totalLevel = 0;
        for (Skill skill : Skill.values())
        {
            int level = client.getRealSkillLevel(skill);
            int boosted = client.getBoostedSkillLevel(skill);
            int xp = client.getSkillExperience(skill);
            totalLevel += level;
            snapshot.skills.put(toKey(skill.getName()), new AccountSnapshot.SkillSnapshot(level, boosted, xp));
        }
        snapshot.account.totalLevel = totalLevel;

        snapshot.quests = captureQuests();

        snapshot.inventory = captureItems(client.getItemContainer(net.runelite.api.InventoryID.INVENTORY));
        snapshot.equipment = captureItems(client.getItemContainer(net.runelite.api.InventoryID.EQUIPMENT));
        return snapshot;
    }

    /** Query quest states through RuneLite's public API, on the client thread. */
    public AccountSnapshot.QuestSnapshot captureQuests()
    {
        AccountSnapshot.QuestSnapshot quests = new AccountSnapshot.QuestSnapshot();
        for (Quest quest : Quest.values())
        {
            QuestState state = quest.getState(client);
            if (state == QuestState.FINISHED)
            {
                quests.finished.add(quest.getName());
            }
            else if (state == QuestState.IN_PROGRESS)
            {
                quests.inProgress.add(quest.getName());
            }
            else
            {
                quests.notStarted.add(quest.getName());
            }
        }

        return quests;
    }

    /**
     * Must be called on the RuneLite client thread when the supplied container is live.
     */
    public ContainerSnapshot captureContainer(String label, ItemContainer container)
    {
        if (container == null)
        {
            return null;
        }

        ContainerSnapshot snapshot = new ContainerSnapshot(label, Instant.now().toString());
        snapshot.items = captureItems(container);
        return snapshot;
    }

    private List<ItemStackSnapshot> captureItems(ItemContainer container)
    {
        List<ItemStackSnapshot> result = new ArrayList<>();
        if (container == null)
        {
            return result;
        }

        Item[] items = container.getItems();
        for (int slot = 0; slot < items.length; slot++)
        {
            Item item = items[slot];
            if (item == null || item.getId() <= 0 || item.getQuantity() <= 0)
            {
                continue;
            }

            ItemComposition composition = itemManager.getItemComposition(item.getId());
            if (composition != null && composition.getPlaceholderTemplateId() != -1)
            {
                continue;
            }

            String name = composition == null ? "" : composition.getMembersName();
            ItemStackSnapshot stack = new ItemStackSnapshot(slot, item.getId(), name, item.getQuantity());
            stack.noted = composition != null && composition.getNote() != -1;
            result.add(stack);
        }
        return result;
    }


    /**
     * Remove bank placeholder entries from a container loaded from a previous cache.
     * Must be called on the RuneLite client thread because it resolves item compositions.
     */
    public ContainerSnapshot sanitizePlaceholders(ContainerSnapshot snapshot)
    {
        if (snapshot == null || snapshot.items == null || snapshot.items.isEmpty())
        {
            return snapshot;
        }

        List<ItemStackSnapshot> filtered = new ArrayList<>();
        for (ItemStackSnapshot item : snapshot.items)
        {
            if (item == null || item.id <= 0 || item.quantity <= 0)
            {
                continue;
            }

            ItemComposition composition = itemManager.getItemComposition(item.id);
            if (composition != null && composition.getPlaceholderTemplateId() != -1)
            {
                continue;
            }
            item.noted = composition != null && composition.getNote() != -1;
            if (item.name == null) item.name = "";
            filtered.add(item);
        }
        snapshot.items = filtered;
        return snapshot;
    }

    public void applyHiscores(AccountSnapshot snapshot, HiscoreResult result)
    {
        snapshot.bosses.clear();
        snapshot.activities.clear();

        if (result == null)
        {
            snapshot.hiscoreStatus = "No Hiscore result returned";
            return;
        }

        for (HiscoreSkill metric : HiscoreSkill.values())
        {
            net.runelite.client.hiscore.Skill value = result.getSkill(metric);
            if (value == null || value.getLevel() < 0)
            {
                continue;
            }

            AccountSnapshot.ScoreSnapshot score =
                new AccountSnapshot.ScoreSnapshot(value.getLevel(), value.getRank());

            if (metric.getType() == HiscoreSkillType.BOSS)
            {
                snapshot.bosses.put(metric.getName(), score);
            }
            else if (metric.getType() == HiscoreSkillType.ACTIVITY)
            {
                snapshot.activities.put(metric.getName(), score);
            }
        }
        snapshot.hiscoreStatus = "Official OSRS Hiscores refreshed";
    }

    public void saveContainerCache(String profile, String filename, ContainerSnapshot snapshot) throws IOException
    {
        if (snapshot != null) files.save(profile, filename, snapshot);
    }

    public ContainerSnapshot loadContainerCache(String profile, String filename)
    {
        ContainerSnapshot saved = files.read(profile, filename, ContainerSnapshot.class);
        // A damaged or misplaced file is unknown stock, not evidence of an empty bank.
        if (saved == null || saved.container == null || !filename.equals(saved.container + "_cache.json")
            || saved.capturedAtUtc == null || saved.items == null || saved.items.size() > 4096) return null;
        try { Instant.parse(saved.capturedAtUtc); }
        catch (java.time.format.DateTimeParseException ex) { return null; }
        return saved;
    }

    private static String toKey(String name)
    {
        return name.toLowerCase(Locale.ROOT).replace(' ', '_');
    }
}

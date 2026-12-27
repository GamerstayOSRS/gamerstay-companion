package com.ironassistant;

import com.ironassistant.model.ItemNames;
import com.ironassistant.questitems.QuestItemAdvice;
import com.ironassistant.slayer.SlayerTaskService;
import com.ironassistant.tasks.CombatLoadout;
import com.ironassistant.tasks.GearSuggestion;
import com.ironassistant.tasks.TaskMethod;
import com.ironassistant.tasks.TaskRecommendation;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Build matchers on selection, then publish a single snapshot for the render thread. */
final class ItemHighlights
{
    private ItemHighlights() {}

    static final class Focus
    {
        final String taskId, methodId, loadoutId;
        private final String[] matchers;
        private final boolean keyRing;

        Focus(TaskRecommendation task, TaskMethod method, CombatLoadout loadout)
        {
            taskId = task.getId();
            methodId = method == null ? null : method.getId();
            loadoutId = loadout == null ? null : loadout.getId();
            Set<String> names = new LinkedHashSet<>();
            if (method != null)
            {
                for (String name : method.getItemMatchers()) names.add(ItemNames.normalize(name));
            }
            names.remove("");
            keyRing = names.stream().anyMatch("steel key ring"::contains);
            // A selected loadout replaces generic gear, but never removes route supplies.
            if (loadout != null && !loadout.getGear().isEmpty())
            {
                for (GearSuggestion gear : loadout.getGear()) names.add(ItemNames.normalize(gear.getItem()));
            }
            else
            {
                for (String name : task.getItemMatchers()) names.add(ItemNames.normalize(name));
            }
            names.remove("");
            matchers = names.toArray(new String[0]);
        }

        boolean hasItems() { return matchers.length != 0; }

        boolean matches(int id, String name)
        {
            if (keyRing && id == SlayerTaskService.STEEL_KEY_RING_ITEM_ID) return true;
            String item = ItemNames.normalize(name);
            for (String matcher : matchers) if (item.contains(matcher)) return true;
            return false;
        }
    }

    static final class Quest
    {
        static final Quest OFF = new Quest(List.of());
        private final Set<Integer> ids = new HashSet<>();
        private final Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        Quest(List<QuestItemAdvice> items)
        {
            for (QuestItemAdvice item : items)
            {
                // Items like "Letter" share names. Only use a name when the record has no ID.
                if (!item.getItemIds().isEmpty()) ids.addAll(item.getItemIds());
                else if (item.getItemName() != null && !item.getItemName().isBlank())
                    names.add(item.getItemName().trim());
            }
        }

        boolean active() { return !ids.isEmpty() || !names.isEmpty(); }
        boolean hasNames() { return !names.isEmpty(); }
        boolean matchesId(int id) { return id > 0 && ids.contains(id); }
        boolean matchesName(String name) { return name != null && names.contains(name.trim()); }
    }
}

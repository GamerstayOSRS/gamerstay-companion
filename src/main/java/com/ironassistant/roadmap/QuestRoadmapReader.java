package com.ironassistant.roadmap;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.roadmap.Roadmap.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.VarPlayer;

/** Joins the bundled catalogue to the account's observed RuneLite quest states. No plugin reflection. */
public final class QuestRoadmapReader
{
    private final Client client;
    @Inject public QuestRoadmapReader(Client client) { this.client = client; }

    public Plan read(AccountSnapshot account, List<String> targets)
    {
        if (account == null || account.quests == null)
        {
            Plan unavailable = new Plan(); unavailable.targets = new ArrayList<>(targets);
            unavailable.status = "Refresh your account to read quest progress. Saved goals stay here.";
            return unavailable;
        }
        int combat = client.getLocalPlayer() == null ? account.account.combatLevel : client.getLocalPlayer().getCombatLevel();
        return readCatalog(account, targets, client.getVarpValue(VarPlayer.QUEST_POINTS), combat);
    }

    Plan readCatalog(AccountSnapshot account, List<String> targets, int points, int combat)
    {
        Map<String, Node> nodes = RoadmapCatalog.nodes();
        List<Choice> choices = new ArrayList<>();
        Set<String> finished = set(account.quests.finished), started = set(account.quests.inProgress), notStarted = set(account.quests.notStarted);
        for (Node node : nodes.values())
        {
            try
            {
                Quest quest = Quest.valueOf(node.id);
                node.name = quest.getName();
                node.complete = finished.contains(node.name);
                node.started = started.contains(node.name);
                node.known = node.complete || node.started || notStarted.contains(node.name);
                choices.add(new Choice(node.id, node.name, node.complete));
            }
            catch (IllegalArgumentException ex) { node.known = false; }
        }
        for (Node node : nodes.values())
        {
            if (node.complete) continue;
            if (node.questPoints > points) node.checks.add("Quest points: " + Math.max(0, points) + " / " + node.questPoints);
            if (node.combatLevel > combat) node.checks.add("Combat level: " + Math.max(0, combat) + " / " + node.combatLevel);
            if (node.spellbook != null && !node.spellbook.equals(account.spellbook))
                node.checks.add("Use the " + (node.spellbook == 1 ? "Ancient" : "Standard") + " spellbook.");
            for (String id : node.startedQuests)
            {
                Node pre = nodes.get(id);
                if (pre == null || !pre.complete && !pre.started) node.checks.add("Start " + (pre == null ? id : pre.name) + " (full completion is not required).");
            }
        }
        Plan plan = RoadmapPlanner.build(targets, nodes, account);
        plan.choices = choices;
        plan.choices.sort(Comparator.comparing(c -> c.name, String.CASE_INSENSITIVE_ORDER));
        if (targets.isEmpty()) plan.status = "Choose up to three quests or miniquests. " + choices.size() + " catalogue entries available.";
        return plan;
    }
    private static Set<String> set(List<String> names) { return names == null ? new HashSet<>() : new HashSet<>(names); }
}

package com.ironassistant.diary;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.diary.DiaryCatalog.*;
import com.ironassistant.diary.DiaryPlan.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Experience;
import net.runelite.api.Quest;

public final class DiaryPlanner
{
    private DiaryPlanner() { }

    public static DiaryPlan build(String profile, AccountSnapshot account, List<Tier> tiers, Map<String, Boolean> claimed)
    {
        DiaryPlan plan = new DiaryPlan();
        if (profile == null || account == null) return plan;
        plan.profile = profile;
        Map<Integer, String> quests = new HashMap<>();
        for (Quest quest : Quest.values()) quests.put(quest.getId(), quest.getName());
        Set<String> nextRegions = new HashSet<>();
        List<Tier> ordered = new ArrayList<>(tiers);
        ordered.sort(Comparator.comparing((Tier t) -> t.region).thenComparingInt(t -> t.rank));
        StringBuilder signature = new StringBuilder(profile);
        for (Tier tier : ordered)
        {
            Row row = new Row(tier); row.claimed = claimed.get(tier.id);
            row.next = !Boolean.TRUE.equals(row.claimed) && nextRegions.add(tier.region);
            if (!Boolean.TRUE.equals(row.claimed))
            {
                Map<String, SkillNeed> skills = new LinkedHashMap<>();
                Map<String, Requirement> questNeeds = new LinkedHashMap<>();
                Set<String> checks = new LinkedHashSet<>();
                if (row.claimed == null) checks.add("Diary reward status could not be read. Refresh in game.");
                for (Tier required : ordered)
                {
                    if (!required.region.equals(tier.region) || required.rank > tier.rank
                        || Boolean.TRUE.equals(claimed.get(required.id))) continue;
                    if (required.rank < tier.rank) checks.add("Claim the " + required.difficulty.toLowerCase(Locale.ROOT) + " tier reward first.");
                    for (Requirement requirement : required.requirements)
                    {
                        if ("skill".equals(requirement.type))
                        {
                            SkillNeed need = skills.computeIfAbsent(requirement.skill, key -> new SkillNeed());
                            need.level = Math.max(need.level, requirement.level);
                            if (!requirement.boostable) need.base = Math.max(need.base, requirement.level);
                        }
                        else if ("quest".equals(requirement.type))
                        {
                            String key = Integer.toString(requirement.gameId);
                            Requirement old = questNeeds.get(key);
                            if (old == null || "FINISHED".equals(requirement.state)) questNeeds.put(key, requirement);
                        }
                        else checks.add(requirement.text);
                    }
                    checks.addAll(required.combat);
                }
                for (Map.Entry<String, SkillNeed> entry : skills.entrySet())
                {
                    String skill = entry.getKey(); SkillNeed need = entry.getValue();
                    AccountSnapshot.SkillSnapshot stat = account.skills.get(skill.toLowerCase(Locale.ROOT).replace(' ', '_'));
                    boolean known = stat != null && stat.level > 0 && stat.experience >= 0;
                    boolean met = known && stat.level >= need.level;
                    String text = skill + ": " + (known ? stat.level : "?") + " / " + need.level;
                    if (need.base < need.level) text += " · boostable" + (need.base > 0 ? " (base " + need.base + "+)" : "");
                    else text += " · base level";
                    if (!met)
                    {
                        row.skillGaps++;
                        if (known)
                        {
                            long xp = Math.max(0L, (long) Experience.getXpForLevel(need.level) - stat.experience);
                            row.trainingXp += xp;
                            text += "\n" + number(xp) + " XP to base " + need.level;
                        }
                        else { row.xpKnown = false; text += " · not scanned"; }
                    }
                    row.requirements.add(new Line(text, met, !known));
                }
                for (Requirement required : questNeeds.values())
                {
                    String name = quests.get(required.gameId);
                    boolean finished = name != null && account.quests != null && account.quests.finished.contains(name);
                    boolean started = name != null && account.quests != null && account.quests.inProgress.contains(name);
                    boolean known = finished || started || name != null && account.quests != null && account.quests.notStarted.contains(name);
                    boolean met = finished || started && "IN_PROGRESS".equals(required.state);
                    if (!met) row.questGaps++;
                    String text = name == null ? required.text : finished ? "Finished " + name
                        : met ? "Started " + name : ("IN_PROGRESS".equals(required.state) ? "Start " : "Complete ") + name;
                    row.requirements.add(new Line(text + (known ? "" : " · progress unknown"), met, !known));
                }
                for (String check : checks) row.requirements.add(new Line(check, false, true));
            }
            signature.append('|').append(tier.id).append(':').append(row.claimed).append(':').append(row.trainingXp);
            for (Line line : row.requirements) signature.append('|').append(line.met).append(':').append(line.manual).append(':').append(line.text);
            plan.rows.add(row);
        }
        plan.rows.sort(Comparator.comparing((Row r) -> Boolean.TRUE.equals(r.claimed))
            .thenComparing(r -> !r.xpKnown).thenComparingLong(r -> r.trainingXp).thenComparing(r -> r.tier.name));
        long done = plan.rows.stream().filter(r -> Boolean.TRUE.equals(r.claimed)).count();
        long unknown = plan.rows.stream().filter(r -> r.claimed == null).count();
        plan.status = done + " / " + tiers.size() + " diary rewards claimed" + (unknown > 0 ? " · " + unknown + " unknown" : "");
        plan.signature = signature.toString();
        return plan;
    }

    private static final class SkillNeed { int level, base; }
    public static String number(long value) { return String.format(Locale.US, "%,d", value); }
}

package com.ironassistant.slayer;

import com.ironassistant.model.AccountSnapshot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.runelite.api.coords.WorldPoint;

/**
 * Small, audited Slayer knowledge set. Unknown tasks deliberately fall back to
 * neutral advice instead of claiming an unverified weakness or route.
 */
final class SlayerTaskProfile
{
    static final String BEST_OWNED = "Best owned style";

    private final List<String> taskMatchers;
    private final String preferredStyle;
    private final String weakness;
    private final boolean prayerUseful;
    private final boolean poisonRisk;
    private final List<SlayerTaskLocation> locations;

    SlayerTaskProfile(String preferredStyle, String weakness, boolean prayerUseful, boolean poisonRisk,
                      List<SlayerTaskLocation> locations, String... taskMatchers)
    {
        this.taskMatchers = Arrays.asList(taskMatchers);
        this.preferredStyle = preferredStyle;
        this.weakness = weakness;
        this.prayerUseful = prayerUseful;
        this.poisonRisk = poisonRisk;
        this.locations = Collections.unmodifiableList(new ArrayList<>(locations));
    }

    SlayerTaskProfile withWeakness(String value)
    {
        return new SlayerTaskProfile(preferredStyle, value, prayerUseful, poisonRisk, locations,
            taskMatchers.toArray(new String[0]));
    }

    boolean matches(String normalizedTask)
    {
        for (String matcher : taskMatchers)
        {
            if (normalizedTask.contains(matcher))
            {
                return true;
            }
        }
        return false;
    }

    String getPreferredStyle()
    {
        return preferredStyle;
    }

    String getWeakness()
    {
        return weakness;
    }

    boolean isPrayerUseful()
    {
        return prayerUseful;
    }

    boolean isPoisonRisk()
    {
        return poisonRisk;
    }

    List<SlayerTaskLocation> unlockedLocations(AccountSnapshot snapshot)
    {
        List<SlayerTaskLocation> result = new ArrayList<>();
        for (SlayerTaskLocation location : locations)
        {
            if (location.isUnlocked(snapshot))
            {
                result.add(location);
            }
        }
        return result;
    }

    static SlayerTaskProfile generic()
    {
        return new SlayerTaskProfile(BEST_OWNED, "None noted", false, false, Collections.emptyList(), "");
    }
}

final class SlayerTaskLocation
{
    private final String id;
    private final String label;
    private final WorldPoint destination;
    private final String reason;
    private final String requiredQuest;
    private final String accessItem;
    private final String bypassSkill;
    private final int bypassLevel;

    SlayerTaskLocation(String id, String label, WorldPoint destination, String reason)
    {
        this(id, label, destination, reason, null);
    }

    SlayerTaskLocation(String id, String label, WorldPoint destination, String reason, String requiredQuest)
    {
        this(id, label, destination, reason, requiredQuest, null, null, 0);
    }

    SlayerTaskLocation(String id, String label, WorldPoint destination, String reason, String requiredQuest,
                       String accessItem, String bypassSkill, int bypassLevel)
    {
        this.id = id;
        this.label = label;
        this.destination = destination;
        this.reason = reason;
        this.requiredQuest = requiredQuest;
        this.accessItem = accessItem;
        this.bypassSkill = bypassSkill;
        this.bypassLevel = bypassLevel;
    }

    String getId()
    {
        return id;
    }

    String getLabel()
    {
        return label;
    }

    WorldPoint getDestination()
    {
        return destination;
    }

    String getReason()
    {
        return reason;
    }

    String requiredAccessItem(AccountSnapshot snapshot)
    {
        if (accessItem == null || accessItem.isEmpty())
        {
            return null;
        }
        if (bypassSkill != null && skillLevel(snapshot, bypassSkill) >= bypassLevel)
        {
            return null;
        }
        return accessItem;
    }

    String accessSummary(AccountSnapshot snapshot)
    {
        String item = requiredAccessItem(snapshot);
        if (item != null)
        {
            return item + " required";
        }
        if (accessItem != null && bypassSkill != null)
        {
            return bypassLevel + " " + bypassSkill + " shortcut";
        }
        return "";
    }

    boolean isUnlocked(AccountSnapshot snapshot)
    {
        if (requiredQuest == null || requiredQuest.isEmpty())
        {
            return true;
        }
        if (snapshot == null || snapshot.quests == null || snapshot.quests.finished == null)
        {
            return false;
        }
        String needle = requiredQuest.toLowerCase(Locale.ROOT);
        for (String quest : snapshot.quests.finished)
        {
            if (quest != null && quest.toLowerCase(Locale.ROOT).contains(needle))
            {
                return true;
            }
        }
        return false;
    }

    private static int skillLevel(AccountSnapshot snapshot, String skill)
    {
        if (snapshot == null || snapshot.skills == null)
        {
            return 0;
        }
        AccountSnapshot.SkillSnapshot value = snapshot.skills.get(skill.toLowerCase(Locale.ROOT));
        return value == null ? 0 : value.level;
    }
}

package com.ironassistant.routines;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Small live account-access snapshot used only for Smart Farming route filtering.
 * It lets the route builder avoid sending the player toward farming areas they
 * cannot currently enter.
 */
public final class FarmingAccessProfile
{
    private final int farmingLevel;
    private final int sailingLevel;
    private final int constructionLevel;
    private final boolean morytaniaEliteDiary;
    private final Set<String> finishedQuests;
    private final Set<String> startedQuests;

    public FarmingAccessProfile(int farmingLevel,
                                int sailingLevel,
                                int constructionLevel,
                                boolean morytaniaEliteDiary,
                                Set<String> finishedQuests,
                                Set<String> startedQuests)
    {
        this.farmingLevel = farmingLevel;
        this.sailingLevel = sailingLevel;
        this.constructionLevel = constructionLevel;
        this.morytaniaEliteDiary = morytaniaEliteDiary;
        this.finishedQuests = normalize(finishedQuests);
        this.startedQuests = normalize(startedQuests);
    }

    public int getFarmingLevel()
    {
        return farmingLevel;
    }

    public int getSailingLevel()
    {
        return sailingLevel;
    }

    public int getConstructionLevel()
    {
        return constructionLevel;
    }

    public boolean hasMorytaniaEliteDiary()
    {
        return morytaniaEliteDiary;
    }

    public boolean hasFinishedQuest(String name)
    {
        return name != null && finishedQuests.contains(normalize(name));
    }

    public boolean hasStartedQuest(String name)
    {
        String key = normalize(name);
        return startedQuests.contains(key) || finishedQuests.contains(key);
    }

    private static Set<String> normalize(Set<String> source)
    {
        if (source == null || source.isEmpty())
        {
            return Collections.emptySet();
        }
        Set<String> out = new HashSet<>();
        for (String value : source)
        {
            if (value != null && !value.trim().isEmpty())
            {
                out.add(normalize(value));
            }
        }
        return Collections.unmodifiableSet(out);
    }

    private static String normalize(String value)
    {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}

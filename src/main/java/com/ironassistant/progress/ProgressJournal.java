package com.ironassistant.progress;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Small, versioned record of observed progress. No item or login data is stored. */
public final class ProgressJournal
{
    int version = 1;
    Point checkpoint;
    Point previousCheckpoint;
    Visit active;
    List<Summary> history = new ArrayList<>();

    static final class Point
    {
        long at;
        Map<String, Stat> skills = new LinkedHashMap<>();
        Set<Integer> finished = new LinkedHashSet<>();
        Set<Integer> unfinished = new LinkedHashSet<>();
    }

    static final class Stat
    {
        int level;
        int xp;
        Stat(int level, int xp) { this.level = level; this.xp = xp; }
    }

    static final class Visit
    {
        Point start;
        Point latest;
    }

    public static final class SkillGain
    {
        public String skill;
        public int fromLevel;
        public int toLevel;
        public int xp;
    }

    public static final class Summary
    {
        public long startedAt;
        public long observedAt;
        public boolean recovered;
        public List<SkillGain> skills = new ArrayList<>();
        public List<Integer> quests = new ArrayList<>();
        public long totalXp() { return skills.stream().mapToLong(s -> s.xp).sum(); }
        public int levels() { return skills.stream().mapToInt(s -> s.toLevel - s.fromLevel).sum(); }
    }

    /** Detached view: callers cannot mutate the stored journal. */
    public static final class View
    {
        public String profile;
        public String message = "Log in and refresh your plan to start the journal.";
        public Summary current;
        public Summary checkpoint;
        public List<Summary> history = new ArrayList<>();
        public boolean canSetCheckpoint;
        public boolean canUndo;
    }
}

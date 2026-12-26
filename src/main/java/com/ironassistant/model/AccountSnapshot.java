package com.ironassistant.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AccountSnapshot
{
    public int schemaVersion = 1;
    /** Null for older snapshots; 0 Standard, 1 Ancient, 2 Lunar, 3 Arceuus. */
    public Integer spellbook;
    public String generatedAtUtc;
    public AccountInfo account = new AccountInfo();
    public Map<String, SkillSnapshot> skills = new LinkedHashMap<>();
    public QuestSnapshot quests = new QuestSnapshot();
    public Map<String, ScoreSnapshot> bosses = new LinkedHashMap<>();
    public Map<String, ScoreSnapshot> activities = new LinkedHashMap<>();
    public List<ItemStackSnapshot> inventory = new ArrayList<>();
    public List<ItemStackSnapshot> equipment = new ArrayList<>();
    public ContainerSnapshot bank;
    public ContainerSnapshot groupStorage;
    public String hiscoreStatus = "Not refreshed";

    public static class AccountInfo
    {
        public String username;
        public int combatLevel;
        public int totalLevel;
    }

    public static class SkillSnapshot
    {
        public int level;
        public int boostedLevel;
        public int experience;

        public SkillSnapshot()
        {
        }

        public SkillSnapshot(int level, int boostedLevel, int experience)
        {
            this.level = level;
            this.boostedLevel = boostedLevel;
            this.experience = experience;
        }
    }

    public static class ScoreSnapshot
    {
        public int score;
        public int rank;

        public ScoreSnapshot()
        {
        }

        public ScoreSnapshot(int score, int rank)
        {
            this.score = score;
            this.rank = rank;
        }
    }

    public static class QuestSnapshot
    {
        public List<String> finished = new ArrayList<>();
        public List<String> inProgress = new ArrayList<>();
        public List<String> notStarted = new ArrayList<>();
    }
}

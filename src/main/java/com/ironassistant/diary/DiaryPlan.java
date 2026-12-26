package com.ironassistant.diary;

import java.util.ArrayList;
import java.util.List;

/** Detached client-thread result. Swing never reads live game state. */
public final class DiaryPlan
{
    public String profile;
    public String status = "Log in and refresh your account to plan diaries.";
    public String signature = "";
    public final List<Row> rows = new ArrayList<>();

    public Row find(String id) { for (Row row : rows) if (row.tier.id.equals(id)) return row; return null; }

    public static final class Line
    {
        public final String text;
        public final boolean met;
        public final boolean manual;
        public Line(String text, boolean met, boolean manual) { this.text = text; this.met = met; this.manual = manual; }
    }

    public static final class Row
    {
        public final DiaryCatalog.Tier tier;
        public Boolean claimed;
        public boolean next;
        public int skillGaps, questGaps;
        public boolean xpKnown = true;
        public long trainingXp;
        public final List<Line> requirements = new ArrayList<>();
        public Row(DiaryCatalog.Tier tier) { this.tier = tier; }
        public long checks() { return requirements.stream().filter(line -> line.manual).count(); }
        @Override public String toString() { return tier.toString(); }
    }
}

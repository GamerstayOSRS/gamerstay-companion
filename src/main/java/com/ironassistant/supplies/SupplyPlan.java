package com.ironassistant.supplies;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Local planning budgets, not withdrawals or promises of shared inventory. */
public class SupplyPlan
{
    public int version = 1;
    public boolean includeGroupStorage;
    public List<Goal> goals = new ArrayList<>();

    public static class Goal
    {
        public String id;
        public String title;
        public Map<String, Long> items = new LinkedHashMap<>();

        public Goal() { }
        public Goal(String id, String title) { this.id = id; this.title = title; }
    }
}

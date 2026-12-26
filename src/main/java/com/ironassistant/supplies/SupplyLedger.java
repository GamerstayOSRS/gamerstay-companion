package com.ironassistant.supplies;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Exact-name accounting. A single stack is counted once, then compared with ALL budgets. */
public final class SupplyLedger
{
    private static final Pattern DOSE_SUFFIX = Pattern.compile("^(.*?)\\s*\\(([1-4])\\)$");
    private static final Set<String> POTIONS = new LinkedHashSet<>(Arrays.asList(
        "prayer potion", "super restore", "restore potion", "saradomin brew", "super attack",
        "super strength", "super defence", "attack potion", "strength potion", "defence potion",
        "ranging potion", "magic potion", "stamina potion", "energy potion", "super energy",
        "antipoison", "superantipoison", "antidote+", "antidote++", "antifire potion",
        "extended antifire", "super antifire potion", "extended super antifire", "bastion potion",
        "battlemage potion", "super combat potion", "divine super combat potion",
        "divine ranging potion", "divine magic potion", "prayer regeneration potion"));

    private SupplyLedger() { }

    public static String key(String name)
    {
        String clean = name == null ? "" : name.replace('\u00a0', ' ').trim().toLowerCase(Locale.ROOT)
            .replaceAll("\\s+", " ");
        Matcher dose = DOSE_SUFFIX.matcher(clean);
        return dose.matches() && POTIONS.contains(dose.group(1).trim()) ? dose.group(1).trim() : clean;
    }

    public static boolean inDoses(String name) { return POTIONS.contains(key(name)); }

    public static String label(String name)
    {
        String key = key(name);
        if (key.isEmpty()) return "";
        return Character.toUpperCase(key.charAt(0)) + key.substring(1) + (inDoses(key) ? " (doses)" : "");
    }

    public static Map<String, Long> stock(AccountSnapshot snapshot, boolean includeGroup)
    {
        Map<String, Long> stock = new LinkedHashMap<>();
        if (snapshot == null) return stock;
        count(stock, snapshot.inventory);
        count(stock, snapshot.equipment);
        if (snapshot.bank != null) count(stock, snapshot.bank.items);
        if (includeGroup && snapshot.groupStorage != null) count(stock, snapshot.groupStorage.items);
        return stock;
    }

    private static void count(Map<String, Long> stock, Collection<ItemStackSnapshot> items)
    {
        if (items == null) return;
        for (ItemStackSnapshot item : items)
        {
            if (item == null || item.id <= 0 || item.quantity <= 0) continue;
            String key = key(item.name);
            if (key.isEmpty()) continue;
            long quantity = item.quantity;
            if (POTIONS.contains(key))
            {
                Matcher dose = DOSE_SUFFIX.matcher(item.name.trim().toLowerCase(Locale.ROOT));
                // A potion without a visible dose suffix has an unknown quantity of doses.
                if (!dose.matches()) continue;
                quantity *= Integer.parseInt(dose.group(2));
            }
            stock.merge(key, quantity, Long::sum);
        }
    }

    public static List<Row> analyze(AccountSnapshot snapshot, SupplyPlan plan)
    {
        if (plan == null || plan.goals == null) return Collections.emptyList();
        Map<String, Row> rows = new LinkedHashMap<>();
        Map<String, Long> owned = stock(snapshot, plan.includeGroupStorage);
        for (SupplyPlan.Goal goal : plan.goals)
        {
            if (goal == null || goal.items == null) continue;
            for (Map.Entry<String, Long> item : goal.items.entrySet())
            {
                String key = key(item.getKey());
                if (key.isEmpty() || item.getValue() == null || item.getValue() <= 0) continue;
                Row row = rows.computeIfAbsent(key, k -> new Row(k, owned.getOrDefault(k, 0L)));
                row.planned += item.getValue();
                row.goals.add(goal.title);
            }
        }
        List<Row> result = new ArrayList<>(rows.values());
        result.sort(Comparator.comparing((Row row) -> row.missing() == 0).thenComparing(row -> row.item));
        return Collections.unmodifiableList(result);
    }

    public static boolean hasCompleteScan(AccountSnapshot snapshot, boolean includeGroup)
    {
        return snapshot != null && snapshot.bank != null && (!includeGroup || snapshot.groupStorage != null);
    }

    public static String scanSummary(AccountSnapshot snapshot, boolean includeGroup)
    {
        if (snapshot == null) return "Use Plan → More → Refresh account to load supplies.";
        String summary = "Bank: " + scanned(snapshot.bank);
        if (includeGroup) summary += " · Group: " + scanned(snapshot.groupStorage);
        return summary;
    }

    private static String scanned(ContainerSnapshot container)
    {
        if (container == null || container.capturedAtUtc == null) return "not scanned";
        try
        {
            long minutes = Math.max(0, java.time.Duration.between(java.time.Instant.parse(container.capturedAtUtc),
                java.time.Instant.now()).toMinutes());
            return minutes < 1 ? "just scanned" : minutes < 60 ? minutes + "m ago"
                : minutes < 1440 ? minutes / 60 + "h ago" : minutes / 1440 + "d ago";
        }
        catch (RuntimeException ex) { return "saved scan"; }
    }

    public static final class Row
    {
        public final String item;
        public final long owned;
        public long planned;
        public final Set<String> goals = new LinkedHashSet<>();
        private Row(String item, long owned) { this.item = item; this.owned = owned; }
        public long missing() { return Math.max(0, planned - owned); }
        public long spare() { return Math.max(0, owned - planned); }
    }
}

package com.ironassistant.profit;

import java.math.BigDecimal;
import java.util.*;

/** Client-independent accounting: one combined carried snapshot per game tick. */
public final class ProfitLedger
{
    public static final int MAX_ITEMS = 1000;
    public static final int MAX_ADJUSTMENTS = 100;
    public static final BigDecimal MAX_PRICE = new BigDecimal("1000000000000");
    public static final class Holding
    {
        public final ProfitState.Quote quote;
        public final long quantity;
        public Holding(ProfitState.Quote quote, long quantity) { this.quote = quote; this.quantity = quantity; }
    }
    private Map<Integer, Holding> baseline;
    private boolean transferLastTick;
    public void rebase() { baseline = null; transferLastTick = false; }

    public boolean observe(ProfitState.Session session, Map<Integer, Holding> current, boolean recording, boolean transferring)
    {
        boolean skip = baseline == null || !recording || transferring || transferLastTick;
        transferLastTick = transferring;
        if (skip) { baseline = new HashMap<>(current); return false; }
        Set<Integer> ids = new LinkedHashSet<>(baseline.keySet()); ids.addAll(current.keySet());
        Map<Integer, long[]> changes = new LinkedHashMap<>();
        int newItems = 0;
        for (int id : ids)
        {
            long before = baseline.containsKey(id) ? baseline.get(id).quantity : 0;
            long after = current.containsKey(id) ? current.get(id).quantity : 0;
            long delta = Math.subtractExact(after, before);
            if (delta == 0) continue;
            ProfitState.Entry entry = session.items.get(id);
            if (entry == null) newItems++;
            // Validate the entire tick before writing any part of it.
            long gained = Math.addExact(entry == null ? 0 : entry.gained, Math.max(0, delta));
            long spent = Math.addExact(entry == null ? 0 : entry.spent, delta < 0 ? Math.negateExact(delta) : 0);
            changes.put(id, new long[]{gained, spent});
        }
        if (session.items.size() + newItems > MAX_ITEMS) throw new IllegalStateException("Item limit reached. Start a new profit session.");
        for (Map.Entry<Integer,long[]> change : changes.entrySet())
        {
            int id = change.getKey();
            ProfitState.Entry entry = session.items.get(id);
            if (entry == null)
            {
                entry = new ProfitState.Entry();
                entry.quote = (current.containsKey(id) ? current.get(id) : baseline.get(id)).quote;
                session.items.put(id, entry);
            }
            entry.gained = change.getValue()[0]; entry.spent = change.getValue()[1];
        }
        baseline = new HashMap<>(current);
        return !changes.isEmpty();
    }

    public static BigDecimal checkedPrice(String input)
    {
        BigDecimal value;
        try
        {
            if (input.length() > 64) throw new IllegalArgumentException();
            value = new BigDecimal(input.trim());
        }
        catch (RuntimeException ex) { throw new IllegalArgumentException("Enter a numeric GP amount."); }
        if (value.scale() < -12 || value.scale() > 64 || value.abs().compareTo(MAX_PRICE) > 0 || Math.max(0,value.stripTrailingZeros().scale()) > 2)
            throw new IllegalArgumentException("Use up to two decimal places and an amount below 1 trillion GP.");
        return value;
    }

    public static void validate(ProfitState state)
    {
        if (state == null || state.version != 1 || state.ironBasis == null || state.ironBasis == ProfitBasis.GE)
            throw new IllegalArgumentException("Unsupported profit data.");
        validate(state.session);
        if (state.previous != null) validate(state.previous);
    }
    private static void validate(ProfitState.Session session)
    {
        if (session == null || session.id == null || session.id.isEmpty() || session.startedAt < 0 || session.elapsedMillis < 0
            || session.items == null || session.items.size() > MAX_ITEMS || session.adjustments == null || session.adjustments.size() > MAX_ADJUSTMENTS)
            throw new IllegalArgumentException("Invalid profit session.");
        for (Map.Entry<Integer,ProfitState.Entry> row : session.items.entrySet())
        {
            ProfitState.Entry e = row.getValue();
            if (e == null || e.quote == null || e.gained < 0 || e.spent < 0 || e.overrides == null)
                throw new IllegalArgumentException("Invalid profit item.");
            ProfitState.Quote q = e.quote;
            if (row.getKey() == null || row.getKey() != q.id || q.id < 0 || q.name == null || q.name.length() > 120
                || q.unit == null || q.divisor < 1 || q.divisor > 6 || q.ge < 0 || q.highAlch < 0 || q.shop < 0)
                throw new IllegalArgumentException("Invalid saved item price.");
            for (Map.Entry<ProfitBasis,BigDecimal> price : e.overrides.entrySet())
                if (price.getKey() == null || price.getValue() == null || checkedPrice(price.getValue().toString()).signum() < 0)
                    throw new IllegalArgumentException("Invalid saved custom price.");
        }
        Set<String> ids = new HashSet<>();
        for (ProfitState.Adjustment a : session.adjustments)
            if (a == null || a.id == null || !ids.add(a.id) || a.note == null || a.note.length() > 80 || a.amount == null)
                throw new IllegalArgumentException("Invalid profit adjustment.");
            else checkedPrice(a.amount.toString());
    }
}

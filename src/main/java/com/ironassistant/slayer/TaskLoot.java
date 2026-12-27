package com.ironassistant.slayer;

import com.ironassistant.profit.ProfitBasis;
import com.ironassistant.profit.ProfitPrices;
import com.ironassistant.profit.ProfitState;
import java.math.BigDecimal;
import java.util.*;
import net.runelite.client.game.ItemStack;

/** A single assignment's NPC drops. Independent of the carried-item ledger. */
public final class TaskLoot
{
    private static final int MAX_TYPES = 256;
    private final String name;
    private final ProfitBasis basis;
    private final Map<Integer, Row> items = new LinkedHashMap<>();
    private boolean incomplete;
    private boolean usedNpcReport;
    private transient View cached;

    TaskLoot(String name, ProfitBasis basis)
    {
        this.name = name;
        this.basis = basis;
    }

    public static final class Row
    {
        public final String name;
        public final long quantity;
        public final Long each;

        Row(String name, long quantity, Long each)
        {
            this.name = name;
            this.quantity = quantity;
            this.each = each;
        }

        public BigDecimal value()
        {
            return each == null ? BigDecimal.ZERO : BigDecimal.valueOf(each).multiply(BigDecimal.valueOf(quantity));
        }
    }

    public static final class View
    {
        public final String name;
        public final ProfitBasis basis;
        public final List<Row> rows;
        public final BigDecimal value;
        public final int unpriced;
        public final boolean incomplete;
        public final boolean usedNpcReport;

        private View(TaskLoot loot)
        {
            name = loot.name;
            basis = loot.basis;
            incomplete = loot.incomplete;
            usedNpcReport = loot.usedNpcReport;
            List<Row> ordered = new ArrayList<>(loot.items.values());
            ordered.sort(Comparator.comparing(Row::value).reversed().thenComparing(r -> r.name));
            rows = Collections.unmodifiableList(ordered);
            value = ordered.stream().map(Row::value).reduce(BigDecimal.ZERO, BigDecimal::add);
            unpriced = (int) ordered.stream().filter(r -> r.each == null).count();
        }
    }

    View view()
    {
        if (cached == null) cached = new View(this);
        return cached;
    }

    // Resolve on the client thread. Only compact, detached rows are persisted.
    void add(Collection<ItemStack> stacks, ProfitPrices prices, boolean server)
    {
        usedNpcReport |= !server;
        for (ItemStack stack : stacks)
        {
            if (stack == null || stack.getId() <= 0 || stack.getQuantity() <= 0) continue;
            ProfitState.Quote quote;
            try
            {
                quote = prices.dropQuote(stack.getId());
            }
            catch (RuntimeException unavailable)
            {
                // Retain the item and count even if the price service is unavailable.
                quote = null;
            }
            try
            {
                int id = quote == null ? stack.getId() : quote.id;
                Row old = items.get(id);
                if (old == null && items.size() >= MAX_TYPES)
                {
                    incomplete = true;
                    continue;
                }
                Long price = old == null ? null : old.each;
                if (price == null && quote != null && quote.known(basis))
                    price = quote.unitPrice(basis).longValueExact();
                String label = quote != null ? quote.name : old == null ? "Item #" + id : old.name;
                long quantity = Math.addExact(old == null ? 0 : old.quantity, stack.getQuantity());
                items.put(id, new Row(label, quantity, price));
            }
            catch (ArithmeticException ex)
            {
                incomplete = true;
            }
        }
        cached = null;
    }
}

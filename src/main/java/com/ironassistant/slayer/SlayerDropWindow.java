package com.ironassistant.slayer;

import com.ironassistant.profit.ProfitPrices;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.runelite.client.game.ItemStack;

/** Pairs the server and NPC-death reports for an assignment on the client thread. */
final class SlayerDropWindow
{
    private static final int CREDIT_TICKS = 6;
    private static final int FALLBACK_DELAY = 3;
    private final ArrayDeque<Report> reports = new ArrayDeque<>();
    private int creditTicks;
    private int creditNumber;

    private static final class Report
    {
        final String source;
        final boolean server;
        final List<ItemStack> items;
        final ProfitPrices prices;
        int age, creditNumber;
        boolean credited, recorded, paired;

        Report(String source, boolean server, Collection<ItemStack> items, ProfitPrices prices)
        {
            this.source = source;
            this.server = server;
            this.items = new ArrayList<>(items); // LootManager clears the collection after posting.
            this.prices = prices;
        }

        boolean record(TaskLoot loot, boolean closing)
        {
            if (!credited || recorded || (!server && !closing && age < FALLBACK_DELAY)) return false;
            loot.add(items, prices, server);
            recorded = true;
            return true;
        }
    }

    boolean report(String source, boolean server, Collection<ItemStack> items, ProfitPrices prices, TaskLoot loot)
    {
        // Match opposite feeds one-to-one. Never coalesce two kills from the same feed,
        // even when they share a tick and identical drops. Server items take precedence:
        // e.g. a buried bone or a drop sent directly to the inventory can differ.
        Report next = new Report(source, server, items, prices);
        next.credited = creditTicks > 0;
        next.creditNumber = creditNumber;
        Report match = null;
        for (Report other : reports)
        {
            if (other.server == server || other.paired || !other.source.equals(source)) continue;
            // A fresh kill can drop exactly the same items as the previous one.
            // Allow adjacent callbacks to straddle one update of the Slayer counter.
            if (other.creditNumber != creditNumber && other.age > 1) continue;
            if (other.age <= FALLBACK_DELAY && (match == null || other.age < match.age))
                match = other;
            if (other.items.equals(next.items)) { match = other; break; }
        }
        if (match != null)
        {
            match.paired = true;
            if (!server || match.recorded) return false;
            next.credited |= match.credited;
            next.paired = true;
            reports.remove(match);
        }
        if (reports.size() >= 128) reports.removeFirst();
        reports.addLast(next);
        return next.record(loot, false);
    }

    boolean tick(boolean credit, TaskLoot loot)
    {
        if (credit) creditNumber++;
        creditTicks = credit ? CREDIT_TICKS : Math.max(0, creditTicks - 1);
        boolean changed = false;
        for (var it = reports.iterator(); it.hasNext(); )
        {
            Report report = it.next();
            report.age++;
            if (credit && !report.credited)
            {
                report.credited = true;
                report.creditNumber = creditNumber;
            }
            changed |= report.record(loot, false);
            if (report.age >= CREDIT_TICKS || (report.recorded && report.paired)) it.remove();
        }
        return changed;
    }

    // A bank trip, pause or switch must not lose a kill already credited while
    // waiting for a second report. Never carry an uncredited event across a boundary.
    boolean close(TaskLoot loot)
    {
        boolean changed = false;
        if (loot != null)
        {
            for (Report report : reports) changed |= report.record(loot, true);
        }
        reports.clear();
        creditTicks = creditNumber = 0;
        return changed;
    }
}

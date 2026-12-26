package com.ironassistant.profit;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.*;

/** Detached presentation data; rendering never touches the client or price service. */
public final class ProfitView
{
    public static final ProfitView EMPTY = new ProfitView(null, new ProfitState(), false, "Log in to start tracking.");
    public static final class Row
    {
        public final int id;
        public final String name, unit;
        public final long gained, spent, quantity;
        public final BigDecimal unitPrice, net;
        public final boolean known, custom;
        Row(ProfitState.Entry e, ProfitBasis basis)
        {
            id = e.quote.id; name = e.quote.name; unit = e.quote.unit;
            gained = e.gained; spent = e.spent; quantity = gained - spent;
            known = e.known(basis); custom = e.overrides.containsKey(basis);
            unitPrice = e.price(basis);
            net = known ? unitPrice.multiply(BigDecimal.valueOf(quantity)) : BigDecimal.ZERO;
        }
    }
    public static final class Adjustment
    {
        public final String id, note;
        public final BigDecimal amount;
        Adjustment(ProfitState.Adjustment a) { id = a.id; note = a.note; amount = a.amount; }
    }
    public final String profile, sessionId, status;
    public final boolean running, started, overlay, ironman, canUndo, needsRecovery;
    public final ProfitBasis basis, ironBasis;
    public final long elapsedMillis;
    public final BigDecimal gained, spent, net, perHour;
    public final int unknownItems;
    public final List<Row> rows;
    public final List<Adjustment> adjustments;

    public ProfitView(String profile, ProfitState state, boolean running, String status)
    {
        this(profile, state, running, status, false, null);
    }

    ProfitView(String profile, ProfitState state, boolean running, String status, boolean needsRecovery, ProfitView unchanged)
    {
        this.needsRecovery = needsRecovery;
        this.profile = profile; sessionId = state.session.id; this.running = running; this.status = status;
        started = state.session.startedAt > 0; overlay = state.overlay; ironman = state.ironman;
        basis = state.basis(); ironBasis = state.ironBasis; canUndo = state.previous != null;
        elapsedMillis = state.session.elapsedMillis;
        // Only the clock and status changed. Reuse the immutable item and adjustment rows.
        if (unchanged != null)
        {
            gained = unchanged.gained; spent = unchanged.spent; net = unchanged.net;
            unknownItems = unchanged.unknownItems; rows = unchanged.rows; adjustments = unchanged.adjustments;
            perHour = hourly(net, elapsedMillis);
            return;
        }
        BigDecimal incoming = BigDecimal.ZERO, outgoing = BigDecimal.ZERO;
        int unknown = 0;
        List<Row> items = new ArrayList<>();
        for (ProfitState.Entry e : state.session.items.values())
        {
            Row row = new Row(e, basis); items.add(row);
            if (!row.known) { if (row.quantity != 0) unknown++; continue; }
            incoming = incoming.add(row.unitPrice.multiply(BigDecimal.valueOf(row.gained)));
            outgoing = outgoing.add(row.unitPrice.multiply(BigDecimal.valueOf(row.spent)));
        }
        List<Adjustment> manual = new ArrayList<>();
        for (ProfitState.Adjustment a : state.session.adjustments)
        {
            manual.add(new Adjustment(a));
            if (a.amount.signum() >= 0) incoming = incoming.add(a.amount); else outgoing = outgoing.subtract(a.amount);
        }
        gained = incoming; spent = outgoing; net = incoming.subtract(outgoing); unknownItems = unknown;
        perHour = hourly(net, elapsedMillis);
        items.sort(Comparator.<Row,BigDecimal>comparing(r -> r.net.abs()).reversed().thenComparing(r -> r.name));
        rows = Collections.unmodifiableList(items); adjustments = Collections.unmodifiableList(manual);
    }
    private static BigDecimal hourly(BigDecimal net, long elapsedMillis)
    {
        return elapsedMillis < 1000 ? BigDecimal.ZERO : net.multiply(BigDecimal.valueOf(3_600_000))
            .divide(BigDecimal.valueOf(elapsedMillis), 2, RoundingMode.HALF_UP);
    }
    public String modeLabel() { return ironman ? "Ironman · " + basis.label : basis.label; }
    public static String gp(BigDecimal amount)
    { return NumberFormat.getIntegerInstance(Locale.US).format(amount.setScale(0, RoundingMode.HALF_UP)); }
    public static String signed(BigDecimal amount) { return (amount.signum() > 0 ? "+" : "") + gp(amount); }
    public static String price(BigDecimal amount) { return amount.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString(); }
    public static String compact(BigDecimal amount)
    {
        BigDecimal absolute = amount.abs(); String suffix = ""; BigDecimal divisor = BigDecimal.ONE;
        if (absolute.compareTo(new BigDecimal("1000000000")) >= 0) { suffix = "B"; divisor = new BigDecimal("1000000000"); }
        else if (absolute.compareTo(new BigDecimal("1000000")) >= 0) { suffix = "M"; divisor = new BigDecimal("1000000"); }
        else if (absolute.compareTo(new BigDecimal("10000")) >= 0) { suffix = "K"; divisor = new BigDecimal("1000"); }
        return suffix.isEmpty() ? signed(amount) : (amount.signum() > 0 ? "+" : "") + amount.divide(divisor, 2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + suffix;
    }
    public String duration()
    {
        long seconds = elapsedMillis / 1000;
        return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }
}

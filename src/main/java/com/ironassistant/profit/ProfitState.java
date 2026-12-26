package com.ironassistant.profit;

import java.math.BigDecimal;
import java.util.*;

/** Profile-local data. Runtime baselines and running status are deliberately never saved. */
public final class ProfitState
{
    public int version = 1;
    public boolean ironman = true;
    public boolean overlay = true;
    public ProfitBasis ironBasis = ProfitBasis.HIGH_ALCH;
    public Session session = new Session();
    public Session previous;
    public ProfitBasis basis() { return ironman ? ironBasis : ProfitBasis.GE; }

    public static final class Session
    {
        public String id = UUID.randomUUID().toString();
        public long startedAt, elapsedMillis;
        public Map<Integer, Entry> items = new LinkedHashMap<>();
        public List<Adjustment> adjustments = new ArrayList<>();
    }
    public static final class Quote
    {
        public int id;
        public String name, unit = "item";
        public long ge, highAlch, shop;
        public int divisor = 1;
        public boolean cashValueKnown;
        public BigDecimal unitPrice(ProfitBasis basis)
        {
            long value = basis == ProfitBasis.GE ? ge : basis == ProfitBasis.HIGH_ALCH ? highAlch : shop;
            return BigDecimal.valueOf(value).divide(BigDecimal.valueOf(divisor), 4, java.math.RoundingMode.HALF_UP);
        }
        public boolean known(ProfitBasis basis) { return basis == ProfitBasis.GE ? ge > 0 : cashValueKnown; }
    }
    public static final class Entry
    {
        public Quote quote;
        public long gained, spent;
        public Map<ProfitBasis, BigDecimal> overrides = new EnumMap<>(ProfitBasis.class);
        public BigDecimal price(ProfitBasis basis) { return overrides.getOrDefault(basis, quote.unitPrice(basis)); }
        public boolean known(ProfitBasis basis) { return overrides.containsKey(basis) || quote.known(basis); }
    }
    public static final class Adjustment
    {
        public String id = UUID.randomUUID().toString();
        public String note;
        public BigDecimal amount;
    }
}

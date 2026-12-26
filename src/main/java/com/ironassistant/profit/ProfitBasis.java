package com.ironassistant.profit;

public enum ProfitBasis
{
    GE("GE guide"), HIGH_ALCH("High Alch"), SHOP("Shop estimate");
    public final String label;
    ProfitBasis(String label) { this.label = label; }
    @Override public String toString() { return label; }
}

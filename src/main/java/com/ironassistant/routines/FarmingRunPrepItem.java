package com.ironassistant.routines;

/** One informational supply line for a Smart Farming run. */
public final class FarmingRunPrepItem
{
    private final String name;
    private final String matcher;
    private final int needed;
    private final int available;
    private final boolean required;
    private final String note;

    public FarmingRunPrepItem(String name, String matcher, int needed, int available, boolean required, String note)
    {
        this.name = name == null ? "" : name;
        this.matcher = matcher == null ? this.name : matcher;
        this.needed = Math.max(0, needed);
        this.available = Math.max(0, available);
        this.required = required;
        this.note = note == null ? "" : note;
    }

    public String getName() { return name; }
    public String getMatcher() { return matcher; }
    public int getNeeded() { return needed; }
    public int getAvailable() { return available; }
    public boolean isRequired() { return required; }
    public String getNote() { return note; }
    public boolean isReady() { return needed <= 0 ? available > 0 : available >= needed; }
}

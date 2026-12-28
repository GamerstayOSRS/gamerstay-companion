package com.ironassistant.tasks;

/** A bank-aware equipment or supply recommendation shown on task detail pages. */
@lombok.Getter
public class GearSuggestion
{
    private final String slot;
    private final String item;
    private final String reason;
    private final boolean owned;
    private final boolean required;

    public GearSuggestion(String slot, String item, String reason, boolean owned, boolean required)
    {
        this.slot = slot;
        this.item = item;
        this.reason = reason;
        this.owned = owned;
        this.required = required;
    }
}

package com.ironassistant.tasks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One owned, level-checked Slayer setup for a combat style. */
@lombok.Getter
public final class CombatLoadout
{
    private final String id;
    private final String label;
    private final String style;
    private final List<GearSuggestion> gear;
    private final String readiness;
    private final String advice;

    public CombatLoadout(String id, String label, String style, List<GearSuggestion> gear)
    {
        this(id, label, style, gear, "Estimate · verify spell, charges and supplies");
    }

    public CombatLoadout(String id, String label, String style, List<GearSuggestion> gear, String readiness)
    {
        this(id, label, style, gear, readiness, "");
    }

    public CombatLoadout(String id, String label, String style, List<GearSuggestion> gear, String readiness, String advice)
    {
        this.advice = advice;
        this.id = id;
        this.label = label;
        this.style = style;
        this.gear = Collections.unmodifiableList(new ArrayList<>(gear));
        this.readiness = readiness;
    }

    @Override
    public String toString()
    {
        return label;
    }
}

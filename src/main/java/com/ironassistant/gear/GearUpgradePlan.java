package com.ironassistant.gear;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class GearUpgradePlan
{
    private final GearStyle style;
    private final List<GearUpgrade> equipNow;
    private final List<GearUpgrade> nextTargets;
    private final List<GearUpgrade> later;
    private final String status;

    public GearUpgradePlan(GearStyle style, List<GearUpgrade> equipNow,
                           List<GearUpgrade> nextTargets, List<GearUpgrade> later,
                           String status)
    {
        this.style = style == null ? GearStyle.MELEE : style;
        this.equipNow = immutable(equipNow);
        this.nextTargets = immutable(nextTargets);
        this.later = immutable(later);
        this.status = status == null ? "" : status;
    }

    public static GearUpgradePlan empty(GearStyle style, String status)
    {
        return new GearUpgradePlan(style, Collections.emptyList(), Collections.emptyList(),
            Collections.emptyList(), status);
    }

    public GearStyle getStyle() { return style; }
    public List<GearUpgrade> getEquipNow() { return equipNow; }
    public List<GearUpgrade> getNextTargets() { return nextTargets; }
    public List<GearUpgrade> getLater() { return later; }
    public String getStatus() { return status; }

    private static List<GearUpgrade> immutable(List<GearUpgrade> value)
    {
        return value == null ? Collections.emptyList()
            : Collections.unmodifiableList(new ArrayList<>(value));
    }
}

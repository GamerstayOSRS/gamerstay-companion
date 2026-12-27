package com.ironassistant.gear;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One curated Ironman gear upgrade suggestion. */
@lombok.EqualsAndHashCode
public class GearUpgrade
{
    public enum State
    {
        EQUIP_NOW,
        NEXT_TARGET,
        LATER,
        OWNED_LOCKED,
        PATH_COMPLETE
    }

    private final String slot;
    private final String currentItem;
    private final String targetItem;
    private final String itemMatcher;
    private final String reason;
    private final String requirement;
    private final String source;
    private final String wikiUrl;
    private final State state;
    private final int score;
    private final List<String> blockers;
    private final boolean comparisonUncertain;

    public GearUpgrade(String slot, String currentItem, String targetItem, String itemMatcher,
                       String reason, String requirement, String source, String wikiUrl,
                       State state, int score, List<String> blockers, boolean comparisonUncertain)
    {
        this.slot = slot == null ? "Upgrade" : slot;
        this.currentItem = currentItem == null ? "" : currentItem;
        this.targetItem = targetItem == null ? "" : targetItem;
        this.itemMatcher = itemMatcher == null ? "" : itemMatcher;
        this.reason = reason == null ? "" : reason;
        this.requirement = requirement == null ? "" : requirement;
        this.source = source == null ? "" : source;
        this.wikiUrl = wikiUrl == null ? "" : wikiUrl;
        this.state = state == null ? State.NEXT_TARGET : state;
        this.score = score;
        this.blockers = blockers == null
            ? Collections.emptyList()
            : Collections.unmodifiableList(new ArrayList<>(blockers));
        this.comparisonUncertain = comparisonUncertain;
    }

    public String getSlot() { return slot; }
    public String getCurrentItem() { return currentItem; }
    public String getTargetItem() { return targetItem; }
    public String getItemMatcher() { return itemMatcher; }
    public String getReason() { return reason; }
    public String getRequirement() { return requirement; }
    public String getSource() { return source; }
    public String getWikiUrl() { return wikiUrl; }
    public State getState() { return state; }
    public int getScore() { return score; }
    public List<String> getBlockers() { return blockers; }
    public boolean isComparisonUncertain() { return comparisonUncertain; }

    public boolean isReady()
    {
        return blockers.isEmpty();
    }

    public boolean matchesOwnedItem(int itemId, String name)
    {
        if (state != State.EQUIP_NOW || itemMatcher.isEmpty()) return false;
        String item = GearUpgradeService.normalize(name);
        String matcher = GearUpgradeService.normalize(itemMatcher);
        if ("Weapon".equals(slot))
        {
            return itemId != net.runelite.api.gameval.ItemID.BROKENIBANSTAFF && item.equals(matcher);
        }
        return item.contains(matcher);
    }
}

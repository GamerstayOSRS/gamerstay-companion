package com.ironassistant.questitems;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class QuestItemAdvice
{
    private final QuestItemAdviceType type;
    private final String itemName;
    private final int owned;
    private final int target;
    private final List<Integer> itemIds;
    private final List<String> quests;
    private final String reason;
    private final String source;
    private final String wikiUrl;

    public QuestItemAdvice(QuestItemAdviceType type, String itemName, int owned, int target,
                           List<Integer> itemIds, List<String> quests, String reason,
                           String source, String wikiUrl)
    {
        this.type = type;
        this.itemName = itemName == null ? "Unknown item" : itemName;
        this.owned = Math.max(0, owned);
        this.target = Math.max(0, target);
        this.itemIds = itemIds == null ? Collections.emptyList()
            : Collections.unmodifiableList(new ArrayList<>(itemIds));
        this.quests = quests == null ? Collections.emptyList()
            : Collections.unmodifiableList(new ArrayList<>(quests));
        this.reason = reason == null ? "" : reason;
        this.source = source == null ? "" : source;
        this.wikiUrl = wikiUrl;
    }

    public QuestItemAdviceType getType() { return type; }
    public String getItemName() { return itemName; }
    public int getOwned() { return owned; }
    public int getTarget() { return target; }
    public int getMissing() { return Math.max(0, target - owned); }
    public List<Integer> getItemIds() { return itemIds; }
    public List<String> getQuests() { return quests; }
    public String getReason() { return reason; }
    public String getSource() { return source; }
    public String getWikiUrl() { return wikiUrl; }
}

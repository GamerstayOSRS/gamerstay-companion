package com.ironassistant.questitems;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class QuestItemPlan
{
    private final boolean catalogueAvailable;
    private final List<QuestItemAdvice> checks;
    private final String sourceStatus;
    private final List<String> nextGuideSteps;
    private final List<QuestItemAdvice> keep;
    private final List<QuestItemAdvice> grabSoon;
    private final List<QuestItemAdvice> missingLater;
    private final List<QuestItemAdvice> stockpile;
    private final List<QuestItemAdvice> noKnownUse;
    private final List<QuestItemAdvice> reviewRemove;
    private final int futureRequirementCount;

    public QuestItemPlan(boolean catalogueAvailable, String sourceStatus,
                         List<String> nextGuideSteps, List<QuestItemAdvice> keep,
                         List<QuestItemAdvice> grabSoon, List<QuestItemAdvice> missingLater,
                         List<QuestItemAdvice> stockpile, List<QuestItemAdvice> noKnownUse,
                         List<QuestItemAdvice> reviewRemove, List<QuestItemAdvice> checks, int futureRequirementCount)
    {
        this.catalogueAvailable = catalogueAvailable;
        this.checks = immutableAdvice(checks);
        this.sourceStatus = sourceStatus == null ? "" : sourceStatus;
        this.nextGuideSteps = immutable(nextGuideSteps);
        this.keep = immutableAdvice(keep);
        this.grabSoon = immutableAdvice(grabSoon);
        this.missingLater = immutableAdvice(missingLater);
        this.stockpile = immutableAdvice(stockpile);
        this.noKnownUse = immutableAdvice(noKnownUse);
        this.reviewRemove = immutableAdvice(reviewRemove);
        this.futureRequirementCount = Math.max(0, futureRequirementCount);
    }

    public static QuestItemPlan empty(String status)
    {
        return new QuestItemPlan(false, status, Collections.emptyList(), Collections.emptyList(),
            Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
            Collections.emptyList(), Collections.emptyList(), 0);
    }

    private static List<String> immutable(List<String> values)
    {
        return values == null ? Collections.emptyList()
            : Collections.unmodifiableList(new ArrayList<>(values));
    }

    private static List<QuestItemAdvice> immutableAdvice(List<QuestItemAdvice> values)
    {
        return values == null ? Collections.emptyList()
            : Collections.unmodifiableList(new ArrayList<>(values));
    }

    public boolean isCatalogueAvailable() { return catalogueAvailable; }
    public List<QuestItemAdvice> getChecks() { return checks; }
    public String getSourceStatus() { return sourceStatus; }
    public List<String> getNextGuideSteps() { return nextGuideSteps; }
    public List<QuestItemAdvice> getKeep() { return keep; }
    public List<QuestItemAdvice> getGrabSoon() { return grabSoon; }
    public List<QuestItemAdvice> getMissingLater() { return missingLater; }
    public List<QuestItemAdvice> getStockpile() { return stockpile; }
    public List<QuestItemAdvice> getNoKnownUse() { return noKnownUse; }
    public List<QuestItemAdvice> getReviewRemove() { return reviewRemove; }
    public int getFutureRequirementCount() { return futureRequirementCount; }
}

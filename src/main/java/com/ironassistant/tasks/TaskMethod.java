package com.ironassistant.tasks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.runelite.api.coords.WorldPoint;

/**
 * One concrete way to complete a recommendation. Methods are deliberately
 * authored rather than generated at runtime so beginner instructions remain
 * predictable and reviewable.
 */
public class TaskMethod
{
    private final String id;
    private final String title;
    private final String summary;
    private final String goodFor;
    private final String wikiUrl;
    private final WorldPoint destination;
    private final String destinationLabel;
    private final List<String> steps;
    private final List<String> itemMatchers;
    private final List<String> itemHints;

    private TaskMethod(Builder b)
    {
        id = b.id;
        title = b.title;
        summary = b.summary;
        goodFor = b.goodFor;
        wikiUrl = b.wikiUrl;
        destination = b.destination;
        destinationLabel = b.destinationLabel;
        steps = Collections.unmodifiableList(new ArrayList<>(b.steps));
        itemMatchers = Collections.unmodifiableList(new ArrayList<>(b.itemMatchers));
        itemHints = Collections.unmodifiableList(new ArrayList<>(b.itemHints));
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getSummary() { return summary; }
    public String getGoodFor() { return goodFor; }
    public String getWikiUrl() { return wikiUrl; }
    public WorldPoint getDestination() { return destination; }
    public String getDestinationLabel() { return destinationLabel; }
    public List<String> getSteps() { return steps; }
    public List<String> getItemMatchers() { return itemMatchers; }
    public List<String> getItemHints() { return itemHints; }

    @Override
    public String toString()
    {
        return title;
    }

    public static Builder builder(String id, String title)
    {
        return new Builder(id, title);
    }

    public static class Builder
    {
        private final String id;
        private final String title;
        private String summary = "";
        private String goodFor = "";
        private String wikiUrl;
        private WorldPoint destination;
        private String destinationLabel;
        private final List<String> steps = new ArrayList<>();
        private final List<String> itemMatchers = new ArrayList<>();
        private final List<String> itemHints = new ArrayList<>();

        private Builder(String id, String title)
        {
            this.id = id;
            this.title = title;
        }

        public Builder summary(String value) { summary = value; return this; }
        public Builder goodFor(String value) { goodFor = value; return this; }
        public Builder wiki(String value) { wikiUrl = value; return this; }
        public Builder destination(WorldPoint point, String label) { destination = point; destinationLabel = label; return this; }
        public Builder steps(String... values) { steps.addAll(Arrays.asList(values)); return this; }
        public Builder items(String... values) { itemMatchers.addAll(Arrays.asList(values)); return this; }
        public Builder itemHints(String... values) { itemHints.addAll(Arrays.asList(values)); return this; }
        public TaskMethod build() { return new TaskMethod(this); }
    }
}

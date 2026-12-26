package com.ironassistant;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup("ironassistant")
public interface IronAssistantConfig extends Config
{
    @ConfigItem(keyName = "roadmapHideCompleted", name = "Hide completed roadmap quests",
        description = "Hide completed quests in the roadmap picker and saved goal display.", hidden = true)
    default boolean roadmapHideCompleted() { return true; }

    @ConfigItem(
        keyName = "lookupOfficialHiscores",
        name = "Refresh boss KC",
        description = "Send your character name to OSRS Hiscores through RuneLite when a plan loads or refreshes.",
        position = 1
    )
    default boolean lookupOfficialHiscores()
    {
        return false;
    }

    @ConfigItem(
        keyName = "useShortestPath",
        name = "Use Shortest Path",
        description = "Send Guide destinations to the Shortest Path plugin so it can draw the route.",
        position = 2
    )
    default boolean useShortestPath()
    {
        return true;
    }

    @ConfigItem(
        keyName = "highlightTaskItems",
        name = "Highlight task items",
        description = "Highlight useful items in your bank, inventory, and equipment for the selected task.",
        position = 3
    )
    default boolean highlightTaskItems()
    {
        return true;
    }

    @ConfigItem(
        keyName = "showWorldMapMarker",
        name = "World map destination",
        description = "Add a Gamerstay Companion marker to the world map for the guided task.",
        position = 4
    )
    default boolean showWorldMapMarker()
    {
        return true;
    }

    @ConfigItem(
        keyName = "showSceneDestination",
        name = "Highlight destination tile",
        description = "When the guided destination is loaded in your scene, highlight its tile.",
        position = 5
    )
    default boolean showSceneDestination()
    {
        return true;
    }

    @ConfigItem(
        keyName = "birdhouseReadyAlert",
        name = "Birdhouse ready alert",
        description = "Send one RuneLite notification when the last tracked birdhouse is ready.",
        position = 9
    )
    default boolean birdhouseReadyAlert()
    {
        return true;
    }

    @ConfigItem(
        keyName = "showFarmingRunOverlay",
        name = "Farming run overlay",
        description = "Show a small movable on-screen panel with the current Smart Farming stop and what to do there.",
        position = 11
    )
    default boolean showFarmingRunOverlay()
    {
        return true;
    }

    @ConfigItem(
        keyName = "autoAdvanceFarmingRoute",
        name = "Auto-advance farming route",
        description = "When RuneLite Time Tracking sees the current farming patch has been handled, automatically send the next stop to Shortest Path.",
        position = 12
    )
    default boolean autoAdvanceFarmingRoute()
    {
        return true;
    }

    @ConfigItem(
        keyName = "showSessionTimerOverlay",
        name = "Session timer overlay",
        description = "Show the current session task and remaining time. Right-click for Pause, Finish, and +5 min.",
        position = 13
    )
    default boolean showSessionTimerOverlay() { return true; }

    @ConfigItem(
        keyName = "sessionTimeAlert",
        name = "Session time reached alert",
        description = "Send one RuneLite notification when a session task's time budget reaches zero.",
        position = 14
    )
    default boolean sessionTimeAlert() { return true; }
}

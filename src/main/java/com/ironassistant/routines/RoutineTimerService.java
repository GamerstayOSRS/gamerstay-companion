package com.ironassistant.routines;

import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;
import lombok.extern.slf4j.Slf4j;

/**
 * Keeps lightweight Gamerstay Assistant routine timers. Birdhouse planting is read
 * from RuneLite's default Time Tracking configuration. Farming timers are
 * explicit one-click timers so we do not guess patch/crop state.
 */
@Slf4j
@Singleton
public class RoutineTimerService
{
    public static final String GROUP = "ironassistant";
    private static final String TIME_TRACKING_GROUP = "timetracking";
    private static final String BIRD_READY = "routineBirdReadyAt";
    private static final String HERB_READY = "routineHerbReadyAt";
    private static final String TREE_READY = "routineTreeReadyAt";
    private static final String TREE_LABEL = "routineTreeLabel";
    private static final long BIRDHOUSE_MILLIS = 50L * 60L * 1000L;
    private static final long HERB_MILLIS = 80L * 60L * 1000L;

    private final ConfigManager configManager;
    private final RoutineTimerState state = new RoutineTimerState();

    @Inject
    public RoutineTimerService(ConfigManager configManager)
    {
        this.configManager = configManager;
    }

    public synchronized void load()
    {
        state.birdhouseReadyAtMillis = readLong(BIRD_READY);
        state.herbReadyAtMillis = readLong(HERB_READY);
        state.treeReadyAtMillis = readLong(TREE_READY);
        state.treeLabel = configManager.getRSProfileConfiguration(GROUP, TREE_LABEL);
        syncBirdhousesFromRuneLite();
    }

    /** Best-effort initial sync with the built-in Time Tracking plugin. */
    public synchronized boolean syncBirdhousesFromRuneLite()
    {
        String profile = configManager.getRSProfileKey();
        if (profile == null)
        {
            return false;
        }

        long newestReady = 0;
        try
        {
            List<String> keys = configManager.getRSProfileConfigurationKeys(TIME_TRACKING_GROUP, profile, "birdhouse");
            for (String key : keys)
            {
                String value = configManager.getRSProfileConfiguration(TIME_TRACKING_GROUP, key);
                long ready = parseBirdhouseReadyAt(value);
                if (ready > newestReady)
                {
                    newestReady = ready;
                }
            }
        }
        catch (RuntimeException ex)
        {
            log.debug("Unable to scan RuneLite Time Tracking birdhouse keys", ex);
        }

        if (newestReady > 0)
        {
            state.birdhouseReadyAtMillis = newestReady;
            configManager.setRSProfileConfiguration(GROUP, BIRD_READY, newestReady);
            return true;
        }
        return false;
    }

    public synchronized boolean onTimeTrackingChanged(String key, String newValue)
    {
        if (key == null || !key.toLowerCase().contains("birdhouse"))
        {
            return false;
        }
        long ready = parseBirdhouseReadyAt(newValue);
        if (ready <= 0)
        {
            return false;
        }

        // Time Tracking fires once for each house. Keep the newest planted one;
        // the run is ready when the last house finishes.
        if (ready >= state.birdhouseReadyAtMillis || state.birdhouseReadyAtMillis < System.currentTimeMillis())
        {
            state.birdhouseReadyAtMillis = ready;
            configManager.setRSProfileConfiguration(GROUP, BIRD_READY, ready);
            return true;
        }
        return false;
    }

    public synchronized void startHerbTimer()
    {
        state.herbReadyAtMillis = System.currentTimeMillis() + HERB_MILLIS;
        configManager.setRSProfileConfiguration(GROUP, HERB_READY, state.herbReadyAtMillis);
    }

    public synchronized void clearHerbTimer()
    {
        state.herbReadyAtMillis = 0;
        configManager.unsetRSProfileConfiguration(GROUP, HERB_READY);
    }

    public synchronized void startTreeTimer(TreeTimerOption option)
    {
        if (option == null)
        {
            return;
        }
        state.treeReadyAtMillis = System.currentTimeMillis() + option.getMinutes() * 60L * 1000L;
        state.treeLabel = option.getLabel();
        configManager.setRSProfileConfiguration(GROUP, TREE_READY, state.treeReadyAtMillis);
        configManager.setRSProfileConfiguration(GROUP, TREE_LABEL, state.treeLabel);
    }

    public synchronized void clearTreeTimer()
    {
        state.treeReadyAtMillis = 0;
        state.treeLabel = null;
        configManager.unsetRSProfileConfiguration(GROUP, TREE_READY);
        configManager.unsetRSProfileConfiguration(GROUP, TREE_LABEL);
    }

    public synchronized RoutineTimerState getState()
    {
        return state.copy();
    }

    private long readLong(String key)
    {
        String value = configManager.getRSProfileConfiguration(GROUP, key);
        if (value == null)
        {
            return 0;
        }
        try
        {
            return Long.parseLong(value);
        }
        catch (NumberFormatException ex)
        {
            return 0;
        }
    }

    private static long parseBirdhouseReadyAt(String value)
    {
        if (value == null || value.isEmpty())
        {
            return 0;
        }
        try
        {
            String[] parts = value.split(":");
            long plantedSeconds = Long.parseLong(parts.length >= 2 ? parts[1] : parts[0]);
            return plantedSeconds * 1000L + BIRDHOUSE_MILLIS;
        }
        catch (RuntimeException ex)
        {
            return 0;
        }
    }
}

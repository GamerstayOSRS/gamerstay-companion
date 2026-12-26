/*
 * Copyright (c) 2018 Abex
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *     list of conditions and the following disclaimer.
 *  2. Redistributions in binary form must reproduce the above copyright notice,
 *     this list of conditions and the following disclaimer in the documentation
 *     and/or other materials provided with the distribution.
 *
 *  THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 *  ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 *  WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 *  DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 *  ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 *  (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 *  LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 *  ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 *  (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 *  SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.ironassistant.routines.stored;

import com.ironassistant.routines.FarmingPatchSnapshot;

import java.time.Clock;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.WorldType;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.timetracking.SummaryState;
import net.runelite.client.plugins.timetracking.Tab;
import net.runelite.client.plugins.timetracking.TimeTrackingConfig;

/**
 * Reads saved Time Tracking records using an owned copy of the prediction model.
 * No plugin instances, injectors, event listeners, record writes or notifications.
 * Data/model source and BSD notices: RUNELITE-COMPATIBILITY.md.
 */
@Singleton
public class StoredFarmingTracker
{
    private final ConfigManager configManager;
    private final ItemManager itemManager;
    private final Client client;
    private final TimeTrackingConfig config;
    private final Clock clock;
    private final FarmingWorld farmingWorld = new FarmingWorld();
    private final Map<Tab, SummaryState> summaries = new EnumMap<>(Tab.class);
    private final Map<Tab, Long> completionTimes = new EnumMap<>(Tab.class);

    @Inject
    public StoredFarmingTracker(ConfigManager configManager, ItemManager itemManager, Client client)
    {
        this(configManager, itemManager, client, Clock.systemUTC());
    }

    StoredFarmingTracker(ConfigManager configManager, ItemManager itemManager, Client client, Clock clock)
    {
        this.configManager = configManager;
        this.itemManager = itemManager;
        this.client = client;
        this.config = configManager.getConfig(TimeTrackingConfig.class);
        this.clock = clock;
    }

    public StoredFarmingPanel createTabPanel(Tab tab, Supplier<String> contractName)
    {
        return new StoredFarmingPanel(this, itemManager, configManager, config,
            farmingWorld.getTabs().get(tab), contractName);
    }

    /** Read the same predictions as All patches without constructing Swing rows or loading sprites. */
    public java.util.List<FarmingPatchSnapshot> snapshots(Tab tab,
        java.util.function.BiFunction<Tab, String, net.runelite.api.coords.WorldPoint> destination)
    {
        java.util.List<FarmingPatchSnapshot> rows = new java.util.ArrayList<>();
        long now = clock.instant().getEpochSecond();
        for (FarmingPatch patch : farmingWorld.getTabs().getOrDefault(tab, java.util.Collections.emptySet()))
        {
            String title = patch.getRegion().getName();
            if (patch.getName() != null && !patch.getName().isEmpty()) title += " (" + patch.getName() + ")";
            PatchPrediction prediction = predictPatch(patch);
            CompostState compost = getCompostState(patch);
            String label = compost == null ? "" : compost.name().substring(0,1)
                + compost.name().substring(1).toLowerCase(java.util.Locale.ROOT);
            FarmingPatchSnapshot.State state = FarmingPatchSnapshot.State.UNKNOWN;
            String crop = "Unknown crop";
            long ready = 0;
            boolean checked=false;
            // Time Tracking models a vacant plot as growing weeds, including when auto-weed is on.
            if (prediction != null && prediction.getProduce()==Produce.WEEDS)
            {
                state=FarmingPatchSnapshot.State.EMPTY;
                crop=prediction.getStage()>0 ? "Weeds" : "Empty";
            }
            else if (prediction != null)
            {
                if (prediction.getProduce().getItemID() >= 0) crop = prediction.getProduce().getName();
                switch (prediction.getCropState())
                {
                    case HARVESTABLE:
                        checked=tab==Tab.TREE || tab==Tab.FRUIT_TREE;
                        state=FarmingPatchSnapshot.State.READY;
                        break;
                    case DISEASED: state = FarmingPatchSnapshot.State.DISEASED; break;
                    case DEAD: state = FarmingPatchSnapshot.State.DEAD; break;
                    case EMPTY: state = FarmingPatchSnapshot.State.EMPTY; break;
                    case FILLING: state = FarmingPatchSnapshot.State.OTHER; break;
                    case GROWING:
                        ready = prediction.getDoneEstimate();
                        state = ready > 0 && ready <= now ? FarmingPatchSnapshot.State.READY : FarmingPatchSnapshot.State.GROWING;
                        break;
                }
            }
            String estimate = ready > now ? "In " + ((ready - now + 59) / 60) + "m" : "";
            rows.add(new FarmingPatchSnapshot(tab, title, crop, estimate, state, destination.apply(tab, title), label, checked));
        }
        return java.util.Collections.unmodifiableList(rows);
    }

    private boolean isLeaguesWorld()
    {
        EnumSet<WorldType> types = client.getWorldType();
        return types != null && types.contains(WorldType.SEASONAL) && !types.contains(WorldType.DEADMAN);
    }

    CompostState getCompostState(FarmingPatch patch)
    {
        if (configManager.getRSProfileKey() == null) return null;
        return configManager.getRSProfileConfiguration(TimeTrackingConfig.CONFIG_GROUP,
            patch.configKey() + "." + TimeTrackingConfig.COMPOST, CompostState.class);
    }

    boolean getProtectedState(FarmingPatch patch)
    {
        return configManager.getRSProfileKey() != null && Boolean.TRUE.equals(
            configManager.getRSProfileConfiguration(TimeTrackingConfig.CONFIG_GROUP,
                patch.configKey() + "." + TimeTrackingConfig.PROTECTED, Boolean.class));
    }

    boolean isContractPatch(FarmingPatch patch, PatchPrediction prediction, String name)
    {
        if (prediction == null || name == null || name.isEmpty() || patch.getRegion().getRegionID() != 4922)
            return false;
        for (Produce produce : Produce.values())
        {
            if (produce.getName().equalsIgnoreCase(name) && produce.getPatchImplementation() == patch.getImplementation())
                return prediction.getProduce() == Produce.WEEDS || prediction.getProduce() == produce;
        }
        return false;
    }

	@Nullable
	public PatchPrediction predictPatch(FarmingPatch patch)
	{
		return predictPatch(patch, configManager.getRSProfileKey());
	}

	@Nullable
	public PatchPrediction predictPatch(FarmingPatch patch, String profile)
	{
		if (profile == null) return null;
		long unixNow = clock.instant().getEpochSecond();

		boolean autoweed = "1"
			.equals(configManager.getConfiguration(TimeTrackingConfig.CONFIG_GROUP, profile, TimeTrackingConfig.AUTOWEED));

		String key = patch.configKey();
		String storedValue = configManager.getConfiguration(TimeTrackingConfig.CONFIG_GROUP, profile, key);

		if (storedValue == null)
		{
			return null;
		}

		String[] parts = storedValue.split(":", -1);
		if (parts.length != 2) return null;
		final long unixTime;
		final int value;
		try
		{
			value = Integer.parseInt(parts[0]);
			unixTime = Long.parseLong(parts[1]);
		}
		catch (NumberFormatException ex)
		{
			return null;
		}
		if (unixTime <= 0 || unixTime > unixNow + 30) return null;

		PatchState state = patch.getImplementation().forVarbitValue(value);

		if (state == null)
		{
			return null;
		}

		int stage = state.getStage();
		int stages = state.getStages();
		int tickrate = state.getTickRate();

		// Farming ticks on leagues worlds are 1 minute instead of 5
		if (isLeaguesWorld())
		{
			tickrate = tickrate / 5;
		}

		if (autoweed && state.getProduce() == Produce.WEEDS)
		{
			stage = 0;
			stages = 1;
			tickrate = 0;
		}

		long doneEstimate = 0;
		if (tickrate > 0)
		{
			long tickNow = getTickTime(tickrate, 0, unixNow, profile);
			long tickTime = getTickTime(tickrate, 0, unixTime, profile);
			long delta = Math.max(0L, (tickNow - tickTime) / (tickrate * 60L));

			doneEstimate = getTickTime(tickrate, stages - 1 - stage, tickTime, profile);

			stage = (int) Math.min(stages - 1L, stage + delta);
			if (stage >= stages)
			{
				stage = stages - 1;
			}
		}

		return new PatchPrediction(
			state.getProduce(),
			state.getCropState(),
			doneEstimate,
			stage,
			stages
		);
	}

	public long getTickTime(int tickRate, int ticks)
	{
		return getTickTime(tickRate, ticks, clock.instant().getEpochSecond(), configManager.getRSProfileKey());
	}

	public long getTickTime(int tickRate, int ticks, long requestedTime, String profile)
	{
		Integer offsetPrecisionMins = configManager.getConfiguration(TimeTrackingConfig.CONFIG_GROUP, profile, TimeTrackingConfig.FARM_TICK_OFFSET_PRECISION, int.class);
		Integer offsetTimeMins = configManager.getConfiguration(TimeTrackingConfig.CONFIG_GROUP, profile, TimeTrackingConfig.FARM_TICK_OFFSET, int.class);

		//All offsets are negative but are stored as positive
		long calculatedOffsetTime = 0L;
		if (offsetPrecisionMins != null && offsetTimeMins != null && (offsetPrecisionMins >= tickRate || offsetPrecisionMins >= 40))
		{
			calculatedOffsetTime = (offsetTimeMins % tickRate) * 60;
		}

		//Calculate "now" as +offset seconds in the future so we calculate the correct ticks
		long unixNow = requestedTime + calculatedOffsetTime;

		//The time that the tick requested will happen
		long timeOfCurrentTick = (unixNow - (unixNow % (tickRate * 60)));
		long timeOfGoalTick = timeOfCurrentTick + (ticks * tickRate * 60);

		//Move ourselves back to real time
		return timeOfGoalTick - calculatedOffsetTime;
	}

	public void loadCompletionTimes()
	{
		summaries.clear();
		completionTimes.clear();
		updateCompletionTime();
	}

	public SummaryState getSummary(Tab patchType)
	{
		SummaryState summary = summaries.get(patchType);
		return summary == null ? SummaryState.UNKNOWN : summary;
	}

	/**
	 * Gets the overall completion time for the given patch type.
	 *
	 * @see #completionTimes
	 */
	public long getCompletionTime(Tab patchType)
	{
		Long completionTime = completionTimes.get(patchType);
		return completionTime == null ? -1 : completionTime;
	}

	/**
	 * Updates the overall completion time for the given patch type.
	 *
	 * @see #completionTimes
	 */
	private void updateCompletionTime()
	{
		for (Map.Entry<Tab, Set<FarmingPatch>> tab : farmingWorld.getTabs().entrySet())
		{
			long extremumCompletionTime = config.preferSoonest() ? Long.MAX_VALUE : 0;
			boolean allUnknown = true;
			boolean allEmpty = true;

			for (FarmingPatch patch : tab.getValue())
			{
				PatchPrediction prediction = predictPatch(patch);
				if (prediction == null || prediction.getProduce().getItemID() < 0)
				{
					continue; // unknown state
				}

				allUnknown = false;

				if (prediction.getProduce() != Produce.WEEDS
					&& prediction.getProduce() != Produce.SCARECROW
					&& prediction.getCropState() != CropState.EMPTY
					&& prediction.getCropState() != CropState.FILLING)
				{
					allEmpty = false;

					// update max duration if this patch takes longer to grow
					if (config.preferSoonest())
					{
						extremumCompletionTime = Math.min(extremumCompletionTime, prediction.getDoneEstimate());
					}
					else
					{
						extremumCompletionTime = Math.max(extremumCompletionTime, prediction.getDoneEstimate());
					}

				}
			}

			final SummaryState state;
			final long completionTime;

			if (allUnknown)
			{
				state = SummaryState.UNKNOWN;
				completionTime = -1L;
			}
			else if (allEmpty)
			{
				state = SummaryState.EMPTY;
				completionTime = -1L;
			}
			else if (extremumCompletionTime <= clock.instant().getEpochSecond())
			{
				state = SummaryState.COMPLETED;
				completionTime = 0;
			}
			else
			{
				state = SummaryState.IN_PROGRESS;
				completionTime = extremumCompletionTime;
			}
			summaries.put(tab.getKey(), state);
			completionTimes.put(tab.getKey(), completionTime);
		}
	}

}

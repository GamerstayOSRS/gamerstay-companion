/*
 * Copyright (c) 2019 Abex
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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.ironassistant.Catalog;
import javax.annotation.Nullable;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.client.plugins.timetracking.Tab;

@RequiredArgsConstructor
@Getter
public enum PatchImplementation
{
	MUSHROOM(Tab.SPECIAL, "", false),
	HESPORI(Tab.SPECIAL, "", true),
	ALLOTMENT(Tab.ALLOTMENT, "", false),
	HERB(Tab.HERB, "", false),
	FLOWER(Tab.FLOWER, "", false),
	BUSH(Tab.BUSH, "", true),
	FRUIT_TREE(Tab.FRUIT_TREE, "", true),
	HOPS(Tab.HOPS, "", false),
	TREE(Tab.TREE, "", true),
	HARDWOOD_TREE(Tab.TREE, "Hardwood Trees", true),
	REDWOOD(Tab.TREE, "Redwood Trees", true),
	SPIRIT_TREE(Tab.TREE, "Spirit Trees", true),
	ANIMA(Tab.SPECIAL, "", false),
	BELLADONNA(Tab.SPECIAL, "Belladonna", false),
	CACTUS(Tab.SPECIAL, "Cactus", true),
	CORAL(Tab.SPECIAL, "Coral", false),
	SEAWEED(Tab.SPECIAL, "Seaweed", false),
	CALQUAT(Tab.FRUIT_TREE, "Calquat", true),
	CELASTRUS(Tab.FRUIT_TREE, "Celastrus", true),
	GRAPES(Tab.GRAPE, "", true),
	CRYSTAL_TREE(Tab.FRUIT_TREE, "Crystal Tree", true),
	COMPOST(Tab.SPECIAL, "Compost Bin", true),
	BIG_COMPOST(Tab.SPECIAL, "Big Compost Bin", true);

    private final Tab tab;
    private final String name;
    private final boolean healthCheckRequired;

    // Delay initialization until Produce and PatchImplementation have both been defined.
    private static final class States
    {
        private static final PatchState[][] TABLE = new PatchState[values().length][256];

        static
        {
            Catalog.read("routines/stored/states.json").entrySet().forEach(entry -> {
                PatchState[] states = TABLE[valueOf(entry.getKey()).ordinal()];
                for (JsonElement row : entry.getValue().getAsJsonArray())
                {
                    // Inclusive varbit range, produce, state, first stage, stage change per value.
                    JsonArray fields = row.getAsJsonArray();
                    int first = fields.get(0).getAsInt(), last = fields.get(1).getAsInt();
                    Produce crop = Produce.valueOf(fields.get(2).getAsString());
                    CropState state = CropState.valueOf(fields.get(3).getAsString());
                    int stage = fields.get(4).getAsInt(), step = fields.get(5).getAsInt();
                    for (int i = first; i <= last; i++, stage += step)
                        states[i] = new PatchState(crop, state, stage);
                }
            });
        }
    }

    @Nullable
    PatchState forVarbitValue(int value)
    {
        return value < 0 || value >= 256 ? null : States.TABLE[ordinal()][value];
    }
}

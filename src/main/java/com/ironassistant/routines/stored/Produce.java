/*
 * Copyright (c) 2018 Abex
 * Copyright (c) 2018, NotFoxtrot <https://github.com/NotFoxtrot>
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

import com.google.gson.JsonObject;
import com.ironassistant.Catalog;
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;

@Getter
public enum Produce
{
    WEEDS, SCARECROW, POTATO, ONION, CABBAGE, TOMATO,
    SWEETCORN, STRAWBERRY, WATERMELON, SNAPE_GRASS, MARIGOLD, ROSEMARY,
    NASTURTIUM, WOAD, LIMPWURT, WHITE_LILY, REDBERRIES, CADAVABERRIES,
    DWELLBERRIES, JANGERBERRIES, WHITEBERRIES, POISON_IVY, BARLEY, HAMMERSTONE,
    ASGARNIAN, JUTE, YANILLIAN, FLAX, KRANDORIAN, WILDBLOOD,
    HEMP, COTTON, GUAM, MARRENTILL, TARROMIN, HARRALANDER,
    RANARR, TOADFLAX, IRIT, AVANTOE, KWUARM, HUASCA,
    SNAPDRAGON, CADANTINE, LANTADYME, DWARF_WEED, TORSTOL, GOUTWEED,
    ANYHERB, OAK, WILLOW, MAPLE, YEW, MAGIC,
    APPLE, BANANA, ORANGE, CURRY, PINEAPPLE, PAPAYA,
    PALM, DRAGONFRUIT, CACTUS, POTATO_CACTUS, TEAK, MAHOGANY,
    CAMPHOR, IRONWOOD, ROSEWOOD, ATTAS, IASOR, KRONOS,
    ELKHORN_CORAL, PILLAR_CORAL, UMBRAL_CORAL, SEAWEED, GRAPE, MUSHROOM,
    BELLADONNA, CALQUAT, SPIRIT_TREE, CELASTRUS, REDWOOD, HESPORI,
    CRYSTAL_TREE, EMPTY_COMPOST_BIN, COMPOST, SUPERCOMPOST, ULTRACOMPOST, ROTTEN_TOMATO,
    EMPTY_BIG_COMPOST_BIN, BIG_COMPOST, BIG_SUPERCOMPOST, BIG_ULTRACOMPOST, BIG_ROTTEN_TOMATO;

    private final String name;
    private final PatchImplementation patchImplementation;
    private final int contractVarbitValue, itemID, tickrate, stages, regrowTickrate, harvestStages;

    private static final class Data
    {
        static final JsonObject CROPS = Catalog.read("routines/stored/produce.json");
    }

    Produce()
    {
        JsonObject row = Data.CROPS.getAsJsonObject(name());
        name = row.get("name").getAsString();
        patchImplementation = row.get("patch").isJsonNull() ? null : PatchImplementation.valueOf(row.get("patch").getAsString());
        contractVarbitValue = row.get("contract").getAsInt();
        itemID = row.get("item").getAsInt();
        tickrate = row.get("minutes").getAsInt();
        stages = row.get("stages").getAsInt();
        regrowTickrate = row.get("regrow").getAsInt();
        harvestStages = row.get("harvestStages").getAsInt();
    }

    private static final Map<Integer, Produce> CONTRACTS = new HashMap<>();
    static
    {
        for (Produce crop : values())
            if (crop.contractVarbitValue > 0) CONTRACTS.put(crop.contractVarbitValue, crop);
    }

    public static Produce contract(int id) { return CONTRACTS.get(id); }
}

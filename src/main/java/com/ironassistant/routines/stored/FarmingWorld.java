/*
 * Copyright (c) 2018, NotFoxtrot <https://github.com/NotFoxtrot>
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

import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import com.ironassistant.Catalog;
import java.util.Collections;
import java.util.Comparator;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import lombok.Getter;
import net.runelite.client.plugins.timetracking.Tab;

/** A read-only index of Time Tracking keys. No NPC or region-bound detection is needed. */
final class FarmingWorld
{
    @Getter private final Map<Tab, Set<FarmingPatch>> tabs;

    FarmingWorld()
    {
        Map<Tab, Set<FarmingPatch>> index = new TreeMap<>();
        Comparator<FarmingPatch> order = Comparator.comparing(FarmingPatch::getImplementation)
            .thenComparing(p -> p.getRegion().getName()).thenComparing(FarmingPatch::getName);
        Catalog.read("routines/stored/patches.json").entrySet().forEach(entry -> {
            PatchImplementation kind = PatchImplementation.valueOf(entry.getKey());
            Set<FarmingPatch> patches = index.computeIfAbsent(kind.getTab(), key -> new TreeSet<>(order));
            for (JsonElement row : entry.getValue().getAsJsonArray())
            {
                JsonObject data = row.getAsJsonObject();
                FarmingRegion region = new FarmingRegion(data.get("region").getAsString(), data.get("regionId").getAsInt());
                patches.add(new FarmingPatch(region, data.get("label").getAsString(),
                    data.get("varbit").getAsInt(), kind, Catalog.point(data)));
            }
        });
        index.replaceAll((tab, set) -> Collections.unmodifiableSet(set));
        tabs = Collections.unmodifiableMap(index);
    }
}

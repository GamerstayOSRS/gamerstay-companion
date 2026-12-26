package com.ironassistant.diary;

import com.ironassistant.model.AccountSnapshot;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;

public final class DiaryReader
{
    private final Client client;
    private final DiaryCatalog catalog;
    @Inject public DiaryReader(Client client, DiaryCatalog catalog) { this.client = client; this.catalog = catalog; }

    /** Call only on RuneLite's client thread after the account has loaded. */
    public DiaryPlan read(String profile, AccountSnapshot account)
    {
        if (profile == null || account == null || client.getGameState() != GameState.LOGGED_IN) return new DiaryPlan();
        Map<String, Boolean> claimed = new LinkedHashMap<>();
        for (DiaryCatalog.Tier tier : catalog.tiers())
        {
            try
            {
                int state = client.getVarbitValue(tier.varbit);
                if (state == 0 || state == tier.completeValue) claimed.put(tier.id, state == tier.completeValue);
            }
            catch (RuntimeException ex) { /* Unreadable state remains unknown. */ }
        }
        return DiaryPlanner.build(profile, account, catalog.tiers(), claimed);
    }
}

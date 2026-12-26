package com.ironassistant.diary;

import com.ironassistant.model.AccountSnapshot;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class DiaryReaderTest
{
    @Test public void rewardFlagsAreReadAndErrorsDoNotInventCompletion()
    {
        Client client = mock(Client.class); when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getVarbitValue(4499)).thenReturn(1);
        when(client.getVarbitValue(4500)).thenThrow(new IllegalStateException("Cache unavailable"));
        DiaryPlan plan = new DiaryReader(client, new DiaryCatalog()).read("a", new AccountSnapshot());
        assertEquals(Boolean.TRUE, plan.find("ARDOUGNE_EASY").claimed);
        assertNull(plan.find("ARDOUGNE_MEDIUM").claimed);
        assertEquals(Boolean.FALSE, plan.find("ARDOUGNE_HARD").claimed);
    }

    @Test public void loggedOutClientIsNeverScanned()
    {
        Client client = mock(Client.class); when(client.getGameState()).thenReturn(GameState.LOGIN_SCREEN);
        assertTrue(new DiaryReader(client, new DiaryCatalog()).read("a", new AccountSnapshot()).rows.isEmpty());
        verify(client, never()).getVarbitValue(anyInt());
    }
}

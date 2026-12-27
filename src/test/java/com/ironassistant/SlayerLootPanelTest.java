package com.ironassistant;

import com.google.gson.Gson;
import com.ironassistant.profit.ProfitBasis;
import com.ironassistant.profit.ProfitPrices;
import com.ironassistant.routines.FarmingPatchSnapshot;
import com.ironassistant.slayer.SlayerHunt;
import com.ironassistant.slayer.SlayerStatus;
import java.awt.CardLayout;
import java.util.*;
import javax.swing.*;
import net.runelite.api.*;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ServerNpcLoot;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import org.junit.Test;
import static com.ironassistant.FarmingRunLayoutTest.field;
import static com.ironassistant.FarmingRunLayoutTest.layout;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

/** Actual Live Slayer sidebar with a simulated stream of credit and loot events. */
public class SlayerLootPanelTest
{
    private final Client client=mock(Client.class);
    private final SlayerHunt hunt=new SlayerHunt(mock(ConfigManager.class),new Gson());
    private final SlayerStatus status=new SlayerStatus();
    private final NPCComposition npc=mock(NPCComposition.class);
    private final ItemManager manager=mock(ItemManager.class);
    private final ProfitPrices prices=new ProfitPrices(manager);

    private ItemStack item(int id,String name,int highAlch,int quantity)
    {
        ItemComposition item=mock(ItemComposition.class);
        when(item.getName()).thenReturn(name);
        when(item.getPlaceholderTemplateId()).thenReturn(-1);
        when(item.isTradeable()).thenReturn(highAlch>=0);
        when(item.getHaPrice()).thenReturn(highAlch);
        when(manager.canonicalize(id)).thenReturn(id);
        when(manager.getItemComposition(id)).thenReturn(item);
        when(manager.getItemPriceWithSource(id,false)).thenReturn(99999L);
        return new ItemStack(id,quantity);
    }

    private void tick(int left)
    {
        status.amount=left;
        when(client.getVarpValue(VarPlayerID.SLAYER_COUNT)).thenReturn(left);
        when(client.getSkillExperience(Skill.SLAYER)).thenReturn(150000-left*100);
        hunt.tick(client,status,Collections.emptyMap(),false,ProfitBasis.HIGH_ALCH);
    }

    @Test public void rendersCurrentAndLastTaskWithoutMovingTheLivePage() throws Exception
    {
        when(client.getLocalPlayer()).thenReturn(mock(Player.class));
        when(npc.getName()).thenReturn("Mutated Bloodveld");
        status.taskName="Bloodveld";
        status.initialAmount=100;
        hunt.connect("a");
        tick(100);
        List<ItemStack> drops=List.of(item(565,"Blood rune",240,48), item(995,"Coins",1,3512),
            item(532,"Big bones",0,12), item(1299,"Adamant longsword",1920,2),
            item(207,"Grimy ranarr weed",18,3), item(2722,"Clue scroll (hard)",-1,1),
            item(1203,"Iron dagger",21,1),item(592,"Ashes",1,1));
        ItemStack runes=drops.get(0);
        tick(88);
        hunt.observeLoot("a",new ServerNpcLoot(npc,drops),prices);
        assertEquals(18948,hunt.view().loot.value.intValueExact());
        assertEquals("Blood rune",hunt.view().loot.rows.get(0).name);

        SwingUtilities.invokeAndWait(()->{
            LookAndFeel old=UIManager.getLookAndFeel();
            com.formdev.flatlaf.FlatDarkLaf.setup();
            IronAssistantPlugin plugin=FarmingRunLayoutTest.plugin(FarmingPatchSnapshot.State.GROWING);
            when(plugin.getHunt()).thenAnswer(i->hunt.view());
            IronAssistantPanel panel=new IronAssistantPanel(plugin);
            try
            {
                panel.setSnapshot("Lunar Fern",91,1709,List.of(PlanScrollRefreshTest.assignment(12,155)),Set.of(),null,null);
                panel.setStatus("Slayer tracking active.");
                JPanel center=field(panel,"planCenter");
                ((CardLayout)center.getLayout()).show(center,"slayer");
                SlayerPanel page=field(panel,"slayerPanel");
                SlayerLootPanel loot=field(page,"taskLoot");
                JButton tab=field(page,"lootPage"), live=field(page,"livePage");
                JScrollPane liveScroll=field(page,"scroll"), lootScroll=field(loot,"scroll");
                page.refresh();
                assertEquals("Task drops  ·  18.95K gp*",((JLabel)field(page,"dropValue")).getText());
                AccountSidebarTest.capture(panel,"Lunar Fern","slayer-live");
                tab.doClick(0);
                AccountSidebarTest.capture(panel,"Lunar Fern","slayer-loot");
                live.doClick(0);
                panel.setSize(225,470);
                for(int i=0;i<5;i++) layout(panel);
                liveScroll.getVerticalScrollBar().setValue(95);
                assertEquals(95,liveScroll.getVerticalScrollBar().getValue());
                tab.doClick(0);
                assertTrue(loot.isVisible());
                JTextArea total=field(loot,"total"),caption=field(loot,"caption");
                assertEquals("18,948 gp",total.getText());
                assertTrue(caption.getText().contains("High Alch"));
                for(int i=0;i<5;i++) layout(panel);
                lootScroll.getVerticalScrollBar().setValue(75);
                assertEquals(75,lootScroll.getVerticalScrollBar().getValue());
                tick(87);
                hunt.observeLoot("a",new ServerNpcLoot(npc,List.of(runes)),prices);
                page.refresh();
                for(int i=0;i<5;i++) layout(panel);
                assertEquals("30,468 gp",total.getText());
                assertEquals(75,lootScroll.getVerticalScrollBar().getValue());
                live.doClick(0);
                for(int i=0;i<5;i++) layout(panel);
                assertEquals(95,liveScroll.getVerticalScrollBar().getValue());
                tab.doClick(0);
                tick(1); tick(0);
                page.refresh();
                assertTrue(((JTextArea)field(loot,"context")).getText().contains("COMPLETE"));
                status.taskName="Ankou";
                tick(100);
                page.refresh();
                assertEquals("0 gp",total.getText());
                JButton previous=field(loot,"switchTask");
                assertTrue(previous.isVisible());
                previous.doClick(0);
                assertEquals("30,468 gp",total.getText());
                assertEquals("Bloodveld",((JTextArea)field(loot,"monster")).getText());
                previous.doClick(0);
                assertEquals("Ankou",((JTextArea)field(loot,"monster")).getText());
                hunt.disconnect();
                page.refresh();
                assertFalse(loot.isVisible());
                assertFalse(tab.isEnabled());
            }
            finally
            {
                panel.shutdown();
                try { UIManager.setLookAndFeel(old); }
                catch (UnsupportedLookAndFeelException e) { throw new AssertionError(e); }
            }
        });
    }
}

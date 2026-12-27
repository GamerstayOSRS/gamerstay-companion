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

    @Test public void completedGoalLeavesTheDropdownAndDoesNotLeakBetweenProfiles() throws Exception
    {
        when(client.getLocalPlayer()).thenReturn(mock(Player.class));
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(69);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(74);
        status.taskName="Brine rats";
        status.initialAmount=30;
        hunt.connect("a");
        tick(30);
        hunt.settings("a", SlayerHunt.Focus.PRAYER, null, null);
        SwingUtilities.invokeAndWait(()->{
            IronAssistantPlugin plugin=mock(IronAssistantPlugin.class);
            when(plugin.getHunt()).thenAnswer(i->hunt.view());
            SlayerPanel panel=new SlayerPanel(plugin,()->{},()->null,t->{});
            JComboBox<SlayerHunt.Focus> focus=field(panel,"focus");
            panel.refresh();
            assertEquals(SlayerHunt.Focus.PRAYER, focus.getSelectedItem());
            when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(70);
            when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(10);
            tick(30);
            panel.refresh();
            assertEquals(SlayerHunt.Focus.AUTO, hunt.view().focus);
            assertEquals(SlayerHunt.Focus.AUTO, focus.getSelectedItem());
            for(int i=0;i<focus.getItemCount();i++) assertNotEquals(SlayerHunt.Focus.PRAYER,focus.getItemAt(i));
            hunt.settings("a", SlayerHunt.Focus.VALUE, null, null);
            tick(30);
            panel.refresh();
            assertEquals(SlayerHunt.Focus.VALUE, focus.getSelectedItem());
            hunt.connect("b");
            when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(60);
            tick(30);
            panel.refresh();
            assertEquals(SlayerHunt.Focus.PRAYER, focus.getItemAt(1));
            verify(plugin,never()).huntSettings(any(),any(),any(),any());
        });
    }

    @Test public void brineRatFallbackReachesTheVisibleListAndRouteButton() throws Exception
    {
        when(client.getLocalPlayer()).thenReturn(mock(Player.class));
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(70);
        var config=mock(ConfigManager.class);
        when(config.getRSProfileConfiguration("slayer","taskName")).thenReturn("Brine rats");
        when(config.getRSProfileConfiguration("slayer","amount")).thenReturn("49");
        when(config.getRSProfileConfiguration("slayer","initialAmount")).thenReturn("50");
        var account=new com.ironassistant.model.AccountSnapshot();
        for (String key:List.of("attack","strength","defence","prayer","ranged","magic","slayer"))
            account.skills.put(key,new com.ironassistant.model.AccountSnapshot.SkillSnapshot(70,70,737627));
        account.inventory.add(new com.ironassistant.model.ItemStackSnapshot(0,952,"Spade",1));
        account.inventory.add(new com.ironassistant.model.ItemStackSnapshot(1,4587,"Dragon scimitar",1));
        account.quests.finished.add("Monkey Madness I");
        var task=new com.ironassistant.slayer.SlayerTaskService(config,
            new com.ironassistant.tasks.RecommendationService(),manager).buildCurrentTask(account);
        status.taskName="Brine rats";
        status.initialAmount=50;
        hunt.connect("a");
        tick(50);
        var rat=mock(NPC.class);
        when(rat.getId()).thenReturn(4501);
        when(rat.getName()).thenReturn("Brine rat");
        var report=new net.runelite.client.events.NpcLootReceived(rat,
            List.of(item(995,"Coins",1,42),item(526,"Bones",0,1)));
        SwingUtilities.invokeAndWait(()->{
            LookAndFeel old=UIManager.getLookAndFeel();
            com.formdev.flatlaf.FlatDarkLaf.setup();
            IronAssistantPlugin plugin=FarmingRunLayoutTest.plugin(FarmingPatchSnapshot.State.GROWING);
            when(plugin.getHunt()).thenAnswer(i->hunt.view());
            when(plugin.getSupplySnapshot()).thenReturn(account);
            IronAssistantPanel panel=new IronAssistantPanel(plugin);
            try
            {
                panel.setSnapshot("Lunar Fern",91,1709,List.of(task),Set.of(),null,null);
                panel.setStatus("Slayer tracking active.");
                JPanel center=field(panel,"planCenter");
                ((CardLayout)center.getLayout()).show(center,"slayer");
                SlayerPanel page=field(panel,"slayerPanel");
                page.refresh();
                ((JButton)field(page,"lootPage")).doClick(0);
                SlayerLootPanel loot=field(page,"taskLoot");
                JTextArea total=field(loot,"total");
                assertEquals("0 gp",total.getText());
                hunt.observeLoot("a",report,prices);
                for (int i=0;i<4;i++) { tick(49); page.refresh(); }
                assertEquals("42 gp",total.getText());
                AccountSidebarTest.capture(panel,"Lunar Fern","brine-loot");
                ((JButton)field(page,"details")).doClick(0);
                SlayerSetup setup=field(panel,"slayerSetup");
                assertTrue(((JTextArea)field(setup,"routeText")).getText().contains("windswept tree"));
                AccountSidebarTest.capture(panel,"Lunar Fern","brine-route");
                JButton button=field(setup,"route");
                assertTrue(button.isVisible());
                button.doClick(0);
                verify(plugin).guideToTask(task,task.getDefaultMethod());
            }
            finally
            {
                panel.shutdown();
                try { UIManager.setLookAndFeel(old); }
                catch (UnsupportedLookAndFeelException e) { throw new AssertionError(e); }
            }
        });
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

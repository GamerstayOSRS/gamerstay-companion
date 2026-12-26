package com.ironassistant;

import com.ironassistant.model.*;
import com.ironassistant.production.ProductionRecipe;
import com.ironassistant.supplies.SupplyPlan;
import com.ironassistant.training.BankedTraining;
import java.awt.*;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.*;
import net.runelite.api.Experience;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class BankedTrainingPanelTest
{
    private IronAssistantPlugin plugin;
    private AccountSnapshot account;
    private BankedTrainingPanel panel;
    private final AtomicReference<BankedTrainingPanel.Batch> opened = new AtomicReference<>();
    private void setup()
    {
        plugin=mock(IronAssistantPlugin.class);account=new AccountSnapshot();account.bank=new ContainerSnapshot();
        account.quests.finished.add("Druidic Ritual");
        account.skills.put("herblore",new AccountSnapshot.SkillSnapshot(80,80,Experience.getXpForLevel(80)));
        account.skills.put("crafting",new AccountSnapshot.SkillSnapshot(80,80,Experience.getXpForLevel(80)));
        account.bank.items.add(new ItemStackSnapshot(0,1,"Lantadyme potion (unf)",100));
        account.bank.items.add(new ItemStackSnapshot(1,2,"Potato cactus",100));
        account.bank.items.add(new ItemStackSnapshot(2,3,"Dragon scale dust",100));
        when(plugin.getPlanningProfile()).thenReturn("a");when(plugin.getSupplySnapshot()).thenReturn(account);when(plugin.getSupplyPlan()).thenReturn(new SupplyPlan());
        panel=new BankedTrainingPanel(plugin,()->{},opened::set);panel.open();
    }
    private static <T> T field(Object owner,String name)
    {
        try { java.lang.reflect.Field f=owner.getClass().getDeclaredField(name);f.setAccessible(true);return (T)f.get(owner); }
        catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
    }
    @Test public void refreshKeepsRecipePriorityAndHandsOffExactBatch() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            setup();JComboBox<Object> priority=field(panel,"priority");priority.setSelectedItem(ProductionRecipe.find("antifire"));
            panel.refresh();assertEquals("antifire",((ProductionRecipe)priority.getSelectedItem()).id);
            JButton review=field(panel,"review");review.doClick();assertNotNull(opened.get());
            assertEquals("antifire",opened.get().step.recipe.id);assertEquals(100,opened.get().step.batches);assertEquals("a",opened.get().profile);
        });
    }
    @Test public void staleMaterialsRequireAnotherReviewBeforeOpeningBatch() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            setup();account.bank.items.get(0).quantity=20;
            JButton review=field(panel,"review");review.doClick();assertNull(opened.get());
            JTextArea message=field(panel,"message");assertTrue(message.getText().contains("changed"));
            review.doClick();assertEquals(20,opened.get().step.batches);
        });
    }
    @Test public void accountChangeRejectsOldActionAndResetsOptions() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            setup();JCheckBox group=field(panel,"group");group.doClick();
            when(plugin.getPlanningProfile()).thenReturn("b");doThrow(new IllegalStateException("Account changed")).when(plugin).requirePlanningProfile("a");
            JButton review=field(panel,"review");review.doClick();assertNull(opened.get());
            panel.refresh();assertFalse(group.isSelected());
        });
    }
    @Test public void logoutClearsProjectionAndDisablesHandoff() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            setup();when(plugin.getPlanningProfile()).thenReturn(null);panel.refresh();
            JButton review=field(panel,"review");assertFalse(review.isEnabled());
            JComboBox<BankedTraining.Step> steps=field(panel,"steps");assertEquals(0,steps.getItemCount());
            JTextArea summary=field(panel,"summary");assertTrue(summary.getText().contains("Log in"));
        });
    }
    @Test public void unchangedRefreshDoesNotReplaceForecastSelections() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            setup();Object original=field(panel,"shown");panel.refresh();assertSame(original,field(panel,"shown"));
        });
    }
}

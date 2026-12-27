package com.ironassistant;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import com.ironassistant.gear.GearStyle;
import com.ironassistant.gear.GearUpgradeService;
import com.ironassistant.roadmap.QuestRoadmapReader;
import com.ironassistant.roadmap.Roadmap;
import com.ironassistant.routines.FarmingPatchSnapshot;
import com.ironassistant.tasks.RecommendationService;
import com.ironassistant.tasks.TaskRecommendation;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.swing.*;
import net.runelite.api.Client;
import net.runelite.api.Experience;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import net.runelite.api.VarPlayer;
import org.junit.Test;

import static com.ironassistant.FarmingRunLayoutTest.field;
import static com.ironassistant.FarmingRunLayoutTest.layout;
import static net.runelite.api.Quest.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

/** Paint one sidebar with successive synthetic snapshots and mocked client services. */
public class AccountSidebarTest
{
    private final Client client = mock(Client.class);
    private final QuestRoadmapReader reader = new QuestRoadmapReader(client);
    private final RecommendationService recommendations = new RecommendationService();

    private static final class Profile
    {
        final AccountSnapshot data = new AccountSnapshot();
        final int points;
        final List<String> goals = new ArrayList<>();

        Profile(String name, int combat, int base, int points, Quest... targets)
        {
            data.account.username = name;
            data.account.combatLevel = combat;
            data.spellbook = 0;
            this.points = points;
            for (Quest q : targets) goals.add(q.name());
            for (Skill s : Skill.values()) if (s != Skill.OVERALL) level(s, base);
        }

        void level(Skill skill, int value)
        {
            String key = skill.getName().toLowerCase(Locale.ROOT).replace(' ', '_');
            AccountSnapshot.SkillSnapshot before = data.skills.put(key,
                new AccountSnapshot.SkillSnapshot(value, value, Experience.getXpForLevel(value)));
            data.account.totalLevel += value - (before == null ? 0 : before.level);
        }

        void quests(Set<Quest> finished, Quest started)
        {
            for (Quest quest : Quest.values())
            {
                if (quest == started) data.quests.inProgress.add(quest.getName());
                else if (finished.contains(quest)) data.quests.finished.add(quest.getName());
                else data.quests.notStarted.add(quest.getName());
            }
        }
    }

    private List<Profile> samples()
    {
        Profile start = new Profile("Oak Scout", 21, 15, 2, DRUIDIC_RITUAL, ANIMAL_MAGNETISM);
        start.level(Skill.HERBLORE, 1);
        start.level(Skill.FARMING, 8);
        start.level(Skill.HITPOINTS, 23);
        start.quests(EnumSet.of(COOKS_ASSISTANT, THE_RESTLESS_GHOST), DRUIDIC_RITUAL);

        Profile mid = new Profile("Lunar Fern", 91, 72, 192, SONG_OF_THE_ELVES);
        mid.level(Skill.SMITHING, 68);
        mid.level(Skill.HERBLORE, 66);
        mid.level(Skill.SLAYER, 63);
        EnumSet<Quest> done = EnumSet.noneOf(Quest.class);
        for (Roadmap.Step step : reader.read(mid.data, List.of("SONG_OF_THE_ELVES", "PERILOUS_MOONS",
            "BONE_VOYAGE", "ANIMAL_MAGNETISM", "DESERT_TREASURE_I", "FAIRYTALE_II__CURE_A_QUEEN",
            "DREAM_MENTOR", "A_KINGDOM_DIVIDED", "SINS_OF_THE_FATHER", "RECIPE_FOR_DISASTER")).steps)
            done.add(Quest.valueOf(step.quest.id));
        done.remove(SONG_OF_THE_ELVES);
        mid.quests(done, DREAM_MENTOR);

        Profile late = new Profile("Ash Sentinel", 114, 90, 300, SONG_OF_THE_ELVES, DESERT_TREASURE_II__THE_FALLEN_EMPIRE);
        late.data.spellbook = 1;
        late.quests(EnumSet.allOf(Quest.class), DESERT_TREASURE_II__THE_FALLEN_EMPIRE);

        Profile cape = new Profile("Quest Sage", 126, 99, 330, DRUIDIC_RITUAL, SONG_OF_THE_ELVES, DESERT_TREASURE_II__THE_FALLEN_EMPIRE);
        cape.quests(EnumSet.allOf(Quest.class), null);
        return List.of(start, mid, late, cape, start);
    }

    @Test public void progressionChangesTabsAndReturnsToFirstProfile() throws Exception
    {
        SwingUtilities.invokeAndWait(() -> {
            LookAndFeel previous = UIManager.getLookAndFeel();
            try
            {
                com.formdev.flatlaf.FlatDarkLaf.setup();
                IronAssistantPlugin plugin = FarmingRunLayoutTest.plugin(FarmingPatchSnapshot.State.GROWING);
                when(plugin.isRoadmapHideCompleted()).thenReturn(true);
                IronAssistantPanel panel = new IronAssistantPanel(plugin);
                try
                {
                    exercise(panel, plugin);
                    exerciseGear(panel, plugin);
                }
                finally { panel.shutdown(); }
            }
            finally
            {
                try { UIManager.setLookAndFeel(previous); }
                catch (UnsupportedLookAndFeelException e) { throw new AssertionError(e); }
            }
        });
    }

    private void exercise(IronAssistantPanel panel, IronAssistantPlugin plugin)
    {
        JTabbedPane tabs = field(panel, "tabs");
        RoadmapPanel roadmap = field(panel, "roadmapPanel");
        JComboBox<Roadmap.Choice> picker = field(roadmap, "choices");
        JTextField search = field(roadmap, "search");
        JProgressBar bar = field(roadmap, "completed");
        JScrollPane scroll = field(roadmap, "scroll");
        JScrollPane feed = field(panel, "taskScroll");
        JPanel pickerArea = field(roadmap, "picker");
        JCheckBox hide = field(roadmap, "hideCompleted");
        Set<String> original = null;
        List<Profile> profiles = samples();
        for (int i = 0; i < profiles.size(); i++)
        {
            Profile p = profiles.get(i);
            String name = p.data.account.username;
            when(plugin.getPlanningProfile()).thenReturn(name);
            when(client.getVarpValue(VarPlayer.QUEST_POINTS)).thenReturn(p.points);
            Roadmap.Plan plan = reader.read(p.data, p.goals);
            plan.profile = name;
            plan.editable = true;
            when(plugin.getRoadmap()).thenReturn(plan);
            List<TaskRecommendation> tasks = recommendations.recommend(p.data);
            panel.setSnapshot(name, p.data.account.combatLevel, p.data.account.totalLevel, tasks, Set.of(), null, null);
            panel.setStatus("Plan refreshed. Session ready.");
            if (i > 0)
            {
                assertEquals(name, ((Roadmap.Plan) field(roadmap, "shown")).profile);
                assertEquals(0, scroll.getVerticalScrollBar().getValue());
            }
            tabs.setSelectedIndex(0);
            assertEquals(0, feed.getVerticalScrollBar().getValue());
            assertEquals(name, ((JLabel) field(panel, "accountLabel")).getText());
            Set<String> today = field(panel, "todayTaskIds");
            assertFalse(today.isEmpty());
            if (i == 0) original = Set.copyOf(today);
            if (i == 4) assertEquals(original, today);
            JPanel cards = field(panel, "taskList");
            Set<String> rendered = new java.util.HashSet<>();
            for (Component card : cards.getComponents())
            {
                if (card instanceof JPanel)
                {
                    String id = (String) ((JPanel) card).getClientProperty("ironassistant.taskId");
                    if (id != null) rendered.add(id);
                }
            }
            assertEquals(today, rendered);
            assertEquals(i == 2 || i == 3, tasks.stream().anyMatch(t -> "pvm_gauntlet".equals(t.getId())));
            if (i == 0 || i == 4) assertTrue(today.contains("account_quest_DRUIDIC_RITUAL"));
            if (i == 1) assertEquals(70, plan.findTraining("Smithing").target);
            if (i == 2) assertTrue(plan.findStep(DESERT_TREASURE_II__THE_FALLEN_EMPIRE.name()).quest.started);
            if (i == 3) assertTrue(tasks.stream().noneMatch(t -> t.getQuestGoalId() != null));
            capture(panel, name, "plan");
            feed.getVerticalScrollBar().setValue(100);
            tabs.setSelectedIndex(2);
            assertEquals("", search.getText());
            assertEquals(plan.status, ((JTextArea) field(roadmap, "status")).getText());
            assertEquals(i == 2 || i == 3, picker.getItemCount() == 0);
            assertEquals(i != 2 && i != 3, pickerArea.isVisible());
            assertEquals(plan.choices.size(), bar.getMaximum());
            assertEquals(plan.choices.stream().filter(c -> p.data.quests.finished.contains(c.name)).count(), bar.getValue());
            assertEquals(i == 3, bar.getValue() == bar.getMaximum());
            for (int k = 0; k < picker.getItemCount(); k++)
                assertFalse(p.data.quests.finished.contains(picker.getItemAt(k).name));
            capture(panel, name, "quest");
            if (i == 2)
            {
                hide.doClick(0);
                assertTrue(pickerArea.isVisible());
                assertTrue(picker.getItemCount() > 0);
                hide.doClick(0);
                assertFalse(pickerArea.isVisible());
            }
            search.setText("desert");
            scroll.getVerticalScrollBar().setValue(100);
        }
    }

    private void exerciseGear(IronAssistantPanel panel, IronAssistantPlugin plugin)
    {
        JTabbedPane tabs = field(panel, "tabs");
        JComboBox<GearStyle> styles = field(panel, "gearStyleChoice");
        JPanel list = field(panel, "gearUpgradeList");
        GearUpgradeService service = new GearUpgradeService();
        List<Profile> profiles = samples();
        Profile mid = profiles.get(1);
        mid.data.equipment.add(new ItemStackSnapshot(3, 4151, "Abyssal whip", 1));
        mid.data.inventory.add(new ItemStackSnapshot(0, 9185, "Rune crossbow", 1));
        mid.data.inventory.add(new ItemStackSnapshot(1, 12924, "Toxic blowpipe (empty)", 1));
        Profile late = profiles.get(2);
        late.data.equipment.add(new ItemStackSnapshot(3, 11907, "Trident of the seas", 1));
        Profile cape = profiles.get(3);
        cape.data.equipment.add(new ItemStackSnapshot(3, 27275, "Tumeken's shadow", 1));

        String[] expected = {"Mithril scimitar", "Osmumten's fang", "Toxic blowpipe (empty)",
            "Trident of the swamp", "Tumeken's shadow", "Staff of fire"};
        int n = 0;
        for (Profile p : List.of(profiles.get(0), mid, mid, late, cape, profiles.get(0)))
        {
            String name = p.data.account.username;
            when(plugin.getPlanningProfile()).thenReturn(name);
            doAnswer(i -> service.analyze(p.data, i.getArgument(0)))
                .when(plugin).getGearUpgradePlan(any(GearStyle.class));
            panel.setSnapshot(name, p.data.account.combatLevel, p.data.account.totalLevel, List.of(), Set.of(), null, null);
            tabs.setSelectedIndex(3);
            GearStyle style = n < 2 ? GearStyle.MELEE : n == 2 ? GearStyle.RANGED : GearStyle.MAGIC;
            if (styles.getSelectedItem() != style) styles.setSelectedItem(style);
            capture(panel, name, "gear-" + style.name().toLowerCase(Locale.ROOT));
            JPanel card = (JPanel) list.getComponent(0);
            assertTrue(card.isVisible());
            assertEquals("WEAPON GOAL", ((JTextArea) card.getComponent(0)).getText());
            assertEquals(expected[n++], ((JTextArea) card.getComponent(2)).getText());
            // The early-game list can fit entirely in an 850px window.
            panel.setSize(225, 470);
            for (int k = 0; k < 4; k++) layout(panel);
            JScrollPane scroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, list);
            scroll.getVerticalScrollBar().setValue(90);
            int position = scroll.getVerticalScrollBar().getValue();
            assertTrue(position > 0);
            panel.setSnapshot(name, p.data.account.combatLevel, p.data.account.totalLevel, List.of(), Set.of(), null, null);
            layout(panel);
            assertSame(card, list.getComponent(0));
            assertEquals(position, scroll.getVerticalScrollBar().getValue());
            scroll.getVerticalScrollBar().setValue(0);
        }
    }

    private static void checkLayout(Component view) throws javax.swing.text.BadLocationException
    {
        if (!view.isVisible()) return;
        if (view instanceof JScrollPane)
        {
            JScrollPane pane = (JScrollPane) view;
            assertTrue("Content wider than visible sidebar", pane.getViewport().getViewSize().width <= pane.getViewport().getWidth());
            checkLayout(pane.getViewport().getView());
            return;
        }
        if (view instanceof JTextArea)
        {
            JTextArea label = (JTextArea) view;
            if (label.getText().isEmpty()) return;
            java.awt.geom.Rectangle2D end = label.modelToView2D(label.getDocument().getLength());
            assertNotNull(label.getText(), end);
            assertTrue("Clipped text: " + label.getText(), end.getMaxY() <= label.getHeight() + 1);
        }
        if (view instanceof JButton && !((JButton) view).getText().isEmpty())
        {
            JButton button = (JButton) view;
            int textWidth = button.getFontMetrics(button.getFont()).stringWidth(button.getText());
            assertTrue("Clipped control: " + button.getText(), textWidth <= button.getWidth());
        }
        if (view instanceof Container) for (Component child : ((Container) view).getComponents()) checkLayout(child);
    }

    private static void capture(IronAssistantPanel panel, String name, String page)
    {
        for (int width : new int[]{225, 340})
        {
            panel.setSize(width, 850);
            for (int k = 0; k < 6; k++) layout(panel);
            BufferedImage frame = new BufferedImage(width, panel.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = frame.createGraphics();
            try
            {
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                panel.printAll(g);
            }
            finally { g.dispose(); }
            try { checkLayout(panel); }
            catch (javax.swing.text.BadLocationException e) { throw new AssertionError(e); }
            String directory = System.getProperty("gamerstay.previews");
            if (directory == null) continue;
            try
            {
                Path dir = Files.createDirectories(Path.of(directory));
                ImageIO.write(frame, "png", dir.resolve(name.replace(' ', '-') + "-" + page + "-" + width + ".png").toFile());
            }
            catch (IOException e) { throw new AssertionError(e); }
        }
    }
}

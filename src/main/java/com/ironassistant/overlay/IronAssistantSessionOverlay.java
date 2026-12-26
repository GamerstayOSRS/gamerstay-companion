package com.ironassistant.overlay;

import com.ironassistant.IronAssistantPlugin;
import com.ironassistant.session.SessionTimerView;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import net.runelite.api.MenuAction;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

/** Informational HUD; menu actions change only the planner's clock and queue. */
public final class IronAssistantSessionOverlay extends OverlayPanel
{
    private final IronAssistantPlugin plugin;

    public IronAssistantSessionOverlay(IronAssistantPlugin plugin)
    {
        super(plugin);
        this.plugin = plugin;
        setPosition(OverlayPosition.TOP_LEFT);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setMovable(true);
        setResizable(true);
        panelComponent.setBackgroundColor(new Color(20,27,35,220));
        panelComponent.setPreferredSize(new Dimension(225, 0));
    }

    @Override public Dimension render(Graphics2D graphics)
    {
        getMenuEntries().clear();
        if (!plugin.shouldShowSessionTimerOverlay()) return null;
        SessionTimerView view = plugin.getSessionTimerView();
        if (!view.isStarted()) return null;
        Color color = view.phase() == SessionTimerView.Phase.TIME_UP ? new Color(255, 145, 110)
            : view.phase() == SessionTimerView.Phase.PAUSED ? Color.LIGHT_GRAY : new Color(0x65E1C4);
        int width = Math.max(100, (getPreferredSize() == null ? 225 : getPreferredSize().width) - 16);
        panelComponent.getChildren().add(TitleComponent.builder().color(new Color(0x65E1C4)).text("Session").build());
        panelComponent.getChildren().add(LineComponent.builder().left(fit(graphics, view.title, width)).build());
        panelComponent.getChildren().add(LineComponent.builder().left(view.label()).leftColor(color).build());
        if (!view.note.isEmpty()) panelComponent.getChildren().add(LineComponent.builder()
            .left(fit(graphics, view.note, width)).leftColor(Color.LIGHT_GRAY).build());
        if (!view.nextTitle.isEmpty()) panelComponent.getChildren().add(LineComponent.builder()
            .left(fit(graphics, "Next: " + view.nextTitle, width)).leftColor(Color.LIGHT_GRAY).build());
        panelComponent.getChildren().add(LineComponent.builder().left("Shift + right-click").leftColor(Color.GRAY).build());

        if (view.isRunning()) menu("Pause", view, SessionTimerView.Action.PAUSE);
        else if (view.phase() == SessionTimerView.Phase.PAUSED) menu("Resume", view, SessionTimerView.Action.RESUME);
        if (view.durationMillis > 0) menu("Add 5 minutes", view, SessionTimerView.Action.ADD_FIVE);
        menu("Finish task", view, SessionTimerView.Action.FINISH);
        menu("Stop session", view, SessionTimerView.Action.STOP);
        addMenuEntry(MenuAction.RUNELITE_OVERLAY_CONFIG, "Configure", "Session timer");
        return super.render(graphics);
    }

    private void menu(String label, SessionTimerView view, SessionTimerView.Action action)
    {
        // Capture this task/run, not whatever happens to be current when a delayed menu click arrives.
        addMenuEntry(MenuAction.RUNELITE_OVERLAY, label, "Session timer", e -> plugin.sessionTimerAction(view, action));
    }

    private static String fit(Graphics2D graphics, String text, int width)
    {
        String line = text.replaceAll("\\s+", " ").trim();
        if (graphics.getFontMetrics().stringWidth(line) <= width) return line;
        while (!line.isEmpty() && graphics.getFontMetrics().stringWidth(line + "…") > width)
            line = line.substring(0, line.length() - 1);
        return line + "…";
    }
}

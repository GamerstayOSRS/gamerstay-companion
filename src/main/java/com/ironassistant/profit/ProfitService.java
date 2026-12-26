package com.ironassistant.profit;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.LongSupplier;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;

@Singleton
public final class ProfitService
{
    private static final String GROUP = "ironassistant", KEY = "profitTrackerV1";
    private static final String RECOVERY = "profitTrackerRecoveryV1";
    private final ConfigManager config;
    private final Gson gson;
    private final LongSupplier clock;
    private final ProfitLedger ledger = new ProfitLedger();
    private ProfitState state = new ProfitState();
    private String profile, loadError, saveKey, activity;
    private boolean saveFailed;
    private boolean running, resumeAfterHop, dirty;
    private long lastTick, lastSave;
    private volatile ProfitView view = ProfitView.EMPTY;
    @Inject public ProfitService(ConfigManager config, Gson gson) { this(config, gson, () -> System.nanoTime() / 1_000_000); }
    public ProfitService(ConfigManager config, Gson gson, LongSupplier clock) { this.config = config; this.gson = gson; this.clock = clock; }
    public ProfitView view() { return view; }

    public synchronized void connect(String next)
    {
        if (Objects.equals(profile, next)) return;
        disconnect();
        if (next == null) return;
        profile = next;
        load();
    }

    private void load()
    {
        state = new ProfitState();
        saveKey = null;
        try
        {
            // Never write to a slot that couldn't be read. A recovered session takes
            // precedence on subsequent logins, leaving the original intact.
            String saved = config.getConfiguration(GROUP, profile, RECOVERY);
            if (saved == null || saved.isEmpty())
            {
                saveKey = RECOVERY;
                saved = config.getConfiguration(GROUP, profile, KEY);
                readSession(saved);
                saveKey = KEY;
            }
            else
            {
                readSession(saved);
                saveKey = RECOVERY;
            }
            loadError = null;
        }
        catch (RuntimeException ex)
        {
            state = new ProfitState();
            loadError = "Save unreadable. Original kept. " + (saveKey == null
                ? "Start fresh for this login only." : "Start fresh uses a separate save.");
        }
        publish(state.session.startedAt > 0 ? "Paused after login" : "Ready to start");
    }

    private void readSession(String saved)
    {
        if (saved == null || saved.isEmpty()) return;
        JsonObject json = gson.fromJson(saved, JsonObject.class);
        if (json == null || !json.has("version") || !json.has("session")) throw new IllegalArgumentException();
        state = gson.fromJson(json, ProfitState.class);
        ProfitLedger.validate(state);
    }

    public synchronized void disconnect()
    {
        running = false; resumeAfterHop = false; ledger.rebase(); lastTick = 0;
        save();
        profile = null; loadError = null; saveKey = null; dirty = false; saveFailed = false;
        lastSave = 0; state = new ProfitState(); view = ProfitView.EMPTY;
    }
    public synchronized void suspend(boolean hop)
    {
        resumeAfterHop = hop && (running || resumeAfterHop); running = false; lastTick = 0; ledger.rebase(); save(); publish("Paused while disconnected");
    }
    public synchronized void missingInventory()
    {
        if (profile == null || loadError != null || (!running && !resumeAfterHop)
            || "Waiting for items; retrying".equals(activity)) return;
        ledger.rebase();
        lastTick = 0;
        publish("Waiting for items; retrying", view);
    }

    public synchronized void tick(Map<Integer,ProfitLedger.Holding> holdings, boolean transfer, String reason)
    {
        if (profile == null || loadError != null) return;
        long now = clock.getAsLong();
        if (resumeAfterHop) { running = true; resumeAfterHop = false; }
        if (!running)
        {
            if (dirty && saveKey != null && now - lastSave >= 15_000)
            {
                save();
                publish(activity);
            }
            return;
        }
        try
        {
            if (lastTick > 0)
            {
                // Never charge a long client stall or offline period to GP/hour.
                state.session.elapsedMillis = Math.addExact(state.session.elapsedMillis, Math.min(2000, Math.max(0,now-lastTick)));
                dirty = true;
            }
            boolean changed = ledger.observe(state.session, holdings, true, transfer);
            dirty |= changed;
            lastTick = now;
            if (dirty && now - lastSave >= 15_000) save();
            publish(transfer ? reason : "Tracking carried items", changed ? null : view);
        }
        catch (ArithmeticException | IllegalStateException ex)
        {
            running = false; lastTick = 0; ledger.rebase(); save(); publish(ex.getMessage() == null ? "Tracking paused; quantity limit reached." : ex.getMessage());
        }
    }
    public synchronized void action(String expectedProfile, String expectedSession, String action, String value)
    {
        checkSession(expectedProfile, expectedSession);
        if (loadError != null)
        {
            if ("retry".equals(action)) { load(); return; }
            if (!"recover".equals(action)) throw new IllegalStateException(loadError);
            loadError = null;
            state = new ProfitState();
            action = "toggle";
        }
        switch (action)
        {
            case "toggle":
                running = !running; resumeAfterHop = false; ledger.rebase(); lastTick = 0;
                if (running && state.session.startedAt == 0) state.session.startedAt = Math.max(1,System.currentTimeMillis());
                break;
            case "new":
                resumeAfterHop = false;
                state.previous = state.session;
                state.session = new ProfitState.Session();
                state.session.startedAt = Math.max(1, System.currentTimeMillis());
                running = true; ledger.rebase(); lastTick = 0; break;
            case "undo":
                resumeAfterHop = false;
                if (state.previous != null) { state.session = state.previous; state.previous = null; running = false; ledger.rebase(); lastTick = 0; }
                break;
            case "overlay": state.overlay = Boolean.parseBoolean(value); break;
            case "ironman": state.ironman = Boolean.parseBoolean(value); break;
            case "basis":
                ProfitBasis basis = ProfitBasis.valueOf(value);
                if (basis == ProfitBasis.GE) throw new IllegalArgumentException("Choose High Alch or Shop estimate for Ironman mode.");
                state.ironBasis = basis; break;
            case "removeAdjustment": state.session.adjustments.removeIf(a -> a.id.equals(value)); break;
            default: throw new IllegalArgumentException("Unknown profit action.");
        }
        dirty = true; save(); publish(running ? "Tracking carried items" : state.session.startedAt > 0 ? "Paused" : "Ready to start");
    }
    public synchronized void price(String expectedProfile, String expectedSession, int itemId, String input)
    {
        require(expectedProfile, expectedSession);
        ProfitState.Entry entry = state.session.items.get(itemId);
        if (entry == null) throw new IllegalArgumentException("This item is no longer in the session.");
        if (input == null || input.trim().isEmpty()) entry.overrides.remove(state.basis());
        else
        {
            BigDecimal price = ProfitLedger.checkedPrice(input);
            if (price.signum() < 0) throw new IllegalArgumentException("Item prices must be zero or positive.");
            entry.overrides.put(state.basis(), price);
        }
        dirty = true; save(); publish(activity);
    }
    public synchronized void adjustment(String expectedProfile, String expectedSession, String note, String input)
    {
        require(expectedProfile, expectedSession);
        BigDecimal amount = ProfitLedger.checkedPrice(input);
        if (amount.signum() == 0) throw new IllegalArgumentException("Enter a gain or expense above zero.");
        if (state.session.adjustments.size() >= ProfitLedger.MAX_ADJUSTMENTS) throw new IllegalArgumentException("Adjustment limit reached; start a new session.");
        if (note == null || note.trim().isEmpty() || note.trim().length() > 80) throw new IllegalArgumentException("Add a short label, up to 80 characters.");
        ProfitState.Adjustment a = new ProfitState.Adjustment(); a.note = note.trim(); a.amount = amount;
        state.session.adjustments.add(a); dirty = true; save(); publish(activity);
    }
    public synchronized List<Integer> itemIds() { return new ArrayList<>(state.session.items.keySet()); }
    public synchronized void refreshPrices(String expectedProfile, String expectedSession, Map<Integer,ProfitState.Quote> quotes)
    {
        require(expectedProfile, expectedSession);
        for (Map.Entry<Integer,ProfitState.Quote> q : quotes.entrySet())
        {
            ProfitState.Entry entry = state.session.items.get(q.getKey());
            if (entry != null && entry.quote.divisor == q.getValue().divisor) entry.quote = q.getValue();
        }
        dirty = true; save(); publish(activity);
    }
    private void require(String expectedProfile, String expectedSession)
    {
        checkSession(expectedProfile, expectedSession);
        if (loadError != null) throw new IllegalStateException(loadError);
    }

    private void checkSession(String expectedProfile, String expectedSession)
    {
        if (profile == null || !profile.equals(expectedProfile) || !state.session.id.equals(expectedSession))
            throw new IllegalStateException("Account or profit session changed. Reopen Profit and try again.");
    }

    private void publish(String status) { publish(status, null); }

    private void publish(String status, ProfitView unchanged)
    {
        activity = status;
        if (loadError != null) status = loadError;
        else if (saveKey == null) status += " · This login only";
        else if (saveFailed) status += " · Save failed; retrying";
        view = new ProfitView(profile, state, running, status, loadError != null, unchanged);
    }

    private void save()
    {
        if (!dirty || profile == null || loadError != null || saveKey == null) return;
        lastSave = clock.getAsLong();
        try
        {
            ProfitLedger.validate(state);
            config.setConfiguration(GROUP, profile, saveKey, gson.toJson(state));
            dirty = false;
            saveFailed = false;
        }
        catch (RuntimeException ex)
        {
            // Keep tracking in memory, retry on the next checkpoint. Never block logout.
            saveFailed = true;
        }
    }
}

package com.ironassistant.slayer;

import com.google.gson.Gson;
import com.ironassistant.profit.*;
import java.util.*;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.*;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.NpcLootReceived;
import net.runelite.client.events.ServerNpcLoot;
import net.runelite.client.game.ItemStack;

/** Single writer on client thread. Only detached summaries reach Swing and the overlay. */
@Singleton
public final class SlayerHunt
{
    public enum Focus
    {
        AUTO("Balanced"), PRAYER("Prayer 70"), SPEED("Fast tasks"), XP("Slayer XP"), VALUE("Profit");
        final String label;
        Focus(String label) { this.label = label; }
        public String toString() { return label; }
    }

    public static final class Result
    {
        public String name, area, monster, net;
        public int left, total, credits, target, master;
        public long active, xp, combat;
        public long hourly(long n) { return active == 0 ? 0 : Math.round(n * 3600000.0 / active); }
        public boolean ready() { return credits >= 3 && active >= 30000; }
        public String eta()
        {
            if (left == 0) return "Done";
            if (credits < 3) return credits + "/3 credits";
            if (active < 30000) return (30 - active / 1000) + "s more";
            return duration(active * left / credits);
        }

        boolean sameAssignment(SlayerStatus s, int currentMaster)
        {
            return left > 0 && name.equalsIgnoreCase(s.taskName) && Objects.equals(s.location, area)
                && master == currentMaster && (s.initialAmount <= 0 || s.initialAmount == total);
        }
        Result copy()
        {
            Result r = new Result();
            r.name=name; r.area=area; r.monster=monster; r.net=net; r.left=left; r.total=total;
            r.credits=credits; r.target=target; r.master=master; r.active=active; r.xp=xp; r.combat=combat;
            return r;
        }
    }

    private static final class State
    {
        Focus focus = Focus.AUTO;
        boolean overlay, paused;
        Result run;
        ProfitState prices;
        TaskLoot loot, lastLoot;
        List<Result> history = new ArrayList<>();
    }

    public static final class View
    {
        public final String profile, status;
        public final boolean paused, overlay, prayerGoalComplete;
        public final int streak, points;
        public final Focus focus;
        public final Result run;
        public final ProfitView prices;
        public final TaskLoot.View loot, lastLoot;
        public final List<Result> history;
        View(SlayerHunt h)
        {
            State s=h.state;
            profile=h.profile; paused=s.paused; overlay=s.overlay; focus=s.focus;
            prayerGoalComplete=h.prayerGoalComplete;
            run=s.run==null ? null : s.run.copy();
            streak=h.streak; points=h.points;
            prices=h.prices;
            loot=s.loot==null ? null : s.loot.view();
            lastLoot=s.lastLoot==null ? null : s.lastLoot.view();
            List<Result> recent=new ArrayList<>();
            for (Result result:s.history) recent.add(result.copy());
            history=Collections.unmodifiableList(recent);
            status=h.suspended ? "Syncing" : run==null ? "No assignment" : paused ? "Paused" :
                run.left==0 ? "Loot window" : h.live ? "Tracking" : "Waiting for combat";
        }
    }

    public static String duration(long millis)
    {
        long seconds=millis/1000;
        return seconds>=3600 ? seconds/3600+"h "+seconds/60%60+"m" :
            String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60);
    }

    private static final String GROUP="ironassistant", KEY="slayerHuntV1";
    private final ConfigManager config;
    private final Gson gson;
    private final ProfitLedger ledger=new ProfitLedger();
    private State state=new State();
    private String profile;
    private int streak, points, lastXp;
    private long lastCombat, lastTime, lastSave, until;
    private boolean live, suspended=true, dirty, prayerGoalComplete;
    // Client-thread identity prevents a delayed config update crediting a replacement assignment.
    private int taskId, taskArea, bossId, originalCount;
    private ProfitView prices=ProfitView.EMPTY;
    private volatile View view;
    private final SlayerDropWindow drops = new SlayerDropWindow();

    @Inject public SlayerHunt(ConfigManager config, Gson gson) { this.config=config; this.gson=gson; }
    public View view() { return view; }

    public void connect(String id)
    {
        if (Objects.equals(profile,id)) return;
        disconnect();
        if (id==null) return;
        State saved=gson.fromJson(config.getConfiguration(GROUP,id,KEY), State.class);
        if (saved!=null)
        {
            if (saved.run!=null) ProfitLedger.validate(saved.prices);
            state=saved;
        }
        profile=id;
        if (state.run!=null)
        {
            updatePrices();
            // Older profiles have carried totals but no record of NPC drops.
            if (state.loot==null) state.loot=new TaskLoot(state.run.name,prices.basis);
        }
    }

    private void save()
    {
        if (profile!=null && dirty)
        {
            config.setConfiguration(GROUP,profile,KEY,gson.toJson(state));
            dirty=false;
        }
    }

    public void suspend()
    {
        dirty |= drops.close(state.loot);
        ledger.rebase(); suspended=true; live=false; until=0;
        if (profile!=null && (view==null || !"Syncing".equals(view.status))) view=new View(this);
    }

    public void disconnect()
    {
        try
        {
            if (state.run!=null && state.run.left==0) finish();
            else dirty |= drops.close(state.loot);
            save();
        }
        finally
        {
            profile=null; view=null; state=new State(); prices=ProfitView.EMPTY;
            dirty=false; lastSave=0; streak=points=0; prayerGoalComplete=false; suspend();
        }
    }

    public void settings(String id, Focus focus, Boolean overlay, Boolean pause)
    {
        if (profile==null || !profile.equals(id)) return;
        if (focus!=null && !(focus==Focus.PRAYER && prayerGoalComplete)) state.focus=focus;
        if (overlay!=null) state.overlay=overlay;
        if (pause!=null) { state.paused=pause; suspend(); }
        dirty=true;
        view=new View(this);
        save();
    }

    private void finish()
    {
        Result r=state.run;
        drops.close(state.loot);
        if (r.left==0 && r.credits>0)
        {
            state.lastLoot=state.loot;
            r.net=ProfitView.compact(prices.net)+" · "+prices.basis.label+(prices.unknownItems>0 ? "*" : "");
            state.history.add(0,r);
            if (state.history.size()>16) state.history.remove(16);
        }
        state.run=null; state.prices=null; state.loot=null; prices=ProfitView.EMPTY;
        dirty=true; suspend();
    }

    private void updatePrices() { prices=new ProfitView(profile,state.prices,false,""); }

    public void observeLoot(String id, ServerNpcLoot event, ProfitPrices resolver)
    {
        NPCComposition npc=event.getComposition();
        if (npc!=null) report(id,npc.getId(),npc.getName(),event.getItems(),resolver,true);
    }

    public void observeLoot(String id, NpcLootReceived event, ProfitPrices resolver)
    {
        NPC npc=event.getNpc();
        if (npc!=null) report(id,npc.getId(),npc.getName(),event.getItems(),resolver,false);
    }

    private void report(String id, int npc, String name, Collection<ItemStack> items, ProfitPrices resolver, boolean server)
    {
        if (profile==null || !profile.equals(id) || suspended || state.paused || state.run==null
            || items==null || items.isEmpty()) return;
        String source=SlayerLootSource.name(npc,name);
        if (!SlayerLootSource.matches(state.run.name,source)) return;
        if (drops.report(source,server,items,resolver,state.loot))
        {
            dirty=true;
            view=new View(this);
        }
    }

    public void tick(Client c, SlayerStatus s, Map<Integer,ProfitLedger.Holding> items, boolean transfer, ProfitBasis basis)
    {
        Player player=c.getLocalPlayer();
        if (player==null || profile==null) { suspend(); return; }
        boolean complete=c.getRealSkillLevel(Skill.PRAYER)>=70 || c.getSkillExperience(Skill.PRAYER)>=737627;
        if (complete && state.focus==Focus.PRAYER)
        {
            state.focus=Focus.AUTO;
            dirty=true;
        }
        if (complete!=prayerGoalComplete)
        {
            prayerGoalComplete=complete;
            view=new View(this);
        }
        Actor enemy=player.getInteracting();
        long combat=(long)c.getSkillExperience(Skill.ATTACK)+c.getSkillExperience(Skill.STRENGTH)
            +c.getSkillExperience(Skill.DEFENCE)+c.getSkillExperience(Skill.MAGIC)
            +c.getSkillExperience(Skill.RANGED)+c.getSkillExperience(Skill.HITPOINTS);
        s.streak=c.getVarbitValue(VarbitID.SLAYER_TASKS_COMPLETED);
        s.points=c.getVarbitValue(VarbitID.SLAYER_POINTS);
        int left=c.getVarpValue(VarPlayerID.SLAYER_COUNT);
        if (left>0)
        {
            int target=c.getVarpValue(VarPlayerID.SLAYER_TARGET);
            int area=c.getVarpValue(VarPlayerID.SLAYER_AREA);
            int boss=c.getVarbitValue(VarbitID.SLAYER_TARGET_BOSSID);
            int original=c.getVarpValue(VarPlayerID.SLAYER_COUNT_ORIGINAL);
            if (!suspended && state.run!=null && state.run.left>0 &&
                (target!=taskId || area!=taskArea || boss!=bossId || original!=originalCount))
            {
                finish();
            }
            taskId=target; taskArea=area; bossId=boss; originalCount=original;
        }
        sample(s,left,c.getVarbitValue(VarbitID.SLAYER_MASTER),
            c.getSkillExperience(Skill.SLAYER),combat,enemy instanceof NPC ? (NPC)enemy : null,
            System.nanoTime()/1000000L,items,transfer,basis);
    }

    void sample(SlayerStatus s, int left, int master, int xp, long combat, NPC enemy, long now,
                Map<Integer,ProfitLedger.Holding> items, boolean transfer, ProfitBasis basis)
    {
        Result r=state.run;
        // A fresh assignment can have the same monster, area, master and initial count.
        boolean same=r!=null && r.sameAssignment(s,master) && left<=r.left;
        if (left<0 || xp<0 || (left>0 && !s.hasTask()))
        {
            suspend();
            return;
        }
        if (left>0 && s.amount!=left)
        {
            // RuneLite queues its profile write after the live counter changes. Re-basing
            // on every discrepancy used to swallow each kill (and its XP) on the next tick.
            // Only trust live progress within an already synchronized assignment.
            if (suspended || !same || left>r.left || now-lastTime>5000 || now<lastTime)
            {
                suspend();
                return;
            }
            // If the saved value arrived first, wait for the live counter without
            // moving our XP or time baseline. A prolonged discrepancy times out above.
            if (s.amount<left)
            {
                if (transfer || state.paused) suspend();
                return;
            }
        }
        boolean complete=streak<s.streak;
        boolean changed=suspended || points!=s.points || streak!=s.streak || view==null;
        streak=s.streak; points=s.points;
        if (left>0 && !same)
        {
            if (r!=null) finish();
            changed=true;
            state.run=r=new Result();
            r.name=s.taskName; r.area=s.location; r.master=master;
            r.left=left; r.total=Math.max(left,s.initialAmount);
            state.prices=new ProfitState();
            state.prices.ironman=basis!=ProfitBasis.GE;
            if (state.prices.ironman) state.prices.ironBasis=basis;
            updatePrices();
            state.loot=new TaskLoot(r.name,prices.basis);
            suspend(); dirty=true;
        }

        long elapsed=now-lastTime;
        if (elapsed>5000 || elapsed<0 || xp<lastXp || combat<lastCombat) suspend();
        int gained=suspended ? 0 : xp-lastXp;
        long fighting=suspended ? 0 : combat-lastCombat;
        if (r!=null && r.left>0 && left==0)
        {
            // A cancelled assignment also drops to zero. Do not turn it into free kills.
            if (suspended || (!complete && (gained==0 || r.left>10))) { finish(); r=null; }
            else until=now+12000;
        }
        else if (r!=null && left==0 && now>=until) { finish(); r=null; }

        if (r!=null)
        {
            int delta=suspended ? 0 : Math.max(0,r.left-left);
            changed |= r.left!=left;
            dirty |= r.left!=left;
            r.left=left;
            r.total=Math.max(left,r.total);
            boolean matching=enemy!=null && enemy.getName()!=null && left>0 &&
                enemy.getName().toLowerCase(Locale.ROOT).contains(
                    SlayerTaskProfileRegistry.canonicalWikiPage(r.name).replace('_',' ').toLowerCase(Locale.ROOT));
            if (transfer || state.paused)
            {
                until=0;
                if (drops.close(state.loot)) { changed=true; dirty=true; }
            }
            else if (left>0 && (delta>0 || gained>0 || matching && fighting>0)) until=now+30000;
            if (!transfer && !state.paused && drops.tick(delta>0 || left>0 && gained>0,state.loot))
            {
                dirty=true;
                changed=true;
            }
            live=!state.paused && !transfer && (now<until || delta>0);
            if (live && !suspended && (left>0 || delta>0))
            {
                r.active+=elapsed;
                r.credits+=delta;
                r.xp+=gained;
                r.combat+=fighting;
                if (matching) { r.monster=enemy.getName(); r.target=enemy.getId(); }
                dirty=true;
            }
            if (items==null) ledger.rebase();
            else if (ledger.observe(state.prices.session,items,live,transfer))
            { updatePrices(); dirty=true; }
        }
        lastTime=now; lastXp=xp; lastCombat=combat; suspended=false;
        changed |= live || (view!=null && ("Tracking".equals(view.status) || "Syncing".equals(view.status) || (view.run==null)!=(r==null)));
        if (dirty && (r==null || now-lastSave>=30000)) { save(); lastSave=now; }
        if (changed) view=new View(this);
    }
}

package com.ironassistant.slayer;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.tasks.GearSuggestion;
import com.ironassistant.tasks.TaskRecommendation;
import java.util.*;
import static com.ironassistant.slayer.SlayerHunt.*;

/** Advice only. Never silently change a player's target or spend points. */
public final class SlayerAdvice
{
    public String verdict="Complete", reason, note, comparison;
    public SlayerTarget target;

    public SlayerAdvice(View v, AccountSnapshot account, TaskRecommendation task)
    {
        Result r=v.run;
        String group=SlayerTaskProfileRegistry.canonicalWikiPage(r.name).replace('_',' ').toLowerCase(Locale.ROOT);
        boolean restricted=r.area!=null && !r.area.trim().isEmpty();
        boolean special=r.master==7 || r.master==10;
        boolean milestone=!special && (v.streak+1)%10==0;
        boolean magic=task!=null && "magic".equalsIgnoreCase(task.getCombatStyle());
        boolean missing=false;
        if (task!=null)
        {
            for (GearSuggestion g:task.getGearSuggestions())
            {
                if (g.isRequired() && !g.isOwned())
                {
                    note="Check before leaving: "+g.getItem()+".";
                    missing=true;
                    break;
                }
            }
        }

        int count=0, others=0, bestId=0;
        long sameXp=0, sameTime=0, otherXp=0, otherTime=0, best=0;
        for (Result past:v.history)
        {
            if (!past.ready() || past.xp<=0) continue;
            if (past.name.equalsIgnoreCase(r.name))
            {
                count++; sameXp+=past.xp; sameTime+=past.active;
                long pace=past.hourly(v.focus==Focus.SPEED ? past.credits : past.xp);
                if (pace>best && past.target>0) { best=pace; bestId=past.target; }
            }
            else { others++; otherXp+=past.xp; otherTime+=past.active; }
        }
        long avg=sameTime==0 ? 0 : sameXp*3600000/sameTime;
        long baseline=otherTime==0 ? 0 : otherXp*3600000/otherTime;
        if (count>0) comparison=count+" prior · "+avg+" XP/h"+(others>0 ? " vs "+baseline+" on other tasks" : "");
        reason=milestone ? "Task "+(v.streak+1)+" is a streak milestone. Keep the bonus in sight." :
            "Keep the assignment and save your points. Finish to build a personal pace history.";
        if (milestone) verdict="Prioritize";
        if (!milestone && !special && count>=2 && others>=2 && avg<baseline*0.70
            && (v.focus==Focus.AUTO || v.focus==Focus.XP) && r.left*2>r.total && v.points>=30)
        {
            verdict=count>=3 ? "Consider blocking" : "Consider skipping";
            reason="Your pace here is over 30% below your other tasks. Check the cost and your unlock goals first.";
        }
        if (count>=2 && others>=2 && avg>baseline*1.15 && v.focus==Focus.XP && !milestone)
        {
            verdict="Prioritize";
            reason="You earn over 15% more Slayer XP per hour here than on your other assignments.";
        }
        int preferred=0;
        AccountSnapshot.SkillSnapshot prayer=account==null ? null : account.skills.get("prayer");
        if ("blue dragon".equals(group) && !v.prayerGoalComplete && prayer!=null && prayer.level<70 && prayer.experience<737627
            && (v.focus==Focus.AUTO || v.focus==Focus.PRAYER))
        {
            long needed=(737627L-prayer.experience+287)/288;
            long banked=account.bank==null ? 0 : account.bank.items.stream().filter(i->i.id==536).mapToLong(i->i.quantity).sum();
            long collect=Math.min(r.left,Math.max(0,needed-banked));
            verdict=collect>0 ? "Prioritize" : "Complete";
            reason=(collect>0 ? "Keep up to "+collect+" adult dragon bones. " : "Your saved bank covers this goal. ")+
                "Prayer 70 at the Ectofuntus: "+needed+" bones needed"+(account.bank==null ? " before bank." : ", "+banked+" banked.");
            preferred=account.quests!=null && account.quests.finished.stream().anyMatch(q->"The Heart of Darkness".equalsIgnoreCase(q)) ? 14103 : 265;
        }
        else if (v.focus==Focus.SPEED)
        {
            if ("kalphite".equals(group)) preferred=955;
            if ("bloodveld".equals(group)) preferred=484;
            if ("nechryael".equals(group)) preferred=8;
            if (!milestone) reason="Favor quick kills. Your pace uses assignment credits, including bonus progress.";
        }
        else if (v.focus==Focus.XP && magic)
        {
            if ("bloodveld".equals(group)) preferred=7276;
            if ("nechryael".equals(group)) preferred=7278;
        }
        else if (v.focus==Focus.VALUE && !milestone)
        {
            reason="Compare loot with supplies at "+v.prices.basis.label+" prices. Bank drops before your next assignment.";
            if ("blue dragon".equals(group)) preferred=265;
        }
        if (bestId>0 && (v.focus==Focus.SPEED || v.focus==Focus.XP)) preferred=bestId;
        if (preferred==14103 && (account==null || account.quests==null ||
            account.quests.finished.stream().noneMatch(q->"The Heart of Darkness".equalsIgnoreCase(q)))) preferred=265;
        if (!restricted && !special && !missing)
        {
            for (SlayerTarget t:SlayerTarget.choices(r.name))
                if (t.npcId==preferred) target=t;
        }
        if (restricted) reason="Stay in "+r.area+". "+reason;
        else if (special) reason="Keep your master's area rules in mind. "+reason;
        if (missing && verdict.equals("Prioritize")) verdict="Check gear";
    }
}

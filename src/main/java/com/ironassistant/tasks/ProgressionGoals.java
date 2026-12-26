package com.ironassistant.tasks;

import com.ironassistant.model.AccountSnapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Continuing, authored milestones. Only the next unmet base-level goal in each track is emitted. */
final class ProgressionGoals
{
    private static final String WIKI = "https://oldschool.runescape.wiki/w/";
    private ProgressionGoals() { }

    static List<TaskRecommendation> recommend(AccountSnapshot a)
    {
        List<TaskRecommendation> out = new ArrayList<>();
        // The original six early goals keep their IDs, methods and saved Session references.
        track(out, a, "farming", 45, "Use the Runs tab for a small tree circuit; let crops grow while doing other goals.",
            goal(65, "Medium Farming Contracts", "Access medium contracts for a stronger seed supply."),
            goal(85, "Hard Farming Contracts", "Access hard contracts and the Farming Guild's upper tier."));
        track(out, a, "slayer", 58, "Use your current assignment and a Slayer master you meet the requirements for. Train combat alongside Slayer.",
            goal(65, "Dust devil access", "Unlock dust devils; bring a face mask or Slayer helmet."),
            goal(75, "Gargoyle access", "Unlock gargoyles for a repeatable source of coins and supplies; bring a rock hammer."),
            goal(80, "Nechryael access", "Unlock nechryaels and another valuable Slayer training option."),
            goal(85, "Abyssal whip progression", "Unlock abyssal demons, a source of the abyssal whip."),
            goal(87, "Trident progression", "Unlock cave kraken assignments, a route to the trident of the seas."),
            goal(93, "Occult necklace progression", "Unlock smoke devil assignments, a route to the occult necklace."),
            goal(95, "Hydra progression", "Unlock hydra assignments from Konar; review the Alchemical Hydra's gear and combat requirements first."));
        track(out, a, "construction", 50, "Use a Mahogany Homes contract tier you can access. Check plank and coin costs before committing to a batch.",
            goal(65, "Special-attack pool", "Meet the base level for a superior garden and restoration pool; furniture materials and coins are still needed."),
            goal(70, "Run-energy pool", "Meet the base level for a revitalisation pool, which restores special attack and run energy; upgrades need materials."),
            goal(80, "Prayer restoration pool", "Meet the base level for a rejuvenation pool, adding Prayer restoration to the previous pool; upgrades need materials."),
            goal(90, "Full restoration pool", "Meet the unboosted Construction requirement for an ornate rejuvenation pool; its materials remain separate."));
        track(out, a, "herblore", 3, "Open Supplies → Banked XP to choose a potion batch from your scanned herbs and secondaries. Keep potions useful for your next combat trips.",
            goal(38, "Make prayer potions", "Turn ranarr and snape grass into prayer supplies."),
            goal(45, "Make super attack potions", "Use irit and eye of newt for melee supplies."),
            goal(55, "Make super strength potions", "Use kwuarm and limpwurt root for melee supplies."),
            goal(63, "Make super restores", "Use snapdragon and red spiders' eggs for restoration supplies."),
            goal(69, "Make antifire potions", "Use lantadyme and dragon scale dust for dragon trips; check each dragon's protection needs."),
            goal(72, "Make ranging potions", "Use dwarf weed and wine of zamorak for ranged combat supplies."),
            goal(81, "Make Saradomin brews", "Turn toadflax and crushed nests into high-healing supplies; plan restores alongside brews."));
        track(out, a, "crafting", 1, "Use Supplies → Banked XP for a glass batch, or gather sand and seaweed for the next batch. Jewellery also needs its gem and an enchantment.",
            goal(61, "Lunar Diplomacy skill goal", "Meet Lunar Diplomacy's Crafting requirement; its other skills and quests still apply."),
            goal(80, "Make dragonstone amulets", "Meet the Crafting requirement for an amulet of glory; a dragonstone and the enchantment are still needed."),
            goal(90, "Make onyx amulets", "Meet the Crafting requirement for an amulet of fury; obtain an onyx and the enchantment separately."));
        track(out, a, "agility", 1, "Use an accessible rooftop course for a short session. Spend marks of grace according to your graceful or amylase needs.",
            goal(60, "Seers' Village rooftop", "Open another rooftop training course while working on run-energy recovery and shortcuts."),
            goal(70, "Song of the Elves skill goal", "Meet Song of the Elves' Agility requirement; the roadmap covers its remaining requirements."),
            goal(80, "Rellekka rooftop", "Unlock the Rellekka rooftop course and continue improving movement around the game."),
            goal(90, "Ardougne rooftop", "Unlock the Ardougne rooftop course for high-level Agility training."));
        combat(out, a, "attack", 1, "accuracy", "Use an accessible melee training method or suitable Slayer assignments.");
        combat(out, a, "strength", 1, "melee damage", "Choose an appropriate Strength training style during melee training or Slayer.");
        combat(out, a, "defence", 1, "survivability", "Use a Defence training style during suitable combat or Slayer tasks.");
        combat(out, a, "ranged", 70, "ranged accuracy and damage", "Train with affordable ammunition at a suitable combat target or Slayer assignment.");
        combat(out, a, "magic", 1, "spell access and magic combat", "Use affordable combat spells or utility spells you have unlocked; budget the runes first.");
        track(out, a, "prayer", 70, "Bank bones and ensouled heads from other goals. Choose an altar or reanimation method you can access; Wilderness methods carry item-loss risk.",
            goal(77, "Raid-prayer level goal", "Meet the Prayer level for Augury and exceed Rigour's; prayer scrolls and their Defence requirements are still needed."),
            goal(85, "More prayer per dose", "Raise your Prayer pool and potion restoration for longer trips. This is a training checkpoint, not a new prayer unlock."));
        track(out, a, "hunter", 1, "Use birdhouses if Bone Voyage is complete, or choose an unlocked Hunter method. Rumours need access to the Hunter Guild.",
            goal(46, "Novice rumours", "Meet the Hunter level for novice Hunters' Rumours at the Hunter Guild."),
            goal(57, "Adept rumours", "Meet the Hunter level for adept Hunters' Rumours."),
            goal(72, "Expert rumours", "Meet the Hunter level for expert Hunters' Rumours."),
            goal(91, "Master rumours", "Meet the Hunter level for master Hunters' Rumours; At First Light must also be complete."));
        return out;
    }

    private static void combat(List<TaskRecommendation> out, AccountSnapshot a, String skill, int from, String benefit, String method)
    {
        track(out, a, skill, from, method,
            goal(60, "Combat foundation", "Improve " + benefit + " for quests and Slayer. This is a training checkpoint, not a gear-readiness guarantee."),
            goal(70, "Combat progression", "Improve " + benefit + " for longer Slayer trips and mid-game encounters."),
            goal(80, "Bossing foundation", "Improve " + benefit + " before practising harder encounters; mechanics and equipment still matter."),
            goal(90, "Stronger combat trips", "Improve " + benefit + " for sustained Slayer and boss practice."),
            goal(99, "Finish this combat skill", "Finish training " + display(skill) + " while progressing combat goals you enjoy."));
    }

    private static void track(List<TaskRecommendation> out, AccountSnapshot a, String skill, int from, String method, Goal... goals)
    {
        AccountSnapshot.SkillSnapshot stat = a.skills == null ? null : a.skills.get(skill);
        if (stat == null || stat.level < Math.max(1, from)) return;
        for (Goal goal : goals)
        {
            if (stat.level >= goal.level) continue;
            String name = display(skill);
            out.add(TaskRecommendation.builder("progress_" + skill + "_" + goal.level,
                    name + " " + goal.level + " · " + goal.name, TaskCategory.SKILLING)
                .summary(name + " " + stat.level + " → " + goal.level + ". " + method)
                .whyNow("Your base " + name + " is " + stat.level + "; " + goal.level + " is the next suggested milestone in this track.")
                .payoff(goal.benefit).wiki(WIKI + name + "_training").today(true)
                .priority(goal.level - stat.level <= 5 ? TaskPriority.HIGH : TaskPriority.MEDIUM)
                .progress(skill, stat.level, goal.level)
                .method(TaskMethod.builder("progress", "A manageable training session")
                    .summary(method).wiki(WIKI + name + "_training")
                    .steps("Choose supplies and a method appropriate to your current level.",
                        "Add a timed block to Session if you want a stopping point.",
                        "The next milestone replaces this goal when your base level reaches " + goal.level + ".").build())
                .build());
            return;
        }
    }
    private static String display(String skill) { return skill.substring(0, 1).toUpperCase(Locale.ROOT) + skill.substring(1); }
    private static Goal goal(int level, String name, String benefit) { return new Goal(level, name, benefit); }
    private static final class Goal
    {
        final int level; final String name, benefit;
        Goal(int level, String name, String benefit) { this.level = level; this.name = name; this.benefit = benefit; }
    }
}

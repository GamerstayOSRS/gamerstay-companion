package com.ironassistant.tasks;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.roadmap.AccountQuestGoals;
import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.inject.Inject;
import net.runelite.api.coords.WorldPoint;

/**
 * Local, authored Ironman recommendations. No account data leaves RuneLite.
 *
 * V0.4 keeps beginner-readable task explanations and several
 * concrete methods per goal. The OSRS Wiki links are contextual references;
 * the plugin does not scrape Wiki pages or upload account state.
 */
public class RecommendationService
{
    private static final WorldPoint TITHE_FARM = new WorldPoint(1806, 3501, 0);
    private static final WorldPoint NIEVE = new WorldPoint(2432, 3423, 0);
    private static final WorldPoint SCURRIUS_MANHOLE = new WorldPoint(3237, 3458, 0);

    private static final String WIKI = "https://oldschool.runescape.wiki/w/";

    @Inject
    public RecommendationService()
    {
    }

    public List<TaskRecommendation> recommend(AccountSnapshot snapshot)
    {
        List<TaskRecommendation> tasks = new ArrayList<>();
        if (snapshot == null)
        {
            return tasks;
        }

        int farming = level(snapshot, "farming");
        int slayer = level(snapshot, "slayer");
        int ranged = level(snapshot, "ranged");
        int prayer = level(snapshot, "prayer");
        int construction = level(snapshot, "construction");
        int sailing = level(snapshot, "sailing");
        int hunter = level(snapshot, "hunter");
        int magic = level(snapshot, "magic");
        boolean birdhouseRunsUnlocked = hunter >= 5 && containsQuest(snapshot.quests.finished, "Bone Voyage");
        boolean farmingRunsUnlocked = farming >= 9;
        boolean farmingContractsUnlocked = farming >= 45;

        if (farming > 0 && farming < 45)
        {
            long willow = count(snapshot, "willow seed") + count(snapshot, "willow sapling");
            long curry = count(snapshot, "curry tree seed") + count(snapshot, "curry sapling");
            long teak = count(snapshot, "teak seed") + count(snapshot, "teak sapling");
            String supplies = "You have " + willow + " willow, " + curry + " curry and " + teak + " teak seeds/saplings.";

            TaskMethod trees = TaskMethod.builder("trees", "Tree runs - easiest / passive")
                .summary("Plant trees, leave them to grow, then come back later for a large Farming XP drop. This is the lowest-effort way to finish 45 if you are not in a hurry.")
                .goodFor("Best if you want to keep questing, Slayer or Sailing while Farming trains in the background.")
                .wiki(WIKI + "Tree_patch")
                .steps(
                    "Turn usable tree seeds into saplings with a filled plant pot and watering can.",
                    "Take a spade plus your saplings to tree / fruit-tree patches you have access to.",
                    "Rake the patch if needed, plant the sapling, and optionally pay the nearby gardener for protection.",
                    "Return after the tree is fully grown and use Check-health for the large XP drop.",
                    "Repeat until 45 Farming, then go to the Farming Guild and start contracts."
                )
                .items("spade", "rake", "watering can", "willow seed", "willow sapling", "curry tree seed", "orange tree seed", "filled plant pot")
                .itemHints("Spade + rake", "Tree / fruit-tree saplings", "Coins or protection payment if desired")
                .build();

            TaskMethod tithe = TaskMethod.builder("tithe", "Tithe Farm - fastest active option")
                .summary("A repeatable Farming minigame where you plant and repeatedly water fruit before it dies. It trades attention for fast, immediate XP.")
                .goodFor("Best if you want 45 Farming right now instead of waiting for trees.")
                .wiki(WIKI + "Tithe_Farm")
                .destination(TITHE_FARM, "Tithe Farm")
                .steps(
                    "Bring a spade, seed dibber and several filled watering cans.",
                    "Take the seed tier available at your Farming level inside Tithe Farm.",
                    "For your first rounds, plant a small group instead of trying the maximum number of plants.",
                    "Plant + water each plant, loop back for every growth watering, then harvest when fully grown.",
                    "Deposit the fruit and repeat until you reach 45 Farming."
                )
                .items("watering can", "seed dibber", "spade")
                .itemHints("8-10 watering cans", "Seed dibber", "Spade")
                .build();

            TaskMethod hardwood = TaskMethod.builder("hardwood", "Hardwood tree - very passive")
                .summary("Plant your teak seed in a Fossil Island hardwood patch and collect a large Farming XP drop after it grows.")
                .goodFor("Best as background progress. It is not the choice if you need 45 immediately.")
                .wiki(WIKI + "Hardwood_tree_patch")
                .steps(
                    "Bring your teak seed/sapling, spade and basic farming tools to Fossil Island.",
                    "Plant it in an available hardwood patch.",
                    "Leave it growing while you do other content.",
                    "Return when grown and Check-health for the Farming XP."
                )
                .items("teak seed", "teak sapling", "spade", "rake")
                .itemHints("Teak seed / sapling", "Spade + rake")
                .build();

            tasks.add(TaskRecommendation.builder("farming_45", "Reach 45 Farming", TaskCategory.SKILLING)
                .summary("Reach 45 Farming (" + (45 - farming) + " levels to go) to enter the Farming Guild and begin Farming Contracts. " + supplies)
                .whyNow("Farming Contracts turn Farming into a steady Ironman seed supply, which directly feeds Herblore and future PvM supplies.")
                .payoff("Unlocks the Farming Guild's first tier and Farming Contracts at 45.")
                .wiki(WIKI + "Farming_training")
                .priority(TaskPriority.HIGH)
                .today(true)
                .progress("farming", farming, 45)
                .items("watering can", "seed dibber", "spade", "willow seed", "willow sapling", "curry tree seed", "teak seed")
                .itemHints("Farming tools", "Tree / fruit-tree seeds")
                .method(trees)
                .method(farming >= 34 ? tithe : null)
                .method(farming >= 35 && birdhouseRunsUnlocked ? hardwood : null)
                .build());
        }

        if (slayer > 0 && slayer < 58)
        {
            TaskMethod nieve = TaskMethod.builder("nieve", "Nieve tasks - recommended")
                .summary("Nieve requires 85 combat. If you are below that, use an accessible Slayer master.")
                .wiki(WIKI + "Nieve")
                .destination(NIEVE, "Nieve at the Tree Gnome Stronghold")
                .items("dragon scimitar", "dragon defender", "helm of neitiznot", "prayer potion", "moonlight moth mix", "combat potion", "super attack", "super strength")
                .itemHints("Your normal combat setup", "Food", "Prayer / restoration")
                .build();

            TaskMethod konar = TaskMethod.builder("konar", "Konar tasks - location-specific alternative")
                .summary("Konar requires 75 combat and assigns specific locations; use only when you meet that requirement.")
                .wiki(WIKI + "Konar_quo_Maten")
                .items("dragon scimitar", "dragon defender", "prayer potion", "food")
                .itemHints("Combat setup", "Task-specific Slayer item")
                .build();

            tasks.add(TaskRecommendation.builder("slayer_58", "Push Slayer to 58", TaskCategory.SKILLING)
                .summary("Complete assignments until 58 Slayer.")
                .whyNow("58 unlocks Cave Horrors and black mask progression.")
                .wiki(WIKI + "Slayer_training")
                .priority(TaskPriority.HIGH)
                .today(true)
                .progress("slayer", slayer, 58)
                .items("dragon scimitar", "dragon defender", "helm of neitiznot", "prayer potion", "moonlight moth mix", "combat potion", "super attack", "super strength")
                .itemHints("Main combat setup", "Food / prayer", "Task-specific Slayer gear")
                .method(TaskMethod.builder("accessible_master", "Continue Slayer")
                    .summary("Use your current assignment or a master you can access. Cave horrors also require Cabin Fever to reach Mos Le'Harmless.")
                    .wiki(WIKI + "Slayer_master").build())
                .method(snapshot.account.combatLevel >= 85 ? nieve : null)
                .method(snapshot.account.combatLevel >= 75 ? konar : null)
                .build());
        }

        if (ranged > 0 && ranged < 70)
        {
            TaskMethod scurrius = TaskMethod.builder("scurrius", "Scurrius - active / fast combat practice")
                .summary("Fight Scurrius in the Varrock Sewers using Ranged. It is an approachable boss and a good place to actively train combat while learning movement and prayer.")
                .goodFor("Best if you want to actively play and train Ranged rather than AFK.")
                .wiki(WIKI + "Scurrius")
                .destination(SCURRIUS_MANHOLE, "Varrock Sewers manhole for Scurrius")
                .steps(
                    "Bank first and bring your ranged weapon, ammo, food and a small amount of prayer/restoration.",
                    "Travel to the Varrock Sewers and enter the Scurrius area.",
                    "Use your rat-bone ranged weapon if you already own one; otherwise use your best sensible ranged setup.",
                    "Kill Scurrius repeatedly while watching your food/prayer supply.",
                    "Stop whenever you want and continue the remaining Ranged XP through Slayer."
                )
                .items("bone shortbow", "dorgeshuun crossbow", "bone bolts", "prayer potion", "moonlight moth mix", "monkfish", "shark")
                .itemHints("Ranged weapon + ammo", "Food", "Prayer / restoration")
                .build();

            TaskMethod rangedSlayer = TaskMethod.builder("ranged_slayer", "Range suitable Slayer tasks - efficient overlap")
                .summary("Use Ranged on Slayer assignments where the monster can be ranged comfortably. You gain Ranged and Slayer XP from the same session.")
                .goodFor("Best overall account efficiency if you are already pushing 58 Slayer.")
                .wiki(WIKI + "Slayer_training")
                .destination(NIEVE, "Nieve at the Tree Gnome Stronghold")
                .steps(
                    "Get an assignment from Nieve.",
                    "If the assigned monster is practical to range, equip your ranged setup instead of melee.",
                    "Complete the assignment normally.",
                    "Use melee on awkward tasks rather than forcing Ranged everywhere."
                )
                .items("dorgeshuun crossbow", "bone bolts", "ranged", "food", "prayer potion")
                .itemHints("Ranged weapon + ammo", "Task supplies")
                .build();

            TaskMethod crabs = TaskMethod.builder("crabs", "Crabs - low attention")
                .summary("Use an aggressive crab training area when you want very low-attention Ranged XP and do not care about Slayer progress.")
                .goodFor("Best while watching something else. Worse account progression than training Ranged through Slayer.")
                .wiki(WIKI + "Ammonite_Crab")
                .steps(
                    "Bring inexpensive ammunition and food if needed.",
                    "Find an open crab spot and let the crabs attack you while you range them.",
                    "Reset aggression when the crabs stop attacking automatically.",
                    "Use this only as a chill alternative; return to Slayer when you want better account progress."
                )
                .items("dorgeshuun crossbow", "bone bolts", "ranged")
                .itemHints("Cheap ranged weapon + ammo")
                .build();

            tasks.add(TaskRecommendation.builder("ranged_70", "Train Ranged toward 70", TaskCategory.SKILLING)
                .summary("Your Ranged level is behind your melee and Magic. Bring it toward 70 so more midgame PvM and quest combat feels comfortable.")
                .whyNow("Ranged becomes increasingly important for bosses and mixed-style PvM. You can train it at the same time as Slayer instead of doing a separate grind.")
                .payoff("A more balanced combat account and easier access to future PvM progression.")
                .wiki(WIKI + "Ranged_training")
                .priority(TaskPriority.HIGH)
                .today(true)
                .progress("ranged", ranged, 70)
                .items("bone shortbow", "dorgeshuun crossbow", "bone bolts", "prayer potion", "monkfish")
                .itemHints("Ranged weapon + ammo", "Food / prayer")
                .method(scurrius)
                .method(rangedSlayer)
                .method(crabs)
                .build());
        }

        if (prayer > 0 && prayer < 70)
        {
            long shards = count(snapshot, "blessed bone shards");
            long dragonBones = count(snapshot, "dragon bones");

            TaskMethod shardsMethod = TaskMethod.builder("shards", "Use blessed bone shards")
                .summary("You already have a large stack of blessed bone shards. Convert them into Prayer XP through the Varlamore shard offering method when you want to cash in part of the banked XP.")
                .goodFor("Best use of the large shard stack already sitting in your bank.")
                .wiki(WIKI + "Blessed_bone_shards")
                .steps(
                    "Withdraw a manageable amount of blessed bone shards and the required offering supplies for the Libation Bowl method.",
                    "Travel to the offering area described on the Wiki page.",
                    "Offer shards in batches rather than carrying your entire stack while learning the method.",
                    "Keep some Prayer supplies banked for normal combat unless you specifically want to push levels now."
                )
                .items("blessed bone shards", "sun-kissed bones")
                .itemHints("Blessed bone shards", "Offering supplies")
                .build();

            TaskMethod dragonMethod = TaskMethod.builder("dragon_bones", "Use banked dragon bones")
                .summary("Your dragon bones are another chunk of stored Prayer XP. Use a safe method when you want predictable progress, or keep banking them for a larger session later.")
                .goodFor("Good when you want a straightforward Prayer session without learning a new combat grind.")
                .wiki(WIKI + "Prayer_training")
                .steps(
                    "Choose a Prayer training method from the Wiki based on your risk tolerance.",
                    "Withdraw only the bones needed for the trip.",
                    "Train in batches and re-bank between trips.",
                    "Continue toward 70 over time rather than feeling forced to finish it in one sitting."
                )
                .items("dragon bones", "ourg bones", "big bones", "ectophial")
                .itemHints("Dragon / other valuable bones", "Ectophial if using Ectofuntus")
                .build();

            TaskMethod bankMore = TaskMethod.builder("bank_more", "Keep banking Prayer XP")
                .summary("Do not actively train Prayer today. Keep bones, ensouled heads and shards from normal play, then cash them in later.")
                .goodFor("Best if another unlock is more important today.")
                .wiki(WIKI + "Prayer_training")
                .steps(
                    "Keep dragon bones, useful ensouled heads and blessed bone shards instead of dropping them.",
                    "Let Slayer, quests and PvM build the stack naturally.",
                    "Revisit this goal when the banked XP is large enough to justify a dedicated session."
                )
                .items("blessed bone shards", "dragon bones", "ensouled")
                .itemHints("Bones / shards / ensouled heads")
                .build();

            tasks.add(TaskRecommendation.builder("prayer_70", "Build toward 70 Prayer", TaskCategory.SKILLING)
                .summary("70 Prayer is your long-term target for Piety. You have " + shards + " blessed bone shards and " + dragonBones + " dragon bones banked.")
                .whyNow("Your melee stats are already strong enough that Piety will eventually be a very noticeable upgrade.")
                .payoff("70 Prayer is part of unlocking Piety after the relevant quest requirement.")
                .wiki(WIKI + "Prayer_training")
                .priority(TaskPriority.MEDIUM)
                .today(false)
                .progress("prayer", prayer, 70)
                .items("blessed bone shards", "dragon bones", "sun-kissed bones", "ourg bones", "big bones", "ensouled")
                .itemHints("Banked bones / shards")
                .method(shardsMethod)
                .method(dragonMethod)
                .method(bankMore)
                .build());
        }

        if (construction > 0 && construction < 50)
        {
            long oakPlanks = count(snapshot, "oak plank");
            TaskMethod larders = TaskMethod.builder("oak_larders", "Oak larders - simple XP")
                .summary("Build and remove oak larders repeatedly in your POH using oak planks. It is simple, fast and resource-heavy.")
                .goodFor("Best if you already have enough oak planks and want the level quickly.")
                .wiki(WIKI + "Construction_training")
                .steps(
                    "Bring a hammer, saw and oak planks to your Player-owned House.",
                    "Enter building mode and use a kitchen larder hotspot.",
                    "Build an oak larder, remove it, then repeat.",
                    "Stop at 50 Construction unless a higher POH unlock is your immediate goal."
                )
                .items("oak plank", "hammer", "saw")
                .itemHints("Oak planks", "Hammer + saw")
                .build();

            TaskMethod homes = TaskMethod.builder("mahogany_homes", "Mahogany Homes - better plank value")
                .summary("Complete construction contracts around Gielinor instead of repeatedly building furniture in your house. It is slower but stretches supplies further.")
                .goodFor("Best for an Ironman who values plank efficiency over maximum XP per hour.")
                .wiki(WIKI + "Mahogany_Homes")
                .steps(
                    "Bring a hammer, saw and the plank tier you plan to use.",
                    "Get a contract from a Mahogany Homes office.",
                    "Travel to the assigned house and repair/build every marked hotspot.",
                    "Speak to the homeowner when finished, then take another contract."
                )
                .items("oak plank", "plank", "hammer", "saw", "steel bar")
                .itemHints("Planks", "Hammer + saw", "Steel bars for some repairs")
                .build();

            tasks.add(TaskRecommendation.builder("construction_50", "Reach 50 Construction", TaskCategory.SKILLING)
                .summary("Raise your POH from 40 to 50 Construction. You have about " + oakPlanks + " oak planks in your bank.")
                .whyNow("Construction gradually turns your house into a transport and restoration hub. 50 is a useful near-term breakpoint without committing to a huge grind.")
                .payoff("More useful POH rooms/furniture and a better base for later teleport/restoration upgrades.")
                .wiki(WIKI + "Construction_training")
                .priority(TaskPriority.MEDIUM)
                .today(false)
                .progress("construction", construction, 50)
                .items("oak plank", "plank", "sawmill coupon", "hammer", "saw")
                .itemHints("Oak planks", "Hammer + saw")
                .method(larders)
                .method(homes)
                .build());
        }

        if (sailing > 0 && sailing < 40)
        {
            TaskMethod trials = TaskMethod.builder("trials", "Sailing trials - active")
                .summary("Use the early Sailing trial content for faster, more active XP when you are paying attention.")
                .goodFor("Best when you want to push 40 as quickly as practical.")
                .wiki(WIKI + "Sailing_training")
                .steps(
                    "Open the Sailing training Wiki page and use the highest early trial available at your level.",
                    "Keep your boat repaired/upgraded enough for the activity.",
                    "Repeat the trial until you get bored or reach your next unlock.",
                    "At 40, stop unless Sailing is what you specifically want to play."
                )
                .items("captain's log", "bailing bucket")
                .itemHints("Captain's log", "Basic ship tools")
                .build();

            TaskMethod salvage = TaskMethod.builder("salvage", "Shipwreck salvaging - chill")
                .summary("Salvage shipwrecks for lower-attention Sailing XP and useful loot, then sort the salvage when appropriate.")
                .goodFor("Best when you want Sailing progress without concentrating on a trial route.")
                .wiki(WIKI + "Sailing_training")
                .steps(
                    "Use the best salvage tier currently unlocked by your Sailing level.",
                    "Sail between nearby wrecks and collect salvage.",
                    "Sort/deposit the salvage as the activity requires.",
                    "Switch back to trials whenever you want faster active XP."
                )
                .items("fishy salvage", "bailing bucket", "captain's log")
                .itemHints("Salvage", "Basic ship tools")
                .build();

            tasks.add(TaskRecommendation.builder("sailing_40", "Reach 40 Sailing", TaskCategory.SKILLING)
                .summary("Finish the short early Sailing milestone, then park the skill while higher-impact account unlocks catch up.")
                .whyNow("You are already partway through the early Sailing bracket, so 40 is a clean stopping point instead of leaving the grind half-finished.")
                .payoff("A few more early Sailing unlocks without turning Sailing into your main grind.")
                .wiki(WIKI + "Sailing_training")
                .priority(TaskPriority.MEDIUM)
                .today(true)
                .progress("sailing", sailing, 40)
                .items("captain's log", "bailing bucket", "fishy salvage")
                .itemHints("Sailing tools / salvage")
                .method(trials)
                .method(salvage)
                .build());
        }

        if (snapshot.account.combatLevel >= 60 && (ranged > 0 && ranged < 70 || slayer > 0 && slayer < 58))
        {
            int kc = score(snapshot, "Scurrius");
            TaskMethod rangedScurrius = TaskMethod.builder("ranged", "Ranged Scurrius")
                .summary("Use Scurrius as an active Ranged-training boss. This is the most directly useful version for your current stat spread.")
                .goodFor("Active combat practice plus Ranged XP.")
                .wiki(WIKI + "Scurrius/Strategies")
                .destination(SCURRIUS_MANHOLE, "Varrock Sewers manhole for Scurrius")
                .steps(
                    "Bring ranged gear, ammunition, food and a little prayer/restoration.",
                    "Enter the Scurrius area in Varrock Sewers.",
                    "Fight one kill at a time until the mechanics feel automatic.",
                    "Bank when supplies get low instead of trying to force long trips."
                )
                .items("bone shortbow", "dorgeshuun crossbow", "bone bolts", "prayer potion", "monkfish", "shark")
                .itemHints("Ranged setup", "Food / prayer")
                .build();

            TaskMethod meleeScurrius = TaskMethod.builder("melee", "Melee Scurrius")
                .summary("Use your dragon scimitar + defender style setup if you would rather practice the boss with melee.")
                .goodFor("Good if you care more about learning the encounter than fixing Ranged right now.")
                .wiki(WIKI + "Scurrius/Strategies")
                .destination(SCURRIUS_MANHOLE, "Varrock Sewers manhole for Scurrius")
                .steps(
                    "Bring your melee setup, food and a little prayer/restoration.",
                    "Enter the Scurrius area and focus on clean mechanics rather than maximum trip length.",
                    "Use the rat-bone melee weapon if you have obtained one."
                )
                .items("bone mace", "dragon scimitar", "dragon defender", "prayer potion", "monkfish", "shark")
                .itemHints("Melee setup", "Food / prayer")
                .build();

            tasks.add(TaskRecommendation.builder("pvm_scurrius", "Scurrius training session", TaskCategory.PVM)
                .summary("Kill Scurrius for an approachable PvM session." + (kc > 0 ? " Recorded KC: " + kc + "." : "") + " This is optional combat practice, not a required Slayer assignment.")
                .whyNow("You already know the boss a little, and your Ranged/Slayer goals make combat practice more useful than it would be on a brand-new account.")
                .payoff("Combat XP, boss practice and a low-pressure way to build PvM confidence.")
                .wiki(WIKI + "Scurrius")
                .priority(TaskPriority.MEDIUM)
                .today(true)
                .items("bone shortbow", "bone staff", "bone mace", "prayer potion", "monkfish", "shark")
                .itemHints("Rat-bone weapon if owned", "Food / prayer")
                .method(rangedScurrius)
                .method(meleeScurrius)
                .build());
        }

        if (magic >= 50 && level(snapshot, "defence") >= 40 && prayer >= 43)
        {
            int kc = score(snapshot, "Barrows Chests");
            TaskMethod barrows = TaskMethod.builder("beginner", "Beginner Barrows runs")
                .summary("Kill the Barrows brothers, enter the crypt, then open the reward chest. Start with a few runs rather than committing to a long grind.")
                .goodFor("Good low-pressure PvM and a chance at useful tank armour.")
                .wiki(WIKI + "Barrows/Strategies")
                .steps(
                    "Bring a magic setup, spade, food and prayer/restoration.",
                    "Travel to Barrows and kill the brothers one at a time.",
                    "Use the discovered tunnel to enter the crypt and reach the chest.",
                    "Open the chest, bank, and repeat only while the runs still feel worthwhile."
                )
                .items("iban's staff", "mystic", "prayer potion", "spade", "food")
                .itemHints("Magic setup", "Spade", "Food / prayer")
                .build();

            tasks.add(TaskRecommendation.builder("pvm_barrows", "Run a few Barrows chests", TaskCategory.PVM)
                .summary("Try a small Barrows session." + (kc > 0 ? " Recorded chests: " + kc + "." : "") + " This is a gear/progression option, not something you need to camp all day.")
                .whyNow("Your Magic and Defence are already adequate to start learning repeatable Barrows runs.")
                .payoff("Chance at useful Barrows armour plus experience with repeatable PvM trips.")
                .wiki(WIKI + "Barrows")
                .priority(TaskPriority.LOW)
                .today(false)
                .items("iban's staff", "mystic", "prayer potion", "spade", "food")
                .itemHints("Magic setup", "Spade + supplies")
                .method(barrows)
                .build());
        }

        if (birdhouseRunsUnlocked || farmingRunsUnlocked || farmingContractsUnlocked)
        {
            List<String> runTypes = new ArrayList<>();
            if (birdhouseRunsUnlocked) runTypes.add("birdhouses");
            if (farmingContractsUnlocked) runTypes.add("Farming Contracts");
            if (farmingRunsUnlocked) runTypes.add("Smart Farming / patch runs");

            tasks.add(TaskRecommendation.builder("maintenance_runs", "Check Runs", TaskCategory.MAINTENANCE)
                .summary("Open Runs to check " + String.join(", ", runTypes) + ", timers and anything ready for attention.")
                .whyNow("Runs already owns these recurring systems, so the Plan only needs one reminder instead of duplicating each workflow.")
                .payoff("One place to review recurring farming and birdhouse activity without cluttering the Plan.")
                .priority(TaskPriority.LOW)
                .today(true)
                .build());
        }

        tasks.addAll(ProgressionGoals.recommend(snapshot));
        tasks.addAll(AccountQuestGoals.recommend(snapshot));
        addUnlockedCombatGoals(tasks, snapshot);

        tasks.sort(Comparator
            .comparing((TaskRecommendation t) -> t.getPriority().getWeight()).reversed()
            .thenComparingInt(t -> t.hasProgress() ? Math.max(0, t.getTarget() - t.getCurrent()) : 0)
            .thenComparing(TaskRecommendation::getTitle));
        return tasks;
    }

    private static void addUnlockedCombatGoals(List<TaskRecommendation> tasks, AccountSnapshot a)
    {
        if (containsQuest(a.quests.finished, "Perilous Moons"))
            tasks.add(TaskRecommendation.builder("pvm_moons", "Practise Moons of Peril", TaskCategory.PVM)
                .summary("You have completed Perilous Moons. Try a short repeat trip and review your defensive melee setup.")
                .whyNow("This account has access to the encounters after the quest.")
                .payoff("Practise repeatable boss mechanics with a chance at useful melee, ranged and magic equipment.")
                .wiki(WIKI + "Moons_of_Peril").today(true)
                .method(TaskMethod.builder("practice", "One practice trip")
                    .summary("Review boss mechanics and defensive gear first; level checks alone do not guarantee a comfortable trip.")
                    .wiki(WIKI + "Moons_of_Peril/Strategies").build()).build());
        if (containsQuest(a.quests.finished, "Song of the Elves") && level(a, "magic") >= 80 && level(a, "ranged") >= 80)
            tasks.add(TaskRecommendation.builder("pvm_gauntlet", "Learn the regular Gauntlet", TaskCategory.PVM)
                .summary("Prifddinas is unlocked and you have 80+ Magic and Ranged. Start with regular Gauntlet practice.")
                .whyNow("Your quest access and combat training make this an option to explore; the levels are guidance, not entry requirements.")
                .payoff("Learn preparation, prayer changes and movement before deciding whether to pursue harder Gauntlet runs.")
                .wiki(WIKI + "The_Gauntlet").today(true)
                .method(TaskMethod.builder("practice", "Learn one mechanic at a time")
                    .summary("Start with regular runs. Learn a repeatable preparation routine and the boss's attack and floor patterns.")
                    .wiki(WIKI + "The_Gauntlet/Strategies").build()).build());
    }

    public long count(AccountSnapshot snapshot, String matcher)
    {
        String needle = normalize(matcher);
        long total = 0;
        total += countList(snapshot.inventory, needle);
        total += countList(snapshot.equipment, needle);
        total += countContainer(snapshot.bank, needle);
        total += countContainer(snapshot.groupStorage, needle);
        return total;
    }

    public boolean matchesItem(TaskRecommendation task, TaskMethod method, String itemName)
    {
        if (task == null || itemName == null)
        {
            return false;
        }
        String normalized = normalize(itemName);
        if (matchesAny(task.getItemMatchers(), normalized))
        {
            return true;
        }
        return method != null && matchesAny(method.getItemMatchers(), normalized);
    }

    public boolean matchesItem(TaskRecommendation task, String itemName)
    {
        return matchesItem(task, null, itemName);
    }

    private boolean matchesAny(List<String> matchers, String normalizedItemName)
    {
        for (String matcher : matchers)
        {
            if (normalizedItemName.contains(normalize(matcher)))
            {
                return true;
            }
        }
        return false;
    }

    private long countContainer(ContainerSnapshot container, String needle)
    {
        return container == null ? 0 : countList(container.items, needle);
    }

    private long countList(List<ItemStackSnapshot> items, String needle)
    {
        if (items == null)
        {
            return 0;
        }
        long total = 0;
        for (ItemStackSnapshot item : items)
        {
            if (item != null && item.name != null && normalize(item.name).contains(needle))
            {
                total += item.quantity;
            }
        }
        return total;
    }

    private static String normalize(String value)
    {
        return value.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    private static int level(AccountSnapshot snapshot, String key)
    {
        AccountSnapshot.SkillSnapshot skill = snapshot.skills == null ? null : snapshot.skills.get(key);
        return skill == null ? 0 : skill.level;
    }

    private static int score(AccountSnapshot snapshot, String key)
    {
        for (var entry : snapshot.bosses.entrySet())
        {
            if (entry.getKey().equalsIgnoreCase(key))
            {
                return entry.getValue().score;
            }
        }
        return 0;
    }

    private static boolean containsQuest(List<String> quests, String text)
    {
        if (quests == null)
        {
            return false;
        }
        for (String quest : quests)
        {
            if (quest != null && quest.toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT)))
            {
                return true;
            }
        }
        return false;
    }
}

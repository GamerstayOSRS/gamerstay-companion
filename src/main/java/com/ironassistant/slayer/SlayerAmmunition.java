package com.ironassistant.slayer;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Audited compatibility, not an enchanted-bolt DPS model. Unmapped weapons stay unknown. */
public final class SlayerAmmunition
{
    private SlayerAmmunition() { }

    public static List<String> candidates(String weapon, boolean leafy)
    {
        String w = weapon.toLowerCase(Locale.ROOT);
        if (broadBoltWeapon(w))
        {
            if (leafy) return Arrays.asList("amethyst broad bolts", "broad bolts");
            if (w.contains("dragon crossbow") || w.contains("dragon hunter crossbow")
                || w.contains("armadyl crossbow") || w.contains("zaryte crossbow"))
                return Arrays.asList("diamond dragon bolts (e)", "diamond dragon bolts(e)", "dragon bolts",
                    "diamond bolts (e)", "diamond bolts(e)", "runite bolts", "amethyst broad bolts", "broad bolts",
                    "adamant bolts", "mithril bolts", "steel bolts", "iron bolts", "bronze bolts");
            return Arrays.asList("diamond bolts (e)", "diamond bolts(e)", "runite bolts", "amethyst broad bolts",
                "broad bolts", "adamant bolts", "mithril bolts", "steel bolts", "iron bolts", "bronze bolts");
        }
        int cap = arrowTier(w);
        if (cap >= 0)
        {
            if (leafy) return cap >= 5 ? Collections.singletonList("broad arrows") : Collections.emptyList();
            String[] arrows = {"bronze arrow", "iron arrow", "steel arrow", "mithril arrow", "adamant arrow", "rune arrow", "amethyst arrow", "dragon arrow"};
            java.util.ArrayList<String> result = new java.util.ArrayList<>();
            for (int i = cap; i >= 0; i--) result.add(arrows[i]);
            return result;
        }
        if (leafy) return Collections.emptyList();
        if (w.contains("sunlight") && w.contains("crossbow")) return Arrays.asList("moonlight antler bolts", "sunlight antler bolts");
        if (w.contains("hunters' crossbow")) return Arrays.asList("long kebbit bolts", "kebbit bolts");
        if (w.contains("dorgeshuun crossbow")) return Collections.singletonList("bone bolts");
        if (w.contains("karil's crossbow")) return Collections.singletonList("bolt rack");
        if (w.contains("eclipse atlatl")) return Collections.singletonList("atlatl dart");
        return Collections.emptyList();
    }

    public static boolean broadBoltWeapon(String weapon)
    {
        String w = weapon.toLowerCase(Locale.ROOT);
        return w.contains("rune crossbow") || w.contains("dragon crossbow") || w.contains("dragon hunter crossbow")
            || w.contains("armadyl crossbow") || w.contains("zaryte crossbow");
    }

    public static boolean leafyWeapon(String weapon)
    {
        return broadBoltWeapon(weapon) || arrowTier(weapon.toLowerCase(Locale.ROOT)) >= 5;
    }

    private static int arrowTier(String w)
    {
        if (w.contains("crossbow")) return -1;
        if (w.contains("twisted bow") || w.contains("dark bow") || w.contains("venator bow") || w.contains("scorching bow")) return 7;
        if (w.contains("magic shortbow") || w.contains("magic longbow") || w.contains("magic comp bow") || w.contains("seercull")) return 6;
        if (w.contains("yew shortbow") || w.contains("yew longbow")) return 5;
        if (w.contains("maple shortbow") || w.contains("maple longbow")) return 4;
        if (w.contains("willow shortbow") || w.contains("willow longbow")) return 3;
        if (w.contains("oak shortbow") || w.contains("oak longbow")) return 2;
        if (w.equals("shortbow") || w.equals("longbow")) return 1;
        return -1;
    }
}

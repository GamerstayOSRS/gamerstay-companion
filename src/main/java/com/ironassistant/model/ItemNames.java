package com.ironassistant.model;

import java.util.Locale;
import java.util.regex.Pattern;

/** Shared name matching for supply totals and task overlays. */
public final class ItemNames
{
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private ItemNames() {}

    public static String normalize(String value)
    {
        if (value == null) return "";
        String name = value.replace('\u00a0', ' ').trim().toLowerCase(Locale.ROOT);
        // Normal client names already have single spaces. Only allocate a matcher for irregular text.
        for (int i = 0; i < name.length(); i++)
        {
            char c = name.charAt(i);
            if (c < ' ' || (c == ' ' && i > 0 && name.charAt(i - 1) == ' '))
                return SPACES.matcher(name).replaceAll(" ");
        }
        return name;
    }
}

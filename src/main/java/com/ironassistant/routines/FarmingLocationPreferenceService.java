package com.ironassistant.routines;

import com.ironassistant.ProfileFiles;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;

/** Persists the player's display/run inclusion choices for individual Farming locations. */
@Singleton
public class FarmingLocationPreferenceService
{
    private static final String FILE_NAME = "farming_locations.json";
    private final ProfileFiles files;

    @Inject
    public FarmingLocationPreferenceService(ProfileFiles files)
    {
        this.files = files;
    }

    public Set<String> loadExcluded(String profile)
    {
        State state = files.read(profile, FILE_NAME, State.class);
        return state == null || state.excludedPatchKeys == null
            ? new LinkedHashSet<>() : new LinkedHashSet<>(state.excludedPatchKeys);
    }

    public void saveExcluded(String profile, Set<String> excluded) throws IOException
    {
        State state = new State();
        if (excluded != null)
        {
            state.excludedPatchKeys.addAll(excluded);
        }
        files.save(profile, FILE_NAME, state);
    }

    public static String key(FarmingPatchSnapshot patch)
    {
        if (patch == null)
        {
            return "";
        }
        String title = patch.getTitle() == null ? "" : patch.getTitle().trim().toLowerCase(Locale.ROOT);
        return (patch.getTab() == null ? "unknown" : patch.getTab().name().toLowerCase(Locale.ROOT)) + "|" + title;
    }

    private static final class State
    {
        private final Set<String> excludedPatchKeys = new LinkedHashSet<>();
    }
}

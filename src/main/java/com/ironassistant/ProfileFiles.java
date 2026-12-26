package com.ironassistant;

import com.google.gson.Gson;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import net.runelite.client.util.Filepath;

/** The only persistent files owned by Gamerstay. Never use a display name as a path. */
public final class ProfileFiles
{
    @FunctionalInterface
    interface Root { Filepath get() throws IOException; }

    private final Root root;
    private final Gson gson;

    ProfileFiles(Root root, Gson gson)
    {
        this.root = root;
        this.gson = gson;
    }

    private Filepath profileDirectory(String profile) throws IOException
    {
        if (profile == null || profile.isBlank()) throw new IOException("No active profile");
        String id = Base64.getUrlEncoder().withoutPadding().encodeToString(profile.getBytes(StandardCharsets.UTF_8));
        return root.get().joinSegment("profile-" + id);
    }

    public synchronized <T> T read(String profile, String name, Class<T> type)
    {
        try
        {
            Filepath file = profileDirectory(profile).joinSegment(name);
            if (!file.isFile() || file.size() > 4 * 1024 * 1024) return null;
            try (Reader reader = file.openBufferedReader())
            {
                return gson.fromJson(reader, type);
            }
        }
        catch (IOException | RuntimeException ex)
        {
            // A missing, corrupt or inaccessible cache must not prevent login.
            return null;
        }
    }

    public synchronized void save(String profile, String name, Object data) throws IOException
    {
        Filepath dir = profileDirectory(profile);
        dir.createDirectories();
        Filepath file = dir.joinSegment(name);
        Filepath temp = dir.createTempFile("writing-", ".tmp");
        try
        {
            temp.write(gson.toJson(data));
            try
            {
                temp.moveTo(file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
            catch (AtomicMoveNotSupportedException ex)
            {
                temp.moveTo(file, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        finally
        {
            temp.deleteIfExists();
        }
    }

    public synchronized boolean hasPreferences(String profile, String name) throws IOException
    {
        return profileDirectory(profile).joinSegment(name).exists();
    }

    /** Read only the single list the player picked. Do not deserialize arbitrary account dumps. */
    static List<String> legacyList(Filepath source) throws IOException
    {
        String name = source.getFileName();
        boolean order = "task_order.json".equals(name);
        if (!order && !"farming_locations.json".equals(name)) throw new IOException("Unknown preference file");
        if (!source.isFile() || source.size() > 65536) throw new IOException("Invalid preference file");
        try (JsonReader in = new JsonReader(source.openBufferedReader()))
        {
            in.beginObject();
            if (!in.nextName().equals(order ? "taskIds" : "excludedPatchKeys")) throw new IOException("Unexpected data");
            in.beginArray();
            LinkedHashSet<String> values = new LinkedHashSet<>();
            while (in.hasNext())
            {
                if (values.size() >= 1000 || in.peek()!=JsonToken.STRING) throw new IOException("Invalid entry");
                String value = in.nextString().trim();
                if (value.length() > 180 || value.isEmpty() || value.chars().anyMatch(Character::isISOControl)
                    || (order ? !value.matches("[A-Za-z0-9_.:-]+") : !value.matches("[a-z_]+[|][^|<>]+")))
                    throw new IOException("Invalid preference");
                values.add(value);
            }
            in.endArray();
            in.endObject();
            if (in.peek()!=JsonToken.END_DOCUMENT) throw new IOException("Trailing data");
            return new ArrayList<>(values);
        }
        catch (RuntimeException ex)
        {
            throw new IOException("Unreadable preferences", ex);
        }
    }
}

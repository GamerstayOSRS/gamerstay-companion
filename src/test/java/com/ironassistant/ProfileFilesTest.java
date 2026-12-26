package com.ironassistant;

import com.google.gson.Gson;
import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import com.ironassistant.routines.FarmingLocationPreferenceService;
import com.ironassistant.tasks.TaskStateService;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;
import net.runelite.client.util.Filepath;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class ProfileFilesTest
{
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private Filepath root;
    private ProfileFiles data;

    @Before public void setup()
    {
        // The test fixture has no installed plugin. Root it at this test's temporary directory only.
        root = Filepath.Unchecked.getRooted(temporary.getRoot().toPath());
        data = new ProfileFiles(() -> root, new Gson());
    }

    @Test public void profilesStaySeparateAcrossRestartAndDamagedCache() throws Exception
    {
        TaskStateService a = new TaskStateService(data);
        a.saveTaskOrder("rsprofile.a", List.of("first", "next", "first"));
        a.saveCompletedToday("rsprofile.a", Set.of("first"));
        new FarmingLocationPreferenceService(data).saveExcluded("rsprofile.b", Set.of("tree|varrock"));
        ProfileFiles reopened = new ProfileFiles(() -> root, new Gson());
        TaskStateService b = new TaskStateService(reopened);
        assertTrue(b.loadTaskOrder("rsprofile.b").isEmpty());
        assertTrue(b.loadCompletedToday("rsprofile.b").isEmpty());
        assertEquals(List.of("first", "next"), b.loadTaskOrder("rsprofile.a"));
        assertEquals(Set.of("first"), b.loadCompletedToday("rsprofile.a"));
        FarmingLocationPreferenceService farming = new FarmingLocationPreferenceService(reopened);
        assertTrue(farming.loadExcluded("rsprofile.a").isEmpty());
        assertEquals(Set.of("tree|varrock"), farming.loadExcluded("rsprofile.b"));
        try (java.util.stream.Stream<java.nio.file.Path> paths = Files.walk(temporary.getRoot().toPath()))
        {
            Files.writeString(paths.filter(p -> p.endsWith("task_order.json")).findFirst().orElseThrow(), "{broken");
        }
        assertTrue(b.loadTaskOrder("rsprofile.a").isEmpty());
        assertTrue(reopened.hasPreferences("rsprofile.a", "task_order.json"));
        assertEquals(Set.of("first"), b.loadCompletedToday("rsprofile.a"));
    }

    @Test public void bankScansReplaceOnlyTheSelectedCache() throws Exception
    {
        SnapshotService storage = new SnapshotService(null, null, data);
        ContainerSnapshot a = new ContainerSnapshot("bank", java.time.Instant.now().toString());
        a.items.add(new ItemStackSnapshot(0, 4151, "Whip", 1));
        storage.saveContainerCache("a", "bank_cache.json", a);
        a.items.clear();
        storage.saveContainerCache("a", "bank_cache.json", a);
        assertTrue(storage.loadContainerCache("a", "bank_cache.json").items.isEmpty());
        assertNull(storage.loadContainerCache("b", "bank_cache.json"));
        assertNull(storage.loadContainerCache("a", "group_storage_cache.json"));
        data.save("a", "bank_cache.json", new ContainerSnapshot("group_storage", a.capturedAtUtc));
        assertNull(storage.loadContainerCache("a", "bank_cache.json"));
        data.save("a", "bank_cache.json", new ContainerSnapshot());
        assertNull(storage.loadContainerCache("a", "bank_cache.json"));
        try (java.util.stream.Stream<Filepath> contents = root.walk())
        {
            assertEquals(List.of("bank_cache.json"), contents.filter(Filepath::isFile).map(Filepath::getFileName)
                .collect(java.util.stream.Collectors.toList()));
        }
    }

    @Test public void importAcceptsOnlyTheTwoPreferenceFormats() throws Exception
    {
        Filepath input = root.joinSegment("task_order.json");
        input.write("{\"taskIds\":[\"slayer\",\"pvm_barrows\",\"slayer\"]}");
        assertEquals(List.of("slayer", "pvm_barrows"), ProfileFiles.legacyList(input));
        Filepath exclusions = root.joinSegment("farming_locations.json");
        exclusions.write("{\"excludedPatchKeys\":[\"herb|farming guild\"]}");
        assertEquals(List.of("herb|farming guild"), ProfileFiles.legacyList(exclusions));
        for (String bad : List.of("{}", "{\"taskIds\":[3]}", "{\"taskIds\":[],\"bank\":[]}", "{\"taskIds\":[\"../\"]}", "null"))
        {
            input.write(bad);
            try { ProfileFiles.legacyList(input); fail("Bad preference file accepted"); }
            catch (IOException expected) { }
        }
        Filepath account = root.joinSegment("latest_snapshot.json");
        account.write("{\"taskIds\":[]}");
        try { ProfileFiles.legacyList(account); fail("Unexpected file name accepted"); }
        catch (IOException expected) { }
    }
}

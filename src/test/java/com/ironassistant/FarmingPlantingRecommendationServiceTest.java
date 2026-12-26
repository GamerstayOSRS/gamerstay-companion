package com.ironassistant;

import com.ironassistant.model.ContainerSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import com.ironassistant.routines.FarmingPlantingRecommendationService;
import com.ironassistant.routines.FarmingPatchSnapshot;
import com.ironassistant.routines.PlantingRecommendation;
import java.util.Collections;
import net.runelite.client.plugins.timetracking.Tab;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class FarmingPlantingRecommendationServiceTest
{
    private final FarmingPlantingRecommendationService service = new FarmingPlantingRecommendationService();

    @Test
    public void herbRecommendationPrefersIronmanUtilitySeedInBank()
    {
        ContainerSnapshot bank = container(
            new ItemStackSnapshot(0, 0, "Toadflax seed", 8),
            new ItemStackSnapshot(1, 0, "Ranarr seed", 3),
            new ItemStackSnapshot(2, 0, "Avantoe seed", 50));

        PlantingRecommendation result = service.recommend(
            Tab.HERB, null, 41, 57, bank, null, Collections.emptyList());

        assertEquals("Ranarr seed", result.getPreferredSeedName());
        assertEquals("Ranarr seed", result.getSeedName());
        assertEquals(3, result.getBankCount());
        assertTrue(result.hasOwnedChoiceAvailable());
        assertTrue(result.hasEnoughForPatch());
    }


    @Test
    public void herbRecommendationSeparatesPreferredFromBestOwned()
    {
        ContainerSnapshot bank = container(
            new ItemStackSnapshot(0, 0, "Toadflax seed", 12),
            new ItemStackSnapshot(1, 0, "Harralander seed", 30));

        PlantingRecommendation result = service.recommend(
            Tab.HERB, null, 41, 57, bank, null, Collections.emptyList());

        assertEquals("Ranarr seed", result.getPreferredSeedName());
        assertEquals("Toadflax seed", result.getSeedName());
        assertTrue(result.hasOwnedChoiceAvailable());
    }

    @Test
    public void treeRecommendationCanPreferYewWhileBestOwnedIsWillow()
    {
        ContainerSnapshot bank = container(
            new ItemStackSnapshot(0, 0, "Willow seed", 5));

        PlantingRecommendation result = service.recommend(
            Tab.TREE, null, 60, 57, bank, null, Collections.emptyList());

        assertEquals("Yew seed", result.getPreferredSeedName());
        assertEquals("Willow seed", result.getSeedName());
        assertTrue(result.hasOwnedChoiceAvailable());
    }

    @Test
    public void noOwnedSeedStillKeepsPreferredTargetButMarksBestUnavailable()
    {
        PlantingRecommendation result = service.recommend(
            Tab.HERB, null, 41, 57, null, null, Collections.emptyList());

        assertEquals("Ranarr seed", result.getPreferredSeedName());
        assertEquals("Ranarr seed", result.getSeedName());
        assertTrue(!result.hasOwnedChoiceAvailable());
    }

    @Test
    public void treeRecommendationIgnoresLockedHigherTierSeeds()
    {
        ContainerSnapshot bank = container(
            new ItemStackSnapshot(0, 0, "Yew seed", 5),
            new ItemStackSnapshot(1, 0, "Maple seed", 5),
            new ItemStackSnapshot(2, 0, "Willow seed", 2));

        PlantingRecommendation result = service.recommend(
            Tab.TREE, null, 41, 57, bank, null, Collections.emptyList());

        assertEquals("Willow seed", result.getSeedName());
    }

    @Test
    public void activeContractReservesOnlyRanarrAtEarlierHerbPatch()
    {
        ContainerSnapshot bank = container(
            new ItemStackSnapshot(0, 0, "Ranarr seed", 1),
            new ItemStackSnapshot(1, 0, "Toadflax seed", 5));
        FarmingPatchSnapshot catherby = new FarmingPatchSnapshot(
            Tab.HERB, "Catherby", "Herb", "Ready", FarmingPatchSnapshot.State.READY, null, "Not detected");

        PlantingRecommendation result = service.recommend(
            Tab.HERB, catherby, 41, 57, bank, null, Collections.emptyList(), "Ranarr");

        assertEquals("Ranarr seed", result.getPreferredSeedName());
        assertEquals("Toadflax seed", result.getSeedName());
        assertTrue(result.hasOwnedChoiceAvailable());
    }

    @Test
    public void activeContractAllowsExcessRanarrAtEarlierHerbPatch()
    {
        ContainerSnapshot bank = container(
            new ItemStackSnapshot(0, 0, "Ranarr seed", 2),
            new ItemStackSnapshot(1, 0, "Toadflax seed", 5));
        FarmingPatchSnapshot catherby = new FarmingPatchSnapshot(
            Tab.HERB, "Catherby", "Herb", "Ready", FarmingPatchSnapshot.State.READY, null, "Not detected");

        PlantingRecommendation result = service.recommend(
            Tab.HERB, catherby, 41, 57, bank, null, Collections.emptyList(), "Ranarr");

        assertEquals("Ranarr seed", result.getSeedName());
        assertTrue(result.getReason().contains("kept in reserve"));
    }

    @Test
    public void groupStorageCountsAsAvailableSeedStock()
    {
        ContainerSnapshot group = container(new ItemStackSnapshot(0, 0, "Limpwurt seed", 12));

        PlantingRecommendation result = service.recommend(
            Tab.FLOWER, null, 41, 57, null, group, Collections.emptyList());

        assertEquals("Limpwurt seed", result.getSeedName());
        assertEquals(12, result.getGroupStorageCount());
        assertTrue(result.hasEnoughForPatch());
    }

    private static ContainerSnapshot container(ItemStackSnapshot... items)
    {
        ContainerSnapshot out = new ContainerSnapshot();
        Collections.addAll(out.items, items);
        return out;
    }
}

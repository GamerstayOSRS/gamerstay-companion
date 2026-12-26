package com.ironassistant.questitems;

import java.io.StringReader;
import org.junit.Test;
import static org.junit.Assert.*;

public class QuestItemCatalogTest
{
    @Test public void packagedCatalogueContainsTheExpectedStagesAndChecks()
    {
        QuestItemCatalog catalog = new QuestItemCatalog();
        assertEquals(207, catalog.entries().size());
        assertSame(catalog.entries(), catalog.entries());
        assertEquals(10, catalog.entries().stream().filter(e -> e.id.startsWith("RECIPE_FOR_DISASTER__")).count());
        assertEquals(1, catalog.entries().stream().filter(e -> e.id.equals("SHIELD_OF_ARRAV")).count());
        assertTrue(catalog.entries().stream().flatMap(e -> java.util.stream.Stream.concat(e.required.stream(), e.recommended.stream())).anyMatch(r -> r.check && r.note.contains("charges")));
    }
    @Test(expected = RuntimeException.class) public void unsupportedSchemaCannotLookLikeValidEmptyAdvice()
    { QuestItemCatalog.parse(new StringReader("{\"schema\":2,\"quests\":[]}")); }
    @Test(expected = RuntimeException.class) public void missingIdsCannotBeTreatedAsAnExactQuantity()
    {
        QuestItemCatalog.parse(new StringReader("{\"schema\":1,\"quests\":[{\"id\":\"COOKS_ASSISTANT\",\"order\":0,\"recommended\":[],\"required\":[{\"name\":\"Egg\",\"quantity\":1,\"consumed\":true,\"check\":false,\"ids\":[],\"note\":\"\",\"wiki\":\"\"}]}]}"));
    }
}

package com.github.brainage04.procedural_dungeon.dungeon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.util.List;
import org.junit.jupiter.api.Test;

final class DungeonSpecLoaderTest {
    @Test
    void invalidSpecsIdentifyTheirSource() {
        for (final String json : List.of("", "null", "[]", "{\"generic\":")) {
            final IllegalStateException failure =
                    assertThrows(
                            IllegalStateException.class,
                            () -> DungeonSpecLoader.parse(new StringReader(json), "broken.json"));
            assertTrue(failure.getMessage().contains("broken.json"), json);
        }
        assertEquals(
                4,
                DungeonSpecLoader.parse(new StringReader("{\"tier\":4}"), "valid.json")
                        .get("tier")
                        .getAsInt());
    }

    @Test
    void missingResourceIdentifiesTheRequestedSpec() {
        final IllegalStateException failure =
                assertThrows(
                        IllegalStateException.class,
                        () -> DungeonSpecLoader.load("missing_test_spec.json"));
        assertTrue(failure.getMessage().contains("missing_test_spec.json"));
    }
}

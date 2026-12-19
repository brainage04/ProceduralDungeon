package com.github.brainage04.procedural_dungeon.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class ThemeBiomeTagTest {
    private static final Set<String> STONE_THEMES =
            Set.of("cobblestone", "deepslate", "stronghold");

    private static Path root() {
        return Path.of(System.getProperty("procedural_dungeon.repo_root", ".."))
                .toAbsolutePath()
                .normalize();
    }

    @Test
    void generatedBiomeTagsMatchThemeSpecsAndExcludeMismatchedBiomes() throws IOException {
        final JsonObject spec =
                JsonParser.parseString(
                                Files.readString(
                                        root().resolve(
                                                        "common/src/main/resources/procedural_dungeon/themes.json")))
                        .getAsJsonObject();
        for (final JsonElement element : spec.getAsJsonArray("themes")) {
            final JsonObject theme = element.getAsJsonObject();
            final String name = theme.get("name").getAsString();
            final List<String> expected = strings(theme.getAsJsonArray("biomes"));
            final Path generated =
                    root().resolve(
                                    "common/src/main/generated/data/procedural_dungeon/tags/worldgen/biome/has_structure/dungeon/%s.json"
                                            .formatted(name));
            assertTrue(Files.exists(generated), "Missing generated biome tag for " + name);
            final JsonArray actualArray =
                    JsonParser.parseString(Files.readString(generated))
                            .getAsJsonObject()
                            .getAsJsonArray("values");
            assertEquals(
                    expected,
                    strings(actualArray),
                    "Generated biome tag is stale; run datagen for " + name);
            if (name.equals("desert_tomb")) {
                assertEquals(List.of("minecraft:desert"), strings(actualArray));
            }
            if (STONE_THEMES.contains(name)) {
                assertFalse(
                        strings(actualArray).contains("minecraft:mushroom_fields"),
                        name + " must not generate in mushroom fields");
            }
        }
    }

    private static List<String> strings(final JsonArray array) {
        final List<String> values = new ArrayList<>();
        for (final JsonElement value : array) {
            values.add(value.getAsString());
        }
        return values;
    }
}

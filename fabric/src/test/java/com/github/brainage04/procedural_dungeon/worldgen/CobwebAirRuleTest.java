package com.github.brainage04.procedural_dungeon.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

/**
 * Cobwebs hang in 0.5 % of a dungeon's air in every dimension (owner, 8 Nov 2026, A-0709: keep them
 * everywhere, at half the old 1 %, instead of only in the Overworld). The rate lives in one place,
 * {@code generic.air} in {@code themes.json}, and datagen copies it into every dungeon processor
 * list the mod ships; both are read here. {@code cobwebs_hang_in_every_dimension} (a GameTest)
 * checks that placed floors of every dimension hold them.
 */
final class CobwebAirRuleTest {
    private static final @NotNull String AIR = "minecraft:air";
    private static final @NotNull String COBWEB = "minecraft:cobweb";
    private static final double RATE = 0.005;
    private static final int MAX_REPORTED_MISMATCHES = 10;

    private static final @NotNull Path THEMES =
            Path.of("common/src/main/resources/procedural_dungeon/themes.json");
    private static final @NotNull Path PROCESSOR_LISTS =
            Path.of(
                    "common/src/main/generated/data/procedural_dungeon/worldgen/processor_list/dungeon");

    private static @NotNull Path root() {
        return Path.of(System.getProperty("procedural_dungeon.repo_root", ".."))
                .toAbsolutePath()
                .normalize();
    }

    private static @NotNull JsonObject read(final @NotNull Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    @Test
    void everyThemeSharesOneAirRuleOfHalfAPercentCobwebs() throws IOException {
        final JsonElement air = read(root().resolve(THEMES)).getAsJsonObject("generic").get("air");
        assertTrue(
                air.isJsonArray(),
                "generic.air must be one rule list for every dimension, not one per dimension: "
                        + air);
        final JsonArray rules = air.getAsJsonArray();
        assertEquals(1, rules.size(), "generic.air must hold the cobweb rule alone: " + rules);
        final JsonObject rule = rules.get(0).getAsJsonObject();
        assertEquals(AIR, rule.get("input").getAsString());
        assertEquals(COBWEB, rule.get("output").getAsString());
        assertEquals(RATE, rule.get("probability").getAsDouble());
    }

    @Test
    void everyShippedDungeonProcessorListHangsCobwebsInHalfAPercentOfAir() throws IOException {
        final Path lists = root().resolve(PROCESSOR_LISTS);
        final List<Path> files;
        try (Stream<Path> walk = Files.walk(lists)) {
            files = walk.filter(path -> path.toString().endsWith(".json")).sorted().toList();
        }
        assertFalse(files.isEmpty(), "No dungeon processor lists under " + lists);

        final List<String> wrong = new ArrayList<>();
        for (final Path file : files) {
            final List<String> airRules = new ArrayList<>();
            for (final JsonElement processor : read(file).getAsJsonArray("processors")) {
                final JsonArray groups =
                        processor.getAsJsonObject().getAsJsonArray("pre_rule_groups");
                if (groups == null) {
                    continue;
                }
                for (final JsonElement group : groups) {
                    for (final JsonElement element : group.getAsJsonArray()) {
                        final JsonObject rule = element.getAsJsonObject();
                        if (rule.get("input").getAsString().equals(AIR)) {
                            airRules.add(
                                    rule.get("output").getAsString()
                                            + " "
                                            + rule.get("probability").getAsDouble());
                        }
                    }
                }
            }
            if (!airRules.equals(List.of(COBWEB + " " + RATE))) {
                wrong.add(lists.relativize(file) + " " + airRules);
            }
        }
        assertTrue(
                wrong.isEmpty(),
                wrong.size()
                        + " of "
                        + files.size()
                        + " processor lists lack the one cobweb air rule at "
                        + RATE
                        + ": "
                        + wrong.subList(0, Math.min(MAX_REPORTED_MISMATCHES, wrong.size())));
    }

    @Test
    void everyDimensionWithAThemeHasItsProcessorLists() throws IOException {
        final Set<String> dimensions = new TreeSet<>();
        for (final JsonElement theme : read(root().resolve(THEMES)).getAsJsonArray("themes")) {
            final String dimension = theme.getAsJsonObject().get("dimension").getAsString();
            dimensions.add(dimension.substring(dimension.indexOf(':') + 1));
        }
        assertFalse(dimensions.isEmpty(), "themes.json names no dimension");
        for (final String dimension : dimensions) {
            final Path folder = root().resolve(PROCESSOR_LISTS).resolve(dimension);
            assertTrue(
                    Files.isDirectory(folder),
                    "No processor lists for the " + dimension + " themes: " + folder);
            try (Stream<Path> walk = Files.walk(folder)) {
                assertTrue(
                        walk.anyMatch(path -> path.toString().endsWith(".json")),
                        "No processor lists for the " + dimension + " themes under " + folder);
            }
        }
    }
}

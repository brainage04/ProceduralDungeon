package com.github.brainage04.procedural_dungeon.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * {@code /benchmarkdungeons generation} samples tier 5 themes from a fixed seed, so its numbers are
 * only comparable with an earlier release's when the same seed picks the same themes. Drowned
 * Depths is hidden ({@code "hidden": true} in {@code themes.json}), and a run from before it
 * existed could not have picked it, so it must never be sampled and the command must not accept a
 * sample count only the extra theme would allow.
 *
 * <p>The theme names are read from {@code themes.json}, which is also the file {@code DungeonTheme}
 * reads, and {@link EnumDungeonTheme} itself is used for the sampler under test.
 */
final class BenchmarkThemeSamplingTest {
    private static final @NotNull Path THEMES =
            Path.of("common/src/main/resources/procedural_dungeon/themes.json");
    private static final long TEST_SEED_COUNT = 32L;
    private static final int MAX_REPORTED_FAULTS = 8;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static @NotNull Path root() {
        return Path.of(System.getProperty("procedural_dungeon.repo_root", ".."))
                .toAbsolutePath()
                .normalize();
    }

    private static @NotNull Set<String> themes(final boolean hidden) throws IOException {
        final Set<String> names = new TreeSet<>();
        try (Reader reader = Files.newBufferedReader(root().resolve(THEMES))) {
            final JsonObject spec = JsonParser.parseReader(reader).getAsJsonObject();
            for (final JsonElement element : spec.getAsJsonArray("themes")) {
                final JsonObject theme = element.getAsJsonObject();
                final boolean isHidden = theme.has("hidden") && theme.get("hidden").getAsBoolean();
                if (isHidden == hidden) {
                    names.add(theme.get("name").getAsString());
                }
            }
        }
        assertFalse(names.isEmpty(), "themes.json has no theme with hidden=" + hidden);
        return names;
    }

    @Test
    void theThemeSpecStillHoldsAHiddenThemeToProveTheFilter() throws IOException {
        themes(true);
        themes(false);
    }

    @Test
    void everySampleIsAReleasedTheme() throws IOException {
        final Set<String> released = themes(false);
        final Set<String> hidden = themes(true);
        assertTrue(
                Collections.disjoint(released, hidden),
                "a theme is both released and hidden: " + released + " / " + hidden);

        final List<String> faults = new ArrayList<>();
        for (long seed = 0; seed < TEST_SEED_COUNT; seed++) {
            for (int samples = 1; samples <= released.size(); samples++) {
                final List<BenchmarkDungeonCommand.GenerationSample> picked =
                        BenchmarkDungeonCommand.tierFiveSamples(samples, seed);
                if (picked.size() != samples) {
                    faults.add("seed %d asked %d, got %d".formatted(seed, samples, picked.size()));
                    continue;
                }
                for (final BenchmarkDungeonCommand.GenerationSample sample : picked) {
                    final String name = sample.theme().getSerializedName();
                    if (hidden.contains(name)) {
                        faults.add(
                                "seed %d samples %d picked the hidden %s"
                                        .formatted(seed, samples, name));
                    } else if (!released.contains(name)) {
                        faults.add("seed %d picked an unknown theme %s".formatted(seed, name));
                    }
                }
            }
        }
        assertTrue(
                faults.isEmpty(),
                faults.size()
                        + " benchmark samples are wrong: "
                        + faults.subList(0, Math.min(MAX_REPORTED_FAULTS, faults.size())));
    }

    /** The most themes one run can sample: every released theme, and no hidden one. */
    @Test
    void theCommandAcceptsAtMostOneSamplePerReleasedTheme() throws IOException {
        assertEquals(
                themes(false).size(),
                BenchmarkDungeonCommand.releasedThemeCount(),
                "the samples bound must be the number of released themes");
    }
}

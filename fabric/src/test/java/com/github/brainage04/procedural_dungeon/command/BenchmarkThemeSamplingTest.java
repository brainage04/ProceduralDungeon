package com.github.brainage04.procedural_dungeon.command;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.Bootstrap;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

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

    private static @NotNull Set<String> themes() throws IOException {
        final Set<String> names = new TreeSet<>();
        try (Reader reader = Files.newBufferedReader(root().resolve(THEMES))) {
            final JsonObject spec = JsonParser.parseReader(reader).getAsJsonObject();
            for (final JsonElement element : spec.getAsJsonArray("themes")) {
                names.add(element.getAsJsonObject().get("name").getAsString());
            }
        }
        return names;
    }

    @Test
    void everySampleIsAThemeOfTheSpec() throws IOException {
        final Set<String> themes = themes();
        final List<String> faults = new ArrayList<>();
        for (long seed = 0; seed < TEST_SEED_COUNT; seed++) {
            for (int samples = 1; samples <= themes.size(); samples++) {
                final List<BenchmarkDungeonCommand.GenerationSample> picked =
                        BenchmarkDungeonCommand.tierFiveSamples(samples, seed);
                if (picked.size() != samples) {
                    faults.add("seed %d asked %d, got %d".formatted(seed, samples, picked.size()));
                    continue;
                }
                for (final BenchmarkDungeonCommand.GenerationSample sample : picked) {
                    final String name = sample.theme().getSerializedName();
                    if (!themes.contains(name)) {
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

    @Test
    void theCommandAcceptsAtMostOneSamplePerTheme() throws IOException {
        final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        BenchmarkDungeonCommand.initialize(dispatcher);
        final CommandNode<CommandSourceStack> samples =
                dispatcher
                        .getRoot()
                        .getChild("benchmarkdungeons")
                        .getChild("generation")
                        .getChild("samples");
        final ArgumentType<?> type =
                ((ArgumentCommandNode<CommandSourceStack, ?>) samples).getType();
        final int themes = themes().size();
        assertDoesNotThrow(() -> type.parse(new StringReader(String.valueOf(themes))));
        assertThrows(
                CommandSyntaxException.class,
                () -> type.parse(new StringReader(String.valueOf(themes + 1))));
    }
}

package com.github.brainage04.procedural_dungeon;

import com.google.common.collect.Lists;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestBatch;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public enum GameTestBatching {
    ;

    static final @NotNull String GATE_LIST = "/procedural_dungeon_gametest/gate-tests.txt";

    public static @NotNull List<GameTestBatch> arrange(final @NotNull List<GameTestBatch> batches) {
        final String tier = System.getProperty("procedural_dungeon.gametest.tier", "full");
        final Set<String> gate =
                switch (tier) {
                    case "full" -> null;
                    case "gate" -> gateTests(batches);
                    default ->
                            throw new IllegalArgumentException(
                                    "Unknown GameTest tier '" + tier + "': use full or gate");
                };
        final int cap =
                Math.max(
                        1,
                        Integer.getInteger(
                                "procedural_dungeon.gametest.batch_size", Integer.MAX_VALUE));
        final Map<BatchKey, List<GameTestInfo>> tests = new LinkedHashMap<>();
        for (final GameTestBatch batch : batches) {
            for (final GameTestInfo test : batch.gameTestInfos()) {
                if (gate == null || gate.contains(test.id().toString())) {
                    tests.computeIfAbsent(
                                    new BatchKey(batch.environment(), batch.dimension()),
                                    key -> new ArrayList<>())
                            .add(test);
                }
            }
        }
        final List<GameTestBatch> arranged = new ArrayList<>();
        tests.forEach(
                (key, keyTests) -> {
                    final List<List<GameTestInfo>> parts = Lists.partition(keyTests, cap);
                    for (int index = 0; index < parts.size(); index++) {
                        arranged.add(
                                new GameTestBatch(
                                        index,
                                        parts.get(index),
                                        key.environment(),
                                        key.dimension()));
                    }
                });
        return arranged;
    }

    private record BatchKey(
            @NotNull Holder<TestEnvironmentDefinition<?>> environment,
            @NotNull ResourceKey<Level> dimension) {}

    private static @NotNull Set<String> gateTests(final @NotNull List<GameTestBatch> batches) {
        final Set<String> gate = new LinkedHashSet<>();
        try (InputStream in = GameTestBatching.class.getResourceAsStream(GATE_LIST)) {
            if (in == null) {
                throw new IllegalStateException("Missing " + GATE_LIST);
            }
            new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .lines()
                    .map(String::strip)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .forEach(gate::add);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        final Set<String> missing = new LinkedHashSet<>(gate);
        batches.forEach(
                batch ->
                        batch.gameTestInfos()
                                .forEach(test -> missing.remove(test.id().toString())));
        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    GATE_LIST + " lists tests that are not registered: " + missing);
        }
        return gate;
    }
}

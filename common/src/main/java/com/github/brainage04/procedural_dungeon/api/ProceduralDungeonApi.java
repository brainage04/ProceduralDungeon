package com.github.brainage04.procedural_dungeon.api;

import com.github.brainage04.procedural_dungeon.api.impl.ApiDungeons;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonPlanner;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.rule.DungeonSwitches;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.NotNull;

public enum ProceduralDungeonApi {
    ;

    public static final int VERSION = 2;

    public static final int MIN_TIER = 1;

    public static final int MAX_BUILT_TIER = 5;

    public static final int MIN_DEPTH = 1;

    public static final int MAX_DEPTH = 20;

    public static final int MIN_ROOMS = 3;

    public static final int MAX_ROOMS = 100;

    private static final int @NotNull [] MAX_ROOMS_BY_TIER = {30, 50, 80, 100, 100};

    private static final @NotNull List<String> THEMES =
            Arrays.stream(EnumDungeonTheme.values())
                    .filter(theme -> !theme.hidden)
                    .map(EnumDungeonTheme::getSerializedName)
                    .toList();

    public static int maxRooms(final int tier) {
        return tier > MAX_BUILT_TIER ? Integer.MAX_VALUE : MAX_ROOMS_BY_TIER[builtTier(tier) - 1];
    }

    public static double roomScale(final int rooms) {
        return rooms <= MAX_ROOMS ? 1.0 : Math.sqrt(rooms / (double) MAX_ROOMS);
    }

    public static int builtTier(final int tier) {
        if (tier < MIN_TIER) {
            throw new IllegalArgumentException(
                    "Dungeon tier must be %d or more: %d".formatted(MIN_TIER, tier));
        }
        return Math.min(tier, MAX_BUILT_TIER);
    }

    public static @NotNull List<String> themes() {
        return THEMES;
    }

    public static boolean flooded(final @NotNull String theme) {
        return EnumDungeonTheme.find(theme).map(found -> found.flooded).orElse(false);
    }

    public static @NotNull Optional<BlockState> themeGround(final @NotNull String theme) {
        return EnumDungeonTheme.find(theme)
                .map(found -> found.shapeReplacements)
                .map(EnumDungeonTheme.ShapeReplacementSpec::fallback)
                .flatMap(ProceduralDungeonApi::block);
    }

    private static @NotNull Optional<BlockState> block(final @NotNull String id) {
        final Identifier identifier = Identifier.tryParse(id);
        return identifier == null
                ? Optional.empty()
                : BuiltInRegistries.BLOCK.getOptional(identifier).map(Block::defaultBlockState);
    }

    public static @NotNull CompletableFuture<Optional<IDungeonPlan>> plan(
            final @NotNull MinecraftServer server, final @NotNull DungeonRequest request) {
        return DungeonPlanner.plan(server, request);
    }

    public static @NotNull IDungeonHandle build(
            final @NotNull ServerLevel level,
            final @NotNull IDungeonPlan plan,
            final @NotNull BlockPos origin,
            final @NotNull BuildOptions options) {
        return ApiDungeons.build(level, plan, origin, options);
    }

    public static @NotNull Optional<IDungeonHandle> handle(
            final @NotNull ServerLevel level, final @NotNull UUID id) {
        return ApiDungeons.handle(level, id);
    }

    public static void forget(final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        ApiDungeons.forget(level, box);
    }

    public static @NotNull IDungeonHandle reset(final @NotNull IDungeonHandle handle) {
        return ApiDungeons.reset(handle);
    }

    public static void listen(final @NotNull IDungeonListener listener) {
        ApiDungeons.listen(listener);
    }

    public static void naturalGeneration(final @NotNull Predicate<ResourceKey<Level>> enabled) {
        DungeonSwitches.setNaturalGeneration(enabled);
    }

    public static void globalMechanics(final @NotNull Predicate<ServerLevel> enabled) {
        DungeonSwitches.setGlobalMechanics(enabled);
    }

    public static void eliteLoot(
            final @NotNull BiFunction<ServerLevel, ResourceKey<LootTable>, ResourceKey<LootTable>>
                            redirect) {
        DungeonSwitches.setEliteLoot(redirect);
    }
}

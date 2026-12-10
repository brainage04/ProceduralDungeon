package com.github.brainage04.procedural_dungeon.rule;

import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class DungeonSwitches {
    private static volatile @NotNull Predicate<ResourceKey<Level>> naturalGeneration =
            dimension -> true;
    private static volatile @NotNull Predicate<ServerLevel> globalMechanics = level -> true;
    private static volatile @NotNull BiFunction<
                    ServerLevel, ResourceKey<LootTable>, ResourceKey<LootTable>>
            eliteLoot = (level, table) -> table;
    private static volatile @Nullable MinecraftServer server;

    private DungeonSwitches() {}

    public static void setNaturalGeneration(final @NotNull Predicate<ResourceKey<Level>> enabled) {
        naturalGeneration = Objects.requireNonNull(enabled);
    }

    public static void setGlobalMechanics(final @NotNull Predicate<ServerLevel> enabled) {
        globalMechanics = Objects.requireNonNull(enabled);
    }

    public static void setEliteLoot(
            final @NotNull BiFunction<ServerLevel, ResourceKey<LootTable>, ResourceKey<LootTable>>
                            redirect) {
        eliteLoot = Objects.requireNonNull(redirect);
    }

    public static @NotNull ResourceKey<LootTable> eliteLoot(
            final @NotNull ServerLevel level, final @NotNull ResourceKey<LootTable> table) {
        return Objects.requireNonNull(eliteLoot.apply(level, table));
    }

    public static void serverStarting(final @NotNull MinecraftServer starting) {
        server = starting;
    }

    public static void serverStopped(final @NotNull MinecraftServer stopped) {
        if (server == stopped) {
            server = null;
        }
    }

    public static boolean naturalGeneration(final @NotNull ResourceKey<Level> dimension) {
        final MinecraftServer current = server;
        if (current != null && !current.getGameRules().get(DungeonGameRules.NATURAL_GENERATION)) {
            return false;
        }
        return naturalGeneration.test(dimension);
    }

    public static boolean globalMechanics(final @Nullable Level level) {
        return !(level instanceof ServerLevel serverLevel) || globalMechanics.test(serverLevel);
    }

    public static boolean grindstoneSalvage(final @Nullable Level level) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return true;
        }
        return serverLevel.getGameRules().get(DungeonGameRules.GRINDSTONE_SALVAGE)
                && globalMechanics.test(serverLevel);
    }
}

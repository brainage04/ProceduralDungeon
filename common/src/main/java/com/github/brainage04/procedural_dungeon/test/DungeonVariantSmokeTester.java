package com.github.brainage04.procedural_dungeon.test;

import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.PlaceCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public enum DungeonVariantSmokeTester {
    ;

    public static final int DEFAULT_COUNT = 12;
    public static final int DEFAULT_SPACING = 192;
    public static final long DEFAULT_SEED = 0x5EED_0D06E0DEL;
    private static final int PRELOAD_CHUNK_RADIUS = 8;

    public record Result(int attempted, @NotNull List<String> variants) {}

    public static @NotNull Result placeRandomVariants(
            final @NotNull CommandSourceStack source,
            final int count,
            final int spacing,
            final long seed)
            throws CommandSyntaxException {
        final BlockPos origin = BlockPos.containing(source.getPosition());
        return placeRandomVariants(source, origin, count, spacing, seed);
    }

    public static @NotNull Result placeRandomVariants(
            final @NotNull CommandSourceStack source,
            final @NotNull BlockPos origin,
            final int count,
            final int spacing,
            final long seed)
            throws CommandSyntaxException {
        final List<String> variants = new ArrayList<>(getVariantKeys());
        Collections.shuffle(variants, new Random(seed));

        final int attempts = Math.min(count, variants.size());
        final int columns = (int) Math.ceil(Math.sqrt(attempts));
        final List<String> placed = new ArrayList<>(attempts);
        final ServerLevel world = source.getLevel();

        for (int i = 0; i < attempts; i++) {
            final String variant = variants.get(i);
            final BlockPos pos = origin.offset((i % columns) * spacing, 0, (i / columns) * spacing);
            loadNearbyChunks(world, pos, PRELOAD_CHUNK_RADIUS);

            final ResourceKey<Structure> key =
                    RegistryKeyUtils.create(Registries.STRUCTURE, variant);
            final Holder.Reference<Structure> structure =
                    source.getServer()
                            .registryAccess()
                            .lookupOrThrow(Registries.STRUCTURE)
                            .getOrThrow(key);
            PlaceCommand.placeStructure(
                    source.withPosition(Vec3.atBottomCenterOf(pos)), structure, pos);
            placed.add(variant);
        }

        return new Result(attempts, placed);
    }

    public static @NotNull List<String> getVariantKeys() {
        final List<String> variants = new ArrayList<>();

        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
                variants.add(RegistryKeyUtils.getKeyString(theme, tier));
            }
        }

        return variants;
    }

    private static void loadNearbyChunks(
            final @NotNull ServerLevel world, final @NotNull BlockPos pos, final int radius) {
        final ChunkPos center = ChunkPos.containing(pos);

        for (int x = center.x() - radius; x <= center.x() + radius; x++) {
            for (int z = center.z() - radius; z <= center.z() + radius; z++) {
                world.getChunk(x, z);
            }
        }
    }
}

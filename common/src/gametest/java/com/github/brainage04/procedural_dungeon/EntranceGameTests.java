package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import org.jetbrains.annotations.NotNull;

/** Surface entrances, the pieces natural dungeons and surface-entrance builds start from. */
public enum EntranceGameTests {
    ;

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "entrance_falling_blocks_rest_on_the_entrance",
                        EntranceGameTests::fallingBlocksRestOnTheEntrance));
    }

    /**
     * Every gravel, sand or other falling block a tier 1 entrance of every theme places stands on a
     * block: one over the shaft's air falls into the shaft as soon as anything updates it, and on a
     * live level at once. The world round each entrance is stone, so only the entrance's own air
     * can be under a falling block.
     */
    public static void fallingBlocksRestOnTheEntrance(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<String> faults = new ArrayList<>();
        int entrances = 0;
        final Set<Identifier> themesWithEntrances = new HashSet<>();
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            final Identifier poolId =
                    ProceduralDungeon.of(
                            RegistryKeyUtils.getKeyString(theme, EnumDungeonTier.TIER_1)
                                    + "/entrance");
            final StructureTemplatePool pool =
                    level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL).getValue(poolId);
            if (pool == null) {
                continue;
            }
            themesWithEntrances.add(poolId);
            final Set<Identifier> seen = new HashSet<>();
            for (final Pair<StructurePoolElement, Integer> entry : pool.getTemplates()) {
                if (!(entry.getFirst() instanceof VariantSinglePoolElement entrance)
                        || !seen.add(entrance.templateLocation())) {
                    continue;
                }
                entrances++;
                final StagedDungeonPieceSpec piece = PlacedFloors.placePiece(level, entrance);
                final BoundingBox box = piece.boundingBox();
                for (final BlockPos pos :
                        BlockPos.betweenClosed(
                                box.minX(),
                                box.minY() + 1,
                                box.minZ(),
                                box.maxX(),
                                box.maxY(),
                                box.maxZ())) {
                    final BlockState state = level.getBlockState(pos);
                    if (state.getBlock() instanceof FallingBlock
                            && FallingBlock.isFree(level.getBlockState(pos.below()))) {
                        faults.add(
                                "%s %s: %s at %s"
                                        .formatted(
                                                theme.getSerializedName(),
                                                entrance.templateLocation().getPath(),
                                                state.getBlock().getDescriptionId(),
                                                pos.subtract(piece.position()).toShortString()));
                    }
                }
            }
        }
        helper.assertTrue(
                themesWithEntrances.size() >= 10,
                "Too few themes have a surface entrance: " + themesWithEntrances);
        helper.assertTrue(
                faults.isEmpty(),
                faults.size()
                        + " falling blocks of "
                        + entrances
                        + " entrances hang over air: "
                        + faults.subList(0, Math.min(10, faults.size())));
        helper.succeed();
    }
}

package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonTier;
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

/** Surface entrances, the pieces natural dungeons and surface-entrance builds start from. */
public final class EntranceGameTests {
    private EntranceGameTests() {}

    public static List<DungeonGameTestSuite.TestCase> tests() {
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
    public static void fallingBlocksRestOnTheEntrance(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> faults = new ArrayList<>();
        int entrances = 0;
        Set<Identifier> themesWithEntrances = new HashSet<>();
        for (DungeonTheme theme : DungeonTheme.values()) {
            Identifier poolId =
                    ProceduralDungeon.of(
                            RegistryKeyUtils.getKeyString(theme, DungeonTier.TIER_1) + "/entrance");
            StructureTemplatePool pool =
                    level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL).getValue(poolId);
            if (pool == null) {
                continue;
            }
            themesWithEntrances.add(poolId);
            Set<Identifier> seen = new HashSet<>();
            for (Pair<StructurePoolElement, Integer> entry : pool.getTemplates()) {
                if (!(entry.getFirst() instanceof VariantSinglePoolElement entrance)
                        || !seen.add(entrance.templateLocation())) {
                    continue;
                }
                entrances++;
                StagedDungeonPieceSpec piece = PlacedFloors.placePiece(level, entrance);
                BoundingBox box = piece.boundingBox();
                for (BlockPos pos :
                        BlockPos.betweenClosed(
                                box.minX(),
                                box.minY() + 1,
                                box.minZ(),
                                box.maxX(),
                                box.maxY(),
                                box.maxZ())) {
                    BlockState state = level.getBlockState(pos);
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

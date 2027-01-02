package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.api.BuildOptions;
import com.github.brainage04.procedural_dungeon.api.DungeonRequest;
import com.github.brainage04.procedural_dungeon.api.IDungeonHandle;
import com.github.brainage04.procedural_dungeon.api.IDungeonPlan;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonPlanner;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;

public enum PlacementBoundaryGameTests {
    ;

    public static void rotatedChunkClipsMatchVanilla(final @NotNull GameTestHelper helper) {
        final BlockPos origin = new BlockPos(-16, 60, 15);
        for (final Rotation rotation : Rotation.values()) {
            final StructurePlaceSettings settings =
                    new StructurePlaceSettings().setRotation(rotation);
            for (final BoundingBox clip :
                    List.of(
                            new BoundingBox(-32, 60, 0, -17, 61, 15),
                            new BoundingBox(-16, 60, 16, -1, 61, 31),
                            new BoundingBox(-16, 60, 15, -16, 60, 15))) {
                final BoundingBox local =
                        VariantSinglePoolElement.localClip(clip, origin, rotation);
                for (final BlockPos cell : BlockPos.betweenClosed(-17, -1, -17, 17, 2, 17)) {
                    final BlockPos at =
                            StructureTemplate.calculateRelativePosition(settings, cell)
                                    .offset(origin);
                    if (local.isInside(cell) != clip.isInside(at)) {
                        helper.fail("Clip " + clip + " disagrees at " + at + " for " + rotation);
                        return;
                    }
                }
            }
        }
        final long seed = VariantSinglePoolElement.lootSeed(0L, BlockPos.ZERO);
        helper.assertTrue(seed != 0L, "A chest at the origin must not reroll on open");
        helper.assertTrue(
                seed == VariantSinglePoolElement.lootSeed(0L, BlockPos.ZERO),
                "Retrying the same placement changed the loot");
        helper.assertTrue(
                seed != VariantSinglePoolElement.lootSeed(0L, BlockPos.ZERO.west()),
                "Adjacent chunks must not share the same chest seed");
        helper.succeed();
    }

    public static void apiRejectsWorldEdgeOverruns(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final IDungeonPlan plan =
                DungeonPlanner.planNow(
                                level.getServer(),
                                new DungeonRequest("cobblestone", 1, 8, 0L, false))
                        .orElseThrow();
        final BoundingBox box = plan.bounds();
        final int y = level.getMinY() - box.minY();
        for (final BlockPos pos :
                List.of(
                        new BlockPos(30_000_000 - box.maxX(), y, 0),
                        new BlockPos(-30_000_001 - box.minX(), y, 0),
                        new BlockPos(0, y, 30_000_000 - box.maxZ()),
                        new BlockPos(0, y, -30_000_001 - box.minZ()),
                        new BlockPos(Integer.MAX_VALUE, y, 0),
                        new BlockPos(0, Integer.MIN_VALUE, 0),
                        new BlockPos(0, level.getMaxY() + 1 - box.maxY(), 0))) {
            final IDungeonHandle handle;
            try {
                handle = ProceduralDungeonApi.build(level, plan, pos, BuildOptions.DEFAULT);
            } catch (IllegalArgumentException expected) {
                continue;
            }
            handle.cancel();
            helper.fail("An out-of-world build was queued at " + pos);
            return;
        }
        helper.succeed();
    }
}

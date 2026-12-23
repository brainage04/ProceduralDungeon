package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.api.DungeonRequest;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonPlanner;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.EnumDungeonPieceKind;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public enum DrownedDepthsGameTests {
    ;

    static final int BREATH_REACH = 15;

    private static final int SETTLE_TICKS = 100;

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "drowned_depths_joins_the_rotation_and_plans_every_tier",
                        DrownedDepthsGameTests::joinsRotationAndPlansEveryTier),
                new DungeonGameTestSuite.TestCase(
                        "drowned_depths_floor_is_reachable_and_breathable",
                        DrownedDepthsGameTests::floorIsReachableAndBreathable),
                new DungeonGameTestSuite.TestCase(
                        "drowned_depths_drowned_carry_tridents_from_tier_3",
                        DrownedDepthsGameTests::drownedCarryTridentsFromTier3),
                new DungeonGameTestSuite.TestCase(
                        "drowned_depths_forge_floor_does_not_drag_a_swimmer_down",
                        DrownedDepthsGameTests::forgeFloorDoesNotDragASwimmerDown),
                new DungeonGameTestSuite.TestCase(
                        "drowned_depths_sluice_room_keeps_its_own_water",
                        DrownedDepthsGameTests::sluiceRoomKeepsItsOwnWater));
    }

    public static void sluiceRoomKeepsItsOwnWater(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final ResourceKey<StructureTemplatePool> poolKey =
                RegistryKeyUtils.create(
                        Registries.TEMPLATE_POOL,
                        RegistryKeyUtils.getKeyString(
                                        EnumDungeonTheme.DROWNED_DEPTHS, EnumDungeonTier.TIER_1)
                                + "/hallway/room");
        final Identifier sluice = DungeonPuzzleRooms.EnumPuzzle.SLUICE.template();
        final StructurePoolElement element =
                level
                        .registryAccess()
                        .lookupOrThrow(Registries.TEMPLATE_POOL)
                        .getOrThrow(poolKey)
                        .value()
                        .getShuffledTemplates(RandomSource.create(0))
                        .stream()
                        .filter(
                                candidate ->
                                        candidate instanceof VariantSinglePoolElement variant
                                                && variant.templateLocation().equals(sluice))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new AssertionError(
                                                "The drowned_depths room pool must offer the"
                                                        + " sluice room"));
        final StagedDungeonPieceSpec piece = PlacedFloors.placePiece(level, element);
        final StructurePlaceSettings settings =
                new StructurePlaceSettings().setRotation(piece.rotation());
        final StructureTemplate template = level.getStructureTemplateManager().getOrCreate(sluice);
        final List<String> changed = new ArrayList<>();
        int water = 0;
        for (final StructureTemplate.StructureBlockInfo cell :
                template.filterBlocks(piece.position(), settings, Blocks.WATER)) {
            water++;
            final BlockState placed = level.getBlockState(cell.pos());
            if (!placed.equals(cell.state())) {
                changed.add(cell.pos() + " " + cell.state() + " became " + placed);
            }
        }
        for (final StructureTemplate.StructureBlockInfo cell :
                template.filterBlocks(piece.position(), settings, Blocks.AIR)) {
            if (!level.getFluidState(cell.pos()).isEmpty()) {
                changed.add(cell.pos() + " air became " + level.getBlockState(cell.pos()));
            }
        }
        helper.assertTrue(water > 0, "The sluice template must hold water");
        helper.assertTrue(
                changed.isEmpty(),
                changed.size()
                        + " sluice cells differ from the template: "
                        + changed.subList(0, Math.min(8, changed.size())));
        helper.succeed();
    }

    public static void forgeFloorDoesNotDragASwimmerDown(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<String> faults = new ArrayList<>();
        int forges = 0;
        for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
            final StagedDungeonLayout floor =
                    PlacedFloors.placeFloor(level, EnumDungeonTheme.DROWNED_DEPTHS, tier);
            for (final StagedDungeonPieceSpec piece : floor.pieces()) {
                final BoundingBox box = piece.boundingBox();
                for (final BlockPos pos :
                        BlockPos.betweenClosed(
                                box.minX(),
                                box.minY(),
                                box.minZ(),
                                box.maxX(),
                                box.maxY(),
                                box.maxZ())) {
                    if (!level.getFluidState(pos).is(FluidTags.WATER)) {
                        continue;
                    }
                    final BlockState below = level.getBlockState(pos.below());
                    if (below.is(BlockTags.ENABLES_BUBBLE_COLUMN_DRAG_DOWN)
                            || below.is(BlockTags.ENABLES_BUBBLE_COLUMN_PUSH_UP)) {
                        faults.add(
                                "water at %s stands on %s"
                                        .formatted(pos.toShortString(), below.getBlock()));
                    }
                }
                if (EnumDungeonPieceKind.of(piece.element()) == EnumDungeonPieceKind.WORKSHOP) {
                    forges++;
                }
            }
        }
        helper.assertTrue(forges > 0, "The floors must hold smith rooms with a forge");
        helper.assertTrue(
                faults.isEmpty(),
                faults.size()
                        + " water cells drag a swimmer down or hurt one: "
                        + faults.subList(0, Math.min(8, faults.size())));
        helper.succeed();
    }

    public static void joinsRotationAndPlansEveryTier(final @NotNull GameTestHelper helper) {
        final EnumDungeonTheme theme =
                EnumDungeonTheme.find("drowned_depths")
                        .orElseThrow(() -> helper.assertionException("drowned_depths is missing"));
        helper.assertTrue(
                theme.flooded && !theme.hidden, "drowned_depths must be flooded and not hidden");
        helper.assertTrue(
                ProceduralDungeonApi.flooded(theme.getSerializedName()),
                "flooded() must report drowned_depths as flooded");
        helper.assertTrue(
                ProceduralDungeonApi.themes().contains(theme.getSerializedName()),
                "themes() must list drowned_depths");
        helper.assertTrue(
                ProceduralDungeonApi.themes().size() == EnumDungeonTheme.values().length,
                "themes() must list every theme");
        final ServerLevel level = helper.getLevel();
        helper.assertTrue(
                level.registryAccess()
                        .lookupOrThrow(Registries.STRUCTURE_SET)
                        .listElements()
                        .flatMap(set -> set.value().structures().stream())
                        .noneMatch(
                                entry ->
                                        entry.structure()
                                                .unwrapKey()
                                                .orElseThrow()
                                                .identifier()
                                                .getPath()
                                                .contains("/drowned_depths/")),
                "drowned_depths must not generate naturally");
        for (int tier = ProceduralDungeonApi.MIN_TIER;
                tier <= ProceduralDungeonApi.MAX_BUILT_TIER;
                tier++) {
            boolean planned = false;
            for (long seed = 0; seed < 4 && !planned; seed++) {
                planned =
                        DungeonPlanner.planNow(
                                        level.getServer(),
                                        new DungeonRequest(
                                                theme.getSerializedName(), tier, 2, seed, false))
                                .isPresent();
            }
            helper.assertTrue(
                    planned,
                    "No seed of 0-3 planned a tier %d drowned_depths floor".formatted(tier));
        }
        helper.succeed();
    }

    public static void floorIsReachableAndBreathable(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final StagedDungeonLayout floor =
                PlacedFloors.placeFloor(
                        level, EnumDungeonTheme.DROWNED_DEPTHS, EnumDungeonTier.TIER_2);
        PlacedFloors.forceChunks(level, floor, true);
        helper.runAfterDelay(
                SETTLE_TICKS,
                () -> {
                    final Set<BlockPos> open = new HashSet<>();
                    final Set<BlockPos> air = new HashSet<>();
                    int water = 0;
                    StagedDungeonPieceSpec start = null;
                    for (final StagedDungeonPieceSpec piece : floor.pieces()) {
                        if (start == null
                                && EnumDungeonPieceKind.of(piece.element())
                                        == EnumDungeonPieceKind.START) {
                            start = piece;
                        }
                        for (final BlockPos cell : cells(piece.boundingBox())) {
                            final BlockState state = level.getBlockState(cell);
                            if (!state.getCollisionShape(level, cell).isEmpty()
                                    && !(state.getBlock() instanceof DoorBlock)) {
                                continue;
                            }
                            final BlockPos at = cell.immutable();
                            open.add(at);
                            if (level.getFluidState(at).is(FluidTags.WATER)) {
                                water++;
                            } else if (state.isAir()) {
                                air.add(at);
                            }
                        }
                    }
                    helper.assertTrue(start != null, "The floor has no start room");
                    helper.assertTrue(water > 0, "A drowned_depths floor must be flooded");
                    helper.assertTrue(!air.isEmpty(), "A drowned_depths floor must keep air");

                    final Set<BlockPos> reached = new HashSet<>();
                    final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
                    for (final BlockPos cell : cells(start.boundingBox())) {
                        if (open.contains(cell) && reached.add(cell.immutable())) {
                            queue.add(cell.immutable());
                        }
                    }
                    walk(open, reached, queue, null);
                    final List<String> unreached = new ArrayList<>();
                    for (final StagedDungeonPieceSpec piece : floor.pieces()) {
                        boolean hasOpen = false;
                        boolean hit = false;
                        for (final BlockPos cell : cells(piece.boundingBox())) {
                            hasOpen |= open.contains(cell);
                            if (reached.contains(cell)) {
                                hit = true;
                                break;
                            }
                        }
                        if (hasOpen && !hit) {
                            unreached.add(
                                    EnumDungeonPieceKind.of(piece.element())
                                            + " at "
                                            + piece.position());
                        }
                    }
                    helper.assertTrue(
                            unreached.isEmpty(),
                            unreached.size()
                                    + " pieces cannot be reached from the start room: "
                                    + unreached.subList(0, Math.min(8, unreached.size())));

                    final Map<BlockPos, Integer> breath = new HashMap<>();
                    final ArrayDeque<BlockPos> fromAir = new ArrayDeque<>();
                    for (final BlockPos cell : air) {
                        if (reached.contains(cell)) {
                            breath.put(cell, 0);
                            fromAir.add(cell);
                        }
                    }
                    walk(reached, null, fromAir, breath);
                    final List<String> breathless = new ArrayList<>();
                    for (final BlockPos cell : reached) {
                        final int steps = breath.getOrDefault(cell, Integer.MAX_VALUE);
                        if (steps > BREATH_REACH) {
                            breathless.add(
                                    cell
                                            + (steps == Integer.MAX_VALUE
                                                    ? " (no air)"
                                                    : " (" + steps + " steps)"));
                        }
                    }
                    final List<String> wetPuzzles = new ArrayList<>();
                    for (final StagedDungeonPieceSpec piece : floor.pieces()) {
                        if (EnumDungeonPieceKind.of(piece.element())
                                        != EnumDungeonPieceKind.PUZZLE_ROOM
                                || !(piece.element() instanceof VariantSinglePoolElement variant)
                                || !level.getStructureTemplateManager()
                                        .getOrCreate(variant.templateLocation())
                                        .filterBlocks(
                                                piece.position(),
                                                new StructurePlaceSettings()
                                                        .setRotation(piece.rotation()),
                                                Blocks.WATER)
                                        .isEmpty()) {
                            continue;
                        }
                        int wet = 0;
                        for (final BlockPos cell : cells(piece.boundingBox())) {
                            if (!level.getFluidState(cell).isEmpty()) {
                                wet++;
                            }
                        }
                        if (wet > 0) {
                            wetPuzzles.add(
                                    variant.templateLocation()
                                            + " at "
                                            + piece.position()
                                            + ": "
                                            + wet
                                            + " wet cells");
                        }
                    }
                    PlacedFloors.forceChunks(level, floor, false);
                    helper.assertTrue(
                            breathless.isEmpty(),
                            breathless.size()
                                    + " reachable cells lie more than "
                                    + BREATH_REACH
                                    + " steps from air: "
                                    + breathless.subList(0, Math.min(8, breathless.size())));
                    helper.assertTrue(
                            wetPuzzles.isEmpty(), "Puzzle rooms let the flood in: " + wetPuzzles);
                    helper.succeed();
                });
    }

    public static void drownedCarryTridentsFromTier3(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos spawner = helper.absolutePos(BlockPos.ZERO);
        helper.assertTrue(
                held(
                        level,
                        EnumDungeonTheme.DROWNED_DEPTHS,
                        DungeonMobEffects.TRIDENT_TIER,
                        spawner),
                "A tier 3 drowned_depths drowned must hold a trident");
        helper.assertTrue(
                held(level, EnumDungeonTheme.DROWNED_DEPTHS, EnumDungeonTier.TIER_5.tier, spawner),
                "A tier 5 drowned_depths drowned must hold a trident");
        helper.assertTrue(
                heldWithRod(level, EnumDungeonTheme.DROWNED_DEPTHS, DungeonMobEffects.TRIDENT_TIER),
                "A tier 3 drowned_depths drowned vanilla armed with a fishing rod must still hold"
                        + " a trident");
        helper.assertFalse(
                held(
                        level,
                        EnumDungeonTheme.DROWNED_DEPTHS,
                        DungeonMobEffects.TRIDENT_TIER - 1,
                        spawner),
                "A tier 2 drowned_depths drowned must keep an empty hand");
        helper.assertFalse(
                heldWithRod(
                        level, EnumDungeonTheme.DROWNED_DEPTHS, DungeonMobEffects.TRIDENT_TIER - 1),
                "A tier 2 drowned_depths drowned must keep the rod vanilla gave it");
        helper.assertFalse(
                held(level, EnumDungeonTheme.OCEAN_RUIN, EnumDungeonTier.TIER_5.tier, spawner),
                "An ocean_ruin drowned must not gain a trident");
        helper.succeed();
    }

    private static boolean held(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final int tier,
            final @NotNull BlockPos spawner) {
        return held(level, theme, tier, spawner, null);
    }

    private static boolean heldWithRod(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final int tier) {
        return held(level, theme, tier, BlockPos.ZERO, Items.FISHING_ROD);
    }

    private static boolean held(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final int tier,
            final @NotNull BlockPos spawner,
            final @Nullable Item vanilla) {
        final Drowned drowned = EntityTypes.DROWNED.create(level, EntitySpawnReason.SPAWNER);
        if (drowned == null) {
            throw new AssertionError("Could not create a drowned");
        }
        if (vanilla != null) {
            drowned.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(vanilla));
        }
        DungeonMobEffects.apply(drowned, tier, theme, spawner);
        final boolean trident = drowned.getMainHandItem().is(Items.TRIDENT);
        drowned.remove(Entity.RemovalReason.DISCARDED);
        return trident;
    }

    private static void walk(
            final @NotNull Set<BlockPos> cells,
            final @Nullable Set<BlockPos> seen,
            final @NotNull ArrayDeque<BlockPos> queue,
            final @Nullable Map<BlockPos, Integer> steps) {
        while (!queue.isEmpty()) {
            final BlockPos cell = queue.poll();
            for (final Direction direction : Direction.values()) {
                final BlockPos next = cell.relative(direction);
                if (!cells.contains(next)) {
                    continue;
                }
                if (steps != null) {
                    if (!steps.containsKey(next)) {
                        steps.put(next, steps.get(cell) + 1);
                        queue.add(next);
                    }
                } else if (seen.add(next)) {
                    queue.add(next);
                }
            }
        }
    }

    private static @NotNull Iterable<BlockPos> cells(final @NotNull BoundingBox box) {
        return BlockPos.betweenClosed(
                box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }
}

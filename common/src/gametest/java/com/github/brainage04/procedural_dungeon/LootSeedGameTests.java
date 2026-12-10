package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.command.GenerateDungeonCommand;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.NotNull;

/**
 * Each dungeon chest rolls its own loot. The owner's report of 29 Oct (two enchanter chests holding
 * the same three enchantments) was a shared {@code LootTableSeed}: a piece is placed in parts, one
 * part per chunk, and every part restarts the placement RNG from the piece's seed, so two chests of
 * one room in different parts drew the same first value.
 */
public enum LootSeedGameTests {
    ;

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "loot_seeds_are_independent_of_placement_parts",
                        LootSeedGameTests::lootSeedsAreIndependentOfPlacementParts));
    }

    public static void lootSeedsAreIndependentOfPlacementParts(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        int checked = 0;
        for (final Placement placement : placements(helper)) {
            final String label = placement.label();
            final StagedDungeonLayout layout =
                    GenerateDungeonCommand.compileLayout(
                                    level,
                                    placement.theme(),
                                    placement.tier(),
                                    placement.depth(),
                                    placement.origin())
                            .orElseThrow(() -> new AssertionError("Layout must compile: " + label));
            placeAsTheJobDoes(level, layout);
            final List<Chest> chests = chests(level, layout);
            helper.assertTrue(
                    chests.size() > 1,
                    "A dungeon must hold several chests: " + label + ", found " + chests.size());

            final Map<Long, List<Chest>> bySeed = new LinkedHashMap<>();
            for (final Chest chest : chests) {
                bySeed.computeIfAbsent(chest.seed(), seed -> new ArrayList<>()).add(chest);
            }
            final List<String> shared = new ArrayList<>();
            bySeed.forEach(
                    (seed, group) -> {
                        if (group.size() > 1) {
                            shared.add(seed + " held by " + group);
                        }
                    });
            helper.assertTrue(
                    shared.isEmpty(),
                    label
                            + ": every chest must roll its own loot, but "
                            + shared.size()
                            + " seed(s) are shared: "
                            + shared);
            for (final Chest chest : chests) {
                helper.assertTrue(
                        chest.seed() != 0L,
                        "A chest must carry its own seed, not the 0 that rerolls on open: "
                                + chest);
            }

            // A replay of the same dungeon rolls the same loot: after a restart a chest must not
            // change what it holds for the same position.
            final Map<BlockPos, Long> before = seedsByPos(chests);
            placeAsTheJobDoes(level, layout);
            helper.assertTrue(
                    before.equals(seedsByPos(chests(level, layout))),
                    "Replacing a dungeon must reproduce its chest seeds: " + label);

            checked += chests.size();
        }
        helper.assertTrue(
                checked >= 20, "The test must see the chests of a whole dungeon, saw " + checked);
        helper.succeed();
    }

    /**
     * The dungeon the owner reported (crimson, floor 4 of 5) at three origins, so the rooms land in
     * different places within their chunks, and a second, smaller one.
     */
    private static @NotNull List<Placement> placements(final @NotNull GameTestHelper helper) {
        final BlockPos base = helper.absolutePos(BlockPos.ZERO);
        return List.of(
                new Placement(
                        EnumDungeonTheme.CRIMSON_FOREST,
                        EnumDungeonTier.TIER_4,
                        4,
                        base.offset(-6144, 0, -6144)),
                new Placement(
                        EnumDungeonTheme.CRIMSON_FOREST,
                        EnumDungeonTier.TIER_4,
                        4,
                        base.offset(-6144 + 7, 0, -6144 + 3)),
                new Placement(
                        EnumDungeonTheme.CRIMSON_FOREST,
                        EnumDungeonTier.TIER_4,
                        4,
                        base.offset(-4608, 0, -4608)),
                new Placement(
                        EnumDungeonTheme.COBBLESTONE,
                        EnumDungeonTier.TIER_2,
                        2,
                        base.offset(6144, 0, 6144)));
    }

    /**
     * Places every piece the way {@link
     * com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonJob} does: a puzzle
     * room whole, every other piece in parts of one chunk, each part restarting the placement
     * random from the piece's seed.
     */
    private static void placeAsTheJobDoes(
            final @NotNull ServerLevel level, final @NotNull StagedDungeonLayout layout) {
        for (final StagedDungeonPieceSpec piece : layout.pieces()) {
            final BoundingBox box = piece.boundingBox();
            if (isPuzzleRoom(piece)) {
                placePart(level, piece, box);
                continue;
            }
            for (int chunkX = SectionPos.blockToSectionCoord(box.minX());
                    chunkX <= SectionPos.blockToSectionCoord(box.maxX());
                    chunkX++) {
                for (int chunkZ = SectionPos.blockToSectionCoord(box.minZ());
                        chunkZ <= SectionPos.blockToSectionCoord(box.maxZ());
                        chunkZ++) {
                    placePart(level, piece, clip(box, chunkX, chunkZ));
                }
            }
        }
    }

    private static void placePart(
            final @NotNull ServerLevel level,
            final @NotNull StagedDungeonPieceSpec piece,
            final @NotNull BoundingBox part) {
        final RandomSource random =
                RandomSource.create(level.getSeed() ^ piece.position().asLong());
        piece.element()
                .place(
                        level.getStructureTemplateManager(),
                        level,
                        level.structureManager(),
                        level.getChunkSource().getGenerator(),
                        piece.position(),
                        BlockPos.ZERO,
                        piece.rotation(),
                        part,
                        random,
                        LiquidSettings.IGNORE_WATERLOGGING,
                        false);
    }

    private static boolean isPuzzleRoom(final @NotNull StagedDungeonPieceSpec piece) {
        return piece.element() instanceof VariantSinglePoolElement variant
                && DungeonPuzzleRooms.isPuzzle(variant.templateLocation());
    }

    private static @NotNull BoundingBox clip(
            final @NotNull BoundingBox box, final int chunkX, final int chunkZ) {
        final int minX = SectionPos.sectionToBlockCoord(chunkX);
        final int minZ = SectionPos.sectionToBlockCoord(chunkZ);
        return new BoundingBox(
                Math.max(box.minX(), minX),
                box.minY(),
                Math.max(box.minZ(), minZ),
                Math.min(box.maxX(), minX + 15),
                box.maxY(),
                Math.min(box.maxZ(), minZ + 15));
    }

    /**
     * Every container the layout places, read from the templates so nothing in the area is missed.
     */
    private static @NotNull List<Chest> chests(
            final @NotNull ServerLevel level, final @NotNull StagedDungeonLayout layout) {
        final Map<BlockPos, Chest> chests = new LinkedHashMap<>();
        final StructureTemplateManager templates = level.getStructureTemplateManager();
        for (final StagedDungeonPieceSpec piece : layout.pieces()) {
            if (!(piece.element() instanceof VariantSinglePoolElement variant)) {
                continue;
            }
            final StructureTemplate template = templates.getOrCreate(variant.templateLocation());
            final StructurePlaceSettings settings =
                    new StructurePlaceSettings().setRotation(piece.rotation());
            for (final StructureTemplate.Palette palette : template.palettes) {
                for (final StructureTemplate.StructureBlockInfo block : palette.blocks()) {
                    if (block.nbt() == null || !block.nbt().contains("LootTable")) {
                        continue;
                    }
                    final BlockPos at =
                            StructureTemplate.calculateRelativePosition(settings, block.pos())
                                    .offset(piece.position());
                    if (!piece.boundingBox().isInside(at)) {
                        continue;
                    }
                    if (level.getBlockEntity(at) instanceof RandomizableContainer container
                            && container.getLootTable() != null) {
                        chests.put(
                                at,
                                new Chest(
                                        at,
                                        variant.templateLocation(),
                                        container.getLootTable(),
                                        container.getLootTableSeed()));
                    }
                }
            }
        }
        return List.copyOf(chests.values());
    }

    private static @NotNull Map<BlockPos, Long> seedsByPos(final @NotNull List<Chest> chests) {
        final Map<BlockPos, Long> seeds = new LinkedHashMap<>();
        for (final Chest chest : chests) {
            seeds.put(chest.pos(), chest.seed());
        }
        return seeds;
    }

    private record Placement(
            @NotNull EnumDungeonTheme theme,
            @NotNull EnumDungeonTier tier,
            int depth,
            @NotNull BlockPos origin) {
        @NotNull
        String label() {
            return "%s tier %d at %s"
                    .formatted(
                            this.theme.getSerializedName(),
                            this.tier.tier,
                            this.origin.toShortString());
        }
    }

    private record Chest(
            @NotNull BlockPos pos,
            @NotNull Identifier template,
            @NotNull ResourceKey<LootTable> table,
            long seed) {}
}

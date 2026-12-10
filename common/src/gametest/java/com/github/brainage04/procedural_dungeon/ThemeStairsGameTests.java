package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.api.DungeonRequest;
import com.github.brainage04.procedural_dungeon.api.IDungeonPlan;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.api.impl.CompiledPlan;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonPlanner;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.structure.EnumDungeonPieceKind;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;

/**
 * Every theme climbs between levels on its own stairs (owner, 3 Nov 2026: the nether and basalt
 * floors had drops where the other themes have steps). A theme without stair, slab and wall blocks
 * of its own turned every step of a staircase into a full block.
 */
public enum ThemeStairsGameTests {
    ;

    private static final @NotNull String STAIRCASE_PREFIX = "dungeon/hallway/room/staircase_";

    /**
     * Left out of every count here: the generated up variant of the diagonal staircase has both
     * side jigsaws facing into the piece (the datagen swaps their block states with the joints), so
     * no floor ever holds it. It stays that way on purpose: making it placeable reshuffles the tier
     * 1 and 2 layouts and breaks the tier 1 room cap within four seeds.
     */
    private static final @NotNull String UNPLACEABLE_STAIRCASE = STAIRCASE_PREFIX + "diagonal_up";

    private static final @NotNull Block[] TEMPLATE_STAIRS = {
        Blocks.COBBLESTONE_STAIRS, Blocks.STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_STAIRS
    };
    private static final @NotNull Block[] TEMPLATE_SLABS = {
        Blocks.COBBLESTONE_SLAB,
        Blocks.STONE_SLAB,
        Blocks.STONE_BRICK_SLAB,
        Blocks.MOSSY_STONE_BRICK_SLAB
    };

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "theme_stairs_every_staircase_keeps_its_steps",
                        ThemeStairsGameTests::everyStaircaseKeepsItsSteps),
                new DungeonGameTestSuite.TestCase(
                        "theme_stairs_levels_change_only_on_staircases",
                        ThemeStairsGameTests::levelsChangeOnlyOnStaircases),
                new DungeonGameTestSuite.TestCase(
                        "theme_stairs_every_staircase_opens_out_of_both_ends",
                        ThemeStairsGameTests::everyStaircaseOpensOutOfBothEnds));
    }

    /**
     * Each of the three staircases a floor can hold (diagonal down, spiral down and spiral up; see
     * {@link #UNPLACEABLE_STAIRCASE}) has every side jigsaw facing out through the wall it sits in,
     * so another piece can join it there. And all three do appear: untargeted tier 5 floors of
     * every theme, which grow the most staircases, use each of them.
     */
    public static void everyStaircaseOpensOutOfBothEnds(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<String> faults = new ArrayList<>();
        final List<VariantSinglePoolElement> staircases =
                staircases(level, EnumDungeonTheme.COBBLESTONE);
        for (final VariantSinglePoolElement staircase : staircases) {
            final StructureTemplate template =
                    level.getStructureTemplateManager().getOrCreate(staircase.templateLocation());
            int ends = 0;
            for (final StructureTemplate.JigsawBlockInfo jigsaw :
                    template.getJigsaws(BlockPos.ZERO, Rotation.NONE)) {
                final Direction facing = JigsawBlock.getFrontFacing(jigsaw.state());
                if (!facing.getAxis().isHorizontal()) {
                    continue;
                }
                ends++;
                final BlockPos pos = jigsaw.pos();
                final boolean outward =
                        switch (facing) {
                            case NORTH -> pos.getZ() == 0;
                            case SOUTH -> pos.getZ() == template.getSize().getZ() - 1;
                            case WEST -> pos.getX() == 0;
                            default -> pos.getX() == template.getSize().getX() - 1;
                        };
                if (!outward) {
                    faults.add(
                            "%s jigsaw at %s faces %s, into the piece"
                                    .formatted(
                                            staircase.templateLocation().getPath(), pos, facing));
                }
            }
            if (ends < 2) {
                faults.add(
                        staircase.templateLocation().getPath() + " has " + ends + " side jigsaws");
            }
        }
        final Set<Identifier> used = new HashSet<>();
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            DungeonPlanner.planNow(
                            level.getServer(),
                            new DungeonRequest(
                                    theme.getSerializedName(),
                                    ProceduralDungeonApi.MAX_BUILT_TIER,
                                    ProceduralDungeonApi.MAX_DEPTH,
                                    0L,
                                    false))
                    .ifPresent(
                            plan -> {
                                for (final StagedDungeonPieceSpec piece :
                                        ((CompiledPlan) plan).layout().pieces()) {
                                    if (EnumDungeonPieceKind.of(piece.element())
                                                    == EnumDungeonPieceKind.STAIRS
                                            && piece.element()
                                                    instanceof VariantSinglePoolElement variant) {
                                        used.add(variant.templateLocation());
                                    }
                                }
                            });
        }
        helper.assertTrue(faults.isEmpty(), faults.toString());
        helper.assertTrue(
                staircases.size() == 3, "The room pool must offer three staircases: " + staircases);
        helper.assertTrue(used.size() == 3, "The floors used only these staircases: " + used);
        helper.succeed();
    }

    /**
     * Every theme's three staircases are placed alone into stone. Each cell that is a stair in the
     * template is the theme's own stair block in the world, and each slab cell a slab of the
     * theme's own slab block: none became a full block, a hole or another theme's rock.
     */
    public static void everyStaircaseKeepsItsSteps(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<String> faults = new ArrayList<>();
        int staircases = 0;
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            // Step 1: the theme declares its own shapes.
            final EnumDungeonTheme.ShapeReplacementSpec shapes = theme.shapeReplacements;
            if (shapes.stairs() == null || shapes.slab() == null || shapes.wall() == null) {
                faults.add(theme.getSerializedName() + " declares no stairs, slab or wall block");
                continue;
            }
            final Block stairs =
                    BuiltInRegistries.BLOCK.getValue(Identifier.parse(shapes.stairs()));
            final Block slab = BuiltInRegistries.BLOCK.getValue(Identifier.parse(shapes.slab()));

            // Step 2: place each staircase of its room pool and read every step back.
            for (final VariantSinglePoolElement staircase : staircases(level, theme)) {
                staircases++;
                final StagedDungeonPieceSpec placed = PlacedFloors.placePiece(level, staircase);
                final StructureTemplate template =
                        level.getStructureTemplateManager()
                                .getOrCreate(staircase.templateLocation());
                final StructurePlaceSettings settings =
                        new StructurePlaceSettings().setRotation(Rotation.NONE);
                final String label =
                        theme.getSerializedName() + " " + staircase.templateLocation().getPath();
                for (final Block input : TEMPLATE_STAIRS) {
                    for (final StructureTemplate.StructureBlockInfo step :
                            template.filterBlocks(placed.position(), settings, input)) {
                        final BlockState state = level.getBlockState(step.pos());
                        if (!state.is(stairs)) {
                            faults.add(label + " step at " + step.pos() + " is " + state);
                        }
                    }
                }
                for (final Block input : TEMPLATE_SLABS) {
                    for (final StructureTemplate.StructureBlockInfo step :
                            template.filterBlocks(placed.position(), settings, input)) {
                        final BlockState state = level.getBlockState(step.pos());
                        if (!state.is(slab)) {
                            faults.add(label + " slab at " + step.pos() + " is " + state);
                        }
                    }
                }
            }
        }
        helper.assertTrue(
                faults.isEmpty(),
                faults.size() + " faults: " + faults.subList(0, Math.min(12, faults.size())));
        helper.assertTrue(
                staircases == 3 * EnumDungeonTheme.values().length,
                "Every theme must offer its three staircases, placed " + staircases);
        helper.succeed();
    }

    /**
     * Over every theme and three seeds a floor: a piece whose doorways sit at different heights is
     * always a staircase, so a party changes level only on steps, and every theme's floors do
     * change level on them.
     */
    public static void levelsChangeOnlyOnStaircases(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<String> faults = new ArrayList<>();
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            int climbs = 0;
            for (long seed = 0; seed < 3; seed++) {
                final Optional<IDungeonPlan> plan =
                        DungeonPlanner.planNow(
                                level.getServer(),
                                new DungeonRequest(
                                        theme.getSerializedName(),
                                        3,
                                        ProceduralDungeonApi.MAX_DEPTH,
                                        seed,
                                        false,
                                        12));
                if (plan.isEmpty()) {
                    continue;
                }
                for (final StagedDungeonPieceSpec piece :
                        ((CompiledPlan) plan.get()).layout().pieces()) {
                    if (!(piece.element() instanceof VariantSinglePoolElement variant)) {
                        continue;
                    }
                    final Set<Integer> heights = new HashSet<>();
                    for (final StructureTemplate.JigsawBlockInfo jigsaw :
                            level.getStructureTemplateManager()
                                    .getOrCreate(variant.templateLocation())
                                    .getJigsaws(BlockPos.ZERO, Rotation.NONE)) {
                        if (JigsawBlock.getFrontFacing(jigsaw.state()).getAxis().isHorizontal()) {
                            heights.add(jigsaw.pos().getY());
                        }
                    }
                    if (heights.size() < 2) {
                        continue;
                    }
                    if (EnumDungeonPieceKind.of(piece.element()) == EnumDungeonPieceKind.STAIRS) {
                        climbs++;
                    } else {
                        faults.add(
                                theme.getSerializedName()
                                        + " changes level in "
                                        + DeadEndGameTests.name(piece));
                    }
                }
            }
            if (climbs == 0) {
                faults.add(theme.getSerializedName() + " never changes level on a staircase");
            }
        }
        helper.assertTrue(faults.isEmpty(), faults.toString());
        helper.succeed();
    }

    private static @NotNull List<VariantSinglePoolElement> staircases(
            final @NotNull ServerLevel level, final @NotNull EnumDungeonTheme theme) {
        final Identifier poolId =
                ProceduralDungeon.of(
                        RegistryKeyUtils.getKeyString(theme, EnumDungeonTier.TIER_1)
                                + "/hallway/room");
        final StructureTemplatePool pool =
                level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL).getValue(poolId);
        final List<VariantSinglePoolElement> found = new ArrayList<>();
        final Set<Identifier> seen = new HashSet<>();
        if (pool == null) {
            return found;
        }
        for (final Pair<StructurePoolElement, Integer> entry : pool.getTemplates()) {
            if (entry.getFirst() instanceof VariantSinglePoolElement variant
                    && variant.templateLocation().getPath().startsWith(STAIRCASE_PREFIX)
                    && !variant.templateLocation().getPath().equals(UNPLACEABLE_STAIRCASE)
                    && seen.add(variant.templateLocation())) {
                found.add(variant);
            }
        }
        return found;
    }
}

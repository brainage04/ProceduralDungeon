package com.github.brainage04.procedural_dungeon.worldgen.processor;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawners;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonBlockRecords;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonGenerationProfiler;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedPlacementContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.CartographyTableBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LoomBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SmithingTableBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.levelgen.BitRandomSource;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class FusedDungeonProcessor implements StructureProcessor {
    public static final @NotNull String SPAWNER_MARKER_TAG = "procedural_dungeon_spawner_marker";
    public static final @NotNull String SPAWNER_TIER_TAG = "procedural_dungeon_spawner_tier";

    /**
     * The theme a spawner's mob belongs to, written beside the tier so an elite it rolls can name
     * its own theme when it dies. Bookkeeping like the tier: {@code markerOnlyEntityTag} allows it.
     */
    public static final @NotNull String SPAWNER_THEME_TAG = "procedural_dungeon_spawner_theme";

    /**
     * How many spawner markers the piece has, written next to the tier by the pool element. The
     * spawners of one piece share its mob cap, so each is allowed a share of it.
     */
    public static final @NotNull String SPAWNER_ROOM_COUNT_TAG =
            "procedural_dungeon_spawner_room_count";

    public static final @NotNull String TRIAL_SPAWNER_LOOT = "procedural_dungeon:trial_spawner";
    public static final @NotNull String TRIAL_SPAWNER_OMINOUS_LOOT =
            "procedural_dungeon:trial_spawner/ominous";

    private static final float PROBABILITY_OF_REPLACING_FULL_BLOCK = 0.5F;
    private static final float PROBABILITY_OF_REPLACING_STAIRS = 0.5F;
    private static final float PROBABILITY_OF_REPLACING_OBSIDIAN = 0.15F;
    private static final int UNIT_FLOAT_SHIFT = 40;

    private static final @NotNull Map<Block, EnumShape> INPUT_SHAPES = inputShapes();
    private static final @NotNull BlockState[] NON_MOSSY_SLAB_REPLACEMENTS =
            new BlockState[] {
                Blocks.STONE_SLAB.defaultBlockState(), Blocks.STONE_BRICK_SLAB.defaultBlockState()
            };

    /**
     * Blocks that never rot: guarded-room door frames, and the mechanisms, fluids, and air of
     * puzzle rooms, whose redstone, water channels, and lava pits only work complete, and the
     * submit button of a machine room, which a rotted cell would leave without a way to ask for its
     * wave. Puzzle, boss, vault, and miniboss rooms use cave air so the air rules and decay of
     * ordinary rooms leave their interiors alone; ordinary air rots on purpose and leaves some of
     * the surrounding terrain standing in ordinary rooms and hallways.
     */
    private static final @NotNull Set<Block> PUZZLE_MECHANISM =
            Set.of(
                    Blocks.REINFORCED_DEEPSLATE,
                    Blocks.CAVE_AIR,
                    Blocks.GLASS,
                    Blocks.SMOOTH_STONE,
                    Blocks.CLAY,
                    Blocks.WATER,
                    Blocks.LAVA,
                    Blocks.REDSTONE_WIRE,
                    Blocks.REPEATER,
                    Blocks.COMPARATOR,
                    Blocks.REDSTONE_TORCH,
                    Blocks.REDSTONE_WALL_TORCH,
                    Blocks.LEVER,
                    Blocks.STONE_BUTTON,
                    Blocks.POLISHED_BLACKSTONE_BUTTON,
                    Blocks.STONE_PRESSURE_PLATE,
                    Blocks.TARGET,
                    Blocks.NOTE_BLOCK,
                    Blocks.PISTON,
                    Blocks.PISTON_HEAD,
                    Blocks.SLIME_BLOCK,
                    Blocks.SCULK_SENSOR,
                    Blocks.SCULK_SHRIEKER);

    private static final @NotNull BlockState CRACKED_STONE_BRICKS =
            Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
    private static final @NotNull BlockState MOSSY_STONE_BRICKS =
            Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
    private static final @NotNull BlockState MOSSY_STONE_BRICK_SLAB =
            Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState();
    private static final @NotNull BlockState CRYING_OBSIDIAN =
            Blocks.CRYING_OBSIDIAN.defaultBlockState();

    public static final @NotNull MapCodec<FusedDungeonProcessor> CODEC =
            RecordCodecBuilder.mapCodec(
                    instance ->
                            instance.group(
                                            FusedRule.CODEC
                                                    .listOf()
                                                    .listOf()
                                                    .fieldOf("pre_rule_groups")
                                                    .forGetter(
                                                            processor -> processor.preRuleGroups),
                                            FusedRule.CODEC
                                                    .listOf()
                                                    .listOf()
                                                    .fieldOf("post_rule_groups")
                                                    .forGetter(
                                                            processor -> processor.postRuleGroups),
                                            Codec.FLOAT
                                                    .fieldOf("age_chance")
                                                    .forGetter(processor -> processor.ageChance),
                                            Codec.FLOAT
                                                    .fieldOf("rot_chance")
                                                    .forGetter(processor -> processor.rotChance),
                                            ShapeReplacements.CODEC
                                                    .optionalFieldOf("theme_shapes")
                                                    .forGetter(
                                                            processor ->
                                                                    processor.shapeReplacements),
                                            Codec.unboundedMap(Identifier.CODEC, Identifier.CODEC)
                                                    .optionalFieldOf(
                                                            "loot_table_replacements", Map.of())
                                                    .forGetter(
                                                            processor ->
                                                                    processor
                                                                            .lootTableReplacements),
                                            Codec.STRING
                                                    .fieldOf("spawner_theme")
                                                    .forGetter(processor -> processor.spawnerTheme),
                                            Codec.BOOL
                                                    .fieldOf("spawner_markers")
                                                    .forGetter(
                                                            processor ->
                                                                    processor.hasSpawnerMarkers))
                                    .apply(instance, FusedDungeonProcessor::new));

    private final @NotNull List<List<FusedRule>> preRuleGroups;
    private final @NotNull List<List<FusedRule>> postRuleGroups;
    private final float ageChance;
    private final float rotChance;
    private final @NotNull Optional<ShapeReplacements> shapeReplacements;
    private final @NotNull Map<Identifier, Identifier> lootTableReplacements;
    private final @NotNull String spawnerTheme;
    private final @NotNull RuleStage preRuleStage;
    private final @NotNull RuleStage postRuleStage;
    private final @Nullable ShapeStates shapeStates;
    private final @NotNull Map<String, String> lootTableReplacementStrings;
    private final @NotNull Map<BlockState, StateClassification> stateClassifications =
            new ConcurrentHashMap<>();
    private final boolean hasPreRules;
    private final boolean hasPostRules;
    private final boolean hasShapes;
    private final boolean hasLoot;
    private final boolean hasSpawnerMarkers;

    public FusedDungeonProcessor(
            final @NotNull List<List<FusedRule>> preRuleGroups,
            final @NotNull List<List<FusedRule>> postRuleGroups,
            final float ageChance,
            final float rotChance,
            final @NotNull Optional<ShapeReplacements> shapeReplacements,
            final @NotNull Map<Identifier, Identifier> lootTableReplacements,
            final @NotNull String spawnerTheme,
            final boolean spawnerMarkers) {
        this.preRuleGroups = preRuleGroups.stream().map(List::copyOf).toList();
        this.postRuleGroups = postRuleGroups.stream().map(List::copyOf).toList();
        this.ageChance = ageChance;
        this.rotChance = rotChance;
        this.shapeReplacements = shapeReplacements;
        this.lootTableReplacements = Map.copyOf(lootTableReplacements);
        this.spawnerTheme = spawnerTheme;
        this.preRuleStage = new RuleStage(this.preRuleGroups);
        this.postRuleStage = new RuleStage(this.postRuleGroups);
        this.shapeStates = shapeReplacements.map(ShapeStates::new).orElse(null);
        this.lootTableReplacementStrings =
                lootTableReplacements.entrySet().stream()
                        .collect(
                                Collectors.toUnmodifiableMap(
                                        entry -> entry.getKey().toString(),
                                        entry -> entry.getValue().toString()));
        this.hasPreRules = !this.preRuleStage.isEmpty();
        this.hasPostRules = !this.postRuleStage.isEmpty();
        this.hasShapes = this.shapeStates != null;
        this.hasLoot = !this.lootTableReplacementStrings.isEmpty();
        this.hasSpawnerMarkers = spawnerMarkers;
    }

    @Override
    public StructureTemplate.@Nullable StructureBlockInfo processBlock(
            final @NotNull LevelReader world,
            final @NotNull BlockPos pos,
            final @NotNull BlockPos pivot,
            final @NotNull BlockPos originalBlockPos,
            final StructureTemplate.@NotNull StructureBlockInfo currentBlockInfo,
            final @NotNull StructurePlaceSettings data) {
        StructureTemplate.StructureBlockInfo result = currentBlockInfo;
        final DungeonBlockRecords records = StagedPlacementContext.currentRecords();
        if (records != null
                && currentBlockInfo.state().isAir()
                && StagedPlacementContext.placingInPuzzleRoom()) {
            records.forbidBuilding(currentBlockInfo.pos());
        }
        if (this.hasSpawnerMarkers && isSpawnerMarker(result.state(), result.nbt())) {
            final StructureTemplate.StructureBlockInfo spawner =
                    this.createSpawner(result, data.getRandom(result.pos()));
            if (records != null) {
                records.record(spawner.pos(), DungeonBlockRecords.BREAKABLE);
            }
            return spawner;
        }

        if (this.hasPreRules && this.preRuleStage.mayApply(result.state().getBlock())) {
            result = this.applyRules(this.preRuleStage, result);
        }

        StateClassification classification = this.classify(result.state());
        if (classification.ageKind() != EnumAgeKind.NONE) {
            result = this.applyAge(result, classification.ageKind(), data.getRandom(result.pos()));
            classification = this.classify(result.state());
        }

        if (this.canSkipRedundantAirBeforeRot(world, result, classification)) {
            return null;
        }

        // Block entities, doors, and door frames of guarded rooms never rot, so loot, keys, and
        // locks always generate. Nothing in a template placed whole rots: a puzzle room's machine
        // only works complete, and a rotted cell under its chest left the chest standing on air;
        // a passage or the start room would keep the world's block in the cell, rock in a
        // doorway's corner or, underground, water or lava in a corridor.
        if (result.nbt() == null
                && !classification.rotProtected()
                && !StagedPlacementContext.placingWholeTemplate()) {
            final boolean wasAir = result.state().isAir();
            final BlockPos rotPos = result.pos();
            final boolean rotted = this.applyRot(result, data.getRandom(rotPos)) == null;
            if (rotted && !wasAir) {
                // A rotted cell keeps the world's block, but not a liquid: the water or lava of an
                // aquifer the room is carved into would flow in through the hole.
                if (world.getFluidState(rotPos).isEmpty()) {
                    return null;
                }
            } else if (rotted) {
                // A rotted air cell places the theme's own rubble, so the room keeps its theme's
                // rock whatever world the dungeon is carved into (skipping it would leave the host
                // world's block, such as grey deepslate in a nether floor), and becomes air for a
                // theme that declares no ground.
                final BlockState rubble = this.rubbleState();
                if (!rubble.isAir()) {
                    // The themed rubble is the loose block a party clears out of a room, not the
                    // dungeon's wall: it
                    // answers breakable like the world-leftover blocks it replaced.
                    if (records != null) {
                        records.record(rotPos, DungeonBlockRecords.BREAKABLE);
                    }
                    return new StructureTemplate.StructureBlockInfo(rotPos, rubble, null);
                }
                // A processor without theme shapes (PD's own lists all carry them) has no rubble
                // to place, so the host world's block stays where it stood: that leftover is the
                // room's loose obstacle, and it answers breakable; an already-air cell gains no
                // record.
                if (records != null && !world.getBlockState(rotPos).isAir()) {
                    records.record(rotPos, DungeonBlockRecords.BREAKABLE);
                }
                return null;
            }
        }

        classification = this.classify(result.state());
        if (this.hasShapes && classification.shape() != null) {
            result = this.applyThemeShapes(result);
        }
        if (this.hasPostRules && this.postRuleStage.mayApply(result.state().getBlock())) {
            result = this.applyRules(this.postRuleStage, result);
        }
        if (result.nbt() == null
                && result.state().isAir()
                && world.getBlockState(result.pos()).isAir()) {
            return null;
        }
        final StructureTemplate.StructureBlockInfo finished =
                this.hasLoot ? this.applyLootAndBlockEntity(result, data) : result;
        if (records != null) {
            recordBlock(records, finished, data);
        }
        return finished;
    }

    /**
     * Files a block the placement writes: an obstacle, cobweb or spawner a player may clear, a
     * free-standing workstation or container, a room's own decoration, or the dungeon's own
     * structure. Doorways also get their two sides marked, so a player cannot seal a door with a
     * placed block.
     */
    private static void recordBlock(
            final @NotNull DungeonBlockRecords records,
            final StructureTemplate.@NotNull StructureBlockInfo info,
            final @NotNull StructurePlaceSettings data) {
        final BlockState state = info.state();
        if (state.isAir()) {
            return;
        }
        if (!state.getFluidState().isEmpty()) {
            // A fluid cell is not the dungeon's structure: a player may place a block into it,
            // which is
            // what bridging over a lava pit needs. In a puzzle room the fluid is the mechanism, so
            // it
            // stays a no-build cell; a protected room keeps it structural like everything else
            // there.
            if (StagedPlacementContext.placingInPuzzleRoom()) {
                records.forbidBuilding(info.pos());
            } else if (StagedPlacementContext.placingInProtectedRoom()) {
                records.record(info.pos(), DungeonBlockRecords.STRUCTURE);
            }
            return;
        }
        final boolean functional = isFunctional(state.getBlock());
        if (state.is(Blocks.COBWEB) || state.is(Blocks.SPAWNER) || state.is(Blocks.TRIAL_SPAWNER)) {
            records.record(info.pos(), DungeonBlockRecords.BREAKABLE);
        } else if (!StagedPlacementContext.placingInProtectedRoom()
                && (functional || isDecoration(state.getBlock()))) {
            // Functional blocks and a room's own decoration are what a party carries out of a room:
            // the placements are just a scattering of workstations, spare containers, bookshelves
            // and the room's mineral pile. In a puzzle or progression room they are part of the
            // room
            // and stay unbreakable.
            records.record(info.pos(), DungeonBlockRecords.BREAKABLE);
            if (functional) {
                StagedPlacementContext.noteFunctional(info.pos());
            }
        } else {
            records.record(info.pos(), DungeonBlockRecords.STRUCTURE);
        }

        final BlockState placed = state.mirror(data.getMirror()).rotate(data.getRotation());
        final Direction facing = doorFacing(placed);
        if (facing != null) {
            records.forbidBuilding(info.pos());
            records.forbidBuilding(info.pos().relative(facing));
            records.forbidBuilding(info.pos().relative(facing.getOpposite()));
        }
    }

    /** The horizontal direction a door or trapdoor opens towards, or null for any other block. */
    private static @Nullable Direction doorFacing(final @NotNull BlockState state) {
        final Direction facing;
        if (state.getBlock() instanceof DoorBlock) {
            facing = state.getValue(DoorBlock.FACING);
        } else if (state.getBlock() instanceof TrapDoorBlock) {
            facing = state.getValue(TrapDoorBlock.FACING);
        } else {
            return null;
        }
        return facing.getAxis().isHorizontal() ? facing : null;
    }

    /** Workstations and containers a party can pick up, plus beds. */
    private static boolean isFunctional(final @NotNull Block block) {
        return block instanceof CraftingTableBlock
                || block instanceof SmithingTableBlock
                || block instanceof AnvilBlock
                || block instanceof GrindstoneBlock
                || block instanceof AbstractFurnaceBlock
                || block instanceof CartographyTableBlock
                || block instanceof LoomBlock
                || block instanceof StonecutterBlock
                || block instanceof EnchantingTableBlock
                || block instanceof BrewingStandBlock
                || block instanceof BarrelBlock
                || block instanceof ChestBlock
                || block instanceof BedBlock
                || block == Blocks.FLETCHING_TABLE;
    }

    /**
     * Decoration a room is furnished with that a party carries out: its bookshelves, plain or
     * chiseled, a loot room's mineral pile, and the lights, fire and cauldron a room or a surface
     * entrance stands around. The theme's generic mineral rules turn a pile's block into its raw
     * block or the ore of the same metal, so those answer as the same pile. No template builds
     * walls, floors or ceilings out of any of them, and the two nether ores stay structural because
     * the nether_wastes theme does build walls from them.
     */
    private static boolean isDecoration(final @NotNull Block block) {
        return block == Blocks.BOOKSHELF
                || block == Blocks.CHISELED_BOOKSHELF
                || isMineralPile(block)
                || block == Blocks.LANTERN
                || block == Blocks.SOUL_LANTERN
                || block == Blocks.CAMPFIRE
                || block == Blocks.SOUL_CAMPFIRE
                || block == Blocks.CAULDRON
                || block == Blocks.WATER_CAULDRON
                || block == Blocks.LAVA_CAULDRON
                || block == Blocks.POWDER_SNOW_CAULDRON;
    }

    /**
     * A loot room's mineral pile: its block, its raw block, or the ore a theme's generic mineral
     * rules can leave in its place. A copper block is one of 26.3's weathering collection, so each
     * of its states counts. The two nether ores are left out although a nether gold or the quartz
     * of a nether pile uses them: the nether_wastes theme's own rules also turn 2.5% of its
     * cobblestone walls and floors into them, and a wall must stay the dungeon's.
     */
    private static boolean isMineralPile(final @NotNull Block block) {
        return block == Blocks.GOLD_BLOCK
                || block == Blocks.RAW_GOLD_BLOCK
                || block == Blocks.GOLD_ORE
                || block == Blocks.DEEPSLATE_GOLD_ORE
                || block == Blocks.IRON_BLOCK
                || block == Blocks.RAW_IRON_BLOCK
                || block == Blocks.IRON_ORE
                || block == Blocks.DEEPSLATE_IRON_ORE
                || Blocks.COPPER_BLOCK.asList().contains(block)
                || block == Blocks.RAW_COPPER_BLOCK
                || block == Blocks.COPPER_ORE
                || block == Blocks.DEEPSLATE_COPPER_ORE
                || block == Blocks.LAPIS_BLOCK
                || block == Blocks.LAPIS_ORE
                || block == Blocks.DEEPSLATE_LAPIS_ORE;
    }

    public static boolean isSpawnerMarker(
            final @NotNull BlockState state, final @Nullable CompoundTag nbt) {
        return state.is(Blocks.SPAWNER) && isSpawnerMarkerNbt(nbt);
    }

    public static boolean isSpawnerMarkerNbt(final @Nullable CompoundTag nbt) {
        if (nbt == null) {
            return false;
        }
        return nbt.getBooleanOr(SPAWNER_MARKER_TAG, false) || isBlankSpawnerNbt(nbt);
    }

    private static boolean isBlankSpawnerNbt(final @NotNull CompoundTag nbt) {
        final String blockEntityId = nbt.getString("id").orElse("");
        if (!blockEntityId.isEmpty() && !blockEntityId.equals("minecraft:mob_spawner")) {
            return false;
        }
        final String entityId =
                nbt.getCompoundOrEmpty("SpawnData")
                        .getCompoundOrEmpty("entity")
                        .getString("id")
                        .orElse("");
        return entityId.isBlank() && nbt.getListOrEmpty("SpawnPotentials").isEmpty();
    }

    private StructureTemplate.@NotNull StructureBlockInfo createSpawner(
            final StructureTemplate.@NotNull StructureBlockInfo blockInfo,
            final @NotNull RandomSource random) {
        final EnumDungeonTheme theme =
                EnumDungeonTheme.find(this.spawnerTheme)
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "Unknown dungeon spawner theme: "
                                                        + this.spawnerTheme));
        // A deep job builds a shallower tier's rooms; its spawners fight at the job's own tier.
        final int spawnerTier =
                StagedPlacementContext.fightTier(
                        blockInfo.nbt() == null
                                ? 1
                                : blockInfo.nbt().getIntOr(SPAWNER_TIER_TAG, 1));
        final int roomSpawners =
                blockInfo.nbt() == null
                        ? 1
                        : Math.max(1, blockInfo.nbt().getIntOr(SPAWNER_ROOM_COUNT_TAG, 1));
        return new StructureTemplate.StructureBlockInfo(
                blockInfo.pos(),
                Blocks.SPAWNER.defaultBlockState(),
                DungeonSpawners.spawnerTag(theme, spawnerTier, roomSpawners, random));
    }

    private @NotNull StateClassification classify(final @NotNull BlockState state) {
        return this.stateClassifications.computeIfAbsent(
                state, FusedDungeonProcessor::createClassification);
    }

    private StructureTemplate.@NotNull StructureBlockInfo applyAge(
            final StructureTemplate.@NotNull StructureBlockInfo blockInfo,
            final @NotNull EnumAgeKind ageKind,
            final @NotNull RandomSource random) {
        final BlockState state = blockInfo.state();
        final BlockState replacement =
                switch (ageKind) {
                    case FULL_STONE -> this.maybeReplaceFullStoneBlock(random);
                    case STAIR -> this.maybeReplaceStairs(state, random);
                    case SLAB -> this.maybeReplaceSlab(state, random);
                    case WALL -> this.maybeReplaceWall(state, random);
                    case OBSIDIAN -> maybeReplaceObsidian(random);
                    case NONE -> null;
                };

        return replacement == null
                ? blockInfo
                : new StructureTemplate.StructureBlockInfo(
                        blockInfo.pos(), replacement, blockInfo.nbt());
    }

    private StructureTemplate.@Nullable StructureBlockInfo applyRot(
            final StructureTemplate.@NotNull StructureBlockInfo blockInfo,
            final @NotNull RandomSource random) {
        return random.nextFloat() <= this.rotChance ? blockInfo : null;
    }

    private @Nullable BlockState maybeReplaceFullStoneBlock(final @NotNull RandomSource random) {
        if (random.nextFloat() >= PROBABILITY_OF_REPLACING_FULL_BLOCK) {
            return null;
        }

        final BlockState[] nonMossy =
                new BlockState[] {
                    CRACKED_STONE_BRICKS, randomFacingStairs(random, Blocks.STONE_BRICK_STAIRS)
                };
        final BlockState[] mossy =
                new BlockState[] {
                    MOSSY_STONE_BRICKS, randomFacingStairs(random, Blocks.MOSSY_STONE_BRICK_STAIRS)
                };
        return this.randomBlock(random, nonMossy, mossy);
    }

    /**
     * Applies a theme's rewrite rules to a block. A rule never turns a dry block into a fluid: a
     * lava rule (one wall cell in two hundred in the nether wastes) put lava in walls, which flowed
     * down staircases and over a puzzle room's redstone (owner, 3 Nov 2026: liquids belong only to
     * traps and the features built around them). The cell stays the theme's own rock instead.
     */
    private StructureTemplate.@NotNull StructureBlockInfo applyRules(
            final @NotNull RuleStage stage,
            final StructureTemplate.@NotNull StructureBlockInfo info) {
        final StructureTemplate.StructureBlockInfo ruled = stage.apply(info);
        if (info.state().getFluidState().isEmpty() && !ruled.state().getFluidState().isEmpty()) {
            final BlockState rock = this.rubbleState();
            return rock.isAir()
                    ? info
                    : new StructureTemplate.StructureBlockInfo(info.pos(), rock, null);
        }
        return ruled;
    }

    /**
     * The theme's ground block, which a rotted air cell keeps standing in the room; air when the
     * theme has none.
     */
    private @NotNull BlockState rubbleState() {
        return this.shapeStates == null
                ? Blocks.AIR.defaultBlockState()
                : this.shapeStates.fallbackState();
    }

    private @Nullable BlockState maybeReplaceStairs(
            final @NotNull BlockState state, final @NotNull RandomSource random) {
        if (random.nextFloat() >= PROBABILITY_OF_REPLACING_STAIRS) {
            return null;
        }

        // A themed dungeon weathers its own shapes: stone brick variants would drop another
        // palette's rock into a
        // nether, sand, or ice floor.
        if (this.shapeStates != null) {
            final BlockState themed = this.shapeStates.replace(state);
            return themed != null ? themed : null;
        }
        final BlockState[] mossy =
                new BlockState[] {
                    Blocks.MOSSY_STONE_BRICK_STAIRS.withPropertiesOf(state), MOSSY_STONE_BRICK_SLAB
                };
        return this.randomBlock(random, NON_MOSSY_SLAB_REPLACEMENTS, mossy);
    }

    private @Nullable BlockState maybeReplaceSlab(
            final @NotNull BlockState state, final @NotNull RandomSource random) {
        if (random.nextFloat() >= this.ageChance) {
            return null;
        }
        if (this.shapeStates != null) {
            return this.shapeStates.replace(state);
        }
        return Blocks.MOSSY_STONE_BRICK_SLAB.withPropertiesOf(state);
    }

    private @Nullable BlockState maybeReplaceWall(
            final @NotNull BlockState state, final @NotNull RandomSource random) {
        if (random.nextFloat() >= this.ageChance) {
            return null;
        }
        if (this.shapeStates != null) {
            return this.shapeStates.replace(state);
        }
        return Blocks.MOSSY_STONE_BRICK_WALL.withPropertiesOf(state);
    }

    private static @Nullable BlockState maybeReplaceObsidian(final @NotNull RandomSource random) {
        return random.nextFloat() < PROBABILITY_OF_REPLACING_OBSIDIAN ? CRYING_OBSIDIAN : null;
    }

    private static @NotNull BlockState randomFacingStairs(
            final @NotNull RandomSource random, final @NotNull Block block) {
        return block.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random))
                .setValue(StairBlock.HALF, Util.getRandom(Half.values(), random));
    }

    private @NotNull BlockState randomBlock(
            final @NotNull RandomSource random,
            final @NotNull BlockState[] nonMossy,
            final @NotNull BlockState[] mossy) {
        return random.nextFloat() < this.ageChance
                ? randomBlock(random, mossy)
                : randomBlock(random, nonMossy);
    }

    private static @NotNull BlockState randomBlock(
            final @NotNull RandomSource random, final @NotNull BlockState[] states) {
        return states[random.nextInt(states.length)];
    }

    private boolean canSkipRedundantAirBeforeRot(
            final @NotNull LevelReader world,
            final StructureTemplate.@NotNull StructureBlockInfo blockInfo,
            final @NotNull StateClassification classification) {
        return classification.air()
                && blockInfo.nbt() == null
                && (!this.hasPostRules
                        || !this.postRuleStage.mayApply(blockInfo.state().getBlock()))
                && world.getBlockState(blockInfo.pos()).isAir();
    }

    private StructureTemplate.@NotNull StructureBlockInfo applyThemeShapes(
            final StructureTemplate.@NotNull StructureBlockInfo blockInfo) {
        final long start = DungeonGenerationProfiler.start();
        try {
            final BlockState replacement = this.shapeStates.replace(blockInfo.state());
            return new StructureTemplate.StructureBlockInfo(
                    blockInfo.pos(), replacement, blockInfo.nbt());
        } finally {
            if (start != 0L) {
                DungeonGenerationProfiler.recordProcessor(
                        "procedural_dungeon:theme_shape_replacements", System.nanoTime() - start);
            }
        }
    }

    private static @NotNull StateClassification createClassification(
            final @NotNull BlockState state) {
        final Block block = state.getBlock();
        final EnumAgeKind ageKind;
        if (state.is(Blocks.STONE_BRICKS)
                || state.is(Blocks.STONE)
                || state.is(Blocks.CHISELED_STONE_BRICKS)) {
            ageKind = EnumAgeKind.FULL_STONE;
        } else if (state.is(BlockTags.STAIRS)) {
            ageKind = EnumAgeKind.STAIR;
        } else if (state.is(BlockTags.SLABS)) {
            ageKind = EnumAgeKind.SLAB;
        } else if (state.is(BlockTags.WALLS)) {
            ageKind = EnumAgeKind.WALL;
        } else if (state.is(Blocks.OBSIDIAN)) {
            ageKind = EnumAgeKind.OBSIDIAN;
        } else {
            ageKind = EnumAgeKind.NONE;
        }
        // Stairs and slabs are the steps of the staircases: a rotted one left a drop or the host
        // world's rock in the middle of a flight.
        final boolean rotProtected =
                block instanceof DoorBlock
                        || block instanceof CopperBulbBlock
                        || PUZZLE_MECHANISM.contains(block)
                        || state.is(BlockTags.STAIRS)
                        || state.is(BlockTags.SLABS);
        return new StateClassification(
                state.isAir(), ageKind, INPUT_SHAPES.get(block), rotProtected);
    }

    private StructureTemplate.@NotNull StructureBlockInfo applyLootAndBlockEntity(
            final StructureTemplate.@NotNull StructureBlockInfo blockInfo,
            final @NotNull StructurePlaceSettings data) {
        final long start = DungeonGenerationProfiler.start();
        try {
            final CompoundTag nbt = blockInfo.nbt();
            if (nbt == null) {
                return blockInfo;
            }

            if (!(blockInfo.state().getBlock() instanceof EntityBlock)) {
                return new StructureTemplate.StructureBlockInfo(
                        blockInfo.pos(), blockInfo.state(), null);
            }

            if (blockInfo.state().is(Blocks.TRIAL_SPAWNER)) {
                return this.applyTrialSpawnerLoot(blockInfo);
            }

            final String oldLootTable = nbt.getString("LootTable").orElse(null);
            if (oldLootTable == null) {
                return blockInfo;
            }

            final String newLootTable = this.lootTableReplacementStrings.get(oldLootTable);
            if (newLootTable == null) {
                return blockInfo;
            }

            final CompoundTag copy = nbt.copy();
            copy.putString("LootTable", newLootTable);
            copy.putLong("LootTableSeed", data.getRandom(blockInfo.pos()).nextLong());
            return new StructureTemplate.StructureBlockInfo(
                    blockInfo.pos(), blockInfo.state(), copy);
        } finally {
            if (start != 0L) {
                DungeonGenerationProfiler.recordProcessor(
                        "procedural_dungeon:loot_tables_and_block_entities",
                        System.nanoTime() - start);
            }
        }
    }

    /**
     * Points the inline normal and ominous configs of a trial spawner at the dungeon's tiered
     * reward tables. Configs that reference a registry entry keep their own rewards.
     */
    private StructureTemplate.@NotNull StructureBlockInfo applyTrialSpawnerLoot(
            final StructureTemplate.@NotNull StructureBlockInfo blockInfo) {
        final String normal = this.lootTableReplacementStrings.get(TRIAL_SPAWNER_LOOT);
        final String ominous = this.lootTableReplacementStrings.get(TRIAL_SPAWNER_OMINOUS_LOOT);
        if (normal == null && ominous == null) {
            return blockInfo;
        }

        final CompoundTag copy = blockInfo.nbt().copy();
        if (normal != null) {
            setEjectedLoot(copy, "normal_config", normal);
        }
        if (ominous != null) {
            setEjectedLoot(copy, "ominous_config", ominous);
        }
        return new StructureTemplate.StructureBlockInfo(blockInfo.pos(), blockInfo.state(), copy);
    }

    private static void setEjectedLoot(
            final @NotNull CompoundTag nbt,
            final @NotNull String configKey,
            final @NotNull String lootTable) {
        if (nbt.contains(configKey) && nbt.getCompound(configKey).isEmpty()) {
            return;
        }

        final CompoundTag config = nbt.getCompound(configKey).orElseGet(CompoundTag::new);
        final CompoundTag entry = new CompoundTag();
        entry.putString("data", lootTable);
        entry.putInt("weight", 1);
        final ListTag lootTables = new ListTag();
        lootTables.add(entry);
        config.put("loot_tables_to_eject", lootTables);
        nbt.put(configKey, config);
    }

    private static @NotNull Map<Block, EnumShape> inputShapes() {
        final IdentityHashMap<Block, EnumShape> shapes = new IdentityHashMap<>();
        shapes.put(Blocks.COBBLESTONE_STAIRS, EnumShape.STAIR);
        shapes.put(Blocks.STONE_BRICK_STAIRS, EnumShape.STAIR);
        shapes.put(Blocks.MOSSY_STONE_BRICK_STAIRS, EnumShape.STAIR);
        shapes.put(Blocks.COBBLESTONE_SLAB, EnumShape.SLAB);
        shapes.put(Blocks.STONE_SLAB, EnumShape.SLAB);
        shapes.put(Blocks.STONE_BRICK_SLAB, EnumShape.SLAB);
        shapes.put(Blocks.MOSSY_STONE_BRICK_SLAB, EnumShape.SLAB);
        shapes.put(Blocks.COBBLESTONE_WALL, EnumShape.WALL);
        shapes.put(Blocks.MOSSY_STONE_BRICK_WALL, EnumShape.WALL);
        // Entrance details: their bricks follow the theme's frame rule, and their shapes follow its
        // shapes.
        shapes.put(Blocks.DEEPSLATE_BRICK_STAIRS, EnumShape.STAIR);
        shapes.put(Blocks.DEEPSLATE_TILE_SLAB, EnumShape.SLAB);
        shapes.put(Blocks.COBBLED_DEEPSLATE_WALL, EnumShape.WALL);
        return Collections.unmodifiableMap(shapes);
    }

    private static @NotNull BlockState defaultState(final @NotNull Identifier id) {
        return block(id).defaultBlockState();
    }

    private static @NotNull Block block(final @NotNull Identifier id) {
        if (!BuiltInRegistries.BLOCK.containsKey(id)) {
            throw new IllegalArgumentException("Unknown dungeon processor block: " + id);
        }
        return BuiltInRegistries.BLOCK.getValue(id);
    }

    private static @NotNull BlockState copyStairProperties(
            final @NotNull BlockState input, final @NotNull BlockState output) {
        BlockState result = copyProperty(input, output, StairBlock.FACING);
        result = copyProperty(input, result, StairBlock.HALF);
        result = copyProperty(input, result, StairBlock.SHAPE);
        return copyProperty(input, result, StairBlock.WATERLOGGED);
    }

    private static @NotNull BlockState copySlabProperties(
            final @NotNull BlockState input, final @NotNull BlockState output) {
        final BlockState result = copyProperty(input, output, SlabBlock.TYPE);
        return copyProperty(input, result, SlabBlock.WATERLOGGED);
    }

    private static @NotNull BlockState copyWallProperties(
            final @NotNull BlockState input, final @NotNull BlockState output) {
        BlockState result = copyWallSide(input, output, Direction.NORTH);
        result = copyWallSide(input, result, Direction.EAST);
        result = copyWallSide(input, result, Direction.SOUTH);
        result = copyWallSide(input, result, Direction.WEST);
        result = copyProperty(input, result, WallBlock.UP);
        result = copyProperty(input, result, WallBlock.WATERLOGGED);
        return copyProperty(input, result, CrossCollisionBlock.WATERLOGGED);
    }

    private static @NotNull BlockState copyWallSide(
            final @NotNull BlockState input,
            final @NotNull BlockState output,
            final @NotNull Direction direction) {
        final WallSide side = input.getValue(WallBlock.PROPERTY_BY_DIRECTION.get(direction));

        if (output.hasProperty(WallBlock.PROPERTY_BY_DIRECTION.get(direction))) {
            return output.setValue(WallBlock.PROPERTY_BY_DIRECTION.get(direction), side);
        }

        if (output.hasProperty(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(direction))) {
            return output.setValue(
                    CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(direction),
                    side != WallSide.NONE);
        }

        return output;
    }

    private static <T extends Comparable<T>> @NotNull BlockState copyProperty(
            final @NotNull BlockState input,
            final @NotNull BlockState output,
            final @NotNull Property<T> property) {
        if (input.hasProperty(property) && output.hasProperty(property)) {
            return output.setValue(property, input.getValue(property));
        }

        return output;
    }

    @Override
    public @NotNull MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }

    public record FusedRule(
            @NotNull Identifier input, float probability, @NotNull Identifier output) {
        public static final @NotNull Codec<FusedRule> CODEC =
                RecordCodecBuilder.create(
                        instance ->
                                instance.group(
                                                Identifier.CODEC
                                                        .fieldOf("input")
                                                        .forGetter(FusedRule::input),
                                                Codec.FLOAT
                                                        .fieldOf("probability")
                                                        .forGetter(FusedRule::probability),
                                                Identifier.CODEC
                                                        .fieldOf("output")
                                                        .forGetter(FusedRule::output))
                                        .apply(instance, FusedRule::new));
    }

    public record ShapeReplacements(
            @NotNull Identifier fallback,
            @NotNull Optional<Identifier> stairs,
            @NotNull Optional<Identifier> slab,
            @NotNull Optional<Identifier> wall) {
        public static final @NotNull Codec<ShapeReplacements> CODEC =
                RecordCodecBuilder.create(
                        instance ->
                                instance.group(
                                                Identifier.CODEC
                                                        .fieldOf("fallback")
                                                        .forGetter(ShapeReplacements::fallback),
                                                Identifier.CODEC
                                                        .optionalFieldOf("stairs")
                                                        .forGetter(ShapeReplacements::stairs),
                                                Identifier.CODEC
                                                        .optionalFieldOf("slab")
                                                        .forGetter(ShapeReplacements::slab),
                                                Identifier.CODEC
                                                        .optionalFieldOf("wall")
                                                        .forGetter(ShapeReplacements::wall))
                                        .apply(instance, ShapeReplacements::new));
    }

    private record RuleStage(
            @NotNull List<IndexedRuleGroup> groups, @NotNull Map<Block, Boolean> candidateInputs) {
        private RuleStage(final @NotNull List<List<FusedRule>> ruleGroups) {
            this(indexGroups(ruleGroups), indexCandidateInputs(ruleGroups));
        }

        private boolean isEmpty() {
            return this.groups.isEmpty();
        }

        private boolean mayApply(final @NotNull Block block) {
            return this.candidateInputs.containsKey(block);
        }

        private StructureTemplate.@NotNull StructureBlockInfo apply(
                final StructureTemplate.@NotNull StructureBlockInfo blockInfo) {
            StructureTemplate.StructureBlockInfo result = blockInfo;
            for (final IndexedRuleGroup group : this.groups) {
                result = group.apply(result);
            }
            return result;
        }

        private static @NotNull List<IndexedRuleGroup> indexGroups(
                final @NotNull List<List<FusedRule>> ruleGroups) {
            return ruleGroups.stream().map(IndexedRuleGroup::new).toList();
        }

        private static @NotNull Map<Block, Boolean> indexCandidateInputs(
                final @NotNull List<List<FusedRule>> ruleGroups) {
            final IdentityHashMap<Block, Boolean> candidates = new IdentityHashMap<>();
            for (final List<FusedRule> group : ruleGroups) {
                for (final FusedRule rule : group) {
                    candidates.put(block(rule.input()), Boolean.TRUE);
                }
            }
            return Collections.unmodifiableMap(candidates);
        }
    }

    private record IndexedRuleGroup(@NotNull Map<Block, List<CompiledRule>> rulesByInput) {
        private static final int POSITION_SEED_X_MULTIPLIER = 3129871;
        private static final long POSITION_SEED_Z_MULTIPLIER = 116129781L;
        private static final long POSITION_SEED_SQUARE_MULTIPLIER = 42317861L;
        private static final long POSITION_SEED_LINEAR_MULTIPLIER = 11L;
        private static final int POSITION_SEED_SHIFT = 16;

        private IndexedRuleGroup(final @NotNull List<FusedRule> rules) {
            this(indexRules(rules));
        }

        private StructureTemplate.@NotNull StructureBlockInfo apply(
                final StructureTemplate.@NotNull StructureBlockInfo blockInfo) {
            final List<CompiledRule> rules = this.rulesByInput.get(blockInfo.state().getBlock());
            if (rules == null) {
                return blockInfo;
            }

            final BlockPos position = blockInfo.pos();
            final long seed = seedForPosition(position);
            for (int i = 0; i < rules.size(); i++) {
                final CompiledRule rule = rules.get(i);
                if (unitFloat(seed, i) < rule.probability()) {
                    return new StructureTemplate.StructureBlockInfo(
                            blockInfo.pos(), rule.outputState(), blockInfo.nbt());
                }
            }

            return blockInfo;
        }

        private static long seedForPosition(final @NotNull BlockPos position) {
            final long mixed =
                    (long) (position.getX() * POSITION_SEED_X_MULTIPLIER)
                            ^ (long) position.getZ() * POSITION_SEED_Z_MULTIPLIER
                            ^ position.getY();
            return (mixed * mixed * POSITION_SEED_SQUARE_MULTIPLIER
                            + mixed * POSITION_SEED_LINEAR_MULTIPLIER)
                    >> POSITION_SEED_SHIFT;
        }

        private static @NotNull Map<Block, List<CompiledRule>> indexRules(
                final @NotNull List<FusedRule> rules) {
            final IdentityHashMap<Block, List<CompiledRule>> grouped = new IdentityHashMap<>();
            for (final FusedRule rule : rules) {
                grouped.computeIfAbsent(block(rule.input()), ignored -> new ArrayList<>())
                        .add(new CompiledRule(rule.probability(), defaultState(rule.output())));
            }
            grouped.replaceAll((ignored, value) -> List.copyOf(value));
            return Collections.unmodifiableMap(grouped);
        }
    }

    private record CompiledRule(float probability, @NotNull BlockState outputState) {}

    private record StateClassification(
            boolean air,
            @NotNull EnumAgeKind ageKind,
            @Nullable EnumShape shape,
            boolean rotProtected) {}

    private enum EnumAgeKind {
        NONE,
        FULL_STONE,
        STAIR,
        SLAB,
        WALL,
        OBSIDIAN
    }

    private static float unitFloat(final long seed, final int salt) {
        final long mixed =
                RandomSupport.mixStafford13(seed + RandomSupport.GOLDEN_RATIO_64 * (salt + 1L));
        return (mixed >>> UNIT_FLOAT_SHIFT) * BitRandomSource.FLOAT_MULTIPLIER;
    }

    private record ShapeStates(
            @NotNull BlockState fallbackState,
            @Nullable BlockState stairsState,
            @Nullable BlockState slabState,
            @Nullable BlockState wallState,
            @NotNull Map<BlockState, BlockState> replacementsByInputState) {
        private ShapeStates(final @NotNull ShapeReplacements replacements) {
            this(
                    defaultState(replacements.fallback()),
                    replacements.stairs().map(FusedDungeonProcessor::defaultState).orElse(null),
                    replacements.slab().map(FusedDungeonProcessor::defaultState).orElse(null),
                    replacements.wall().map(FusedDungeonProcessor::defaultState).orElse(null));
        }

        private ShapeStates(
                final @NotNull BlockState fallbackState,
                final @Nullable BlockState stairsState,
                final @Nullable BlockState slabState,
                final @Nullable BlockState wallState) {
            this(
                    fallbackState,
                    stairsState,
                    slabState,
                    wallState,
                    indexShapeReplacements(fallbackState, stairsState, slabState, wallState));
        }

        private @Nullable BlockState replace(final @NotNull BlockState input) {
            return this.replacementsByInputState.get(input);
        }

        private static @NotNull Map<BlockState, BlockState> indexShapeReplacements(
                final @NotNull BlockState fallbackState,
                final @Nullable BlockState stairsState,
                final @Nullable BlockState slabState,
                final @Nullable BlockState wallState) {
            final IdentityHashMap<BlockState, BlockState> replacements = new IdentityHashMap<>();
            for (final Map.Entry<Block, EnumShape> entry : INPUT_SHAPES.entrySet()) {
                for (final BlockState input :
                        entry.getKey().getStateDefinition().getPossibleStates()) {
                    final BlockState replacement =
                            switch (entry.getValue()) {
                                case STAIR ->
                                        stairsState == null
                                                ? fallbackState
                                                : copyStairProperties(input, stairsState);
                                case SLAB ->
                                        slabState == null
                                                ? fallbackState
                                                : copySlabProperties(input, slabState);
                                case WALL ->
                                        wallState == null
                                                ? fallbackState
                                                : copyWallProperties(input, wallState);
                            };
                    replacements.put(input, replacement);
                }
            }
            return Collections.unmodifiableMap(replacements);
        }
    }

    private enum EnumShape {
        STAIR,
        SLAB,
        WALL
    }
}

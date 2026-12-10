package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.api.DungeonRequest;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonPlanner;
import com.github.brainage04.procedural_dungeon.command.GenerateDungeonCommand;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpecLoader;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.guardian.EnumDungeonGuardian;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import com.github.brainage04.procedural_dungeon.lock.EnumDungeonKeyType;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonGenerationProfiler;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonProgressionRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayoutCompiler;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonStructure;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

/** Layout compilation, natural world generation, and placement-processor tests. */
public final class LayoutGameTests {
    private static final @NotNull Identifier NETHER_STRUCTURE =
            ProceduralDungeon.of("dungeon/the_nether/soul_sand_valley/tier_2");
    private static final int LAYOUTS_PER_TIER = 50;
    // Each natural-generation run builds in fresh chunks, because the test world is kept between
    // runs.
    private static final @NotNull AtomicInteger NATURAL_RUNS = new AtomicInteger();

    private LayoutGameTests() {}

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "released_servers_read_specs_from_the_jar",
                        LayoutGameTests::releasedServersReadSpecsFromTheJar),
                new DungeonGameTestSuite.TestCase(
                        "solid_density_samples_each_column_once",
                        LayoutGameTests::solidDensitySamplesEachColumnOnce),
                new DungeonGameTestSuite.TestCase(
                        "weighted_templates_are_tried_once_per_socket",
                        LayoutGameTests::weightedTemplatesAreTriedOncePerSocket),
                new DungeonGameTestSuite.TestCase(
                        "boss_key_vault_is_on_another_branch",
                        LayoutGameTests::bossKeyVaultIsOnAnotherBranch),
                new DungeonGameTestSuite.TestCase(
                        "buried_progression_rooms_are_carved_out",
                        LayoutGameTests::buriedProgressionRoomsAreCarvedOut),
                new DungeonGameTestSuite.TestCase(
                        "natural_starts_build_in_the_overworld",
                        helper -> naturalStartsBuild(helper, Level.OVERWORLD)),
                new DungeonGameTestSuite.TestCase(
                        "natural_starts_build_in_the_nether",
                        helper -> naturalStartsBuild(helper, Level.NETHER)),
                new DungeonGameTestSuite.TestCase(
                        "natural_starts_build_in_the_end",
                        helper -> naturalStartsBuild(helper, Level.END)),
                new DungeonGameTestSuite.TestCase(
                        "biome_is_read_at_the_start_piece",
                        LayoutGameTests::biomeIsReadAtTheStartPiece),
                new DungeonGameTestSuite.TestCase(
                        "saved_elements_of_0f433eff_still_decode",
                        LayoutGameTests::savedElementsOf0f433effStillDecode),
                new DungeonGameTestSuite.TestCase(
                        "saved_elements_of_older_releases_still_decode",
                        LayoutGameTests::savedElementsOfOlderReleasesStillDecode),
                new DungeonGameTestSuite.TestCase(
                        "terrain_is_buried_around_every_room",
                        LayoutGameTests::terrainIsBuriedAroundEveryRoom),
                new DungeonGameTestSuite.TestCase(
                        "geometry_caches_follow_reloaded_templates",
                        LayoutGameTests::geometryCachesFollowReloadedTemplates),
                new DungeonGameTestSuite.TestCase(
                        "plan_failures_stay_at_the_base_rate_as_the_rooms_grow",
                        LayoutGameTests::planFailuresStayAtTheBaseRateAsTheRoomsGrow),
                new DungeonGameTestSuite.TestCase(
                        "room_targets_are_met_by_most_seeds",
                        LayoutGameTests::roomTargetsAreMetByMostSeeds));
    }

    /**
     * A server whose working directory sits inside a folder that looks like a ProceduralDungeon
     * checkout must still read its specs from the jar, unless development mode asks for the source
     * tree.
     */
    public static void releasedServersReadSpecsFromTheJar(final @NotNull GameTestHelper helper) {
        final Path checkout;
        try {
            checkout = Files.createTempDirectory("procedural_dungeon_specs");
            final Path specs =
                    Files.createDirectories(
                            checkout.resolve("common/src/main/resources/procedural_dungeon"));
            Files.writeString(specs.resolve("tiers.json"), "{\"planted\": true}");
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        final Path workingDirectory = checkout.resolve("run/server");

        final JsonObject released = DungeonSpecLoader.load("tiers.json", workingDirectory);
        helper.assertTrue(
                !released.has("planted"),
                "Without the development flag the jar's tiers.json must win");

        final String previous = System.getProperty(DungeonSpecLoader.SOURCE_SPECS_PROPERTY);
        System.setProperty(DungeonSpecLoader.SOURCE_SPECS_PROPERTY, "true");
        try {
            helper.assertTrue(
                    DungeonSpecLoader.load("tiers.json", workingDirectory).has("planted"),
                    "With the development flag the source tree's tiers.json must win");
        } finally {
            if (previous == null) {
                System.clearProperty(DungeonSpecLoader.SOURCE_SPECS_PROPERTY);
            } else {
                System.setProperty(DungeonSpecLoader.SOURCE_SPECS_PROPERTY, previous);
            }
        }
        helper.succeed();
    }

    /**
     * Nether starts pick their height from 25 terrain columns. Each column must be sampled once per
     * start, not once per candidate height, and the chosen height must be the window with the most
     * solid ground.
     */
    public static void solidDensitySamplesEachColumnOnce(final @NotNull GameTestHelper helper) {
        final StagedDungeonStructure structure =
                (StagedDungeonStructure)
                        helper.getLevel()
                                .registryAccess()
                                .lookupOrThrow(Registries.STRUCTURE)
                                .getValue(NETHER_STRUCTURE);
        helper.assertTrue(
                structure != null, "The Nether structure must be registered: " + NETHER_STRUCTURE);
        final LevelHeightAccessor height = LevelHeightAccessor.create(0, 256);
        // Solid ground from y 40 to 70, plus a solid pillar of varying height in each column.
        final AtomicInteger samples = new AtomicInteger();
        final StagedDungeonStructure.IColumnSampler sampler =
                (x, z) -> {
                    samples.incrementAndGet();
                    return syntheticColumn(height, x, z);
                };

        final int chosen = structure.selectSolidDensityY(height, sampler, 8, 8, -1);
        helper.assertTrue(
                samples.get() == 25,
                "Solid density must sample 25 columns once each, sampled " + samples.get());

        int expected = -1;
        int bestScore = Integer.MIN_VALUE;
        for (int candidate = 24; candidate <= 104; candidate += 4) {
            int score = 0;
            for (int x = 8 - 16; x <= 8 + 16; x += 8) {
                for (int z = 8 - 16; z <= 8 + 16; z += 8) {
                    final NoiseColumn column = syntheticColumn(height, x, z);
                    for (int y = candidate; y < candidate + 24; y++) {
                        final BlockState state = column.getBlock(y);
                        if (!state.isAir() && state.getFluidState().isEmpty()) {
                            score++;
                        }
                    }
                }
            }
            if (score > bestScore) {
                bestScore = score;
                expected = candidate;
            }
        }
        helper.assertTrue(
                chosen == expected,
                "Solid density must choose y %d, chose %d".formatted(expected, chosen));
        helper.succeed();
    }

    private static @NotNull NoiseColumn syntheticColumn(
            final @NotNull LevelHeightAccessor height, final int x, final int z) {
        final BlockState[] states = new BlockState[height.getHeight()];
        final int pillarTop = 70 + Math.floorMod(x * 31 + z * 17, 29);
        for (int y = 0; y < states.length; y++) {
            final boolean solid =
                    (y >= 40 && y <= 70)
                            || (y > 70 && y <= pillarTop && Math.floorMod(x + z, 16) == 0);
            states[y] =
                    solid
                            ? Blocks.NETHERRACK.defaultBlockState()
                            : y < 32
                                    ? Blocks.LAVA.defaultBlockState()
                                    : Blocks.AIR.defaultBlockState();
        }
        return new NoiseColumn(height.getMinY(), states);
    }

    /**
     * Pools list each template once per weight. A socket where nothing fits must try each template
     * once, not once per weight.
     */
    public static void weightedTemplatesAreTriedOncePerSocket(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos origin = new BlockPos(-24576, 40, 24576);
        // Every hallway is longer than the bounds allow, so every socket of the start room fails.
        DungeonGenerationProfiler.begin();
        final Optional<StagedDungeonLayout> layout;
        final DungeonGenerationProfiler.Snapshot profile;
        try {
            layout =
                    compile(
                            level,
                            EnumDungeonTheme.COBBLESTONE,
                            EnumDungeonTier.TIER_1,
                            origin,
                            new JigsawStructure.MaxDistance(8));
        } finally {
            profile = DungeonGenerationProfiler.finish();
        }
        helper.assertTrue(
                layout.isEmpty(), "A start room whose hallways cannot fit must not compile");
        helper.assertTrue(
                profile.graphSourceJigsaws() > 0 && !profile.graphCandidateCounts().isEmpty(),
                "The profiler must record the failed sockets");
        for (final DungeonGenerationProfiler.GraphCandidateCount count :
                profile.graphCandidateCounts()) {
            helper.assertTrue(
                    count.attempts() <= profile.graphSourceJigsaws(),
                    "%s was tried %d times for %d sockets"
                            .formatted(
                                    count.template(),
                                    count.attempts(),
                                    profile.graphSourceJigsaws()));
        }
        helper.succeed();
    }

    /**
     * The boss key vault must hang off a different branch than the boss room: their routes split at
     * the hub, the first piece below the root with more than one child. Most seeds must still
     * compile.
     */
    public static void bossKeyVaultIsOnAnotherBranch(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
            int compiled = 0;
            for (int seed = 0; seed < LAYOUTS_PER_TIER; seed++) {
                final BlockPos origin =
                        new BlockPos(16384 + seed * 1024, 40, -16384 - tier.tier * 8192);
                final Optional<StagedDungeonLayout> layout =
                        GenerateDungeonCommand.compileLayout(
                                level, EnumDungeonTheme.COBBLESTONE, tier, tier.size, origin);
                if (layout.isEmpty()) {
                    continue;
                }
                compiled++;
                final StagedDungeonLayout dungeon = layout.get();
                final String label = "tier %d at %s".formatted(tier.tier, origin.toShortString());
                helper.assertTrue(
                        dungeon.parents().size() == dungeon.pieces().size(),
                        "The layout must record every piece's parent: " + label);
                final int boss = pieceIndex(dungeon, DungeonProgressionRooms.BOSS_ROOM);
                final int vault = pieceIndex(dungeon, DungeonProgressionRooms.BOSS_KEY_VAULT);
                final int hub = hub(dungeon.parents());
                final int bossBranch = branch(dungeon.parents(), boss, hub);
                final int vaultBranch = branch(dungeon.parents(), vault, hub);
                helper.assertTrue(
                        bossBranch != vaultBranch,
                        "The vault (piece %d) must not share branch %d with the boss room (piece %d): %s"
                                .formatted(vault, bossBranch, boss, label));
            }
            helper.assertTrue(
                    compiled * 10 >= LAYOUTS_PER_TIER * 9,
                    "At least 90%% of tier %d layouts must compile, %d of %d did"
                            .formatted(tier.tier, compiled, LAYOUTS_PER_TIER));
        }
        helper.succeed();
    }

    private static int pieceIndex(
            final @NotNull StagedDungeonLayout layout, final @NotNull Identifier template) {
        for (int i = 0; i < layout.pieces().size(); i++) {
            if (layout.pieces().get(i).element() instanceof VariantSinglePoolElement variant
                    && variant.templateLocation().equals(template)) {
                return i;
            }
        }
        throw new AssertionError("The layout has no " + template);
    }

    private static int hub(final @NotNull List<Integer> parents) {
        int hub = 0;
        while (true) {
            int onlyChild = -1;
            int children = 0;
            for (int i = 0; i < parents.size(); i++) {
                if (parents.get(i) == hub) {
                    onlyChild = i;
                    children++;
                }
            }
            if (children != 1) {
                return hub;
            }
            hub = onlyChild;
        }
    }

    private static int branch(
            final @NotNull List<Integer> parents, final int piece, final int hub) {
        int current = piece;
        while (current != -1) {
            final int parent = parents.get(current);
            if (parent == hub) {
                return current;
            }
            current = parent;
        }
        throw new AssertionError("Piece %d does not hang below the hub %d".formatted(piece, hub));
    }

    /**
     * Boss, vault, and miniboss rooms buried in solid stone must come out hollow: every air cell of
     * the template is air in the world, including the guardian's spawn cell, so nothing blocks the
     * room or entombs the guardian.
     */
    public static void buriedProgressionRoomsAreCarvedOut(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final int run = NATURAL_RUNS.getAndIncrement();
        final BlockPos origin = new BlockPos(-20480 - run * 512, 40, -20480);
        final EnumDungeonTier tier = EnumDungeonTier.TIER_3;
        final StagedDungeonLayout layout =
                GenerateDungeonCommand.compileLayout(
                                level, EnumDungeonTheme.COBBLESTONE, tier, tier.size, origin)
                        .orElseThrow(() -> new AssertionError("Layout must compile"));
        final List<StagedDungeonPieceSpec> rooms = new ArrayList<>();
        rooms.add(layout.pieces().get(pieceIndex(layout, DungeonProgressionRooms.BOSS_ROOM)));
        rooms.add(layout.pieces().get(pieceIndex(layout, DungeonProgressionRooms.BOSS_KEY_VAULT)));
        final StructurePoolElement miniboss =
                roomPoolElement(
                        level,
                        EnumDungeonTheme.COBBLESTONE,
                        tier,
                        DungeonProgressionRooms.MINIBOSS_ROOM);
        final BlockPos minibossPos = origin.offset(0, 0, -256);
        rooms.add(
                new StagedDungeonPieceSpec(
                        miniboss,
                        minibossPos,
                        Rotation.CLOCKWISE_90,
                        miniboss.getBoundingBox(
                                level.getStructureTemplateManager(),
                                minibossPos,
                                Rotation.CLOCKWISE_90),
                        0));

        final StructureTemplateManager templates = level.getStructureTemplateManager();
        for (final StagedDungeonPieceSpec room : rooms) {
            final BoundingBox box = room.boundingBox();
            final BoundingBox solid = box.inflatedBy(1);
            for (final BlockPos pos :
                    BlockPos.betweenClosed(
                            solid.minX(),
                            solid.minY(),
                            solid.minZ(),
                            solid.maxX(),
                            solid.maxY(),
                            solid.maxZ())) {
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            StagedDungeonGenerationManager.placeSynchronously(
                    level, List.of(room), LiquidSettings.IGNORE_WATERLOGGING);

            final Identifier template =
                    ((VariantSinglePoolElement) room.element()).templateLocation();
            final StructureTemplate structure = templates.getOrCreate(template);
            final StructurePlaceSettings settings =
                    new StructurePlaceSettings().setRotation(room.rotation());
            final List<BlockPos> hollow = new ArrayList<>();
            for (final Block block : List.of(Blocks.AIR, Blocks.CAVE_AIR, Blocks.STRUCTURE_BLOCK)) {
                structure
                        .filterBlocks(room.position(), settings, block)
                        .forEach(info -> hollow.add(info.pos()));
            }
            helper.assertTrue(
                    hollow.size() > 100,
                    "The %s template must have an interior".formatted(template));
            final List<String> filled =
                    hollow.stream()
                            .filter(pos -> !level.getBlockState(pos).isAir())
                            .map(
                                    pos ->
                                            "%s at %s"
                                                    .formatted(
                                                            level.getBlockState(pos).getBlock(),
                                                            pos.toShortString()))
                            .toList();
            helper.assertTrue(
                    filled.isEmpty(),
                    "Every air cell of buried %s must be air, %d of %d are not: %s"
                            .formatted(
                                    template,
                                    filled.size(),
                                    hollow.size(),
                                    filled.stream().limit(8).toList()));
            level.getEntitiesOfClass(
                            Mob.class,
                            AABB.of(box),
                            mob -> mob.entityTags().contains(EnumDungeonGuardian.TAG))
                    .forEach(Mob::discard);
        }
        helper.succeed();
    }

    private static @NotNull StructurePoolElement roomPoolElement(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier,
            final @NotNull Identifier template) {
        final ResourceKey<StructureTemplatePool> roomPool =
                RegistryKeyUtils.create(
                        Registries.TEMPLATE_POOL,
                        "%s/hallway/room".formatted(RegistryKeyUtils.getKeyString(theme, tier)));
        return level
                .registryAccess()
                .lookupOrThrow(Registries.TEMPLATE_POOL)
                .getOrThrow(roomPool)
                .value()
                .getShuffledTemplates(RandomSource.create(0L))
                .stream()
                .filter(
                        element ->
                                element instanceof VariantSinglePoolElement variant
                                        && variant.templateLocation().equals(template))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The room pool must contain " + template));
    }

    /**
     * Natural generation end to end in one dimension: a seeded start from the dimension's default
     * world generator, its marker's post-processing, and the staged job it queues must build the
     * boss room, its locked door, and the key vault, then drain every job and release every
     * force-loaded chunk.
     */
    public static void naturalStartsBuild(
            final @NotNull GameTestHelper helper, final @NotNull ResourceKey<Level> dimension) {
        final ServerLevel level = helper.getLevel().getServer().getLevel(dimension);
        helper.assertTrue(level != null, "The test server must have " + dimension.identifier());
        final NaturalStart natural =
                naturalStart(level, dimension, NATURAL_RUNS.getAndIncrement(), pieces -> true);
        final BoundingBox bounds = natural.start().getBoundingBox();
        // Generate the dungeon's chunks up front, so the ticks the test waits for only place
        // pieces.
        for (int x = bounds.minX() >> 4; x <= bounds.maxX() >> 4; x++) {
            for (int z = bounds.minZ() >> 4; z <= bounds.maxZ() >> 4; z++) {
                level.getChunk(x, z);
            }
        }
        final ChunkPos startChunk = natural.start().getChunkPos();
        final BoundingBox startChunkBox =
                new BoundingBox(
                        startChunk.getMinBlockX(),
                        level.getMinY(),
                        startChunk.getMinBlockZ(),
                        startChunk.getMaxBlockX(),
                        level.getMaxY(),
                        startChunk.getMaxBlockZ());
        natural.start()
                .placeInChunk(
                        level,
                        level.structureManager(),
                        level.getChunkSource().getGenerator(),
                        RandomSource.create(0L),
                        startChunkBox,
                        startChunk);

        final List<StagedDungeonPieceSpec> pieces = natural.pieces();
        final BoundingBox bossBox =
                pieces.get(pieceIndex(pieces, DungeonProgressionRooms.BOSS_ROOM)).boundingBox();
        final BoundingBox vaultBox =
                pieces.get(pieceIndex(pieces, DungeonProgressionRooms.BOSS_KEY_VAULT))
                        .boundingBox();
        final String label = "%s start at %s".formatted(dimension.identifier(), startChunk);
        helper.succeedWhen(
                () -> {
                    helper.assertTrue(
                            StagedDungeonGenerationManager.status(level).jobs() == 0
                                    || level.dimension() == Level.OVERWORLD,
                            "Every queued job must finish: " + label);
                    final List<ResourceKey<LootTable>> bossLoot = chestLoot(level, bossBox);
                    helper.assertTrue(
                            bossLoot.size() == 2
                                    && bossLoot.stream()
                                            .allMatch(
                                                    loot ->
                                                            loot.identifier()
                                                                    .getPath()
                                                                    .startsWith("boss_room/")),
                            "The boss room must be built with its two chests: " + label);
                    // The vault is rolled from its tiered loot when placed, so its Boss Key can
                    // carry the door's key id.
                    helper.assertTrue(
                            boundBossKeys(level, vaultBox) == 1,
                            "The vault must be built holding one bound Boss Key: " + label);
                    final BlockPos door =
                            BlockPos.betweenClosedStream(bossBox)
                                    .filter(pos -> level.getBlockState(pos).is(Blocks.IRON_DOOR))
                                    .findFirst()
                                    .map(BlockPos::immutable)
                                    .orElseThrow(
                                            () ->
                                                    new AssertionError(
                                                            "The boss room must have its door: "
                                                                    + label));
                    helper.assertTrue(
                            DungeonLockManager.isExplosionProtected(level, door),
                            "The boss room door must be locked: " + label);
                    if (level.dimension() != Level.OVERWORLD) {
                        helper.assertTrue(
                                level.getForceLoadedChunks().isEmpty(),
                                "Finished jobs must not leave force-loaded chunks: "
                                        + label
                                        + " "
                                        + level.getForceLoadedChunks());
                    }
                });
    }

    /**
     * Pool elements saved under 0f433eff still decode. Unplaced structure pieces and staged jobs
     * store their element's processor list by id, and a piece whose list is missing is dropped, so
     * a dungeon generated before a release would lose its unbuilt rooms. The element is copied from
     * 0f433eff's {@code dungeon/overworld/lush/tier_1/hallway/room} pool, whose template lists were
     * named by a hash of their contents; every id of the legacy map must resolve too.
     */
    public static void savedElementsOf0f433effStillDecode(final @NotNull GameTestHelper helper) {
        final RegistryAccess registries = helper.getLevel().registryAccess();
        final JsonObject saved =
                JsonParser.parseString(
                                """
                                {
                                  "branch_limit": 1,
                                  "element_type": "procedural_dungeon:variant_single_pool_element",
                                  "location": "procedural_dungeon:dungeon/hallway/room/armorsmith/tier_1",
                                  "override_liquid_settings": "ignore_waterlogging",
                                  "processors": "procedural_dungeon:dungeon/profile/6e2a95612c7bdfb8",
                                  "projection": "rigid",
                                  "spawner_tier": 1,
                                  "variant": "procedural_dungeon:dungeon/overworld/lush/tier_1"
                                }
                                """)
                        .getAsJsonObject();
        final DataResult<StructurePoolElement> decoded =
                StructurePoolElement.CODEC.parse(
                        registries.createSerializationContext(JsonOps.INSTANCE), saved);
        helper.assertTrue(
                decoded.isSuccess(),
                "A pool element saved under 0f433eff must decode: "
                        + decoded.error().map(error -> error.message()).orElse(""));

        final Registry<StructureProcessorList> lists =
                registries.lookupOrThrow(Registries.PROCESSOR_LIST);
        final List<String> missing =
                DungeonSpecLoader.load("legacy_processor_lists.json", Path.of("").toAbsolutePath())
                        .getAsJsonObject("ids")
                        .keySet()
                        .stream()
                        .filter(id -> !lists.containsKey(ProceduralDungeon.of(id)))
                        .toList();
        helper.assertTrue(
                missing.isEmpty(),
                "Every legacy processor list id must resolve, missing " + missing);
        helper.succeed();
    }

    /**
     * Pool elements saved under releases before 0f433eff still decode: a world keeps the dungeons
     * of every release it ran, and their elements name the hashed lists of their own release. The
     * first four are copied from d71c751b's (p20, p21) nether wastes tier 1 pools and are the ids
     * live's saved starts named and 0f433eff lacked; the last two come from the p16 and p11 jars.
     */
    public static void savedElementsOfOlderReleasesStillDecode(
            final @NotNull GameTestHelper helper) {
        final RegistryOps<JsonElement> ops =
                helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        final String[][] saved = {
            {"hallway/small", "f0f089debd8938fa", "the_nether/nether_wastes/tier_1", "1", "1"},
            {
                "hallway/room/staircase_diagonal_down",
                "179afee447b850c8",
                "the_nether/nether_wastes/tier_1",
                "1",
                "1"
            },
            {
                "hallway/trap/spawners",
                "c271f72185036fc9",
                "the_nether/nether_wastes/tier_1",
                "1",
                "1"
            },
            {"start", "629d31d8fcc09044", "the_nether/nether_wastes/tier_1", "1", "1"},
            {"hallway/end/medium", "0032661daaa0638f", "overworld/stronghold/tier_1", "1", "1"},
            {"hallway/loot/small", "00278bb96ee872c2", "the_end/end_city/tier_3", "2", "3"}
        };
        final List<String> failures = new ArrayList<>();
        for (final String[] element : saved) {
            final JsonObject json = new JsonObject();
            json.addProperty("branch_limit", Integer.parseInt(element[3]));
            json.addProperty("element_type", "procedural_dungeon:variant_single_pool_element");
            json.addProperty("location", "procedural_dungeon:dungeon/" + element[0]);
            json.addProperty("override_liquid_settings", "ignore_waterlogging");
            json.addProperty("processors", "procedural_dungeon:dungeon/profile/" + element[1]);
            json.addProperty("projection", "rigid");
            json.addProperty("spawner_tier", Integer.parseInt(element[4]));
            json.addProperty("variant", "procedural_dungeon:dungeon/" + element[2]);
            StructurePoolElement.CODEC
                    .parse(ops, json)
                    .ifError(error -> failures.add(element[1] + ": " + error.message()));
        }
        helper.assertTrue(
                failures.isEmpty(), "Elements saved before 0f433eff must decode: " + failures);
        helper.succeed();
    }

    /**
     * A natural start's biome is read where its start piece stands, as for vanilla's jigsaw
     * structures: the generation point, which {@code Structure.GenerationContext#isValidBiome}
     * tests, is the centre of the start piece and inside its box.
     */
    public static void biomeIsReadAtTheStartPiece(final @NotNull GameTestHelper helper) {
        for (final ResourceKey<Level> dimension :
                List.of(Level.OVERWORLD, Level.NETHER, Level.END)) {
            final ServerLevel level = helper.getLevel().getServer().getLevel(dimension);
            helper.assertTrue(level != null, "The test server must have " + dimension.identifier());
            final NaturalStart natural =
                    naturalStart(level, dimension, NATURAL_RUNS.getAndIncrement(), pieces -> true);
            final NaturalWorld world = naturalWorld(level, dimension);
            final ChunkPos chunk = natural.start().getChunkPos();
            final BlockPos point =
                    world.structure()
                            .value()
                            .findValidGenerationPoint(world.context(level, chunk))
                            .orElseThrow(
                                    () ->
                                            new AssertionError(
                                                    "The start at %s must have a generation point"
                                                            .formatted(chunk)))
                            .position();
            final BoundingBox startBox = natural.pieces().getFirst().boundingBox();
            helper.assertTrue(
                    point.getX() == (startBox.minX() + startBox.maxX()) / 2
                            && point.getZ() == (startBox.minZ() + startBox.maxZ()) / 2
                            && point.getY() >= startBox.minY()
                            && point.getY() <= startBox.maxY(),
                    "%s: the biome must be read at the start piece's centre %s, read at %s"
                            .formatted(dimension.identifier(), startBox, point.toShortString()));
        }
        helper.succeed();
    }

    /**
     * Terrain adaptation must bury every room of a natural start, not only the layout's lowest
     * level: the ground density inside a room well above the lowest floor gets a burying
     * contribution.
     */
    public static void terrainIsBuriedAroundEveryRoom(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        helper.assertTrue(level != null, "The test server must have the Nether");
        final NaturalStart natural =
                naturalStart(
                        level,
                        Level.NETHER,
                        NATURAL_RUNS.getAndIncrement(),
                        pieces -> !upperRooms(pieces).isEmpty());
        final List<BoundingBox> upperRooms = upperRooms(natural.pieces());

        // The pieces of a non-jigsaw start enter the beardifier as their own boxes, as in
        // Beardifier.forStructuresInChunk.
        final TerrainAdjustment adjustment = natural.start().getStructure().terrainAdaptation();
        final List<Beardifier.Rigid> rigids =
                natural.start().getPieces().stream()
                        .map(piece -> new Beardifier.Rigid(piece.getBoundingBox(), adjustment, 0))
                        .toList();
        final Beardifier beardifier =
                new Beardifier(rigids, List.of(), natural.start().getBoundingBox().inflatedBy(24));
        for (final BoundingBox room : upperRooms) {
            final BlockPos center = room.getCenter();
            final float density =
                    beardifier.sampleValue(
                            SamplerContext.EMPTY_UNCACHED,
                            center.getX(),
                            room.minY() + 1,
                            center.getZ());
            helper.assertTrue(
                    density > 0.0,
                    "The ground around the room at %s must be buried, density %.3f"
                            .formatted(center.toShortString(), density));
        }
        helper.succeed();
    }

    /** Pieces whose floor is beyond the burying reach of the lowest floor (12 blocks). */
    private static @NotNull List<BoundingBox> upperRooms(
            final @NotNull List<StagedDungeonPieceSpec> pieces) {
        final int lowestFloor =
                pieces.stream().mapToInt(piece -> piece.boundingBox().minY()).min().orElseThrow();
        return pieces.stream()
                .map(StagedDungeonPieceSpec::boundingBox)
                .filter(box -> box.minY() >= lowestFloor + 16)
                .toList();
    }

    private record NaturalStart(
            @NotNull StructureStart start, @NotNull List<StagedDungeonPieceSpec> pieces) {}

    /** A dimension's default world generator, as a default world with a fixed seed builds it. */
    private record NaturalWorld(
            @NotNull Holder<Structure> structure,
            @NotNull NoiseBasedChunkGenerator generator,
            @NotNull BiomeSource biomeSource,
            @NotNull RandomState randomState,
            long seed) {
        Structure.@NotNull GenerationContext context(
                final @NotNull ServerLevel level, final @NotNull ChunkPos chunk) {
            return new Structure.GenerationContext(
                    level.registryAccess(),
                    this.generator,
                    this.biomeSource,
                    this.randomState.createClimateSampler(SamplerContext.EMPTY_UNCACHED),
                    this.randomState,
                    level.getStructureTemplateManager(),
                    this.seed,
                    chunk,
                    level,
                    biome -> true);
        }
    }

    /** The dimension's tier 2 dungeon and default world generator. */
    private static @NotNull NaturalWorld naturalWorld(
            final @NotNull ServerLevel level, final @NotNull ResourceKey<Level> dimension) {
        final Identifier structureId;
        final ResourceKey<NoiseGeneratorSettings> settings;
        if (dimension == Level.NETHER) {
            structureId = NETHER_STRUCTURE;
            settings = NoiseGeneratorSettings.NETHER;
        } else if (dimension == Level.END) {
            structureId = ProceduralDungeon.of("dungeon/the_end/end_city/tier_2");
            settings = NoiseGeneratorSettings.END;
        } else {
            structureId = ProceduralDungeon.of("dungeon/overworld/cobblestone/tier_2");
            settings = NoiseGeneratorSettings.OVERWORLD;
        }
        final RegistryAccess registries = level.registryAccess();
        final Holder<Structure> structure =
                registries
                        .lookupOrThrow(Registries.STRUCTURE)
                        .getOrThrow(ResourceKey.create(Registries.STRUCTURE, structureId));
        final Registry<Biome> biomes = registries.lookupOrThrow(Registries.BIOME);
        final BiomeSource biomeSource =
                dimension == Level.END
                        ? TheEndBiomeSource.create(biomes)
                        : MultiNoiseBiomeSource.createFromPreset(
                                registries
                                        .lookupOrThrow(
                                                Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                                        .getOrThrow(
                                                dimension == Level.NETHER
                                                        ? MultiNoiseBiomeSourceParameterLists.NETHER
                                                        : MultiNoiseBiomeSourceParameterLists
                                                                .OVERWORLD));
        final NoiseBasedChunkGenerator generator =
                new NoiseBasedChunkGenerator(
                        biomeSource,
                        registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(settings));
        final long seed = 0x5EED_D06EL;
        final RandomState randomState =
                RandomState.create(
                        registries.lookupOrThrow(Registries.NOISE),
                        seed,
                        registries
                                .lookupOrThrow(Registries.NOISE_SETTINGS)
                                .getOrThrow(settings)
                                .value());
        return new NaturalWorld(structure, generator, biomeSource, randomState, seed);
    }

    /**
     * The first valid start of the dimension's tier 2 dungeon in a fresh area whose layout {@code
     * accept} takes, generated as by a default world.
     */
    private static @NotNull NaturalStart naturalStart(
            final @NotNull ServerLevel level,
            final @NotNull ResourceKey<Level> dimension,
            final int run,
            final @NotNull Predicate<List<StagedDungeonPieceSpec>> accept) {
        final NaturalWorld world = naturalWorld(level, dimension);
        final StructurePieceSerializationContext serialization =
                StructurePieceSerializationContext.fromLevel(level);

        // The End's outer islands start 1000 blocks out; the other dimensions have ground
        // everywhere.
        final int baseChunk = 96 + run * 64;
        for (int attempt = 0; attempt < 256; attempt++) {
            final ChunkPos chunk =
                    new ChunkPos(baseChunk + attempt % 16 * 3, baseChunk + attempt / 16 * 3);
            final StructureStart start =
                    world.structure()
                            .value()
                            .generate(
                                    world.structure(),
                                    dimension,
                                    level.registryAccess(),
                                    world.generator(),
                                    world.biomeSource(),
                                    world.randomState()
                                            .createClimateSampler(SamplerContext.EMPTY_UNCACHED),
                                    world.randomState(),
                                    level.getStructureTemplateManager(),
                                    world.seed(),
                                    chunk,
                                    0,
                                    level,
                                    biome -> true);
            if (start.isValid()) {
                final List<StagedDungeonPieceSpec> pieces = markerPieces(start, serialization);
                if (accept.test(pieces)) {
                    return new NaturalStart(start, pieces);
                }
            }
        }
        throw new AssertionError(
                "No valid %s start near chunk %d, %d"
                        .formatted(world.structure().getRegisteredName(), baseChunk, baseChunk));
    }

    /** The layout the start's marker queues, read back from the marker's saved form. */
    private static @NotNull List<StagedDungeonPieceSpec> markerPieces(
            final @NotNull StructureStart start,
            final @NotNull StructurePieceSerializationContext serialization) {
        final StructurePiece marker = start.getPieces().getFirst();
        final RegistryOps<Tag> ops =
                serialization.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        final List<StagedDungeonPieceSpec> pieces =
                marker.createTag(serialization)
                        .read("pieces", StagedDungeonPieceSpec.CODEC.listOf(), ops)
                        .orElse(List.of());
        if (pieces.isEmpty()) {
            throw new AssertionError("The start's first piece must be the staged dungeon marker");
        }
        return pieces;
    }

    private static int pieceIndex(
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull Identifier template) {
        for (int i = 0; i < pieces.size(); i++) {
            if (pieces.get(i).element() instanceof VariantSinglePoolElement variant
                    && variant.templateLocation().equals(template)) {
                return i;
            }
        }
        throw new AssertionError("The layout has no " + template);
    }

    /**
     * Pool elements cache template geometry. After a resource reload replaces a template, the next
     * lookup must read the new template's size, jigsaws, and markers instead of the cached ones.
     */
    public static void geometryCachesFollowReloadedTemplates(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final StructureTemplateManager templates = level.getStructureTemplateManager();
        final Identifier probe = ProceduralDungeon.of("gametest/geometry_cache_probe");
        final HolderLookup<Block> blocks = level.holderLookup(Registries.BLOCK);
        final StructureTemplate vault =
                templates.getOrCreate(DungeonProgressionRooms.BOSS_KEY_VAULT);
        final StructureTemplate bossRoom = templates.getOrCreate(DungeonProgressionRooms.BOSS_ROOM);
        try {
            templates.remove(probe);
            templates.getOrCreate(probe).load(blocks, vault.save(new CompoundTag()));
            final VariantSinglePoolElement element =
                    new VariantSinglePoolElement(
                            (SinglePoolElement)
                                    StructurePoolElement.single(probe.toString())
                                            .apply(StructureTemplatePool.Projection.RIGID),
                            ProceduralDungeon.of("cobblestone/tier_1"),
                            1,
                            Integer.MAX_VALUE);
            final BoundingBox before =
                    element.getBoundingBox(templates, BlockPos.ZERO, Rotation.NONE);
            final List<BlockPos> jigsawsBefore = jigsawPositions(element, templates);
            helper.assertTrue(
                    before.getLength().equals(vault.getSize().offset(-1, -1, -1)),
                    "The probe must start as the vault: " + before);

            // A resource reload clears the manager, which then loads a new template object.
            templates.remove(probe);
            templates.getOrCreate(probe).load(blocks, bossRoom.save(new CompoundTag()));
            final BoundingBox after =
                    element.getBoundingBox(templates, BlockPos.ZERO, Rotation.NONE);
            helper.assertTrue(
                    after.getLength().equals(bossRoom.getSize().offset(-1, -1, -1)),
                    "A reloaded template must change the cached box, still " + after);
            final List<BlockPos> expectedJigsaws =
                    bossRoom.getJigsaws(BlockPos.ZERO, Rotation.NONE).stream()
                            .map(jigsaw -> jigsaw.pos())
                            .sorted(Comparator.comparingLong(BlockPos::asLong))
                            .toList();
            final List<BlockPos> jigsawsAfter = jigsawPositions(element, templates);
            helper.assertTrue(
                    !jigsawsAfter.equals(jigsawsBefore) && jigsawsAfter.equals(expectedJigsaws),
                    "A reloaded template must change the cached jigsaws, still " + jigsawsAfter);
        } finally {
            templates.remove(probe);
        }
        helper.succeed();
    }

    /**
     * The failures of untargeted planning on BM's five floors (tier 1 to 5 at depth 4, 8, 12, 16
     * and 20), 100 seeds for each of the 20 themes. The boss and miniboss rooms were made bigger
     * for the guardian fights, and a bigger room leaves a deep floor less space: tier 5 at depth 20
     * failed to plan 38 of 2,000 times before (95d181a0, 1.9%) and 112 of 2,000 (5.6%) after the
     * growth, and Brainage Minigames ends a run whose plan is empty. A request without a room
     * target now tries up to four seeds derived from its own before it plans nothing, and that
     * leaves none of the 10,000 plans empty (two tries leave 9 of 2,000 on floor 5), so every floor
     * must always plan.
     */
    public static void planFailuresStayAtTheBaseRateAsTheRoomsGrow(
            final @NotNull GameTestHelper helper) {
        planFailures(helper, EnumDungeonTheme.values().length, 0, new int[5], System.nanoTime());
    }

    /** Plans one theme's floors, then hands the next theme to the next tick. */
    private static void planFailures(
            final @NotNull GameTestHelper helper,
            final int themes,
            final int theme,
            final int @NotNull [] failed,
            final long started) {
        if (theme >= themes) {
            final String rates =
                    "failed plans per 2000 on floors 1-5: "
                            + Arrays.toString(failed)
                            + " in "
                            + (System.nanoTime() - started) / 1_000_000
                            + " ms";
            ProceduralDungeon.LOGGER.info("plan_failures {}", rates);
            for (int floor = 0; floor < 5; floor++) {
                helper.assertTrue(
                        failed[floor] == 0,
                        "Floor " + (floor + 1) + " must always plan, but " + rates);
            }
            helper.succeed();
            return;
        }
        final String name = EnumDungeonTheme.values()[theme].getSerializedName();
        for (int floor = 0; floor < 5; floor++) {
            for (int seed = 0; seed < 100; seed++) {
                if (DungeonPlanner.planNow(
                                helper.getLevel().getServer(),
                                new DungeonRequest(
                                        name,
                                        floor + 1,
                                        4 + 4 * floor,
                                        90_000L + seed * 7919L,
                                        false))
                        .isEmpty()) {
                    failed[floor]++;
                }
            }
        }
        helper.runAfterDelay(1, () -> planFailures(helper, themes, theme + 1, failed, started));
    }

    /**
     * A room target is met by most seeds, and docs/API.md says how many: 20 seeds for each of the
     * 20 themes at each tier, at the maximum depth, asking for the tier's cap. A target that is not
     * met has no plan, so a caller retries another seed; this fails if so few seeds meet it that
     * retrying stops being practical.
     */
    public static void roomTargetsAreMetByMostSeeds(final @NotNull GameTestHelper helper) {
        targetRates(helper, 0, new int[5], new int[5]);
    }

    /**
     * Plans one theme's targeted dungeons at every tier, then hands the next theme to the next
     * tick.
     */
    private static void targetRates(
            final @NotNull GameTestHelper helper,
            final int theme,
            final int @NotNull [] met,
            final int @NotNull [] asked) {
        if (theme >= EnumDungeonTheme.values().length) {
            final StringBuilder rates = new StringBuilder("room targets met per tier:");
            int allMet = 0;
            int all = 0;
            for (int tier = 0; tier < 5; tier++) {
                rates.append(" tier ").append(tier + 1).append(' ').append(met[tier]);
                rates.append('/').append(asked[tier]);
                allMet += met[tier];
                all += asked[tier];
                helper.assertTrue(
                        met[tier] * 10 >= asked[tier] * 6,
                        "At least 60% of the seeds must meet a tier-"
                                + (tier + 1)
                                + " cap: "
                                + rates);
            }
            ProceduralDungeon.LOGGER.info("room_target_rates {}", rates);
            helper.assertTrue(
                    allMet * 10 >= all * 7,
                    "At least 70% of all seeds must meet the cap: " + rates);
            helper.succeed();
            return;
        }
        final String name = EnumDungeonTheme.values()[theme].getSerializedName();
        for (int tier = 1; tier <= 5; tier++) {
            for (int seed = 0; seed < 20; seed++) {
                asked[tier - 1]++;
                if (DungeonPlanner.planNow(
                                helper.getLevel().getServer(),
                                new DungeonRequest(
                                        name,
                                        tier,
                                        ProceduralDungeonApi.MAX_DEPTH,
                                        5000L + seed * 7919L,
                                        false,
                                        ProceduralDungeonApi.maxRooms(tier)))
                        .isPresent()) {
                    met[tier - 1]++;
                }
            }
        }
        helper.runAfterDelay(1, () -> targetRates(helper, theme + 1, met, asked));
    }

    private static @NotNull List<BlockPos> jigsawPositions(
            final @NotNull VariantSinglePoolElement element,
            final @NotNull StructureTemplateManager templates) {
        return element
                .getShuffledJigsawBlocks(
                        templates, BlockPos.ZERO, Rotation.NONE, RandomSource.create(0L))
                .stream()
                .map(jigsaw -> jigsaw.pos())
                .sorted(Comparator.comparingLong(BlockPos::asLong))
                .toList();
    }

    private static @NotNull Optional<StagedDungeonLayout> compile(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier,
            final @NotNull BlockPos origin,
            final JigsawStructure.@NotNull MaxDistance maxDistance) {
        final ResourceKey<StructureTemplatePool> startPool =
                RegistryKeyUtils.create(
                        Registries.TEMPLATE_POOL,
                        "%s/start".formatted(RegistryKeyUtils.getKeyString(theme, tier)));
        final ChunkGenerator generator = level.getChunkSource().getGenerator();
        final Structure.GenerationContext context =
                new Structure.GenerationContext(
                        level.registryAccess(),
                        generator,
                        generator.getBiomeSource(),
                        level.getChunkSource()
                                .randomState()
                                .createClimateSampler(SamplerContext.EMPTY_UNCACHED),
                        level.getChunkSource().randomState(),
                        level.getStructureTemplateManager(),
                        level.getSeed(),
                        ChunkPos.containing(origin),
                        level,
                        ignored -> true);
        return StagedDungeonLayoutCompiler.compile(
                context,
                level.registryAccess()
                        .lookupOrThrow(Registries.TEMPLATE_POOL)
                        .getOrThrow(startPool),
                Optional.of(Identifier.withDefaultNamespace("start")),
                tier.size,
                origin,
                Optional.empty(),
                maxDistance,
                LiquidSettings.IGNORE_WATERLOGGING);
    }

    private static @NotNull List<ResourceKey<LootTable>> chestLoot(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        final List<ResourceKey<LootTable>> lootTables = new ArrayList<>();
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest
                    && chest.getLootTable() != null) {
                lootTables.add(chest.getLootTable());
            }
        }
        return lootTables;
    }

    /** Boss Keys carrying a key id in the chests inside {@code box}. */
    private static int boundBossKeys(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        int keys = 0;
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    if (EnumDungeonKeyType.BOSS.matches(chest.getItem(slot))
                            && EnumDungeonKeyType.keyId(chest.getItem(slot)).isPresent()) {
                        keys++;
                    }
                }
            }
        }
        return keys;
    }
}

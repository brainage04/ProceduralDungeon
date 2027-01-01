package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.api.DungeonRequest;
import com.github.brainage04.procedural_dungeon.api.IDungeonPlan;
import com.github.brainage04.procedural_dungeon.api.impl.CompiledPlan;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonPlanner;
import com.github.brainage04.procedural_dungeon.command.GenerateDungeonCommand;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawnerCaps;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawners;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.processor.FusedDungeonProcessor;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonProgressionRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.EnumDungeonPieceKind;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CartographyTableBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LoomBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SmithingTableBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.TargetBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public final class GeneratorSanityGameTests {
    private static final @NotNull Set<Identifier> SHARED_BLOCK_IDS =
            ids(
                    "anvil",
                    "barrel",
                    "blast_furnace",
                    "bone_block",
                    "bookshelf",
                    "campfire",
                    "candle",
                    "cartography_table",
                    "cauldron",
                    "chain",
                    "chest",
                    "chipped_anvil",
                    "chiseled_bookshelf",
                    "clay",
                    "coarse_dirt",
                    "comparator",
                    "crafter",
                    "crafting_table",
                    "damaged_anvil",
                    "dark_oak_fence",
                    "dark_oak_fence_gate",
                    "dark_oak_slab",
                    "dark_oak_stairs",
                    "dispenser",
                    "enchanting_table",
                    "fletching_table",
                    "furnace",
                    "glass",
                    "gold_block",
                    "gravel",
                    "grindstone",
                    "iron_bars",
                    "iron_block",
                    "iron_chain",
                    "iron_door",
                    "jukebox",
                    "ladder",
                    "lantern",
                    "lapis_block",
                    "lava",
                    "lever",
                    "loom",
                    "note_block",
                    "oak_fence",
                    "oak_log",
                    "oak_stairs",
                    "oak_wall_sign",
                    "piston",
                    "piston_head",
                    "pointed_dripstone",
                    "raw_copper_block",
                    "redstone_torch",
                    "redstone_wall_torch",
                    "redstone_wire",
                    "reinforced_deepslate",
                    "repeater",
                    "scaffolding",
                    "skeleton_skull",
                    "slime_block",
                    "smithing_table",
                    "smoker",
                    "smooth_stone",
                    "soul_lantern",
                    "soul_wall_torch",
                    "spawner",
                    "spruce_fence",
                    "spruce_slab",
                    "spruce_stairs",
                    "stone_button",
                    "stone_pressure_plate",
                    "stripped_oak_log",
                    "target",
                    "trial_spawner",
                    "water",
                    "waxed_copper_block",
                    "waxed_copper_bulb",
                    "white_bed");

    private static final int PLAYER_RADIUS = 16;

    private static final int SPAWN_TICKS = 400;

    private static final @NotNull AtomicInteger REGIONS = new AtomicInteger();

    private static final @NotNull BlockPos FLOOR_REGION = nextOrigin().offset(256, 0, 256);

    private static final int FLOOR_STRIDE = 224;
    private static final int FLOOR_ROW = 16;

    private static final int FLOOR_GAP = 32;

    private static final @NotNull AtomicInteger FLOOR_CELLS = new AtomicInteger();
    private static final @NotNull List<BoundingBox> FLOORS = new ArrayList<>();

    private static final @NotNull String PHANTOM_ROOST = "dungeon/hallway/room/phantom_roost/";

    private static final int PHANTOM_HEADROOM = 20;

    private static final int ROOST_FLOOR_ATTEMPTS = 24;

    private GeneratorSanityGameTests() {}

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "usable_blocks_keep_a_reachable_open_face",
                        GeneratorSanityGameTests::usableBlocksKeepAReachableOpenFace),
                new DungeonGameTestSuite.TestCase(
                        "every_room_is_crossable_from_each_entrance_to_each_exit",
                        GeneratorSanityGameTests::everyRoomIsCrossable),
                new DungeonGameTestSuite.TestCase(
                        "spawner_rooms_stay_within_their_cap",
                        GeneratorSanityGameTests::spawnerRoomsStayWithinTheirCap),
                new DungeonGameTestSuite.TestCase(
                        "spawner_pieces_near_the_boss_stay_within_the_area_cap",
                        GeneratorSanityGameTests::spawnersNearTheBossStayWithinTheAreaCap),
                new DungeonGameTestSuite.TestCase(
                        "lit_spawner_room_spawns_from_every_spawner_and_stays_within_its_cap",
                        GeneratorSanityGameTests
                                ::litSpawnerRoomSpawnsFromEverySpawnerAndStaysWithinItsCap),
                new DungeonGameTestSuite.TestCase(
                        "every_spawner_tag_allows_any_light",
                        GeneratorSanityGameTests::everySpawnerTagAllowsAnyLight),
                new DungeonGameTestSuite.TestCase(
                        "themed_floors_keep_their_themes_palette",
                        GeneratorSanityGameTests::themedFloorsKeepTheirThemesPalette),
                new DungeonGameTestSuite.TestCase(
                        "cobwebs_hang_in_every_dimension",
                        GeneratorSanityGameTests::cobwebsHangInEveryDimension),
                new DungeonGameTestSuite.TestCase(
                        "every_trap_template_takes_its_place_in_a_corridor",
                        GeneratorSanityGameTests::everyTrapTemplateTakesItsPlaceInACorridor),
                new DungeonGameTestSuite.TestCase(
                        "phantom_roost_joins_end_city_floors_from_tier_four",
                        GeneratorSanityGameTests::phantomRoostJoinsEndCityFloorsFromTierFour),
                new DungeonGameTestSuite.TestCase(
                        "phantom_roost_is_reachable_and_spawns_phantoms",
                        GeneratorSanityGameTests::phantomRoostIsReachableAndSpawnsPhantoms));
    }

    public static void everyTrapTemplateTakesItsPlaceInACorridor(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Registry<StructureTemplatePool> pools =
                level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
        final Set<Identifier> variants = new HashSet<>();
        final Set<Identifier> placed = new HashSet<>();
        int plans = 0;
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            for (final int tier : new int[] {1, 3, 5}) {
                for (long seed = 0; seed < 2; seed++) {
                    final Optional<IDungeonPlan> plan =
                            DungeonPlanner.planNow(
                                    level.getServer(),
                                    new DungeonRequest(
                                            theme.getSerializedName(), tier, 8, seed, false, 0));
                    if (plan.isEmpty()) {
                        continue;
                    }
                    plans++;
                    for (final StagedDungeonPieceSpec piece :
                            ((CompiledPlan) plan.get()).layout().pieces()) {
                        if (piece.element() instanceof VariantSinglePoolElement variant) {
                            variants.add(variant.variant());
                            if (EnumDungeonPieceKind.of(variant.templateLocation())
                                    == EnumDungeonPieceKind.TRAP) {
                                placed.add(variant.templateLocation());
                            }
                        }
                    }
                }
            }
        }
        final Set<Identifier> neverPlaced =
                new TreeSet<>(Comparator.comparing(Identifier::toString));
        for (final Identifier variant : variants) {
            final Optional<Holder.Reference<StructureTemplatePool>> pool =
                    pools.get(DungeonProgressionRooms.pool(variant, "hallway/trap"));
            if (pool.isEmpty()) {
                continue;
            }
            for (final StructurePoolElement element :
                    pool.get().value().getShuffledTemplates(RandomSource.create(0L))) {
                if (element instanceof VariantSinglePoolElement trap
                        && !placed.contains(trap.templateLocation())) {
                    neverPlaced.add(trap.templateLocation());
                }
            }
        }
        helper.assertTrue(plans >= 50, "Too few plans compiled: " + plans);
        helper.assertTrue(!placed.isEmpty(), "No trap was placed in " + plans + " plans");
        helper.assertTrue(
                neverPlaced.isEmpty(),
                "Trap templates offered but never placed in " + plans + " plans: " + neverPlaced);
        helper.succeed();
    }

    public static void usableBlocksKeepAReachableOpenFace(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        int checked = 0;
        for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
            final StagedDungeonLayout layout =
                    placeWholeFloor(level, EnumDungeonTheme.COBBLESTONE, tier);
            for (final StagedDungeonPieceSpec piece : layout.pieces()) {
                checked += checkPieceUsableBlocks(helper, level, piece, piece.boundingBox());
            }
            level.getEntitiesOfClass(Mob.class, AABB.of(layout.boundingBox()))
                    .forEach(Mob::discard);
        }
        helper.assertTrue(checked > 0, "The floors must hold interactive blocks to check");
        helper.succeed();
    }

    public static void everyRoomIsCrossable(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
            final String label = "tier %d".formatted(tier.tier);
            final StagedDungeonLayout layout =
                    placeWholeFloor(level, EnumDungeonTheme.COBBLESTONE, tier);
            helper.assertTrue(
                    !ports(level, layout.pieces().getFirst()).isEmpty(),
                    "The start piece must have a walkable port: " + label);
            for (final StagedDungeonPieceSpec piece : layout.pieces()) {
                final String pieceLabel =
                        "%s piece %s at %s"
                                .formatted(
                                        label,
                                        templateName(piece),
                                        piece.position().toShortString());
                final List<BlockPos> ports = ports(level, piece);
                helper.assertFalse(
                        ports.isEmpty(), "Every piece needs a walkable port: " + pieceLabel);
                final int lowest = ports.stream().mapToInt(BlockPos::getY).min().orElseThrow();
                final int highest = ports.stream().mapToInt(BlockPos::getY).max().orElseThrow();
                final boolean levelPorts =
                        highest - lowest <= 2
                                && !templateId(piece).getPath().contains("/hallway/trap/");
                final Set<BlockPos> inside =
                        reachable(level, List.of(ports.getFirst()), piece.boundingBox());
                for (final BlockPos port : ports) {
                    if (!levelPorts) {
                        break;
                    }
                    helper.assertTrue(
                            inside.contains(port),
                            "A room must be crossable from each entrance to each exit; %s cannot reach %s: %s"
                                    .formatted(
                                            ports.getFirst().toShortString(),
                                            port.toShortString(),
                                            pieceLabel));
                }
                checkPieceUsableBlocks(helper, level, piece, piece.boundingBox());
            }
            level.getEntitiesOfClass(Mob.class, AABB.of(layout.boundingBox()))
                    .forEach(Mob::discard);
        }
        helper.succeed();
    }

    public static void phantomRoostJoinsEndCityFloorsFromTierFour(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
                final List<Identifier> roosts =
                        roomTemplates(level, theme, tier).stream()
                                .filter(template -> template.getPath().startsWith(PHANTOM_ROOST))
                                .toList();
                final List<Identifier> expected =
                        theme == EnumDungeonTheme.END_CITY && tier.tier >= 4
                                ? List.of(phantomRoost(tier))
                                : List.of();
                helper.assertTrue(
                        roosts.equals(expected),
                        "The room pool of %s tier %d must offer %s, found %s"
                                .formatted(theme.getSerializedName(), tier.tier, expected, roosts));
            }
        }
        helper.assertTrue(
                EnumDungeonPieceKind.of(phantomRoost(EnumDungeonTier.TIER_4)).isRoom(),
                "The phantom roost must count as a room");
        boolean grown = false;
        for (int attempt = 0; attempt < ROOST_FLOOR_ATTEMPTS && !grown; attempt++) {
            final StagedDungeonLayout layout =
                    compileFloor(level, EnumDungeonTheme.END_CITY, EnumDungeonTier.TIER_4);
            grown =
                    layout.pieces().stream()
                            .anyMatch(
                                    piece -> templateId(piece).getPath().startsWith(PHANTOM_ROOST));
        }
        helper.assertTrue(
                grown,
                "None of %d end_city tier 4 floors grew a phantom roost"
                        .formatted(ROOST_FLOOR_ATTEMPTS));
        helper.succeed();
    }

    public static void phantomRoostIsReachableAndSpawnsPhantoms(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<BoundingBox> boxes = new ArrayList<>();
        for (final EnumDungeonTier tier : List.of(EnumDungeonTier.TIER_4, EnumDungeonTier.TIER_5)) {
            final String label = "phantom roost at tier %d".formatted(tier.tier);
            final StructurePoolElement roost =
                    element(
                            level,
                            EnumDungeonTheme.END_CITY,
                            tier,
                            "/hallway/room",
                            phantomRoost(tier).getPath());
            final BlockPos origin = nextOrigin();
            final BoundingBox box = fillAndPlace(level, roost, origin);
            boxes.add(box);

            final BlockPos floor = floorCentre(box);
            int headroom = 0;
            while (headroom < box.getYSpan()
                    && level.getBlockState(floor.above(headroom)).isAir()) {
                headroom++;
            }
            helper.assertTrue(
                    headroom >= PHANTOM_HEADROOM,
                    "The %s must keep %d blocks open above its floor, found %d"
                            .formatted(label, PHANTOM_HEADROOM, headroom));

            final StagedDungeonPieceSpec piece =
                    new StagedDungeonPieceSpec(roost, origin, Rotation.NONE, box, 0);
            final List<BlockPos> ports = ports(level, piece);
            helper.assertFalse(ports.isEmpty(), "The %s needs a walkable door".formatted(label));
            final Set<BlockPos> walkable = reachable(level, ports, box);
            final List<SpawnerBlockEntity> spawners = spawnersIn(level, box);
            helper.assertFalse(spawners.isEmpty(), "The %s must hold spawners".formatted(label));
            int budget = 0;
            for (final SpawnerBlockEntity spawner : spawners) {
                final CompoundTag saved = spawner.saveWithoutMetadata(level.registryAccess());
                final CompoundTag entity =
                        saved.getCompoundOrEmpty("SpawnData").getCompoundOrEmpty("entity");
                final BlockPos at = spawner.getBlockPos();
                helper.assertTrue(
                        entity.getString("id").orElse("").equals("minecraft:phantom"),
                        "The %s spawner at %s must spawn phantoms, not %s"
                                .formatted(label, at.toShortString(), entity));
                helper.assertTrue(
                        entity.getIntOr(FusedDungeonProcessor.SPAWNER_TIER_TAG, 0) == tier.tier,
                        "The %s spawner at %s must carry its tier"
                                .formatted(label, at.toShortString()));
                helper.assertTrue(
                        saved.getIntOr("SpawnCount", 0) >= 2,
                        "The %s spawner at %s must spawn phantoms in groups"
                                .formatted(label, at.toShortString()));
                helper.assertTrue(
                        walkable.stream().anyMatch(pos -> pos.distSqr(at) <= 9),
                        "A player must be able to walk up to the %s spawner at %s"
                                .formatted(label, at.toShortString()));
                budget += saved.getIntOr("MaxNearbyEntities", -1);
            }
            final int cap = EnumDungeonTier.countValue(tier.tier, t -> t.spawnerRoomMobCap);
            helper.assertTrue(
                    budget <= cap,
                    "The %s spawners may not fill past the room cap of %d, they allow %d"
                            .formatted(label, cap, budget));
        }

        final BoundingBox box = boxes.getFirst();
        final ServerPlayer player = startSpawners(helper, level, floorCentre(box), box);
        helper.succeedWhen(
                () -> {
                    helper.assertFalse(
                            level.getEntitiesOfClass(Phantom.class, AABB.of(box)).isEmpty(),
                            "The tier 4 phantom roost must spawn phantoms");
                    for (final BoundingBox placed : boxes) {
                        level.getEntitiesOfClass(Mob.class, AABB.of(placed).inflate(PLAYER_RADIUS))
                                .forEach(Mob::discard);
                    }
                    player.discard();
                    helper.succeed();
                });
    }

    private record LiveRoom(@NotNull EnumDungeonTheme theme, @NotNull EnumDungeonTier tier) {}

    // Frozen rooms hold spiders ridden by strays from tier 4.
    private static final @NotNull List<LiveRoom> LIVE_ROOMS =
            List.of(
                    new LiveRoom(EnumDungeonTheme.COBBLESTONE, EnumDungeonTier.TIER_1),
                    new LiveRoom(EnumDungeonTheme.COBBLESTONE, EnumDungeonTier.TIER_2),
                    new LiveRoom(EnumDungeonTheme.COBBLESTONE, EnumDungeonTier.TIER_3),
                    new LiveRoom(EnumDungeonTheme.COBBLESTONE, EnumDungeonTier.TIER_4),
                    new LiveRoom(EnumDungeonTheme.COBBLESTONE, EnumDungeonTier.TIER_5),
                    new LiveRoom(EnumDungeonTheme.FROZEN, EnumDungeonTier.TIER_4),
                    new LiveRoom(EnumDungeonTheme.FROZEN, EnumDungeonTier.TIER_5));

    public static void spawnerRoomsStayWithinTheirCap(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<Room> rooms = new ArrayList<>();
        for (final LiveRoom live : LIVE_ROOMS) {
            final EnumDungeonTheme theme = live.theme();
            final EnumDungeonTier tier = live.tier();
            final StructurePoolElement room =
                    element(level, theme, tier, "/hallway/end", "dungeon/hallway/end/large");
            final BoundingBox box = fillAndPlace(level, room, nextOrigin());
            final List<SpawnerBlockEntity> spawners = spawnersIn(level, box);
            final String label =
                    "%s large end room at tier %d".formatted(theme.getSerializedName(), tier.tier);
            helper.assertTrue(
                    spawners.size() == 8, "The large end room must hold 8 mob spawners: " + label);
            int budget = 0;
            for (final SpawnerBlockEntity spawner : spawners) {
                final int max = maxNearbyEntities(level, spawner);
                helper.assertTrue(max >= 1, "Every spawner must be able to spawn: " + label);
                budget += max;
            }
            final int cap = EnumDungeonTier.countValue(tier.tier, t -> t.spawnerRoomMobCap);
            helper.assertTrue(
                    budget <= cap,
                    "A room's spawners may not be configured past its cap of %d; %s allows %d"
                            .formatted(cap, label, budget));
            final BlockPos playerAt = box.getCenter().offset(0, 1, 0);
            rooms.add(
                    new Room(
                            label,
                            box,
                            EnumDungeonTier.countValue(tier.tier, t -> t.spawnerAreaMobCap),
                            sharedReach(spawners, playerAt),
                            startSpawners(helper, level, box.getCenter(), box)));
        }
        helper.startSequence()
                .thenExecuteFor(
                        SPAWN_TICKS,
                        () -> {
                            for (final Room room : rooms) {
                                room.peak =
                                        Math.max(
                                                room.peak,
                                                monstersWithin(level, room.playerAt(), room.reach));
                            }
                        })
                .thenExecute(
                        () -> {
                            final StringBuilder peaks = new StringBuilder();
                            for (final Room room : rooms) {
                                peaks.append(
                                        "%s: %d/%d, ".formatted(room.label, room.peak, room.cap));
                            }
                            ProceduralDungeon.LOGGER.info(
                                    "Spawner room peaks (mobs/area cap): {}", peaks.toString());
                            for (final Room room : rooms) {
                                helper.assertTrue(
                                        room.peak > 0 && room.peak <= room.cap,
                                        "%s must hold 1 to %d monsters at its fullest, held %d"
                                                .formatted(room.label, room.cap, room.peak));
                            }
                            for (final Room room : rooms) {
                                level.getEntitiesOfClass(
                                                Mob.class, AABB.of(room.box).inflate(PLAYER_RADIUS))
                                        .forEach(Mob::discard);
                                room.player.discard();
                            }
                        })
                .thenSucceed();
    }

    public static void litSpawnerRoomSpawnsFromEverySpawnerAndStaysWithinItsCap(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final EnumDungeonTier tier = EnumDungeonTier.TIER_5;
        final StructurePoolElement room =
                element(
                        level,
                        EnumDungeonTheme.COBBLESTONE,
                        tier,
                        "/hallway/end",
                        "dungeon/hallway/end/small");
        final BlockPos origin = nextOrigin();
        final BoundingBox rock =
                room.getBoundingBox(level.getStructureTemplateManager(), origin, Rotation.NONE)
                        .inflatedBy(PLAYER_RADIUS);
        DungeonGameTestUtil.generateChunks(level, rock, 1);
        DungeonGameTestUtil.fill(level, rock, Blocks.STONE.defaultBlockState());
        final BoundingBox box = fillAndPlace(level, room, origin);
        final List<SpawnerBlockEntity> spawners = spawnersIn(level, box);
        helper.assertTrue(
                spawners.size() == 2,
                "The small end room must hold 2 mob spawners, found " + spawners.size());
        final int roomCap = EnumDungeonTier.countValue(tier.tier, t -> t.spawnerRoomMobCap);
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        level.getGameRules().set(GameRules.SPAWNER_BLOCKS_WORK, true, level.getServer());
        DungeonGameTestUtil.forceChunks(level, box, true);
        final BlockPos centre = box.getCenter();
        final int darkestSpawnLight = level.dimensionType().monsterSpawnBlockLightLimit();
        final ServerPlayer player = GameTestPlayers.mockSurvivalPlayerInLevel(helper);
        player.getAbilities().invulnerable = true;
        helper.startSequence()
                .thenWaitUntil(
                        () ->
                                helper.assertTrue(
                                        level.getBrightness(LightLayer.BLOCK, centre)
                                                > darkestSpawnLight,
                                        "The room's lanterns do not light it yet"))
                .thenExecute(
                        () -> {
                            try {
                                player.teleportTo(
                                        centre.getX() + 0.5, centre.getY(), centre.getZ() + 0.5);
                                discardMobs(level, box);
                                for (final SpawnerBlockEntity spawner : spawners) {
                                    tickSpawner(level, spawner);
                                    final List<Mob> spawned = mobsNear(level, box);
                                    helper.assertTrue(
                                            spawned.stream()
                                                    .anyMatch(
                                                            mob ->
                                                                    box.isInside(
                                                                                    mob
                                                                                            .blockPosition())
                                                                            && level.getBrightness(
                                                                                            LightLayer
                                                                                                    .BLOCK,
                                                                                            mob
                                                                                                    .blockPosition())
                                                                                    > darkestSpawnLight),
                                            "The spawner at %s put no mob into the lit room, found %d"
                                                    .formatted(
                                                            spawner.getBlockPos(), spawned.size()));
                                    discardMobs(level, box);
                                }
                                for (final SpawnerBlockEntity spawner : spawners) {
                                    tickSpawner(level, spawner);
                                }
                                final int count = monstersWithin(level, centre, PLAYER_RADIUS);
                                helper.assertTrue(
                                        count <= roomCap,
                                        "A lit spawner room must stay within its cap of %d, held %d"
                                                .formatted(roomCap, count));
                            } finally {
                                discardMobs(level, box);
                                player.discard();
                                DungeonGameTestUtil.forceChunks(level, box, false);
                            }
                        })
                .thenSucceed();
    }

    private static void tickSpawner(
            final @NotNull ServerLevel level, final @NotNull SpawnerBlockEntity spawner) {
        for (int tick = 0; tick < SPAWN_TICKS; tick++) {
            spawner.getSpawner().serverTick(level, spawner.getBlockPos());
        }
    }

    private static @NotNull List<Mob> mobsNear(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        return level.getEntitiesOfClass(Mob.class, AABB.of(box).inflate(PLAYER_RADIUS));
    }

    private static void discardMobs(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        mobsNear(level, box).forEach(Mob::discard);
    }

    public static void everySpawnerTagAllowsAnyLight(final @NotNull GameTestHelper helper) {
        final RandomSource random = RandomSource.create(20261223L);
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            for (int tier = 1; tier <= 10; tier++) {
                for (final int roomSpawners : new int[] {1, 8}) {
                    final CompoundTag tag =
                            DungeonSpawners.spawnerTag(theme, tier, roomSpawners, random);
                    final String where =
                            "%s tier %d with %d spawners"
                                    .formatted(theme.getSerializedName(), tier, roomSpawners);
                    requireAnyLightRule(
                            helper, tag.getCompoundOrEmpty("SpawnData"), where + " SpawnData");
                    final ListTag potentials = tag.getListOrEmpty("SpawnPotentials");
                    helper.assertFalse(
                            potentials.isEmpty(), where + " must carry spawn potentials");
                    for (int index = 0; index < potentials.size(); index++) {
                        requireAnyLightRule(
                                helper,
                                potentials.getCompoundOrEmpty(index).getCompoundOrEmpty("data"),
                                where + " potential " + index);
                    }
                }
                final Identifier entity =
                        Identifier.parse(theme.profile.spawnerMobs().getFirst().entity());
                requireAnyLightRule(
                        helper,
                        DungeonSpawners.spawnerTag(entity, tier, 1).getCompoundOrEmpty("SpawnData"),
                        entity + " tier " + tier + " theme-less SpawnData");
                requireAnyLightRule(
                        helper,
                        DungeonSpawners.spawnerTag(entity, tier, 1, theme)
                                .getCompoundOrEmpty("SpawnData"),
                        entity + " tier " + tier + " themed SpawnData");
            }
        }
        helper.succeed();
    }

    private static void requireAnyLightRule(
            final @NotNull GameTestHelper helper,
            final @NotNull CompoundTag spawnData,
            final @NotNull String where) {
        helper.assertTrue(
                spawnData
                        .getCompound("custom_spawn_rules")
                        .filter(CompoundTag::isEmpty)
                        .isPresent(),
                where + " must allow any light with empty custom_spawn_rules: " + spawnData);
    }

    public static void spawnersNearTheBossStayWithinTheAreaCap(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final EnumDungeonTier tier = EnumDungeonTier.TIER_5;
        final int cap = EnumDungeonTier.countValue(tier.tier, t -> t.spawnerAreaMobCap);
        final BlockPos origin = nextOrigin();
        final StructurePoolElement endRoom =
                element(
                        level,
                        EnumDungeonTheme.COBBLESTONE,
                        tier,
                        "/hallway/end",
                        "dungeon/hallway/end/large");
        final BoundingBox roomBox = fillAndPlace(level, endRoom, origin);
        final StructurePoolElement trap =
                element(
                        level,
                        EnumDungeonTheme.COBBLESTONE,
                        tier,
                        "/hallway/trap",
                        "dungeon/hallway/trap/spawners");
        final StructurePoolElement bossRoom =
                element(
                        level,
                        EnumDungeonTheme.COBBLESTONE,
                        tier,
                        "/critical/boss_room",
                        "dungeon/critical/boss_room");
        final BoundingBox north =
                fillAndPlace(
                        level,
                        trap,
                        new BlockPos(origin.getX(), origin.getY(), roomBox.minZ() - 3));
        final BoundingBox south =
                fillAndPlace(
                        level,
                        trap,
                        new BlockPos(origin.getX(), origin.getY(), roomBox.maxZ() + 1));
        final BoundingBox boss =
                fillAndPlace(
                        level,
                        bossRoom,
                        new BlockPos(roomBox.maxX() + 2, origin.getY(), origin.getZ()));
        final BoundingBox area =
                BoundingBox.fromCorners(
                        new BlockPos(roomBox.minX(), roomBox.minY(), north.minZ()),
                        new BlockPos(boss.maxX(), roomBox.maxY(), south.maxZ()));
        final String label = "the boss stack at tier %d".formatted(tier.tier);
        helper.assertTrue(
                spawnersIn(level, area).size() == 12,
                "The stack must hold the room's 8 spawners and both trap pieces' 2 each, found %d: %s"
                        .formatted(spawnersIn(level, area).size(), label));

        final BlockPos playerAt = roomBox.getCenter().offset(0, 1, 0);
        final ServerPlayer player = startSpawners(helper, level, playerAt, area);
        final int reach = sharedReach(spawnersIn(level, area), playerAt);
        final int[] peak = {0};
        helper.startSequence()
                .thenExecuteFor(
                        SPAWN_TICKS,
                        () -> peak[0] = Math.max(peak[0], monstersWithin(level, playerAt, reach)))
                .thenExecute(
                        () -> {
                            helper.assertTrue(
                                    peak[0] > 0 && peak[0] <= cap,
                                    "%s must hold 1 to %d monsters at its fullest, held %d"
                                            .formatted(label, cap, peak[0]));
                            ProceduralDungeon.LOGGER.info(
                                    "Boss stack peak within {} blocks of {}: {} monsters (area cap {})",
                                    reach,
                                    playerAt.toShortString(),
                                    peak[0],
                                    cap);
                            level.getEntitiesOfClass(
                                            Mob.class, AABB.of(area).inflate(PLAYER_RADIUS))
                                    .forEach(Mob::discard);
                            player.discard();
                        })
                .thenSucceed();
    }

    public static void themedFloorsKeepTheirThemesPalette(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            final Set<Identifier> allowed = themedBlocks(theme);
            final StagedDungeonLayout layout =
                    placeWholeFloor(level, theme, EnumDungeonTier.TIER_3, themeGround(theme));
            final Map<Identifier, Integer> foreign =
                    new TreeMap<>(Comparator.comparing(Identifier::toString));
            for (final StagedDungeonPieceSpec piece : layout.pieces()) {
                final BoundingBox box = piece.boundingBox();
                for (final BlockPos pos :
                        BlockPos.betweenClosed(
                                box.minX(),
                                box.minY(),
                                box.minZ(),
                                box.maxX(),
                                box.maxY(),
                                box.maxZ())) {
                    final BlockState state = level.getBlockState(pos);
                    final Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                    if (!state.isAir() && !allowed.contains(id)) {
                        foreign.merge(id, 1, Integer::sum);
                    }
                }
            }
            final Map<Identifier, Integer> leaks =
                    new TreeMap<>(Comparator.comparing(Identifier::toString));
            for (final Map.Entry<Identifier, Integer> entry : foreign.entrySet()) {
                final String path = entry.getKey().getPath();
                final boolean deepslate =
                        path.contains("deepslate") && !path.contains("reinforced");
                final boolean defaultPalette =
                        path.equals("cobblestone") || path.startsWith("cobblestone_");
                if (deepslate || defaultPalette) {
                    leaks.put(entry.getKey(), entry.getValue());
                }
            }
            helper.assertTrue(
                    leaks.isEmpty(),
                    "%s floors may not keep another palette's rock: %s (all foreign blocks: %s)"
                            .formatted(theme.getSerializedName(), leaks, foreign));
            if (!foreign.isEmpty()) {
                ProceduralDungeon.LOGGER.info(
                        "{} floors: further palette blocks outside the theme: {}",
                        theme.getSerializedName(),
                        foreign);
            }
            level.getEntitiesOfClass(Mob.class, AABB.of(layout.boundingBox()))
                    .forEach(Mob::discard);
        }
        helper.succeed();
    }

    public static void cobwebsHangInEveryDimension(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Map<ResourceKey<Level>, int[]> counts = new LinkedHashMap<>();
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            final StagedDungeonLayout layout =
                    placeWholeFloor(level, theme, EnumDungeonTier.TIER_2, themeGround(theme));
            final int[] count = counts.computeIfAbsent(theme.dimension, key -> new int[2]);
            for (final StagedDungeonPieceSpec piece : layout.pieces()) {
                final BoundingBox box = piece.boundingBox();
                for (final BlockPos pos :
                        BlockPos.betweenClosed(
                                box.minX(),
                                box.minY(),
                                box.minZ(),
                                box.maxX(),
                                box.maxY(),
                                box.maxZ())) {
                    final BlockState state = level.getBlockState(pos);
                    if (state.is(Blocks.COBWEB)) {
                        count[0]++;
                    } else if (state.isAir()) {
                        count[1]++;
                    }
                }
            }
            level.getEntitiesOfClass(Mob.class, AABB.of(layout.boundingBox()))
                    .forEach(Mob::discard);
        }
        int cobwebs = 0;
        int open = 0;
        for (final Map.Entry<ResourceKey<Level>, int[]> entry : counts.entrySet()) {
            final int[] count = entry.getValue();
            ProceduralDungeon.LOGGER.info(
                    "{} floors: {} cobwebs in {} open cells",
                    entry.getKey().identifier(),
                    count[0],
                    count[0] + count[1]);
            helper.assertTrue(
                    count[0] > 0,
                    "%s dungeons must hang cobwebs: none in %d open cells"
                            .formatted(entry.getKey().identifier(), count[1]));
            cobwebs += count[0];
            open += count[0] + count[1];
        }
        helper.assertTrue(
                cobwebs * 100 < open,
                "Cobwebs must stay rare: %d in %d open cells".formatted(cobwebs, open));
        helper.succeed();
    }

    static @NotNull Set<Identifier> themedBlocks(final @NotNull EnumDungeonTheme theme) {
        final Set<Identifier> allowed = new HashSet<>(SHARED_BLOCK_IDS);
        for (final EnumDungeonTheme.ProcessorRuleSpec rule : theme.processorRules) {
            allowed.add(Identifier.parse(rule.output()));
        }
        final EnumDungeonTheme.ShapeReplacementSpec shapes = theme.shapeReplacements;
        allowed.add(Identifier.parse(shapes.fallback()));
        for (final String shape : new String[] {shapes.stairs(), shapes.slab(), shapes.wall()}) {
            if (shape != null) {
                allowed.add(Identifier.parse(shape));
            }
        }
        for (final EnumDungeonTheme.ProcessorRuleSpec rule : theme.mineralRules()) {
            allowed.add(Identifier.parse(rule.output()));
        }
        for (final EnumDungeonTheme.ProcessorRuleSpec rule : theme.frameRules()) {
            allowed.add(Identifier.parse(rule.output()));
        }
        for (final EnumDungeonTheme.ProcessorRuleSpec rule : theme.weatheringRules()) {
            allowed.add(Identifier.parse(rule.output()));
        }
        allowed.add(Identifier.withDefaultNamespace("cobweb"));
        return allowed;
    }

    private static @NotNull Set<Identifier> ids(final @NotNull String... paths) {
        final Set<Identifier> ids = new HashSet<>();
        for (final String path : paths) {
            ids.add(Identifier.withDefaultNamespace(path));
        }
        return Set.copyOf(ids);
    }

    private static @NotNull Block themeGround(final @NotNull EnumDungeonTheme theme) {
        final Block block =
                BuiltInRegistries.BLOCK.getValue(
                        Identifier.parse(theme.shapeReplacements.fallback()));
        if (block == null) {
            throw new AssertionError("Unknown theme ground: " + theme.shapeReplacements.fallback());
        }
        return block;
    }

    private static final class Room {
        private final @NotNull String label;
        private final @NotNull BoundingBox box;
        private final int cap;
        private final int reach;
        private final @NotNull ServerPlayer player;
        private int peak;

        private Room(
                final @NotNull String label,
                final @NotNull BoundingBox box,
                final int cap,
                final int reach,
                final @NotNull ServerPlayer player) {
            this.label = label;
            this.box = box;
            this.cap = cap;
            this.reach = reach;
            this.player = player;
        }

        private @NotNull BlockPos playerAt() {
            return this.box.getCenter().offset(0, 1, 0);
        }
    }

    // The area cap is counted around each spawner, so it bounds only the space they all see.
    private static int sharedReach(
            final @NotNull List<SpawnerBlockEntity> spawners, final @NotNull BlockPos centre) {
        int farthest = 0;
        for (final SpawnerBlockEntity spawner : spawners) {
            farthest = Math.max(farthest, spawner.getBlockPos().distChessboard(centre));
        }
        return DungeonSpawnerCaps.AREA_RADIUS - farthest;
    }

    private static @NotNull ServerPlayer startSpawners(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos playerAt,
            final @NotNull BoundingBox box) {
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        level.getGameRules().set(GameRules.SPAWNER_BLOCKS_WORK, true, level.getServer());
        DungeonGameTestUtil.forceChunks(level, box, true);
        DungeonGameTestUtil.generateChunks(level, box, 1);
        final ServerPlayer player = GameTestPlayers.mockServerPlayerInLevel(helper);
        player.setGameMode(GameType.CREATIVE);
        player.teleportTo(playerAt.getX() + 0.5, playerAt.getY(), playerAt.getZ() + 0.5);
        return player;
    }

    private static @NotNull StagedDungeonLayout placeWholeFloor(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier) {
        return placeWholeFloor(level, theme, tier, Blocks.STONE);
    }

    private static @NotNull StagedDungeonLayout placeWholeFloor(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier,
            final @NotNull Block ground) {
        final StagedDungeonLayout layout = compileFloor(level, theme, tier);
        for (final StagedDungeonPieceSpec piece : layout.pieces()) {
            DungeonGameTestUtil.fill(level, piece.boundingBox(), ground.defaultBlockState());
        }
        DungeonGameTestUtil.generateChunks(level, layout.boundingBox(), 1);
        StagedDungeonGenerationManager.placeSynchronously(
                level, layout.pieces(), LiquidSettings.IGNORE_WATERLOGGING);
        return layout;
    }

    private static @NotNull StagedDungeonLayout compileFloor(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier) {
        while (true) {
            final int cell = FLOOR_CELLS.getAndIncrement();
            if (cell >= FLOOR_ROW * FLOOR_ROW) {
                throw new AssertionError("The floor region is full");
            }
            final BlockPos origin =
                    FLOOR_REGION.offset(
                            (cell % FLOOR_ROW) * FLOOR_STRIDE,
                            0,
                            (cell / FLOOR_ROW) * FLOOR_STRIDE);
            final StagedDungeonLayout layout =
                    GenerateDungeonCommand.compileLayout(level, theme, tier, tier.size, origin)
                            .orElseThrow(
                                    () ->
                                            new AssertionError(
                                                    "Layout must compile: %s tier %d"
                                                            .formatted(
                                                                    theme.getSerializedName(),
                                                                    tier.tier)));
            final BoundingBox reserved = layout.boundingBox().inflatedBy(FLOOR_GAP);
            synchronized (FLOORS) {
                if (FLOORS.stream().noneMatch(reserved::intersects)) {
                    FLOORS.add(reserved);
                    return layout;
                }
            }
        }
    }

    private static @NotNull BlockPos nextOrigin() {
        return DungeonGameTestUtil.gridOrigin(REGIONS, -49152, 60, -49152, 4096);
    }

    private static @NotNull BoundingBox fillAndPlace(
            final @NotNull ServerLevel level,
            final @NotNull StructurePoolElement element,
            final @NotNull BlockPos origin) {
        final BoundingBox box =
                element.getBoundingBox(level.getStructureTemplateManager(), origin, Rotation.NONE);
        DungeonGameTestUtil.fill(level, box, Blocks.STONE.defaultBlockState());
        DungeonGameTestUtil.generateChunks(level, box, 1);
        StagedDungeonGenerationManager.placeSynchronously(
                level,
                List.of(new StagedDungeonPieceSpec(element, origin, Rotation.NONE, box, 0)),
                LiquidSettings.IGNORE_WATERLOGGING);
        return box;
    }

    private static int checkPieceUsableBlocks(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull StagedDungeonPieceSpec piece,
            final @NotNull BoundingBox box) {
        final Set<BlockPos> reachable = reachable(level, ports(level, piece), box);
        int checked = 0;
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            final BlockState state = level.getBlockState(pos);
            if (!interactive(state)) {
                continue;
            }
            checked++;
            final String label =
                    "%s at %s in %s"
                            .formatted(state.getBlock(), pos.toShortString(), templateName(piece));
            if (state.getBlock() instanceof ChiseledBookShelfBlock
                    && !DungeonPuzzleRooms.isPuzzle(templateId(piece))) {
                continue;
            }
            if (DungeonPuzzleRooms.isPuzzle(templateId(piece)) && sealed(level, pos)) {
                continue;
            }
            if (state.getBlock() instanceof DoorBlock) {
                if (state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
                    continue;
                }
                final Direction facing = state.getValue(DoorBlock.FACING);
                boolean insideReachable = false;
                for (final Direction side : List.of(facing, facing.getOpposite())) {
                    final BlockPos open = pos.relative(side);
                    helper.assertTrue(
                            !box.isInside(open) || enterable(level, open),
                            "Both sides of a door must stay open; %s is blocked at %s"
                                    .formatted(label, open.toShortString()));
                    insideReachable |= reachable.contains(open) && standable(level, open);
                }
                helper.assertTrue(
                        insideReachable,
                        "A door must be reachable from inside its piece: " + label);
                continue;
            }
            helper.assertTrue(
                    usableFrom(level, pos, reachable),
                    "Every interactive block must be reachable and in sight from a cell a player can stand in, without"
                            + " breaking a block; %s cannot be used: %s"
                                    .formatted(label, faces(level, pos)));
        }
        return checked;
    }

    private static boolean usableFrom(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos block,
            final @NotNull Set<BlockPos> standables) {
        final Vec3 target = Vec3.atCenterOf(block);
        for (final BlockPos cell : standables) {
            final Vec3 eye = new Vec3(cell.getX() + 0.5, cell.getY() + 1.62, cell.getZ() + 0.5);
            if (eye.distanceTo(target) > 4.5) {
                continue;
            }
            if (sightLineClear(level, eye, target)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sightLineClear(
            final @NotNull ServerLevel level, final @NotNull Vec3 from, final @NotNull Vec3 to) {
        final Vec3 direction = to.subtract(from);
        final double length = direction.length();
        if (length < 1.0e-4) {
            return true;
        }
        final Vec3 step = direction.scale(0.2 / length);
        Vec3 point = from;
        final BlockPos target = BlockPos.containing(to);
        for (double travelled = 0.0; travelled < length - 0.2; travelled += 0.2) {
            point = point.add(step);
            final BlockPos cell = BlockPos.containing(point);
            if (cell.equals(target)) {
                return true;
            }
            if (!enterable(level, cell)) {
                return false;
            }
        }
        return true;
    }

    private static @NotNull List<String> faces(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final List<String> faces = new ArrayList<>();
        for (final Direction side : Direction.values()) {
            faces.add("%s=%s".formatted(side, level.getBlockState(pos.relative(side)).getBlock()));
        }
        return faces;
    }

    private static boolean standable(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        return floorFor(level, pos.below())
                && enterable(level, pos)
                && enterable(level, pos.above());
    }

    private static boolean floorFor(final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && collisionTop(level, pos) > 0.6;
    }

    private static boolean enterable(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final BlockState state = level.getBlockState(pos);
        if (!state.getFluidState().isEmpty()) {
            return false;
        }
        return state.getBlock() instanceof DoorBlock || collisionTop(level, pos) <= 0.6;
    }

    private static double collisionTop(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        return shape.isEmpty() ? 0.0 : shape.max(Direction.Axis.Y);
    }

    private static @NotNull List<BlockPos> ports(
            final @NotNull ServerLevel level, final @NotNull StagedDungeonPieceSpec piece) {
        final BoundingBox box = piece.boundingBox();
        final List<BlockPos> ports = new ArrayList<>();
        for (final StructureTemplate.JigsawBlockInfo jigsaw :
                piece.element()
                        .getShuffledJigsawBlocks(
                                level.getStructureTemplateManager(),
                                piece.position(),
                                piece.rotation(),
                                RandomSource.create(0L))) {
            final BlockPos above = jigsaw.pos().above();
            for (final BlockPos candidate :
                    List.of(above, above.north(), above.south(), above.east(), above.west())) {
                if (box.isInside(candidate)
                        && standable(level, candidate)
                        && !ports.contains(candidate)) {
                    ports.add(candidate);
                }
            }
        }
        if (!ports.isEmpty()) {
            return ports;
        }
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (standable(level, pos)) {
                ports.add(pos.immutable());
            }
        }
        return ports;
    }

    private static @NotNull Set<BlockPos> reachable(
            final @NotNull ServerLevel level,
            final @NotNull Collection<BlockPos> starts,
            final @NotNull BoundingBox limit) {
        final Set<BlockPos> seen = new HashSet<>();
        final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (final BlockPos start : starts) {
            if (limit.isInside(start) && standable(level, start) && seen.add(start)) {
                queue.add(start);
            }
        }
        while (!queue.isEmpty()) {
            final BlockPos pos = queue.poll();
            for (final Direction direction : Direction.Plane.HORIZONTAL) {
                for (int gap = 0; gap <= 1; gap++) {
                    final BlockPos next = pos.relative(direction, gap + 1);
                    for (int dy = -1; dy <= 1; dy++) {
                        final BlockPos candidate = next.offset(0, dy, 0);
                        if (!limit.isInside(candidate)
                                || seen.contains(candidate)
                                || !standable(level, candidate)) {
                            continue;
                        }
                        if (gap == 1 && !jumpable(level, pos, direction)) {
                            continue;
                        }
                        seen.add(candidate);
                        queue.add(candidate);
                    }
                }
            }
        }
        return seen;
    }

    private static boolean jumpable(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos from,
            final @NotNull Direction direction) {
        final BlockPos gap = from.relative(direction);
        return enterable(level, gap) && enterable(level, gap.above());
    }

    private static @NotNull List<SpawnerBlockEntity> spawnersIn(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        final List<SpawnerBlockEntity> spawners = new ArrayList<>();
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockEntity(pos) instanceof SpawnerBlockEntity spawner) {
                spawners.add(spawner);
            }
        }
        return spawners;
    }

    private static int maxNearbyEntities(
            final @NotNull ServerLevel level, final @NotNull SpawnerBlockEntity spawner) {
        return spawner.saveWithoutMetadata(level.registryAccess())
                .getIntOr("MaxNearbyEntities", -1);
    }

    private static int monstersWithin(
            final @NotNull ServerLevel level, final @NotNull BlockPos centre, final int radius) {
        final AABB box =
                new AABB(
                        centre.getX() - radius,
                        centre.getY() - radius,
                        centre.getZ() - radius,
                        centre.getX() + radius + 1,
                        centre.getY() + radius + 1,
                        centre.getZ() + radius + 1);
        return level.getEntities(
                        EntityTypeTest.forClass(Mob.class),
                        box,
                        mob ->
                                mob.getType().getCategory() == MobCategory.MONSTER
                                        && !mob.isPersistenceRequired())
                .size();
    }

    private static @NotNull StructurePoolElement element(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier,
            final @NotNull String poolPath,
            final @NotNull String template) {
        final ResourceKey<StructureTemplatePool> pool =
                RegistryKeyUtils.create(
                        Registries.TEMPLATE_POOL,
                        RegistryKeyUtils.getKeyString(theme, tier) + poolPath);
        final Optional<StructurePoolElement> found =
                level
                        .registryAccess()
                        .lookupOrThrow(Registries.TEMPLATE_POOL)
                        .getOrThrow(pool)
                        .value()
                        .getShuffledTemplates(RandomSource.create(0L))
                        .stream()
                        .filter(
                                candidate ->
                                        candidate instanceof VariantSinglePoolElement variant
                                                && variant.templateLocation()
                                                        .equals(
                                                                Identifier.fromNamespaceAndPath(
                                                                        ProceduralDungeon.MOD_ID,
                                                                        template)))
                        .findFirst();
        return found.orElseThrow(
                () ->
                        new AssertionError(
                                "The pool %s must offer %s".formatted(poolPath, template)));
    }

    private static @NotNull List<Identifier> roomTemplates(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier) {
        final ResourceKey<StructureTemplatePool> pool =
                RegistryKeyUtils.create(
                        Registries.TEMPLATE_POOL,
                        RegistryKeyUtils.getKeyString(theme, tier) + "/hallway/room");
        return level
                .registryAccess()
                .lookupOrThrow(Registries.TEMPLATE_POOL)
                .getOrThrow(pool)
                .value()
                .getShuffledTemplates(RandomSource.create(0L))
                .stream()
                .filter(VariantSinglePoolElement.class::isInstance)
                .map(element -> ((VariantSinglePoolElement) element).templateLocation())
                .distinct()
                .toList();
    }

    private static @NotNull Identifier phantomRoost(final @NotNull EnumDungeonTier tier) {
        return Identifier.fromNamespaceAndPath(
                ProceduralDungeon.MOD_ID, PHANTOM_ROOST + "tier_" + tier.tier);
    }

    private static @NotNull BlockPos floorCentre(final @NotNull BoundingBox box) {
        final BlockPos centre = box.getCenter();
        return new BlockPos(centre.getX(), box.minY() + 1, centre.getZ());
    }

    private static boolean sealed(final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        for (final Direction side : Direction.values()) {
            final BlockPos neighbour = pos.relative(side);
            if (level.getBlockState(neighbour).is(Blocks.GLASS)
                    || level.getBlockState(neighbour).is(Blocks.REINFORCED_DEEPSLATE)) {
                return true;
            }
        }
        return false;
    }

    private static boolean interactive(final @NotNull BlockState state) {
        final Block block = state.getBlock();
        return block instanceof ChestBlock
                || block instanceof BarrelBlock
                || block instanceof AbstractFurnaceBlock
                || block instanceof BrewingStandBlock
                || block instanceof HopperBlock
                || block instanceof DispenserBlock
                || block instanceof ShulkerBoxBlock
                || block instanceof CrafterBlock
                || block instanceof ChiseledBookShelfBlock
                || block instanceof LecternBlock
                || block instanceof DecoratedPotBlock
                || block instanceof CraftingTableBlock
                || block instanceof SmithingTableBlock
                || block instanceof CartographyTableBlock
                || block instanceof LoomBlock
                || block instanceof StonecutterBlock
                || block instanceof GrindstoneBlock
                || block instanceof AnvilBlock
                || block instanceof EnchantingTableBlock
                || block instanceof DoorBlock
                || block instanceof LeverBlock
                || block instanceof ButtonBlock
                || block instanceof BasePressurePlateBlock
                || block instanceof RepeaterBlock
                || block instanceof ComparatorBlock
                || block instanceof TargetBlock
                || block instanceof NoteBlock
                || block instanceof JukeboxBlock
                || block instanceof PistonBaseBlock
                || block instanceof TripWireHookBlock;
    }

    private static @NotNull Identifier templateId(final @NotNull StagedDungeonPieceSpec piece) {
        return piece.element() instanceof VariantSinglePoolElement variant
                ? variant.templateLocation()
                : Identifier.withDefaultNamespace("unknown");
    }

    private static @NotNull String templateName(final @NotNull StagedDungeonPieceSpec piece) {
        return piece.element() instanceof VariantSinglePoolElement variant
                ? variant.templateLocation().toString()
                : piece.element().toString();
    }
}

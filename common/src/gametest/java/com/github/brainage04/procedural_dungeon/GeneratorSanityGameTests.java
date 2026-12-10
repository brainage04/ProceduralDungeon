package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.api.DungeonRequest;
import com.github.brainage04.procedural_dungeon.api.IDungeonPlan;
import com.github.brainage04.procedural_dungeon.api.impl.CompiledPlan;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonPlanner;
import com.github.brainage04.procedural_dungeon.command.GenerateDungeonCommand;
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

/**
 * Whole generated floors must stay playable: every interactive block keeps a reachable open face,
 * every piece can be walked from each of its entrances to its exits, and spawner rooms keep their
 * mob caps.
 *
 * <p>Pieces are placed into ground filled with stone, as a real dungeon is buried, so a template
 * air cell that a processor drops leaves solid terrain standing inside the room, as on a generated
 * floor. A void test world would hide that.
 */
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
                    "copper_block",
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
                    "waxed_copper_bulb",
                    "white_bed");

    /**
     * Hostile mobs a spawner piece may hold, by tier: mirrors {@code spawner.roomMobCap} in
     * tiers.json.
     */
    private static final int @NotNull [] ROOM_MOB_CAP = {10, 12, 14, 16, 18};

    /**
     * Hostile mobs allowed around any dungeon spawner, by tier: mirrors {@code spawner.areaMobCap}
     * in tiers.json.
     */
    private static final int @NotNull [] AREA_MOB_CAP = {12, 14, 16, 18, 20};

    /** Distance from the player inside which the mob count is measured. */
    private static final int PLAYER_RADIUS = 16;

    /** Ticks the spawner tests let their spawners run. */
    private static final int SPAWN_TICKS = 400;

    /** Each piece gets its own region, 1024 blocks apart: the test world is kept between runs. */
    private static final @NotNull AtomicInteger REGIONS = new AtomicInteger();

    /**
     * Whole floors share one region ({@link #compileFloor}): its first cell, 256 blocks in from the
     * region's corner, the cell size and the cells per row.
     */
    private static final @NotNull BlockPos FLOOR_REGION = nextOrigin().offset(256, 0, 256);

    private static final int FLOOR_STRIDE = 224;
    private static final int FLOOR_ROW = 16;

    /** Blocks kept clear around a floor's box, so no floor's pieces reach into another's. */
    private static final int FLOOR_GAP = 32;

    private static final @NotNull AtomicInteger FLOOR_CELLS = new AtomicInteger();
    private static final @NotNull List<BoundingBox> FLOORS = new ArrayList<>();

    /** The phantom roost's tier templates, {@code phantom_roost/tier_<n>}. */
    private static final @NotNull String PHANTOM_ROOST = "dungeon/hallway/room/phantom_roost/";

    /**
     * Open air the roost keeps above its floor: a phantom's swoop anchor is 20 to 39 blocks above
     * its target ({@code Phantom.java:284} in 26.3), so a lower room pins it to the ceiling.
     */
    private static final int PHANTOM_HEADROOM = 20;

    /** End city tier 4 floors compiled before one must have grown a phantom roost. */
    private static final int ROOST_FLOOR_ATTEMPTS = 24;

    /**
     * Blocks every dungeon shares whatever its theme: containers, workstations, doors and fixtures,
     * spawners, puzzle machinery, trap parts, the start room's furniture, and the mineral
     * decorations of the loot rooms.
     */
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

    /**
     * Every template a theme's trap pool offers is placed on some corridor: over every theme, tiers
     * 1, 3 and 5 and two seeds, each offered trap template turns up at least once. A trap whose box
     * does not fit inside its corridor's box is refused by the overlap check on every corridor, so
     * it never appears in any dungeon.
     */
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

    /**
     * Every chest, crafting table, furnace, door, lever, or puzzle part on a generated floor keeps
     * an open face that a player can stand in and reach without breaking a block.
     */
    public static void usableBlocksKeepAReachableOpenFace(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        int checked = 0;
        // The rot pass is the same for every theme and tier (rot_chance 0.98 and age_chance 0.4 in
        // all generated
        // processor lists), so a shared template is covered once; the smith rooms and entrances are
        // per-tier
        // templates and are covered by the floor of each tier.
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

    /**
     * Every piece can be walked from each of its entrances to each of its exits, and its interior
     * is reachable.
     */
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
                // Through the piece itself, not around it: a piece with an uncrossable middle must
                // fail here. A
                // staircase is the exception: it connects two floors by descending, and its steps
                // are covered by the
                // walkway clearance and by the whole-floor route below.
                final int lowest = ports.stream().mapToInt(BlockPos::getY).min().orElseThrow();
                final int highest = ports.stream().mapToInt(BlockPos::getY).max().orElseThrow();
                // A trap is laid over its parent hallway and does not supply the floor, so its
                // crossing is
                // checked inside the parent piece's box, which covers the trap's footprint.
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
                // The layout compiler guarantees a walkable route from the start room to the boss
                // (StagedDungeonLayoutCompiler), so only the piece's own crossing is checked here.
                checkPieceUsableBlocks(helper, level, piece, piece.boundingBox());
            }
            level.getEntitiesOfClass(Mob.class, AABB.of(layout.boundingBox()))
                    .forEach(Mob::discard);
        }
        helper.succeed();
    }

    /**
     * The phantom roost is offered by end_city's room pools from tier 4 on and by no other pool, it
     * counts as a room, and end_city tier 4 floors grow it.
     */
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

    /**
     * A placed phantom roost is tall and open, a player walks from its door to each of its
     * spawners, the spawners spawn phantoms in groups within the room cap, and they do spawn.
     */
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
            final int cap = ROOM_MOB_CAP[tier.tier - 1];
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

    /**
     * A room's spawners together may not be configured to fill past the room cap, and a player
     * standing in a large end room must never see more monsters than the room cap.
     */
    public static void spawnerRoomsStayWithinTheirCap(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<Room> rooms = new ArrayList<>();
        for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
            final StructurePoolElement room =
                    element(
                            level,
                            EnumDungeonTheme.COBBLESTONE,
                            tier,
                            "/hallway/end",
                            "dungeon/hallway/end/large");
            final BoundingBox box = fillAndPlace(level, room, nextOrigin());
            final List<SpawnerBlockEntity> spawners = spawnersIn(level, box);
            final String label = "large end room at tier %d".formatted(tier.tier);
            helper.assertTrue(
                    spawners.size() == 8, "The large end room must hold 8 mob spawners: " + label);
            int budget = 0;
            for (final SpawnerBlockEntity spawner : spawners) {
                final int max = maxNearbyEntities(level, spawner);
                helper.assertTrue(max >= 1, "Every spawner must be able to spawn: " + label);
                budget += max;
            }
            final int cap = ROOM_MOB_CAP[tier.tier - 1];
            helper.assertTrue(
                    budget <= cap,
                    "A room's spawners may not be configured past its cap of %d; %s allows %d"
                            .formatted(cap, label, budget));
            rooms.add(
                    new Room(label, box, cap, startSpawners(helper, level, box.getCenter(), box)));
        }
        final long[] last = {helper.getTick()};
        helper.succeedWhen(
                () -> {
                    final StringBuilder peaks = new StringBuilder();
                    for (final Room room : rooms) {
                        final int count = monstersWithin(level, room.playerAt(), PLAYER_RADIUS);
                        room.peak = Math.max(room.peak, count);
                        peaks.append("%s: %d/%d, ".formatted(room.label, room.peak, room.cap));
                        helper.assertTrue(
                                count <= room.cap,
                                "A spawner room must never exceed its cap of %d; %s held %d"
                                        .formatted(room.cap, room.label, count));
                    }
                    if (helper.getTick() - last[0] > SPAWN_TICKS) {
                        ProceduralDungeon.LOGGER.info(
                                "Spawner room peaks (mobs/room cap): {}", peaks.toString());
                        for (final Room room : rooms) {
                            level.getEntitiesOfClass(
                                            Mob.class, AABB.of(room.box).inflate(PLAYER_RADIUS))
                                    .forEach(Mob::discard);
                            room.player.discard();
                        }
                        helper.succeed();
                    }
                });
    }

    /**
     * The owner's stack: a large end room, two spawner trap pieces, and the boss room side by side
     * at tier 5, with a player in the middle. The monsters around the player must never exceed the
     * tier's area cap.
     */
    public static void spawnersNearTheBossStayWithinTheAreaCap(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final EnumDungeonTier tier = EnumDungeonTier.TIER_5;
        final int cap = AREA_MOB_CAP[tier.tier - 1];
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
        final long[] last = {helper.getTick()};
        final int[] peak = {0};
        helper.succeedWhen(
                () -> {
                    final int count = monstersWithin(level, playerAt, PLAYER_RADIUS);
                    peak[0] = Math.max(peak[0], count);
                    helper.assertTrue(
                            count <= cap,
                            "The monsters around the boss must never exceed the area cap of %d; %s held %d"
                                    .formatted(cap, label, count));
                    if (helper.getTick() - last[0] > SPAWN_TICKS) {
                        ProceduralDungeon.LOGGER.info(
                                "Boss stack peak within {} blocks of {}: {} monsters (area cap {})",
                                PLAYER_RADIUS,
                                playerAt.toShortString(),
                                peak[0],
                                cap);
                        level.getEntitiesOfClass(Mob.class, AABB.of(area).inflate(PLAYER_RADIUS))
                                .forEach(Mob::discard);
                        player.discard();
                        helper.succeed();
                    }
                });
    }

    /**
     * A themed floor may use only its own theme's blocks: its rule outputs, its shapes, its
     * dimension's ores, and the shared functional and decorative blocks every dungeon uses. A block
     * from another theme, or a default palette block, is a leak: the owner reported grey deepslate
     * in a nether_wastes room.
     *
     * <p>Only the pieces' own boxes are read, and they are filled with the theme's rock first, so
     * the world outside the pieces cannot be mistaken for a template block.
     */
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

    /**
     * Cobwebs hang in the dungeons of every dimension, and sparsely: the air rule turns 0.5 % of a
     * template's air into cobwebs in every theme (owner, 8 Nov 2026, A-0709; before 9 Nov the
     * Nether and End had none, and the rule was 1 %), and the walkway clearance takes the ones in a
     * player's path out again. A tier 2 floor of every theme is carved into its own rock; per
     * dimension, its pieces must hold at least one cobweb, and over all floors fewer than 1 % of
     * the open cells may be cobwebs. The exact rate is pinned on the shipped processor lists by
     * {@code CobwebAirRuleTest}.
     */
    public static void cobwebsHangInEveryDimension(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        // Per dimension: cobwebs, then air cells, in the floors' pieces.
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

    /**
     * Every block a floor of {@code theme} may contain: its own palette plus the shared allow-list.
     */
    private static @NotNull Set<Identifier> themedBlocks(final @NotNull EnumDungeonTheme theme) {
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

    /**
     * The theme's own rock, which fills the test world where a real dimension's ground would stand.
     */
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
        private final @NotNull ServerPlayer player;
        private int peak;

        private Room(
                final @NotNull String label,
                final @NotNull BoundingBox box,
                final int cap,
                final @NotNull ServerPlayer player) {
            this.label = label;
            this.box = box;
            this.cap = cap;
            this.player = player;
        }

        private @NotNull BlockPos playerAt() {
            return this.box.getCenter().offset(0, 1, 0);
        }
    }

    /**
     * Forces the chunks of {@code box}, loads it, and puts a creative player at {@code playerAt}.
     */
    private static @NotNull ServerPlayer startSpawners(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos playerAt,
            final @NotNull BoundingBox box) {
        // A GameTest world may run peaceful with spawner blocks switched off; both would hide the
        // mob caps.
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        level.getGameRules().set(GameRules.SPAWNER_BLOCKS_WORK, true, level.getServer());
        forceChunks(level, box, true);
        generateChunks(level, box);
        final ServerPlayer player = GameTestPlayers.mockServerPlayerInLevel(helper);
        player.setGameMode(GameType.CREATIVE);
        player.teleportTo(playerAt.getX() + 0.5, playerAt.getY(), playerAt.getZ() + 0.5);
        return player;
    }

    // ---------------------------------------------------------------- floors

    private static @NotNull StagedDungeonLayout placeWholeFloor(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier) {
        return placeWholeFloor(level, theme, tier, Blocks.STONE);
    }

    /**
     * Compiles and places a whole floor into ground of {@code ground}, so a template air cell a
     * processor drops leaves that block standing, as the dimension's own terrain does in a real
     * world.
     */
    private static @NotNull StagedDungeonLayout placeWholeFloor(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier,
            final @NotNull Block ground) {
        final StagedDungeonLayout layout = compileFloor(level, theme, tier);
        for (final StagedDungeonPieceSpec piece : layout.pieces()) {
            fill(level, piece.boundingBox(), ground.defaultBlockState());
        }
        generateChunks(level, layout.boundingBox());
        StagedDungeonGenerationManager.placeSynchronously(
                level, layout.pieces(), LiquidSettings.IGNORE_WATERLOGGING);
        return layout;
    }

    /**
     * Compiles a floor at the next free cell of one region, at least {@value #FLOOR_GAP} blocks
     * from every other floor's box. Generating a chunk loads every chunk within 8 of it at {@code
     * STRUCTURE_STARTS} ({@code ChunkPyramid.java:14-26} in 26.3), and none of them unloads before
     * the tick ends, while a test places all its floors in one tick. Floors side by side share that
     * ring: the server held 9,307 chunks after the 20 floors of {@link
     * #themedFloorsKeepTheirThemesPalette}, 19,216 with every floor in a region of its own.
     */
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
        final int region = REGIONS.getAndIncrement();
        return new BlockPos(-49152 + (region % 8) * 4096, 60, -49152 + (region / 8) * 4096);
    }

    private static void fill(
            final @NotNull ServerLevel level,
            final @NotNull BoundingBox box,
            final @NotNull BlockState state) {
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }

    private static void generateChunks(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        for (int x = (box.minX() >> 4) - 1; x <= (box.maxX() >> 4) + 1; x++) {
            for (int z = (box.minZ() >> 4) - 1; z <= (box.maxZ() >> 4) + 1; z++) {
                level.getChunk(x, z);
            }
        }
    }

    private static void forceChunks(
            final @NotNull ServerLevel level,
            final @NotNull BoundingBox box,
            final boolean forced) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                level.setChunkForced(x, z, forced);
            }
        }
    }

    /** Fills the piece's ground, places it into it, and returns its box. */
    private static @NotNull BoundingBox fillAndPlace(
            final @NotNull ServerLevel level,
            final @NotNull StructurePoolElement element,
            final @NotNull BlockPos origin) {
        final BoundingBox box =
                element.getBoundingBox(level.getStructureTemplateManager(), origin, Rotation.NONE);
        fill(level, box, Blocks.STONE.defaultBlockState());
        generateChunks(level, box);
        StagedDungeonGenerationManager.placeSynchronously(
                level,
                List.of(new StagedDungeonPieceSpec(element, origin, Rotation.NONE, box, 0)),
                LiquidSettings.IGNORE_WATERLOGGING);
        return box;
    }

    // ---------------------------------------------------------------- usable blocks

    /** Checks every interactive block of {@code piece} and returns how many were checked. */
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
                // A chiselled bookshelf is a control only in the bookshelf puzzle; the enchanter's
                // shelves are
                // decoration and stand flush in its walls.
                continue;
            }
            if (DungeonPuzzleRooms.isPuzzle(templateId(piece)) && sealed(level, pos)) {
                // The sealed machine of a puzzle room is boxed into glass and reinforced deepslate
                // on purpose: its
                // redstone must not be reachable, so a mechanism that cannot be used and touches
                // the machine's own
                // shell is the design, not a fault.
                continue;
            }
            if (state.getBlock() instanceof DoorBlock) {
                if (state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
                    // The upper half is the same door, and nothing stands on it.
                    continue;
                }
                // Both sides of a door must be open; the side outside the piece belongs to the
                // piece behind it, so
                // only a side inside this piece has to be reachable from it.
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

    /**
     * Whether a player standing in one of {@code standables} can use the block: inside the block
     * interaction range and with a clear line of sight, so a block walled in or buried cannot be
     * used and one seen over a railing can.
     */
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

    // ---------------------------------------------------------------- walking

    /**
     * A cell a player can stand in: ground under it that a player stands on top of, and two cells
     * of space to stand in. Doors count as passable because a hand or a key opens them; fluids
     * never do, so lava and water block a route.
     */
    private static boolean standable(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        return floorFor(level, pos.below())
                && enterable(level, pos)
                && enterable(level, pos.above());
    }

    /**
     * Ground a player stands on top of: its collision reaches the block's top, so the player's feet
     * are in the cell above. A slab, carpet, or pressure plate is not one of these: a player's feet
     * stay inside its own cell.
     */
    private static boolean floorFor(final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && collisionTop(level, pos) > 0.6;
    }

    /** A cell a player's body fits in: no fluid, and no obstacle taller than a step. */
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

    /**
     * Cells of {@code piece} a player can enter from its jigsaw sockets. A piece whose sockets sit
     * in its own floor (a trap laid over a hallway, whose floor the parent supplies) has none, so
     * its own standable interior is used.
     */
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

    /**
     * Standable cells reachable from {@code starts} inside {@code limit}: one-block steps up and
     * down, and a one-block gap jumped over, which is ordinary movement. A wider gap, lava, water,
     * or a wall stops the route.
     */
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

    /** A one-block gap can be jumped when the cell above the gap is open. */
    private static boolean jumpable(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos from,
            final @NotNull Direction direction) {
        final BlockPos gap = from.relative(direction);
        return enterable(level, gap) && enterable(level, gap.above());
    }

    // ---------------------------------------------------------------- spawners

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

    // ---------------------------------------------------------------- elements

    /** The pool element of {@code template} in {@code poolPath} of the theme's tier variant. */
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

    /** The templates the theme's tier offers in its room pool. */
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

    /** The first open cell above the floor in the middle of a room's box. */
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

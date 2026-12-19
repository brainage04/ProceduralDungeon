package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.api.BuildOptions;
import com.github.brainage04.procedural_dungeon.api.DungeonRequest;
import com.github.brainage04.procedural_dungeon.api.EnumDungeonState;
import com.github.brainage04.procedural_dungeon.api.IDungeonHandle;
import com.github.brainage04.procedural_dungeon.api.IDungeonListener;
import com.github.brainage04.procedural_dungeon.api.IDungeonPlan;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.api.impl.CompiledPlan;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonPlanner;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.guardian.EnumDungeonGuardian;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockSaveData;
import com.github.brainage04.procedural_dungeon.lock.EnumDungeonKeyType;
import com.github.brainage04.procedural_dungeon.worldgen.processor.FusedDungeonProcessor;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonChunkTickets;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonProgressionRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.EnumDungeonPieceKind;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ApiGameTests {
    private static final long SEED = 0xD06E_0061L;
    private static final @NotNull DungeonRequest TIER_1 =
            new DungeonRequest("cobblestone", 1, 1, SEED, false);

    private static final long ADVANCE_BUDGET_NANOS = 40_000_000L;

    private static final long TICK_NANOS = 50_000_000L;

    private static final long PLAN_CALL_LIMIT_NANOS = 5_000_000L;
    private static final @NotNull Recorder RECORDER = new Recorder();

    private ApiGameTests() {}

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "api_plans_compile_off_thread_from_the_request_alone",
                        ApiGameTests::apiPlansCompileOffThreadFromTheRequestAlone),
                new DungeonGameTestSuite.TestCase(
                        "api_build_follows_the_callers_budget_and_cancel_releases_its_tickets",
                        ApiGameTests::apiBuildFollowsTheCallersBudgetAndCancelReleasesItsTickets),
                new DungeonGameTestSuite.TestCase(
                        "api_reset_and_forget_rebuild_and_drop_a_dungeon",
                        ApiGameTests::apiResetAndForgetRebuildAndDropADungeon),
                new DungeonGameTestSuite.TestCase(
                        "api_block_records_separate_obstacles_from_structure",
                        ApiGameTests::apiBlockRecordsSeparateObstaclesFromStructure),
                new DungeonGameTestSuite.TestCase(
                        "api_room_furnishings_are_breakable",
                        ApiGameTests::apiRoomFurnishingsAreBreakable),
                new DungeonGameTestSuite.TestCase(
                        "api_entrance_furnishings_are_breakable",
                        ApiGameTests::apiEntranceFurnishingsAreBreakable),
                new DungeonGameTestSuite.TestCase(
                        "api_room_targets_give_exactly_that_many_rooms",
                        ApiGameTests::apiRoomTargetsGiveExactlyThatManyRooms),
                new DungeonGameTestSuite.TestCase(
                        "api_every_pool_template_has_a_kind",
                        ApiGameTests::apiEveryPoolTemplateHasAKind),
                new DungeonGameTestSuite.TestCase(
                        "api_untargeted_plans_keep_their_layout_and_depth_bounds_targets",
                        ApiGameTests::apiUntargetedPlansKeepTheirLayoutAndDepthBoundsTargets),
                new DungeonGameTestSuite.TestCase(
                        "api_every_tier_reaches_its_room_cap",
                        ApiGameTests::apiEveryTierReachesItsRoomCap),
                new DungeonGameTestSuite.TestCase(
                        "api_a_tier_eight_dungeon_builds_tier_five_rooms_and_fights_at_tier_eight",
                        ApiGameTests::apiATierEightDungeonBuildsTierFiveRoomsAndFightsAtTierEight));
    }

    public static void apiEveryPoolTemplateHasAKind(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final RandomSource random = RandomSource.create(SEED);
        final Set<EnumDungeonPieceKind> seen = EnumSet.noneOf(EnumDungeonPieceKind.class);
        final List<String> unclassified = new ArrayList<>();
        int templates = 0;
        for (final Holder.Reference<StructureTemplatePool> pool :
                level.registryAccess()
                        .lookupOrThrow(Registries.TEMPLATE_POOL)
                        .listElements()
                        .filter(
                                pool ->
                                        pool.key()
                                                .identifier()
                                                .getNamespace()
                                                .equals(ProceduralDungeon.MOD_ID))
                        .toList()) {
            for (final StructurePoolElement element : pool.value().getShuffledTemplates(random)) {
                if (!(element instanceof VariantSinglePoolElement variant)) {
                    continue;
                }
                templates++;
                final Identifier template = variant.templateLocation();
                final EnumDungeonPieceKind kind = EnumDungeonPieceKind.of(template);
                seen.add(kind);
                final String path = template.getPath();
                if (kind == EnumDungeonPieceKind.OTHER && !path.startsWith("dungeon/entrance/")) {
                    unclassified.add(template.toString());
                }
                if (kind == EnumDungeonPieceKind.WORKSHOP) {
                    helper.assertTrue(
                            path.matches(
                                    "dungeon/hallway/room/(armorsmith|toolsmith|weaponsmith"
                                            + "|enchanter)(/tier_[1-5])?"),
                            "%s is not a known workshop template".formatted(template));
                }
            }
        }
        helper.assertTrue(templates > 0, "No ProceduralDungeon pool held a dungeon template");
        helper.assertTrue(
                unclassified.isEmpty(),
                "Templates without a piece kind: %s"
                        .formatted(unclassified.stream().distinct().sorted().toList()));
        final Set<EnumDungeonPieceKind> expected = EnumSet.allOf(EnumDungeonPieceKind.class);
        expected.remove(EnumDungeonPieceKind.OTHER);
        expected.removeAll(seen);
        helper.assertTrue(
                expected.isEmpty(), "No pool template has the kinds %s".formatted(expected));
        helper.succeed();
    }

    public static void apiUntargetedPlansKeepTheirLayoutAndDepthBoundsTargets(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Object[][] golden = {
            {1, 8, 0L, "fc3f75136d1f7719702fcdeb7b2d1441fc558b016a82d8f997b4f43e505cc7fd"},
            {3, 20, 1L, "6117adb4fabee90c2b17efc0df797ab05320faa1826eeb7a83583f94e158551c"},
            {5, 20, 1L, "20126c9866eec7baaddf8600be19cba193f2eb60226239a37c1bb59652fbecff"}
        };
        final List<String> changed = new ArrayList<>();
        for (final Object[] row : golden) {
            final int tier = (int) row[0];
            final int depth = (int) row[1];
            final long seed = (long) row[2];
            final Optional<?> plan =
                    DungeonPlanner.planNow(
                            level.getServer(),
                            new DungeonRequest("cobblestone", tier, depth, seed, false));
            final String label =
                    "cobblestone tier %d depth %d seed %d".formatted(tier, depth, seed);
            if (plan.isEmpty()) {
                changed.add(label + " compiled no layout");
                continue;
            }
            final String digest = digest(((CompiledPlan) plan.get()).layout());
            if (!digest.equals(row[3])) {
                changed.add(label + " changed layout: " + digest);
            }
        }
        helper.assertTrue(
                changed.isEmpty(),
                "Pinned layouts changed (every row is reported, so one run retakes them all): "
                        + String.join("; ", changed));
        for (long seed = 0; seed < 5; seed++) {
            helper.assertTrue(
                    DungeonPlanner.planNow(
                                    level.getServer(),
                                    new DungeonRequest("cobblestone", 5, 1, seed, false, 20))
                            .isEmpty(),
                    "A depth-1 plan cannot hold 20 rooms (seed %d)".formatted(seed));
        }
        helper.succeed();
    }

    private static @NotNull String digest(final @NotNull StagedDungeonLayout layout) {
        final StringBuilder text = new StringBuilder();
        text.append(layout.startChunk()).append(layout.locator()).append(layout.boundingBox());
        for (final StagedDungeonPieceSpec piece : layout.pieces()) {
            text.append('|')
                    .append(piece.element())
                    .append(piece.position())
                    .append(piece.rotation())
                    .append(piece.boundingBox())
                    .append(piece.groundLevelDelta())
                    .append(piece.startPiece());
        }
        text.append(layout.parents()).append(layout.lockPlan());
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(text.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException(missing);
        }
    }

    public static void apiRoomTargetsGiveExactlyThatManyRooms(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final int[][] targets = {{1, 5}, {1, 20}, {5, 5}, {5, 20}, {5, 100}};
        for (final int[] target : targets) {
            final int tier = target[0];
            final int rooms = target[1];
            int compiled = 0;
            for (long seed = 0; seed < 5; seed++) {
                final Optional<IDungeonPlan> plan =
                        DungeonPlanner.planNow(
                                level.getServer(),
                                new DungeonRequest(
                                        "cobblestone",
                                        tier,
                                        ProceduralDungeonApi.MAX_DEPTH,
                                        seed,
                                        false,
                                        rooms));
                if (plan.isEmpty()) {
                    continue;
                }
                compiled++;
                helper.assertTrue(
                        plan.get().rooms() == rooms,
                        "A tier %d plan targeting %d rooms (seed %d) must hold exactly that many, held %d"
                                .formatted(tier, rooms, seed, plan.get().rooms()));
            }
            helper.assertTrue(
                    compiled > 0,
                    "Some seed must meet a tier %d target of %d rooms".formatted(tier, rooms));
        }
        for (long seed = 0; seed < 5; seed++) {
            final IDungeonPlan untargeted =
                    DungeonPlanner.planNow(
                                    level.getServer(),
                                    new DungeonRequest(
                                            "cobblestone",
                                            1,
                                            ProceduralDungeonApi.MAX_DEPTH,
                                            seed,
                                            false))
                            .orElseThrow();
            helper.assertTrue(
                    untargeted.request().rooms() == 0 && untargeted.rooms() < 5,
                    "A tier 1 request without a target must keep tier 1's branching, held %d rooms"
                            .formatted(untargeted.rooms()));
        }
        for (final int refused : new int[] {ProceduralDungeonApi.MIN_ROOMS - 1, -1, 101}) {
            try {
                DungeonPlanner.planNow(
                        level.getServer(),
                        new DungeonRequest(
                                "cobblestone",
                                5,
                                ProceduralDungeonApi.MAX_DEPTH,
                                SEED,
                                false,
                                refused));
                throw helper.assertionException(
                        "A room target of %d must be refused".formatted(refused));
            } catch (IllegalArgumentException expected) {
            }
        }
        helper.assertTrue(
                EnumDungeonPieceKind.of(DungeonProgressionRooms.BOSS_ROOM).isRoom()
                        && EnumDungeonPieceKind.of(DungeonProgressionRooms.MINIBOSS_ROOM).isRoom()
                        && EnumDungeonPieceKind.of(
                                        ProceduralDungeon.of("dungeon/hallway/loot/small"))
                                .isRoom()
                        && !EnumDungeonPieceKind.of(
                                        ProceduralDungeon.of(
                                                "dungeon/hallway/room/staircase_spiral_down"))
                                .isRoom()
                        && !EnumDungeonPieceKind.of(
                                        ProceduralDungeon.of(
                                                "dungeon/hallway/room/spawner_corridor"))
                                .isRoom()
                        && !EnumDungeonPieceKind.of(ProceduralDungeon.of("dungeon/hallway/small"))
                                .isRoom(),
                "Rooms are loot, workshop, miniboss, puzzle, boss and vault pieces, not stairs, "
                        + "spawner corridors or corridors");
        helper.succeed();
    }

    public static void apiEveryTierReachesItsRoomCap(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        for (int tier = ProceduralDungeonApi.MIN_TIER;
                tier <= ProceduralDungeonApi.MAX_BUILT_TIER;
                tier++) {
            final int cap = ProceduralDungeonApi.maxRooms(tier);
            helper.assertTrue(
                    cap >= ProceduralDungeonApi.MIN_ROOMS && cap <= ProceduralDungeonApi.MAX_ROOMS,
                    "Tier %d's room cap %d is outside %d-%d"
                            .formatted(
                                    tier,
                                    cap,
                                    ProceduralDungeonApi.MIN_ROOMS,
                                    ProceduralDungeonApi.MAX_ROOMS));
            for (final String theme : ProceduralDungeonApi.themes()) {
                boolean met = false;
                for (long seed = 0; seed < 4 && !met; seed++) {
                    final Optional<IDungeonPlan> plan =
                            DungeonPlanner.planNow(
                                    level.getServer(),
                                    new DungeonRequest(
                                            theme,
                                            tier,
                                            ProceduralDungeonApi.MAX_DEPTH,
                                            seed,
                                            false,
                                            cap));
                    met = plan.isPresent() && plan.get().rooms() == cap;
                }
                helper.assertTrue(
                        met,
                        "No seed of 0-3 gave a tier %d %s dungeon of %d rooms"
                                .formatted(tier, theme, cap));
            }
            try {
                DungeonPlanner.planNow(
                        level.getServer(),
                        new DungeonRequest(
                                "cobblestone",
                                tier,
                                ProceduralDungeonApi.MAX_DEPTH,
                                SEED,
                                false,
                                cap + 1));
                throw helper.assertionException(
                        "Tier %d must refuse a target of %d rooms".formatted(tier, cap + 1));
            } catch (IllegalArgumentException expected) {
            }
        }
        helper.succeed();
    }

    public static void apiATierEightDungeonBuildsTierFiveRoomsAndFightsAtTierEight(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final int tier = 8;
        final int deepestBuilt = 5;
        helper.assertTrue(
                ProceduralDungeonApi.maxRooms(tier) == Integer.MAX_VALUE,
                "A deep tier's room target has no top");
        IDungeonPlan found = null;
        for (long seed = 0; seed < 8 && found == null; seed++) {
            found =
                    DungeonPlanner.planNow(
                                    level.getServer(),
                                    new DungeonRequest(
                                            "cobblestone",
                                            tier,
                                            ProceduralDungeonApi.MAX_DEPTH,
                                            seed,
                                            false,
                                            10))
                            .orElse(null);
        }
        helper.assertTrue(found != null, "A seed of 0-7 must plan a tier 8 dungeon of 10 rooms");
        if (found == null) {
            return;
        }
        final IDungeonPlan plan = found;
        for (final StagedDungeonPieceSpec piece : ((CompiledPlan) plan).layout().pieces()) {
            if (piece.element() instanceof VariantSinglePoolElement variant) {
                helper.assertTrue(
                        variant.spawnerTier() == deepestBuilt,
                        "A tier 8 plan is built from tier 5's rooms, got tier %d's %s"
                                .formatted(variant.spawnerTier(), variant.templateLocation()));
            }
        }
        final BlockPos origin = helper.absolutePos(new BlockPos(16384, 32, 16384));
        final IDungeonHandle[] built = new IDungeonHandle[1];
        startBuildSequence(
                        helper,
                        plan,
                        origin,
                        new BuildOptions(true, 1.0, false),
                        built,
                        "a tier 8 dungeon must build")
                .thenExecute(
                        () -> {
                            final BoundingBox bounds = built[0].bounds();
                            int spawners = 0;
                            int bossChests = 0;
                            int otherChests = 0;
                            for (final BlockPos pos :
                                    BlockPos.betweenClosed(
                                            bounds.minX(),
                                            bounds.minY(),
                                            bounds.minZ(),
                                            bounds.maxX(),
                                            bounds.maxY(),
                                            bounds.maxZ())) {
                                if (level.getBlockEntity(pos) instanceof RandomizableContainer chest
                                        && chest.getLootTable() != null) {
                                    final ResourceKey<LootTable> key = chest.getLootTable();
                                    final String path = key.identifier().getPath();
                                    if (path.startsWith("boss_room/")) {
                                        bossChests++;
                                        helper.assertTrue(
                                                path.endsWith("/tier_" + tier),
                                                "The boss chest at %s rolls %s, not tier %d's"
                                                        .formatted(
                                                                pos.toShortString(),
                                                                key.identifier(),
                                                                tier));
                                    } else {
                                        otherChests++;
                                        helper.assertTrue(
                                                path.endsWith(
                                                                "/tier_"
                                                                        + ProceduralDungeonApi
                                                                                .MAX_BUILT_TIER)
                                                        && level.getServer()
                                                                        .reloadableRegistries()
                                                                        .getLootTable(key)
                                                                != LootTable.EMPTY,
                                                "The chest at %s rolls %s, not a tier 5 table"
                                                        .formatted(
                                                                pos.toShortString(),
                                                                key.identifier()));
                                    }
                                }
                                if (!(level.getBlockEntity(pos)
                                        instanceof SpawnerBlockEntity spawner)) {
                                    continue;
                                }
                                spawners++;
                                final int carried =
                                        spawner.saveWithoutMetadata(level.registryAccess())
                                                .getCompoundOrEmpty("SpawnData")
                                                .getCompoundOrEmpty("entity")
                                                .getIntOr(
                                                        FusedDungeonProcessor.SPAWNER_TIER_TAG, 0);
                                helper.assertTrue(
                                        carried == tier,
                                        "The spawner at %s carries tier %d, not %d"
                                                .formatted(pos.toShortString(), carried, tier));
                            }
                            helper.assertTrue(spawners > 0, "A tier 8 dungeon has spawners");
                            helper.assertTrue(bossChests > 0, "A tier 8 dungeon has boss chests");
                            helper.assertTrue(otherChests > 0, "A tier 8 dungeon has other chests");
                            final List<Mob> bosses =
                                    level.getEntitiesOfClass(
                                            Mob.class,
                                            AABB.of(bounds),
                                            mob ->
                                                    EnumDungeonGuardian.of(mob)
                                                            .map(EnumDungeonGuardian::boss)
                                                            .orElse(false));
                            helper.assertTrue(bosses.size() == 1, "One boss guards the dungeon");
                            final Mob boss = bosses.getFirst();
                            helper.assertTrue(
                                    EnumDungeonGuardian.tier(boss) == tier,
                                    "The boss fights at tier %d, not %d"
                                            .formatted(EnumDungeonGuardian.tier(boss), tier));
                            helper.assertTrue(
                                    boss.getAttribute(Attributes.MAX_HEALTH).getBaseValue()
                                            == EnumDungeonGuardian.BOSS.maxHealth(tier),
                                    "The boss has tier 8's health, got "
                                            + boss.getAttribute(Attributes.MAX_HEALTH)
                                                    .getBaseValue());
                            helper.assertTrue(
                                    boss.getItemBySlot(EquipmentSlot.MAINHAND)
                                            .is(Items.NETHERITE_SWORD),
                                    "A deep boss keeps tier 5's netherite sword");
                            StagedJobGameTests.releaseChunks(level, bounds);
                            ProceduralDungeonApi.forget(level, bounds);
                        })
                .thenSucceed();
    }

    public static void apiPlansCompileOffThreadFromTheRequestAlone(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final IDungeonPlan now = DungeonPlanner.planNow(level.getServer(), TIER_1).orElseThrow();
        final long start = System.nanoTime();
        final CompletableFuture<Optional<IDungeonPlan>> first =
                ProceduralDungeonApi.plan(level.getServer(), TIER_1);
        final long elapsed = System.nanoTime() - start;
        helper.assertTrue(
                !first.isDone(), "plan must return before the layout is compiled and published");
        helper.assertTrue(
                elapsed < PLAN_CALL_LIMIT_NANOS,
                "plan must cost the calling tick under 5 ms, took %.2f ms"
                        .formatted(elapsed / 1_000_000.0));
        helper.assertTrue(
                ProceduralDungeonApi.themes().contains(TIER_1.theme())
                        && ProceduralDungeonApi.themes()
                                .equals(
                                        Arrays.stream(EnumDungeonTheme.values())
                                                .filter(theme -> !theme.hidden)
                                                .map(EnumDungeonTheme::getSerializedName)
                                                .toList()),
                "themes() must list every released theme plan accepts");
        final CompletableFuture<Optional<IDungeonPlan>> again =
                ProceduralDungeonApi.plan(level.getServer(), TIER_1);
        final CompletableFuture<Optional<IDungeonPlan>> other =
                ProceduralDungeonApi.plan(
                        level.getServer(),
                        new DungeonRequest("cobblestone", 1, 1, SEED + 1, false));
        helper.succeedWhen(
                () -> {
                    helper.assertTrue(
                            first.isDone() && again.isDone() && other.isDone(),
                            "Plans must complete");
                    final IDungeonPlan plan = first.join().orElseThrow();
                    helper.assertTrue(
                            plan.totalPieces() > 1 && plan.request().equals(TIER_1),
                            "A tier 1 plan must have pieces and keep its request");
                    helper.assertTrue(
                            describe(plan).equals(describe(again.join().orElseThrow())),
                            "The same request must give the same layout");
                    helper.assertTrue(
                            !describe(plan).equals(describe(other.join().orElseThrow())),
                            "Another seed must give another layout");
                    helper.assertTrue(
                            describe(plan).equals(describe(now)),
                            "planNow must give the layout plan gives");
                });
    }

    public static void apiBuildFollowsTheCallersBudgetAndCancelReleasesItsTickets(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        RECORDER.listen();
        final IDungeonPlan plan = DungeonPlanner.planNow(level.getServer(), TIER_1).orElseThrow();
        final BlockPos origin = helper.absolutePos(new BlockPos(12288, 32, 12288));
        final BlockPos cancelledOrigin = helper.absolutePos(new BlockPos(-12288, 32, 12288));
        final IDungeonHandle[] built = new IDungeonHandle[2];
        helper.startSequence()
                .thenExecute(
                        () -> {
                            built[0] =
                                    holdAndBuild(
                                            level,
                                            plan,
                                            origin,
                                            new BuildOptions(true, 1.0, false));
                            helper.assertTrue(
                                    built[0].bounds()
                                            .equals(
                                                    plan.bounds()
                                                            .moved(
                                                                    origin.getX(),
                                                                    origin.getY(),
                                                                    origin.getZ())),
                                    "A build's bounds must be the plan's moved to its origin");
                        })
                .thenIdle(3)
                .thenExecute(
                        () ->
                                helper.assertTrue(
                                        built[0].placedPieces() == 0
                                                && built[0].state() == EnumDungeonState.RUNNING,
                                        "Procedural Dungeon's tick must not place a caller-driven"
                                                + " build"))
                .thenWaitUntil(
                        () -> {
                            advanceUntilComplete(
                                    helper, level, built[0], "advance must finish the build");
                        })
                .thenExecute(
                        () -> {
                            final IDungeonHandle handle = built[0];
                            helper.assertTrue(
                                    handle.placedPieces() == handle.totalPieces(),
                                    "A complete build must have placed every piece");
                            helper.assertTrue(
                                    RECORDER.completed.contains(handle.id()),
                                    "Listeners must hear that the build completed");
                            helper.assertTrue(
                                    RECORDER.progress.getOrDefault(handle.id(), 0)
                                            == handle.totalPieces(),
                                    "Listeners must hear every placed piece");
                            helper.assertTrue(
                                    StagedDungeonGenerationManager.heldChunks(level, handle.id())
                                            == 0,
                                    "A complete build must hold no chunk tickets");
                            final BlockPos door = handle.bossDoor().orElseThrow();
                            helper.assertTrue(
                                    level.getBlockState(door).is(Blocks.IRON_DOOR)
                                            && DungeonLockManager.isDoorLocked(level, door),
                                    "The boss door must be placed and locked");
                            final BlockPos spawn = handle.startSpawn();
                            helper.assertTrue(
                                    level.getBlockState(spawn).isAir()
                                            && level.getBlockState(spawn.above()).isAir()
                                            && !level.getBlockState(spawn.below()).isAir(),
                                    "startSpawn must be standing room, got "
                                            + spawn.toShortString());
                            helper.assertTrue(
                                    ProceduralDungeonApi.handle(level, handle.id())
                                            .map(IDungeonHandle::complete)
                                            .orElse(false),
                                    "handle must find the build by id");

                            final ItemEntity burnt =
                                    new ItemEntity(
                                            level,
                                            door.getX() + 0.5,
                                            door.getY() + 0.5,
                                            door.getZ() + 0.5,
                                            takeBossKey(level, door));
                            level.addFreshEntity(burnt);
                            burnt.kill(level);
                            helper.assertTrue(
                                    RECORDER.keysDestroyed.contains(
                                            handle.id()
                                                    + " "
                                                    + EnumDungeonKeyType.BOSS.getSerializedName()),
                                    "Listeners must hear that the boss key was destroyed: "
                                            + RECORDER.keysDestroyed);

                            final ServerPlayer player =
                                    GameTestPlayers.mockServerPlayerInLevel(helper);
                            try {
                                player.getInventory().add(takeBossKey(level, door));
                                DungeonLockManager.useBlock(player, level, door);
                                helper.assertTrue(
                                        RECORDER.unlocked.contains(handle.id()),
                                        "Listeners must hear the boss door unlock");
                            } finally {
                                level.getServer().getPlayerList().remove(player);
                            }

                            built[1] =
                                    ProceduralDungeonApi.build(
                                            level,
                                            plan,
                                            cancelledOrigin,
                                            new BuildOptions(true, 1.0, false));
                            built[1].advance(ADVANCE_BUDGET_NANOS);
                            helper.assertTrue(
                                    StagedDungeonGenerationManager.heldChunks(level, built[1].id())
                                            > 0,
                                    "A build waiting for chunks must hold tickets");
                            built[1].cancel();
                            helper.assertTrue(
                                    built[1].state() == EnumDungeonState.CANCELLED
                                            && RECORDER.cancelled.contains(built[1].id()),
                                    "cancel must stop the build and tell listeners");
                            helper.assertTrue(
                                    StagedDungeonGenerationManager.heldChunks(level, built[1].id())
                                            == 0,
                                    "cancel must release every ticket of the build");
                            final BoundingBox bounds = built[1].bounds();
                            for (int x = bounds.minX() >> 4; x <= bounds.maxX() >> 4; x++) {
                                for (int z = bounds.minZ() >> 4; z <= bounds.maxZ() >> 4; z++) {
                                    helper.assertTrue(
                                            !DungeonChunkTickets.hasTicket(
                                                    level, ChunkPos.pack(x, z)),
                                            "No Procedural Dungeon ticket may stay in a cancelled"
                                                    + " build's chunks");
                                }
                            }
                        })
                .thenExecute(
                        () -> {
                            StagedJobGameTests.releaseChunks(level, built[0].bounds());
                            for (final IDungeonHandle handle : built) {
                                if (handle != null) {
                                    ProceduralDungeonApi.forget(level, handle.bounds());
                                }
                            }
                        })
                .thenSucceed();
    }

    public static void apiResetAndForgetRebuildAndDropADungeon(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        RECORDER.listen();
        final IDungeonPlan plan = DungeonPlanner.planNow(level.getServer(), TIER_1).orElseThrow();
        final BlockPos origin = helper.absolutePos(new BlockPos(12288, 32, -12288));
        final IDungeonHandle[] handles = new IDungeonHandle[2];
        final BlockPos[] broken = new BlockPos[1];
        final BlockState[] beforeBreak = new BlockState[1];
        final BoundingBox[] oldBounds = new BoundingBox[1];
        startBuildSequence(
                        helper,
                        plan,
                        origin,
                        new BuildOptions(true, 2.0, false),
                        handles,
                        "The build must complete")
                .thenExecute(
                        () -> {
                            final Mob boss = boss(level, handles[0].bounds());
                            helper.assertTrue(
                                    boss != null
                                            && boss.getMaxHealth()
                                                    == EnumDungeonGuardian.BOSS.maxHealth(1) * 2.0,
                                    "guardianHealthScale 2 must double the boss's health");
                            helper.assertTrue(
                                    RECORDER.bossSpawns.contains(handles[0].id()),
                                    "Listeners must hear the boss spawn");
                            final BlockPos under = handles[0].bossDoor().orElseThrow().below();
                            final List<String> seen = new ArrayList<>();
                            for (final BlockPos candidate :
                                    List.of(
                                            under,
                                            under.north(),
                                            under.south(),
                                            under.east(),
                                            under.west())) {
                                final BlockState state = level.getBlockState(candidate);
                                seen.add(candidate.toShortString() + "=" + state);
                                if (broken[0] == null && !state.isAir()) {
                                    broken[0] = candidate;
                                    beforeBreak[0] = state;
                                }
                            }
                            helper.assertTrue(
                                    broken[0] != null,
                                    "The build must leave a block under or beside the boss door: "
                                            + seen);
                            level.setBlock(broken[0], Blocks.AIR.defaultBlockState(), 3);
                            oldBounds[0] = handles[0].bounds();
                            handles[1] = ProceduralDungeonApi.reset(handles[0]);
                            helper.assertTrue(
                                    !handles[1].id().equals(handles[0].id())
                                            && ProceduralDungeonApi.handle(level, handles[0].id())
                                                    .isEmpty(),
                                    "reset must replace the build with a new id");
                            helper.assertTrue(
                                    boss.isRemoved(), "reset must remove the old guardians");
                        })
                .thenWaitUntil(
                        () -> {
                            advanceUntilComplete(
                                    helper, level, handles[1], "The reset build must complete");
                        })
                .thenExecute(
                        () -> {
                            final IDungeonHandle handle = handles[1];
                            final BoundingBox bounds = handle.bounds();
                            helper.assertTrue(
                                    !level.getBlockState(broken[0]).isAir(),
                                    "reset must place the broken block again: "
                                            + broken[0]
                                            + " held "
                                            + beforeBreak[0]
                                            + " before it was broken");
                            helper.assertTrue(
                                    bounds.equals(oldBounds[0]),
                                    "reset must build in the same place");
                            final BlockPos door = handle.bossDoor().orElseThrow();
                            helper.assertTrue(
                                    DungeonLockManager.isDoorLocked(level, door),
                                    "reset must lock the boss door again");
                            helper.assertTrue(
                                    boss(level, bounds) != null, "reset must spawn a boss again");
                            StagedJobGameTests.releaseChunks(level, bounds);
                            ProceduralDungeonApi.forget(level, bounds);
                            helper.assertTrue(
                                    ProceduralDungeonApi.handle(level, handle.id()).isEmpty(),
                                    "forget must drop the build");
                            helper.assertTrue(
                                    !DungeonLockManager.isDoorLocked(level, door),
                                    "forget must drop the lock records");
                            helper.assertTrue(
                                    boss(level, bounds) == null,
                                    "forget must remove the guardians");
                        })
                .thenSucceed();
    }

    public static void apiBlockRecordsSeparateObstaclesFromStructure(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        IDungeonPlan plan = null;
        for (long seed = 0xB10C_0000L; plan == null && seed < 0xB10C_0040L; seed++) {
            plan =
                    DungeonPlanner.planNow(
                                    level.getServer(),
                                    new DungeonRequest("deepslate", 3, 5, seed, false))
                            .filter(ApiGameTests::holdsAPuzzleRoom)
                            .orElse(null);
        }
        helper.assertTrue(plan != null, "64 deepslate tier 3 seeds must hold a puzzle room");
        final IDungeonPlan chosen = plan;
        final BlockPos origin = helper.absolutePos(new BlockPos(-12288, 32, -12288));
        final IDungeonHandle[] built = new IDungeonHandle[1];
        startBuildSequence(
                        helper,
                        chosen,
                        origin,
                        new BuildOptions(true, 1.0, false),
                        built,
                        "block records need a complete build")
                .thenExecute(
                        () -> {
                            final IDungeonHandle handle = built[0];
                            final BoundingBox box = handle.bounds();
                            int breakables = 0;
                            int structures = 0;
                            int buildableFluids = 0;
                            BlockPos firstBreakable = null;
                            for (final BlockPos pos :
                                    BlockPos.betweenClosed(
                                            box.minX(),
                                            box.minY(),
                                            box.minZ(),
                                            box.maxX(),
                                            box.maxY(),
                                            box.maxZ())) {
                                if (!level.getBlockState(pos).getFluidState().isEmpty()
                                        && !handle.blocksBuilding(pos)) {
                                    buildableFluids++;
                                }
                                if (handle.isBreakable(pos)) {
                                    breakables++;
                                    if (firstBreakable == null) {
                                        firstBreakable = pos.immutable();
                                    }
                                    helper.assertTrue(
                                            !level.getBlockState(pos).isAir(),
                                            "A breakable position must hold its block, got air at "
                                                    + pos.toShortString());
                                    helper.assertTrue(
                                            !handle.blocksBuilding(pos),
                                            "A breakable block must not also be a no-build cell at "
                                                    + pos.toShortString());
                                } else if (handle.blocksBuilding(pos)
                                        && !level.getBlockState(pos).isAir()) {
                                    structures++;
                                }
                            }
                            helper.assertTrue(
                                    breakables > 0,
                                    "Loose terrain, cobwebs, spawners or workstations must be"
                                            + " breakable");
                            helper.assertTrue(
                                    structures > 0, "Walls and floors must be the dungeon's");
                            helper.assertTrue(
                                    buildableFluids > 0,
                                    "A fluid cell outside a puzzle room must accept a block (bridging"
                                            + " over lava)");
                            handle.forgetBreakable(firstBreakable);
                            helper.assertTrue(
                                    !handle.isBreakable(firstBreakable),
                                    "Forgetting a broken obstacle stops its old cell answering"
                                            + " breakable");

                            final BlockPos door = handle.bossDoor().orElseThrow();
                            helper.assertTrue(
                                    handle.blocksBuilding(door),
                                    "The boss door's own cell must refuse building");
                            int sides = 0;
                            for (final Direction direction : Direction.Plane.HORIZONTAL) {
                                if (handle.blocksBuilding(door.relative(direction))) {
                                    sides++;
                                }
                            }
                            helper.assertTrue(
                                    sides >= 2,
                                    "Both sides of the boss door must refuse building, found "
                                            + sides);

                            final StagedDungeonLayout layout =
                                    StagedDungeonGenerationManager.layout(level, handle.id())
                                            .orElseThrow();
                            boolean sawPuzzleRoom = false;
                            for (final StagedDungeonPieceSpec piece : layout.pieces()) {
                                if (!(piece.element() instanceof VariantSinglePoolElement variant)
                                        || !DungeonPuzzleRooms.isPuzzle(
                                                variant.templateLocation())) {
                                    continue;
                                }
                                sawPuzzleRoom = true;
                                final BoundingBox room = piece.boundingBox();
                                boolean airRefused = false;
                                for (final BlockPos pos :
                                        BlockPos.betweenClosed(
                                                room.minX(),
                                                room.minY(),
                                                room.minZ(),
                                                room.maxX(),
                                                room.maxY(),
                                                room.maxZ())) {
                                    if (level.getBlockState(pos).isAir()) {
                                        helper.assertTrue(
                                                handle.blocksBuilding(pos),
                                                "Puzzle-room air must refuse building at "
                                                        + pos.toShortString());
                                        airRefused = true;
                                        break;
                                    }
                                }
                                helper.assertTrue(
                                        airRefused, "A placed puzzle room must have interior air");
                            }
                            helper.assertTrue(
                                    sawPuzzleRoom, "The test layout must contain a puzzle room");
                        })
                .thenExecute(
                        () -> {
                            StagedJobGameTests.releaseChunks(level, built[0].bounds());
                            ProceduralDungeonApi.forget(level, built[0].bounds());
                        })
                .thenSucceed();
    }

    public static void apiRoomFurnishingsAreBreakable(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final DungeonRequest request = new DungeonRequest("deepslate", 1, 12, 42L, false);
        final IDungeonPlan plan = DungeonPlanner.planNow(level.getServer(), request).orElseThrow();
        final BlockPos origin = helper.absolutePos(new BlockPos(12288, 32, -12288));
        final IDungeonHandle[] built = new IDungeonHandle[1];
        startBuildSequence(
                        helper,
                        plan,
                        origin,
                        new BuildOptions(true, 1.0, false),
                        built,
                        "room furnishings need a complete build")
                .thenExecute(
                        () -> {
                            final IDungeonHandle handle = built[0];
                            final BoundingBox startRoom = handle.startRoom();
                            final List<BoundingBox> sealedRooms = sealedRoomBoxes(level, handle);
                            final List<BlockPos> furnishings = furnishingPositions(handle, level);
                            helper.assertTrue(
                                    furnishings.stream()
                                            .anyMatch(
                                                    pos ->
                                                            isBookshelf(level.getBlockState(pos))
                                                                    && startRoom.isInside(pos)),
                                    "The start room must keep its own bookshelf stacks");
                            helper.assertTrue(
                                    furnishings.stream()
                                            .anyMatch(pos -> isLapis(level.getBlockState(pos))),
                                    "The test layout must furnish a room with its lapis pile");
                            helper.assertTrue(
                                    furnishings.stream()
                                            .anyMatch(pos -> isLantern(level.getBlockState(pos))),
                                    "The test layout must hang its soul lanterns");
                            assertBreakableOutsideSealedRooms(
                                    helper, handle, level, sealedRooms, furnishings);
                            StagedJobGameTests.releaseChunks(level, handle.bounds());
                            ProceduralDungeonApi.forget(level, handle.bounds());
                        })
                .thenSucceed();
    }

    public static void apiEntranceFurnishingsAreBreakable(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        IDungeonPlan found = null;
        for (long seed = 1; seed <= 40 && found == null; seed++) {
            final IDungeonPlan planned =
                    DungeonPlanner.planNow(
                                    level.getServer(),
                                    new DungeonRequest("deepslate", 5, 20, seed, true, 10))
                            .orElse(null);
            if (planned != null && hasEveryLootRoom(planned)) {
                found = planned;
            }
        }
        helper.assertTrue(
                found != null, "A seed within 40 must plan a surface entrance with all loot rooms");
        if (found == null) {
            return;
        }
        final IDungeonPlan plan = found;
        final BlockPos origin = helper.absolutePos(new BlockPos(16384, 32, -16384));
        final IDungeonHandle[] built = new IDungeonHandle[1];
        startBuildSequence(
                        helper,
                        plan,
                        origin,
                        new BuildOptions(true, 1.0, false),
                        built,
                        "entrance furnishings need a complete build")
                .thenExecute(
                        () -> {
                            final IDungeonHandle handle = built[0];
                            final BoundingBox box = handle.bounds();
                            final List<BoundingBox> sealedRooms = sealedRoomBoxes(level, handle);
                            final List<BlockPos> furnishings = furnishingPositions(handle, level);
                            final List<BlockPos> entranceLanterns =
                                    entranceLanternPositions(handle, level);
                            helper.assertTrue(
                                    !entranceLanterns.isEmpty(),
                                    "A surface entrance must keep its lanterns");
                            helper.assertTrue(
                                    entranceLanterns.stream()
                                            .allMatch(pos -> isLantern(level.getBlockState(pos))),
                                    "A surface entrance must keep only lanterns in its lantern slots");
                            helper.assertTrue(
                                    furnishings.stream()
                                            .anyMatch(pos -> isGoldPile(level.getBlockState(pos))),
                                    "The large loot room must hold its gold pile");
                            helper.assertTrue(
                                    furnishings.stream()
                                            .anyMatch(pos -> isIronPile(level.getBlockState(pos))),
                                    "The medium loot room must hold its iron pile");
                            helper.assertTrue(
                                    furnishings.stream()
                                            .anyMatch(
                                                    pos -> isCopperPile(level.getBlockState(pos))),
                                    "The small loot room must hold its copper pile");
                            helper.assertTrue(
                                    !sealedRooms.isEmpty(),
                                    "The test layout must seal its boss room");
                            assertBreakableOutsideSealedRooms(
                                    helper, handle, level, sealedRooms, furnishings);
                            assertBreakableOutsideSealedRooms(
                                    helper, handle, level, sealedRooms, entranceLanterns);
                            StagedJobGameTests.releaseChunks(level, box);
                            ProceduralDungeonApi.forget(level, box);
                        })
                .thenSucceed();
    }

    private static void assertBreakableOutsideSealedRooms(
            final @NotNull GameTestHelper helper,
            final @NotNull IDungeonHandle handle,
            final @NotNull ServerLevel level,
            final @NotNull List<BoundingBox> sealedRooms,
            final @NotNull List<BlockPos> positions) {
        final StagedDungeonLayout layout =
                StagedDungeonGenerationManager.layout(level, handle.id()).orElseThrow();
        for (final BlockPos pos : positions) {
            final String what =
                    level.getBlockState(pos).getBlock()
                            + " at "
                            + pos.toShortString()
                            + " in "
                            + pieceTemplateAt(layout, pos);
            final boolean sealed =
                    sealedRooms.stream().anyMatch(room -> room.isInside(pos))
                            || DungeonLockManager.isProtectedFrom(level, pos, null);
            if (sealed) {
                helper.assertTrue(
                        !handle.isBreakable(pos),
                        "A sealed room's own " + what + " must stay the dungeon's");
                continue;
            }
            helper.assertTrue(
                    handle.isBreakable(pos),
                    "A room's "
                            + what
                            + " must be breakable (protected="
                            + DungeonLockManager.isProtectedFrom(level, pos, null)
                            + ", sealed boxes="
                            + sealedRooms.size()
                            + ")");
        }
    }

    private static @NotNull String pieceTemplateAt(
            final @NotNull StagedDungeonLayout layout, final @NotNull BlockPos pos) {
        for (final StagedDungeonPieceSpec piece : layout.pieces()) {
            if (piece.boundingBox().isInside(pos)) {
                return piece.element() instanceof VariantSinglePoolElement variant
                        ? variant.templateLocation().getPath()
                        : piece.element().toString();
            }
        }
        return "no piece";
    }

    private static @NotNull List<BlockPos> entranceLanternPositions(
            final @NotNull IDungeonHandle handle, final @NotNull ServerLevel level) {
        final StagedDungeonLayout layout =
                StagedDungeonGenerationManager.layout(level, handle.id()).orElseThrow();
        final List<BlockPos> positions = new ArrayList<>();
        for (final StagedDungeonPieceSpec piece : layout.pieces()) {
            if (!(piece.element() instanceof VariantSinglePoolElement variant)
                    || !variant.templateLocation().getPath().startsWith("dungeon/entrance/")) {
                continue;
            }
            final BoundingBox entrance = piece.boundingBox();
            for (final BlockPos pos :
                    BlockPos.betweenClosed(
                            entrance.minX(),
                            entrance.minY(),
                            entrance.minZ(),
                            entrance.maxX(),
                            entrance.maxY(),
                            entrance.maxZ())) {
                if (isLantern(level.getBlockState(pos))) {
                    positions.add(pos.immutable());
                }
            }
        }
        return positions;
    }

    private static @NotNull List<BlockPos> furnishingPositions(
            final @NotNull IDungeonHandle handle, final @NotNull ServerLevel level) {
        final BoundingBox box = handle.bounds();
        final List<BoundingBox> pieces =
                StagedDungeonGenerationManager.layout(level, handle.id())
                        .orElseThrow()
                        .pieces()
                        .stream()
                        .map(StagedDungeonPieceSpec::boundingBox)
                        .toList();
        final List<BlockPos> positions = new ArrayList<>();
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (pieces.stream().noneMatch(piece -> piece.isInside(pos))) {
                continue;
            }
            final BlockState state = level.getBlockState(pos);
            if (isBookshelf(state)
                    || isLapis(state)
                    || isLantern(state)
                    || isCampfire(state)
                    || isCauldron(state)
                    || isMineralPile(state)) {
                positions.add(pos.immutable());
            }
        }
        return positions;
    }

    private static boolean hasEveryLootRoom(final @NotNull IDungeonPlan plan) {
        final Set<String> kinds = new HashSet<>();
        for (final StagedDungeonPieceSpec piece : ((CompiledPlan) plan).layout().pieces()) {
            if (piece.element() instanceof VariantSinglePoolElement variant) {
                final String path = variant.templateLocation().getPath();
                if (path.startsWith("dungeon/hallway/loot/")) {
                    kinds.add(path);
                }
            }
        }
        return kinds.containsAll(
                List.of(
                        "dungeon/hallway/loot/large",
                        "dungeon/hallway/loot/medium",
                        "dungeon/hallway/loot/small"));
    }

    private static boolean isBookshelf(final @NotNull BlockState state) {
        return state.is(Blocks.BOOKSHELF) || state.is(Blocks.CHISELED_BOOKSHELF);
    }

    private static boolean isLapis(final @NotNull BlockState state) {
        return state.is(Blocks.LAPIS_BLOCK)
                || state.is(Blocks.LAPIS_ORE)
                || state.is(Blocks.DEEPSLATE_LAPIS_ORE);
    }

    private static boolean isLantern(final @NotNull BlockState state) {
        return state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN);
    }

    private static boolean isCampfire(final @NotNull BlockState state) {
        return state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE);
    }

    private static boolean isCauldron(final @NotNull BlockState state) {
        return state.is(Blocks.CAULDRON)
                || state.is(Blocks.WATER_CAULDRON)
                || state.is(Blocks.LAVA_CAULDRON)
                || state.is(Blocks.POWDER_SNOW_CAULDRON);
    }

    private static boolean isMineralPile(final @NotNull BlockState state) {
        return isGoldPile(state) || isIronPile(state) || isCopperPile(state) || isLapis(state);
    }

    private static boolean isGoldPile(final @NotNull BlockState state) {
        return state.is(Blocks.GOLD_BLOCK)
                || state.is(Blocks.RAW_GOLD_BLOCK)
                || state.is(Blocks.GOLD_ORE)
                || state.is(Blocks.DEEPSLATE_GOLD_ORE);
    }

    private static boolean isIronPile(final @NotNull BlockState state) {
        return state.is(Blocks.IRON_BLOCK)
                || state.is(Blocks.RAW_IRON_BLOCK)
                || state.is(Blocks.IRON_ORE)
                || state.is(Blocks.DEEPSLATE_IRON_ORE);
    }

    private static boolean isCopperPile(final @NotNull BlockState state) {
        return Blocks.COPPER_BLOCK.asList().contains(state.getBlock())
                || state.is(Blocks.RAW_COPPER_BLOCK)
                || state.is(Blocks.COPPER_ORE)
                || state.is(Blocks.DEEPSLATE_COPPER_ORE);
    }

    private static @NotNull List<BoundingBox> sealedRoomBoxes(
            final @NotNull ServerLevel level, final @NotNull IDungeonHandle handle) {
        final List<BoundingBox> boxes = new ArrayList<>();
        final StagedDungeonLayout layout =
                StagedDungeonGenerationManager.layout(level, handle.id()).orElseThrow();
        for (final StagedDungeonPieceSpec piece : layout.pieces()) {
            if (!(piece.element() instanceof VariantSinglePoolElement variant)) {
                continue;
            }
            final Identifier template = variant.templateLocation();
            if (DungeonPuzzleRooms.isPuzzle(template)
                    || template.equals(DungeonProgressionRooms.BOSS_ROOM)
                    || template.equals(DungeonProgressionRooms.BOSS_KEY_VAULT)
                    || template.equals(DungeonProgressionRooms.MINIBOSS_ROOM)) {
                boxes.add(piece.boundingBox());
            }
        }
        return boxes;
    }

    private static @NotNull IDungeonHandle holdAndBuild(
            final @NotNull ServerLevel level,
            final @NotNull IDungeonPlan plan,
            final @NotNull BlockPos origin,
            final @NotNull BuildOptions options) {
        StagedJobGameTests.holdChunks(
                level, plan.bounds().moved(origin.getX(), origin.getY(), origin.getZ()));
        return ProceduralDungeonApi.build(level, plan, origin, options);
    }

    private static @NotNull GameTestSequence startBuildSequence(
            final @NotNull GameTestHelper helper,
            final @NotNull IDungeonPlan plan,
            final @NotNull BlockPos origin,
            final @NotNull BuildOptions options,
            final @NotNull IDungeonHandle[] built,
            final @NotNull String message) {
        final ServerLevel level = helper.getLevel();
        return helper.startSequence()
                .thenExecute(() -> built[0] = holdAndBuild(level, plan, origin, options))
                .thenWaitUntil(() -> advanceUntilComplete(helper, level, built[0], message));
    }

    private static void advanceUntilComplete(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull IDungeonHandle handle,
            final @NotNull String message) {
        final long start = System.nanoTime();
        final long spent = handle.advance(ADVANCE_BUDGET_NANOS);
        if (!handle.complete()) {
            final long rest = TICK_NANOS - (System.nanoTime() - start);
            if (rest > 0) {
                LockSupport.parkNanos(rest);
            }
        }
        helper.assertTrue(
                handle.complete(),
                "%s: %s, %d/%d pieces, %.1f ms of %.1f ms spent this tick, %d chunks held%s"
                        .formatted(
                                message,
                                handle.state(),
                                handle.placedPieces(),
                                handle.totalPieces(),
                                spent / 1_000_000.0,
                                ADVANCE_BUDGET_NANOS / 1_000_000.0,
                                StagedDungeonGenerationManager.heldChunks(level, handle.id()),
                                handle.failure()
                                        .map(failure -> ", failure: " + failure)
                                        .orElse("")));
    }

    private static @NotNull ItemStack takeBossKey(
            final @NotNull ServerLevel level, final @NotNull BlockPos door) {
        final DungeonLockSaveData data = level.getDataStorage().get(DungeonLockSaveData.TYPE);
        final DungeonLockSaveData.BossKey record =
                data.bossKeys().stream()
                        .filter(key -> key.door() == door.asLong())
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("The boss door must have a key"));
        final Container vault = (Container) level.getBlockEntity(BlockPos.of(record.vault()));
        for (int slot = 0; slot < vault.getContainerSize(); slot++) {
            if (EnumDungeonKeyType.BOSS.matches(vault.getItem(slot))) {
                return vault.removeItemNoUpdate(slot);
            }
        }
        throw new AssertionError("The boss key vault must hold the key");
    }

    private static @Nullable Mob boss(
            final @NotNull ServerLevel level, final @NotNull BoundingBox bounds) {
        return level
                .getEntitiesOfClass(
                        Mob.class,
                        AABB.of(bounds),
                        mob ->
                                EnumDungeonGuardian.of(mob)
                                                .map(EnumDungeonGuardian::boss)
                                                .orElse(false)
                                        && !mob.isRemoved())
                .stream()
                .findFirst()
                .orElse(null);
    }

    private static boolean holdsAPuzzleRoom(final @NotNull IDungeonPlan plan) {
        return ((CompiledPlan) plan)
                .layout().pieces().stream()
                        .anyMatch(
                                piece ->
                                        piece.element() instanceof VariantSinglePoolElement variant
                                                && DungeonPuzzleRooms.isPuzzle(
                                                        variant.templateLocation()));
    }

    private static @NotNull List<String> describe(final @NotNull IDungeonPlan plan) {
        final List<String> pieces = new ArrayList<>();
        for (final StagedDungeonPieceSpec piece : ((CompiledPlan) plan).layout().pieces()) {
            pieces.add(
                    piece.element()
                            + "@"
                            + piece.position().toShortString()
                            + "/"
                            + piece.rotation());
        }
        return pieces;
    }

    private static final class Recorder implements IDungeonListener {
        private final @NotNull Map<UUID, Integer> progress = new ConcurrentHashMap<>();
        private final @NotNull List<UUID> completed = new ArrayList<>();
        private final @NotNull List<UUID> cancelled = new ArrayList<>();
        private final @NotNull List<UUID> unlocked = new ArrayList<>();
        private final @NotNull List<UUID> bossSpawns = new ArrayList<>();
        private final @NotNull List<String> keysDestroyed = new ArrayList<>();
        private boolean listening;

        void listen() {
            if (!this.listening) {
                this.listening = true;
                ProceduralDungeonApi.listen(this);
            }
        }

        @Override
        public void progressed(
                final @NotNull IDungeonHandle dungeon,
                final int placedPieces,
                final int totalPieces) {
            this.progress.put(dungeon.id(), placedPieces);
        }

        @Override
        public void completed(final @NotNull IDungeonHandle dungeon) {
            this.completed.add(dungeon.id());
        }

        @Override
        public void cancelled(final @NotNull IDungeonHandle dungeon) {
            this.cancelled.add(dungeon.id());
        }

        @Override
        public void guardianSpawned(
                final @NotNull IDungeonHandle dungeon,
                final @NotNull Mob guardian,
                final boolean boss) {
            if (boss) {
                this.bossSpawns.add(dungeon.id());
            }
        }

        @Override
        public void unlocked(
                final @NotNull IDungeonHandle dungeon,
                final @NotNull ServerPlayer player,
                final @NotNull String key,
                final @NotNull BlockPos pos) {
            this.unlocked.add(dungeon.id());
        }

        @Override
        public void keyDestroyed(final @NotNull IDungeonHandle dungeon, final @NotNull String key) {
            this.keysDestroyed.add(dungeon.id() + " " + key);
        }
    }
}

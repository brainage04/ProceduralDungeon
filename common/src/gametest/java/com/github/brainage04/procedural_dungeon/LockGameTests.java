package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.command.GenerateDungeonCommand;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.guardian.EnumDungeonGuardian;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlan;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockSaveData;
import com.github.brainage04.procedural_dungeon.lock.EnumDungeonKeyType;
import com.github.brainage04.procedural_dungeon.lock.PuzzleWrongAnswers;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonChunkLedger;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonProgressionRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongConsumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * Lock, protection and encounter tests. They drive the same entry points a real player reaches (the
 * server's right-click and block-break paths, hoppers, pistons, fluids, explosions, entity
 * removal), so a hook that lets an action through fails here.
 */
public final class LockGameTests {
    private static final @NotNull ResourceKey<LootTable> CHEST_LOOT =
            ResourceKey.create(
                    Registries.LOOT_TABLE,
                    ProceduralDungeon.of("hallway_end/key_source/cobblestone/tier_1"));
    // Dungeons for these tests are built far from the test grid, each in its own area. The test
    // world is kept between
    // runs and lock records persist with it, so every run builds somewhere new.
    private static final int RUN_X = -40960 - 1024 * new Random().nextInt(4096);
    private static final @NotNull AtomicInteger SLOTS = new AtomicInteger();

    private LockGameTests() {}

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "locked_chests_stay_shut_through_the_loader_use_hook",
                        LockGameTests::lockedChestsStayShutThroughTheLoaderUseHook),
                new DungeonGameTestSuite.TestCase(
                        "sealed_boss_rooms_resist_digging_and_keep_their_door",
                        LockGameTests::sealedBossRoomsResistDiggingAndKeepTheirDoor),
                new DungeonGameTestSuite.TestCase(
                        "pistons_fluids_and_blasts_cannot_open_a_sealed_room",
                        LockGameTests::pistonsFluidsAndBlastsCannotOpenASealedRoom),
                new DungeonGameTestSuite.TestCase(
                        "puzzle_machinery_resists_digging_until_solved",
                        LockGameTests::puzzleMachineryResistsDiggingUntilSolved),
                new DungeonGameTestSuite.TestCase(
                        "puzzle_watcher_leaves_the_neighbour_chunk_unloaded",
                        LockGameTests::puzzleWatcherLeavesTheNeighbourChunkUnloaded),
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_leaves_the_mechanism_chunk_unloaded",
                        LockGameTests::puzzleWrongAnswerLeavesTheMechanismChunkUnloaded),
                new DungeonGameTestSuite.TestCase(
                        "hoppers_and_joined_chests_cannot_drain_locked_chests",
                        LockGameTests::hoppersAndJoinedChestsCannotDrainLockedChests),
                new DungeonGameTestSuite.TestCase(
                        "broken_key_chests_lose_explosion_protection",
                        LockGameTests::brokenKeyChestsLoseExplosionProtection),
                new DungeonGameTestSuite.TestCase(
                        "lock_reads_do_not_create_lock_data",
                        LockGameTests::lockReadsDoNotCreateLockData),
                new DungeonGameTestSuite.TestCase(
                        "lock_data_is_versioned_and_round_trips",
                        LockGameTests::lockDataIsVersionedAndRoundTrips),
                new DungeonGameTestSuite.TestCase(
                        "lock_plans_apply_by_chunk", LockGameTests::lockPlansApplyByChunk),
                new DungeonGameTestSuite.TestCase(
                        "boss_loot_waits_for_the_guardian",
                        LockGameTests::bossLootWaitsForTheGuardian),
                new DungeonGameTestSuite.TestCase(
                        "boss_key_burnt_in_lava_is_reissued_and_retired",
                        LockGameTests::bossKeyBurntInLavaIsReissuedAndRetired),
                new DungeonGameTestSuite.TestCase(
                        "stored_and_moved_boss_keys_are_not_reissued",
                        LockGameTests::storedAndMovedBossKeysAreNotReissued),
                new DungeonGameTestSuite.TestCase(
                        "cleared_and_creative_deleted_boss_keys_are_reissued",
                        LockGameTests::clearedAndCreativeDeletedBossKeysAreReissued),
                new DungeonGameTestSuite.TestCase(
                        "operators_can_reissue_a_lost_boss_key",
                        LockGameTests::operatorsCanReissueALostBossKey),
                new DungeonGameTestSuite.TestCase(
                        "door_locks_follow_their_chunk_not_the_lock_index",
                        LockGameTests::doorLocksFollowTheirChunkNotTheLockIndex));
    }

    /**
     * A right-click goes through {@code ServerPlayerGameMode.useItemOn}, which fires the loader's
     * use hook (Fabric's {@code UseBlockCallback}, NeoForge's {@code RightClickBlock}). A refused
     * lock must keep vanilla from opening it.
     */
    public static void lockedChestsStayShutThroughTheLoaderUseHook(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos rusted = helper.absolutePos(new BlockPos(1, 1, 1));
        final BlockPos puzzle = helper.absolutePos(new BlockPos(3, 1, 1));
        for (final BlockPos pos : List.of(rusted, puzzle)) {
            level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
            ((ChestBlockEntity) level.getBlockEntity(pos)).setLootTable(CHEST_LOOT, 1L);
        }
        DungeonLockManager.applyPlanForPiece(
                level,
                plan(List.of(rusted.asLong()), List.of(), List.of()),
                new BoundingBox(rusted));
        // No mechanism repeater sits under this chest, so its puzzle can never read as solved.
        DungeonLockManager.lockPuzzleChest(level, puzzle);

        final ServerPlayer player = survivalPlayer(helper);
        try {
            for (final BlockPos pos : List.of(rusted, puzzle)) {
                rightClick(player, level, pos);
                helper.assertTrue(
                        player.containerMenu == player.inventoryMenu,
                        "A refused lock must not open the chest at " + pos.toShortString());
                helper.assertTrue(
                        ((ChestBlockEntity) level.getBlockEntity(pos)).getLootTable() != null,
                        "A refused lock must leave the chest's loot unrolled at "
                                + pos.toShortString());
            }
            helper.assertTrue(
                    DungeonLockManager.isPuzzleLocked(level, puzzle),
                    "The puzzle chest must stay locked");

            player.getInventory().setItem(0, EnumDungeonKeyType.RUSTED.createStack());
            rightClick(player, level, rusted);
            helper.assertTrue(
                    player.containerMenu instanceof ChestMenu,
                    "The matching key must open the chest through the same hook");
        } finally {
            remove(player);
        }
        helper.succeed();
    }

    /**
     * P05: a survival player cannot mine into a locked boss room, nor under its door; and a door
     * losing its support by any other means stays standing while locked.
     */
    public static void sealedBossRoomsResistDiggingAndKeepTheirDoor(
            final @NotNull GameTestHelper helper) {
        final PlacedBoss boss = placeBoss(helper);
        final ServerLevel level = boss.level();
        final ServerPlayer player = survivalPlayer(helper);
        try {
            final BlockPos wall = boss.walls().getFirst();
            final BlockState wallState = level.getBlockState(wall);
            player.gameMode.destroyBlock(wall);
            helper.assertTrue(
                    level.getBlockState(wall).equals(wallState),
                    "A survival player must not mine a sealed boss room's wall at "
                            + wall.toShortString());

            final BlockPos support = boss.door().below();
            final BlockState supportState = level.getBlockState(support);
            player.gameMode.destroyBlock(support);
            helper.assertTrue(
                    level.getBlockState(support).equals(supportState),
                    "A survival player must not mine the block under a locked door");

            level.setBlock(support, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(
                    level.getBlockState(boss.door()).is(Blocks.IRON_DOOR)
                            && level.getBlockState(boss.door().above()).is(Blocks.IRON_DOOR),
                    "A locked door must keep standing when its support goes");
        } finally {
            remove(player);
            boss.release();
        }
        helper.succeed();
    }

    /**
     * P05: a piston outside a sealed room cannot push its wall, water outside cannot flow through a
     * gap, and a blast outside cannot break the wall.
     */
    public static void pistonsFluidsAndBlastsCannotOpenASealedRoom(
            final @NotNull GameTestHelper helper) {
        final PlacedBoss boss = placeBoss(helper);
        final ServerLevel level = boss.level();
        final List<BlockPos> walls = boss.walls();
        final BlockPos pushed = walls.getFirst();
        final BlockPos flooded = walls.get(walls.size() / 2);
        final BlockPos blasted = walls.getLast();
        final BlockState pushedState = level.getBlockState(pushed);
        final BlockState blastedState = level.getBlockState(blasted);

        final Direction inward = boss.inward(pushed);
        final BlockPos piston = pushed.relative(inward.getOpposite());
        level.setBlock(
                piston,
                Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, inward),
                3);
        level.setBlock(
                piston.relative(inward.getOpposite()),
                Blocks.REDSTONE_BLOCK.defaultBlockState(),
                3);

        // A gap made some other way must still not let water in from outside.
        level.setBlock(flooded, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(
                flooded.relative(boss.inward(flooded).getOpposite()),
                Blocks.WATER.defaultBlockState(),
                3);

        final BlockPos blast = blasted.relative(boss.inward(blasted).getOpposite());
        level.setBlock(blast, Blocks.AIR.defaultBlockState(), 3);
        level.explode(
                null,
                blast.getX() + 0.5,
                blast.getY() + 0.5,
                blast.getZ() + 0.5,
                4.0F,
                Level.ExplosionInteraction.TNT);

        helper.runAfterDelay(
                20,
                () -> {
                    try {
                        helper.assertTrue(
                                level.getBlockState(pushed).equals(pushedState),
                                "A piston outside must not push a sealed room's wall");
                        helper.assertTrue(
                                level.getFluidState(flooded).isEmpty(),
                                "Water outside must not flow into a sealed room");
                        helper.assertTrue(
                                level.getBlockState(blasted).equals(blastedState),
                                "A blast outside must not break a sealed room's wall");
                    } finally {
                        boss.release();
                    }
                    helper.succeed();
                });
    }

    /**
     * P05: a machine puzzle's room, mechanism included, cannot be mined while its chest is held
     * shut.
     */
    public static void puzzleMachineryResistsDiggingUntilSolved(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final ResourceKey<StructureTemplatePool> poolKey =
                RegistryKeyUtils.create(
                        Registries.TEMPLATE_POOL,
                        RegistryKeyUtils.getKeyString(
                                        EnumDungeonTheme.SCULK, EnumDungeonTier.TIER_1)
                                + "/hallway/room");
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
                                                && variant.templateLocation()
                                                        .equals(
                                                                DungeonPuzzleRooms.EnumPuzzle
                                                                        .TARGETS
                                                                        .template()))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        helper.assertionException(
                                                Component.literal(
                                                        "The sculk room pool must offer the targets puzzle")));
        final BlockPos origin = nextOrigin(100);
        final BoundingBox box =
                element.getBoundingBox(level.getStructureTemplateManager(), origin, Rotation.NONE);
        forceChunks(level, box, true);
        final ServerPlayer player = survivalPlayer(helper);
        try {
            element.place(
                    level.getStructureTemplateManager(),
                    level,
                    level.structureManager(),
                    level.getChunkSource().getGenerator(),
                    origin,
                    origin,
                    Rotation.NONE,
                    box,
                    RandomSource.create(0),
                    LiquidSettings.IGNORE_WATERLOGGING,
                    false);
            // Settle the room and let the chunk tick before reading it, exactly as production
            // does and as a player arrives: a read on the placing tick can see the terrain before
            // the piece's own blocks are there, which is what failed this test once as "read air
            // under the targets chest on tick 0".
            DungeonPuzzleRooms.finishPlacement(level, box);
            helper.runAfterDelay(
                    20,
                    () -> {
                        try {
                            final BlockPos chest = chestIn(level, box);
                            helper.assertTrue(
                                    DungeonLockManager.isPuzzleLocked(level, chest),
                                    "The targets puzzle must hold its chest shut");
                            final BlockPos signal = chest.below();
                            final BlockState signalState = level.getBlockState(signal);
                            helper.assertTrue(
                                    !signalState.isAir(),
                                    "The targets puzzle's chest must stand on its mechanism");
                            player.gameMode.destroyBlock(signal);
                            helper.assertTrue(
                                    level.getBlockState(signal).equals(signalState),
                                    "A survival player must not mine an unsolved puzzle's"
                                            + " mechanism");
                        } finally {
                            remove(player);
                            forceChunks(level, box, false);
                        }
                        helper.succeed();
                    });
            return;
        } catch (RuntimeException | Error failed) {
            remove(player);
            forceChunks(level, box, false);
            throw failed;
        }
    }

    /**
     * The solve watcher runs every server tick, so it must never load a chunk to read a mechanism
     * cell. A puzzle chest on a chunk's edge has a mechanism cell in the next chunk, and a loading
     * read there adds vanilla's one-tick {@code TicketType.UNKNOWN} (ServerChunkCache.java:235)
     * again every tick, so that chunk can never fall back below FULL. The chest's own chunk is held
     * at FULL here by a loading ticket, which leaves the neighbour one level short of FULL, as a
     * chunk at the edge of a player's view distance is: the neighbour must stay short of FULL while
     * the watcher runs, and the room must still read as solved once its mechanism is powered.
     */
    public static void puzzleWatcherLeavesTheNeighbourChunkUnloaded(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos slot = nextOrigin(100);
        final int chunkX = slot.getX() >> 4;
        final int chunkZ = slot.getZ() >> 4;
        // The chest sits on the chunk's east edge, so the cell east of its mechanism is in the
        // next chunk, and the repeater, which outputs east into the block under the chest, is in
        // the chest's own.
        final BlockPos chest = new BlockPos((chunkX << 4) + 15, 100, (chunkZ << 4) + 8);
        final BlockPos signal = chest.below();
        final BlockPos repeater = signal.west();
        final ChunkPos own = new ChunkPos(chunkX, chunkZ);
        final ChunkPos neighbour = new ChunkPos(chunkX + 1, chunkZ);
        final BoundingBox box = BoundingBox.fromCorners(chest, chest);
        // Radius 0 holds the chest's own chunk at FULL and leaves the next one short of it.
        level.getChunkSource().addTicketWithRadius(TicketType.PLAYER_LOADING, own, 0);
        try {
            // The edge blocks are placed with UPDATE_CLIENTS only: a neighbour update there reads
            // the next chunk and loads it, which is the watcher's own fault to prove, not the
            // test's.
            level.setBlock(signal.below(), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(repeater.below(), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(signal, Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(
                    repeater,
                    Blocks.REPEATER
                            .defaultBlockState()
                            .setValue(RepeaterBlock.FACING, Direction.WEST),
                    2);
            level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 2);
            ((ChestBlockEntity) level.getBlockEntity(chest)).setLootTable(CHEST_LOOT, 1L);
            DungeonLockManager.lockPuzzleChest(level, chest);
            helper.assertTrue(
                    DungeonLockManager.isPuzzleLocked(level, chest),
                    "The chest at the chunk edge must be a locked puzzle chest");
            helper.assertTrue(
                    level.getChunkSource().hasChunk(chunkX, chunkZ),
                    "The chest's own chunk must be loaded, or the watcher skips the chest");
            // The chest's chunk is held at FULL, not BLOCK_TICKING, so a repeater there never
            // runs its scheduled tick: set the powered state the circuit would leave it in.
            level.setBlock(
                    repeater,
                    level.getBlockState(repeater).setValue(RepeaterBlock.POWERED, true),
                    2);
            helper.runAfterDelay(
                    4,
                    () -> awaitNeighbourShortOfFull(helper, level, own, neighbour, chest, box, 40));
        } catch (RuntimeException | Error failed) {
            DungeonLockManager.forget(level, box);
            level.getChunkSource().removeTicketWithRadius(TicketType.PLAYER_LOADING, own, 0);
            throw failed;
        }
    }

    /**
     * Requires {@code neighbour}, the chunk beside the locked puzzle chest at {@code chest}, to
     * stay short of FULL for {@code ticksLeft} ticks while the solve watcher runs, then checks the
     * room still reads as solved and releases the test's own records.
     */
    private static void awaitNeighbourShortOfFull(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull ChunkPos own,
            final @NotNull ChunkPos neighbour,
            final @NotNull BlockPos chest,
            final @NotNull BoundingBox box,
            final int ticksLeft) {
        helper.assertTrue(
                !level.getChunkSource().hasChunk(neighbour.x(), neighbour.z()),
                "The chunk "
                        + neighbour
                        + " beside a locked puzzle chest reached FULL: the solve watcher loads it"
                        + " every tick");
        if (ticksLeft > 0) {
            helper.runAfterDelay(
                    1,
                    () ->
                            awaitNeighbourShortOfFull(
                                    helper, level, own, neighbour, chest, box, ticksLeft - 1));
            return;
        }
        try {
            helper.assertTrue(
                    DungeonPuzzleRooms.isSolved(level, chest),
                    "A powered mechanism must still read as solved");
        } finally {
            DungeonLockManager.forget(level, box);
            level.getChunkSource().removeTicketWithRadius(TicketType.PLAYER_LOADING, own, 0);
        }
        helper.succeed();
    }

    /**
     * The wrong-answer tick runs every server tick too (PuzzleWrongAnswers.java:187), and it used
     * the same loading read for every room whose submit button is loaded. A job room's button and
     * its chest's mechanism can sit in different chunks, so the button can be loaded while the
     * mechanism's chunk is not. The button here is held loaded by a ticket at radius 0, which
     * leaves the neighbour one level short of FULL, and the room's chest sits on the button's chunk
     * edge with its mechanism reaching into the next chunk: that chunk must stay short of FULL, and
     * the room must not be judged at all while its mechanism is unreadable.
     */
    public static void puzzleWrongAnswerLeavesTheMechanismChunkUnloaded(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos slot = nextOrigin(100);
        final int chunkX = slot.getX() >> 4;
        final int chunkZ = slot.getZ() >> 4;
        // The button stands in the room's own chunk; the chest sits on that chunk's east edge, so
        // a mechanism cell is in the next chunk.
        final BlockPos submit = new BlockPos((chunkX << 4) + 3, 100, (chunkZ << 4) + 8);
        final BlockPos chest = new BlockPos((chunkX << 4) + 15, 100, (chunkZ << 4) + 8);
        final BoundingBox box = BoundingBox.fromCorners(submit, chest);
        final ChunkPos own = new ChunkPos(chunkX, chunkZ);
        final ChunkPos neighbour = new ChunkPos(chunkX + 1, chunkZ);
        level.getChunkSource().addTicketWithRadius(TicketType.PLAYER_LOADING, own, 0);
        try {
            placeEdgeMechanism(level, submit, chest);
            DungeonLockManager.protectPuzzleRoom(
                    level, box, chest, 1, EnumDungeonTheme.SCULK.getSerializedName(), submit);
            helper.assertTrue(
                    DungeonLockManager.isPuzzleLocked(level, chest),
                    "The chest at the chunk edge must be a locked puzzle chest");
            helper.assertTrue(
                    level.getChunkSource().hasChunk(chunkX, chunkZ),
                    "The room's own chunk must be loaded, or the room is skipped anyway");
            // The mechanism stays unpowered, so a room that IS judged answers wrong and sends its
            // wave. The press is recorded while the neighbour is still FULL, and the neighbour
            // then falls below FULL: from that tick the room's mechanism is unreadable, and the
            // press must be dropped rather than judged.
            press(level, submit);
            awaitMechanismChunkUntouched(
                    helper, level, own, neighbour, chest, box, PuzzleWrongAnswers.JUDGE_TICKS + 20);
        } catch (RuntimeException | Error failed) {
            DungeonLockManager.forget(level, box);
            level.getChunkSource().removeTicketWithRadius(TicketType.PLAYER_LOADING, own, 0);
            throw failed;
        }
    }

    /**
     * Waits for {@code neighbour}, the chunk the chest's mechanism reaches into, to fall below
     * FULL, then requires it to stay below FULL for the rest of the judge time and the room to send
     * no wave, and releases the test's own records.
     */
    private static void awaitMechanismChunkUntouched(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull ChunkPos own,
            final @NotNull ChunkPos neighbour,
            final @NotNull BlockPos chest,
            final @NotNull BoundingBox box,
            final int ticksLeft) {
        if (level.getChunkSource().hasChunk(neighbour.x(), neighbour.z())) {
            helper.assertTrue(
                    ticksLeft > 0,
                    "The chunk the chest's mechanism reaches into never fell below FULL: the"
                            + " wrong-answer tick loads it every tick, so a room whose button is loaded"
                            + " pins it");
            helper.runAfterDelay(
                    1,
                    () ->
                            awaitMechanismChunkUntouched(
                                    helper, level, own, neighbour, chest, box, ticksLeft - 1));
            return;
        }
        awaitNoWave(helper, level, own, neighbour, chest, box, PuzzleWrongAnswers.JUDGE_TICKS + 20);
    }

    /**
     * Requires {@code neighbour} to stay below FULL and the room to send no wave for {@code
     * ticksLeft} ticks, then releases the test's own records.
     */
    private static void awaitNoWave(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull ChunkPos own,
            final @NotNull ChunkPos neighbour,
            final @NotNull BlockPos chest,
            final @NotNull BoundingBox box,
            final int ticksLeft) {
        helper.assertTrue(
                !level.getChunkSource().hasChunk(neighbour.x(), neighbour.z()),
                "The chunk the chest's mechanism reaches into reached FULL again: the"
                        + " wrong-answer tick loads it");
        helper.assertTrue(
                waveMobs(level, box).isEmpty(),
                "A room whose mechanism chunk is unloaded must not be judged: "
                        + waveMobs(level, box).size()
                        + " wave mobs");
        if (ticksLeft > 0) {
            helper.runAfterDelay(
                    1, () -> awaitNoWave(helper, level, own, neighbour, chest, box, ticksLeft - 1));
            return;
        }
        try {
            helper.assertTrue(
                    DungeonLockManager.isPuzzleLocked(level, chest),
                    "An unreadable mechanism must not open the chest");
        } finally {
            DungeonLockManager.forget(level, box);
            level.getChunkSource().removeTicketWithRadius(TicketType.PLAYER_LOADING, own, 0);
        }
        helper.succeed();
    }

    /** The wrong-answer wave mobs inside {@code box}. */
    private static @NotNull List<Mob> waveMobs(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        return level.getEntitiesOfClass(
                Mob.class,
                new AABB(
                        box.minX(),
                        box.minY(),
                        box.minZ(),
                        box.maxX() + 1,
                        box.maxY() + 1,
                        box.maxZ() + 1),
                mob -> mob.entityTags().contains(PuzzleWrongAnswers.TAG));
    }

    /** Presses the submit button at {@code submit} the way a player does. */
    private static void press(final @NotNull ServerLevel level, final @NotNull BlockPos submit) {
        level.getBlockState(submit)
                .useWithoutItem(
                        level,
                        null,
                        new BlockHitResult(Vec3.atCenterOf(submit), Direction.UP, submit, false));
    }

    /**
     * Builds a room's furniture at the chunk edge: the submit button, the chest on the edge, and
     * its mechanism with the repeater in the chest's own chunk. Nothing is placed in the next
     * chunk, and every placement is a client update only, so no neighbour update loads it.
     */
    private static void placeEdgeMechanism(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos submit,
            final @NotNull BlockPos chest) {
        final BlockPos signal = chest.below();
        final BlockPos repeater = signal.west();
        level.setBlock(submit, DungeonPuzzleRooms.SUBMIT_BUTTON.defaultBlockState(), 2);
        level.setBlock(signal.below(), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(repeater.below(), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(signal, Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(
                repeater,
                Blocks.REPEATER.defaultBlockState().setValue(RepeaterBlock.FACING, Direction.WEST),
                2);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 2);
        ((ChestBlockEntity) level.getBlockEntity(chest)).setLootTable(CHEST_LOOT, 1L);
        DungeonLockManager.lockPuzzleChest(level, chest);
    }

    /** The reward chest a placed puzzle room holds. */
    private static @NotNull BlockPos chestIn(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockState(pos).getBlock() instanceof ChestBlock) {
                return pos.immutable();
            }
        }
        throw new AssertionError("The placed puzzle room holds no reward chest");
    }

    /**
     * P05: a hopper under a locked chest pulls nothing (and does not roll its loot), and a chest
     * placed beside a locked chest does not open the locked half.
     */
    public static void hoppersAndJoinedChestsCannotDrainLockedChests(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos locked = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlock(
                locked.below(),
                Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN),
                3);
        level.setBlock(
                locked,
                Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH),
                3);
        ((ChestBlockEntity) level.getBlockEntity(locked)).setLootTable(CHEST_LOOT, 1L);
        DungeonLockManager.applyPlanForPiece(
                level,
                plan(List.of(locked.asLong()), List.of(), List.of()),
                new BoundingBox(locked));

        final BlockPos joined = locked.east();
        level.setBlock(
                locked, level.getBlockState(locked).setValue(ChestBlock.TYPE, ChestType.LEFT), 3);
        level.setBlock(
                joined,
                Blocks.CHEST
                        .defaultBlockState()
                        .setValue(ChestBlock.FACING, Direction.NORTH)
                        .setValue(ChestBlock.TYPE, ChestType.RIGHT),
                3);
        level.setBlock(
                joined.below(),
                Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN),
                3);
        final ServerPlayer player = survivalPlayer(helper);
        rightClick(player, level, joined);
        final boolean joinedOpened = player.containerMenu != player.inventoryMenu;
        remove(player);

        helper.runAfterDelay(
                40,
                () -> {
                    helper.assertTrue(
                            !joinedOpened,
                            "A chest joined to a locked chest must not open the pair");
                    helper.assertTrue(
                            ((ChestBlockEntity) level.getBlockEntity(locked)).getLootTable()
                                    != null,
                            "A hopper must not roll a locked chest's loot");
                    for (final BlockPos hopper : List.of(locked.below(), joined.below())) {
                        helper.assertTrue(
                                ((HopperBlockEntity) level.getBlockEntity(hopper)).isEmpty(),
                                "A hopper must not pull from a locked chest or its joined half at "
                                        + hopper.toShortString());
                    }
                    helper.succeed();
                });
    }

    /** P07: once a key chest is broken, its position is no longer protected from explosions. */
    public static void brokenKeyChestsLoseExplosionProtection(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos keyChest = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlock(keyChest, Blocks.CHEST.defaultBlockState(), 3);
        DungeonLockManager.applyPlanForPiece(
                level,
                plan(
                        List.of(),
                        List.of(
                                new DungeonLockPlan.KeySource(
                                        keyChest.asLong(), CHEST_LOOT.identifier())),
                        List.of()),
                new BoundingBox(keyChest));
        helper.assertTrue(
                DungeonLockManager.isExplosionProtected(level, keyChest),
                "A key chest must resist explosions");

        final ServerPlayer player = survivalPlayer(helper);
        try {
            player.gameMode.destroyBlock(keyChest);
        } finally {
            remove(player);
        }
        helper.assertTrue(
                level.getBlockState(keyChest).isAir(), "A key chest can be broken by hand");
        level.setBlock(keyChest, Blocks.STONE.defaultBlockState(), 3);
        level.explode(
                null,
                keyChest.getX() + 0.5,
                keyChest.getY() + 1.5,
                keyChest.getZ() + 0.5,
                4.0F,
                Level.ExplosionInteraction.TNT);
        helper.assertTrue(
                level.getBlockState(keyChest).isAir(),
                "A block placed where a key chest stood must not inherit its protection");
        helper.succeed();
    }

    /**
     * P08: lock queries in a dimension that never held a dungeon must not create (and dirty) lock
     * data there.
     */
    public static void lockReadsDoNotCreateLockData(final @NotNull GameTestHelper helper) {
        final ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        final boolean existed = nether.getDataStorage().get(DungeonLockSaveData.TYPE) != null;
        final BlockPos pos = new BlockPos(0, 64, 0);
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        DungeonLockManager.isDoorLocked(nether, pos);
        DungeonLockManager.isExplosionProtected(nether, pos);
        DungeonLockManager.isPuzzleLocked(nether, pos);
        DungeonLockManager.canBreak(player, nether, pos);
        DungeonLockManager.useBlock(player, nether, pos);
        // A world that already holds Nether lock data cannot show the difference.
        helper.assertTrue(
                existed || nether.getDataStorage().get(DungeonLockSaveData.TYPE) == null,
                "Reading locks must not create lock data in a dimension without dungeons");
        helper.succeed();
    }

    /**
     * P09: lock data carries PD's own format version under a neutral datafix type, and its locks
     * survive a save and a load.
     */
    public static void lockDataIsVersionedAndRoundTrips(final @NotNull GameTestHelper helper) {
        helper.assertTrue(
                DungeonLockSaveData.TYPE.dataFixType() != DataFixTypes.SAVED_DATA_MAP_DATA,
                "Lock data must not claim the vanilla map datafix type");
        final long chest = new BlockPos(1, 2, 3).asLong();
        final long door = new BlockPos(4, 5, 6).asLong();
        final DungeonLockSaveData data = new DungeonLockSaveData();
        data.addLockedChest(chest);
        data.addLockedDoor(door, EnumDungeonKeyType.BOSS);
        final Codec<DungeonLockSaveData> codec = DungeonLockSaveData.CODEC;
        final JsonObject saved =
                codec.encodeStart(JsonOps.INSTANCE, data).getOrThrow().getAsJsonObject();
        helper.assertTrue(
                saved.has("format_version")
                        && saved.get("format_version").getAsInt()
                                == DungeonLockSaveData.FORMAT_VERSION,
                "Saved lock data must record its format version: " + saved);
        final DungeonLockSaveData loaded = codec.parse(JsonOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(
                loaded.requiredKey(chest).orElseThrow() == EnumDungeonKeyType.RUSTED
                        && loaded.requiredKey(door).orElseThrow() == EnumDungeonKeyType.BOSS,
                "Saved lock data must load its locks");
        helper.succeed();
    }

    /**
     * P20: applying a plan piece by piece visits only the entries in the chunks each piece touches,
     * not the whole plan for every piece.
     */
    public static void lockPlansApplyByChunk(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos origin = nextOrigin(0);
        final StagedDungeonLayout layout =
                GenerateDungeonCommand.compileLayout(
                                level,
                                EnumDungeonTheme.COBBLESTONE,
                                EnumDungeonTier.TIER_5,
                                EnumDungeonTier.TIER_5.size,
                                origin)
                        .orElseThrow(
                                () ->
                                        helper.assertionException(
                                                Component.literal("A tier 5 layout must compile")));
        final DungeonLockPlan plan = layout.lockPlan();

        // The test's own count of entries per chunk; a room counts in every chunk its box touches.
        final Long2IntOpenHashMap perChunk = new Long2IntOpenHashMap();
        plan.lockedChests().forEach(pos -> perChunk.addTo(ChunkPos.pack(BlockPos.of(pos)), 1));
        plan.keySources()
                .forEach(source -> perChunk.addTo(ChunkPos.pack(BlockPos.of(source.pos())), 1));
        plan.doors().forEach(door -> perChunk.addTo(ChunkPos.pack(BlockPos.of(door.pos())), 1));
        plan.rooms().forEach(room -> forEachChunk(room.box(), chunk -> perChunk.addTo(chunk, 1)));
        long expected = 0;
        final int records =
                plan.lockedChests().size()
                        + plan.keySources().size()
                        + plan.doors().size()
                        + plan.rooms().size();
        for (final StagedDungeonPieceSpec piece : layout.pieces()) {
            final long[] sum = {0};
            forEachChunk(piece.boundingBox(), chunk -> sum[0] += perChunk.get(chunk));
            expected += sum[0];
        }

        final long before = DungeonLockManager.planEntriesVisited();
        try {
            for (final StagedDungeonPieceSpec piece : layout.pieces()) {
                DungeonLockManager.applyPlanForPiece(level, plan, piece.boundingBox());
            }
            final long visited = DungeonLockManager.planEntriesVisited() - before;
            helper.assertTrue(
                    visited == expected && visited < (long) layout.pieces().size() * records,
                    "Applying %d pieces visited %d plan entries; the per-chunk index allows %d (a full scan is %d)"
                            .formatted(
                                    layout.pieces().size(),
                                    visited,
                                    expected,
                                    (long) layout.pieces().size() * records));
        } finally {
            DungeonLockManager.forget(level, layout.boundingBox());
        }
        helper.succeed();
    }

    /**
     * P29: opening the boss room with its key does not open the reward chests; the guardian's death
     * does.
     */
    public static void bossLootWaitsForTheGuardian(final @NotNull GameTestHelper helper) {
        final PlacedBoss boss = placeBoss(helper);
        final ServerLevel level = boss.level();
        final ServerPlayer player = survivalPlayer(helper);
        // A far chunk placed by a test only takes entities once it ticks them, which can take a
        // while on a busy host.
        whenGuardian(
                helper,
                boss,
                GUARDIAN_WAIT_TICKS,
                () -> {
                    player.getInventory().setItem(0, boss.takeKey());
                    rightClick(player, level, boss.door());
                    helper.assertTrue(
                            level.getBlockState(boss.door()).getValue(DoorBlock.OPEN),
                            "The vault's key must open the boss door");
                    // A chest under a solid block cannot open at all; use one that can.
                    final BlockPos reward =
                            boss.rewardChests().stream()
                                    .filter(pos -> !ChestBlock.isChestBlockedAt(level, pos))
                                    .findFirst()
                                    .orElseThrow(
                                            () ->
                                                    helper.assertionException(
                                                            Component.literal(
                                                                    "The boss room must hold an openable chest")));
                    rightClick(player, level, reward);
                    helper.assertTrue(
                            player.containerMenu == player.inventoryMenu,
                            "A boss chest must stay shut while the boss lives");

                    final Mob guardian = boss.guardian();
                    guardian.kill(level);
                    // A dead mob leaves the world when its death animation ends.
                    helper.runAfterDelay(
                            SETTLE_TICKS,
                            () -> {
                                try {
                                    helper.assertTrue(
                                            guardian.isRemoved(), "The boss must be gone");
                                    rightClick(player, level, reward);
                                    helper.assertTrue(
                                            player.containerMenu instanceof ChestMenu,
                                            "A boss chest must open once the boss is dead");
                                } finally {
                                    remove(player);
                                    boss.release();
                                }
                                helper.succeed();
                            });
                });
    }

    /**
     * P30: a Boss Key burnt in lava is replaced by exactly one new key in the vault, and the burnt
     * key's copy no longer opens the door; the new key does.
     */
    public static void bossKeyBurntInLavaIsReissuedAndRetired(
            final @NotNull GameTestHelper helper) {
        final PlacedBoss boss = placeBoss(helper);
        final ServerLevel level = boss.level();
        final ItemStack key = boss.takeKey();
        final ItemStack copy = key.copy();
        final BlockPos lava = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlock(lava, Blocks.LAVA.defaultBlockState(), 3);
        final ItemEntity dropped =
                new ItemEntity(
                        level,
                        lava.getX() + 0.5,
                        lava.getY() + 0.2,
                        lava.getZ() + 0.5,
                        key,
                        0.0,
                        0.0,
                        0.0);
        level.addFreshEntity(dropped);
        helper.runAfterDelay(
                60,
                () -> {
                    final ServerPlayer player = survivalPlayer(helper);
                    try {
                        helper.assertTrue(dropped.isRemoved(), "Lava must burn the dropped key");
                        final List<ItemStack> vaultKeys = boss.vaultKeys();
                        helper.assertTrue(
                                vaultKeys.size() == 1,
                                "Exactly one new Boss Key must appear in the vault, found "
                                        + vaultKeys.size());
                        helper.assertTrue(
                                !ItemStack.isSameItemSameComponents(vaultKeys.getFirst(), copy),
                                "The new key must not be the burnt one");

                        player.getInventory().setItem(0, copy);
                        rightClick(player, level, boss.door());
                        helper.assertTrue(
                                !level.getBlockState(boss.door()).getValue(DoorBlock.OPEN),
                                "A copy of the burnt key must not open the door");

                        player.getInventory().setItem(0, boss.takeKey());
                        rightClick(player, level, boss.door());
                        helper.assertTrue(
                                level.getBlockState(boss.door()).getValue(DoorBlock.OPEN),
                                "The new key must open the door");
                    } finally {
                        level.setBlock(lava, Blocks.AIR.defaultBlockState(), 3);
                        remove(player);
                        boss.release();
                    }
                    helper.succeed();
                });
    }

    /** P30: a key put in a chest, or picked up by a hopper, still exists and is not reissued. */
    public static void storedAndMovedBossKeysAreNotReissued(final @NotNull GameTestHelper helper) {
        final PlacedBoss boss = placeBoss(helper);
        final ServerLevel level = boss.level();
        final BlockPos chest = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
        ((Container) level.getBlockEntity(chest)).setItem(0, boss.takeKey());

        // A dropped copy is not a valid key either way; drop the real one into a hopper.
        final PlacedBoss second = placeBoss(helper);
        final BlockPos hopper = helper.absolutePos(new BlockPos(3, 1, 1));
        level.setBlock(hopper, Blocks.HOPPER.defaultBlockState(), 3);
        final ItemEntity dropped =
                new ItemEntity(
                        level,
                        hopper.getX() + 0.5,
                        hopper.getY() + 1.2,
                        hopper.getZ() + 0.5,
                        second.takeKey(),
                        0.0,
                        0.0,
                        0.0);
        level.addFreshEntity(dropped);
        helper.runAfterDelay(
                40,
                () -> {
                    try {
                        helper.assertTrue(
                                dropped.isRemoved()
                                        && EnumDungeonKeyType.BOSS.matches(
                                                ((Container) level.getBlockEntity(hopper))
                                                        .getItem(0)),
                                "The hopper must pick the key up");
                        helper.assertTrue(
                                boss.vaultKeys().isEmpty() && second.vaultKeys().isEmpty(),
                                "A key in a chest or picked up by a hopper must not be reissued");
                    } finally {
                        boss.release();
                        second.release();
                    }
                    helper.succeed();
                });
    }

    /**
     * P30: {@code /clear} and deleting the key from a creative inventory both reissue it; a
     * creative player moving the key to another slot does not.
     */
    public static void clearedAndCreativeDeletedBossKeysAreReissued(
            final @NotNull GameTestHelper helper) {
        final PlacedBoss cleared = placeBoss(helper);
        final PlacedBoss deleted = placeBoss(helper);
        final PlacedBoss moved = placeBoss(helper);
        final ServerLevel level = cleared.level();
        final ServerPlayer survivor = survivalPlayer(helper);
        survivor.getInventory().setItem(0, cleared.takeKey());
        // Every mock player has the same name, and /clear refuses a UUID selector; a tag picks this
        // one.
        final String target = "procedural_dungeon.clear_target_" + survivor.getId();
        survivor.addTag(target);
        final int removed;
        try {
            removed =
                    level.getServer()
                            .getCommands()
                            .getDispatcher()
                            .execute(
                                    "clear @a[tag=" + target + "]",
                                    level.getServer()
                                            .createCommandSourceStack()
                                            .withSuppressedOutput());
        } catch (CommandSyntaxException exception) {
            throw helper.assertionException(
                    Component.literal("/clear must accept the player: " + exception.getMessage()));
        }
        helper.assertTrue(
                removed > 0 && survivor.getInventory().isEmpty(),
                "/clear must remove the key, removed " + removed);
        helper.assertTrue(
                cleared.vaultKeys().size() == 1, "A key removed by /clear must be reissued");

        final ServerPlayer creative = GameTestPlayers.mockServerPlayerInLevel(helper);
        creative.setGameMode(GameType.CREATIVE);
        // Inventory menu slots 36-44 are the hotbar.
        creative.getInventory().setItem(0, deleted.takeKey());
        creative.getInventory().setItem(1, moved.takeKey());
        final ItemStack movedKey = creative.getInventory().getItem(1).copy();
        creative.connection.handleSetCreativeModeSlot(
                new ServerboundSetCreativeModeSlotPacket(36, ItemStack.EMPTY));
        creative.connection.handleSetCreativeModeSlot(
                new ServerboundSetCreativeModeSlotPacket(37, ItemStack.EMPTY));
        creative.connection.handleSetCreativeModeSlot(
                new ServerboundSetCreativeModeSlotPacket(40, movedKey));
        helper.runAfterDelay(
                640,
                () -> {
                    try {
                        helper.assertTrue(
                                deleted.vaultKeys().size() == 1,
                                "A key deleted in creative must be reissued");
                        helper.assertTrue(
                                moved.vaultKeys().isEmpty(),
                                "A key a creative player only moved must not be reissued");
                    } finally {
                        remove(survivor);
                        remove(creative);
                        cleared.release();
                        deleted.release();
                        moved.release();
                    }
                    helper.succeed();
                });
    }

    /**
     * A key lost where no hook sees it (a crash rollback, a corrupted file) is reissued by an
     * operator command; the lost key's id retires like any other.
     */
    public static void operatorsCanReissueALostBossKey(final @NotNull GameTestHelper helper) {
        final PlacedBoss boss = placeBoss(helper);
        final ServerLevel level = boss.level();
        final ItemStack lost = boss.takeKey();
        final MinecraftServer server = level.getServer();
        final CommandDispatcher<CommandSourceStack> dispatcher =
                server.getCommands().getDispatcher();
        final String command =
                "dungeon bosskey reissue %d %d %d"
                        .formatted(boss.door().getX(), boss.door().getY(), boss.door().getZ());
        final CommandSourceStack operator =
                server.createCommandSourceStack().withLevel(level).withSuppressedOutput();
        final CommandSourceStack unprivileged =
                operator.withPermission(PermissionSet.NO_PERMISSIONS);
        final ServerPlayer player = survivalPlayer(helper);
        try {
            helper.assertTrue(
                    dispatcher.getRoot().getChild("dungeon") != null
                            && !dispatcher.getRoot().getChild("dungeon").canUse(unprivileged),
                    "The dungeon command must exist and reject non-operators");
            final int result;
            try {
                result = dispatcher.execute(command, operator);
            } catch (CommandSyntaxException exception) {
                throw helper.assertionException(
                        Component.literal(
                                "The reissue command must accept a position: "
                                        + exception.getMessage()));
            }
            helper.assertTrue(
                    result == 1 && boss.vaultKeys().size() == 1,
                    "Reissuing must put one new Boss Key in the vault");
            player.getInventory().setItem(0, lost);
            rightClick(player, level, boss.door());
            helper.assertTrue(
                    !level.getBlockState(boss.door()).getValue(DoorBlock.OPEN),
                    "The lost key must not open the door after a reissue");
            player.getInventory().setItem(0, boss.takeKey());
            rightClick(player, level, boss.door());
            helper.assertTrue(
                    level.getBlockState(boss.door()).getValue(DoorBlock.OPEN),
                    "The reissued key must open the door");
        } finally {
            remove(player);
            boss.release();
        }
        helper.succeed();
    }

    /**
     * P04: a door's lock is saved with its chunk. If the level's lock index was saved before an
     * unlock and the chunk after it (a crash between the two), the reloaded chunk keeps the door
     * unlocked; if the chunk is the older one, its door comes back locked.
     */
    public static void doorLocksFollowTheirChunkNotTheLockIndex(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos lower = nextOrigin(100);
        final BlockPos upper = lower.above();
        final BoundingBox box = new BoundingBox(lower);
        forceChunks(level, box, true);
        try {
            level.setBlock(lower.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(
                    lower,
                    Blocks.IRON_DOOR
                            .defaultBlockState()
                            .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER),
                    3);
            level.setBlock(
                    upper,
                    Blocks.IRON_DOOR
                            .defaultBlockState()
                            .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER),
                    3);
            DungeonLockManager.applyPlanForPiece(
                    level,
                    plan(
                            List.of(),
                            List.of(),
                            List.of(
                                    new DungeonLockPlan.Door(
                                            lower.asLong(), Optional.of(EnumDungeonKeyType.BOSS)))),
                    box);
            final Codec<DungeonLockSaveData> codec = DungeonLockSaveData.CODEC;
            final JsonElement indexBeforeUnlock =
                    codec.encodeStart(
                                    JsonOps.INSTANCE,
                                    level.getDataStorage().get(DungeonLockSaveData.TYPE))
                            .getOrThrow();

            final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.getInventory().add(EnumDungeonKeyType.BOSS.createStack());
            DungeonLockManager.useBlock(player, level, lower);
            helper.assertTrue(
                    level.getBlockState(lower).getValue(DoorBlock.OPEN),
                    "The key must open the door");

            // The index on disk predates the unlock; the chunk does not.
            level.getDataStorage()
                    .set(
                            DungeonLockSaveData.TYPE,
                            codec.parse(JsonOps.INSTANCE, indexBeforeUnlock).getOrThrow());
            final LevelChunk chunk = level.getChunk(lower.getX() >> 4, lower.getZ() >> 4);
            DungeonLockManager.onChunkLoad(level, chunk);
            helper.assertTrue(
                    !DungeonLockManager.isDoorLocked(level, lower)
                            && !DungeonLockManager.isDoorLocked(level, upper),
                    "A door unlocked in its saved chunk must not lock again from an older lock index");

            // Now the chunk is the older one: it still holds the locked, shut door.
            final CompoundTag locked = new CompoundTag();
            locked.putString("door", EnumDungeonKeyType.BOSS.getSerializedName());
            DungeonChunkLedger.putLockEntry(chunk, lower.asLong(), locked);
            DungeonChunkLedger.putLockEntry(chunk, upper.asLong(), locked);
            DungeonLockManager.onChunkLoad(level, chunk);
            helper.assertTrue(
                    DungeonLockManager.isDoorLocked(level, lower)
                            && DungeonLockManager.isDoorLocked(level, upper),
                    "A door saved locked in its chunk must be locked after the chunk loads");
        } finally {
            DungeonLockManager.forget(level, box.inflatedBy(1));
            forceChunks(level, box, false);
        }
        helper.succeed();
    }

    // ---- Fixtures

    /**
     * Ticks a placed boss room may take to show its guardian, a margin over the neighbour chunks
     * {@link #placeBoss} loads: its chunk must start ticking entities first.
     */
    private static final int GUARDIAN_WAIT_TICKS = 160;

    /** Ticks a dead mob gets to finish its death animation and leave the world. */
    private static final int SETTLE_TICKS = 30;

    /**
     * Runs {@code then} once the boss room holds its guardian. A chunk only takes the entities
     * placed into it when it starts ticking them, which can lag the placement by a few dozen ticks
     * even with its neighbours loaded; waiting for the mob is what the test needs, not a fixed
     * number of ticks.
     */
    private static void whenGuardian(
            final @NotNull GameTestHelper helper,
            final @NotNull PlacedBoss boss,
            final int ticksLeft,
            final @NotNull Runnable then) {
        if (boss.hasGuardian()) {
            then.run();
            return;
        }
        if (ticksLeft <= 0) {
            boss.guardian();
            return;
        }
        helper.runAfterDelay(1, () -> whenGuardian(helper, boss, ticksLeft - 1, then));
    }

    /**
     * A tier-1 boss room and its key vault, placed far away with their locks applied and chunks
     * forced.
     */
    private static @NotNull PlacedBoss placeBoss(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos origin = nextOrigin(0);
        final StagedDungeonLayout layout =
                GenerateDungeonCommand.compileLayout(
                                level,
                                EnumDungeonTheme.COBBLESTONE,
                                EnumDungeonTier.TIER_1,
                                EnumDungeonTier.TIER_1.size,
                                origin)
                        .orElseThrow(
                                () ->
                                        helper.assertionException(
                                                Component.literal("Layout must compile")));
        final StagedDungeonPieceSpec room =
                piece(helper, layout, DungeonProgressionRooms.BOSS_ROOM);
        final StagedDungeonPieceSpec vault =
                piece(helper, layout, DungeonProgressionRooms.BOSS_KEY_VAULT);
        forceChunks(level, room.boundingBox(), true);
        forceChunks(level, vault.boundingBox(), true);
        // A chunk only ticks its blocks and entities once its eight neighbours are loaded too;
        // forcing the pieces' own chunks does not load them, so a guardian spawned into one would
        // stay pending until asynchronous worldgen catches up, which a sprinting GameTest server
        // can outrun by the whole test.
        loadNeighbours(level, room.boundingBox());
        loadNeighbours(level, vault.boundingBox());
        for (final StagedDungeonPieceSpec piece : List.of(room, vault)) {
            StagedDungeonGenerationManager.placeSynchronously(
                    level, List.of(piece), LiquidSettings.IGNORE_WATERLOGGING);
            DungeonLockManager.applyPlanForPiece(level, layout.lockPlan(), piece.boundingBox());
        }
        final BlockPos door =
                BlockPos.of(
                        layout.lockPlan().doors().stream()
                                .filter(
                                        planned ->
                                                planned.lock()
                                                        .equals(
                                                                Optional.of(
                                                                        EnumDungeonKeyType.BOSS)))
                                .findFirst()
                                .orElseThrow()
                                .pos());
        final BlockPos vaultChest =
                BlockPos.of(
                        layout.lockPlan().keySources().stream()
                                .filter(
                                        source ->
                                                source.lootTable()
                                                        .getPath()
                                                        .startsWith("boss_key_vault/"))
                                .findFirst()
                                .orElseThrow()
                                .pos());
        return new PlacedBoss(
                helper, level, room.boundingBox(), vault.boundingBox(), door, vaultChest);
    }

    private record PlacedBoss(
            @NotNull GameTestHelper helper,
            @NotNull ServerLevel level,
            @NotNull BoundingBox room,
            @NotNull BoundingBox vault,
            @NotNull BlockPos door,
            @NotNull BlockPos vaultChest) {
        @NotNull
        ChestBlockEntity vaultEntity() {
            final ChestBlockEntity chest =
                    (ChestBlockEntity) this.level.getBlockEntity(this.vaultChest);
            if (chest.getLootTable() != null) {
                chest.unpackLootTable(null);
            }
            return chest;
        }

        @NotNull
        List<ItemStack> vaultKeys() {
            final ChestBlockEntity chest = this.vaultEntity();
            final List<ItemStack> keys = new ArrayList<>();
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                if (EnumDungeonKeyType.BOSS.matches(chest.getItem(slot))) {
                    keys.add(chest.getItem(slot));
                }
            }
            return keys;
        }

        /** Takes the Boss Key out of the vault chest. */
        @NotNull
        ItemStack takeKey() {
            final ChestBlockEntity chest = this.vaultEntity();
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                if (EnumDungeonKeyType.BOSS.matches(chest.getItem(slot))) {
                    return chest.removeItemNoUpdate(slot);
                }
            }
            throw this.helper.assertionException(
                    Component.literal("The vault must hold a Boss Key"));
        }

        @NotNull
        List<BlockPos> rewardChests() {
            final List<BlockPos> chests = new ArrayList<>();
            for (final BlockPos pos :
                    BlockPos.betweenClosed(
                            this.room.minX(),
                            this.room.minY(),
                            this.room.minZ(),
                            this.room.maxX(),
                            this.room.maxY(),
                            this.room.maxZ())) {
                if (this.level.getBlockEntity(pos) instanceof ChestBlockEntity) {
                    chests.add(pos.immutable());
                }
            }
            return chests;
        }

        /** Whether the room holds exactly its one guardian, in the level and findable. */
        boolean hasGuardian() {
            return this.guardians().size() == 1;
        }

        private @NotNull List<Mob> guardians() {
            return this.level.getEntitiesOfClass(
                    Mob.class,
                    AABB.of(this.room),
                    mob -> mob.entityTags().contains(EnumDungeonGuardian.TAG));
        }

        @NotNull
        Mob guardian() {
            final List<Mob> guardians =
                    this.level.getEntitiesOfClass(
                            Mob.class,
                            AABB.of(this.room),
                            mob -> mob.entityTags().contains(EnumDungeonGuardian.TAG));
            if (guardians.size() != 1) {
                throw this.helper.assertionException(
                        Component.literal(
                                "The boss room must hold one guardian, found " + guardians.size()));
            }
            return guardians.getFirst();
        }

        /** The direction from a wall block into the room. */
        @NotNull
        Direction inward(final @NotNull BlockPos wall) {
            if (wall.getX() == this.room.minX()) {
                return Direction.EAST;
            }
            if (wall.getX() == this.room.maxX()) {
                return Direction.WEST;
            }
            if (wall.getZ() == this.room.minZ()) {
                return Direction.SOUTH;
            }
            return Direction.NORTH;
        }

        /** Pushable side-wall blocks with air behind them, away from the door. */
        @NotNull
        List<BlockPos> walls() {
            final List<BlockPos> walls = new ArrayList<>();
            for (final BlockPos pos :
                    BlockPos.betweenClosed(
                            this.room.minX(),
                            this.room.minY() + 1,
                            this.room.minZ(),
                            this.room.maxX(),
                            this.room.maxY() - 1,
                            this.room.maxZ())) {
                final boolean side =
                        pos.getX() == this.room.minX()
                                || pos.getX() == this.room.maxX()
                                || pos.getZ() == this.room.minZ()
                                || pos.getZ() == this.room.maxZ();
                final boolean corner =
                        (pos.getX() == this.room.minX() || pos.getX() == this.room.maxX())
                                && (pos.getZ() == this.room.minZ()
                                        || pos.getZ() == this.room.maxZ());
                if (!side || corner || pos.distManhattan(this.door) < 4) {
                    continue;
                }
                final BlockState state = this.level.getBlockState(pos);
                if (state.isSolidRender()
                        && state.getPistonPushReaction() == PushReaction.PUSH_PULL
                        && !state.hasBlockEntity()
                        && this.level.getBlockState(pos.relative(this.inward(pos))).isAir()) {
                    walls.add(pos.immutable());
                }
            }
            if (walls.size() < 3) {
                throw this.helper.assertionException(
                        Component.literal(
                                "The boss room must have plain wall blocks, found "
                                        + walls.size()));
            }
            return walls;
        }

        void release() {
            final Mob guardian =
                    this.level
                            .getEntitiesOfClass(
                                    Mob.class,
                                    AABB.of(this.room),
                                    mob -> mob.entityTags().contains(EnumDungeonGuardian.TAG))
                            .stream()
                            .findFirst()
                            .orElse(null);
            if (guardian != null) {
                guardian.discard();
            }
            forceChunks(this.level, this.room, false);
            forceChunks(this.level, this.vault, false);
        }
    }

    private static @NotNull StagedDungeonPieceSpec piece(
            final @NotNull GameTestHelper helper,
            final @NotNull StagedDungeonLayout layout,
            final @NotNull Identifier template) {
        return layout.pieces().stream()
                .filter(
                        piece ->
                                piece.element() instanceof VariantSinglePoolElement variant
                                        && variant.templateLocation().equals(template))
                .findFirst()
                .orElseThrow(
                        () ->
                                helper.assertionException(
                                        Component.literal("The layout must hold " + template)));
    }

    private static @NotNull BlockPos nextOrigin(final int y) {
        final int slot = SLOTS.getAndIncrement();
        return new BlockPos(RUN_X - 512 * (slot % 8), y == 0 ? 32 : y, -40960 - 512 * (slot / 8));
    }

    private static @NotNull DungeonLockPlan plan(
            final @NotNull List<Long> lockedChests,
            final @NotNull List<DungeonLockPlan.KeySource> keySources,
            final @NotNull List<DungeonLockPlan.Door> doors) {
        return new DungeonLockPlan(lockedChests, keySources, doors, List.of());
    }

    private static @NotNull ServerPlayer survivalPlayer(final @NotNull GameTestHelper helper) {
        final ServerPlayer player = GameTestPlayers.mockServerPlayerInLevel(helper);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static void remove(final @NotNull ServerPlayer player) {
        player.level().getServer().getPlayerList().remove(player);
    }

    /**
     * Loads the chunks around {@code box}, the neighbours its own chunks need before they tick
     * entities.
     */
    private static void loadNeighbours(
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
        forEachChunk(
                box,
                chunk -> level.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), forced));
    }

    private static void forEachChunk(
            final @NotNull BoundingBox box, final @NotNull LongConsumer action) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                action.accept(ChunkPos.pack(x, z));
            }
        }
    }

    static void rightClick(
            final @NotNull ServerPlayer player,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos) {
        player.closeContainer();
        player.gameMode.useItemOn(
                player,
                level,
                player.getMainHandItem(),
                InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }
}

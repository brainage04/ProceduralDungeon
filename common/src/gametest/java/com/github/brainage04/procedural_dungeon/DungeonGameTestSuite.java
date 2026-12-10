package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.command.GenerateDungeonCommand;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonElites;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobTiers;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawners;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.enchantment.DungeonEnchantments;
import com.github.brainage04.procedural_dungeon.guardian.EnumDungeonGuardian;
import com.github.brainage04.procedural_dungeon.guardian.GuardianBossBar;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlan;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockSaveData;
import com.github.brainage04.procedural_dungeon.lock.EnumDungeonKeyType;
import com.github.brainage04.procedural_dungeon.lock.PuzzleSolveFanfare;
import com.github.brainage04.procedural_dungeon.reward.RelicEssence;
import com.github.brainage04.procedural_dungeon.test.DungeonVariantSmokeTester;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.processor.FusedDungeonProcessor;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonProgressionRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayoutCompiler;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import com.google.gson.JsonElement;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.Weighted;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SculkShriekerBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.RedstoneSide;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class DungeonGameTestSuite {
    private static final @NotNull List<EnumDungeonTheme> LAYOUT_THEMES =
            List.of(
                    EnumDungeonTheme.COBBLESTONE,
                    EnumDungeonTheme.SCULK,
                    EnumDungeonTheme.NETHER_WASTES,
                    EnumDungeonTheme.END_CITY);
    private static final @NotNull List<BlockPos> LAYOUT_ORIGINS =
            List.of(
                    new BlockPos(0, 64, 0),
                    new BlockPos(1024, 40, -2048),
                    new BlockPos(-4096, 90, 3072));

    /** Vanilla's id for a zombie leader's health bonus ({@code Zombie.handleAttributes}). */
    private static final @NotNull Identifier LEADER_ZOMBIE_BONUS =
            Identifier.withDefaultNamespace("leader_zombie_bonus");

    private DungeonGameTestSuite() {}

    public static @NotNull List<TestCase> tests() {
        final List<TestCase> tests =
                new ArrayList<>(
                        List.of(
                                new TestCase(
                                        "variant_catalog_is_stable_and_complete",
                                        DungeonGameTestSuite::variantCatalogIsStableAndComplete),
                                new TestCase(
                                        "seeded_loot_selection_is_repeatable_and_tier_bounded",
                                        DungeonGameTestSuite
                                                ::seededLootSelectionIsRepeatableAndTierBounded),
                                new TestCase(
                                        "every_layout_has_a_boss_room_and_a_boss_key_vault",
                                        DungeonGameTestSuite
                                                ::everyLayoutHasABossRoomAndABossKeyVault),
                                new TestCase(
                                        "guarded_door_opens_only_with_its_key",
                                        DungeonGameTestSuite::guardedDoorOpensOnlyWithItsKey),
                                new TestCase(
                                        "placed_boss_room_is_guarded_locked_and_stocked",
                                        DungeonGameTestSuite
                                                ::placedBossRoomIsGuardedLockedAndStocked),
                                new TestCase(
                                        "cornered_guardian_can_still_hit_back",
                                        DungeonGameTestSuite::corneredGuardianCanStillHitBack),
                                new TestCase(
                                        "boss_shockwave_answers_hits_from_out_of_reach",
                                        DungeonGameTestSuite
                                                ::bossShockwaveAnswersHitsFromOutOfReach),
                                new TestCase(
                                        "enraged_guardian_gains_speed_and_damage",
                                        DungeonGameTestSuite::enragedGuardianGainsSpeedAndDamage),
                                new TestCase(
                                        "every_theme_spawns_a_wide_pool_of_mobs",
                                        DungeonGameTestSuite::everyThemeSpawnsAWidePoolOfMobs),
                                new TestCase(
                                        "dungeon_spawners_roll_elites_from_the_third_tier",
                                        DungeonGameTestSuite
                                                ::dungeonSpawnersRollElitesFromTheThirdTier),
                                new TestCase(
                                        "dungeon_spawner_room_spawns_the_tallest_mob_every_time",
                                        DungeonGameTestSuite
                                                ::dungeonSpawnerRoomSpawnsTheTallestMobEveryTime),
                                new TestCase(
                                        "dungeon_spawner_mobs_gain_family_traits_by_tier",
                                        DungeonGameTestSuite
                                                ::dungeonSpawnerMobsGainFamilyTraitsByTier),
                                new TestCase(
                                        "dungeon_spawners_scale_their_pool_with_the_tier",
                                        DungeonGameTestSuite
                                                ::dungeonSpawnersScaleTheirPoolWithTheTier),
                                new TestCase(
                                        "themes_add_their_new_mob_types_from_their_tier",
                                        DungeonGameTestSuite
                                                ::themesAddTheirNewMobTypesFromTheirTier),
                                new TestCase(
                                        "new_mob_types_spawn_from_their_themes_spawner",
                                        DungeonGameTestSuite
                                                ::newMobTypesSpawnFromTheirThemesSpawner),
                                new TestCase(
                                        "mounted_and_armed_mob_types_join_their_pool_from_their_tier",
                                        DungeonGameTestSuite
                                                ::mountedAndArmedMobTypesJoinTheirPoolFromTheirTier),
                                new TestCase(
                                        "mounted_and_armed_mob_types_spawn_with_their_rider_and_gear",
                                        DungeonGameTestSuite
                                                ::mountedAndArmedMobTypesSpawnWithTheirRiderAndGear),
                                new TestCase(
                                        "guardians_ignore_their_kinds_knockback",
                                        DungeonGameTestSuite::guardiansIgnoreTheirKindsKnockback),
                                new TestCase(
                                        "boss_bar_names_the_boss_only_inside_its_room",
                                        DungeonGameTestSuite::bossBarNamesTheBossOnlyInsideItsRoom),
                                new TestCase(
                                        "trial_spawners_eject_tiered_dungeon_loot",
                                        DungeonGameTestSuite::trialSpawnersEjectTieredDungeonLoot),
                                new TestCase(
                                        "surface_entrances_lead_down_into_a_full_dungeon",
                                        DungeonGameTestSuite
                                                ::surfaceEntrancesLeadDownIntoAFullDungeon),
                                new TestCase(
                                        "dungeon_enchantments_are_reward_only_and_take_effect",
                                        DungeonGameTestSuite
                                                ::dungeonEnchantmentsAreRewardOnlyAndTakeEffect),
                                new TestCase(
                                        "boss_rewards_are_exclusive_and_relics_keep_base_stats",
                                        DungeonGameTestSuite
                                                ::bossRewardsAreExclusiveAndRelicsKeepBaseStats),
                                new TestCase(
                                        "feast_lore_states_its_tier_and_buff_durations",
                                        DungeonGameTestSuite
                                                ::feastLoreStatesItsTierAndBuffDurations),
                                new TestCase(
                                        "over_max_books_apply_through_anvils",
                                        DungeonGameTestSuite::overMaxBooksApplyThroughAnvils),
                                new TestCase(
                                        "enchantment_blasts_spare_allies",
                                        DungeonGameTestSuite::enchantmentBlastsSpareAllies),
                                new TestCase(
                                        "cataclysm_breaks_no_blocks_where_mobs_may_not_grief",
                                        DungeonGameTestSuite
                                                ::cataclysmBreaksNoBlocksWhereMobsMayNotGrief),
                                new TestCase(
                                        "kill_enchantments_reward_the_killer_and_burst_on_enemies",
                                        DungeonGameTestSuite
                                                ::killEnchantmentsRewardTheKillerAndBurstOnEnemies),
                                new TestCase(
                                        "soulbound_items_survive_death",
                                        DungeonGameTestSuite::soulboundItemsSurviveDeath),
                                new TestCase(
                                        "grindstones_salvage_books_and_essence_that_anvils_reapply",
                                        DungeonGameTestSuite
                                                ::grindstonesSalvageBooksAndEssenceThatAnvilsReapply),
                                new TestCase(
                                        "puzzle_rooms_place_whole_and_hold_their_chests",
                                        DungeonGameTestSuite
                                                ::puzzleRoomsPlaceWholeAndHoldTheirChests),
                                new TestCase(
                                        "frame_puzzle_opens_when_every_arrow_points_up",
                                        DungeonGameTestSuite
                                                ::framePuzzleOpensWhenEveryArrowPointsUp),
                                new TestCase(
                                        "bookshelf_puzzle_opens_when_every_shelf_ends_on_its_last_slot",
                                        DungeonGameTestSuite
                                                ::bookshelfPuzzleOpensWhenEveryShelfEndsOnItsLastSlot),
                                new TestCase(
                                        "target_puzzle_opens_when_every_bulb_is_lit",
                                        DungeonGameTestSuite::targetPuzzleOpensWhenEveryBulbIsLit),
                                new TestCase(
                                        "chord_puzzle_opens_only_for_its_chord",
                                        DungeonGameTestSuite::chordPuzzleOpensOnlyForItsChord),
                                new TestCase(
                                        "sluice_puzzle_opens_when_the_stream_reaches_the_torch",
                                        DungeonGameTestSuite
                                                ::sluicePuzzleOpensWhenTheStreamReachesTheTorch),
                                new TestCase(
                                        "double_chest_unlocks_both_halves_with_one_key",
                                        DungeonGameTestSuite
                                                ::doubleChestUnlocksBothHalvesWithOneKey),
                                new TestCase(
                                        "lock_records_survive_save_and_reload",
                                        DungeonGameTestSuite::lockRecordsSurviveSaveAndReload),
                                new TestCase(
                                        "commands_reject_invalid_arguments_and_non_operators",
                                        DungeonGameTestSuite
                                                ::commandsRejectInvalidArgumentsAndNonOperators),
                                new TestCase(
                                        "generation_command_finishes_its_queued_dungeon",
                                        DungeonGameTestSuite
                                                ::generationCommandFinishesItsQueuedDungeon),
                                new TestCase(
                                        "locked_doors_ignore_redstone_until_unlocked",
                                        DungeonGameTestSuite
                                                ::lockedDoorsIgnoreRedstoneUntilUnlocked),
                                new TestCase(
                                        "crafter_puzzle_opens_when_the_disc_plays",
                                        DungeonGameTestSuite::crafterPuzzleOpensWhenTheDiscPlays),
                                new TestCase(
                                        "every_puzzle_chest_opens_like_a_vanilla_chest",
                                        DungeonGameTestSuite
                                                ::everyPuzzleChestOpensLikeAVanillaChest),
                                new TestCase(
                                        "every_puzzle_room_hides_its_machinery",
                                        DungeonGameTestSuite::everyPuzzleRoomHidesItsMachinery),
                                new TestCase(
                                        "puzzle_solve_plays_its_fanfare_when_the_answer_is_submitted",
                                        DungeonGameTestSuite
                                                ::puzzleSolvePlaysItsFanfareWhenTheAnswerIsSubmitted),
                                new TestCase(
                                        "lock_refusals_knock_once_per_half_second",
                                        DungeonGameTestSuite::lockRefusalsKnockOncePerHalfSecond),
                                new TestCase(
                                        "dungeon_spawner_mobs_carry_vanilla_gear",
                                        DungeonGameTestSuite::dungeonSpawnerMobsCarryVanillaGear),
                                new TestCase(
                                        "dungeon_spawner_gear_scales_with_tier",
                                        DungeonGameTestSuite::dungeonSpawnerGearScalesWithTier),
                                new TestCase(
                                        "a_refused_click_says_its_message_once",
                                        DungeonGameTestSuite::aRefusedClickSaysItsMessageOnce)));
        tests.addAll(MechanicsGameTests.tests());
        tests.addAll(ApiGameTests.tests());
        tests.addAll(LayoutGameTests.tests());
        tests.addAll(GeneratorSanityGameTests.tests());
        tests.addAll(PuzzleLadderGameTests.tests());
        tests.addAll(PuzzleWrongAnswerGameTests.tests());
        tests.addAll(LootSeedGameTests.tests());
        tests.addAll(TierPinGameTests.tests());
        tests.addAll(DeepTierGameTests.tests());
        tests.addAll(MobBudgetGameTests.tests());
        tests.addAll(GuardianAnswerGameTests.tests());
        return List.copyOf(tests);
    }

    public static void variantCatalogIsStableAndComplete(final @NotNull GameTestHelper helper) {
        final List<String> variants = DungeonVariantSmokeTester.getVariantKeys();
        helper.assertTrue(
                variants.size()
                        == EnumDungeonTheme.values().length * EnumDungeonTier.values().length,
                "Every theme/tier pair must have one deterministic variant key");
        helper.assertTrue(
                variants.stream().distinct().count() == variants.size(),
                "Dungeon variant keys must be unique");
        helper.assertTrue(
                variants.getFirst().endsWith("tier_1"), "Variant catalog must start with tier 1");
        helper.assertTrue(
                variants.getLast().endsWith("tier_5"), "Variant catalog must end with tier 5");
        helper.succeed();
    }

    public static void seededLootSelectionIsRepeatableAndTierBounded(
            final @NotNull GameTestHelper helper) {
        final List<EnumDungeonTier> first = lootSequence(0xD06E0L);
        final List<EnumDungeonTier> second = lootSequence(0xD06E0L);
        helper.assertTrue(first.equals(second), "A fixed seed must select the same loot tiers");
        helper.assertTrue(
                first.stream()
                        .allMatch(
                                tier ->
                                        tier.ordinal() >= 0
                                                && tier.ordinal()
                                                        < EnumDungeonTier.values().length),
                "Loot selection must always return a defined dungeon tier");
        helper.succeed();
    }

    /**
     * The boss room and its key are guaranteed: every compiled layout has one boss room behind a
     * boss-key door and one vault whose chest holds the boss key, and every locked miniboss door
     * has a chest planned for its key.
     */
    public static void everyLayoutHasABossRoomAndABossKeyVault(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        for (final EnumDungeonTheme theme : LAYOUT_THEMES) {
            for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
                for (final BlockPos origin : LAYOUT_ORIGINS) {
                    final String label =
                            "%s tier %d at %s"
                                    .formatted(
                                            theme.getSerializedName(),
                                            tier.tier,
                                            origin.toShortString());
                    final Optional<StagedDungeonLayout> compiled =
                            GenerateDungeonCommand.compileLayout(
                                    level, theme, tier, tier.size, origin);
                    helper.assertTrue(compiled.isPresent(), "Layout must compile: " + label);
                    final StagedDungeonLayout layout = compiled.get();
                    final DungeonLockPlan plan = layout.lockPlan();

                    final List<StagedDungeonPieceSpec> bossRooms =
                            pieces(layout, DungeonProgressionRooms.BOSS_ROOM);
                    final List<StagedDungeonPieceSpec> vaults =
                            pieces(layout, DungeonProgressionRooms.BOSS_KEY_VAULT);
                    helper.assertTrue(bossRooms.size() == 1, "Exactly one boss room: " + label);
                    helper.assertTrue(vaults.size() == 1, "Exactly one boss key vault: " + label);

                    final BoundingBox bossBox = bossRooms.getFirst().boundingBox();
                    final List<DungeonLockPlan.Door> bossDoors =
                            plan.doors().stream()
                                    .filter(
                                            door ->
                                                    door.lock()
                                                            .equals(
                                                                    Optional.of(
                                                                            EnumDungeonKeyType
                                                                                    .BOSS)))
                                    .toList();
                    helper.assertTrue(
                            bossDoors.size() == 1
                                    && bossBox.isInside(BlockPos.of(bossDoors.getFirst().pos())),
                            "The boss room door must need the boss key: " + label);

                    final BoundingBox vaultBox = vaults.getFirst().boundingBox();
                    final Identifier vaultLoot =
                            ProceduralDungeon.of("boss_key_vault/tier_%d".formatted(tier.tier));
                    helper.assertTrue(
                            plan.keySources().stream()
                                    .anyMatch(
                                            source ->
                                                    vaultBox.isInside(BlockPos.of(source.pos()))
                                                            && source.lootTable()
                                                                    .equals(vaultLoot)),
                            "The vault chest must hold the boss key: " + label);

                    final long minibossKeys =
                            plan.keySources().stream()
                                    .filter(
                                            source ->
                                                    source.lootTable()
                                                            .getPath()
                                                            .contains("/miniboss_key_source/"))
                                    .count();
                    helper.assertTrue(
                            minibossKeys == plan.lockedDoorCount(EnumDungeonKeyType.MINIBOSS),
                            "Every locked miniboss door needs one key chest: " + label);
                    helper.assertTrue(
                            plan.doors().size() - bossDoors.size()
                                    == pieces(layout, DungeonProgressionRooms.MINIBOSS_ROOM).size(),
                            "Every miniboss room must plan its door: " + label);
                }
            }
        }
        helper.succeed();
    }

    public static void guardedDoorOpensOnlyWithItsKey(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos lower = helper.absolutePos(new BlockPos(1, 1, 1));
        final BlockPos upper = lower.above();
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
                new DungeonLockPlan(
                        List.of(),
                        List.of(),
                        List.of(
                                new DungeonLockPlan.Door(
                                        lower.asLong(), Optional.of(EnumDungeonKeyType.BOSS))),
                        List.of()),
                new BoundingBox(lower));

        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(
                DungeonLockManager.useBlock(player, level, upper) == InteractionResult.FAIL,
                "A boss door must refuse a player without keys");
        helper.assertTrue(
                !DungeonLockManager.canBreak(player, level, lower)
                        && !DungeonLockManager.canBreak(player, level, upper),
                "Both halves of a locked door must be unbreakable");

        player.getInventory().add(EnumDungeonKeyType.RUSTED.createStack());
        player.getInventory().add(EnumDungeonKeyType.MINIBOSS.createStack());
        final ItemStack forgedBossKey = new ItemStack(EnumDungeonKeyType.BOSS.item());
        forgedBossKey.set(
                DataComponents.ITEM_NAME, Component.literal(EnumDungeonKeyType.BOSS.displayName()));
        player.getInventory().add(forgedBossKey);
        helper.assertTrue(
                DungeonLockManager.useBlock(player, level, lower) == InteractionResult.FAIL,
                "A boss door must refuse rusted and miniboss keys, and a plain key merely named like a boss key");
        helper.assertTrue(
                player.getInventory().countItem(EnumDungeonKeyType.BOSS.item()) == 1,
                "The forged key must not be consumed");
        helper.assertTrue(
                keyCount(player, EnumDungeonKeyType.RUSTED) == 1
                        && keyCount(player, EnumDungeonKeyType.MINIBOSS) == 1,
                "A refused key must not be consumed");
        helper.assertTrue(
                !level.getBlockState(lower).getValue(DoorBlock.OPEN),
                "A refused door must stay shut");

        player.getInventory().add(EnumDungeonKeyType.BOSS.createStack());
        helper.assertTrue(
                DungeonLockManager.useBlock(player, level, upper) == InteractionResult.SUCCESS,
                "The boss key must unlock the boss door");
        helper.assertTrue(
                keyCount(player, EnumDungeonKeyType.BOSS) == 0, "Unlocking consumes the boss key");
        helper.assertTrue(
                level.getBlockState(lower).getValue(DoorBlock.OPEN)
                        && level.getBlockState(upper).getValue(DoorBlock.OPEN),
                "An unlocked door opens");
        helper.assertTrue(
                DungeonLockManager.canBreak(player, level, lower)
                        && DungeonLockManager.canBreak(player, level, upper),
                "An unlocked door is no longer protected");
        helper.succeed();
    }

    public static void doubleChestUnlocksBothHalvesWithOneKey(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos left = helper.absolutePos(new BlockPos(1, 1, 1));
        final BlockPos right = left.east();
        level.setBlock(
                left,
                Blocks.CHEST
                        .defaultBlockState()
                        .setValue(ChestBlock.FACING, Direction.NORTH)
                        .setValue(ChestBlock.TYPE, ChestType.LEFT),
                2);
        level.setBlock(
                right,
                Blocks.CHEST
                        .defaultBlockState()
                        .setValue(ChestBlock.FACING, Direction.NORTH)
                        .setValue(ChestBlock.TYPE, ChestType.RIGHT),
                2);
        DungeonLockManager.applyPlanForPiece(
                level,
                new DungeonLockPlan(List.of(left.asLong()), List.of(), List.of(), List.of()),
                new BoundingBox(left));
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        final ItemStack keys = EnumDungeonKeyType.RUSTED.createStack();
        keys.setCount(2);
        player.getInventory().setItem(0, keys);
        helper.assertTrue(
                !DungeonLockManager.canBreak(player, level, left)
                        && !DungeonLockManager.canBreak(player, level, right),
                "Both halves of a locked double chest must resist breaking");
        helper.assertTrue(
                DungeonLockManager.isExplosionProtected(level, left)
                        && DungeonLockManager.isExplosionProtected(level, right),
                "Both halves of a locked double chest must resist explosions");
        helper.assertTrue(
                DungeonLockManager.useBlock(player, level, right) == InteractionResult.PASS,
                "Opening either half with its key must allow the vanilla chest interaction");
        helper.assertTrue(
                keyCount(player, EnumDungeonKeyType.RUSTED) == 1,
                "One double chest must consume exactly one key");
        helper.assertTrue(
                DungeonLockManager.canBreak(player, level, left)
                        && DungeonLockManager.canBreak(player, level, right),
                "Unlocking either half must release both halves");
        helper.assertTrue(
                !DungeonLockManager.isExplosionProtected(level, left)
                        && !DungeonLockManager.isExplosionProtected(level, right),
                "Unlocked double chests must no longer resist explosions");
        DungeonLockManager.useBlock(player, level, left);
        helper.assertTrue(
                keyCount(player, EnumDungeonKeyType.RUSTED) == 1,
                "Reopening an unlocked chest must not consume another key");
        helper.succeed();
    }

    public static void lockRecordsSurviveSaveAndReload(final @NotNull GameTestHelper helper) {
        final long chest = new BlockPos(1, 2, 3).asLong();
        final long bossDoor = new BlockPos(4, 5, 6).asLong();
        final long minibossDoor = new BlockPos(7, 8, 9).asLong();
        final long keyChest = new BlockPos(-10, 11, -12).asLong();
        final long puzzleChest = new BlockPos(-13, 14, -15).asLong();
        final DungeonLockSaveData original = new DungeonLockSaveData();
        original.addLockedChest(chest);
        original.addLockedDoor(bossDoor, EnumDungeonKeyType.BOSS);
        original.addLockedDoor(minibossDoor, EnumDungeonKeyType.MINIBOSS);
        original.addKeySourceChest(keyChest);
        original.addPuzzleChest(puzzleChest);
        final Codec<DungeonLockSaveData> codec = DungeonLockSaveData.CODEC;
        final DungeonLockSaveData restored =
                codec.parse(
                                JsonOps.INSTANCE,
                                codec.encodeStart(JsonOps.INSTANCE, original).getOrThrow())
                        .getOrThrow();
        helper.assertTrue(
                restored.requiredKey(chest).orElseThrow() == EnumDungeonKeyType.RUSTED
                        && restored.requiredKey(bossDoor).orElseThrow() == EnumDungeonKeyType.BOSS
                        && restored.requiredKey(minibossDoor).orElseThrow()
                                == EnumDungeonKeyType.MINIBOSS,
                "Saving and loading must retain each lock's required key");
        helper.assertTrue(
                restored.isPuzzleLocked(puzzleChest)
                        && restored.getKeySourceChests().contains(keyChest),
                "Saving and loading must retain puzzle locks and key sources");
        helper.assertTrue(
                restored.isExplosionProtected(keyChest),
                "Key-source explosion protection must survive loading");
        restored.unlock(chest);
        restored.unlock(bossDoor);
        restored.unlock(puzzleChest);
        final DungeonLockSaveData savedAgain =
                codec.parse(
                                JsonOps.INSTANCE,
                                codec.encodeStart(JsonOps.INSTANCE, restored).getOrThrow())
                        .getOrThrow();
        helper.assertTrue(
                savedAgain.requiredKey(chest).isEmpty()
                        && savedAgain.requiredKey(bossDoor).isEmpty()
                        && !savedAgain.isPuzzleLocked(puzzleChest),
                "A second save must not resurrect unlocked blocks");
        helper.assertTrue(
                savedAgain.requiredKey(minibossDoor).orElseThrow() == EnumDungeonKeyType.MINIBOSS
                        && savedAgain.isExplosionProtected(keyChest),
                "Unlocking unrelated blocks must not clear other locks or key-source protection");
        helper.succeed();
    }

    public static void commandsRejectInvalidArgumentsAndNonOperators(
            final @NotNull GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final CommandDispatcher<CommandSourceStack> dispatcher =
                server.getCommands().getDispatcher();
        final CommandSourceStack unprivileged =
                server.createCommandSourceStack().withPermission(PermissionSet.NO_PERMISSIONS);
        for (final String command :
                List.of(
                        "generatedungeon",
                        "generatedungeonstatus",
                        "dungeonlocks",
                        "testdungeonvariants",
                        "benchmarkdungeons",
                        "structuregallery")) {
            helper.assertTrue(
                    !dispatcher.getRoot().getChild(command).canUse(unprivileged),
                    command + " must reject non-operators");
        }
        final CommandSourceStack source =
                server.createCommandSourceStack()
                        .withLevel(helper.getLevel())
                        .withSuppressedOutput();
        final StagedDungeonGenerationManager.Status before =
                StagedDungeonGenerationManager.status(helper.getLevel());
        try {
            helper.assertTrue(
                    dispatcher.execute("generatedungeon procedural_dungeon:missing 1 1", source)
                            == 0,
                    "An unknown theme must be rejected without scheduling");
            for (final String command :
                    List.of(
                            "generatedungeon procedural_dungeon:cobblestone 0 1",
                            "generatedungeon procedural_dungeon:cobblestone 6 1",
                            "generatedungeon procedural_dungeon:cobblestone 1 0",
                            "generatedungeon procedural_dungeon:cobblestone 1 21",
                            "dungeonlocks list 0",
                            "dungeonlocks reveal 513")) {
                boolean rejected = false;
                try {
                    dispatcher.execute(command, source);
                } catch (CommandSyntaxException expected) {
                    rejected = true;
                }
                helper.assertTrue(rejected, "Out-of-range arguments must be rejected: " + command);
            }
        } catch (CommandSyntaxException exception) {
            throw new AssertionError(
                    "The registered generation command must accept its documented argument shape",
                    exception);
        }
        helper.assertTrue(
                StagedDungeonGenerationManager.status(helper.getLevel()).equals(before),
                "Rejected generation commands must not enqueue work");
        helper.succeed();
    }

    public static void generationCommandFinishesItsQueuedDungeon(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos origin = helper.absolutePos(new BlockPos(8192, 32, -8192));
        final StagedDungeonLayout expected =
                GenerateDungeonCommand.compileLayout(
                                level,
                                EnumDungeonTheme.COBBLESTONE,
                                EnumDungeonTier.TIER_1,
                                1,
                                origin)
                        .orElseThrow();
        // GameTest servers advance ticks without waiting for real time. Keep disk/worldgen I/O out
        // of this
        // tick-hook test, or its tick deadline can expire before asynchronous chunk loading gets
        // CPU time.
        final BoundingBox bounds = expected.boundingBox();
        for (int x = bounds.minX() >> 4; x <= bounds.maxX() >> 4; x++) {
            for (int z = bounds.minZ() >> 4; z <= bounds.maxZ() >> 4; z++) {
                level.getChunk(x, z);
            }
        }
        final CommandSourceStack source =
                level.getServer()
                        .createCommandSourceStack()
                        .withLevel(level)
                        .withPosition(Vec3.atLowerCornerOf(origin))
                        .withSuppressedOutput();
        final int pendingBefore = StagedDungeonGenerationManager.status(level).pendingPieces();
        try {
            helper.assertTrue(
                    level.getServer()
                                    .getCommands()
                                    .getDispatcher()
                                    .execute(
                                            "generatedungeon procedural_dungeon:cobblestone 1 1",
                                            source)
                            == 1,
                    "The generation command must schedule its requested depth");
        } catch (CommandSyntaxException exception) {
            throw new AssertionError("The documented generation command must execute", exception);
        }
        // The layout compiles on a worldgen worker and is queued on a later tick, so the command
        // does not stall its
        // tick; api_plans_compile_off_thread_from_the_request_alone times that shared compile path.
        helper.assertTrue(
                StagedDungeonGenerationManager.status(level).pendingPieces() == pendingBefore,
                "Generation must not compile and queue the dungeon inside the command's tick");
        // Other tests' jobs may share the level, so follow only this command's job: it is done once
        // its doors stand
        // and no job with its bounds is left (the job is queued, and may finish, between two
        // checks).
        helper.succeedWhen(
                () -> {
                    helper.assertTrue(
                            StagedDungeonGenerationManager.jobs(level).stream()
                                    .noneMatch(view -> view.bounds().equals(bounds)),
                            "The loader's tick hook must drain queued generation");
                    for (final DungeonLockPlan.Door door : expected.lockPlan().doors()) {
                        if (door.lock().isPresent()) {
                            final BlockPos pos = BlockPos.of(door.pos());
                            helper.assertTrue(
                                    level.getBlockState(pos).is(Blocks.IRON_DOOR)
                                            && DungeonLockManager.isExplosionProtected(level, pos),
                                    "Queued generation must place and protect progression doors");
                        }
                    }
                });
    }

    public static void lockedDoorsIgnoreRedstoneUntilUnlocked(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos lower = helper.absolutePos(new BlockPos(3, 1, 3));
        final BlockPos upper = lower.above();
        level.setBlock(lower.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(
                lower,
                Blocks.IRON_DOOR
                        .defaultBlockState()
                        .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER),
                2);
        level.setBlock(
                upper,
                Blocks.IRON_DOOR
                        .defaultBlockState()
                        .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER),
                2);
        DungeonLockManager.applyPlanForPiece(
                level,
                new DungeonLockPlan(
                        List.of(),
                        List.of(),
                        List.of(
                                new DungeonLockPlan.Door(
                                        lower.asLong(), Optional.of(EnumDungeonKeyType.BOSS))),
                        List.of()),
                new BoundingBox(lower));
        for (final BlockPos poweredHalf : List.of(lower, upper)) {
            final BlockPos power = poweredHalf.west();
            level.setBlock(power, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            level.neighborChanged(lower, Blocks.REDSTONE_BLOCK, null);
            level.neighborChanged(upper, Blocks.REDSTONE_BLOCK, null);
            helper.assertTrue(
                    !level.getBlockState(lower).getValue(DoorBlock.OPEN)
                            && !level.getBlockState(upper).getValue(DoorBlock.OPEN),
                    "Redstone beside either locked door half must not bypass its key");
            level.removeBlock(power, false);
        }
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().add(EnumDungeonKeyType.BOSS.createStack());
        helper.assertTrue(
                DungeonLockManager.useBlock(player, level, upper) == InteractionResult.SUCCESS,
                "The matching key must still open a door after blocked redstone updates");
        final BlockPos power = lower.west();
        level.setBlock(power, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        level.neighborChanged(lower, Blocks.REDSTONE_BLOCK, null);
        helper.assertTrue(
                level.getBlockState(lower).getValue(DoorBlock.POWERED),
                "Unlocked doors must resume normal redstone behaviour");
        level.removeBlock(power, false);
        level.neighborChanged(lower, Blocks.REDSTONE_BLOCK, null);
        helper.assertTrue(
                !level.getBlockState(lower).getValue(DoorBlock.OPEN)
                        && !level.getBlockState(upper).getValue(DoorBlock.OPEN),
                "Removing power must close both halves of an unlocked door");
        helper.succeed();
    }

    public static void placedBossRoomIsGuardedLockedAndStocked(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final EnumDungeonTier tier = EnumDungeonTier.TIER_3;
        final BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(2048, 0, 2048);
        final StagedDungeonLayout layout =
                GenerateDungeonCommand.compileLayout(
                                level, EnumDungeonTheme.COBBLESTONE, tier, tier.size, origin)
                        .orElseThrow(() -> new AssertionError("Layout must compile"));
        final StagedDungeonPieceSpec bossRoom =
                pieces(layout, DungeonProgressionRooms.BOSS_ROOM).getFirst();
        final StagedDungeonPieceSpec vault =
                pieces(layout, DungeonProgressionRooms.BOSS_KEY_VAULT).getFirst();
        place(level, layout, bossRoom);
        place(level, layout, vault);

        final BoundingBox bossBox = bossRoom.boundingBox();
        final List<Mob> guardians =
                level.getEntitiesOfClass(
                        Mob.class,
                        AABB.of(bossBox),
                        mob -> mob.entityTags().contains(EnumDungeonGuardian.TAG));
        helper.assertTrue(
                guardians.size() == 1,
                "The boss room must spawn one guardian, found " + guardians.size());
        final Mob boss = guardians.getFirst();
        helper.assertTrue(
                boss.getMaxHealth() == (float) EnumDungeonGuardian.BOSS.maxHealth(tier.tier)
                        && boss.isPersistenceRequired(),
                "The boss must have tier-scaled health and never despawn");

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
        helper.assertTrue(
                level.getBlockState(door).is(Blocks.IRON_DOOR)
                        && level.getBlockState(door.above()).is(Blocks.IRON_DOOR),
                "The boss room door must be placed");
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(
                DungeonLockManager.useBlock(player, level, door) == InteractionResult.FAIL,
                "The boss room door must be locked");

        final List<ResourceKey<LootTable>> bossLoot = chestLoot(level, bossBox);
        helper.assertTrue(
                bossLoot.size() == 2
                        && bossLoot.stream()
                                .allMatch(
                                        loot ->
                                                loot.identifier()
                                                        .getPath()
                                                        .startsWith("boss_room/")),
                "The boss room must hold two boss loot chests: " + bossLoot);
        // The vault is rolled from its tiered loot when placed, so its Boss Key can carry the
        // door's key id.
        final BlockPos vaultChest =
                BlockPos.of(
                        layout.lockPlan().keySources().stream()
                                .filter(
                                        source ->
                                                source.lootTable()
                                                        .equals(
                                                                ProceduralDungeon.of(
                                                                        "boss_key_vault/tier_%d"
                                                                                .formatted(
                                                                                        tier.tier))))
                                .findFirst()
                                .orElseThrow(
                                        () ->
                                                new AssertionError(
                                                        "The plan must fill the vault from the tiered boss key loot"))
                                .pos());
        final ChestBlockEntity vaultEntity = (ChestBlockEntity) level.getBlockEntity(vaultChest);
        final List<ItemStack> vaultKeys = new ArrayList<>();
        int otherLoot = 0;
        for (int slot = 0; slot < vaultEntity.getContainerSize(); slot++) {
            final ItemStack stack = vaultEntity.getItem(slot);
            if (EnumDungeonKeyType.BOSS.matches(stack)) {
                vaultKeys.add(stack);
            } else if (!stack.isEmpty()) {
                otherLoot++;
            }
        }
        helper.assertTrue(
                vault.boundingBox().isInside(vaultChest)
                        && vaultEntity.getLootTable() == null
                        && otherLoot > 0,
                "The vault chest must be rolled from its tiered loot");
        helper.assertTrue(
                vaultKeys.size() == 1 && EnumDungeonKeyType.keyId(vaultKeys.getFirst()).isPresent(),
                "The vault must hold exactly one Boss Key bound to the door, found "
                        + vaultKeys.size());

        boss.discard();
        helper.succeed();
    }

    /**
     * A guardian backed into its room's corner is not a risk-free kill. A party member holds just
     * outside the guardian's own melee reach, as the owner did on floors 4 and 5, and the guardian
     * must answer with a hit of its own rather than stand there until it dies. The fight records
     * the damage the guardian takes, the damage the player takes, the closest the guardian ever got
     * and the tick it first landed a hit, so a regression reports its own numbers.
     */
    public static void corneredGuardianCanStillHitBack(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        // A GameTest server's simulation distance is 0, which ticks only the chunks a player stands
        // in; a real server ticks 10, so the whole room and its guardian keep running.
        level.getChunkSource().setSimulationDistance(10);
        final EnumDungeonTier tier = EnumDungeonTier.TIER_1;
        final BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(3072, 0, 3072);
        final StagedDungeonLayout layout =
                GenerateDungeonCommand.compileLayout(
                                level, EnumDungeonTheme.COBBLESTONE, tier, tier.size, origin)
                        .orElseThrow(() -> new AssertionError("Layout must compile"));
        final StagedDungeonPieceSpec bossRoom =
                pieces(layout, DungeonProgressionRooms.BOSS_ROOM).getFirst();
        layTheRoomFloor(level, bossRoom.boundingBox());
        helper.assertTrue(place(level, layout, bossRoom) == 1, "The boss room piece must place");
        assertRoomFloorIsSolid(helper, level, bossRoom.boundingBox());
        helper.runAfterDelay(1, () -> startFight(helper, bossRoom.boundingBox(), 20, false));
    }

    /**
     * Fills the ground under a room with the theme's rock, as a dungeon buried in the world has:
     * the theme's decay processor drops {@code rotChance} of a template's cells and keeps the
     * world's own block in each rotted one ({@code FusedDungeonProcessor.processBlock}: a rotted
     * cell of a buried dungeon keeps its rock). A room pasted into the test level's open air keeps
     * air instead, which leaves holes in its floor for a mob to fall through and out of a melee a
     * test measures.
     */
    private static void layTheRoomFloor(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        final BlockState rock = Blocks.COBBLESTONE.defaultBlockState();
        final BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int y = box.minY(); y > box.minY() - FLOOR_DEPTH; y--) {
                    cell.set(x, y, z);
                    level.setBlock(cell, rock, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /**
     * Fails when the room's walking level has a cell with air under it. The guardian's melee reach
     * is a horizontal expansion of its own box ({@code Mob.isWithinMeleeAttackRange}), so a mob
     * that drops one block below its target is out of reach for good: such a hole fails the fight
     * this test measures, not the fight a party picks.
     */
    private static void assertRoomFloorIsSolid(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull BoundingBox box) {
        int missing = 0;
        final StringBuilder first = new StringBuilder();
        final int walkingY = box.minY() + 1;
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                final BlockPos feet = new BlockPos(x, walkingY, z);
                if (level.getBlockState(feet).isAir()
                        && level.getBlockState(feet.above()).isAir()
                        && level.getBlockState(feet.below()).isAir()) {
                    missing++;
                    if (missing <= 6) {
                        first.append(feet).append(' ');
                    }
                }
            }
        }
        helper.assertTrue(
                missing == 0,
                "The room's floor must be solid under every cell its guardian and player walk, but "
                        + missing
                        + " cells stand on air: "
                        + first);
    }

    /**
     * A guardian cannot be hit for ever from a distance it cannot cover: the boss answers repeated
     * hits from outside its reach with a soul shockwave, which reaches 5 blocks, so a party that
     * holds 2.8 blocks from it still takes damage.
     */
    public static void bossShockwaveAnswersHitsFromOutOfReach(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        level.getChunkSource().setSimulationDistance(10);
        final EnumDungeonTier tier = EnumDungeonTier.TIER_2;
        final BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(5120, 0, 5120);
        final StagedDungeonLayout layout =
                GenerateDungeonCommand.compileLayout(
                                level, EnumDungeonTheme.COBBLESTONE, tier, tier.size, origin)
                        .orElseThrow(() -> new AssertionError("Layout must compile"));
        final StagedDungeonPieceSpec bossRoom =
                pieces(layout, DungeonProgressionRooms.BOSS_ROOM).getFirst();
        layTheRoomFloor(level, bossRoom.boundingBox());
        helper.assertTrue(place(level, layout, bossRoom) == 1, "The boss room piece must place");
        assertRoomFloorIsSolid(helper, level, bossRoom.boundingBox());
        helper.runAfterDelay(1, () -> startFight(helper, bossRoom.boundingBox(), 20, true));
    }

    /**
     * A guardian down to half its health enrages: it moves faster and hits harder, so a fight that
     * drags on gets more dangerous instead of staying a slow, safe grind.
     */
    public static void enragedGuardianGainsSpeedAndDamage(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        level.getChunkSource().setSimulationDistance(10);
        final EnumDungeonTier tier = EnumDungeonTier.TIER_3;
        final BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(7168, 0, 7168);
        final StagedDungeonLayout layout =
                GenerateDungeonCommand.compileLayout(
                                level, EnumDungeonTheme.COBBLESTONE, tier, tier.size, origin)
                        .orElseThrow(() -> new AssertionError("Layout must compile"));
        final StagedDungeonPieceSpec bossRoom =
                pieces(layout, DungeonProgressionRooms.BOSS_ROOM).getFirst();
        helper.assertTrue(place(level, layout, bossRoom) == 1, "The boss room piece must place");
        helper.runAfterDelay(1, () -> enrageFight(helper, bossRoom.boundingBox(), 20));
    }

    /** Waits for the placed boss room's guardian, then takes it to half health and hits it once. */
    private static void enrageFight(
            final @NotNull GameTestHelper helper,
            final @NotNull BoundingBox room,
            final int ticksLeft) {
        final ServerLevel level = helper.getLevel();
        final List<Mob> guardians =
                level.getEntitiesOfClass(
                        Mob.class,
                        AABB.of(room),
                        mob -> mob.entityTags().contains(EnumDungeonGuardian.TAG));
        if (guardians.isEmpty()) {
            helper.assertTrue(ticksLeft > 0, "The boss room must spawn its guardian");
            helper.runAfterDelay(1, () -> enrageFight(helper, room, ticksLeft - 1));
            return;
        }
        final Mob guardian = guardians.getFirst();
        final ServerPlayer player = GameTestPlayers.mockSurvivalPlayerInLevel(helper);
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        player.getAbilities().invulnerable = false;
        player.teleportTo(guardian.getX() + 2.0, guardian.getY(), guardian.getZ());
        final double baseSpeed = guardian.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        final double baseDamage = guardian.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
        guardian.setHealth(guardian.getMaxHealth() * 0.4F);
        guardian.hurtServer(level, level.damageSources().playerAttack(player), 1.0F);
        helper.assertTrue(
                guardian.getAttributeValue(Attributes.MOVEMENT_SPEED) > baseSpeed,
                "A guardian at 40% health must move faster: base "
                        + baseSpeed
                        + ", now "
                        + guardian.getAttributeValue(Attributes.MOVEMENT_SPEED));
        helper.assertTrue(
                guardian.getAttributeValue(Attributes.ATTACK_DAMAGE) >= baseDamage + 2.0,
                "A guardian at 40% health must hit for 2 more: base "
                        + baseDamage
                        + ", now "
                        + guardian.getAttributeValue(Attributes.ATTACK_DAMAGE));
        guardian.discard();
        helper.succeed();
    }

    /**
     * Every theme spawns a wide enough pool that a floor is not one mob repeated, and the owner's
     * shulker rule holds: End City keeps the single shulker entry it has today, at its weight, and
     * no other theme gains a shulker.
     */
    public static void everyThemeSpawnsAWidePoolOfMobs(final @NotNull GameTestHelper helper) {
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            final List<EnumDungeonTheme.WeightedEntitySpec> pool = theme.profile.spawnerMobs();
            final int minimumKinds = theme == EnumDungeonTheme.END_CITY ? 4 : 5;
            helper.assertTrue(
                    pool.size() >= minimumKinds,
                    "%s must spawn at least %d kinds of mob, found %s"
                            .formatted(
                                    theme.getSerializedName(),
                                    minimumKinds,
                                    describeSpawnerPool(pool)));
            final List<EnumDungeonTheme.WeightedEntitySpec> shulkers =
                    pool.stream().filter(mob -> mob.entity().equals("minecraft:shulker")).toList();
            if (theme == EnumDungeonTheme.END_CITY) {
                helper.assertTrue(
                        shulkers.size() == 1 && shulkers.getFirst().weight() == 3,
                        "End City keeps its one shulker entry at weight 3, found "
                                + describeSpawnerPool(pool));
            } else {
                helper.assertTrue(
                        shulkers.isEmpty(),
                        "%s must not spawn shulkers, found %s"
                                .formatted(theme.getSerializedName(), describeSpawnerPool(pool)));
            }
            // The tiers add a veteran and a heavyweight: neither may be a shulker, so the count
            // stays what the theme's own pool says at every floor.
            for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
                final List<EnumDungeonTheme.WeightedEntitySpec> tiered =
                        DungeonMobTiers.pool(theme, tier.tier);
                final int shulkerWeight =
                        tiered.stream()
                                .filter(mob -> mob.entity().equals("minecraft:shulker"))
                                .mapToInt(EnumDungeonTheme.WeightedEntitySpec::weight)
                                .sum();
                helper.assertTrue(
                        shulkerWeight == (theme == EnumDungeonTheme.END_CITY ? 3 : 0),
                        "%s at tier %d must have a shulker weight of %d, found %s"
                                .formatted(
                                        theme.getSerializedName(),
                                        tier.tier,
                                        theme == EnumDungeonTheme.END_CITY ? 3 : 0,
                                        describeSpawnerPool(tiered)));
            }
        }
        helper.succeed();
    }

    /** A spawner pool as {@code [minecraft:zombiex4, ...]}, for a failure message. */
    private static @NotNull String describeSpawnerPool(
            final @NotNull List<EnumDungeonTheme.WeightedEntitySpec> pool) {
        return pool.stream().map(mob -> mob.entity() + "x" + mob.weight()).toList().toString();
    }

    /**
     * A dungeon spawner rolls a wider pool the deeper the floor is: exactly the theme's own mobs
     * and the tier mobs due by then at tiers 1 and 2, its veteran added from tier 3 and its
     * heavyweight from tier 4, with the theme's own mobs never dropped, and the tier on every entry
     * so the caps still read it.
     */
    public static void dungeonSpawnersScaleTheirPoolWithTheTier(
            final @NotNull GameTestHelper helper) {
        final RandomSource random = RandomSource.create(4242L);
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            final Map<String, Integer> base = new LinkedHashMap<>();
            for (final EnumDungeonTheme.WeightedEntitySpec mob : theme.profile.spawnerMobs()) {
                base.merge(mob.entity(), mob.weight(), Integer::sum);
            }
            final String veteran = "minecraft:" + DungeonMobTiers.veteran(theme);
            final String heavyweight = "minecraft:" + DungeonMobTiers.heavyweight(theme);
            for (int tier = 1; tier <= 5; tier++) {
                final CompoundTag tag = DungeonSpawners.spawnerTag(theme, tier, 1, random);
                final Map<String, Integer> potentials = spawnerPotentials(tag);
                final String where = "%s tier %d".formatted(theme.getSerializedName(), tier);
                if (tier < DungeonMobTiers.VETERAN_TIER) {
                    final Map<String, Integer> due = new LinkedHashMap<>(base);
                    for (final EnumDungeonTheme.TieredEntitySpec mob : theme.profile.tierMobs()) {
                        if (tier >= mob.minTier()) {
                            due.merge(mob.entity(), mob.weight(), Integer::sum);
                        }
                    }
                    helper.assertTrue(
                            potentials.equals(due),
                            where
                                    + " must roll exactly the theme's own pool and its tier mobs"
                                    + " due by now: "
                                    + potentials);
                }
                for (final Map.Entry<String, Integer> mob : base.entrySet()) {
                    helper.assertTrue(
                            potentials.getOrDefault(mob.getKey(), 0) >= mob.getValue(),
                            where
                                    + " must still roll "
                                    + mob.getKey()
                                    + " at least "
                                    + mob.getValue()
                                    + " wide: "
                                    + potentials);
                }
                final int veteranWeight =
                        base.getOrDefault(veteran, 0) + DungeonMobTiers.VETERAN_WEIGHT;
                final int heavyweightWeight =
                        base.getOrDefault(heavyweight, 0) + DungeonMobTiers.HEAVYWEIGHT_WEIGHT;
                if (tier >= DungeonMobTiers.VETERAN_TIER) {
                    helper.assertTrue(
                            potentials.getOrDefault(veteran, 0) >= veteranWeight,
                            where
                                    + " must roll its veteran "
                                    + veteran
                                    + " at weight "
                                    + veteranWeight
                                    + ": "
                                    + potentials);
                } else {
                    helper.assertTrue(
                            potentials.getOrDefault(veteran, 0) < veteranWeight,
                            where
                                    + " must not roll its veteran "
                                    + veteran
                                    + " yet: "
                                    + potentials);
                }
                if (tier >= DungeonMobTiers.HEAVYWEIGHT_TIER) {
                    helper.assertTrue(
                            potentials.getOrDefault(heavyweight, 0) >= heavyweightWeight,
                            where
                                    + " must roll its heavyweight "
                                    + heavyweight
                                    + " at weight "
                                    + heavyweightWeight
                                    + ": "
                                    + potentials);
                } else {
                    helper.assertTrue(
                            potentials.getOrDefault(heavyweight, 0) < heavyweightWeight,
                            where
                                    + " must not roll its heavyweight "
                                    + heavyweight
                                    + " yet: "
                                    + potentials);
                }
                helper.assertTrue(
                        potentials.containsKey(spawnDataEntity(tag)),
                        where + " must spawn from its own pool: " + spawnDataEntity(tag));
                helper.assertTrue(
                        spawnerPotentialsCarryTier(tag, Math.clamp(tier, 1, 5)),
                        where + " must keep its tier on every spawn potential");
            }
        }
        helper.succeed();
    }

    /** A mob type a theme's spawners gain from {@code tier} (A-1036), with its namespace. */
    private record NewMobType(@NotNull String theme, @NotNull String mob, int tier) {}

    private static final @NotNull List<NewMobType> NEW_MOB_TYPES =
            List.of(
                    new NewMobType("stronghold", "minecraft:vindicator", 2),
                    new NewMobType("stronghold", "minecraft:evoker", 4),
                    new NewMobType("cobblestone", "minecraft:vindicator", 3),
                    new NewMobType("cobblestone", "minecraft:evoker", 5),
                    new NewMobType("copper", "minecraft:breeze", 3),
                    new NewMobType("dripstone", "minecraft:breeze", 4),
                    new NewMobType("end_stone", "minecraft:breeze", 3),
                    new NewMobType("crimson_forest", "minecraft:hoglin", 2),
                    new NewMobType("crimson_forest", "minecraft:zoglin", 5),
                    new NewMobType("bastion", "minecraft:hoglin", 3),
                    new NewMobType("bastion", "minecraft:zoglin", 5),
                    new NewMobType("sculk", "minecraft:creaking", 4),
                    new NewMobType("end_city", "minecraft:phantom", 4));

    /**
     * A theme's new mob types join its spawners' pool at their own tier and never below it: a
     * stronghold spawner rolls vindicators from tier 2 and evokers from tier 4, and a tier-1
     * stronghold spawner rolls neither.
     */
    public static void themesAddTheirNewMobTypesFromTheirTier(
            final @NotNull GameTestHelper helper) {
        final RandomSource random = RandomSource.create(1036L);
        for (final NewMobType row : NEW_MOB_TYPES) {
            final EnumDungeonTheme theme = EnumDungeonTheme.find(row.theme()).orElseThrow();
            for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
                final String where = "%s tier %d".formatted(row.theme(), tier.tier);
                final List<EnumDungeonTheme.WeightedEntitySpec> pool =
                        DungeonMobTiers.pool(theme, tier.tier);
                final int pooled = poolWeight(pool, row.mob());
                final int rolled =
                        spawnerPotentials(DungeonSpawners.spawnerTag(theme, tier.tier, 1, random))
                                .getOrDefault(row.mob(), 0);
                if (tier.tier >= row.tier()) {
                    helper.assertTrue(
                            pooled > 0 && rolled == pooled,
                            where
                                    + " must roll "
                                    + row.mob()
                                    + " (spawner rolls it at "
                                    + rolled
                                    + "): "
                                    + describeSpawnerPool(pool));
                } else {
                    helper.assertTrue(
                            pooled == 0 && rolled == 0,
                            where
                                    + " must not roll "
                                    + row.mob()
                                    + " below tier "
                                    + row.tier()
                                    + " (spawner rolls it at "
                                    + rolled
                                    + "): "
                                    + describeSpawnerPool(pool));
                }
            }
        }
        helper.succeed();
    }

    /**
     * Every new mob type spawns from a spawner of its theme at its first tier, in the room the
     * other spawner tests share: vanilla's spawner checks (light, block below, collision) let a
     * vindicator, an evoker, a breeze, a hoglin, a zoglin, a creaking and a phantom spawn there.
     */
    public static void newMobTypesSpawnFromTheirThemesSpawner(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos spawner = darkSpawnerRoom(level, helper);
        joinMockPlayer(helper, spawner.offset(1, 0, 0));
        whenSpawnerTicks(
                helper,
                level,
                spawner,
                () -> {
                    for (final NewMobType row : NEW_MOB_TYPES) {
                        final EnumDungeonTheme theme =
                                EnumDungeonTheme.find(row.theme()).orElseThrow();
                        helper.assertTrue(
                                poolWeight(DungeonMobTiers.pool(theme, row.tier()), row.mob()) > 0,
                                "%s tier %d must roll %s"
                                        .formatted(row.theme(), row.tier(), row.mob()));
                        final Mob mob =
                                spawnFromSpawner(level, spawner, row.mob(), row.tier(), theme);
                        helper.assertTrue(
                                BuiltInRegistries.ENTITY_TYPE
                                        .getKey(mob.getType())
                                        .toString()
                                        .equals(row.mob()),
                                "%s tier %d spawned %s instead of %s"
                                        .formatted(
                                                row.theme(), row.tier(), mob.getType(), row.mob()));
                    }
                    for (final Mob leftover :
                            level.getEntitiesOfClass(Mob.class, spawnerArea(spawner))) {
                        leftover.discard();
                    }
                    helper.succeed();
                });
    }

    /** The summed weight of {@code mob} in {@code pool}. */
    private static int poolWeight(
            final @NotNull List<EnumDungeonTheme.WeightedEntitySpec> pool,
            final @NotNull String mob) {
        return pool.stream()
                .filter(spec -> spec.entity().equals(mob))
                .mapToInt(EnumDungeonTheme.WeightedEntitySpec::weight)
                .sum();
    }

    /**
     * A pool entry A-1036 added with a rider or with gear from an equipment loot table, with the
     * theme that spawns it and its first tier; a null rider or equipment means none.
     */
    private record SpecialMobType(
            @NotNull String theme,
            @NotNull String mob,
            @Nullable String rider,
            @Nullable String equipment,
            int tier) {}

    private static final @NotNull List<SpecialMobType> SPECIAL_MOB_TYPES =
            List.of(
                    new SpecialMobType(
                            "ocean_ruin",
                            "minecraft:drowned",
                            null,
                            "procedural_dungeon:equipment/trident_drowned",
                            3),
                    new SpecialMobType(
                            "cobblestone",
                            "minecraft:skeleton_horse",
                            "minecraft:skeleton",
                            null,
                            4),
                    new SpecialMobType(
                            "soul_sand_valley",
                            "minecraft:skeleton_horse",
                            "minecraft:skeleton",
                            null,
                            4),
                    new SpecialMobType("frozen", "minecraft:spider", "minecraft:stray", null, 4));

    /**
     * A mounted or armed entry joins its theme's spawner pool at its tier and never below it, and
     * its entity tag stays one vanilla still finalizes: a skeleton horseman's tag holds the horse,
     * its rider and the dungeon's markers, nothing else.
     */
    public static void mountedAndArmedMobTypesJoinTheirPoolFromTheirTier(
            final @NotNull GameTestHelper helper) {
        final RandomSource random = RandomSource.create(1036L);
        for (final SpecialMobType row : SPECIAL_MOB_TYPES) {
            final EnumDungeonTheme theme = EnumDungeonTheme.find(row.theme()).orElseThrow();
            for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
                final CompoundTag tag = DungeonSpawners.spawnerTag(theme, tier.tier, 1, random);
                final CompoundTag entry = specialEntry(tag, row);
                final String where = "%s tier %d %s".formatted(row.theme(), tier.tier, row);
                if (tier.tier < row.tier()) {
                    helper.assertTrue(
                            entry == null,
                            where + " must not be in the spawner's pool below its tier: " + entry);
                    continue;
                }
                helper.assertTrue(
                        entry != null,
                        where
                                + " must be in the spawner's pool: "
                                + tag.getListOrEmpty("SpawnPotentials"));
                helper.assertTrue(
                        DungeonSpawners.markerOnlyEntityTag(entry.getCompoundOrEmpty("entity")),
                        where
                                + " must keep an entity tag vanilla finalizes: "
                                + entry.getCompoundOrEmpty("entity"));
            }
        }
        helper.succeed();
    }

    /**
     * Each mounted or armed entry spawns from its theme's spawner at its first tier as it is meant
     * to: the drowned holds a trident, and the rider sits on its mount, finalized by vanilla like
     * the mount (a skeleton or stray rider holds its bow).
     */
    public static void mountedAndArmedMobTypesSpawnWithTheirRiderAndGear(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos spawner = darkSpawnerRoom(level, helper);
        joinMockPlayer(helper, spawner.offset(1, 0, 0));
        whenSpawnerTicks(
                helper,
                level,
                spawner,
                () -> {
                    for (final SpecialMobType row : SPECIAL_MOB_TYPES) {
                        final Mob mob = spawnSpecialFromSpawner(level, spawner, row);
                        final String where =
                                "%s tier %d %s".formatted(row.theme(), row.tier(), row);
                        if (row.equipment() != null) {
                            helper.assertTrue(
                                    mob.getMainHandItem().is(Items.TRIDENT),
                                    where + " must hold a trident: " + mob.getMainHandItem());
                        }
                        if (row.rider() != null) {
                            final Entity rider = mob.getFirstPassenger();
                            helper.assertTrue(
                                    rider instanceof Mob
                                            && BuiltInRegistries.ENTITY_TYPE
                                                    .getKey(rider.getType())
                                                    .toString()
                                                    .equals(row.rider()),
                                    where + " must carry its rider, found " + rider);
                            helper.assertTrue(
                                    ((Mob) rider).getMainHandItem().is(Items.BOW),
                                    where
                                            + " must have a finalized rider holding a bow: "
                                            + ((Mob) rider).getMainHandItem());
                        }
                    }
                    for (final Entity leftover :
                            level.getEntitiesOfClass(Entity.class, spawnerArea(spawner))) {
                        if (!(leftover instanceof Player)) {
                            leftover.discard();
                        }
                    }
                    helper.succeed();
                });
    }

    /** The spawn data of {@code row}'s entry among a spawner tag's potentials, or null. */
    private static @Nullable CompoundTag specialEntry(
            final @NotNull CompoundTag tag, final @NotNull SpecialMobType row) {
        final ListTag entries = tag.getListOrEmpty("SpawnPotentials");
        for (int index = 0; index < entries.size(); index++) {
            final CompoundTag data = entries.getCompoundOrEmpty(index).getCompoundOrEmpty("data");
            final CompoundTag entity = data.getCompoundOrEmpty("entity");
            final String rider =
                    entity.getListOrEmpty("Passengers").getCompoundOrEmpty(0).getStringOr("id", "");
            final String equipment =
                    data.getCompoundOrEmpty("equipment").getStringOr("loot_table", "");
            if (entity.getStringOr("id", "").equals(row.mob())
                    && rider.equals(row.rider() == null ? "" : row.rider())
                    && equipment.equals(row.equipment() == null ? "" : row.equipment())) {
                return data;
            }
        }
        return null;
    }

    /**
     * Spawns {@code row}'s entry from its theme's own spawner at its first tier, with only that
     * entry left in the pool and the delays and range shortened as {@link #spawnFromSpawner} does.
     * A spawn that never happens throws an exception, for the reason given there.
     */
    private static @NotNull Mob spawnSpecialFromSpawner(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final @NotNull SpecialMobType row) {
        for (final Entity leftover : level.getEntitiesOfClass(Entity.class, spawnerArea(pos))) {
            if (!(leftover instanceof Player)) {
                leftover.discard();
            }
        }
        final EnumDungeonTheme theme = EnumDungeonTheme.find(row.theme()).orElseThrow();
        final CompoundTag tag =
                DungeonSpawners.spawnerTag(theme, row.tier(), 1, RandomSource.create(1036L));
        final CompoundTag entry = specialEntry(tag, row);
        if (entry == null) {
            throw new IllegalStateException(row + " is not in its theme's spawner pool");
        }
        final CompoundTag only = new CompoundTag();
        only.putInt("weight", 1);
        only.put("data", entry.copy());
        final ListTag potentials = new ListTag();
        potentials.add(only);
        tag.put("SpawnPotentials", potentials);
        tag.put("SpawnData", entry.copy());
        tag.putInt("MinSpawnDelay", 0);
        tag.putInt("MaxSpawnDelay", 0);
        tag.putInt("SpawnCount", 1);
        tag.putInt("SpawnRange", 1);
        tag.putInt("MaxNearbyEntities", 64);
        tag.putInt("RequiredPlayerRange", 64);
        level.setBlock(pos, Blocks.SPAWNER.defaultBlockState(), 3);
        if (!(level.getBlockEntity(pos) instanceof SpawnerBlockEntity spawner)) {
            throw new IllegalStateException("A spawner block must have a spawner block entity");
        }
        spawner.loadWithComponents(
                TagValueInput.create(new ProblemReporter.Collector(), level.registryAccess(), tag));
        final EntityType<?> type =
                BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(row.mob()));
        for (int attempt = 0; attempt < 64; attempt++) {
            spawner.getSpawner().serverTick(level, pos);
            for (final Mob spawned : level.getEntitiesOfClass(Mob.class, spawnerArea(pos))) {
                if (spawned.getType() == type) {
                    return spawned;
                }
            }
        }
        throw new IllegalStateException("The dungeon spawner never spawned " + row);
    }

    /** Whether every spawn potential carries {@code tier} in its entity tag. */
    private static boolean spawnerPotentialsCarryTier(
            final @NotNull CompoundTag tag, final int tier) {
        final ListTag entries = tag.getListOrEmpty("SpawnPotentials");
        for (int index = 0; index < entries.size(); index++) {
            final int carried =
                    entries.getCompoundOrEmpty(index)
                            .getCompoundOrEmpty("data")
                            .getCompoundOrEmpty("entity")
                            .getIntOr(FusedDungeonProcessor.SPAWNER_TIER_TAG, 0);
            if (carried != tier) {
                return false;
            }
        }
        return true;
    }

    /** A spawner tag's spawn potentials as {@code id -> weight}. */
    private static @NotNull Map<String, Integer> spawnerPotentials(final @NotNull CompoundTag tag) {
        final Map<String, Integer> potentials = new LinkedHashMap<>();
        final ListTag entries = tag.getListOrEmpty("SpawnPotentials");
        for (int index = 0; index < entries.size(); index++) {
            final CompoundTag entry = entries.getCompoundOrEmpty(index);
            final String entity =
                    entry.getCompoundOrEmpty("data")
                            .getCompoundOrEmpty("entity")
                            .getStringOr("id", "");
            potentials.merge(entity, entry.getIntOr("weight", 0), Integer::sum);
        }
        return potentials;
    }

    /** The id a spawner tag spawns next. */
    private static @NotNull String spawnDataEntity(final @NotNull CompoundTag tag) {
        return tag.getCompoundOrEmpty("SpawnData")
                .getCompoundOrEmpty("entity")
                .getStringOr("id", "");
    }

    /**
     * A dungeon spawner's mobs carry the floor's tier on their body: the undead wear two more
     * armour and move six percent faster on a top-tier floor than on the first, and about one
     * skeleton in ten spawns on a tier-4 floor with Speed while none does on a tier-2 floor.
     */
    public static void dungeonSpawnerMobsGainFamilyTraitsByTier(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos spawner = darkSpawnerRoom(level, helper);
        joinMockPlayer(helper, spawner.offset(1, 0, 0));
        whenSpawnerTicks(helper, level, spawner, () -> familyTraits(helper, level, spawner));
    }

    /** Measures the traits of mobs a spawner rolls at the first and the last tier. */
    private static void familyTraits(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner) {
        double armourFirst = Double.MAX_VALUE;
        double armourTop = Double.MAX_VALUE;
        double speedFirst = Double.MAX_VALUE;
        double speedTop = Double.MAX_VALUE;
        for (int index = 0; index < 8; index++) {
            final Mob first = spawnFromSpawner(level, spawner, "minecraft:zombie", 1);
            armourFirst = Math.min(armourFirst, first.getAttributeValue(Attributes.ARMOR));
            speedFirst = Math.min(speedFirst, first.getAttributeValue(Attributes.MOVEMENT_SPEED));
            final Mob top = spawnFromSpawner(level, spawner, "minecraft:zombie", 5);
            armourTop = Math.min(armourTop, top.getAttributeValue(Attributes.ARMOR));
            speedTop = Math.min(speedTop, top.getAttributeValue(Attributes.MOVEMENT_SPEED));
        }
        helper.assertTrue(
                armourTop >= armourFirst + 2.0,
                "A tier-5 undead must wear 2 more armour than a tier-1 one: tier 1 "
                        + armourFirst
                        + ", tier 5 "
                        + armourTop);
        helper.assertTrue(
                speedTop >= speedFirst * 1.05,
                "A tier-5 undead must move 6% faster than a tier-1 one: tier 1 "
                        + speedFirst
                        + ", tier 5 "
                        + speedTop);
        // A mob read back from its saved data (a chunk reload) keeps the tier's mark. It has not
        // ticked, so its worn gear has added nothing: only the base value and the mark are there.
        final Mob back = reloaded(level, spawnFromSpawner(level, spawner, "minecraft:zombie", 5));
        helper.assertTrue(
                back.getAttributeValue(Attributes.ARMOR)
                        >= back.getAttribute(Attributes.ARMOR).getBaseValue() + 2.0,
                "A tier-5 undead must keep its 2 more armour after a reload: base "
                        + back.getAttribute(Attributes.ARMOR).getBaseValue()
                        + ", now "
                        + back.getAttributeValue(Attributes.ARMOR));
        helper.assertTrue(
                back.getAttributeValue(Attributes.MOVEMENT_SPEED)
                        >= back.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() * 1.05,
                "A tier-5 undead must keep its 6% more speed after a reload: base "
                        + back.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue()
                        + ", now "
                        + back.getAttributeValue(Attributes.MOVEMENT_SPEED));

        int sped = 0;
        for (int index = 0; index < 100; index++) {
            if (spawnFromSpawner(level, spawner, "minecraft:skeleton", 4)
                    .hasEffect(MobEffects.SPEED)) {
                sped++;
            }
        }
        helper.assertTrue(
                sped >= 2 && sped <= 30,
                "About one skeleton in ten must spawn with Speed at tier 4, found "
                        + sped
                        + " of 100");

        int spedEarly = 0;
        for (int index = 0; index < 20; index++) {
            if (spawnFromSpawner(level, spawner, "minecraft:skeleton", 2)
                    .hasEffect(MobEffects.SPEED)) {
                spedEarly++;
            }
        }
        helper.assertTrue(
                spedEarly == 0,
                "No skeleton may spawn with Speed at tier 2, found " + spedEarly + " of 20");
        helper.succeed();
    }

    /**
     * One spawner mob in twelve is an elite from tier 3: half again the health, two more armour, a
     * name and one potion effect, and it pays out twice the experience and an extra roll of its
     * theme's hallway loot. Below tier 3 there are none.
     */
    public static void dungeonSpawnersRollElitesFromTheThirdTier(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos spawner = darkSpawnerRoom(level, helper);
        final ServerPlayer player = joinMockPlayer(helper, spawner.offset(1, 0, 0));
        whenSpawnerTicks(helper, level, spawner, () -> eliteRolls(helper, level, spawner, player));
    }

    /**
     * The room the spawner tests share must let the tallest and widest dungeon mob spawn, or a test
     * that needs one fails by chance: a spawner picks its position at random around itself, and in
     * a room whose ceiling sits just above a wither skeleton's head most of the picks collide.
     */
    public static void dungeonSpawnerRoomSpawnsTheTallestMobEveryTime(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos spawner = darkSpawnerRoom(level, helper);
        joinMockPlayer(helper, spawner.offset(1, 0, 0));
        whenSpawnerTicks(
                helper,
                level,
                spawner,
                () -> {
                    final int trials = 200;
                    int missed = 0;
                    for (int trial = 0; trial < trials; trial++) {
                        try {
                            spawnFromSpawner(level, spawner, "minecraft:wither_skeleton", 3);
                        } catch (AssertionError neverSpawned) {
                            missed++;
                        }
                    }
                    helper.assertTrue(
                            missed == 0,
                            "A spawner room must spawn a wither skeleton every time, but "
                                    + missed
                                    + " of "
                                    + trials
                                    + " spawners never did");
                    helper.succeed();
                });
    }

    /** Counts the elites a tier-3 spawner rolls, then kills one and looks at what it left. */
    private static void eliteRolls(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner,
            final @NotNull ServerPlayer player) {
        final EnumDungeonTheme theme = EnumDungeonTheme.find("cobblestone").orElseThrow();
        double plainHealth = 0.0;
        double plainArmour = 0.0;
        boolean plainSeen = false;
        int elites = 0;
        String eliteProblem = null;
        for (int index = 0; index < 120; index++) {
            final Mob zombie = spawnFromSpawner(level, spawner, "minecraft:zombie", 3, theme);
            if (DungeonMobEffects.elite(zombie)) {
                elites++;
                // An elite before any plain mob has nothing to be compared with.
                if (eliteProblem == null && plainSeen) {
                    eliteProblem = eliteProblem(zombie, plainHealth, plainArmour);
                    if (eliteProblem.isEmpty()) {
                        // A mob read back from its data has not ticked yet, so its worn gear has
                        // not added its armour: only the base value and the elite's own are there.
                        final Mob back = reloaded(level, zombie);
                        eliteProblem =
                                eliteProblem(
                                        back,
                                        plainHealth,
                                        back.getAttribute(Attributes.ARMOR).getBaseValue());
                        if (!eliteProblem.isEmpty()) {
                            eliteProblem = "After a reload: " + eliteProblem;
                        }
                    }
                }
            } else {
                plainHealth = plainHealthOf(zombie);
                plainArmour = plainArmourOf(zombie);
                plainSeen = true;
            }
        }
        helper.assertTrue(
                elites >= 2 && elites <= 25,
                "About one spawner mob in twelve must be an elite from tier 3, found "
                        + elites
                        + " of 120");
        helper.assertTrue(
                eliteProblem != null,
                "A tier-3 spawner must roll a plain mob and then an elite to judge them by");
        helper.assertTrue(eliteProblem.isEmpty(), eliteProblem);
        leaderBonusLeavesTheEliteElite(helper, level, spawner, theme);

        int early = 0;
        for (int index = 0; index < 60; index++) {
            if (DungeonMobEffects.elite(
                    spawnFromSpawner(level, spawner, "minecraft:zombie", 2, theme))) {
                early++;
            }
        }
        helper.assertTrue(early == 0, "No tier-2 spawner mob may be an elite, found " + early);
        int unthemed = 0;
        for (int index = 0; index < 60; index++) {
            if (DungeonMobEffects.elite(spawnFromSpawner(level, spawner, "minecraft:zombie", 3))) {
                unthemed++;
            }
        }
        helper.assertTrue(
                unthemed == 0,
                "A spawner that names no theme must roll no elite, found " + unthemed);

        final int plainXp = experienceOfAKill(level, spawner, player, theme, false);
        final int eliteXp = experienceOfAKill(level, spawner, player, theme, true);
        helper.assertTrue(
                plainXp > 0 && eliteXp == plainXp * 2,
                "An elite must pay twice the experience of the same mob: plain "
                        + plainXp
                        + ", elite "
                        + eliteXp);

        final Mob elite = spawnElite(level, spawner, theme, true);
        for (final ItemEntity leftover :
                level.getEntitiesOfClass(ItemEntity.class, spawnerArea(spawner))) {
            leftover.discard();
        }
        final int itemsBefore =
                level.getEntitiesOfClass(ItemEntity.class, spawnerArea(spawner)).size();
        DungeonElites.onDeath(level, elite, level.damageSources().playerAttack(player));
        int itemsAfter = level.getEntitiesOfClass(ItemEntity.class, spawnerArea(spawner)).size();
        helper.assertTrue(
                itemsBefore == 0 && itemsAfter == 0,
                "An elite not killed by a player must leave no extra loot: items "
                        + itemsBefore
                        + " -> "
                        + itemsAfter);
        elite.hurtServer(level, level.damageSources().playerAttack(player), 1000.0F);
        itemsAfter = level.getEntitiesOfClass(ItemEntity.class, spawnerArea(spawner)).size();
        helper.assertTrue(
                itemsAfter >= 3,
                "An elite killed by a player must leave its theme's extra loot roll, found "
                        + itemsAfter
                        + " item stacks");

        // A spawner never runs out, so it pays its loot only for so many elites.
        DungeonElites.clear();
        // The cap is three kills (docs/GAMEPLAY.md), written out here so that raising the constant
        // is a decision this test notices.
        helper.assertTrue(
                DungeonElites.LOOT_KILLS_PER_SPAWNER == 3,
                "A spawner pays its elite loot for three kills, not "
                        + DungeonElites.LOOT_KILLS_PER_SPAWNER);
        for (int kill = 1; kill <= 5; kill++) {
            final int stacks = itemsLeftByAKill(level, spawner, player, theme);
            final boolean pays = kill <= 3;
            helper.assertTrue(
                    pays ? stacks >= 3 : stacks == 0,
                    "Elite kill "
                            + kill
                            + " of one spawner must "
                            + (pays
                                    ? "leave its loot roll"
                                    : "leave no loot (the spawner's cap is "
                                            + DungeonElites.LOOT_KILLS_PER_SPAWNER
                                            + ")")
                            + ", but left "
                            + stacks
                            + " item stacks");
        }

        // Each spawner has its own three: a neighbour that never paid still pays, and stops at
        // three as well, while the first spawner stays spent.
        // (one block up, so that its mobs and loot stay inside this test's own room)
        final BlockPos neighbour = spawner.above();
        for (int kill = 1; kill <= 4; kill++) {
            final int stacks = itemsLeftByAKill(level, neighbour, player, theme);
            helper.assertTrue(
                    kill <= 3 ? stacks >= 3 : stacks == 0,
                    "Elite kill "
                            + kill
                            + " of a second spawner must "
                            + (kill <= 3 ? "leave its own loot roll" : "leave no loot")
                            + ", but left "
                            + stacks
                            + " item stacks");
        }
        // The second spawner's block fills the cell the first one spawns into: take it away.
        level.setBlock(neighbour, Blocks.AIR.defaultBlockState(), 3);
        final int spent = itemsLeftByAKill(level, spawner, player, theme);
        helper.assertTrue(
                spent == 0,
                "The first spawner's budget must stay spent after the second's kills, but left "
                        + spent
                        + " item stacks");

        // A run that ended takes its budget with it: the next level to pay drops it, and only it.
        // Another live level with a spent budget (a second run in progress) keeps its budget.
        DungeonElites.clear();
        final MinecraftServer server = level.getServer();
        ResourceKey<Level> other = null;
        for (final ResourceKey<Level> key : server.levelKeys()) {
            if (!key.equals(level.dimension())) {
                other = key;
                break;
            }
        }
        helper.assertTrue(other != null, "The server must have a second live level");
        for (int kill = 1; kill <= DungeonElites.LOOT_KILLS_PER_SPAWNER; kill++) {
            helper.assertTrue(
                    DungeonElites.takeLootKill(server, other, 1L),
                    "Kill " + kill + " of the other live level must pay");
        }
        final ResourceKey<Level> ended =
                ResourceKey.create(Registries.DIMENSION, ProceduralDungeon.of("run_that_ended"));
        helper.assertTrue(server.getLevel(ended) == null, "The ended run's level must not exist");
        DungeonElites.takeLootKill(server, ended, 1L);
        DungeonElites.takeLootKill(server, level.dimension(), 1L);
        helper.assertTrue(
                DungeonElites.paidLevels() == 2,
                "A level that no longer exists must lose its loot budget and a live one must"
                        + " keep it: 2 levels (the test's and the other live one) should have one, but "
                        + DungeonElites.paidLevels()
                        + " do");
        helper.assertTrue(
                !DungeonElites.takeLootKill(server, other, 1L),
                "A live level's spent budget must survive another level's sweep");

        // A spawn that never happens fails its test; it must not end the server.
        Throwable spawnFailure = null;
        try {
            spawnFromSpawner(level, spawner, "minecraft:no_such_mob", 3, theme);
        } catch (Throwable thrown) {
            spawnFailure = thrown;
        }
        helper.assertTrue(spawnFailure != null, "A mob that does not exist must not spawn");
        helper.assertTrue(
                spawnFailure instanceof Exception,
                "A spawn that never happens must throw an exception the framework handles, not "
                        + spawnFailure.getClass().getSimpleName());

        // The embedder chooses the table: BM rolls its own lean tables instead of the hallway's.
        DungeonElites.clear();
        final List<ResourceKey<LootTable>> proposed = new ArrayList<>();
        ProceduralDungeonApi.eliteLoot(
                (where, table) -> {
                    proposed.add(table);
                    return ResourceKey.create(
                            Registries.LOOT_TABLE, ProceduralDungeon.of("no_such_elite_table"));
                });
        final int redirected;
        try {
            redirected = itemsLeftByAKill(level, spawner, player, theme);
        } finally {
            ProceduralDungeonApi.eliteLoot((where, table) -> table);
        }
        helper.assertTrue(
                proposed.size() == 1
                        && proposed.getFirst()
                                .identifier()
                                .equals(ProceduralDungeon.of("hallway_loot/cobblestone/tier_3")),
                "The redirect must be offered the elite's hallway table once, was offered "
                        + proposed);
        helper.assertTrue(
                redirected == 0,
                "An elite must roll the table the redirect returns, but left "
                        + redirected
                        + " item stacks from a table that does not exist");
        helper.succeed();
    }

    /**
     * The item stacks the extra loot of a player's kill of one elite of {@code theme} from {@code
     * spawner} leaves. The elite's own drops (a zombie's rotten flesh) are not counted: the kill is
     * reported to {@link DungeonElites} directly, as the death hook does.
     */
    private static int itemsLeftByAKill(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner,
            final @NotNull ServerPlayer player,
            final @NotNull EnumDungeonTheme theme) {
        final Mob elite = spawnElite(level, spawner, theme, true);
        for (final ItemEntity leftover :
                level.getEntitiesOfClass(ItemEntity.class, spawnerArea(spawner))) {
            leftover.discard();
        }
        elite.setLastHurtByPlayer(player, 100);
        DungeonElites.onDeath(level, elite, level.damageSources().playerAttack(player));
        return level.getEntitiesOfClass(ItemEntity.class, spawnerArea(spawner)).size();
    }

    /** {@code mob} as it comes back from a chunk save and load: a new entity read from its data. */
    static @NotNull Mob reloaded(final @NotNull ServerLevel level, final @NotNull Mob mob) {
        final TagValueOutput output =
                TagValueOutput.createWithContext(
                        new ProblemReporter.Collector(), level.registryAccess());
        mob.saveWithoutId(output);
        return (Mob)
                EntityType.create(
                                mob.getType(),
                                TagValueInput.create(
                                        new ProblemReporter.Collector(),
                                        level.registryAccess(),
                                        output.buildResult()),
                                level,
                                EntitySpawnReason.LOAD)
                        .orElseThrow();
    }

    /**
     * The health of a plain spawner mob of {@code mob}'s kind, to judge an elite against: its own
     * base, never its max health. Vanilla gives a zombie a leader's bonus on a 5% roll scaled by
     * the difficulty it is finalized at ({@code Zombie.handleAttributes}), which multiplies its
     * MAX_HEALTH by one to four; a tier-3 dungeon spawner is finalized at a special multiplier of
     * 0.5 ({@link DungeonSpawners#difficultyFor}), so 2.5% of its plain zombies carry 40 to 100
     * health and none of that kind's elites (base times 1.5, so 30) can be half again them: this
     * test read plain 41.63535690307617 against an elite's 30.0 when its reference happened to be a
     * leader.
     */
    private static double plainHealthOf(final @NotNull Mob mob) {
        return mob.getAttribute(Attributes.MAX_HEALTH).getBaseValue();
    }

    /** As {@link #plainHealthOf}, for armour: a plain mob's own base, not what it wears. */
    private static double plainArmourOf(final @NotNull Mob mob) {
        return mob.getAttribute(Attributes.ARMOR).getBaseValue();
    }

    /**
     * Makes the elite check face the mob a plain reference may not be: a zombie that rolled
     * vanilla's leader health bonus, and so is stronger than the elite itself. The check must still
     * hold, because it judges the elite by the plain mob's base.
     */
    private static void leaderBonusLeavesTheEliteElite(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner,
            final @NotNull EnumDungeonTheme theme) {
        Mob leader = null;
        for (int index = 0; index < 400 && leader == null; index++) {
            final Mob plain = spawnFromSpawner(level, spawner, "minecraft:zombie", 3, theme);
            final AttributeInstance health = plain.getAttribute(Attributes.MAX_HEALTH);
            if (!DungeonMobEffects.elite(plain)
                    && health != null
                    && health.hasModifier(LEADER_ZOMBIE_BONUS)) {
                leader = plain;
            }
        }
        helper.assertTrue(
                leader != null,
                "A plain spawner zombie must roll vanilla's leader health bonus within 400 spawns");
        final Mob champion = spawnElite(level, spawner, theme, true);
        final String problem = eliteProblem(champion, plainHealthOf(leader), plainArmourOf(leader));
        helper.assertTrue(
                problem.isEmpty(),
                "An elite must be half again as strong as a plain zombie even when that zombie"
                        + " rolled the leader bonus (leader "
                        + leader.getMaxHealth()
                        + "): "
                        + problem);
    }

    /** Empty when {@code elite} has every mark an elite carries, or what is missing. */
    private static @NotNull String eliteProblem(
            final @NotNull Mob elite, final double plainHealth, final double plainArmour) {
        if (elite.getMaxHealth() < plainHealth * 1.5) {
            return "An elite must have half again the health: plain "
                    + plainHealth
                    + ", elite "
                    + elite.getMaxHealth();
        }
        if (elite.getAttributeValue(Attributes.ARMOR) < plainArmour + 2.0) {
            return "An elite must wear 2 more armour: plain "
                    + plainArmour
                    + ", elite "
                    + elite.getAttributeValue(Attributes.ARMOR);
        }
        if (!elite.hasCustomName()) {
            return "An elite must carry its own name";
        }
        if (!elite.hasEffect(MobEffects.SPEED)
                && !elite.hasEffect(MobEffects.STRENGTH)
                && !elite.hasEffect(MobEffects.RESISTANCE)) {
            return "An elite must carry one of Speed, Strength or Resistance";
        }
        return "";
    }

    /**
     * Spawns zombies until one is (or is not) an elite, with no gear and grown up so its experience
     * is the same every time.
     */
    private static @NotNull Mob spawnElite(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner,
            final @NotNull EnumDungeonTheme theme,
            final boolean elite) {
        for (int attempt = 0; attempt < 400; attempt++) {
            final Mob zombie = spawnFromSpawner(level, spawner, "minecraft:zombie", 3, theme);
            if (DungeonMobEffects.elite(zombie) == elite) {
                zombie.setBaby(false);
                for (final EquipmentSlot slot : EquipmentSlot.values()) {
                    zombie.setItemSlot(slot, ItemStack.EMPTY);
                }
                return zombie;
            }
        }
        throw new IllegalStateException(
                "No " + (elite ? "elite" : "plain") + " zombie in 400 spawns");
    }

    /** The experience a player's kill of one gearless zombie leaves, as the player collects it. */
    private static int experienceOfAKill(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner,
            final @NotNull ServerPlayer player,
            final @NotNull EnumDungeonTheme theme,
            final boolean elite) {
        final Mob zombie = spawnElite(level, spawner, theme, elite);
        for (final ExperienceOrb orb :
                level.getEntitiesOfClass(ExperienceOrb.class, spawnerArea(spawner))) {
            orb.discard();
        }
        zombie.hurtServer(level, level.damageSources().playerAttack(player), 1000.0F);
        // Orbs of one value merge into one orb with a count, so the points are read the way the
        // player collects them: one touch at a time until the orb is gone.
        final int before = player.totalExperience;
        for (final ExperienceOrb orb :
                level.getEntitiesOfClass(ExperienceOrb.class, spawnerArea(spawner))) {
            while (!orb.isRemoved()) {
                player.takeXpDelay = 0;
                orb.playerTouch(player);
            }
        }
        return player.totalExperience - before;
    }

    /** Waits for the placed boss room's guardian, then fights it. */
    private static void startFight(
            final @NotNull GameTestHelper helper,
            final @NotNull BoundingBox room,
            final int ticksLeft,
            final boolean kiting) {
        final ServerLevel level = helper.getLevel();
        final List<Mob> guardians =
                level.getEntitiesOfClass(
                        Mob.class,
                        AABB.of(room),
                        mob -> mob.entityTags().contains(EnumDungeonGuardian.TAG));
        if (guardians.isEmpty()) {
            helper.assertTrue(ticksLeft > 0, "The boss room must spawn its guardian");
            helper.runAfterDelay(1, () -> startFight(helper, room, ticksLeft - 1, kiting));
            return;
        }
        final Mob guardian = guardians.getFirst();
        final BlockPos corner =
                cornerOfRoom(level, EnumDungeonGuardian.home(guardian).orElseThrow());
        guardian.teleportTo(corner.getX() + 0.5, corner.getY(), corner.getZ() + 0.5);
        guardian.setDeltaMovement(Vec3.ZERO);
        final ServerPlayer player = GameTestPlayers.mockSurvivalPlayerInLevel(helper);
        // A mob refuses to attack a player in a peaceful level or an invulnerable one, and both a
        // GameTest level's difficulty and a mock player's abilities can be either.
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        player.getAbilities().invulnerable = false;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        player.teleportTo(
                corner.getX() + 0.5 + (kiting ? 2.8 : 2.7), corner.getY(), corner.getZ() + 0.5);
        guardian.setTarget(player);
        level.setChunkForced(corner.getX() >> 4, corner.getZ() >> 4, true);
        beginFightWhenVulnerable(helper, guardian, player, corner, kiting, 0);
    }

    /**
     * Waits out the join invulnerability a mock player carries: a player whose client never loads
     * is invulnerable to every damage source for the 60 ticks after it joins ({@code
     * ServerPlayer#isInvulnerableTo} refuses while {@code hasClientLoaded} is false), and a fight
     * begun inside that window would measure a player no real fight ever faces. The guardian is not
     * ticked while the harness waits, so it holds the corner it was put in.
     */
    private static void beginFightWhenVulnerable(
            final @NotNull GameTestHelper helper,
            final @NotNull Mob guardian,
            final @NotNull ServerPlayer player,
            final @NotNull BlockPos corner,
            final boolean kiting,
            final int waited) {
        if (!player.connection.hasClientLoaded()) {
            helper.assertTrue(waited < 100, "The mock player never became vulnerable");
            helper.runAfterDelay(
                    1,
                    () ->
                            beginFightWhenVulnerable(
                                    helper, guardian, player, corner, kiting, waited + 1));
            return;
        }
        new CornerFight(guardian, player, corner, kiting).tick(helper);
    }

    /** A room's inner corner: walk west, then north, while the floor ahead is open air. */
    private static @NotNull BlockPos cornerOfRoom(
            final @NotNull ServerLevel level, final @NotNull BlockPos from) {
        BlockPos corner = from;
        for (int step = 0; step < 32 && openStandingCell(level, corner.west()); step++) {
            corner = corner.west();
        }
        for (int step = 0; step < 32 && openStandingCell(level, corner.north()); step++) {
            corner = corner.north();
        }
        return corner;
    }

    /** Whether a mob of ordinary height can stand in {@code feet}. */
    private static boolean openStandingCell(
            final @NotNull ServerLevel level, final @NotNull BlockPos feet) {
        return level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir();
    }

    /**
     * Blocks of rock laid under a room the guardian tests paste into the test level's open air, so
     * a rotted floor cell keeps rock rather than air. One layer is the room's own floor; the rest
     * keep a mob that falls through a hole from dropping out of the world.
     */
    private static final int FLOOR_DEPTH = 4;

    /**
     * The owner's fight: a player holds just outside the guardian's own reach and hits it while the
     * guardian is backed into a corner, giving ground as the guardian closes.
     */
    private static final class CornerFight {
        /** Ticks of fighting before the test gives up. */
        private static final int LIMIT = 380;

        /**
         * Ticks before a kiting fight gives up: the shockwave answers the third hit, at about tick
         * 40, so this ends well inside the test's own deadline when nothing answers.
         */
        private static final int KITING_LIMIT = 120;

        /** Ticks between full-charge sword hits: a sword's 0.625 s attack cooldown, rounded up. */
        private static final int HIT_INTERVAL = 13;

        /** The player's sword reach, so a hit is always one a real player could land. */
        private static final double REACH = 3.0;

        /** Distance from the guardian at which the player gives ground. */
        private static final double STANDING_DISTANCE = 2.7;

        /** Ground given per tick once the guardian is closer than the player wants. */
        private static final double STEP_BACK = 0.3;

        /** How far a pinned guardian may drift from its corner before the harness puts it back. */
        private static final double PIN_TOLERANCE = 0.4;

        /** How far from the corner the player may retreat before the room's far wall stops them. */
        private static final double ROOM_REACH = 7.5;

        /**
         * One hit of a diamond sword: its 7 total attack damage. The mock player's own attack
         * attributes and charge state are not part of what this test measures, so the hit is
         * applied as the damage and knockback {@code Player.attack} produces.
         */
        private static final float PLAYER_DAMAGE = 7.0F;

        /** The extra knock a sprinting full-charge hit adds on top of the base 0.4. */
        private static final double SPRINT_EXTRA = 0.5;

        private final @NotNull Mob guardian;
        private final @NotNull ServerPlayer player;
        private final @NotNull BlockPos corner;
        private final boolean kiting;
        private final @NotNull Vec3 start;
        private final float startingPlayerHealth;
        private final double startingGuardianHealth;
        private int ticks;
        private int hits;
        private int firstPlayerHitTick = -1;
        private int lastTickCount = -1;
        private boolean manualTick;
        private boolean targeted;
        private double closest = Double.MAX_VALUE;
        private double moved = 0.0;
        private double distanceAtHit = -1.0;

        CornerFight(
                final @NotNull Mob guardian,
                final @NotNull ServerPlayer player,
                final @NotNull BlockPos corner,
                final boolean kiting) {
            this.guardian = guardian;
            this.player = player;
            this.corner = corner;
            this.kiting = kiting;
            this.start = guardian.position();
            this.startingPlayerHealth = player.getHealth();
            this.startingGuardianHealth = guardian.getHealth();
        }

        void tick(final @NotNull GameTestHelper helper) {
            this.ticks++;
            // Tick the guardian only when the level did not. A GameTest level ticks an entity only
            // where its own chunk tickets make the position entity-ticking, and a fight driven
            // twice as fast -- or not at all, so the guardian's damage cooldown never runs down and
            // its hits are refused -- would not measure a server's behaviour. Read from tickCount
            // on every tick, because whether the level ticks it changes as chunks load.
            this.manualTick =
                    this.lastTickCount < 0 || this.guardian.tickCount <= this.lastTickCount;
            this.lastTickCount = this.guardian.tickCount;
            if (this.manualTick) {
                this.guardian.tick();
            }
            this.targeted |= this.guardian.getTarget() == this.player;
            this.moved = Math.max(this.moved, this.start.distanceTo(this.guardian.position()));
            final double distance = this.player.distanceTo(this.guardian);
            this.closest = Math.min(this.closest, distance);
            if (this.firstPlayerHitTick < 0
                    && this.player.getHealth() < this.startingPlayerHealth) {
                this.firstPlayerHitTick = this.ticks;
                this.distanceAtHit = distance;
            }
            if (this.firstPlayerHitTick >= 0
                    || !this.guardian.isAlive()
                    || this.ticks >= this.limit()) {
                this.finish(helper);
                return;
            }
            if (this.guardian.getTarget() == null) {
                this.guardian.setTarget(this.player);
            }
            if (this.kiting) {
                this.pinGuardianToCorner();
                if (this.ticks % HIT_INTERVAL == 0) {
                    this.hit(helper);
                }
            } else if (distance <= REACH) {
                if (this.ticks % HIT_INTERVAL == 0) {
                    this.hit(helper);
                } else if (distance < STANDING_DISTANCE) {
                    this.giveGround();
                }
            }
            helper.runAfterDelay(1, () -> this.tick(helper));
        }

        /**
         * Keeps the guardian where the party pinned it, in the corner it was knocked into: the
         * owner's exploit is a party that holds a guardian in a corner and hits it from outside its
         * reach, so the fight must not turn into a chase the harness wins by accident. The player
         * stands {@link #STANDING_DISTANCE} blocks out and never closes.
         */
        private void pinGuardianToCorner() {
            if (this.guardian.position().distanceTo(Vec3.atBottomCenterOf(this.corner))
                    <= PIN_TOLERANCE) {
                return;
            }
            this.guardian.teleportTo(
                    this.corner.getX() + 0.5, this.corner.getY(), this.corner.getZ() + 0.5);
            this.guardian.setDeltaMovement(Vec3.ZERO);
        }

        /** Ticks this fight runs before it gives up. */
        private int limit() {
            return this.kiting ? KITING_LIMIT : LIMIT;
        }

        /**
         * One sprinting, full-charge sword hit: the damage through the normal hurt path, whose own
         * knockback is the base 0.4, then the extra half block a sprint hit adds.
         */
        private void hit(final @NotNull GameTestHelper helper) {
            final DamageSource source = helper.getLevel().damageSources().playerAttack(this.player);
            final double dx = this.player.getX() - this.guardian.getX();
            final double dz = this.player.getZ() - this.guardian.getZ();
            this.guardian.hurtServer(helper.getLevel(), source, PLAYER_DAMAGE);
            this.guardian.knockback(SPRINT_EXTRA, dx, dz, source, PLAYER_DAMAGE, true);
            this.hits++;
        }

        /** Steps away from the guardian, as a player holding max reach does, up to the far wall. */
        private void giveGround() {
            final double x = this.player.getX() + STEP_BACK;
            if (x > this.corner.getX() + 0.5 + ROOM_REACH) {
                return;
            }
            this.player.teleportTo(x, this.player.getY(), this.player.getZ());
        }

        private void finish(final @NotNull GameTestHelper helper) {
            final double damageTaken = this.startingGuardianHealth - this.guardian.getHealth();
            final String measurement =
                    "guardian="
                            + this.guardian.getType().toShortString()
                            + " ticks="
                            + this.ticks
                            + " hits="
                            + this.hits
                            + " guardianDamageTaken="
                            + Math.round(damageTaken)
                            + " guardianHealthLeft="
                            + Math.round(this.guardian.getHealth())
                            + " firstPlayerHitTick="
                            + this.firstPlayerHitTick
                            + " levelTickedManually="
                            + this.manualTick
                            + " closest="
                            + String.format(Locale.ROOT, "%.2f", this.closest)
                            + " moved="
                            + String.format(Locale.ROOT, "%.2f", this.moved)
                            + " targeted="
                            + this.targeted
                            + " distanceAtHit="
                            + String.format(Locale.ROOT, "%.2f", this.distanceAtHit)
                            + " playerHealth="
                            + Math.round(this.player.getHealth());
            ProceduralDungeon.LOGGER.info("cornered_guardian_fight {}", measurement);
            if (this.kiting) {
                helper.assertTrue(
                        this.distanceAtHit >= 2.0,
                        "A guardian hit from "
                                + STANDING_DISTANCE
                                + " blocks must answer with its shockwave, but the player took no"
                                + " damage from outside its reach in "
                                + this.ticks
                                + " ticks: "
                                + measurement);
            } else {
                helper.assertTrue(
                        this.firstPlayerHitTick >= 0,
                        "A guardian driven into a corner and hit from outside its own reach must still"
                                + " fight back, but it dealt no damage in "
                                + this.ticks
                                + " ticks: "
                                + measurement);
            }
            helper.succeed();
        }
    }

    /**
     * Each guardian ignores the share of a knock its kind sets: the boss all of it, so a party
     * cannot shove it into a corner, and the miniboss four fifths.
     */
    public static void guardiansIgnoreTheirKindsKnockback(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos base = helper.absolutePos(BlockPos.ZERO).offset(4096, 0, 4096);
        for (final EnumDungeonGuardian kind : EnumDungeonGuardian.values()) {
            final Mob guardian =
                    kind.spawn(level, base, Rotation.NONE, 1)
                            .orElseThrow(() -> new AssertionError("A " + kind + " must spawn"));
            final double resistance = guardian.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            helper.assertTrue(
                    resistance == kind.knockbackResistance(),
                    "A "
                            + kind
                            + " must ignore "
                            + kind.knockbackResistance()
                            + " of a knock, got "
                            + resistance);
            guardian.discard();
        }
        helper.assertTrue(
                EnumDungeonGuardian.BOSS.knockbackResistance() == 1.0
                        && EnumDungeonGuardian.MINIBOSS.knockbackResistance() == 0.8,
                "The boss must ignore all knockback and the miniboss four fifths");
        helper.succeed();
    }

    /**
     * The boss room's boss bar names the boss and shows its health to the players inside that room
     * only, so it cannot be used to find the room from outside, and it goes as soon as the boss
     * dies.
     */
    public static void bossBarNamesTheBossOnlyInsideItsRoom(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final EnumDungeonTier tier = EnumDungeonTier.TIER_2;
        final BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(0, 0, 2048);
        final StagedDungeonLayout layout =
                GenerateDungeonCommand.compileLayout(
                                level, EnumDungeonTheme.DEEPSLATE, tier, tier.size, origin)
                        .orElseThrow(() -> new AssertionError("Layout must compile"));
        final StagedDungeonPieceSpec bossRoom =
                pieces(layout, DungeonProgressionRooms.BOSS_ROOM).getFirst();
        helper.assertTrue(place(level, layout, bossRoom) == 1, "The boss room piece must place");
        awaitBoss(helper, bossRoom.boundingBox(), 20);
    }

    /**
     * Runs the bar's assertions once the room's guardian exists. Tests share one level and one
     * tick, so a guardian placed by the tick's own placement can arrive a tick after the piece's
     * blocks: wait for it rather than sample it.
     */
    private static void awaitBoss(
            final @NotNull GameTestHelper helper,
            final @NotNull BoundingBox room,
            final int ticksLeft) {
        final List<Mob> guardians =
                helper.getLevel()
                        .getEntitiesOfClass(
                                Mob.class,
                                AABB.of(room),
                                mob -> mob.entityTags().contains(EnumDungeonGuardian.TAG));
        if (guardians.isEmpty()) {
            helper.assertTrue(ticksLeft > 0, "The boss room must spawn its guardian");
            helper.runAfterDelay(1, () -> awaitBoss(helper, room, ticksLeft - 1));
            return;
        }
        final Mob boss = guardians.getFirst();
        final ServerBossEvent bar =
                GuardianBossBar.bar(boss)
                        .orElseThrow(() -> new AssertionError("The boss must get a boss bar"));
        helper.assertTrue(
                Component.literal("Dungeon Warden").equals(bar.getName()),
                "The boss bar must carry the boss's name, got " + bar.getName());
        helper.assertTrue(
                bar.getPlayers().isEmpty(), "No one may see the boss bar before entering the room");

        final BlockPos center = room.getCenter();
        final Vec3 inside = Vec3.atCenterOf(center);
        // Just beyond the room's far wall, beside the room rather than in it.
        final Vec3 outside = new Vec3(room.maxX() + 4.0, center.getY(), center.getZ());
        final ServerPlayer player = GameTestPlayers.mockServerPlayerInLevel(helper);
        try {
            player.snapTo(outside);
            GuardianBossBar.tick(helper.getLevel().getServer());
            helper.assertTrue(
                    bar.getPlayers().isEmpty(),
                    "A player outside the boss room must not see its boss bar");

            player.snapTo(inside);
            GuardianBossBar.tick(helper.getLevel().getServer());
            helper.assertTrue(
                    bar.getPlayers().contains(player),
                    "A player inside the boss room must see its boss bar");
            helper.assertTrue(
                    bar.getProgress() > 0.99F,
                    "The boss bar must start full: the boss is at full health, got "
                            + bar.getProgress());

            player.snapTo(outside);
            GuardianBossBar.tick(helper.getLevel().getServer());
            helper.assertTrue(
                    bar.getPlayers().isEmpty(),
                    "The boss bar must go when the player leaves the room");

            player.snapTo(inside);
            GuardianBossBar.tick(helper.getLevel().getServer());
            helper.assertTrue(
                    bar.getPlayers().contains(player),
                    "The boss bar must come back when the player enters again");

            boss.setHealth(0.0F);
            boss.die(helper.getLevel().damageSources().genericKill());
            GuardianBossBar.tick(helper.getLevel().getServer());
            helper.assertTrue(
                    GuardianBossBar.bar(boss).isEmpty(), "The boss bar must go when the boss dies");
        } finally {
            if (!boss.isRemoved()) {
                boss.discard();
            }
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    public static void trialSpawnersEjectTieredDungeonLoot(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final EnumDungeonTier tier = EnumDungeonTier.TIER_4;
        final ResourceKey<StructureTemplatePool> roomPool =
                RegistryKeyUtils.create(
                        Registries.TEMPLATE_POOL,
                        "%s/hallway/room"
                                .formatted(
                                        RegistryKeyUtils.getKeyString(
                                                EnumDungeonTheme.DEEPSLATE, tier)));
        final StructurePoolElement corridor =
                level
                        .registryAccess()
                        .lookupOrThrow(Registries.TEMPLATE_POOL)
                        .getOrThrow(roomPool)
                        .value()
                        .getShuffledTemplates(RandomSource.create(0L))
                        .stream()
                        .filter(
                                element ->
                                        element instanceof VariantSinglePoolElement variant
                                                && variant.templateLocation()
                                                        .getPath()
                                                        .equals(
                                                                "dungeon/hallway/room/spawner_corridor"))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new AssertionError(
                                                "The room pool must contain the spawner corridor"));

        final BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(-2048, 0, 2048);
        final BoundingBox box =
                corridor.getBoundingBox(level.getStructureTemplateManager(), origin, Rotation.NONE);
        StagedDungeonGenerationManager.placeSynchronously(
                level,
                List.of(new StagedDungeonPieceSpec(corridor, origin, Rotation.NONE, box, 0)),
                LiquidSettings.IGNORE_WATERLOGGING);

        final Identifier normal =
                ProceduralDungeon.of("trial_spawner/tier_%d".formatted(tier.tier));
        final Identifier ominous =
                ProceduralDungeon.of("trial_spawner/ominous/tier_%d".formatted(tier.tier));
        int spawners = 0;
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockEntity(pos) instanceof TrialSpawnerBlockEntity spawner) {
                spawners++;
                helper.assertTrue(
                        ejectedLoot(
                                        spawner.getTrialSpawner()
                                                .normalConfig()
                                                .lootTablesToEject()
                                                .unwrap())
                                .equals(List.of(normal)),
                        "Normal trial spawner rewards must use " + normal);
                helper.assertTrue(
                        ejectedLoot(
                                        spawner.getTrialSpawner()
                                                .ominousConfig()
                                                .lootTablesToEject()
                                                .unwrap())
                                .equals(List.of(ominous)),
                        "Ominous trial spawner rewards must use " + ominous);
            }
        }
        helper.assertTrue(
                spawners == 2,
                "The spawner corridor must place two trial spawners, found " + spawners);
        helper.succeed();
    }

    /**
     * Natural Overworld and End dungeons start at a surface entrance; the start room must hang
     * below its shaft, and the dungeon must grow from there to its boss room instead of stopping at
     * the entrance.
     */
    public static void surfaceEntrancesLeadDownIntoAFullDungeon(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        for (final EnumDungeonTheme theme :
                List.of(EnumDungeonTheme.COBBLESTONE, EnumDungeonTheme.END_CITY)) {
            for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
                final String label = "%s tier %d".formatted(theme.getSerializedName(), tier.tier);
                final ResourceKey<StructureTemplatePool> entrancePool =
                        RegistryKeyUtils.create(
                                Registries.TEMPLATE_POOL,
                                "%s/entrance"
                                        .formatted(RegistryKeyUtils.getKeyString(theme, tier)));
                final ChunkGenerator generator = level.getChunkSource().getGenerator();
                // A layout that cannot fit its boss room is dropped, and a few tier 5 spots are; so
                // each tier is
                // checked at the first of a handful of spots that compiles.
                Optional<StagedDungeonLayout> compiled = Optional.empty();
                for (int attempt = 0; attempt < 8 && compiled.isEmpty(); attempt++) {
                    final BlockPos origin =
                            new BlockPos(
                                    tier.tier * 512 + attempt * 1024,
                                    150,
                                    -tier.tier * 512 - attempt * 2048);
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
                    compiled =
                            StagedDungeonLayoutCompiler.compile(
                                    context,
                                    level.registryAccess()
                                            .lookupOrThrow(Registries.TEMPLATE_POOL)
                                            .getOrThrow(entrancePool),
                                    Optional.of(Identifier.withDefaultNamespace("start")),
                                    tier.worldgenSize,
                                    origin,
                                    Optional.empty(),
                                    new JigsawStructure.MaxDistance(tier.maxDistanceFromCenter),
                                    LiquidSettings.IGNORE_WATERLOGGING);
                }
                helper.assertTrue(compiled.isPresent(), "Entrance layouts must compile: " + label);
                final StagedDungeonLayout layout = compiled.get();
                final BoundingBox entrance = layout.pieces().getFirst().boundingBox();
                final List<StagedDungeonPieceSpec> startRooms =
                        pieces(layout, ProceduralDungeon.of("dungeon/start_shaft"));
                helper.assertTrue(
                        startRooms.size() == 1
                                && startRooms.getFirst().boundingBox().maxY() < entrance.minY(),
                        "The start room must hang below the entrance: " + label);
                helper.assertTrue(
                        pieces(layout, DungeonProgressionRooms.BOSS_ROOM).size() == 1,
                        "The dungeon below an entrance must reach its boss room: " + label);
            }
        }
        helper.succeed();
    }

    /**
     * Dungeon enchantments exist only as dungeon rewards: no vanilla source (enchanting table,
     * trading, random loot, mob equipment, enchant-with-levels loot) may roll them. Their effects
     * must reach the victim.
     */
    public static void dungeonEnchantmentsAreRewardOnlyAndTakeEffect(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final HolderLookup.RegistryLookup<Enchantment> enchantments =
                level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final List<TagKey<Enchantment>> vanillaSources =
                List.of(
                        EnchantmentTags.IN_ENCHANTING_TABLE,
                        EnchantmentTags.ON_RANDOM_LOOT,
                        EnchantmentTags.TRADEABLE,
                        EnchantmentTags.ON_TRADED_EQUIPMENT,
                        EnchantmentTags.ON_MOB_SPAWN_EQUIPMENT,
                        DungeonEnchantments.LOOT_DAMAGE_OPTIONS);
        for (final ResourceKey<Enchantment> key : DungeonEnchantments.all()) {
            final Holder<Enchantment> enchantment =
                    enchantments
                            .get(key)
                            .orElseThrow(() -> new AssertionError("Missing enchantment " + key));
            for (final TagKey<Enchantment> source : vanillaSources) {
                helper.assertTrue(
                        !enchantment.is(source),
                        key.identifier() + " must not be obtainable through " + source.location());
            }
        }

        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        // Undead are immune to poison, so the victim is a pillager.
        final Pillager venomTarget =
                helper.spawnWithNoFreeWill(EntityTypes.PILLAGER, new BlockPos(1, 1, 1));
        player.setItemInHand(
                InteractionHand.MAIN_HAND,
                enchanted(enchantments, Items.IRON_SWORD, key("venom"), 1));
        player.attack(venomTarget);
        helper.assertTrue(venomTarget.hasEffect(MobEffects.POISON), "Venom must poison the victim");

        final ItemStack netherBane =
                enchanted(enchantments, Items.IRON_SWORD, key("bane_of_the_nether"), 5);
        final Blaze blaze = helper.spawnWithNoFreeWill(EntityTypes.BLAZE, new BlockPos(3, 1, 1));
        final DamageSource source = level.damageSources().playerAttack(player);
        helper.assertTrue(
                EnchantmentHelper.modifyDamage(level, netherBane, blaze, source, 1.0F) >= 13.5F
                        && EnchantmentHelper.modifyDamage(
                                        level, netherBane, venomTarget, source, 1.0F)
                                == 1.0F,
                "Bane of the Nether V must add 12.5 damage against nether mobs and nothing against others");

        helper.succeed();
    }

    /**
     * Enchanted golden apples, heavy cores, netherite templates, Mending, and relics come only from
     * boss chests, every boss chest holds one relic, and a relic's bonus adds to the base item's
     * stats instead of replacing them.
     */
    public static void bossRewardsAreExclusiveAndRelicsKeepBaseStats(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final HolderLookup.Provider registries = level.getServer().reloadableRegistries().lookup();
        final RegistryOps<JsonElement> ops =
                level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        final List<String> bossOnly =
                List.of(
                        "minecraft:enchanted_golden_apple",
                        "minecraft:heavy_core",
                        "minecraft:netherite_upgrade_smithing_template",
                        "minecraft:mending",
                        "minecraft:unbreakable",
                        "minecraft:death_protection");
        registries
                .lookupOrThrow(Registries.LOOT_TABLE)
                .listElementIds()
                .filter(key -> key.identifier().getNamespace().equals(ProceduralDungeon.MOD_ID))
                .filter(key -> !key.identifier().getPath().startsWith("boss_room/"))
                .forEach(
                        key -> {
                            final String json =
                                    LootTable.DIRECT_CODEC
                                            .encodeStart(
                                                    ops,
                                                    level.getServer()
                                                            .reloadableRegistries()
                                                            .getLootTable(key))
                                            .getOrThrow()
                                            .toString();
                            for (final String item : bossOnly) {
                                helper.assertTrue(
                                        !json.contains(item),
                                        key.identifier() + " must not contain boss-only " + item);
                            }
                        });

        final LootParams params =
                new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, helper.absoluteVec(Vec3.ZERO))
                        .create(LootContextParamSets.CHEST);
        for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
            final LootTable bossRoom =
                    level.getServer()
                            .reloadableRegistries()
                            .getLootTable(
                                    ResourceKey.create(
                                            Registries.LOOT_TABLE,
                                            ProceduralDungeon.of(
                                                    "boss_room/tier_%d".formatted(tier.tier))));
            boolean sawAxe = false;
            final RandomSource random = RandomSource.create(tier.tier);
            for (int roll = 0; roll < 64; roll++) {
                final List<ItemStack> loot = bossRoom.getRandomItems(params, random);
                final List<ItemStack> relics =
                        loot.stream()
                                .filter(
                                        stack ->
                                                stack.has(DataComponents.UNBREAKABLE)
                                                        || stack.has(
                                                                DataComponents.DEATH_PROTECTION))
                                .toList();
                helper.assertTrue(
                        relics.size() == 1,
                        "Every tier %d boss chest must hold one relic: %s"
                                .formatted(tier.tier, loot));
                helper.assertTrue(
                        loot.stream().anyMatch(stack -> stack.is(Items.ENCHANTED_GOLDEN_APPLE)),
                        "Every boss chest must hold an enchanted golden apple");
                final ItemStack relic = relics.getFirst();
                if (relic.is(tier.axe)) {
                    sawAxe = true;
                    final double damage =
                            relic.getOrDefault(
                                            DataComponents.ATTRIBUTE_MODIFIERS,
                                            ItemAttributeModifiers.EMPTY)
                                    .compute(Attributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND);
                    final double baseDamage =
                            new ItemStack(tier.axe)
                                    .getOrDefault(
                                            DataComponents.ATTRIBUTE_MODIFIERS,
                                            ItemAttributeModifiers.EMPTY)
                                    .compute(Attributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND);
                    helper.assertTrue(
                            damage == baseDamage + tier.tier,
                            "The Warden's Cleaver must add %d attack damage to its base %s, got %s"
                                    .formatted(tier.tier, baseDamage, damage));
                }
            }
            helper.assertTrue(
                    sawAxe,
                    "64 tier %d boss chests must include a Warden's Cleaver".formatted(tier.tier));
        }
        helper.succeed();
    }

    /**
     * A Victor's Feast's lore names the tier it came from and states every buff with the duration
     * the consumable applies, so a feast from a deeper dungeon reads its own longer buffs.
     */
    public static void feastLoreStatesItsTierAndBuffDurations(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final LootParams params =
                new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, helper.absoluteVec(Vec3.ZERO))
                        .create(LootContextParamSets.CHEST);
        final List<Integer> statedBuffs = new ArrayList<>();
        for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
            final LootTable bossRoom =
                    level.getServer()
                            .reloadableRegistries()
                            .getLootTable(
                                    ResourceKey.create(
                                            Registries.LOOT_TABLE,
                                            ProceduralDungeon.of(
                                                    "boss_room/tier_%d".formatted(tier.tier))));
            final ItemStack feast =
                    bossRoom.getRandomItems(params, RandomSource.create(tier.tier)).stream()
                            .filter(stack -> stack.is(Items.GOLDEN_CARROT))
                            .findFirst()
                            .orElseThrow(
                                    () ->
                                            new AssertionError(
                                                    "A tier %d boss chest must hold Victor's Feast"
                                                            .formatted(tier.tier)));
            final List<String> lore =
                    feast.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines().stream()
                            .map(Component::getString)
                            .toList();
            helper.assertTrue(
                    lore.contains("Tier %d feast".formatted(tier.tier)),
                    "A tier %d feast must name its tier in its lore, got %s"
                            .formatted(tier.tier, lore));
            final Consumable consumable = feast.get(DataComponents.CONSUMABLE);
            helper.assertTrue(consumable != null, "A Victor's Feast must be consumable");
            final List<MobEffectInstance> effects =
                    consumable.onConsumeEffects().stream()
                            .flatMap(
                                    consumeEffect ->
                                            consumeEffect
                                                            instanceof
                                                            ApplyStatusEffectsConsumeEffect applied
                                                    ? applied.effects().stream()
                                                    : Stream.<MobEffectInstance>empty())
                            .toList();
            helper.assertTrue(!effects.isEmpty(), "A Victor's Feast must apply effects");
            int longest = 0;
            for (final MobEffectInstance effect : effects) {
                final String name = effectName(effect) + " " + numeral(effect.getAmplifier() + 1);
                final String stated = clock(effect.getDuration());
                helper.assertTrue(
                        lore.stream()
                                .filter(line -> line.contains(name))
                                .anyMatch(line -> line.endsWith(": " + stated)),
                        "A tier %d feast must state %s for %s, got %s"
                                .formatted(tier.tier, stated, name, lore));
                longest = Math.max(longest, seconds(stated));
            }
            statedBuffs.add(longest);
        }
        for (int i = 1; i < statedBuffs.size(); i++) {
            helper.assertTrue(
                    statedBuffs.get(i) > statedBuffs.get(i - 1),
                    "A deeper feast's longest stated buff must grow, got %s"
                            .formatted(statedBuffs));
        }
        helper.succeed();
    }

    /** An effect's id as a name, e.g. {@code fire_resistance} is Fire Resistance. */
    private static @NotNull String effectName(final @NotNull MobEffectInstance effect) {
        final String path = effect.getEffect().unwrapKey().orElseThrow().identifier().getPath();
        final StringBuilder name = new StringBuilder();
        for (final String word : path.split("_")) {
            if (!name.isEmpty()) {
                name.append(' ');
            }
            name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return name.toString();
    }

    /** The numeral a tooltip shows for an amplifier: 1 is I, 2 is II, and so on. */
    private static @NotNull String numeral(final int number) {
        final String[] numerals = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return number >= 1 && number <= numerals.length
                ? numerals[number - 1]
                : Integer.toString(number);
    }

    /** Ticks as the {@code m:ss} clock a tooltip states. */
    private static @NotNull String clock(final int ticks) {
        final int total = ticks / 20;
        return "%d:%02d".formatted(total / 60, total % 60);
    }

    /** An {@code m:ss} clock in seconds. */
    private static int seconds(final @NotNull String clock) {
        final int colon = clock.indexOf(':');
        return Integer.parseInt(clock.substring(0, colon)) * 60
                + Integer.parseInt(clock.substring(colon + 1));
    }

    /**
     * An over-max reward book keeps its level on an anvil, but anvils never raise a level past the
     * highest one supplied.
     */
    public static void overMaxBooksApplyThroughAnvils(final @NotNull GameTestHelper helper) {
        final HolderLookup.RegistryLookup<Enchantment> enchantments =
                helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final Holder<Enchantment> sharpness = enchantments.getOrThrow(Enchantments.SHARPNESS);
        final Player player = helper.makeMockPlayer(GameType.CREATIVE);

        final ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.set(DataComponents.STORED_ENCHANTMENTS, storedEnchantment(sharpness, 6));
        helper.assertTrue(
                anvil(player, new ItemStack(Items.IRON_SWORD), book)
                                .getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY)
                                .getLevel(sharpness)
                        == 6,
                "A Sharpness VI book must give a sword Sharpness VI");

        final ItemStack sixSword =
                enchanted(enchantments, Items.IRON_SWORD, Enchantments.SHARPNESS, 6);
        helper.assertTrue(
                anvil(player, sixSword, book)
                                .getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY)
                                .getLevel(sharpness)
                        == 6,
                "Combining two Sharpness VI must not reach VII");

        final ItemStack fiveSword =
                enchanted(enchantments, Items.IRON_SWORD, Enchantments.SHARPNESS, 5);
        final ItemStack fiveBook = new ItemStack(Items.ENCHANTED_BOOK);
        fiveBook.set(DataComponents.STORED_ENCHANTMENTS, storedEnchantment(sharpness, 5));
        helper.assertTrue(
                anvil(player, fiveSword, fiveBook)
                                .getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY)
                                .getLevel(sharpness)
                        == 5,
                "Vanilla maximums still cap ordinary combinations");
        helper.succeed();
    }

    /**
     * Volatile and Cataclysm blasts hurt strangers but spare the wielder's teammates and pets, and
     * neither breaks a block, even where mobs may grief (the game test level's rule is on; owner,
     * 15 Nov 2026, A-1105).
     */
    public static void enchantmentBlastsSpareAllies(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final HolderLookup.RegistryLookup<Enchantment> enchantments =
                level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        final Scoreboard scoreboard = level.getScoreboard();
        final PlayerTeam team =
                scoreboard.addPlayerTeam("pd_allies_" + helper.absolutePos(BlockPos.ZERO).asLong());
        scoreboard.addPlayerToTeam(player.getScoreboardName(), team);
        try {
            for (final ResourceKey<Enchantment> key :
                    List.of(DungeonEnchantments.VOLATILE, DungeonEnchantments.CATACLYSM)) {
                // Neighbouring tests build right up to this 8-block area, so everything stays near
                // its middle, where
                // their blocks cannot shield the stranger from the blast. The Cataclysm row runs
                // last so its bigger
                // blast cannot skew the first.
                final int z = key == DungeonEnchantments.VOLATILE ? 2 : 5;
                final Pig doomed =
                        helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(4, 1, z));
                final Pig stranger =
                        helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(3, 1, z));
                final Pig teammate =
                        helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(5, 1, z));
                final Wolf pet =
                        helper.spawnWithNoFreeWill(EntityTypes.WOLF, new BlockPos(4, 1, z + 1));
                scoreboard.addPlayerToTeam(teammate.getScoreboardName(), team);
                pet.tame(player);
                final BlockPos wall = new BlockPos(4, 2, z - 1);
                helper.setBlock(wall, Blocks.DIRT);
                doomed.setHealth(0.1F);
                player.snapTo(helper.absoluteVec(new Vec3(4.5, 1.0, z + 2.5)));
                player.setItemInHand(
                        InteractionHand.MAIN_HAND,
                        enchanted(enchantments, Items.IRON_SWORD, key, 3));
                final float playerHealth = player.getHealth();
                player.attack(doomed);

                final String name = key.identifier().getPath();
                helper.assertTrue(
                        doomed.isDeadOrDying(),
                        "The %s victim must die from the hit".formatted(name));
                helper.assertTrue(
                        stranger.getHealth() < stranger.getMaxHealth(),
                        "A %s kill must blast nearby strangers".formatted(name));
                helper.assertTrue(
                        teammate.getHealth() == teammate.getMaxHealth(),
                        "A %s blast must spare the wielder's teammates".formatted(name));
                helper.assertTrue(
                        pet.getHealth() == pet.getMaxHealth(),
                        "A %s blast must spare the wielder's pets".formatted(name));
                helper.assertTrue(
                        player.getHealth() == playerHealth,
                        "A %s blast must spare its wielder".formatted(name));
                helper.assertTrue(
                        helper.getBlockState(wall).is(Blocks.DIRT),
                        "A %s blast must break no block, even where mobs may grief"
                                .formatted(name));
            }
        } finally {
            scoreboard.removePlayerTeam(team);
        }
        helper.succeed();
    }

    /**
     * Where mobs may not grief (Dungeon Crawl turns the rule off for its course), a Cataclysm III
     * kill breaks none of the blocks around its victim and still blasts a nearby mob (A-1055).
     */
    public static void cataclysmBreaksNoBlocksWhereMobsMayNotGrief(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final HolderLookup.RegistryLookup<Enchantment> enchantments =
                level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        final Pig doomed = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(4, 1, 4));
        final Pig stranger = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(3, 1, 4));
        final List<BlockPos> blocks = new ArrayList<>();
        for (int x = 2; x <= 6; x++) {
            for (int z = 2; z <= 6; z++) {
                blocks.add(new BlockPos(x, 0, z));
                if (x == 2 || x == 6 || z == 2 || z == 6) {
                    blocks.add(new BlockPos(x, 1, z));
                    blocks.add(new BlockPos(x, 2, z));
                }
            }
        }
        for (final BlockPos pos : blocks) {
            helper.setBlock(pos, pos.getY() == 0 ? Blocks.STONE_BRICKS : Blocks.DIRT);
        }
        doomed.setHealth(0.1F);
        player.snapTo(helper.absoluteVec(new Vec3(4.5, 1.0, 5.5)));
        player.setItemInHand(
                InteractionHand.MAIN_HAND,
                enchanted(enchantments, Items.IRON_SWORD, DungeonEnchantments.CATACLYSM, 3));
        final boolean griefing = level.getGameRules().get(GameRules.MOB_GRIEFING);
        level.getGameRules().set(GameRules.MOB_GRIEFING, false, level.getServer());
        try {
            player.attack(doomed);
        } finally {
            level.getGameRules().set(GameRules.MOB_GRIEFING, griefing, level.getServer());
        }

        helper.assertTrue(doomed.isDeadOrDying(), "The Cataclysm victim must die from the hit");
        helper.assertTrue(
                stranger.getHealth() < stranger.getMaxHealth(),
                "A Cataclysm kill must still blast a nearby mob");
        final List<BlockPos> broken = new ArrayList<>();
        for (final BlockPos pos : blocks) {
            if (!helper.getBlockState(pos)
                    .is(pos.getY() == 0 ? Blocks.STONE_BRICKS : Blocks.DIRT)) {
                broken.add(pos);
            }
        }
        helper.assertTrue(
                broken.isEmpty(),
                "A Cataclysm kill where mobs may not grief must break no block, broke " + broken);
        helper.succeed();
    }

    /**
     * Siphon, Warding, and Bloodlust reward the killer; the novas hit enemies around the victim,
     * but not the killer's pets or anything out of range; Warden's Wrath darkens every victim;
     * Insight multiplies experience.
     */
    public static void killEnchantmentsRewardTheKillerAndBurstOnEnemies(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final HolderLookup.RegistryLookup<Enchantment> enchantments =
                level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        // Instant effects land on the killer's next tick, which a mock player never takes.
        killWith(
                helper,
                player,
                enchanted(enchantments, Items.IRON_SWORD, DungeonEnchantments.SIPHON, 2),
                new BlockPos(0, 1, 1));
        helper.assertTrue(
                effectAmplifier(player, MobEffects.INSTANT_HEALTH) == 1,
                "Siphon II must give the killer Instant Health II");
        killWith(
                helper,
                player,
                enchanted(enchantments, Items.IRON_SWORD, DungeonEnchantments.WARDING, 3),
                new BlockPos(0, 1, 3));
        helper.assertTrue(
                effectAmplifier(player, MobEffects.ABSORPTION) == 2,
                "Warding III must give Absorption III");
        killWith(
                helper,
                player,
                enchanted(enchantments, Items.IRON_SWORD, DungeonEnchantments.BLOODLUST, 2),
                new BlockPos(0, 1, 5));
        helper.assertTrue(
                effectAmplifier(player, MobEffects.SPEED) == 1
                        && effectAmplifier(player, MobEffects.STRENGTH) == 1,
                "Bloodlust II must give Speed II and Strength II");

        for (final DungeonEnchantments.Nova nova : DungeonEnchantments.NOVAS) {
            final int z = 1 + 2 * DungeonEnchantments.NOVAS.indexOf(nova);
            // Pillagers are neither undead nor fire-immune, so every nova can take hold on them.
            final Pillager near =
                    helper.spawnWithNoFreeWill(EntityTypes.PILLAGER, new BlockPos(3, 1, z));
            final Pillager far =
                    helper.spawnWithNoFreeWill(EntityTypes.PILLAGER, new BlockPos(7, 1, z));
            final Wolf pet =
                    helper.spawnWithNoFreeWill(EntityTypes.WOLF, new BlockPos(1, 1, z + 1));
            pet.tame(player);
            killWith(
                    helper,
                    player,
                    enchanted(enchantments, Items.IRON_SWORD, nova.key(), 3),
                    new BlockPos(0, 1, z));
            final String name = nova.name();
            helper.assertTrue(struck(near, nova), name + " III must hit an enemy 3 blocks away");
            helper.assertTrue(
                    !struck(far, nova),
                    name + " III (radius 6) must not reach an enemy 7 blocks away");
            helper.assertTrue(!struck(pet, nova), name + " must spare the killer's pets");
        }

        final Pillager target =
                helper.spawnWithNoFreeWill(EntityTypes.PILLAGER, new BlockPos(5, 1, 7));
        player.setItemInHand(
                InteractionHand.MAIN_HAND,
                enchanted(enchantments, Items.IRON_SWORD, DungeonEnchantments.WARDENS_WRATH, 1));
        player.attack(target);
        helper.assertTrue(
                target.hasEffect(MobEffects.DARKNESS), "Warden's Wrath must darken its victim");

        final Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(7, 1, 7));
        player.setItemInHand(
                InteractionHand.MAIN_HAND,
                enchanted(enchantments, Items.IRON_SWORD, DungeonEnchantments.INSIGHT, 3));
        helper.assertTrue(
                EnchantmentHelper.processMobExperience(level, player, pig, 10) == 25,
                "Insight III must multiply experience by 2.5");
        helper.succeed();
    }

    /**
     * Soulbound items, held or worn, come back with the respawned player; everything else drops.
     */
    public static void soulboundItemsSurviveDeath(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final HolderLookup.RegistryLookup<Enchantment> enchantments =
                level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final ServerPlayer player = GameTestPlayers.mockServerPlayerInLevel(helper);
        player.snapTo(helper.absoluteVec(new Vec3(2.5, 1.0, 2.5)));
        player.getInventory()
                .setItem(
                        3,
                        enchanted(
                                enchantments, Items.IRON_SWORD, DungeonEnchantments.SOULBOUND, 1));
        player.getInventory().setItem(4, new ItemStack(Items.DIRT, 16));
        player.setItemSlot(
                EquipmentSlot.HEAD,
                enchanted(enchantments, Items.IRON_HELMET, DungeonEnchantments.SOULBOUND, 1));
        final Vec3 deathPos = player.position();

        // A mock player's client never finishes loading, which makes it invulnerable, so it dies
        // directly.
        player.setHealth(0.0F);
        player.die(level.damageSources().genericKill());
        final ServerPlayer respawned =
                level.getServer()
                        .getPlayerList()
                        .respawn(player, false, Entity.RemovalReason.KILLED);
        try {
            helper.assertTrue(
                    respawned.getInventory().getItem(3).is(Items.IRON_SWORD),
                    "A soulbound sword must stay in its slot");
            helper.assertTrue(
                    respawned.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET),
                    "A soulbound helmet must stay worn");
            helper.assertTrue(
                    respawned.getInventory().getItem(4).isEmpty(),
                    "Ordinary items must not come back");
            helper.assertTrue(
                    !level.getEntitiesOfClass(
                                    ItemEntity.class,
                                    new AABB(deathPos, deathPos).inflate(4.0),
                                    item -> item.getItem().is(Items.DIRT))
                            .isEmpty(),
                    "Ordinary items must drop where the player died");
        } finally {
            level.getServer().getPlayerList().remove(respawned);
        }
        helper.succeed();
    }

    /**
     * A grindstone moves an item's enchantments onto a book for experience and grinds a relic's
     * bonuses into an essence, leaving the items otherwise intact; an anvil puts the essence onto
     * another armour piece.
     */
    public static void grindstonesSalvageBooksAndEssenceThatAnvilsReapply(
            final @NotNull GameTestHelper helper) {
        final HolderLookup.RegistryLookup<Enchantment> enchantments =
                helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final Holder<Enchantment> sharpness = enchantments.getOrThrow(Enchantments.SHARPNESS);
        final Holder<Enchantment> vanishing = enchantments.getOrThrow(Enchantments.VANISHING_CURSE);
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        final ItemStack sword =
                enchanted(enchantments, Items.IRON_SWORD, Enchantments.SHARPNESS, 6);
        sword.enchant(vanishing, 1);
        final GrindstoneMenu grindstone =
                new GrindstoneMenu(0, player.getInventory(), ContainerLevelAccess.NULL);
        grindstone.getSlot(0).set(sword);
        grindstone.getSlot(1).set(new ItemStack(Items.BOOK, 3));
        helper.assertTrue(
                grindstone.getSlot(1).mayPlace(new ItemStack(Items.BOOK)),
                "A grindstone must accept a plain book");
        final ItemStack book = grindstone.getSlot(2).getItem();
        final ItemEnchantments stored =
                book.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        helper.assertTrue(
                book.is(Items.ENCHANTED_BOOK)
                        && stored.getLevel(sharpness) == 6
                        && stored.getLevel(vanishing) == 0,
                "An item and a book must make a book of the item's non-curse enchantments, got "
                        + book);
        player.experienceLevel = 5;
        helper.assertTrue(
                !grindstone.getSlot(2).mayPickup(player),
                "Extracting Sharpness VI must cost 6 levels");
        player.experienceLevel = 10;
        grindstone.clicked(2, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(
                grindstone.getCarried().is(Items.ENCHANTED_BOOK),
                "Taking the result must give the book");
        final ItemStack stripped = grindstone.getSlot(0).getItem();
        helper.assertTrue(
                stripped.is(Items.IRON_SWORD)
                        && stripped.getOrDefault(
                                                DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY)
                                        .getLevel(sharpness)
                                == 0
                        && stripped.getOrDefault(
                                                DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY)
                                        .getLevel(vanishing)
                                == 1,
                "The item must stay, keeping only its curses: " + stripped);
        helper.assertTrue(
                grindstone.getSlot(1).getItem().getCount() == 2 && player.experienceLevel == 4,
                "Extraction must use one book and 6 levels");

        final ItemStack relic = new ItemStack(Items.IRON_CHESTPLATE);
        relic.set(
                DataComponents.ATTRIBUTE_MODIFIERS,
                relic.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                        .withModifierAdded(
                                Attributes.MAX_HEALTH,
                                new AttributeModifier(
                                        ProceduralDungeon.of("relic/test/max_health"),
                                        4.0,
                                        AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.CHEST));
        final double baseArmor = armorOf(new ItemStack(Items.IRON_CHESTPLATE), EquipmentSlot.CHEST);
        final GrindstoneMenu essenceGrindstone =
                new GrindstoneMenu(0, player.getInventory(), ContainerLevelAccess.NULL);
        essenceGrindstone.getSlot(0).set(relic);
        essenceGrindstone.clicked(2, 0, ContainerInput.PICKUP, player);
        final ItemStack essence = essenceGrindstone.getCarried();
        final ItemStack ground = essenceGrindstone.getSlot(0).getItem();
        helper.assertTrue(
                RelicEssence.isEssence(essence),
                "Grinding a relic alone must give a Relic Essence, got " + essence);
        helper.assertTrue(
                !RelicEssence.hasBonuses(ground)
                        && armorOf(ground, EquipmentSlot.CHEST) == baseArmor,
                "The relic must lose its bonuses but keep its base armour");

        helper.assertTrue(
                RelicEssence.applyTo(new ItemStack(Items.IRON_SWORD), essence).isEmpty(),
                "Armour essence must not fit a sword");
        final ItemStack helmet = anvil(player, new ItemStack(Items.IRON_HELMET), essence);
        final double health =
                helmet.getOrDefault(
                                DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                        .compute(Attributes.MAX_HEALTH, 20.0, EquipmentSlot.HEAD);
        helper.assertTrue(
                health == 24.0,
                "Armour essence must move its bonus onto a helmet's head slot, got " + health);
        final ItemStack twice =
                RelicEssence.applyTo(helmet, essence)
                        .orElseThrow(() -> new AssertionError("Essences must stack on one item"));
        final double stacked =
                twice.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                        .compute(Attributes.MAX_HEALTH, 20.0, EquipmentSlot.HEAD);
        helper.assertTrue(stacked == 28.0, "Two essences must add both bonuses, got " + stacked);
        helper.succeed();
    }

    /**
     * A freshly placed puzzle room is unsolved the instant it is placed, with no tick in between,
     * and its redstone dust is already shaped as production leaves it.
     *
     * <p>This pins the flake this test was added for: placement alone leaves a room's circuit
     * dormant, and a dormant circuit reads solved for a room whose lane is satisfied at low input
     * (the sluice's water lane is), so the sluice room could open its chest for a tick or two after
     * placing. The helper settles the circuit exactly as production does. The dust check is the
     * part that catches a placement which skips that step every run: templates save dust with no
     * connections, so a room settled after placement has connected wire and an unsettled one has
     * none.
     */
    public static void puzzleRoomsStartSettled(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<PlacedPuzzle> placed = new ArrayList<>();
        final List<String> open = new ArrayList<>();
        final List<String> unshaped = new ArrayList<>();
        try {
            for (final DungeonPuzzleRooms.EnumPuzzle puzzle :
                    DungeonPuzzleRooms.EnumPuzzle.values()) {
                final PlacedPuzzle room = placePuzzle(helper, puzzle, Rotation.NONE);
                placed.add(room);
                if (room.solved()) {
                    open.add(puzzle.name());
                }
                final BoundingBox box = room.box();
                int wires = 0;
                int connected = 0;
                for (final BlockPos pos :
                        BlockPos.betweenClosed(
                                box.minX(),
                                box.minY(),
                                box.minZ(),
                                box.maxX(),
                                box.maxY(),
                                box.maxZ())) {
                    final BlockState state = level.getBlockState(pos);
                    if (!(state.getBlock() instanceof RedstoneWireBlock)) {
                        continue;
                    }
                    wires++;
                    if (state.getValue(RedstoneWireBlock.NORTH) != RedstoneSide.NONE
                            || state.getValue(RedstoneWireBlock.EAST) != RedstoneSide.NONE
                            || state.getValue(RedstoneWireBlock.SOUTH) != RedstoneSide.NONE
                            || state.getValue(RedstoneWireBlock.WEST) != RedstoneSide.NONE) {
                        connected++;
                    }
                }
                if (wires > 0 && connected == 0) {
                    unshaped.add(puzzle.name() + " (" + wires + " wires, none connected)");
                }
            }
        } finally {
            placed.forEach(PlacedPuzzle::release);
        }
        helper.assertTrue(open.isEmpty(), "A placed puzzle room must be unsolved at once: " + open);
        helper.assertTrue(
                unshaped.isEmpty(),
                "A placed puzzle room must leave its dust shaped as production does: " + unshaped);
        helper.succeed();
    }

    /**
     * Every puzzle room places whole in any rotation: machine rooms hold their chest shut and start
     * unsolved, the parkour and stealth rooms leave theirs open. Their rarities (trims, sherds,
     * discs) are found in no other chest.
     */
    public static void puzzleRoomsPlaceWholeAndHoldTheirChests(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<PlacedPuzzle> placed = new ArrayList<>();
        for (final DungeonPuzzleRooms.EnumPuzzle puzzle : DungeonPuzzleRooms.EnumPuzzle.values()) {
            for (final Rotation rotation : List.of(Rotation.NONE, Rotation.CLOCKWISE_180)) {
                placed.add(placePuzzle(helper, puzzle, rotation));
            }
        }

        final RegistryOps<JsonElement> ops =
                level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        level.getServer()
                .reloadableRegistries()
                .lookup()
                .lookupOrThrow(Registries.LOOT_TABLE)
                .listElementIds()
                .filter(key -> key.identifier().getNamespace().equals(ProceduralDungeon.MOD_ID))
                .filter(
                        key ->
                                !key.identifier()
                                        .getPath()
                                        .startsWith(DungeonPuzzleRooms.LOOT_TABLE + "/"))
                .forEach(
                        key -> {
                            final String json =
                                    LootTable.DIRECT_CODEC
                                            .encodeStart(
                                                    ops,
                                                    level.getServer()
                                                            .reloadableRegistries()
                                                            .getLootTable(key))
                                            .getOrThrow()
                                            .toString();
                            for (final String rarity :
                                    List.of(
                                            "_armor_trim_smithing_template",
                                            "_pottery_sherd",
                                            "minecraft:music_disc_")) {
                                helper.assertTrue(
                                        !json.contains(rarity),
                                        key.identifier()
                                                + " must not contain puzzle rarity "
                                                + rarity);
                            }
                        });

        helper.runAfterDelay(
                10,
                () -> {
                    for (final PlacedPuzzle room : placed) {
                        final String label = room.puzzle() + " " + room.rotation();
                        final boolean machine =
                                room.puzzle() != DungeonPuzzleRooms.EnumPuzzle.PARKOUR
                                        && room.puzzle() != DungeonPuzzleRooms.EnumPuzzle.STEALTH;
                        helper.assertTrue(
                                level.getBlockState(room.chest()).is(Blocks.CHEST),
                                label + " must hold a reward chest");
                        helper.assertTrue(
                                DungeonLockManager.isPuzzleLocked(level, room.chest()) == machine,
                                label
                                        + (machine
                                                ? " must hold its chest shut"
                                                : " must leave its chest open"));
                        helper.assertTrue(!room.solved(), label + " must start unsolved");
                    }
                    final PlacedPuzzle stealth =
                            placed.stream()
                                    .filter(
                                            room ->
                                                    room.puzzle()
                                                            == DungeonPuzzleRooms.EnumPuzzle
                                                                    .STEALTH)
                                    .findFirst()
                                    .orElseThrow();
                    helper.assertTrue(
                            level.getBlockState(stealth.at(1, 1, 9))
                                    .getValue(SculkShriekerBlock.CAN_SUMMON),
                            "The stealth room's shriekers must be able to summon the Warden");
                    final PlacedPuzzle parkour =
                            placed.stream()
                                    .filter(
                                            room ->
                                                    room.puzzle()
                                                            == DungeonPuzzleRooms.EnumPuzzle
                                                                    .PARKOUR)
                                    .findFirst()
                                    .orElseThrow();
                    helper.assertTrue(
                            level.getBlockState(parkour.at(5, 1, 5)).is(Blocks.LAVA),
                            "The parkour room's pit must be lava");
                    placed.forEach(PlacedPuzzle::release);
                    helper.succeed();
                });
    }

    /**
     * Arrows in frames, placed in a rotated room, must all point up (frame rotation 7) to open the
     * chest.
     */
    public static void framePuzzleOpensWhenEveryArrowPointsUp(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final PlacedPuzzle room =
                placePuzzle(helper, DungeonPuzzleRooms.EnumPuzzle.FRAMES, Rotation.CLOCKWISE_90);
        whenTicking(
                helper,
                room,
                () -> {
                    // Entities join a freshly loaded chunk a few ticks after it loads.
                    helper.runAfterDelay(20, () -> framesPlaced(helper, level, room));
                });
    }

    private static void framesPlaced(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull PlacedPuzzle room) {
        final List<ItemFrame> frames =
                level.getEntitiesOfClass(ItemFrame.class, AABB.of(room.box()));
        helper.assertTrue(
                frames.size() == 3,
                "The frame puzzle must hang three frames, found " + frames.size());
        for (final ItemFrame frame : frames) {
            helper.assertTrue(
                    frame.getDirection() == Rotation.CLOCKWISE_90.rotate(Direction.NORTH)
                            && frame.getItem().is(Items.ARROW),
                    "Frames must hold arrows and turn with the room");
        }
        frames.get(0).setRotation(7);
        frames.get(1).setRotation(7);
        // A lane has a comparator, and the gate two repeaters, so leave the circuit time to settle.
        helper.runAfterDelay(
                SETTLE_TICKS,
                () -> {
                    helper.assertTrue(
                            !room.solved(), "Two of three arrows must not open the chest");
                    frames.get(2).setRotation(7);
                    helper.runAfterDelay(
                            SETTLE_TICKS,
                            () -> {
                                helper.assertTrue(
                                        room.solved(), "Three upward arrows must open the chest");
                                final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                                helper.assertTrue(
                                        DungeonLockManager.useBlock(player, level, room.chest())
                                                        == InteractionResult.FAIL
                                                && DungeonLockManager.isPuzzleLocked(
                                                        level, room.chest()),
                                        "A right answer nobody submitted must keep the chest"
                                                + " shut");
                                pressSubmit(level, room, player);
                                helper.runAfterDelay(
                                        SUBMIT_TICKS,
                                        () -> {
                                            helper.assertTrue(
                                                    DungeonLockManager.useBlock(
                                                                            player,
                                                                            level,
                                                                            room.chest())
                                                                    == InteractionResult.PASS
                                                            && !DungeonLockManager.isPuzzleLocked(
                                                                    level, room.chest()),
                                                    "A submitted right answer must release its"
                                                            + " chest");
                                            room.release();
                                            helper.succeed();
                                        });
                            });
                });
    }

    /** Each chiseled bookshelf's last touched slot must be its last one (bottom right). */
    public static void bookshelfPuzzleOpensWhenEveryShelfEndsOnItsLastSlot(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final PlacedPuzzle room =
                placePuzzle(helper, DungeonPuzzleRooms.EnumPuzzle.BOOKSHELVES, Rotation.NONE);
        whenTicking(
                helper,
                room,
                () -> {
                    final List<ChiseledBookShelfBlockEntity> shelves =
                            List.of(2, 5, 8).stream()
                                    .map(
                                            x ->
                                                    (ChiseledBookShelfBlockEntity)
                                                            level.getBlockEntity(room.at(x, 3, 11)))
                                    .toList();
                    shelves.forEach(shelf -> shelf.setItem(5, new ItemStack(Items.BOOK)));
                    shelves.get(1).removeItem(0, 1);
                    helper.runAfterDelay(
                            SETTLE_TICKS,
                            () -> {
                                helper.assertTrue(
                                        !room.solved(),
                                        "A shelf last touched on another slot must keep the chest shut");
                                shelves.get(1).setItem(0, new ItemStack(Items.BOOK));
                                shelves.get(1).removeItem(5, 1);
                                shelves.get(1).setItem(5, new ItemStack(Items.BOOK));
                                helper.runAfterDelay(
                                        SETTLE_TICKS,
                                        () -> {
                                            helper.assertTrue(
                                                    room.solved(),
                                                    "Every shelf ending on its last slot must open the chest");
                                            room.release();
                                            helper.succeed();
                                        });
                            });
                });
    }

    /** Arrows toggle the copper bulb over each target; all three lit opens the chest. */
    public static void targetPuzzleOpensWhenEveryBulbIsLit(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final PlacedPuzzle room =
                placePuzzle(helper, DungeonPuzzleRooms.EnumPuzzle.TARGETS, Rotation.NONE);
        whenTicking(
                helper,
                room,
                () -> {
                    shootAt(level, room, 2);
                    shootAt(level, room, 5);
                    helper.runAfterDelay(
                            30,
                            () -> {
                                helper.assertTrue(
                                        level.getBlockState(room.at(2, 4, 11))
                                                .getValue(CopperBulbBlock.LIT),
                                        "A hit target must light its bulb");
                                helper.assertTrue(
                                        !room.solved(), "Two lit bulbs must not open the chest");
                                shootAt(level, room, 8);
                                helper.runAfterDelay(
                                        30,
                                        () -> {
                                            helper.assertTrue(
                                                    room.solved(),
                                                    "Three lit bulbs must open the chest");
                                            room.release();
                                            helper.succeed();
                                        });
                            });
                });
    }

    /** Only the first, third, and fourth levers on (the second and last off) open the chest. */
    public static void chordPuzzleOpensOnlyForItsChord(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final PlacedPuzzle room =
                placePuzzle(helper, DungeonPuzzleRooms.EnumPuzzle.CHORD, Rotation.CLOCKWISE_180);
        whenTicking(
                helper,
                room,
                () -> {
                    final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                    for (int x = 3; x <= 7; x++) {
                        use(level, player, room.at(x, 3, 10));
                    }
                    helper.runAfterDelay(
                            10,
                            () -> {
                                helper.assertTrue(
                                        !room.solved(), "Every lever on must keep the chest shut");
                                use(level, player, room.at(4, 3, 10));
                                use(level, player, room.at(7, 3, 10));
                                helper.runAfterDelay(
                                        10,
                                        () -> {
                                            helper.assertTrue(
                                                    room.solved(),
                                                    "The chord (first, third, fourth) must open the chest");
                                            room.release();
                                            helper.succeed();
                                        });
                            });
                });
    }

    /**
     * With the drain open the stream never reaches the torch; with both gates open and the drain
     * shut it washes the torch away and opens the chest.
     */
    public static void sluicePuzzleOpensWhenTheStreamReachesTheTorch(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final PlacedPuzzle room =
                placePuzzle(helper, DungeonPuzzleRooms.EnumPuzzle.SLUICE, Rotation.NONE);
        whenTicking(
                helper,
                room,
                () -> {
                    final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                    use(level, player, room.at(4, 4, 4));
                    use(level, player, room.at(4, 3, 9));
                    use(level, player, room.at(5, 3, 7));
                    helper.runAfterDelay(
                            120,
                            () -> {
                                helper.assertTrue(
                                        level.getBlockState(room.at(2, 2, 11))
                                                .is(Blocks.REDSTONE_TORCH),
                                        "An open drain must divert the stream from the torch");
                                helper.assertTrue(
                                        !room.solved(),
                                        "The torch standing must keep the chest shut");
                                use(level, player, room.at(5, 3, 7));
                                helper.runAfterDelay(
                                        120,
                                        () -> {
                                            helper.assertTrue(
                                                    !level.getBlockState(room.at(2, 2, 11))
                                                            .is(Blocks.REDSTONE_TORCH),
                                                    "The stream must wash the torch away");
                                            helper.assertTrue(
                                                    room.solved(),
                                                    "Washing the torch away must open the chest");
                                            room.release();
                                            helper.succeed();
                                        });
                            });
                });
    }

    /**
     * Crafting Music Disc 5 in the crafter sends the disc into the jukebox, which opens the chest.
     */
    public static void crafterPuzzleOpensWhenTheDiscPlays(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final PlacedPuzzle room =
                placePuzzle(helper, DungeonPuzzleRooms.EnumPuzzle.CRAFTER, Rotation.NONE);
        whenTicking(
                helper,
                room,
                () -> {
                    final CrafterBlockEntity crafter =
                            (CrafterBlockEntity) level.getBlockEntity(room.at(5, 3, 11));
                    for (int slot = 0; slot < 9; slot++) {
                        crafter.setItem(slot, new ItemStack(Items.DISC_FRAGMENT_5));
                    }
                    use(level, helper.makeMockPlayer(GameType.SURVIVAL), room.at(5, 3, 10));
                    helper.runAfterDelay(
                            20,
                            () -> {
                                final JukeboxBlockEntity jukebox =
                                        (JukeboxBlockEntity)
                                                level.getBlockEntity(room.at(5, 3, 12));
                                helper.assertTrue(
                                        jukebox.getTheItem().is(Items.MUSIC_DISC_5),
                                        "The crafted disc must land in the jukebox");
                                helper.assertTrue(
                                        room.solved(), "A playing disc must open the chest");
                                room.release();
                                helper.succeed();
                            });
                });
    }

    /**
     * Every puzzle room's reward chest opens like any other chest. Nothing solid may stand on it:
     * vanilla refuses a chest with a solid block above it ({@link ChestBlock#isChestBlockedAt}), so
     * it would stay shut however the puzzle is solved, and a wall-backed niche above the chest
     * would do exactly that.
     */
    public static void everyPuzzleChestOpensLikeAVanillaChest(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<PlacedPuzzle> placed = new ArrayList<>();
        final List<String> blocked = new ArrayList<>();
        final List<String> unopened = new ArrayList<>();
        final ServerPlayer player =
                joinMockPlayer(helper, helper.absolutePos(new BlockPos(1, 2, 1)));
        try {
            for (final Rotation rotation : Rotation.values()) {
                for (final DungeonPuzzleRooms.EnumPuzzle puzzle :
                        DungeonPuzzleRooms.EnumPuzzle.values()) {
                    final PlacedPuzzle room = placePuzzle(helper, puzzle, rotation);
                    placed.add(room);
                    final String label = room.puzzle() + " " + room.rotation();
                    final BlockPos chest = room.chest();
                    if (ChestBlock.isChestBlockedAt(level, chest)) {
                        blocked.add(
                                label
                                        + ": "
                                        + level.getBlockState(chest.above())
                                                .getBlock()
                                                .getName()
                                                .getString()
                                        + " stands on the chest at "
                                        + chest.toShortString());
                        continue;
                    }
                    player.setPos(chest.getX() + 0.5, chest.getY(), chest.getZ() + 0.5);
                    level.getBlockState(chest)
                            .useWithoutItem(
                                    level,
                                    player,
                                    new BlockHitResult(
                                            Vec3.atCenterOf(chest), Direction.UP, chest, false));
                    if (player.containerMenu == player.inventoryMenu) {
                        unopened.add(
                                label
                                        + ": opening the chest at "
                                        + chest.toShortString()
                                        + " opened no menu");
                    }
                    player.closeContainer();
                }
            }
        } finally {
            leaveMockPlayers(helper, player);
            placed.forEach(PlacedPuzzle::release);
        }
        helper.assertTrue(
                blocked.isEmpty(),
                "Puzzle chests are blocked by a block on top of them:\n"
                        + String.join("\n", blocked));
        helper.assertTrue(
                unopened.isEmpty(),
                "Puzzle chests do not open like a vanilla chest:\n" + String.join("\n", unopened));
        helper.succeed();
    }

    /**
     * Every puzzle room hides its machinery. Each room's circuit sits in a machine behind the
     * puzzle wall (the whole blocks at template z 12 and beyond, glass-filled between the
     * components); from every cell a player can stand in, no redstone component of that machine -
     * dust, a diode, an observer, a torch - and no see-through cell of it may be in sight. Glass
     * counts as transparent: a sight line keeps going through it.
     *
     * <p>The wall at template z 11 is the room's own face. What stands there is the puzzle itself -
     * a shelf, a target and its bulb, a note block, the crafter and its button, the chest, or the
     * sluice room's torch that the stream washes away - so a component in that plane is a control
     * the player works, not hidden machinery.
     */
    public static void everyPuzzleRoomHidesItsMachinery(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<PlacedPuzzle> placed = new ArrayList<>();
        final List<String> leaks = new ArrayList<>();
        for (final Rotation rotation : Rotation.values()) {
            for (final DungeonPuzzleRooms.EnumPuzzle puzzle :
                    DungeonPuzzleRooms.EnumPuzzle.values()) {
                final PlacedPuzzle room = placePuzzle(helper, puzzle, rotation);
                placed.add(room);
                leaks.addAll(machineryInSight(level, room));
            }
        }
        placed.forEach(PlacedPuzzle::release);
        helper.assertTrue(
                leaks.isEmpty(),
                "Puzzle machinery is in sight of a player in the room:\n"
                        + String.join("\n", leaks));
        helper.succeed();
    }

    /**
     * What a player standing anywhere in {@code room} can see of its machine, one line per leak;
     * empty when the room hides all of it.
     *
     * <p>Every sight line from the room into the machine crosses the wall at template z 11 and
     * enters the machine's first row, z 12, so that row holds the window: every see-through cell of
     * it must be hidden, and so must every component of the whole machine (which is checked
     * separately, in case a component is itself opaque).
     */
    private static @NotNull List<String> machineryInSight(
            final @NotNull ServerLevel level, final @NotNull PlacedPuzzle room) {
        // Every cell of the room a player fits in, with both feet and head clear, over something to
        // stand on.
        final List<BlockPos> seats = new ArrayList<>();
        for (int x = 1; x <= 9; x++) {
            for (int y = 2; y <= 6; y++) {
                for (int z = 0; z <= 10; z++) {
                    if (standsOn(level, room.at(x, y, z))) {
                        seats.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        final List<BlockPos> targets = new ArrayList<>();
        for (int x = 0; x <= 10; x++) {
            for (int y = 0; y <= 8; y++) {
                if (!level.getBlockState(room.at(x, y, 12)).canOcclude()) {
                    targets.add(new BlockPos(x, y, 12));
                }
            }
        }
        for (int x = 0; x <= 10; x++) {
            for (int y = 0; y <= 8; y++) {
                for (int z = 13; z <= 16; z++) {
                    if (isMechanism(level.getBlockState(room.at(x, y, z)))) {
                        targets.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        final List<String> leaks = new ArrayList<>();
        for (final BlockPos target : targets) {
            final BlockState state =
                    level.getBlockState(room.at(target.getX(), target.getY(), target.getZ()));
            for (final BlockPos seat : seats) {
                final Vec3 eye =
                        Vec3.atCenterOf(room.at(seat.getX(), seat.getY(), seat.getZ()))
                                .add(0.0, 0.62, 0.0);
                if (canSee(level, eye, room.at(target.getX(), target.getY(), target.getZ()))) {
                    leaks.add(
                            "%s %s: %s at %s is in sight of a player standing at %s"
                                    .formatted(
                                            room.puzzle(),
                                            room.rotation(),
                                            state.getBlock().getName().getString(),
                                            target.toShortString(),
                                            seat.toShortString()));
                    break;
                }
            }
        }
        return leaks;
    }

    /** Whether a player fits in {@code feet}, head clear and over something to stand on. */
    private static boolean standsOn(
            final @NotNull ServerLevel level, final @NotNull BlockPos feet) {
        return level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above())
                        .getCollisionShape(level, feet.above())
                        .isEmpty()
                && !level.getBlockState(feet.below())
                        .getCollisionShape(level, feet.below())
                        .isEmpty();
    }

    /** The circuit parts a puzzle room hides: dust, diodes, observers and redstone torches. */
    private static boolean isMechanism(final @NotNull BlockState state) {
        final Block block = state.getBlock();
        return block instanceof RedstoneWireBlock
                || block instanceof DiodeBlock
                || block instanceof ObserverBlock
                || block instanceof RedstoneTorchBlock;
    }

    /**
     * Whether {@code eye} can see {@code target}: the middle of one of its faces, or its middle,
     * reached without passing through a block that occludes sight. Glass, air, torches and the
     * components themselves do not occlude.
     */
    private static boolean canSee(
            final @NotNull ServerLevel level,
            final @NotNull Vec3 eye,
            final @NotNull BlockPos target) {
        final Vec3 middle = Vec3.atCenterOf(target);
        final List<Vec3> points = new ArrayList<>();
        points.add(middle);
        for (final Direction direction : Direction.values()) {
            points.add(middle.add(Vec3.atLowerCornerOf(direction.getUnitVec3i()).scale(0.49)));
        }
        for (final Vec3 point : points) {
            final BlockPos blocked =
                    BlockGetter.traverseBlocks(
                            eye,
                            point,
                            null,
                            (context, pos) ->
                                    !pos.equals(target) && level.getBlockState(pos).canOcclude()
                                            ? pos.immutable()
                                            : null,
                            context -> null);
            if (blocked == null) {
                return true;
            }
        }
        return false;
    }

    /**
     * A puzzle room plays its fanfare when a player submits its right answer, not when its
     * mechanism powers the reward chest and not when the chest is opened. A mechanism that is set
     * but not submitted is silent, and a click on its chest says to press the submit button rather
     * than that the mechanism holds the chest shut. Every player in the room and within a
     * corridor's reach of it hears the rising phrase once, a player out of earshot and one who
     * arrives after the submission hear nothing, and releasing the mechanism and solving it again
     * plays nothing. Opening the chest afterwards plays nothing more: one submission, one fanfare.
     */
    public static void puzzleSolvePlaysItsFanfareWhenTheAnswerIsSubmitted(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final PlacedPuzzle room =
                placePuzzle(helper, DungeonPuzzleRooms.EnumPuzzle.BOOKSHELVES, Rotation.NONE);
        whenTicking(
                helper,
                room,
                () -> {
                    final BlockPos seat = room.at(5, 2, 5);
                    // One corridor outside the room's own box: out of the room, still in earshot.
                    final BlockPos nearSeat =
                            new BlockPos(room.box().maxX() + 4, seat.getY(), seat.getZ());
                    final ServerPlayer insider = joinMockPlayer(helper, seat);
                    final ServerPlayer near = joinMockPlayer(helper, nearSeat);
                    final ServerPlayer outsider = joinMockPlayer(helper, seat.offset(0, 24, 0));
                    // Walks into the room after the solve: the fanfare has already chosen its
                    // listeners.
                    final ServerPlayer latecomer = joinMockPlayer(helper, seat.offset(0, 24, 0));
                    final EmbeddedChannel inside = channelOf(insider);
                    final EmbeddedChannel nearby = channelOf(near);
                    final EmbeddedChannel outside = channelOf(outsider);
                    final EmbeddedChannel late = channelOf(latecomer);
                    helper.assertTrue(
                            DungeonLockManager.useBlock(insider, level, room.chest())
                                    == InteractionResult.FAIL,
                            "An unsolved puzzle must refuse its reward chest");
                    // The refusal's knock (a lock sounds at most once every ten ticks) has long
                    // gone by now.
                    helper.runAfterDelay(
                            10,
                            () -> {
                                helper.assertTrue(
                                        fanfare(inside).isEmpty() && fanfare(nearby).isEmpty(),
                                        "A refused puzzle must play no fanfare");
                                solveBookshelves(level, room);
                                // No click on the chest: the submission must start the fanfare.
                                whenSubmitted(
                                        helper,
                                        level,
                                        room,
                                        insider,
                                        inside,
                                        nearby,
                                        () ->
                                                helper.runAfterDelay(
                                                        1,
                                                        () -> {
                                                            final int started =
                                                                    fanfare(inside).size();
                                                            helper.assertTrue(
                                                                    started > 0,
                                                                    "Submitting the right answer must start the fanfare, with no click on its chest");
                                                            helper.assertTrue(
                                                                    fanfare(nearby).size()
                                                                            == started,
                                                                    "A player just outside the room must hear the fanfare too, heard "
                                                                            + fanfare(nearby).size()
                                                                            + " of "
                                                                            + started);
                                                            helper.assertTrue(
                                                                    fanfare(outside).isEmpty(),
                                                                    "A player out of earshot must hear no fanfare");
                                                            latecomer.setPos(
                                                                    seat.getX() + 0.5,
                                                                    seat.getY(),
                                                                    seat.getZ() + 0.5);
                                                            helper.runAfterDelay(
                                                                    PuzzleSolveFanfare.lengthTicks()
                                                                            + 3,
                                                                    () -> {
                                                                        final List<
                                                                                        ClientboundSoundPacket>
                                                                                heard =
                                                                                        fanfare(
                                                                                                inside);
                                                                        helper.assertTrue(
                                                                                heard.size() >= 6,
                                                                                "The fanfare must be a phrase of several rising notes, heard "
                                                                                        + heard
                                                                                                .size());
                                                                        helper.assertTrue(
                                                                                fanfare(nearby)
                                                                                                .size()
                                                                                        == heard
                                                                                                .size(),
                                                                                "Every player in earshot must hear all "
                                                                                        + heard
                                                                                                .size()
                                                                                        + " notes, the player just outside heard "
                                                                                        + fanfare(
                                                                                                        nearby)
                                                                                                .size());
                                                                        helper.assertTrue(
                                                                                heard.getLast()
                                                                                                .getSound()
                                                                                                .value()
                                                                                        == SoundEvents
                                                                                                .NOTE_BLOCK_PLING
                                                                                                .value(),
                                                                                "The fanfare must end on the pling");
                                                                        int previous = -1;
                                                                        for (int i = 0;
                                                                                i < heard.size();
                                                                                i++) {
                                                                            final
                                                                            ClientboundSoundPacket
                                                                                    note =
                                                                                            heard
                                                                                                    .get(
                                                                                                            i);
                                                                            helper.assertTrue(
                                                                                    note.getSource()
                                                                                            == SoundSource
                                                                                                    .RECORDS,
                                                                                    "The fanfare must sound on the note-block channel, got "
                                                                                            + note
                                                                                                    .getSource());
                                                                            if (i
                                                                                    < heard.size()
                                                                                            - 1) {
                                                                                helper.assertTrue(
                                                                                        note.getSound()
                                                                                                        .value()
                                                                                                == SoundEvents
                                                                                                        .NOTE_BLOCK_BIT
                                                                                                        .value(),
                                                                                        "Note "
                                                                                                + i
                                                                                                + " must be on the bit instrument, got "
                                                                                                + note
                                                                                                        .getSound());
                                                                            }
                                                                            final int pitch =
                                                                                    noteOf(
                                                                                            note
                                                                                                    .getPitch());
                                                                            helper.assertTrue(
                                                                                    pitch
                                                                                            >= previous,
                                                                                    "The fanfare must rise, never fall: note "
                                                                                            + pitch
                                                                                            + " after "
                                                                                            + previous);
                                                                            helper.assertTrue(
                                                                                    Math.abs(
                                                                                                    NoteBlock
                                                                                                                    .getPitchFromNote(
                                                                                                                            pitch)
                                                                                                            - note
                                                                                                                    .getPitch())
                                                                                            < 1e-4,
                                                                                    "Note "
                                                                                            + i
                                                                                            + " must be a note-block pitch, got "
                                                                                            + note
                                                                                                    .getPitch());
                                                                            previous = pitch;
                                                                        }
                                                                        helper.assertTrue(
                                                                                PuzzleSolveFanfare
                                                                                                        .lengthTicks()
                                                                                                >= 20
                                                                                        && PuzzleSolveFanfare
                                                                                                        .lengthTicks()
                                                                                                <= 30,
                                                                                "The fanfare must last about a second, lasts "
                                                                                        + PuzzleSolveFanfare
                                                                                                .lengthTicks()
                                                                                        + " ticks");
                                                                        helper.assertTrue(
                                                                                fanfare(outside)
                                                                                        .isEmpty(),
                                                                                "A player outside the room must hear no fanfare");
                                                                        helper.assertTrue(
                                                                                fanfare(late)
                                                                                        .isEmpty(),
                                                                                "A player who joins the room after the solve must hear no fanfare");
                                                                        // Neither a second solve
                                                                        // nor the opened chest may
                                                                        // replay the fanfare.
                                                                        clear(inside);
                                                                        clear(nearby);
                                                                        secondSolveAndChestAreSilent(
                                                                                helper, level, room,
                                                                                insider, near,
                                                                                outsider, latecomer,
                                                                                inside, nearby);
                                                                    });
                                                        }));
                            });
                });
    }

    /**
     * Sets every shelf of a placed bookshelf room to its last slot, which solves it a few ticks
     * later.
     */
    private static void solveBookshelves(
            final @NotNull ServerLevel level, final @NotNull PlacedPuzzle room) {
        for (final int x : List.of(2, 5, 8)) {
            final ChiseledBookShelfBlockEntity shelf =
                    (ChiseledBookShelfBlockEntity) level.getBlockEntity(room.at(x, 3, 11));
            if (shelf.getItem(5).isEmpty()) {
                shelf.setItem(5, new ItemStack(Items.BOOK));
            } else {
                // The shelf already holds its last volume; taking it out is the player's touch, and
                // it changes the shelf's occupancy, so its comparator re-reads the slot.
                shelf.removeItem(5, 1);
            }
        }
    }

    /**
     * Touches a bookshelf's first slot last, which releases the room's mechanism in a few ticks.
     */
    private static void unsolveBookshelves(
            final @NotNull ServerLevel level, final @NotNull PlacedPuzzle room) {
        final ChiseledBookShelfBlockEntity shelf =
                (ChiseledBookShelfBlockEntity) level.getBlockEntity(room.at(5, 3, 11));
        shelf.removeItem(0, 1);
    }

    /**
     * Puts each shelf's last book back and takes it out first: a slot already holding the same book
     * is no change to the shelf, so the mechanism would never see its last slot touched again.
     */
    private static void resolveBookshelves(
            final @NotNull ServerLevel level, final @NotNull PlacedPuzzle room) {
        for (final int x : List.of(2, 5, 8)) {
            final ChiseledBookShelfBlockEntity shelf =
                    (ChiseledBookShelfBlockEntity) level.getBlockEntity(room.at(x, 3, 11));
            shelf.removeItem(5, 1);
            shelf.setItem(5, new ItemStack(Items.BOOK));
        }
    }

    /** Ticks a press of the submit button needs to be read and answered. */
    private static final int SUBMIT_TICKS = 5;

    /** The room's submit button. */
    private static @NotNull BlockPos submitButton(final @NotNull PlacedPuzzle room) {
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        room.box().minX(),
                        room.box().minY(),
                        room.box().minZ(),
                        room.box().maxX(),
                        room.box().maxY(),
                        room.box().maxZ())) {
            if (room.level().getBlockState(pos).is(DungeonPuzzleRooms.SUBMIT_BUTTON)) {
                return pos.immutable();
            }
        }
        throw new AssertionError("The " + room.puzzle() + " room has no submit button");
    }

    /** Presses the room's submit button the way a player does. */
    private static void pressSubmit(
            final @NotNull ServerLevel level,
            final @NotNull PlacedPuzzle room,
            final @NotNull Player player) {
        final BlockPos button = submitButton(room);
        level.getBlockState(button)
                .useWithoutItem(
                        level,
                        player,
                        new BlockHitResult(Vec3.atCenterOf(button), Direction.UP, button, false));
    }

    /**
     * Runs {@code then} once the room's mechanism is set and a player has submitted it. Until the
     * submission the room is silent, and a click on its chest says what is missing.
     */
    private static void whenSubmitted(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull PlacedPuzzle room,
            final @NotNull ServerPlayer player,
            final @NotNull EmbeddedChannel inside,
            final @NotNull EmbeddedChannel nearby,
            final @NotNull Runnable then) {
        whenMechanism(
                helper,
                room,
                true,
                SETTLE_TICKS,
                () ->
                        helper.runAfterDelay(
                                10,
                                () -> {
                                    helper.assertTrue(
                                            fanfare(inside).isEmpty() && fanfare(nearby).isEmpty(),
                                            "A mechanism that is set but not submitted must play"
                                                    + " no fanfare");
                                    clear(inside);
                                    helper.assertTrue(
                                            DungeonLockManager.useBlock(player, level, room.chest())
                                                    == InteractionResult.FAIL,
                                            "A right answer nobody submitted must keep the chest"
                                                    + " shut");
                                    final List<String> said = chatTexts(inside);
                                    helper.assertTrue(
                                            said.contains("Press the submit button.")
                                                    && !said.contains(
                                                            "The room's mechanism holds this chest"
                                                                    + " shut."),
                                            "A solved room that nobody submitted must tell the"
                                                    + " player to press the submit button, said "
                                                    + said);
                                    helper.assertTrue(
                                            fanfare(inside).isEmpty(),
                                            "The refusal must not play the fanfare");
                                    pressSubmit(level, room, player);
                                    helper.runAfterDelay(SUBMIT_TICKS, then);
                                }));
    }

    /**
     * Runs {@code then} on the first tick the room's mechanism reports {@code solved}, or its
     * opposite, so a fanfare can be checked against the tick the mechanism changed.
     */
    private static void whenMechanism(
            final @NotNull GameTestHelper helper,
            final @NotNull PlacedPuzzle room,
            final boolean solved,
            final int ticksLeft,
            final @NotNull Runnable then) {
        if (room.solved() == solved) {
            then.run();
        } else if (ticksLeft <= 0) {
            helper.fail(
                    "The room's mechanism never went "
                            + (solved ? "solved" : "unsolved")
                            + " within "
                            + SETTLE_TICKS
                            + " ticks");
        } else {
            helper.runAfterDelay(1, () -> whenMechanism(helper, room, solved, ticksLeft - 1, then));
        }
    }

    /**
     * Releases the room's mechanism, solves the room again, then opens its chest: one solve plays
     * one fanfare, so none of these plays another.
     */
    private static void secondSolveAndChestAreSilent(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull PlacedPuzzle room,
            final @NotNull ServerPlayer insider,
            final @NotNull ServerPlayer near,
            final @NotNull ServerPlayer outsider,
            final @NotNull ServerPlayer latecomer,
            final @NotNull EmbeddedChannel inside,
            final @NotNull EmbeddedChannel nearby) {
        unsolveBookshelves(level, room);
        whenMechanism(
                helper,
                room,
                false,
                SETTLE_TICKS,
                () -> {
                    resolveBookshelves(level, room);
                    whenMechanism(
                            helper,
                            room,
                            true,
                            SETTLE_TICKS,
                            () ->
                                    helper.runAfterDelay(
                                            PuzzleSolveFanfare.lengthTicks() + 3,
                                            () -> {
                                                helper.assertTrue(
                                                        fanfare(inside).isEmpty()
                                                                && fanfare(nearby).isEmpty(),
                                                        "A second solve must not replay the fanfare");
                                                // The answer was submitted before: the chest opens,
                                                // and neither the opening nor a second solve
                                                // replays the fanfare.
                                                helper.assertTrue(
                                                        DungeonLockManager.useBlock(
                                                                        insider,
                                                                        level,
                                                                        room.chest())
                                                                != InteractionResult.FAIL,
                                                        "A submitted puzzle must release its chest");
                                                helper.runAfterDelay(
                                                        20,
                                                        () -> {
                                                            helper.assertTrue(
                                                                    fanfare(inside).isEmpty(),
                                                                    "Opening the solved chest must not replay the fanfare");
                                                            leaveMockPlayers(
                                                                    helper, insider, near, outsider,
                                                                    latecomer);
                                                            room.release();
                                                            helper.succeed();
                                                        });
                                            }));
                });
    }

    /**
     * A lock that refuses a player knocks once, however often they click it: ten clicks inside half
     * a second are one knock, a click after the interval knocks again, and a key that opens the
     * lock clunks.
     */
    public static void lockRefusalsKnockOncePerHalfSecond(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos chest = helper.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
        DungeonLockManager.applyPlanForPiece(
                level,
                new DungeonLockPlan(List.of(chest.asLong()), List.of(), List.of(), List.of()),
                BoundingBox.fromCorners(chest, chest));
        final ServerPlayer player = joinMockPlayer(helper, chest.offset(1, 0, 0));
        final EmbeddedChannel channel = channelOf(player);

        for (int click = 0; click < 10; click++) {
            helper.assertTrue(
                    DungeonLockManager.useBlock(player, level, chest) == InteractionResult.FAIL,
                    "A rusted lock must refuse a player without a key");
        }
        final List<ClientboundSoundPacket> knocks = sounds(channel);
        helper.assertTrue(
                knocks.size() == 1,
                "Ten clicks inside half a second must knock once, heard " + knocks.size());
        helper.assertTrue(
                knocks.getFirst().getSound().value() == SoundEvents.CHEST_LOCKED,
                "A refusal must knock on the locked-chest sound, got "
                        + knocks.getFirst().getSound());

        helper.runAfterDelay(
                DungeonLockManager.REFUSAL_SOUND_INTERVAL_TICKS + 1,
                () -> {
                    clear(channel);
                    DungeonLockManager.useBlock(player, level, chest);
                    helper.assertTrue(
                            sounds(channel).size() == 1,
                            "A click after the interval must knock once more");
                    clear(channel);
                    player.getInventory().setItem(0, EnumDungeonKeyType.RUSTED.createStack());
                    helper.assertTrue(
                            DungeonLockManager.useBlock(player, level, chest)
                                    != InteractionResult.FAIL,
                            "A rusted key must open a rusted lock");
                    final List<ClientboundSoundPacket> unlocked = sounds(channel);
                    helper.assertTrue(
                            unlocked.size() == 1
                                    && unlocked.getFirst().getSound().value()
                                            == SoundEvents.VAULT_OPEN_SHUTTER,
                            "A key opening a lock must clunk on the vault-shutter sound, heard "
                                    + unlocked);
                    leaveMockPlayers(helper, player);
                    helper.succeed();
                });
    }

    /**
     * A dungeon spawner's mobs come out armed the way vanilla arms them: the dungeon's own tier tag
     * is bookkeeping, not spawn configuration, so the vanilla spawner must still finalize the mob
     * and give it its weapon. No dungeon mob carries a shield, so legacy combat has nothing to
     * strip either.
     */
    public static void dungeonSpawnerMobsCarryVanillaGear(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos spawner = darkSpawnerRoom(level, helper);
        final ServerPlayer player = joinMockPlayer(helper, spawner.offset(1, 0, 0));
        // The light engine and the block entities settle over the next ticks, so the room is dark
        // and the spawner is live before the spawn path runs.
        whenSpawnerTicks(
                helper, level, spawner, () -> gearFromSpawners(helper, level, spawner, player));
    }

    private static void gearFromSpawners(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner,
            final @NotNull ServerPlayer player) {
        final int tier = EnumDungeonTier.TIER_3.tier;

        // A piglin adult rolls a weapon; one in five piglins is a baby, which vanilla arms with
        // nothing.
        Mob piglin = null;
        for (int attempt = 0; attempt < 32 && (piglin == null || piglin.isBaby()); attempt++) {
            if (piglin != null) {
                piglin.discard();
            }
            piglin = spawnFromSpawner(level, spawner, "minecraft:piglin", tier);
        }
        helper.assertTrue(piglin != null && !piglin.isBaby(), "No adult piglin spawned");
        assertHanded(
                helper, "piglin", piglin, Items.CROSSBOW, Items.GOLDEN_SWORD, Items.GOLDEN_SPEAR);
        piglin.discard();

        final Mob brute = spawnFromSpawner(level, spawner, "minecraft:piglin_brute", tier);
        assertHanded(helper, "piglin_brute", brute, Items.GOLDEN_AXE);
        brute.discard();

        for (final String archer :
                List.of("minecraft:skeleton", "minecraft:stray", "minecraft:bogged")) {
            final Mob mob = spawnFromSpawner(level, spawner, archer, tier);
            assertHanded(helper, archer, mob, Items.BOW);
            mob.discard();
        }

        final Mob witherSkeleton =
                spawnFromSpawner(level, spawner, "minecraft:wither_skeleton", tier);
        assertHanded(helper, "wither_skeleton", witherSkeleton, Items.STONE_SWORD);
        witherSkeleton.discard();

        // Vanilla rolls these weapons rarely, so an empty hand is the usual vanilla outcome.
        final List<String> shufflers = List.of("minecraft:zombie", "minecraft:husk");
        for (final String shuffler : shufflers) {
            final Mob mob = spawnFromSpawner(level, spawner, shuffler, tier);
            assertVanillaRoll(
                    helper, shuffler, mob, Items.IRON_SWORD, Items.IRON_SPEAR, Items.IRON_SHOVEL);
            mob.discard();
        }
        final Mob zombifiedPiglin =
                spawnFromSpawner(level, spawner, "minecraft:zombified_piglin", tier);
        assertHanded(
                helper,
                "zombified_piglin",
                zombifiedPiglin,
                Items.GOLDEN_SWORD,
                Items.GOLDEN_SPEAR);
        zombifiedPiglin.discard();
        final Mob drowned = spawnFromSpawner(level, spawner, "minecraft:drowned", tier);
        assertVanillaRoll(helper, "drowned", drowned, Items.TRIDENT, Items.FISHING_ROD);
        drowned.discard();

        final Mob spider = spawnFromSpawner(level, spawner, "minecraft:spider", tier);
        helper.assertTrue(
                spider.getMainHandItem().isEmpty() && spider.getOffhandItem().isEmpty(),
                "A spider has no vanilla equipment, held " + spider.getMainHandItem());
        spider.discard();

        leaveMockPlayers(helper, player);
        helper.succeed();
    }

    /**
     * Vanilla scales spawn gear by the difficulty it finalizes a mob with, so a dungeon tier sets a
     * floor under that difficulty: tier 1 adds nothing to an easy world, each tier raises the
     * multiplier by a quarter, and tier 5 reaches the hardest vanilla multiplier. A world already
     * harder than the floor keeps its own difficulty, and a tier 5 spawner does roll armour.
     */
    public static void dungeonSpawnerGearScalesWithTier(final @NotNull GameTestHelper helper) {
        final DifficultyInstance easy = new DifficultyInstance(Difficulty.EASY, 0L, 0L, 0.0F);
        float previous = -1.0F;
        for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
            final float multiplier =
                    DungeonSpawners.difficultyFor(easy, tier.tier).getSpecialMultiplier();
            final float expected = (tier.tier - 1) / 4.0F;
            helper.assertTrue(
                    Math.abs(multiplier - expected) < 1.0E-6F,
                    "Tier "
                            + tier.tier
                            + " must scale gear by "
                            + expected
                            + ", got "
                            + multiplier);
            helper.assertTrue(
                    multiplier >= previous,
                    "Gear scaling must not fall from tier " + (tier.tier - 1) + " to " + tier.tier);
            previous = multiplier;
        }

        final DifficultyInstance hard =
                new DifficultyInstance(Difficulty.HARD, 72_000_000L, 3_600_000L, 1.0F);
        helper.assertTrue(
                hard.getEffectiveDifficulty() > 4.0F,
                "The test's hard difficulty must already be above every tier floor");
        helper.assertTrue(
                DungeonSpawners.difficultyFor(hard, EnumDungeonTier.TIER_5.tier) == hard,
                "A world harder than a tier's floor must keep its own difficulty");

        final ServerLevel level = helper.getLevel();
        final BlockPos spawner =
                darkSpawnerRoom(level, helper.absolutePos(BlockPos.ZERO).offset(512, 4, 512));
        final ServerPlayer player = joinMockPlayer(helper, spawner.offset(1, 0, 0));
        whenSpawnerTicks(
                helper, level, spawner, () -> armouredZombies(helper, level, spawner, player));
    }

    private static void armouredZombies(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner,
            final @NotNull ServerPlayer player) {
        int armoured = 0;
        for (int spawn = 0; spawn < 100; spawn++) {
            final Mob zombie =
                    spawnFromSpawner(
                            level, spawner, "minecraft:zombie", EnumDungeonTier.TIER_5.tier);
            if (!zombie.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                    || !zombie.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                    || !zombie.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
                    || !zombie.getItemBySlot(EquipmentSlot.FEET).isEmpty()) {
                armoured++;
            }
            zombie.discard();
        }
        helper.assertTrue(
                armoured > 0,
                "A tier 5 spawner must scale the dungeon's armour rolls, none of 100 zombies wore any");
        leaveMockPlayers(helper, player);
        helper.succeed();
    }

    /** The room at the test's own origin, one block above it. */
    static @NotNull BlockPos darkSpawnerRoom(
            final @NotNull ServerLevel level, final @NotNull GameTestHelper helper) {
        return darkSpawnerRoom(level, helper.absolutePos(BlockPos.ZERO).offset(0, 4, 0));
    }

    /**
     * A stone room with an unlit, air-filled 3x4x3 inside, so dungeon spawners may spawn. The
     * spawner sits in the room's lowest layer and picks a spawn position one block below, level
     * with or one block above itself: the room is four high so a mob as tall as a wither skeleton
     * (2.4 blocks) fits in that top position, which the room's old three-block height did not
     * allow.
     */
    private static @NotNull BlockPos darkSpawnerRoom(
            final @NotNull ServerLevel level, final @NotNull BlockPos center) {
        forceChunks(
                level,
                BoundingBox.fromCorners(center.offset(-2, -1, -2), center.offset(2, 4, 2)),
                true);
        for (int x = -2; x <= 2; x++) {
            for (int y = -1; y <= 4; y++) {
                for (int z = -2; z <= 2; z++) {
                    final boolean shell =
                            x == -2 || x == 2 || z == -2 || z == 2 || y == -1 || y == 4;
                    level.setBlock(
                            center.offset(x, y, z),
                            shell
                                    ? Blocks.STONE.defaultBlockState()
                                    : Blocks.AIR.defaultBlockState(),
                            3);
                }
            }
        }
        return center;
    }

    /** How long a spawner test waits for its room's chunk to tick entities. */
    private static final long SPAWNER_CHUNK_WAIT_NANOS = 90_000_000_000L;

    /**
     * Runs {@code action} once the chunk of a spawner room ticks its entities. A spawner does not
     * spawn in a chunk that does not, and how soon that happens depends on the host's load. The
     * wait is bounded in wall-clock time, not ticks: a stalled server catches up by running dozens
     * of ticks back to back, which burns a tick budget without giving the chunk's loading any time.
     * The test's own tick limit sits far above what the wait can use.
     */
    static void whenSpawnerTicks(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner,
            final @NotNull Runnable action) {
        final long deadline = System.nanoTime() + SPAWNER_CHUNK_WAIT_NANOS;
        helper.runAfterDelay(3, () -> awaitEntityTicking(helper, level, spawner, action, deadline));
    }

    private static void awaitEntityTicking(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner,
            final @NotNull Runnable action,
            final long deadline) {
        if (level.isPositionEntityTicking(spawner)) {
            action.run();
            return;
        }
        helper.assertTrue(
                System.nanoTime() < deadline,
                "The spawner room's chunk never began ticking entities: loaded="
                        + (level.getChunkSource()
                                        .getChunkNow(spawner.getX() >> 4, spawner.getZ() >> 4)
                                != null)
                        + ", forced="
                        + level.getForceLoadedChunks()
                                .contains(ChunkPos.pack(spawner.getX() >> 4, spawner.getZ() >> 4)));
        helper.runAfterDelay(1, () -> awaitEntityTicking(helper, level, spawner, action, deadline));
    }

    /**
     * Spawns one mob from a dungeon spawner exactly as the dungeon builds it, with its delays and
     * range shortened so the test need not wait ticks. Leftover mobs of an earlier spawn are
     * discarded first, so the returned mob is always the one this call spawned. A spawn that never
     * happens throws an exception, not an error: the game test framework fails the one test for an
     * exception from a scheduled callback, but an error ends the whole server.
     */
    private static @NotNull Mob spawnFromSpawner(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final @NotNull String entity,
            final int tier) {
        return spawnFromSpawner(level, pos, entity, tier, null);
    }

    /** As above, for a spawner that names {@code theme}, as every dungeon spawner does. */
    static @NotNull Mob spawnFromSpawner(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final @NotNull String entity,
            final int tier,
            final @Nullable EnumDungeonTheme theme) {
        for (final Mob leftover : level.getEntitiesOfClass(Mob.class, spawnerArea(pos))) {
            leftover.discard();
        }
        final EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(entity));
        final CompoundTag tag =
                DungeonSpawners.spawnerTag(Identifier.parse(entity), tier, 1, theme);
        tag.putInt("MinSpawnDelay", 0);
        tag.putInt("MaxSpawnDelay", 0);
        tag.putInt("SpawnCount", 1);
        tag.putInt("SpawnRange", 1);
        tag.putInt("MaxNearbyEntities", 64);
        tag.putInt("RequiredPlayerRange", 64);
        level.setBlock(pos, Blocks.SPAWNER.defaultBlockState(), 3);
        if (!(level.getBlockEntity(pos) instanceof SpawnerBlockEntity spawner)) {
            throw new IllegalStateException("A spawner block must have a spawner block entity");
        }
        spawner.loadWithComponents(
                TagValueInput.create(new ProblemReporter.Collector(), level.registryAccess(), tag));
        for (int attempt = 0; attempt < 64; attempt++) {
            spawner.getSpawner().serverTick(level, pos);
            for (final Mob spawned : level.getEntitiesOfClass(Mob.class, spawnerArea(pos))) {
                if (spawned.getType() == type) {
                    return spawned;
                }
            }
        }
        throw new IllegalStateException(
                "The dungeon spawner never spawned "
                        + entity
                        + ": players="
                        + level.players().size()
                        + ", nearPlayer="
                        + level.hasNearbyAlivePlayer(
                                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 64)
                        + ", spawnerBlocksWork="
                        + level.isSpawnerBlockEnabled()
                        + ", entityTicking="
                        + level.isPositionEntityTicking(pos)
                        + ", difficulty="
                        + level.getDifficulty()
                        + ", blockLight="
                        + level.getBrightness(LightLayer.BLOCK, pos)
                        + ", skyLight="
                        + level.getBrightness(LightLayer.SKY, pos)
                        + ", spawnData="
                        + spawner.saveCustomOnly(level.registryAccess())
                                .getCompound("SpawnData")
                                .map(CompoundTag::size)
                                .orElse(-1)
                        + ", control="
                        + control(level, pos, type));
    }

    /**
     * Whether the level admits this mob at the spawner's position at all, and whether a plain add
     * is visible.
     */
    private static <T extends Entity> @NotNull String control(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final @NotNull EntityType<T> type) {
        final BlockPos spawnPos = pos.above();
        final boolean collision =
                level.noCollision(
                        type.getSpawnAABB(
                                spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5));
        final boolean rules =
                SpawnPlacements.checkSpawnRules(
                        type, level, EntitySpawnReason.SPAWNER, spawnPos, level.getRandom());
        final T created = type.create(level, EntitySpawnReason.SPAWNER);
        boolean obstruction = true;
        boolean visible = false;
        if (created != null) {
            obstruction = ((Mob) created).checkSpawnObstruction(level);
            created.snapTo(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 0.0F, 0.0F);
            level.addFreshEntity(created);
            visible = level.getEntitiesOfClass(Mob.class, spawnerArea(pos)).contains(created);
            created.discard();
        }
        return "collision="
                + collision
                + ",rules="
                + rules
                + ",obstruction="
                + obstruction
                + ",manualVisible="
                + visible;
    }

    private static @NotNull AABB spawnerArea(final @NotNull BlockPos pos) {
        return new AABB(
                pos.getX() - 3,
                pos.getY() - 2,
                pos.getZ() - 3,
                pos.getX() + 4,
                pos.getY() + 4,
                pos.getZ() + 4);
    }

    private static void assertHanded(
            final @NotNull GameTestHelper helper,
            final @NotNull String entity,
            final @NotNull Mob mob,
            final @NotNull Item... weapons) {
        final ItemStack hand = mob.getMainHandItem();
        helper.assertTrue(
                !hand.isEmpty() && List.of(weapons).contains(hand.getItem()),
                "A dungeon " + entity + " must hold one of " + List.of(weapons) + ", held " + hand);
        assertNoShield(helper, entity, mob);
    }

    private static void assertVanillaRoll(
            final @NotNull GameTestHelper helper,
            final @NotNull String entity,
            final @NotNull Mob mob,
            final @NotNull Item... weapons) {
        final ItemStack hand = mob.getMainHandItem();
        helper.assertTrue(
                hand.isEmpty() || List.of(weapons).contains(hand.getItem()),
                "A dungeon "
                        + entity
                        + " must hold nothing or one of "
                        + List.of(weapons)
                        + ", held "
                        + hand);
        assertNoShield(helper, entity, mob);
    }

    private static void assertNoShield(
            final @NotNull GameTestHelper helper,
            final @NotNull String entity,
            final @NotNull Mob mob) {
        helper.assertTrue(
                !mob.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.SHIELD)
                        && !mob.getItemBySlot(EquipmentSlot.OFFHAND).is(Items.SHIELD),
                "A dungeon "
                        + entity
                        + " must carry no shield, so legacy combat has none to strip");
    }

    /**
     * One right-click on a locked boss door says its message once. An iron door's use does not
     * consume the click, so a client tries the main hand and then the off hand and sends the use
     * twice; the second hand of one click must not say it again, while a second click must. The
     * miniboss door is the same iron door. A chest's use does consume the click, so its refusal is
     * one use per click already: the rusted and puzzle chests must stay at one message.
     */
    public static void aRefusedClickSaysItsMessageOnce(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos bossDoor = helper.absolutePos(new BlockPos(1, 1, 1));
        final BlockPos minibossDoor = helper.absolutePos(new BlockPos(3, 1, 1));
        final BlockPos rustedChest = helper.absolutePos(new BlockPos(1, 1, 3));
        final BlockPos puzzleChest = helper.absolutePos(new BlockPos(3, 1, 3));
        for (final BlockPos door : List.of(bossDoor, minibossDoor)) {
            level.setBlock(
                    door,
                    Blocks.IRON_DOOR
                            .defaultBlockState()
                            .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER),
                    3);
            level.setBlock(
                    door.above(),
                    Blocks.IRON_DOOR
                            .defaultBlockState()
                            .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER),
                    3);
        }
        level.setBlock(rustedChest, Blocks.CHEST.defaultBlockState(), 3);
        level.setBlock(puzzleChest, Blocks.CHEST.defaultBlockState(), 3);
        DungeonLockManager.applyPlanForPiece(
                level,
                new DungeonLockPlan(
                        List.of(rustedChest.asLong()),
                        List.of(),
                        List.of(
                                new DungeonLockPlan.Door(
                                        bossDoor.asLong(), Optional.of(EnumDungeonKeyType.BOSS)),
                                new DungeonLockPlan.Door(
                                        minibossDoor.asLong(),
                                        Optional.of(EnumDungeonKeyType.MINIBOSS))),
                        List.of()),
                BoundingBox.fromCorners(bossDoor, puzzleChest));
        DungeonLockManager.lockPuzzleChest(level, puzzleChest);

        final ServerPlayer player =
                joinMockPlayer(helper, helper.absolutePos(new BlockPos(2, 1, 2)));
        final EmbeddedChannel channel = channelOf(player);

        assertClickSaysOnce(
                helper,
                channel,
                "This lock needs a Boss Key.",
                player,
                level,
                bossDoor,
                InteractionHand.MAIN_HAND,
                InteractionHand.OFF_HAND);
        assertClickSaysOnce(
                helper,
                channel,
                "This lock needs a Miniboss Key.",
                player,
                level,
                minibossDoor,
                InteractionHand.MAIN_HAND,
                InteractionHand.OFF_HAND);
        assertClickSaysOnce(
                helper,
                channel,
                "This lock needs a Rusted Key.",
                player,
                level,
                rustedChest,
                InteractionHand.MAIN_HAND);
        assertClickSaysOnce(
                helper,
                channel,
                "The room's mechanism holds this chest shut.",
                player,
                level,
                puzzleChest,
                InteractionHand.MAIN_HAND);
        // A second click is a new attempt, not the other hand of the first one.
        assertClickSaysOnce(
                helper,
                channel,
                "This lock needs a Boss Key.",
                player,
                level,
                bossDoor,
                InteractionHand.MAIN_HAND,
                InteractionHand.OFF_HAND);
        leaveMockPlayers(helper, player);
        helper.succeed();
    }

    /**
     * Delivers one right-click as the client's own use packets - the {@code hands} it sends, in
     * order - and asserts {@code message} came back exactly once.
     */
    private static void assertClickSaysOnce(
            final @NotNull GameTestHelper helper,
            final @NotNull EmbeddedChannel channel,
            final @NotNull String message,
            final @NotNull ServerPlayer player,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final @NotNull InteractionHand... hands) {
        clear(channel);
        for (final InteractionHand hand : hands) {
            player.gameMode.useItemOn(
                    player,
                    level,
                    player.getItemInHand(hand),
                    hand,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        }
        final List<String> said = chatTexts(channel);
        helper.assertTrue(
                said.equals(List.of(message)),
                "One click at "
                        + pos.toShortString()
                        + " as a client sends it ("
                        + hands.length
                        + " uses) must say \""
                        + message
                        + "\" once, said "
                        + said);
    }

    /** Every chat line the server sent, without taking the packets out of the channel. */
    static @NotNull List<String> chatTexts(final @NotNull EmbeddedChannel channel) {
        channel.flushOutbound();
        final List<String> said = new ArrayList<>();
        for (final Object packet : channel.outboundMessages()) {
            collectChats(packet, said);
        }
        return said;
    }

    private static void collectChats(
            final @NotNull Object packet, final @NotNull List<String> said) {
        if (packet instanceof ClientboundSystemChatPacket chat) {
            said.add(chat.content().getString());
        } else if (packet instanceof BundlePacket<?> bundle) {
            for (final Object child : bundle.subPackets()) {
                collectChats(child, said);
            }
        }
    }

    /**
     * A player joined through the server's own player list, on an embedded connection, standing at
     * {@code seat}; its packets are the channel {@link #channelOf} returns.
     */
    static @NotNull ServerPlayer joinMockPlayer(
            final @NotNull GameTestHelper helper, final @NotNull BlockPos seat) {
        final ServerPlayer player = GameTestPlayers.mockServerPlayerInLevel(helper);
        player.setPos(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5);
        return player;
    }

    static void leaveMockPlayers(
            final @NotNull GameTestHelper helper, final @NotNull ServerPlayer... players) {
        for (final ServerPlayer player : players) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    /** The packets the server sent {@code player}: its embedded client connection keeps them. */
    static @NotNull EmbeddedChannel channelOf(final @NotNull ServerPlayer player) {
        try {
            return (EmbeddedChannel)
                    fieldValue(fieldValue(player.connection, "connection"), "channel");
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot reach a mock player's connection", exception);
        }
    }

    private static @Nullable Object fieldValue(
            final @NotNull Object target, final @NotNull String name)
            throws ReflectiveOperationException {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                final Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException ignored) {
                // Look on the superclass.
            }
        }
        throw new NoSuchFieldException(target.getClass().getName() + "." + name);
    }

    /** Every sound packet {@code channel} has been sent, without taking them out of it. */
    static @NotNull List<ClientboundSoundPacket> sounds(final @NotNull EmbeddedChannel channel) {
        channel.flushOutbound();
        final List<ClientboundSoundPacket> heard = new ArrayList<>();
        for (final Object packet : channel.outboundMessages()) {
            collectSounds(packet, heard);
        }
        return heard;
    }

    /** Forgets the packets {@code channel} holds, so the next read starts counting from now. */
    static void clear(final @NotNull EmbeddedChannel channel) {
        channel.flushOutbound();
        channel.outboundMessages().clear();
    }

    private static void collectSounds(
            final @NotNull Object packet, final @NotNull List<ClientboundSoundPacket> heard) {
        if (packet instanceof ClientboundSoundPacket sound) {
            heard.add(sound);
        } else if (packet instanceof BundlePacket<?> bundle) {
            for (final Object child : bundle.subPackets()) {
                collectSounds(child, heard);
            }
        }
    }

    /** Only the fanfare's note-block sounds, out of the packets {@code channel} holds. */
    private static @NotNull List<ClientboundSoundPacket> fanfare(
            final @NotNull EmbeddedChannel channel) {
        final List<ClientboundSoundPacket> notes = new ArrayList<>();
        for (final ClientboundSoundPacket sound : sounds(channel)) {
            final SoundEvent event = sound.getSound().value();
            if (event == SoundEvents.NOTE_BLOCK_BIT.value()
                    || event == SoundEvents.NOTE_BLOCK_PLING.value()) {
                notes.add(sound);
            }
        }
        return notes;
    }

    /**
     * The note-block note index that sounds at {@code pitch}, the inverse of {@link
     * NoteBlock#getPitchFromNote}.
     */
    private static int noteOf(final float pitch) {
        return (int) Math.round(12.0 + 12.0 * Math.log(pitch) / Math.log(2.0));
    }

    /**
     * Ticks a puzzle's circuit gets to settle: its lanes hold comparators and the gate two
     * repeaters.
     */
    private static final int SETTLE_TICKS = 30;

    private static final @NotNull AtomicInteger PUZZLE_SLOTS = new AtomicInteger();
    private static final int PUZZLE_RUN_X = 12288 + 1024 * new Random().nextInt(4096);

    private static @NotNull PlacedPuzzle placePuzzle(
            final @NotNull GameTestHelper helper,
            final DungeonPuzzleRooms.@NotNull EnumPuzzle puzzle,
            final @NotNull Rotation rotation) {
        final ServerLevel level = helper.getLevel();
        // Sculk dungeons are the only ones whose room pool includes the stealth room.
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
                                                        .equals(puzzle.template()))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new AssertionError(
                                                "The sculk room pool must offer " + puzzle));
        // Far from the test grid, each room in its own chunks, so one test releasing its chunks
        // never stops another's.
        // The test world is kept between runs, so every run builds in fresh chunks, away from the
        // last run's frames.
        final int slot = PUZZLE_SLOTS.getAndIncrement();
        final BlockPos origin =
                new BlockPos(PUZZLE_RUN_X + 64 * (slot % 16), 100, 12288 + 64 * (slot / 16));
        final BoundingBox box =
                element.getBoundingBox(level.getStructureTemplateManager(), origin, rotation);
        forceChunks(level, box, true);
        // A chunk only ticks blocks and entities once its eight neighbours are loaded too. Load
        // them now rather than
        // leave them to asynchronous worldgen, which a sprinting GameTest server can outrun by the
        // whole test.
        for (int x = (box.minX() >> 4) - 1; x <= (box.maxX() >> 4) + 1; x++) {
            for (int z = (box.minZ() >> 4) - 1; z <= (box.maxZ() >> 4) + 1; z++) {
                level.getChunk(x, z);
            }
        }
        element.place(
                level.getStructureTemplateManager(),
                level,
                level.structureManager(),
                level.getChunkSource().getGenerator(),
                origin,
                origin,
                rotation,
                box,
                RandomSource.create(0),
                LiquidSettings.IGNORE_WATERLOGGING,
                false);
        // Production settles a freshly placed puzzle room (VariantSinglePoolElement and
        // StagedDungeonJob), which shapes its dust, pokes every component and locks the chest.
        // Placement alone leaves the circuit dormant, and a dormant circuit reads as a solved one
        // for any room whose lane is satisfied at low input - the sluice's single lane is - so a
        // room placed without this can open its chest for a tick or two. That was the flake in
        // puzzle_rooms_place_whole_and_hold_their_chests. Settle here, as the game does.
        DungeonPuzzleRooms.finishPlacement(level, box);
        return new PlacedPuzzle(level, puzzle, origin, rotation, box);
    }

    /**
     * Runs {@code then} once every chunk of the room ticks blocks and entities. Puzzles answer
     * through scheduled redstone, fluid and entity ticks; on a fresh chunk those wait until the
     * chunk is promoted to ticking, and a sprinting GameTest server would spend the test's tick
     * window before that. Each waiting tick is padded to a real server's 50 ms.
     */
    private static void whenTicking(
            final @NotNull GameTestHelper helper,
            final @NotNull PlacedPuzzle room,
            final @NotNull Runnable then) {
        final ServerLevel level = room.level();
        final BoundingBox box = room.box();
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                if (!level.shouldTickBlocksAt(ChunkPos.pack(x, z))
                        || !level.isPositionEntityTicking(
                                new BlockPos(x << 4, box.minY(), z << 4))) {
                    LockSupport.parkNanos(50_000_000L);
                    helper.runAfterDelay(1, () -> whenTicking(helper, room, then));
                    return;
                }
            }
        }
        then.run();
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

    private static void use(
            final @NotNull ServerLevel level,
            final @NotNull Player player,
            final @NotNull BlockPos pos) {
        level.getBlockState(pos)
                .useWithoutItem(
                        level,
                        player,
                        new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static void shootAt(
            final @NotNull ServerLevel level, final @NotNull PlacedPuzzle room, final int x) {
        final Vec3 from = Vec3.atCenterOf(room.at(x, 3, 8));
        final Vec3 to = Vec3.atCenterOf(room.at(x, 3, 11));
        final Arrow arrow =
                new Arrow(level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
        final Vec3 direction = to.subtract(from);
        arrow.shoot(direction.x, direction.y, direction.z, 2.0F, 0.0F);
        level.addFreshEntity(arrow);
    }

    private record PlacedPuzzle(
            @NotNull ServerLevel level,
            DungeonPuzzleRooms.@NotNull EnumPuzzle puzzle,
            @NotNull BlockPos origin,
            @NotNull Rotation rotation,
            @NotNull BoundingBox box) {
        @NotNull
        BlockPos at(final int x, final int y, final int z) {
            return StructureTemplate.calculateRelativePosition(
                            new StructurePlaceSettings().setRotation(this.rotation),
                            new BlockPos(x, y, z))
                    .offset(this.origin);
        }

        /** The room's reward chest, wherever the template puts it in the piece. */
        @NotNull
        BlockPos chest() {
            for (final BlockPos pos :
                    BlockPos.betweenClosed(
                            this.box.minX(),
                            this.box.minY(),
                            this.box.minZ(),
                            this.box.maxX(),
                            this.box.maxY(),
                            this.box.maxZ())) {
                if (this.level.getBlockState(pos).getBlock() instanceof ChestBlock) {
                    return pos.immutable();
                }
            }
            throw new AssertionError("The " + this.puzzle + " room holds no reward chest");
        }

        boolean solved() {
            return DungeonPuzzleRooms.isSolved(this.level, this.chest());
        }

        void release() {
            forceChunks(this.level, this.box, false);
        }
    }

    private static void killWith(
            final @NotNull GameTestHelper helper,
            final @NotNull Player player,
            final @NotNull ItemStack weapon,
            final @NotNull BlockPos pos) {
        final Pig victim = helper.spawnWithNoFreeWill(EntityTypes.PIG, pos);
        victim.setHealth(0.1F);
        player.snapTo(helper.absoluteVec(Vec3.atBottomCenterOf(pos)));
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.attack(victim);
        helper.assertTrue(victim.isDeadOrDying(), "The victim must die from the hit");
    }

    private static int effectAmplifier(
            final @NotNull LivingEntity entity, final @NotNull Holder<MobEffect> effect) {
        final MobEffectInstance instance = entity.getEffect(effect);
        return instance == null ? -1 : instance.getAmplifier();
    }

    private static boolean struck(
            final @NotNull LivingEntity entity, final DungeonEnchantments.@NotNull Nova nova) {
        return nova.ignites()
                ? entity.getRemainingFireTicks() > 0
                : nova.effects().stream().allMatch(entity::hasEffect);
    }

    private static double armorOf(
            final @NotNull ItemStack stack, final @NotNull EquipmentSlot slot) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                .compute(Attributes.ARMOR, 0.0, slot);
    }

    private static @NotNull ItemStack anvil(
            final @NotNull Player player,
            final @NotNull ItemStack input,
            final @NotNull ItemStack addition) {
        final AnvilMenu menu = new AnvilMenu(0, player.getInventory(), ContainerLevelAccess.NULL);
        menu.getSlot(0).set(input);
        menu.getSlot(1).set(addition);
        menu.createResult();
        return menu.getSlot(2).getItem();
    }

    private static @NotNull ItemEnchantments storedEnchantment(
            final @NotNull Holder<Enchantment> enchantment, final int level) {
        final ItemEnchantments.Mutable stored =
                new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        stored.set(enchantment, level);
        return stored.toImmutable();
    }

    private static @NotNull ItemStack enchanted(
            final HolderLookup.@NotNull RegistryLookup<Enchantment> enchantments,
            final @NotNull Item item,
            final @NotNull ResourceKey<Enchantment> key,
            final int level) {
        final ItemStack stack = new ItemStack(item);
        stack.enchant(enchantments.getOrThrow(key), level);
        return stack;
    }

    private static @NotNull ResourceKey<Enchantment> key(final @NotNull String name) {
        return ResourceKey.create(Registries.ENCHANTMENT, ProceduralDungeon.of(name));
    }

    private static int keyCount(
            final @NotNull Player player, final @NotNull EnumDungeonKeyType type) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            final ItemStack stack = player.getInventory().getItem(slot);
            if (type.matches(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /** Places {@code piece} and records its locks; returns how many pieces were placed (0 or 1). */
    private static int place(
            final @NotNull ServerLevel level,
            final @NotNull StagedDungeonLayout layout,
            final @NotNull StagedDungeonPieceSpec piece) {
        final int placed =
                StagedDungeonGenerationManager.placeSynchronously(
                        level, List.of(piece), LiquidSettings.IGNORE_WATERLOGGING);
        DungeonLockManager.applyPlanForPiece(level, layout.lockPlan(), piece.boundingBox());
        return placed;
    }

    private static @NotNull List<StagedDungeonPieceSpec> pieces(
            final @NotNull StagedDungeonLayout layout, final @NotNull Identifier template) {
        return layout.pieces().stream()
                .filter(
                        piece ->
                                piece.element() instanceof VariantSinglePoolElement variant
                                        && variant.templateLocation().equals(template))
                .toList();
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

    private static @NotNull List<Identifier> ejectedLoot(
            final @NotNull List<Weighted<ResourceKey<LootTable>>> lootTables) {
        return lootTables.stream().map(weighted -> weighted.value().identifier()).toList();
    }

    private static @NotNull List<EnumDungeonTier> lootSequence(final long seed) {
        final Random random = new Random(seed);
        final List<EnumDungeonTier> result = new ArrayList<>();
        for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
            for (int roll = 0; roll < 32; roll++) {
                result.add(tier.randomLootTier(random));
            }
        }
        return result;
    }

    public record TestCase(@NotNull String path, @NotNull Consumer<GameTestHelper> function) {}
}

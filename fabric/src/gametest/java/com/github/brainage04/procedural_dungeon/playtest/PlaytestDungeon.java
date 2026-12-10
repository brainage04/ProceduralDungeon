package com.github.brainage04.procedural_dungeon.playtest;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.command.GenerateDungeonCommand;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * Builds a dungeon through the staged generator, as players get it, and drops a player into its
 * start room with gear for its tier once the job completes.
 */
final class PlaytestDungeon {
    /** Each build goes further along x, so dungeons never overlap. */
    private static final @NotNull AtomicInteger BUILDS = new AtomicInteger();

    private static final int SPACING = 1024;
    private static final int ATTEMPTS = 8;
    private static final long NANOS_PER_MILLISECOND = 1_000_000L;
    private static final int OVERWORLD_START_Y = 20;
    private static final int OTHER_DIMENSION_START_Y = 64;
    private static final int PLAYTEST_FOOD_COUNT = 32;
    private static final int PLAYTEST_BOOK_COUNT = 16;
    private static final int PLAYTEST_EXPERIENCE_LEVELS = 30;
    private static final @NotNull List<PendingBuild> PENDING = new ArrayList<>();

    private PlaytestDungeon() {}

    static boolean start(
            final @NotNull ServerPlayer player,
            final @NotNull Optional<EnumDungeonTheme> requestedTheme,
            final @NotNull Optional<EnumDungeonTier> requestedTier) {
        final RandomSource random = RandomSource.create();
        final EnumDungeonTheme theme =
                requestedTheme.orElseGet(
                        () ->
                                EnumDungeonTheme.values()[
                                        random.nextInt(EnumDungeonTheme.values().length)]);
        final EnumDungeonTier tier =
                requestedTier.orElseGet(
                        () ->
                                EnumDungeonTier.values()[
                                        random.nextInt(EnumDungeonTier.values().length)]);
        final ServerLevel level = player.level().getServer().getLevel(theme.dimension);
        if (level == null) {
            player.sendSystemMessage(
                    Component.literal(
                            "Playtest: dimension %s is missing."
                                    .formatted(theme.dimension.identifier())));
            return false;
        }

        final String label = "Tier %d %s".formatted(tier.tier, theme.getName().getString());
        player.sendSystemMessage(
                Component.literal(
                        "Playtest: building a %s dungeon in the background...".formatted(label)));
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            final int build = BUILDS.incrementAndGet();
            final BlockPos origin =
                    new BlockPos(
                            build * SPACING,
                            startHeight(level),
                            SPACING * (attempt % 2 == 0 ? 1 : -1));
            final Optional<StagedDungeonLayout> layout =
                    GenerateDungeonCommand.compileLayout(
                            level, theme, tier, tier.worldgenSize, origin);
            if (layout.isEmpty()) {
                continue;
            }
            final StagedDungeonGenerationManager.EnqueueResult result =
                    StagedDungeonGenerationManager.enqueue(
                            level,
                            layout.get(),
                            LiquidSettings.IGNORE_WATERLOGGING,
                            StagedDungeonGenerationManager.JobOptions.DEFAULT);
            if (!result.accepted()) {
                player.sendSystemMessage(
                        Component.literal(
                                "Playtest: the dungeon was not scheduled: " + result.rejection()));
                return false;
            }
            PENDING.add(
                    new PendingBuild(
                            player,
                            level,
                            result.id(),
                            label,
                            tier,
                            layout.get(),
                            System.nanoTime()));
            return true;
        }
        player.sendSystemMessage(
                Component.literal(
                        "Playtest: no %s layout fit after %d tries.".formatted(label, ATTEMPTS)));
        return false;
    }

    /** Server tick: teleports each player whose dungeon finished building. */
    static void tick() {
        for (Iterator<PendingBuild> iterator = PENDING.iterator(); iterator.hasNext(); ) {
            final PendingBuild build = iterator.next();
            final Optional<StagedDungeonGenerationManager.JobView> job =
                    StagedDungeonGenerationManager.job(build.level(), build.job());
            final StagedDungeonGenerationManager.EnumJobState state =
                    job.map(StagedDungeonGenerationManager.JobView::state)
                            .orElse(StagedDungeonGenerationManager.EnumJobState.CANCELLED);
            if (state == StagedDungeonGenerationManager.EnumJobState.RUNNING) {
                continue;
            }
            iterator.remove();
            StagedDungeonGenerationManager.forget(build.level(), build.layout().boundingBox());
            if (state != StagedDungeonGenerationManager.EnumJobState.COMPLETE
                    || build.player().isRemoved()) {
                build.player()
                        .sendSystemMessage(
                                Component.literal(
                                        "Playtest: building %s ended %s%s."
                                                .formatted(
                                                        build.label(),
                                                        state,
                                                        job.map(
                                                                        view ->
                                                                                view.failure()
                                                                                                == null
                                                                                        ? ""
                                                                                        : ": "
                                                                                                + view
                                                                                                        .failure())
                                                                .orElse(""))));
                continue;
            }
            arrive(build);
        }
    }

    private static void arrive(final @NotNull PendingBuild build) {
        final ServerPlayer player = build.player();
        final ServerLevel level = build.level();
        final StagedDungeonLayout layout = build.layout();
        ProceduralDungeon.LOGGER.info(
                "Playtest: built {} ({} pieces) in {} ms",
                build.label(),
                layout.pieces().size(),
                (System.nanoTime() - build.startNanos()) / NANOS_PER_MILLISECOND);

        final BlockPos spawn = standingSpot(level, layout.pieces().getFirst().boundingBox());
        player.teleport(
                new TeleportTransition(
                        level,
                        Vec3.atBottomCenterOf(spawn),
                        Vec3.ZERO,
                        player.getYRot(),
                        0.0F,
                        TeleportTransition.DO_NOTHING));
        equip(player, build.tier(), RandomSource.create());
        ProceduralDungeon.LOGGER.info(
                "Playtest: {} is in {} at {} (standing on {}, head in {}), wearing {} and holding {}",
                player.getScoreboardName(),
                level.dimension().identifier(),
                player.blockPosition().toShortString(),
                level.getBlockState(spawn.below()),
                level.getBlockState(spawn.above()),
                player.getItemBySlot(EquipmentSlot.CHEST),
                player.getInventory().getItem(0));
        player.sendSystemMessage(
                Component.literal(
                        "Playtest: %s, %d rooms. The boss key vault and boss room are somewhere in here. /playtest [theme] [tier] builds another."
                                .formatted(build.label(), layout.pieces().size())));
    }

    private record PendingBuild(
            @NotNull ServerPlayer player,
            @NotNull ServerLevel level,
            @NotNull UUID job,
            @NotNull String label,
            @NotNull EnumDungeonTier tier,
            @NotNull StagedDungeonLayout layout,
            long startNanos) {}

    /**
     * Deep enough that dungeons, which build downwards from their start room, stay above the bottom
     * of the world.
     */
    private static int startHeight(final @NotNull ServerLevel level) {
        return level.dimension() == Level.OVERWORLD ? OVERWORLD_START_Y : OTHER_DIMENSION_START_Y;
    }

    /**
     * An open two-block space with solid ground inside {@code box}, searched outwards from its
     * centre.
     */
    private static @NotNull BlockPos standingSpot(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        final BlockPos center = box.getCenter();
        for (int radius = 0; radius <= Math.max(box.getXSpan(), box.getZSpan()) / 2; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    for (int y = box.maxY() - 1; y > box.minY(); y--) {
                        final BlockPos pos =
                                new BlockPos(center.getX() + dx, y, center.getZ() + dz);
                        if (box.isInside(pos)
                                && level.getBlockState(pos.below())
                                        .isFaceSturdy(level, pos.below(), Direction.UP)
                                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                                && level.getBlockState(pos.above())
                                        .getCollisionShape(level, pos.above())
                                        .isEmpty()
                                && level.getFluidState(pos).isEmpty()) {
                            return pos;
                        }
                    }
                }
            }
        }
        return center;
    }

    private static void equip(
            final @NotNull ServerPlayer player,
            final @NotNull EnumDungeonTier tier,
            final @NotNull RandomSource random) {
        player.setGameMode(GameType.SURVIVAL);
        final Inventory inventory = player.getInventory();
        inventory.clearContent();
        player.setItemSlot(EquipmentSlot.HEAD, enchanted(player, tier.helmet, tier, random));
        player.setItemSlot(EquipmentSlot.CHEST, enchanted(player, tier.chestplate, tier, random));
        player.setItemSlot(EquipmentSlot.LEGS, enchanted(player, tier.leggings, tier, random));
        player.setItemSlot(EquipmentSlot.FEET, enchanted(player, tier.boots, tier, random));
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));

        inventory.add(enchanted(player, tier.sword, tier, random));
        inventory.add(enchanted(player, Items.BOW, tier, random));
        inventory.add(enchanted(player, tier.pickaxe, tier, random));
        inventory.add(enchanted(player, tier.axe, tier, random));
        inventory.add(new ItemStack(Items.TORCH, Item.DEFAULT_MAX_STACK_SIZE));
        inventory.add(new ItemStack(Items.COOKED_BEEF, PLAYTEST_FOOD_COUNT));
        inventory.add(new ItemStack(Items.GOLDEN_APPLE, 2 * tier.tier));
        inventory.add(new ItemStack(Items.COBBLESTONE, Item.DEFAULT_MAX_STACK_SIZE));
        inventory.add(new ItemStack(Items.ARROW, Item.DEFAULT_MAX_STACK_SIZE));
        inventory.add(new ItemStack(Items.WATER_BUCKET));
        // For trying the grindstone and anvil salvage on rewards.
        inventory.add(new ItemStack(Items.GRINDSTONE));
        inventory.add(new ItemStack(Items.ANVIL));
        inventory.add(new ItemStack(Items.BOOK, PLAYTEST_BOOK_COUNT));

        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(FoodConstants.MAX_FOOD);
        player.getFoodData().setSaturation(FoodConstants.MAX_SATURATION);
        player.setExperienceLevels(PLAYTEST_EXPERIENCE_LEVELS);
    }

    /** {@code item} enchanted at the tier's enchantment level from the enchanting-table pool. */
    private static @NotNull ItemStack enchanted(
            final @NotNull ServerPlayer player,
            final @NotNull Item item,
            final @NotNull EnumDungeonTier tier,
            final @NotNull RandomSource random) {
        final RegistryAccess access = player.level().registryAccess();
        return EnchantmentHelper.enchantItem(
                random,
                new ItemStack(item),
                tier.levels,
                access,
                access.lookupOrThrow(Registries.ENCHANTMENT)
                        .get(EnchantmentTags.IN_ENCHANTING_TABLE));
    }
}

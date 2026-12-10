package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

enum DungeonGameTestUtil {
    ;

    private static final int GRID_COLUMNS = 8;
    private static final int COW_Y_OFFSET = 8;
    private static final double COW_MAX_HEALTH = 1000.0;
    private static final float COW_HIT_DAMAGE = 4.0F;
    private static final float ARROW_SPEED = 2.0F;
    private static final int MAX_VULNERABLE_WAIT_TICKS = 100;

    static @NotNull BlockPos gridOrigin(
            final @NotNull AtomicInteger counter,
            final int baseX,
            final int y,
            final int baseZ,
            final int step) {
        final int index = counter.getAndIncrement();
        return new BlockPos(
                baseX + (index % GRID_COLUMNS) * step, y, baseZ + (index / GRID_COLUMNS) * step);
    }

    static void fill(
            final @NotNull ServerLevel level,
            final @NotNull BoundingBox box,
            final @NotNull Block block) {
        fill(level, box, block.defaultBlockState());
    }

    static void fill(
            final @NotNull ServerLevel level,
            final @NotNull BoundingBox box,
            final @NotNull BlockState state) {
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }

    static void generateChunks(
            final @NotNull ServerLevel level,
            final @NotNull BoundingBox box,
            final int chunkPadding) {
        final int minX = SectionPos.blockToSectionCoord(box.minX()) - chunkPadding;
        final int maxX = SectionPos.blockToSectionCoord(box.maxX()) + chunkPadding;
        final int minZ = SectionPos.blockToSectionCoord(box.minZ()) - chunkPadding;
        final int maxZ = SectionPos.blockToSectionCoord(box.maxZ()) + chunkPadding;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                level.getChunk(x, z);
            }
        }
    }

    static void forceChunks(
            final @NotNull ServerLevel level,
            final @NotNull BoundingBox box,
            final boolean forced) {
        final int minX = SectionPos.blockToSectionCoord(box.minX());
        final int maxX = SectionPos.blockToSectionCoord(box.maxX());
        final int minZ = SectionPos.blockToSectionCoord(box.minZ());
        final int maxZ = SectionPos.blockToSectionCoord(box.maxZ());
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                level.setChunkForced(x, z, forced);
            }
        }
    }

    static float hitOnACow(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner,
            final @NotNull Mob attacker) {
        final Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
        cow.snapTo(
                spawner.getX() + 0.5,
                spawner.getY() + COW_Y_OFFSET,
                spawner.getZ() + 0.5,
                0.0F,
                0.0F);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(COW_MAX_HEALTH);
        cow.setHealth(cow.getMaxHealth());
        level.addFreshEntity(cow);
        final float before = cow.getHealth();
        cow.hurtServer(level, level.damageSources().mobAttack(attacker), COW_HIT_DAMAGE);
        final float dealt = before - cow.getHealth();
        cow.discard();
        return dealt;
    }

    static @NotNull ItemStack anvil(
            final @NotNull Player player,
            final @NotNull ItemStack input,
            final @NotNull ItemStack addition) {
        final AnvilMenu menu = new AnvilMenu(0, player.getInventory(), ContainerLevelAccess.NULL);
        menu.getSlot(AnvilMenu.INPUT_SLOT).set(input);
        menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(addition);
        menu.createResult();
        return menu.getSlot(AnvilMenu.RESULT_SLOT).getItem();
    }

    static @NotNull ItemStack enchanted(
            final HolderLookup.@NotNull RegistryLookup<Enchantment> enchantments,
            final @NotNull Item item,
            final @NotNull ResourceKey<Enchantment> key,
            final int level) {
        final ItemStack stack = new ItemStack(item);
        stack.enchant(enchantments.getOrThrow(key), level);
        return stack;
    }

    static @NotNull List<ResourceKey<LootTable>> chestLoot(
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

    static @NotNull List<StagedDungeonPieceSpec> pieces(
            final @NotNull StagedDungeonLayout layout, final @NotNull Identifier template) {
        return layout.pieces().stream()
                .filter(
                        piece ->
                                piece.element() instanceof VariantSinglePoolElement variant
                                        && variant.templateLocation().equals(template))
                .toList();
    }

    static void shootAt(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos fromPos,
            final @NotNull BlockPos toPos) {
        final Vec3 from = Vec3.atCenterOf(fromPos);
        final Vec3 to = Vec3.atCenterOf(toPos);
        final Arrow arrow =
                new Arrow(level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
        final Vec3 direction = to.subtract(from);
        arrow.shoot(direction.x, direction.y, direction.z, ARROW_SPEED, 0.0F);
        level.addFreshEntity(arrow);
    }

    static void withPlayer(
            final @NotNull GameTestHelper helper, final @NotNull Consumer<ServerPlayer> body) {
        helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
        final ServerPlayer player = GameTestPlayers.mockSurvivalPlayerInLevel(helper);
        player.getAbilities().invulnerable = false;
        whenVulnerable(helper, player, 0, () -> body.accept(player));
    }

    private static void whenVulnerable(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerPlayer player,
            final int waited,
            final @NotNull Runnable action) {
        if (player.connection.hasClientLoaded()) {
            action.run();
            return;
        }
        helper.assertTrue(
                waited < MAX_VULNERABLE_WAIT_TICKS, "The mock player never became vulnerable");
        helper.runAfterDelay(1, () -> whenVulnerable(helper, player, waited + 1, action));
    }
}

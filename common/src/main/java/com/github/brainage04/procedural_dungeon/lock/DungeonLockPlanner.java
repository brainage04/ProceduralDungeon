package com.github.brainage04.procedural_dungeon.lock;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonProgressionRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public enum DungeonLockPlanner {
    ;

    private static final @NotNull Identifier HALLWAY_LOOT = ProceduralDungeon.of("hallway_loot");
    private static final @NotNull Identifier HALLWAY_END = ProceduralDungeon.of("hallway_end");
    private static final @NotNull Identifier BOSS_KEY_VAULT =
            ProceduralDungeon.of("boss_key_vault");
    private static final @NotNull Block[] CONTAINER_BLOCKS = {
        Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.BARREL
    };
    private static final int MAX_RUSTED_LOCKS = 3;
    private static final int CHESTS_PER_RUSTED_LOCK = 4;

    public static @NotNull DungeonLockPlan create(
            final @NotNull StagedDungeonLayout layout,
            final @NotNull StructureTemplateManager templateManager,
            final @NotNull RandomSource random) {
        final List<ChestTarget> chests = findChestTargets(layout, templateManager);
        final Set<Long> usedPositions = new HashSet<>();
        final List<DungeonLockPlan.KeySource> keySources = new ArrayList<>();
        final List<DungeonLockPlan.Door> doors = new ArrayList<>();

        for (final ChestTarget chest : chests) {
            if (BOSS_KEY_VAULT.equals(chest.lootTable())) {
                usedPositions.add(chest.pos().asLong());
                keySources.add(
                        new DungeonLockPlan.KeySource(
                                chest.pos().asLong(),
                                ProceduralDungeon.of(
                                        "%s/tier_%d"
                                                .formatted(
                                                        BOSS_KEY_VAULT.getPath(), chest.tier()))));
            }
        }

        final List<ChestTarget> lootChests =
                chests.stream()
                        .filter(
                                chest ->
                                        HALLWAY_LOOT.equals(chest.lootTable())
                                                || HALLWAY_END.equals(chest.lootTable()))
                        .toList();
        final List<GuardedDoor> guardedDoors = findGuardedDoors(layout, templateManager);
        for (final GuardedDoor door : guardedDoors) {
            if (door.key() == EnumDungeonKeyType.BOSS) {
                doors.add(
                        new DungeonLockPlan.Door(
                                door.pos().asLong(), Optional.of(EnumDungeonKeyType.BOSS)));
                continue;
            }

            // A miniboss room is only locked when some ordinary loot chest can hold its key;
            // otherwise it opens freely.
            final Optional<ChestTarget> keyChest =
                    shuffled(lootChests, random).stream()
                            .filter(chest -> !usedPositions.contains(chest.pos().asLong()))
                            .findFirst();
            if (keyChest.isEmpty()) {
                doors.add(new DungeonLockPlan.Door(door.pos().asLong(), Optional.empty()));
                continue;
            }

            final ChestTarget chest = keyChest.get();
            usedPositions.add(chest.pos().asLong());
            keySources.add(
                    new DungeonLockPlan.KeySource(
                            chest.pos().asLong(),
                            keySourceLootTable(chest, EnumDungeonKeyType.MINIBOSS)));
            doors.add(
                    new DungeonLockPlan.Door(
                            door.pos().asLong(), Optional.of(EnumDungeonKeyType.MINIBOSS)));
        }

        final List<Long> lockedChests =
                planRustedLocks(lootChests, usedPositions, keySources, random);
        final List<DungeonLockPlan.GuardedRoom> rooms =
                guardedDoors.stream()
                        .map(
                                door ->
                                        new DungeonLockPlan.GuardedRoom(
                                                door.room(),
                                                door.pos().asLong(),
                                                door.rewardChests()))
                        .toList();
        return new DungeonLockPlan(lockedChests, keySources, doors, rooms);
    }

    private static @NotNull List<Long> planRustedLocks(
            final @NotNull List<ChestTarget> lootChests,
            final @NotNull Set<Long> usedPositions,
            final @NotNull List<DungeonLockPlan.KeySource> keySources,
            final @NotNull RandomSource random) {
        final List<ChestTarget> chests =
                lootChests.stream()
                        .filter(chest -> !usedPositions.contains(chest.pos().asLong()))
                        .toList();
        if (chests.size() < 2) {
            return List.of();
        }

        final int lockCount =
                Math.max(1, Math.min(MAX_RUSTED_LOCKS, chests.size() / CHESTS_PER_RUSTED_LOCK));
        List<ChestTarget> lockCandidates =
                shuffled(
                        chests.stream()
                                .filter(chest -> HALLWAY_END.equals(chest.lootTable()))
                                .toList(),
                        random);
        if (lockCandidates.size() < lockCount) {
            lockCandidates = shuffled(chests, random);
        }

        final Set<Long> rustedPositions = new HashSet<>();
        final List<Long> lockedChests = new ArrayList<>(lockCount);
        for (final ChestTarget chest : lockCandidates) {
            if (lockedChests.size() >= lockCount) {
                break;
            }
            if (rustedPositions.add(chest.pos().asLong())) {
                lockedChests.add(chest.pos().asLong());
            }
        }

        List<ChestTarget> keyCandidates =
                shuffled(
                        chests.stream()
                                .filter(chest -> !rustedPositions.contains(chest.pos().asLong()))
                                .filter(chest -> HALLWAY_LOOT.equals(chest.lootTable()))
                                .toList(),
                        random);
        if (keyCandidates.size() < lockedChests.size()) {
            keyCandidates =
                    shuffled(
                            chests.stream()
                                    .filter(
                                            chest ->
                                                    !rustedPositions.contains(chest.pos().asLong()))
                                    .toList(),
                            random);
        }

        final List<DungeonLockPlan.KeySource> rustedKeySources =
                new ArrayList<>(lockedChests.size());
        for (final ChestTarget chest : keyCandidates) {
            if (rustedKeySources.size() >= lockedChests.size()) {
                break;
            }
            if (rustedPositions.add(chest.pos().asLong())) {
                rustedKeySources.add(
                        new DungeonLockPlan.KeySource(
                                chest.pos().asLong(),
                                keySourceLootTable(chest, EnumDungeonKeyType.RUSTED)));
            }
        }

        if (rustedKeySources.size() != lockedChests.size()) {
            return List.of();
        }
        usedPositions.addAll(rustedPositions);
        keySources.addAll(rustedKeySources);
        return lockedChests;
    }

    private static @NotNull List<ChestTarget> findChestTargets(
            final @NotNull StagedDungeonLayout layout,
            final @NotNull StructureTemplateManager templateManager) {
        final ArrayList<ChestTarget> targets = new ArrayList<>();
        for (final StagedDungeonPieceSpec piece : layout.pieces()) {
            if (!(piece.element() instanceof VariantSinglePoolElement variantElement)) {
                continue;
            }

            final StructureTemplate template =
                    templateManager.getOrCreate(variantElement.templateLocation());
            final StructurePlaceSettings settings = placeSettings(piece);
            for (final Block block : CONTAINER_BLOCKS) {
                for (final StructureTemplate.StructureBlockInfo info :
                        template.filterBlocks(piece.position(), settings, block)) {
                    final Identifier lootTable = lootTable(info);
                    if (lootTable == null
                            || (!HALLWAY_LOOT.equals(lootTable)
                                    && !HALLWAY_END.equals(lootTable)
                                    && !BOSS_KEY_VAULT.equals(lootTable))) {
                        continue;
                    }
                    targets.add(
                            new ChestTarget(
                                    info.pos(),
                                    lootTable,
                                    themeName(variantElement.variant()),
                                    variantElement.spawnerTier()));
                }
            }
        }
        return targets;
    }

    private static @NotNull List<GuardedDoor> findGuardedDoors(
            final @NotNull StagedDungeonLayout layout,
            final @NotNull StructureTemplateManager templateManager) {
        final ArrayList<GuardedDoor> doors = new ArrayList<>();
        for (final StagedDungeonPieceSpec piece : layout.pieces()) {
            if (!(piece.element() instanceof VariantSinglePoolElement variantElement)) {
                continue;
            }

            final Optional<EnumDungeonKeyType> key =
                    DungeonProgressionRooms.guardedRoomKey(variantElement.templateLocation());
            if (key.isEmpty()) {
                continue;
            }

            final StructureTemplate template =
                    templateManager.getOrCreate(variantElement.templateLocation());
            final StructurePlaceSettings settings = placeSettings(piece);
            final List<Long> rewardChests = new ArrayList<>();
            for (final Block block : CONTAINER_BLOCKS) {
                for (final StructureTemplate.StructureBlockInfo info :
                        template.filterBlocks(piece.position(), settings, block)) {
                    rewardChests.add(info.pos().asLong());
                }
            }
            for (final StructureTemplate.StructureBlockInfo info :
                    template.filterBlocks(piece.position(), settings, Blocks.IRON_DOOR)) {
                if (info.state().getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                    doors.add(
                            new GuardedDoor(
                                    info.pos(), key.get(), piece.boundingBox(), rewardChests));
                }
            }
        }
        return doors;
    }

    private static @NotNull StructurePlaceSettings placeSettings(
            final @NotNull StagedDungeonPieceSpec piece) {
        return new StructurePlaceSettings()
                .setRotation(piece.rotation())
                .setRotationPivot(BlockPos.ZERO)
                .setBoundingBox(piece.boundingBox());
    }

    private static @Nullable Identifier lootTable(
            final StructureTemplate.@NotNull StructureBlockInfo info) {
        if (info.nbt() == null) {
            return null;
        }
        return info.nbt().getString("LootTable").map(Identifier::parse).orElse(null);
    }

    private static @NotNull String themeName(final @NotNull Identifier variant) {
        return EnumDungeonTheme.variantTheme(variant);
    }

    private static @NotNull Identifier keySourceLootTable(
            final @NotNull ChestTarget chest, final @NotNull EnumDungeonKeyType key) {
        final String keySource =
                switch (key) {
                    case RUSTED -> "key_source";
                    case MINIBOSS -> "miniboss_key_source";
                    case BOSS ->
                            throw new IllegalArgumentException(
                                    "Boss keys only come from the boss key vault");
                };
        return ProceduralDungeon.of(
                "%s/%s/%s/tier_%d"
                        .formatted(
                                chest.lootTable().getPath(),
                                keySource,
                                chest.theme(),
                                chest.tier()));
    }

    private static <T> @NotNull List<T> shuffled(
            final @NotNull List<T> input, final @NotNull RandomSource random) {
        final ArrayList<T> output = new ArrayList<>(input);
        Util.shuffle(output, random);
        return output;
    }

    private record ChestTarget(
            @NotNull BlockPos pos,
            @NotNull Identifier lootTable,
            @NotNull String theme,
            int tier) {}

    private record GuardedDoor(
            @NotNull BlockPos pos,
            @NotNull EnumDungeonKeyType key,
            @NotNull BoundingBox room,
            @NotNull List<Long> rewardChests) {}
}

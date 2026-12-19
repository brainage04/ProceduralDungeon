package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import org.jetbrains.annotations.NotNull;

public enum EnumDungeonPieceKind {
    START(false, EnumBranchRole.START),
    CORRIDOR(false, EnumBranchRole.PRIMARY),
    HALLWAY_END(false, EnumBranchRole.SECONDARY),
    TRAP(false, EnumBranchRole.SECONDARY),
    STAIRS(false, EnumBranchRole.SECONDARY),
    SPAWNER_CORRIDOR(false, EnumBranchRole.SECONDARY),
    LOOT_ROOM(true, EnumBranchRole.SECONDARY),
    WORKSHOP(true, EnumBranchRole.SECONDARY),
    MINIBOSS_ROOM(true, EnumBranchRole.SECONDARY),
    PUZZLE_ROOM(true, EnumBranchRole.SECONDARY),
    SWARM_ROOM(true, EnumBranchRole.SECONDARY),
    BOSS_ROOM(true, EnumBranchRole.SECONDARY),
    BOSS_KEY_VAULT(true, EnumBranchRole.SECONDARY),
    ENTRANCE(false, EnumBranchRole.SECONDARY),
    OTHER(false, EnumBranchRole.SECONDARY);

    private static final @NotNull String PREFIX = "dungeon/";

    private static final @NotNull Set<String> WORKSHOPS =
            Set.of("armorsmith", "toolsmith", "weaponsmith", "enchanter");

    private static final @NotNull Set<String> SIZES = Set.of("small", "medium", "large");

    private final boolean room;
    private final @NotNull EnumBranchRole branchRole;

    EnumDungeonPieceKind(final boolean room, final @NotNull EnumBranchRole branchRole) {
        this.room = room;
        this.branchRole = branchRole;
    }

    public boolean isRoom() {
        return this.room;
    }

    public int branchLimit(final int tier) {
        return this.branchRole.limit(tier);
    }

    public boolean placedWhole() {
        return this == START
                || this == CORRIDOR
                || this == TRAP
                || this == STAIRS
                || this == ENTRANCE;
    }

    public static @NotNull EnumDungeonPieceKind of(final @NotNull StructurePoolElement element) {
        return element instanceof VariantSinglePoolElement variant
                ? of(variant.templateLocation())
                : OTHER;
    }

    public static @NotNull EnumDungeonPieceKind of(final @NotNull Identifier template) {
        String path = template.getPath();
        if (!template.getNamespace().equals(ProceduralDungeon.MOD_ID) || !path.startsWith(PREFIX)) {
            return OTHER;
        }
        path = path.substring(PREFIX.length());
        if (path.equals("start") || path.equals("start_shaft")) {
            return START;
        }
        if (path.equals("critical/boss_key_vault")) {
            return BOSS_KEY_VAULT;
        }
        if (path.equals("critical/boss_room")) {
            return BOSS_ROOM;
        }
        if (sized(path, "hallway/end/")) {
            return HALLWAY_END;
        }
        if (sized(path, "hallway/loot/")) {
            return LOOT_ROOM;
        }
        if (path.startsWith("hallway/trap/")) {
            return TRAP;
        }
        if (path.startsWith("hallway/room/staircase_")) {
            return STAIRS;
        }
        if (path.equals("hallway/room/spawner_corridor")) {
            return SPAWNER_CORRIDOR;
        }
        if (path.startsWith("entrance/")) {
            return ENTRANCE;
        }
        if (path.equals("hallway/room/miniboss")) {
            return MINIBOSS_ROOM;
        }
        if (path.startsWith("hallway/room/" + DungeonSwarmRooms.PHANTOM_ROOST + "/")) {
            return SWARM_ROOM;
        }
        if (path.startsWith("hallway/room/puzzle/")) {
            return PUZZLE_ROOM;
        }
        if (path.startsWith("hallway/room/")
                && workshop(path.substring("hallway/room/".length()))) {
            return WORKSHOP;
        }
        if (sized(path, "hallway/")) {
            return CORRIDOR;
        }
        return OTHER;
    }

    private static boolean sized(final @NotNull String path, final @NotNull String family) {
        return path.startsWith(family) && SIZES.contains(path.substring(family.length()));
    }

    private static boolean workshop(final @NotNull String name) {
        final int slash = name.indexOf('/');
        return WORKSHOPS.contains(slash < 0 ? name : name.substring(0, slash));
    }

    public enum EnumBranchRole {
        START(1, 2, 3, 4, 4),
        PRIMARY(1, 2, 2, 3, 4),
        SECONDARY(1, 1, 2, 2, 3);

        private final int @NotNull [] limits;

        EnumBranchRole(final int @NotNull ... limits) {
            this.limits = limits;
        }

        public int limit(final int tier) {
            return this.limits[tier - 1];
        }
    }
}

package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import org.jetbrains.annotations.NotNull;

/**
 * What a placed piece is, read from its template under {@code procedural_dungeon:dungeon/}. A
 * {@link #isRoom() room} is a piece a player would call a room: a loot room, a smith or the
 * enchanter, a miniboss room, a puzzle room, a swarm room, the boss room or the boss key vault. The
 * start, corridors, hallway ends, traps, stairs and the spawner corridor are not rooms.
 *
 * <p>Every template is named here by its family, so a new template outside these families is {@link
 * #OTHER}, never silently a room or silently not one; a GameTest walks every pool and fails on an
 * unclassified template other than an entrance.
 *
 * <p>Each kind also has the branch role its pool elements are generated with, which sets how many
 * of a piece's jigsaws may grow a branch at each tier ({@link #branchLimit}).
 */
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
    OTHER(false, EnumBranchRole.SECONDARY);

    private static final @NotNull String PREFIX = "dungeon/";

    /** The smiths' and the enchanter's templates under {@code hallway/room/}. */
    private static final @NotNull Set<String> WORKSHOPS =
            Set.of("armorsmith", "toolsmith", "weaponsmith", "enchanter");

    /** The sizes the plain corridors, hallway ends and loot rooms come in. */
    private static final @NotNull Set<String> SIZES = Set.of("small", "medium", "large");

    private final boolean room;
    private final @NotNull EnumBranchRole branchRole;

    EnumDungeonPieceKind(final boolean room, final @NotNull EnumBranchRole branchRole) {
        this.room = room;
        this.branchRole = branchRole;
    }

    /** Whether a player would call this piece a room; a room target counts these. */
    public boolean isRoom() {
        return this.room;
    }

    /**
     * How many of this kind's expandable jigsaws may grow a branch at {@code tier} (1-5), as the
     * generated pools bake it in: the start room and plain corridors branch more than the rest.
     */
    public int branchLimit(final int tier) {
        return this.branchRole.limit(tier);
    }

    /**
     * Whether nothing in this kind's template rots: the start room, corridors, traps and staircases
     * hold the floor's way through and the start room's lava, and a rotted cell keeps whatever
     * block the world had there, which is rock in the corner of a doorway or, underground, water or
     * lava inside a corridor.
     */
    public boolean placedWhole() {
        return this == START || this == CORRIDOR || this == TRAP || this == STAIRS;
    }

    /** The kind of a pool element; {@link #OTHER} for one without a dungeon template. */
    public static @NotNull EnumDungeonPieceKind of(final @NotNull StructurePoolElement element) {
        return element instanceof VariantSinglePoolElement variant
                ? of(variant.templateLocation())
                : OTHER;
    }

    /**
     * The kind of a template, such as {@code procedural_dungeon:dungeon/hallway/loot/small}; {@link
     * #OTHER} for a template of another namespace or one outside the known families (the entrances
     * are such templates).
     */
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

    /** Whether {@code path} is {@code family} followed by one of the {@link #SIZES}. */
    private static boolean sized(final @NotNull String path, final @NotNull String family) {
        return path.startsWith(family) && SIZES.contains(path.substring(family.length()));
    }

    /** Whether {@code name} is a workshop template, plain or one of its tier variants. */
    private static boolean workshop(final @NotNull String name) {
        final int slash = name.indexOf('/');
        return WORKSHOPS.contains(slash < 0 ? name : name.substring(0, slash));
    }

    /** The branch limits the datagen gives pool elements, by role and tier. */
    public enum EnumBranchRole {
        START(1, 2, 3, 4, 4),
        PRIMARY(1, 2, 2, 3, 4),
        SECONDARY(1, 1, 2, 2, 3);

        private final int @NotNull [] limits;

        EnumBranchRole(final int @NotNull ... limits) {
            this.limits = limits;
        }

        /** The limit at {@code tier}, 1 to 5. */
        public int limit(final int tier) {
            return this.limits[tier - 1];
        }
    }
}

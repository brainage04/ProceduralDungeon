package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import net.minecraft.resources.Identifier;

/**
 * The phantom roost: a tall open room whose spawners release phantoms in groups. It joins the room
 * pool of a theme that gives it a weight in {@code room_weights}, from {@link
 * #PHANTOM_ROOST_MIN_TIER} on; its spawners are baked into one template per tier, so the tier sets
 * their spawn counts and caps.
 */
public final class DungeonSwarmRooms {
    public static final String PHANTOM_ROOST = "phantom_roost";
    public static final int PHANTOM_ROOST_MIN_TIER = 4;

    private DungeonSwarmRooms() {}

    /**
     * The roost template of {@code tier}, e.g. {@code dungeon/hallway/room/phantom_roost/tier_4}.
     */
    public static Identifier phantomRoost(final int tier) {
        return ProceduralDungeon.of(
                "dungeon/hallway/room/%s/tier_%d".formatted(PHANTOM_ROOST, tier));
    }
}

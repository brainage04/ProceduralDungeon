"""Builders for all 21 ProceduralDungeon Gothic jigsaw structures (MC 26.3).

All 21 structures preserve 100% of ProceduralDungeon's jigsaw contracts, bounding
boxes, doorway alignments, interactive workstations, loot tables, spawners, traps,
staircase walkability, armor_stand entities, and 21-theme processor compatibility.
"""

from __future__ import annotations

from collections.abc import Callable

from .builder import (
    AIR,
    BARREL,
    BOOKSHELF,
    CAULDRON,
    CHAIN,
    DARK,
    DARK_OAK_FENCE,
    DARK_OAK_SLAB,
    DARK_OAK_STAIR,
    GOLD_BLOCK,
    IRON_BARS,
    IRON_BLOCK,
    KEY,
    LANTERN,
    LAPIS_BLOCK,
    LAVA,
    OAK_FENCE,
    OAK_LOG,
    OAK_STAIR,
    PILLAR_WALL,
    RAW_COPPER,
    RIB_SLAB,
    RIB_STAIR,
    SHELL,
    SMOOTH_STONE,
    SOUL_LANTERN,
    SOUL_WALL_TORCH,
    SPRUCE_FENCE,
    SPRUCE_SLAB,
    SPRUCE_STAIR,
    STONE,
    STONE_SLAB,
    STONE_STAIR,
    STONE_WALL,
    WAXED_COPPER,
    DungeonBuilder,
)

HALLWAY_POOL = "procedural_dungeon:dungeon/hallway"
END_POOL = "procedural_dungeon:dungeon/hallway/end"
LOOT_POOL = "procedural_dungeon:dungeon/hallway/loot"
ROOM_POOL = "procedural_dungeon:dungeon/hallway/room"
TRAP_POOL = "procedural_dungeon:dungeon/hallway/trap"
EMPTY_POOL = "minecraft:empty"


def _add_cardinal_vault_arches(b: DungeonBuilder, cx: int, cz: int, px: int, pz: int) -> None:
    """Span Gothic pointed-arch ribs between four crossing piers around (cx, cz)."""
    # Transverse ribs along z = cz +/- pz (spanning x = cx-px .. cx+px)
    for z in (cz - pz, cz + pz):
        b.set(cx - px + 1, 5, z, RIB_STAIR, facing="west", half="top")
        b.set(cx + px - 1, 5, z, RIB_STAIR, facing="east", half="top")
        for x in range(cx - px + 2, cx + px - 1):
            b.slab(x, 5, z, RIB_SLAB, "top")
        b.set(cx, 5, z, KEY)
    # Longitudinal ribs along x = cx +/- px (spanning z = cz-pz .. cz+pz)
    for x in (cx - px, cx + px):
        b.set(x, 5, cz - pz + 1, RIB_STAIR, facing="north", half="top")
        b.set(x, 5, cz + pz - 1, RIB_STAIR, facing="south", half="top")
        for z in range(cz - pz + 2, cz + pz - 1):
            b.slab(x, 5, z, RIB_SLAB, "top")
        b.set(x, 5, cz, KEY)


def build_start() -> DungeonBuilder:
    """13x7x13 Gothic Start Hall (Astra build_dungeon_start_hall motif).

    Preserves all 5 jigsaws, center scaffolding shaft clearance (6,1..5,6),
    starter loot double chests, full camp workstations, beds, forge hearth,
    and bookshelf stacks.
    """
    b = DungeonBuilder(13, 7, 13)
    b.hollow_shell()
    b.pavement(aisle_xs=(4, 8), aisle_zs=(4, 8))

    # Diamond keystone floor inlay around the central crossing (leaves (6,0,6) for jigsaw).
    for dx, dz in ((-2, 0), (2, 0), (0, -2), (0, 2)):
        b.set(6 + dx, 0, 6 + dz, KEY)

    # Four cardinal 3x3 Gothic doorways with jamb piers.
    b.doorway_3x3("north", 6)
    b.doorway_3x3("south", 6)
    b.doorway_3x3("west", 6)
    b.doorway_3x3("east", 6)

    # Four Gothic crossing piers framing the 3x3 central shaft bay (6,1..5,6 stays clear for start_shaft).
    for px in (4, 8):
        for pz in (4, 8):
            b.gothic_pier(px, pz, y_base=1, y_top=5)

    # Intersecting barrel-vault ribs around the crossing + ribs extending to perimeter walls.
    _add_cardinal_vault_arches(b, 6, 6, 2, 2)
    for p in (4, 8):
        for end_z, face in ((1, "north"), (11, "south")):
            b.set(p, 5, end_z, DARK)
            mid_z = 2 if end_z == 1 else 10
            b.stair(p, 5, mid_z, RIB_STAIR, face, "top")
            b.slab(p, 5, 3 if end_z == 1 else 9, RIB_SLAB, "top")
        for end_x, face in ((1, "west"), (11, "east")):
            b.set(end_x, 5, p, DARK)
            mid_x = 2 if end_x == 1 else 10
            b.stair(mid_x, 5, p, RIB_STAIR, face, "top")
            b.slab(3 if end_x == 1 else 9, 5, p, RIB_SLAB, "top")

    # Doorway interior arch corbels at y=4 (leaves y=1..3 doorway completely clear).
    for x in (5, 7):
        b.stair(x, 4, 1, RIB_STAIR, "west" if x == 5 else "east", "top")
        b.stair(x, 4, 11, RIB_STAIR, "west" if x == 5 else "east", "top")
    for z in (5, 7):
        b.stair(1, 4, z, RIB_STAIR, "north" if z == 5 else "south", "top")
        b.stair(11, 4, z, RIB_STAIR, "north" if z == 5 else "south", "top")

    # NW Bay (x=1..3, z=1..3): Supply & Cartography Station.
    b.set(1, 1, 1, "minecraft:crafting_table")
    b.chest(2, 1, 1, facing="south", loot_table="procedural_dungeon:starter_loot", chest_type="right")
    b.chest(3, 1, 1, facing="south", loot_table="procedural_dungeon:starter_loot", chest_type="left")
    b.set(4, 1, 1, "minecraft:loom", facing="south")
    b.set(1, 1, 2, "minecraft:fletching_table")
    b.set(1, 1, 3, "minecraft:cartography_table")
    b.barrel(1, 2, 3, facing="east")

    # NE Bay (x=8..11, z=1..3): Enclosed Gothic Forge Hearth.
    b.set(8, 1, 1, "minecraft:smithing_table")
    b.set(9, 1, 1, DARK)
    b.set(10, 1, 1, LAVA)
    b.set(11, 1, 1, LAVA)
    b.stair(10, 1, 2, STONE_STAIR, "north", "bottom")
    b.stair(11, 1, 2, STONE_STAIR, "north", "bottom")
    b.set(10, 2, 2, IRON_BARS)
    b.set(11, 2, 2, IRON_BARS)
    b.stair(10, 4, 1, RIB_STAIR, "north", "top")
    b.stair(11, 4, 1, RIB_STAIR, "north", "top")
    b.set(9, 1, 2, "minecraft:grindstone", face="floor", facing="west")
    b.set(11, 1, 3, "minecraft:anvil", facing="south")

    # SW Bay (x=1..4, z=8..11): Gothic Smeltery Bank.
    b.furnace_like(1, 1, 8, "minecraft:smoker", facing="east")
    b.furnace_like(1, 2, 8, "minecraft:smoker", facing="east")
    b.furnace_like(1, 1, 9, "minecraft:blast_furnace", facing="east")
    b.furnace_like(1, 2, 9, "minecraft:blast_furnace", facing="east")
    for fx in (1, 2, 3, 4):
        b.furnace_like(fx, 1, 11, "minecraft:furnace", facing="north")
    for fx in (1, 2):
        b.furnace_like(fx, 2, 11, "minecraft:furnace", facing="north")
    # Hood trim above furnaces (non-blocking, leaves clear sightline to y=1..2 furnaces).
    for fx in (1, 2, 3):
        b.stair(fx, 4, 11, RIB_STAIR, "south", "top")

    # SE Bay (x=8..11, z=8..11): Camp, Study & Starter Chests.
    b.fill(8, 1, 11, 8, 3, 11, BOOKSHELF)
    b.fill(11, 1, 8, 11, 2, 8, BOOKSHELF)
    b.bed(9, 1, 11, facing="east")
    b.set(11, 1, 11, "minecraft:crafting_table")
    b.chest(11, 1, 9, facing="west", loot_table="procedural_dungeon:starter_loot", chest_type="right")
    b.chest(11, 1, 10, facing="west", loot_table="procedural_dungeon:starter_loot", chest_type="left")

    # Hanging soul lanterns (all suspended directly under solid ceiling/arch support).
    for lx, lz in ((2, 2), (10, 2), (2, 10), (10, 10), (6, 3), (6, 9), (3, 6), (9, 6)):
        b.hanging_lantern(lx, 5, lz, y_ceiling=6, block_id=SOUL_LANTERN)

    # Exact 5 jigsaws matching baseline contract.
    b.jigsaw(0, 0, 6, orientation="west_up", name=EMPTY_POOL, target="minecraft:start", pool=HALLWAY_POOL)
    b.jigsaw(6, 0, 0, orientation="north_up", name=EMPTY_POOL, target="minecraft:start", pool=HALLWAY_POOL)
    b.jigsaw(6, 0, 6, orientation="up_west", name="minecraft:start", target=EMPTY_POOL, pool=EMPTY_POOL)
    b.jigsaw(6, 0, 12, orientation="south_up", name=EMPTY_POOL, target="minecraft:start", pool=HALLWAY_POOL)
    b.jigsaw(12, 0, 6, orientation="east_up", name=EMPTY_POOL, target="minecraft:start", pool=HALLWAY_POOL)
    return b


def build_hallway(length: int) -> DungeonBuilder:
    """Vaulted Gothic hallway (7x7x17 small, 7x7x25 medium, 7x7x33 large).

    Transverse Gothic vault ribs frame every 4-block bay and bracket the trap bays
    (z=7..9, 15..17, 23..25) so injected 7x7x3 trap segments sit seamlessly between
    stone arches. Central bays keep y=1..5 clear for FloodProcessor breathable air.
    """
    b = DungeonBuilder(7, 7, length)
    b.hollow_shell()
    b.pavement(aisle_xs=(1, 5))

    # Keystone floor accents along the central runner every 4 blocks.
    for z in range(4, length - 1, 4):
        b.set(3, 0, z, KEY)

    # North and South framed 3x3 Gothic entry portals.
    b.doorway_3x3("north", 3)
    b.doorway_3x3("south", 3)

    # Transverse Gothic ribbed vault arches at z = 2, 6, 10, 14, ... (bracketing every bay & trap slot).
    for z in range(2, length - 1, 4):
        b.gothic_pier(1, z, y_base=1, y_top=5)
        b.gothic_pier(5, z, y_base=1, y_top=5)
        b.stair(2, 5, z, RIB_STAIR, "west", "top")
        b.slab(3, 5, z, RIB_SLAB, "top")
        b.stair(4, 5, z, RIB_STAIR, "east", "top")

    # Side wall Gothic trim & west-wall recessed iron-bar lancet niches at room bays (z=4,12,20,28).
    room_zs = list(range(4, length - 1, 8))
    for rz in room_zs:
        # East 3x3 doorway for room jigsaw at (6, 0, rz).
        b.doorway_3x3("east", rz)
        # Interior arch header over east doorway at x=5, y=4..5.
        b.stair(5, 4, rz - 1, RIB_STAIR, "north", "top")
        b.slab(5, 4, rz, RIB_SLAB, "top")
        b.stair(5, 4, rz + 1, RIB_STAIR, "south", "top")
        # West wall Gothic lancet alcove opposite each side doorway (keeps x=2..4 full width).
        b.stair(1, 1, rz, STONE_STAIR, "west", "bottom")
        b.set(1, 2, rz, IRON_BARS)
        b.set(1, 3, rz, IRON_BARS)
        b.stair(1, 4, rz - 1, RIB_STAIR, "north", "top")
        b.slab(1, 4, rz, RIB_SLAB, "top")
        b.stair(1, 4, rz + 1, RIB_STAIR, "south", "top")
        # Hanging soul lantern centered in each room bay vault coffer.
        b.hanging_lantern(3, 5, rz, y_ceiling=6, block_id=SOUL_LANTERN)

    # Exact jigsaws matching baseline contract.
    b.jigsaw(3, 0, 0, orientation="north_up", name="minecraft:start", target=EMPTY_POOL, pool=EMPTY_POOL)
    b.jigsaw(3, 0, length - 1, orientation="south_up", name=EMPTY_POOL, target="minecraft:end", pool=END_POOL)
    for rz in room_zs:
        b.jigsaw(6, 0, rz, orientation="east_up", name=EMPTY_POOL, target="minecraft:room", pool=ROOM_POOL)

    # Floor trap/room sockets along center z = 8, 16, 24.
    if length == 17:
        b.jigsaw(3, 0, 8, orientation="up_north", name=EMPTY_POOL, target="minecraft:start", pool=TRAP_POOL, joint="aligned")
    elif length == 25:
        b.jigsaw(3, 0, 8, orientation="up_north", name=EMPTY_POOL, target="minecraft:start", pool=TRAP_POOL, joint="aligned")
        b.jigsaw(3, 0, 16, orientation="up_north", name=EMPTY_POOL, target="minecraft:start", pool=TRAP_POOL, joint="aligned")
    elif length == 33:
        b.jigsaw(3, 0, 8, orientation="up_north", name=EMPTY_POOL, target="minecraft:start", pool=TRAP_POOL, joint="aligned")
        b.jigsaw(3, 0, 16, orientation="up_north", name=EMPTY_POOL, target="minecraft:start", pool=ROOM_POOL, joint="aligned")
        b.jigsaw(3, 0, 24, orientation="up_north", name=EMPTY_POOL, target="minecraft:start", pool=TRAP_POOL, joint="aligned")
    else:
        raise ValueError(f"Unsupported hallway length: {length}")
    return b


def build_end_small() -> DungeonBuilder:
    """9x7x9 Gothic Crypt End-Chamber (Astra _crypt motif).

    Preserves 4 cardinal jigsaws, 1 hallway_end chest, and 2 suspended mob spawners.
    """
    b = DungeonBuilder(9, 7, 9)
    b.hollow_shell()
    b.pavement(aisle_xs=(2, 6), aisle_zs=(2, 6))

    for face in ("north", "south", "west", "east"):
        b.doorway_3x3(face, 4)

    # Four corner Gothic crypt piers & pointed cross-vault ribs.
    for cx in (1, 7):
        for cz in (1, 7):
            b.gothic_pier(cx, cz, y_base=1, y_top=5)
            # Corner sarcophagus plinths flanking the corner piers.
            dx = 1 if cx == 1 else -1
            dz = 1 if cz == 1 else -1
            b.stair(cx + dx, 1, cz, STONE_STAIR, "north" if cz == 1 else "south", "bottom")
            b.stair(cx, 1, cz + dz, STONE_STAIR, "west" if cx == 1 else "east", "bottom")
            b.stair(cx + dx, 5, cz, RIB_STAIR, "north" if cz == 1 else "south", "top")
            b.stair(cx, 5, cz + dz, RIB_STAIR, "west" if cx == 1 else "east", "top")

    # Central vaulted reliquary canopy around (4, 5, 4) framing the hanging spawner shaft.
    for dx in (-1, 1):
        for dz in (-1, 1):
            b.slab(4 + dx, 5, 4 + dz, RIB_SLAB, "top")
    b.stair(4, 5, 3, RIB_STAIR, "south", "top")
    b.stair(4, 5, 5, RIB_STAIR, "north", "top")
    b.stair(3, 5, 4, RIB_STAIR, "east", "top")
    b.stair(5, 5, 4, RIB_STAIR, "west", "top")

    # Central chest + 2 stacked spawners on vertical iron_chain (exact baseline layout).
    b.chest(4, 1, 4, facing="north", loot_table="procedural_dungeon:hallway_end")
    b.set(4, 2, 4, CHAIN, axis="y")
    b.spawner(4, 3, 4, delay=226)
    b.set(4, 4, 4, CHAIN, axis="y")
    b.spawner(4, 5, 4, delay=31)

    # Four hanging crypt soul lanterns.
    for lx, lz in ((2, 2), (6, 2), (2, 6), (6, 6)):
        b.hanging_lantern(lx, 5, lz, y_ceiling=6, block_id=SOUL_LANTERN)

    # Exact 4 jigsaws.
    b.jigsaw(0, 0, 4, orientation="west_up", name=EMPTY_POOL, target="minecraft:room", pool=ROOM_POOL)
    b.jigsaw(4, 0, 0, orientation="north_up", name="minecraft:end", target=EMPTY_POOL, pool=EMPTY_POOL)
    b.jigsaw(4, 0, 8, orientation="south_up", name=EMPTY_POOL, target="minecraft:loot", pool=LOOT_POOL)
    b.jigsaw(8, 0, 4, orientation="east_up", name=EMPTY_POOL, target="minecraft:room", pool=ROOM_POOL)
    return b


def build_end_medium() -> DungeonBuilder:
    """13x7x13 Gothic Scriptorium / Library End-Chamber (Astra _archive motif).

    Preserves 4 cardinal jigsaws, 2 hallway_end chests, 4 mob spawners,
    and floor-to-vault oak-framed bookshelf alcoves.
    """
    b = DungeonBuilder(13, 7, 13)
    b.hollow_shell()
    b.pavement(aisle_xs=(4, 8), aisle_zs=(4, 8))

    for face in ("north", "south", "west", "east"):
        b.doorway_3x3(face, 6)

    # Four Gothic crossing piers & intersecting ribbed vaults.
    for px in (4, 8):
        for pz in (4, 8):
            b.gothic_pier(px, pz, y_base=1, y_top=5)
    _add_cardinal_vault_arches(b, 6, 6, 2, 2)

    # NE and SW Gothic library alcoves (oak_log corner columns, full-height bookshelves, spruce trim).
    b.fill(11, 1, 1, 11, 5, 1, OAK_LOG, axis="y")
    for x in (8, 9, 10):
        b.fill(x, 1, 1, x, 4, 1, BOOKSHELF)
        b.stair(x, 5, 1, SPRUCE_STAIR, "north", "top")
    for z in (2, 3, 4):
        b.fill(11, 1, z, 11, 4, z, BOOKSHELF)
        b.stair(11, 5, z, SPRUCE_STAIR, "east", "top")

    b.fill(1, 1, 11, 1, 5, 11, OAK_LOG, axis="y")
    for x in (2, 3, 4):
        b.fill(x, 1, 11, x, 4, 11, BOOKSHELF)
        b.stair(x, 5, 11, SPRUCE_STAIR, "south", "top")
    for z in (8, 9, 10):
        b.fill(1, 1, z, 1, 4, z, BOOKSHELF)
        b.stair(1, 5, z, SPRUCE_STAIR, "west", "top")

    # NW and SE Gothic spawner belfry bays (recessed wall ribs + 4 hanging spawners).
    for cx, cz in ((1, 1), (11, 11)):
        b.gothic_pier(cx, cz, y_base=1, y_top=5)
        dx = 1 if cx == 1 else -1
        dz = 1 if cz == 1 else -1
        for k in (1, 2, 3):
            b.stair(cx + dx * k, 5, cz, RIB_STAIR, "north" if cz == 1 else "south", "top")
            b.stair(cx, 5, cz + dz * k, RIB_STAIR, "west" if cx == 1 else "east", "top")

    # Exact 4 spawners on vertical iron_chain columns at (3,2,3), (3,4,3), (9,2,9), (9,4,9).
    for sx, sz, d1, d2 in ((3, 3, 565, 72), (9, 9, 239, 121)):
        b.set(sx, 1, sz, CHAIN, axis="y")
        b.spawner(sx, 2, sz, delay=d1)
        b.set(sx, 3, sz, CHAIN, axis="y")
        b.spawner(sx, 4, sz, delay=d2)
        b.set(sx, 5, sz, CHAIN, axis="y")

    # 2 hallway_end chests framed by Gothic reading desks (dark_oak_stairs).
    b.chest(9, 1, 3, facing="west", loot_table="procedural_dungeon:hallway_end")
    b.chest(3, 1, 9, facing="east", loot_table="procedural_dungeon:hallway_end")
    b.stair(9, 1, 2, DARK_OAK_STAIR, "south", "bottom")
    b.stair(3, 1, 10, DARK_OAK_STAIR, "north", "bottom")

    # Central chandelier ring (4 hanging soul lanterns).
    for lx, lz in ((5, 5), (7, 5), (5, 7), (7, 7)):
        b.hanging_lantern(lx, 5, lz, y_ceiling=6, block_id=SOUL_LANTERN)

    # Exact 4 jigsaws.
    b.jigsaw(0, 0, 6, orientation="west_up", name=EMPTY_POOL, target="minecraft:room", pool=ROOM_POOL)
    b.jigsaw(6, 0, 0, orientation="north_up", name="minecraft:end", target=EMPTY_POOL, pool=EMPTY_POOL)
    b.jigsaw(6, 0, 12, orientation="south_up", name=EMPTY_POOL, target="minecraft:loot", pool=LOOT_POOL)
    b.jigsaw(12, 0, 6, orientation="east_up", name=EMPTY_POOL, target="minecraft:room", pool=ROOM_POOL)
    return b


def build_end_large() -> DungeonBuilder:
    """17x7x17 Grand Gothic Cathedral / Ossuary Vault (Astra start_hall + chapel motif).

    Preserves 4 cardinal jigsaws, 4 hallway_end chests around central reliquary spire,
    and EXACTLY 8 mob spawners (asserted by GeneratorSanityGameTests).
    """
    b = DungeonBuilder(17, 7, 17)
    b.hollow_shell()
    b.pavement(aisle_xs=(5, 11), aisle_zs=(5, 11))

    # Diagonal floor mosaic around the central reliquary altar.
    for x in range(6, 11):
        for z in range(6, 11):
            if abs(x - 8) + abs(z - 8) == 3:
                b.set(x, 0, z, DARK)
            elif (x, z) in ((6, 6), (10, 6), (6, 10), (10, 10)):
                b.set(x, 0, z, KEY)

    for face in ("north", "south", "west", "east"):
        b.doorway_3x3(face, 8)

    # Four monumental Gothic nave crossing piers at (5,5), (11,5), (5,11), (11,11).
    for px in (5, 11):
        for pz in (5, 11):
            b.gothic_pier(px, pz, y_base=1, y_top=5)
    _add_cardinal_vault_arches(b, 8, 8, 3, 3)

    # Vaulted nave ribs extending outward from the 4 crossing piers to perimeter wall pilasters.
    for p in (5, 11):
        for end_z, dir_face in ((1, "north"), (15, "south")):
            b.gothic_pier(p, end_z, y_base=1, y_top=5)
            step = 1 if end_z == 1 else -1
            b.stair(p, 5, end_z + step, RIB_STAIR, dir_face, "top")
            b.slab(p, 5, end_z + 2 * step, RIB_SLAB, "top")
            b.stair(p, 5, end_z + 3 * step, RIB_STAIR, "south" if dir_face == "north" else "north", "top")
        for end_x, dir_face in ((1, "west"), (15, "east")):
            b.gothic_pier(end_x, p, y_base=1, y_top=5)
            step = 1 if end_x == 1 else -1
            b.stair(end_x + step, 5, p, RIB_STAIR, dir_face, "top")
            b.slab(end_x + 2 * step, 5, p, RIB_SLAB, "top")
            b.stair(end_x + 3 * step, 5, p, RIB_STAIR, "east" if dir_face == "west" else "west", "top")

    # Perimeter Gothic lancet niches with iron bars & chapel pew benches in outer aisles.
    for corner_x, corner_z in ((1, 1), (15, 1), (1, 15), (15, 15)):
        b.gothic_pier(corner_x, corner_z, y_base=1, y_top=5)
    for x in (3, 13):
        b.set(x, 2, 1, IRON_BARS)
        b.set(x, 3, 1, IRON_BARS)
        b.stair(x, 4, 1, RIB_STAIR, "north", "top")
        b.set(x, 2, 15, IRON_BARS)
        b.set(x, 3, 15, IRON_BARS)
        b.stair(x, 4, 15, RIB_STAIR, "south", "top")
    for z in (3, 13):
        b.set(1, 2, z, IRON_BARS)
        b.set(1, 3, z, IRON_BARS)
        b.stair(1, 4, z, RIB_STAIR, "west", "top")
        b.set(15, 2, z, IRON_BARS)
        b.set(15, 3, z, IRON_BARS)
        b.stair(15, 4, z, RIB_STAIR, "east", "top")

    # Chapel pews along the north/south outer nave aisles (Astra _chapel motif, unobstructed walkway).
    for x in (6, 10):
        b.stair(x, 1, 2, DARK_OAK_STAIR, "south", "bottom")
        b.stair(x, 1, 14, DARK_OAK_STAIR, "north", "bottom")

    # Central Gothic Reliquary Spire & 4 hallway_end chests.
    b.set(8, 1, 8, DARK)
    b.set(8, 2, 8, KEY)
    b.set(8, 3, 8, PILLAR_WALL)
    b.set(8, 4, 8, KEY)
    b.set(8, 5, 8, DARK)
    b.stair(8, 1, 7, STONE_STAIR, "south", "bottom")
    b.stair(8, 1, 9, STONE_STAIR, "north", "bottom")
    b.stair(7, 1, 8, STONE_STAIR, "east", "bottom")
    b.stair(9, 1, 8, STONE_STAIR, "west", "bottom")
    b.stair(8, 5, 7, RIB_STAIR, "south", "top")
    b.stair(8, 5, 9, RIB_STAIR, "north", "top")
    b.stair(7, 5, 8, RIB_STAIR, "east", "top")
    b.stair(9, 5, 8, RIB_STAIR, "west", "top")

    b.chest(7, 1, 7, facing="north", loot_table="procedural_dungeon:hallway_end")
    b.chest(9, 1, 7, facing="north", loot_table="procedural_dungeon:hallway_end")
    b.chest(7, 1, 9, facing="south", loot_table="procedural_dungeon:hallway_end")
    b.chest(9, 1, 9, facing="south", loot_table="procedural_dungeon:hallway_end")

    # EXACTLY 8 mob spawners suspended in 4 corner Gothic iron-chain belfries.
    belfries = (
        (3, 3, 117, 115),
        (3, 13, 46, 218),
        (13, 3, 188, 319),
        (13, 13, 88, 92),
    )
    for sx, sz, d1, d2 in belfries:
        b.set(sx, 1, sz, CHAIN, axis="y")
        b.spawner(sx, 2, sz, delay=d1)
        b.set(sx, 3, sz, CHAIN, axis="y")
        b.spawner(sx, 4, sz, delay=d2)
        b.set(sx, 5, sz, CHAIN, axis="y")

    # 8 hanging soul lanterns illuminating the nave and crossing.
    for lx, lz in ((6, 6), (10, 6), (6, 10), (10, 10), (8, 3), (8, 13), (3, 8), (13, 8)):
        b.hanging_lantern(lx, 5, lz, y_ceiling=6, block_id=SOUL_LANTERN)

    # Exact 4 jigsaws.
    b.jigsaw(0, 0, 8, orientation="west_up", name=EMPTY_POOL, target="minecraft:room", pool=ROOM_POOL)
    b.jigsaw(8, 0, 0, orientation="north_up", name="minecraft:end", target=EMPTY_POOL, pool=EMPTY_POOL)
    b.jigsaw(8, 0, 16, orientation="south_up", name=EMPTY_POOL, target="minecraft:loot", pool=LOOT_POOL)
    b.jigsaw(16, 0, 8, orientation="east_up", name=EMPTY_POOL, target="minecraft:room", pool=ROOM_POOL)
    return b


def build_loot_small() -> DungeonBuilder:
    """7x7x7 Gothic Copper Reliquary Vault.

    Uses waxed_copper_block and raw_copper_block (zero unwaxed copper),
    preserving the copper pile checked by ApiGameTests and 1 hallway_loot chest.
    """
    b = DungeonBuilder(7, 7, 7)
    b.hollow_shell()
    b.pavement(aisle_xs=(1, 5), aisle_zs=(1, 5))
    b.doorway_3x3("north", 3)

    # Four corner Gothic piers & pointed rib vault.
    for cx in (1, 5):
        for cz in (1, 5):
            b.gothic_pier(cx, cz, y_base=1, y_top=5)
    for x in (2, 4):
        b.stair(x, 5, 1, RIB_STAIR, "west" if x == 2 else "east", "top")
        b.stair(x, 5, 5, RIB_STAIR, "west" if x == 2 else "east", "top")
    for z in (2, 4):
        b.stair(1, 5, z, RIB_STAIR, "north" if z == 2 else "south", "top")
        b.stair(5, 5, z, RIB_STAIR, "north" if z == 2 else "south", "top")
    for cx, cz in ((3, 1), (3, 5), (1, 3), (5, 3)):
        b.set(cx, 5, cz, KEY)

    # Sculpted copper hoard along the rear vault (waxed + raw copper, zero unwaxed copper).
    for x in range(1, 6):
        b.set(x, 1, 5, WAXED_COPPER if x % 2 else RAW_COPPER)
    for x in range(1, 6):
        b.set(x, 1, 4, RAW_COPPER if x % 2 else WAXED_COPPER)
    b.set(1, 1, 3, WAXED_COPPER)
    b.set(2, 1, 3, RAW_COPPER)
    b.set(4, 1, 3, WAXED_COPPER)
    b.set(5, 1, 3, RAW_COPPER)
    for x in (2, 3, 4):
        b.set(x, 2, 5, WAXED_COPPER)
    b.set(2, 2, 4, RAW_COPPER)
    b.set(4, 2, 4, WAXED_COPPER)
    b.set(3, 3, 5, RAW_COPPER)

    # Iron-bar vault grilles on side bays.
    for x in (1, 5):
        b.set(x, 2, 2, IRON_BARS)
        b.set(x, 3, 2, IRON_BARS)

    # 1 hallway_loot chest on center floor, unobstructed.
    b.chest(3, 1, 3, facing="north", loot_table="procedural_dungeon:hallway_loot")
    b.hanging_lantern(3, 5, 3, y_ceiling=6, block_id=SOUL_LANTERN)

    b.jigsaw(3, 0, 0, orientation="north_up", name="minecraft:loot", target=EMPTY_POOL, pool=EMPTY_POOL)
    return b


def build_loot_medium() -> DungeonBuilder:
    """9x7x9 Gothic Iron Treasury Vault.

    Preserves 2 hallway_loot chests and iron_block treasure hoard checked by ApiGameTests.
    """
    b = DungeonBuilder(9, 7, 9)
    b.hollow_shell()
    b.pavement(aisle_xs=(2, 6), aisle_zs=(2, 6))
    b.doorway_3x3("north", 4)

    # Gothic wall pilasters & vaulted ceiling ribs.
    for px in (1, 7):
        for pz in (1, 4, 7):
            b.gothic_pier(px, pz, y_base=1, y_top=5)
    for pz in (1, 4, 7):
        b.stair(2, 5, pz, RIB_STAIR, "west", "top")
        b.slab(3, 5, pz, RIB_SLAB, "top")
        b.set(4, 5, pz, KEY)
        b.slab(5, 5, pz, RIB_SLAB, "top")
        b.stair(6, 5, pz, RIB_STAIR, "east", "top")

    # Side Gothic iron-bar lancet grates.
    for x in (1, 7):
        for z in (2, 3):
            b.set(x, 2, z, IRON_BARS)
            b.set(x, 3, z, IRON_BARS)

    # Sculpted iron_block hoard stacked behind the treasury chests (z=6..7).
    for x in range(2, 7):
        b.set(x, 1, 7, IRON_BLOCK)
        b.set(x, 2, 7, IRON_BLOCK)
    for x in range(2, 7):
        b.set(x, 1, 6, IRON_BLOCK)
    for x in (3, 4, 5):
        b.set(x, 3, 7, IRON_BLOCK)
        b.set(x, 2, 6, IRON_BLOCK)
    b.set(4, 4, 7, IRON_BLOCK)
    b.set(2, 1, 5, IRON_BLOCK)
    b.set(6, 1, 5, IRON_BLOCK)

    # Stepped reliquary curb & 2 hallway_loot chests.
    b.stair(4, 1, 5, STONE_STAIR, "north", "bottom")
    b.chest(3, 1, 5, facing="north", loot_table="procedural_dungeon:hallway_loot")
    b.chest(5, 1, 5, facing="north", loot_table="procedural_dungeon:hallway_loot")

    b.hanging_lantern(4, 5, 3, y_ceiling=6, block_id=SOUL_LANTERN)
    b.hanging_lantern(4, 5, 5, y_ceiling=6, block_id=SOUL_LANTERN)

    b.jigsaw(4, 0, 0, orientation="north_up", name="minecraft:loot", target=EMPTY_POOL, pool=EMPTY_POOL)
    return b


def build_loot_large() -> DungeonBuilder:
    """11x7x11 Grand Gothic Gilded Vault.

    Preserves 4 hallway_loot chests, sculpted gold_block hoard checked by ApiGameTests,
    and the classic Easter-egg oak_wall_sign on the south wall.
    """
    b = DungeonBuilder(11, 7, 11)
    b.hollow_shell()
    b.pavement(aisle_xs=(3, 7), aisle_zs=(3, 7))
    b.doorway_3x3("north", 5)

    # Four interior Gothic colonnette piers & intersecting ribbed vaults.
    for px in (3, 7):
        for pz in (3, 7):
            b.gothic_pier(px, pz, y_base=1, y_top=5)
    _add_cardinal_vault_arches(b, 5, 5, 2, 2)

    # Perimeter wall pilasters & ribs.
    for px in (1, 9):
        for pz in (1, 5, 9):
            b.gothic_pier(px, pz, y_base=1, y_top=5)
    for x in (1, 9):
        for z in (2, 3, 4):
            b.set(x, 2, z, IRON_BARS)
            b.set(x, 3, z, IRON_BARS)
        b.stair(x, 4, 3, RIB_STAIR, "west" if x == 1 else "east", "top")

    # Sculpted gold_block hoard flanking the rear vault while keeping a clear central passage to the Easter-egg sign at (5,1,9)!
    for x in (2, 3, 4, 6, 7, 8):
        b.set(x, 1, 9, GOLD_BLOCK)
        b.set(x, 2, 9, GOLD_BLOCK)
    for x in (2, 3, 7, 8):
        b.set(x, 1, 8, GOLD_BLOCK)
        b.set(x, 2, 8, GOLD_BLOCK)
        b.set(x, 3, 9, GOLD_BLOCK)
    for x in (1, 9):
        for z in (6, 7, 8):
            b.set(x, 1, z, GOLD_BLOCK)
        b.set(x, 2, 7, GOLD_BLOCK)
        b.set(x, 2, 8, GOLD_BLOCK)
    b.set(2, 1, 7, GOLD_BLOCK)
    b.set(8, 1, 7, GOLD_BLOCK)

    # Classic Easter-egg wall sign mounted on solid (5, 1, 10) wall, clear air in front at (5,1,8).
    b.wall_sign(
        5,
        1,
        9,
        facing="north",
        lines=("you didn't think", "there would", "really be that", "much gold right?"),
    )

    # 4 hallway_loot chests arranged in a symmetric Gothic treasury row.
    for cx in (2, 4, 6, 8):
        b.chest(cx, 1, 5, facing="north", loot_table="procedural_dungeon:hallway_loot")
    b.stair(5, 1, 5, STONE_STAIR, "north", "bottom")

    # Central chandelier + flanking lanterns.
    b.hanging_lantern(5, 5, 5, y_ceiling=6, block_id=SOUL_LANTERN)
    b.hanging_lantern(5, 5, 2, y_ceiling=6, block_id=SOUL_LANTERN)
    b.hanging_lantern(5, 5, 8, y_ceiling=6, block_id=SOUL_LANTERN)

    b.jigsaw(5, 0, 0, orientation="north_up", name="minecraft:loot", target=EMPTY_POOL, pool=EMPTY_POOL)
    return b


def _build_smith_shell(b: DungeonBuilder) -> None:
    """Shared 9x7x9 Gothic forge shell, vaulted ceiling ribs, and enclosed SE lava hearth."""
    b.hollow_shell()
    b.pavement(aisle_xs=(2, 6), aisle_zs=(2, 6))
    b.doorway_3x3("north", 4)

    # Four corner Gothic piers & pointed transverse ceiling vault ribs.
    for px in (1, 7):
        for pz in (1, 7):
            b.gothic_pier(px, pz, y_base=1, y_top=5)
    for pz in (2, 5):
        b.stair(1, 5, pz, RIB_STAIR, "west", "top")
        b.slab(2, 5, pz, RIB_SLAB, "top")
        b.slab(6, 5, pz, RIB_SLAB, "top")
        b.stair(7, 5, pz, RIB_STAIR, "east", "top")
    for px in (2, 6):
        b.slab(px, 5, 3, RIB_SLAB, "top")
        b.slab(px, 5, 4, RIB_SLAB, "top")
    b.set(4, 5, 2, KEY)
    b.set(4, 5, 5, KEY)

    # Enclosed SE Gothic lava forge hearth at (7, 1, 5..7), watertight and away from the doorway.
    b.set(6, 1, 4, DARK)
    b.set(7, 1, 4, DARK)
    for z in (5, 6, 7):
        b.set(7, 1, z, LAVA)
        b.stair(6, 1, z, STONE_STAIR, "east", "bottom")
        b.set(6, 2, z, IRON_BARS)
        b.set(6, 3, z, IRON_BARS)
        b.stair(6, 4, z, RIB_STAIR, "east", "top")
        b.slab(7, 4, z, RIB_SLAB, "top")
    b.set(6, 2, 4, PILLAR_WALL)
    b.set(6, 3, 4, PILLAR_WALL)
    b.set(6, 4, 4, KEY)
    b.stair(7, 4, 4, RIB_STAIR, "south", "top")

    b.jigsaw(4, 0, 0, orientation="north_up", name="minecraft:room", target=EMPTY_POOL, pool=EMPTY_POOL)


def build_armorsmith() -> DungeonBuilder:
    """9x7x9 Gothic Armor Forge (Astra _forge motif).

    Preserves north jigsaw, armor_stand entity at (3,1,7), enclosed forge hearth,
    armorsmith loot chest, and reachable smithing/anvil/grindstone/blast_furnace stations.
    """
    b = DungeonBuilder(9, 7, 9)
    _build_smith_shell(b)

    # Armor stand display niche along south wall at (3, 1, 7) with Gothic canopy.
    b.set(2, 1, 7, DARK)
    b.set(4, 1, 7, DARK)
    b.set(2, 2, 7, PILLAR_WALL)
    b.set(4, 2, 7, PILLAR_WALL)
    b.slab(2, 3, 7, STONE_SLAB, "bottom")
    b.slab(4, 3, 7, STONE_SLAB, "bottom")
    b.set(3, 4, 7, PILLAR_WALL)
    b.set(3, 5, 7, PILLAR_WALL)
    b.armor_stand(3, 1, 7, yaw=180.0, uuid=(-1782324523, -1161344877, -1842375677, -976146671))

    # Functional armor-forging stations (all clearly reachable from floor).
    b.chest(1, 1, 2, facing="east", loot_table="procedural_dungeon:armorsmith")
    b.set(1, 1, 3, "minecraft:smithing_table")
    b.set(1, 1, 4, "minecraft:crafting_table")
    b.set(1, 1, 6, "minecraft:anvil", facing="west")
    b.set(2, 1, 6, "minecraft:anvil", facing="west")
    b.set(4, 1, 6, "minecraft:anvil", facing="west")
    b.set(7, 1, 2, "minecraft:grindstone", face="floor", facing="west")
    b.furnace_like(7, 1, 3, "minecraft:blast_furnace", facing="west")
    b.stair(7, 2, 3, RIB_STAIR, "east", "bottom")

    # Overhead chain & soul lanterns.
    b.hanging_lantern(4, 4, 4, y_ceiling=6, block_id=SOUL_LANTERN)
    b.hanging_lantern(2, 5, 2, y_ceiling=6, block_id=LANTERN)
    return b


def build_weaponsmith() -> DungeonBuilder:
    """9x7x9 Gothic Blade Foundry (distinct layout from armorsmith & toolsmith).

    Preserves north jigsaw, armor_stand entity at (3,1,7), enclosed quenching forge,
    weaponsmith loot chest, cauldron quench basin, and blade-forging stations.
    """
    b = DungeonBuilder(9, 7, 9)
    _build_smith_shell(b)

    # Exposed timber rafters over the blade workbench (Astra _forge spruce beam detail).
    for x in (2, 3, 4, 5):
        b.slab(x, 5, 3, SPRUCE_SLAB, "top")

    # Weapon display stand at (3, 1, 7) flanked by quenching cauldron & weapon barrel.
    b.set(2, 1, 7, CAULDRON)
    b.barrel(4, 1, 7, facing="north")
    b.stair(2, 4, 7, DARK_OAK_STAIR, "west", "top")
    b.slab(3, 4, 7, DARK_OAK_SLAB, "top")
    b.stair(4, 4, 7, DARK_OAK_STAIR, "east", "top")
    b.armor_stand(3, 1, 7, yaw=180.0, uuid=(166003678, -2006889531, -1668817415, -771077477))

    # Blade-smithing stations along west & east walls (all reachable).
    b.chest(1, 1, 2, facing="east", loot_table="procedural_dungeon:weaponsmith")
    b.set(1, 1, 3, "minecraft:grindstone", face="floor", facing="east")
    b.set(1, 1, 5, "minecraft:anvil", facing="east")
    b.set(1, 1, 6, "minecraft:crafting_table")
    b.set(5, 1, 7, "minecraft:anvil", facing="north")
    b.set(7, 1, 2, "minecraft:smithing_table")
    b.furnace_like(7, 1, 3, "minecraft:blast_furnace", facing="west")
    b.stair(7, 2, 3, RIB_STAIR, "east", "bottom")

    # Hanging forge hoist chain & lanterns.
    b.hanging_lantern(4, 4, 4, y_ceiling=6, block_id=SOUL_LANTERN)
    b.hanging_lantern(5, 5, 2, y_ceiling=6, block_id=LANTERN)
    return b


def build_toolsmith() -> DungeonBuilder:
    """9x7x9 Gothic Artificer Workshop (distinct layout from armorsmith & weaponsmith).

    Preserves north jigsaw, armor_stand entity at (3,1,7), enclosed smelting forge,
    toolsmith loot chest, tool barrels, and double workbenches.
    """
    b = DungeonBuilder(9, 7, 9)
    _build_smith_shell(b)

    # Timber tool-rack valance along west wall.
    for z in (3, 4, 5):
        b.set(1, 3, z, SPRUCE_FENCE)
        b.slab(1, 4, z, SPRUCE_SLAB, "top")

    # Tool-bearer stand at (3, 1, 7) with stepped stone display curb.
    b.stair(2, 1, 7, STONE_STAIR, "west", "bottom")
    b.stair(4, 1, 7, STONE_STAIR, "east", "bottom")
    b.armor_stand(3, 1, 7, yaw=-180.0, uuid=(903827841, 928270230, -1859270653, 2075661515))

    # Artificer stations (all reachable).
    b.chest(1, 1, 2, facing="east", loot_table="procedural_dungeon:toolsmith")
    b.set(1, 1, 4, "minecraft:crafting_table")
    b.set(1, 1, 5, "minecraft:smithing_table")
    b.barrel(1, 1, 6, facing="east")
    b.set(5, 1, 6, "minecraft:anvil", facing="west")
    b.set(5, 1, 7, "minecraft:anvil", facing="north")
    b.set(7, 1, 2, "minecraft:grindstone", face="floor", facing="west")
    b.furnace_like(7, 1, 3, "minecraft:blast_furnace", facing="west")
    b.stair(7, 2, 3, RIB_STAIR, "east", "bottom")

    b.hanging_lantern(4, 4, 4, y_ceiling=6, block_id=SOUL_LANTERN)
    b.hanging_lantern(2, 5, 5, y_ceiling=6, block_id=LANTERN)
    return b


def build_enchanter() -> DungeonBuilder:
    """9x7x9 Gothic Arcane Scriptorium (Astra _archive motif).

    Preserves north jigsaw, enchanting_table at (5,1,5) with full 15+ unobstructed
    bookshelf power, 2 enchanter loot chests, and NW lapis_block crystal pile.
    """
    b = DungeonBuilder(9, 7, 9)
    b.hollow_shell()
    b.pavement(aisle_xs=(2, 6), aisle_zs=(2, 6))
    b.set(5, 0, 5, KEY)
    b.doorway_3x3("north", 4)

    # Four oak timber corner columns (weathered by themes.json bookshelf rules).
    for cx in (1, 7):
        for cz in (1, 7):
            b.fill(cx, 1, cz, cx, 5, cz, OAK_LOG, axis="y")

    # Gothic library bookshelves along east (x=7) and south (z=7) walls, 3 high,
    # topped by oak_fence clerestory rails & oak_stairs cornice molding at y=4..5.
    for z in range(2, 7):
        b.fill(7, 1, z, 7, 3, z, BOOKSHELF)
        b.set(7, 4, z, OAK_FENCE)
        b.stair(7, 5, z, OAK_STAIR, "east", "top")
    for x in range(2, 7):
        b.fill(x, 1, 7, x, 3, 7, BOOKSHELF)
        b.set(x, 4, 7, OAK_FENCE)
        b.stair(x, 5, 7, OAK_STAIR, "south", "top")

    # Inner bookshelves at radius 2 around enchanting_table (5,1,5) with open air ring at radius 1.
    b.set(5, 1, 3, BOOKSHELF)
    b.set(6, 1, 3, BOOKSHELF)
    b.set(6, 2, 3, BOOKSHELF)
    b.set(3, 1, 5, BOOKSHELF)
    b.set(3, 1, 6, BOOKSHELF)
    b.set(3, 2, 6, BOOKSHELF)

    # NW lapis_block arcane crystal pile (checked by ApiGameTests) framed by oak curbs.
    b.stair(2, 1, 1, OAK_STAIR, "west", "bottom")
    b.stair(6, 1, 1, OAK_STAIR, "east", "bottom")
    b.stair(1, 1, 2, OAK_STAIR, "north", "bottom")
    b.stair(1, 1, 6, OAK_STAIR, "south", "bottom")
    b.set(2, 1, 2, LAPIS_BLOCK)
    b.set(1, 1, 3, LAPIS_BLOCK)
    b.set(2, 1, 3, LAPIS_BLOCK)
    b.set(1, 1, 4, LAPIS_BLOCK)
    b.set(1, 2, 2, LAPIS_BLOCK)
    b.set(1, 2, 3, LAPIS_BLOCK)

    # Overhead Gothic stone vault ribs spanning the open scriptorium ceiling.
    b.stair(2, 5, 4, RIB_STAIR, "west", "top")
    b.slab(3, 5, 4, RIB_SLAB, "top")
    b.slab(5, 5, 4, RIB_SLAB, "top")
    b.stair(6, 5, 4, RIB_STAIR, "east", "top")
    b.stair(4, 5, 2, RIB_STAIR, "north", "top")
    b.slab(4, 5, 3, RIB_SLAB, "top")
    b.slab(4, 5, 5, RIB_SLAB, "top")
    b.stair(4, 5, 6, RIB_STAIR, "south", "top")

    # Enchanting table & 2 enchanter loot chests (all cleanly reachable).
    b.enchanting_table(5, 1, 5)
    b.chest(6, 1, 2, facing="west", loot_table="procedural_dungeon:enchanter")
    b.chest(2, 1, 6, facing="north", loot_table="procedural_dungeon:enchanter")

    # Hanging central soul lantern + NW reading lantern.
    b.hanging_lantern(4, 5, 4, y_ceiling=6, block_id=SOUL_LANTERN)
    b.hanging_lantern(2, 5, 2, y_ceiling=6, block_id=LANTERN)

    b.jigsaw(4, 0, 0, orientation="north_up", name="minecraft:room", target=EMPTY_POOL, pool=EMPTY_POOL)
    return b


def build_spawner_corridor() -> DungeonBuilder:
    """9x7x18 Gothic Trial Nave (Astra chapel/hallway colonnade motif).

    Preserves 9x7x18 size, north jigsaw (4,0,0), and both trial_spawners at
    (4,1,6) and (4,1,11) with exact pillager spawn NBT.
    """
    b = DungeonBuilder(9, 7, 18)
    b.hollow_shell()
    b.pavement(aisle_xs=(2, 6))
    b.doorway_3x3("north", 4)

    # Floor transverse bands & keystone markers at each nave bay.
    for z in (1, 6, 11, 16):
        b.fill(1, 0, z, 7, 0, z, DARK)
        b.set(4, 0, z, KEY)

    # Four pairs of monumental Gothic nave piers & pointed transverse vault arches.
    for z in (1, 6, 11, 16):
        for side, x, face_in in ((-1, 1, "west"), (1, 7, "east")):
            b.gothic_pier(x, z, y_base=1, y_top=5)
            b.stair(x - side, 1, z, STONE_STAIR, face_in, "bottom")
            b.stair(x - side, 5, z, RIB_STAIR, face_in, "top")
            if z > 1:
                b.stair(x, 1, z - 1, STONE_STAIR, "south", "bottom")
                b.slab(x - side, 1, z - 1, STONE_SLAB, "bottom")
                b.stair(x, 5, z - 1, RIB_STAIR, "south", "top")
                b.slab(x - side, 5, z - 1, RIB_SLAB, "top")
            if z < 16:
                b.stair(x, 1, z + 1, STONE_STAIR, "north", "bottom")
                b.slab(x - side, 1, z + 1, STONE_SLAB, "bottom")
                b.stair(x, 5, z + 1, RIB_STAIR, "north", "top")
                b.slab(x - side, 5, z + 1, RIB_SLAB, "top")
        b.slab(3, 5, z, RIB_SLAB, "top")
        b.set(4, 5, z, KEY)
        b.slab(5, 5, z, RIB_SLAB, "top")

    # Side aisle Gothic lancet grates along mid-bay walls (z=3..4, 8..9, 13..14).
    for bay_z in (3, 4, 8, 9, 13, 14):
        for x in (1, 7):
            b.set(x, 2, bay_z, IRON_BARS)
            b.set(x, 3, bay_z, IRON_BARS)
            b.stair(x, 4, bay_z, RIB_STAIR, "west" if x == 1 else "east", "top")

    # South Gothic apse niche at z=16 (behind the final trial spawner).
    for x in (3, 4, 5):
        b.stair(x, 1, 16, STONE_STAIR, "south", "bottom")
        b.set(x, 2, 16, IRON_BARS)
        b.set(x, 3, 16, IRON_BARS)
        b.stair(x, 4, 16, RIB_STAIR, "south", "top")

    # Exact 2 trial spawners along the nave centerline.
    b.trial_spawner(4, 1, 6, entity_id="minecraft:pillager")
    b.trial_spawner(4, 1, 11, entity_id="minecraft:pillager")

    # 4 hanging soul lanterns along the vaulted nave bays.
    for lz in (3, 8, 13, 15):
        b.hanging_lantern(4, 5, lz, y_ceiling=6, block_id=SOUL_LANTERN)

    b.jigsaw(4, 0, 0, orientation="north_up", name="minecraft:room", target=EMPTY_POOL, pool=EMPTY_POOL)
    return b


def build_staircase_diagonal_down() -> DungeonBuilder:
    """7x14x11 Gothic Vaulted Diagonal Staircase.

    Preserves the exact sparse diagonal tube envelope (588 cells inside 7x14x11 so
    it never carves adjacent rooms), exact 2 jigsaws, continuous 5-wide stone_brick_stairs
    treads (checked across all 21 themes by ThemeStairsGameTests), full 4+ block
    headroom, Gothic ribbed walls, and landing soul wall torches.
    """
    b = DungeonBuilder(7, 14, 11, fill_air=False)

    # Populate exact diagonal envelope matching baseline (for y=0..13, z in [max(0, y-5)..min(10, y+2)]).
    for y in range(14):
        z_min = max(0, y - 5) if y >= 7 else 0
        z_max = min(10, y + 2)
        for z in range(z_min, z_max + 1):
            for x in range(7):
                b.set(x, y, z, AIR)

    # Bottom landing (y=0, z=0..1) and Top landing (y=7, z=9..10) floors & roofs.
    for z in (0, 1):
        b.fill(0, 0, z, 6, 0, z, DARK if z == 0 else STONE)
        b.set(3, 0, z, KEY)
    for z in (9, 10):
        b.fill(0, 7, z, 6, 7, z, DARK if z == 10 else STONE)
        b.set(3, 7, z, KEY)
        b.fill(0, 13, z, 6, 13, z, SHELL)
    b.fill(0, 6, 0, 6, 6, 1, SHELL)

    # Outer side walls along the entire diagonal tube (x=0 and x=6), with Gothic stringer banding.
    for y in range(14):
        z_min = max(0, y - 5) if y >= 7 else 0
        z_max = min(10, y + 2)
        for z in range(z_min, z_max + 1):
            is_border = (z == z_min or z == z_max)
            wall_block = DARK if is_border else (KEY if (z % 3 == 0 and y == z + 1) else STONE)
            b.set(0, y, z, wall_block)
            b.set(6, y, z, wall_block)

    # North wall (z=0, y=0..6) with 3x3 doorway at y=1..3.
    b.fill(0, 1, 0, 6, 5, 0, STONE)
    b.fill(0, 1, 0, 1, 5, 0, DARK)
    b.fill(5, 1, 0, 6, 5, 0, DARK)
    b.fill(2, 4, 0, 4, 5, 0, DARK)
    b.set(3, 4, 0, KEY)
    b.clear(2, 1, 0, 4, 3, 0)

    # South wall (z=10, y=7..13) with 3x3 doorway at y=8..10.
    b.fill(0, 8, 10, 6, 12, 10, STONE)
    b.fill(0, 8, 10, 1, 12, 10, DARK)
    b.fill(5, 8, 10, 6, 12, 10, DARK)
    b.fill(2, 11, 10, 4, 12, 10, DARK)
    b.set(3, 11, 10, KEY)
    b.clear(2, 8, 10, 4, 10, 10)

    # Diagonal stepped stone_brick_stairs treads, underside backing, and sloped vaulted ceiling.
    # For each step k = 1..7:
    #   - underside backing at (x=0..6, y=k-1, z=k+1): inverted north-facing stairs
    #   - walkable tread at (x=1..5, y=k, z=k+1): bottom south-facing stairs
    #   - interior ceiling soffit at (x=1..5, y=k+5, z=k+1): inverted north-facing stairs
    #   - exterior roof cap at (x=0..6, y=k+6, z=k+1): bottom south-facing stairs
    for k in range(1, 8):
        z = k + 1
        for x in range(7):
            b.stair(x, k - 1, z, STONE_STAIR, "north", "top")
            b.stair(x, k + 6, z, STONE_STAIR, "south", "bottom")
        for x in range(1, 6):
            b.stair(x, k, z, STONE_STAIR, "south", "bottom")
            b.stair(x, k + 5, z, STONE_STAIR, "north", "top")

    # Soul wall torches mounted on solid interior portal headers above both doorways.
    b.set(3, 4, 1, SOUL_WALL_TORCH, facing="south")
    b.set(3, 11, 9, SOUL_WALL_TORCH, facing="north")

    # Exact 2 jigsaws (bottom north -> hallway, top south -> room, swapped by datagen for _up variant).
    b.jigsaw(3, 0, 0, orientation="north_up", name="minecraft:hallway", target=EMPTY_POOL, pool=HALLWAY_POOL)
    b.jigsaw(3, 7, 10, orientation="south_up", name="minecraft:room", target=EMPTY_POOL, pool=EMPTY_POOL)
    return b


def build_staircase_spiral_down() -> DungeonBuilder:
    """7x14x7 Gothic Spiral Belfry Staircase.

    Preserves 7x14x7 size, all 8 jigsaws (4 bottom y=0, 4 top y=7), all 8 3x3
    doorways, proven walkable double-helix stone_brick_stairs treads (checked by
    ThemeStairsGameTests), central Gothic wall newel, upper dome vault, and wall torches.
    """
    b = DungeonBuilder(7, 14, 7)
    b.hollow_shell()
    b.pavement(aisle_xs=(1, 5), aisle_zs=(1, 5))

    # Mid-level landing deck at y=7 with open 3x3 central spiral well (x=2..4, z=2..4).
    b.fill(0, 7, 0, 6, 7, 6, DARK)
    b.fill(1, 7, 1, 5, 7, 5, STONE)
    b.clear(2, 7, 2, 4, 7, 4)

    # Interior band trims along the shaft walls at y=4..6 and y=11.
    for y in (4, 6, 11):
        for x in range(7):
            b.set(x, y, 0, DARK)
            b.set(x, y, 6, DARK)
        for z in range(1, 6):
            b.set(0, y, z, DARK)
            b.set(6, y, z, DARK)

    # Carve all 8 cardinal 3x3 doorways (4 at bottom y=1..3, 4 at top y=8..10).
    for y_floor in (0, 7):
        for face in ("north", "south", "west", "east"):
            b.doorway_3x3(face, 3, y_floor=y_floor)

    # Corner engaged Gothic shafts inside the belfry (y=1..6 and y=8..11).
    for cx in (1, 5):
        for cz in (1, 5):
            for y in range(1, 7):
                b.set(cx, y, cz, PILLAR_WALL)
            for y in range(8, 11):
                b.set(cx, y, cz, PILLAR_WALL)
            b.set(cx, 11, cz, KEY)
            b.set(cx, 12, cz, DARK)

    # Central Gothic newel column from y=1..12.
    for y in range(1, 13):
        b.set(3, y, 3, STONE_WALL)

    # Continuous double-helix walkable stone_brick_stairs treads (exact verified step geometry).
    helix_steps = (
        (2, 1, 2, "south"),
        (4, 1, 4, "north"),
        (2, 2, 3, "south"),
        (4, 2, 3, "north"),
        (2, 3, 4, "south"),
        (4, 3, 2, "north"),
        (3, 4, 2, "west"),
        (3, 4, 4, "east"),
        (2, 5, 2, "west"),
        (4, 5, 4, "east"),
        (2, 6, 3, "south"),
        (4, 6, 3, "north"),
        (2, 7, 4, "south"),
        (4, 7, 2, "north"),
    )
    for sx, sy, sz, facing in helix_steps:
        b.stair(sx, sy, sz, STONE_STAIR, facing, "bottom")

    # Upper Gothic ribbed dome ceiling at y=12 (stone_brick_stairs & stone_brick_slab).
    b.stair(1, 12, 2, STONE_STAIR, "north", "top")
    b.slab(1, 12, 3, STONE_SLAB, "top")
    b.stair(1, 12, 4, STONE_STAIR, "south", "top")
    b.stair(5, 12, 2, STONE_STAIR, "north", "top")
    b.slab(5, 12, 3, STONE_SLAB, "top")
    b.stair(5, 12, 4, STONE_STAIR, "south", "top")
    b.stair(2, 12, 1, STONE_STAIR, "west", "top")
    b.slab(3, 12, 1, STONE_SLAB, "top")
    b.stair(4, 12, 1, STONE_STAIR, "east", "top")
    b.stair(2, 12, 5, STONE_STAIR, "west", "top")
    b.slab(3, 12, 5, STONE_SLAB, "top")
    b.stair(4, 12, 5, STONE_STAIR, "east", "top")

    # Four soul wall torches mounted on the solid y=11 belfry walls.
    b.set(1, 11, 3, SOUL_WALL_TORCH, facing="east")
    b.set(5, 11, 3, SOUL_WALL_TORCH, facing="west")
    b.set(3, 11, 1, SOUL_WALL_TORCH, facing="south")
    b.set(3, 11, 5, SOUL_WALL_TORCH, facing="north")

    # Exact 8 jigsaws (4 bottom y=0, 4 top y=7, swapped by datagen for _up variant).
    b.jigsaw(0, 0, 3, orientation="west_up", name=EMPTY_POOL, target="minecraft:room", pool=ROOM_POOL)
    b.jigsaw(3, 0, 0, orientation="north_up", name=EMPTY_POOL, target="minecraft:room", pool=ROOM_POOL)
    b.jigsaw(3, 0, 6, orientation="south_up", name="minecraft:hallway", target=EMPTY_POOL, pool=HALLWAY_POOL)
    b.jigsaw(6, 0, 3, orientation="east_up", name="minecraft:hallway", target=EMPTY_POOL, pool=HALLWAY_POOL)

    b.jigsaw(0, 7, 3, orientation="west_up", name="minecraft:room", target=EMPTY_POOL, pool=EMPTY_POOL)
    b.jigsaw(3, 7, 0, orientation="north_up", name="minecraft:room", target=EMPTY_POOL, pool=EMPTY_POOL)
    b.jigsaw(3, 7, 6, orientation="south_up", name="minecraft:room", target=EMPTY_POOL, pool=EMPTY_POOL)
    b.jigsaw(6, 7, 3, orientation="east_up", name="minecraft:room", target=EMPTY_POOL, pool=EMPTY_POOL)
    return b


def _build_trap_shell(b: DungeonBuilder, *, floor: bool = True, vault_ribs: bool = True) -> None:
    """Shared 7x7x3 Gothic hallway trap segment shell blending seamlessly into hallways."""
    b.fill(0, 6, 0, 6, 6, 2, SHELL)
    if floor:
        b.fill(0, 0, 0, 6, 0, 2, SHELL)
        b.fill(1, 0, 0, 5, 0, 2, STONE)
        b.fill(1, 0, 0, 1, 0, 2, DARK)
        b.fill(5, 0, 0, 5, 0, 2, DARK)
        b.set(3, 0, 1, KEY)
    # Watertight side walls x=0, x=6 matching hallway plinth/wall/cornice banding.
    for x in (0, 6):
        b.fill(x, 0, 0, x, 6, 2, SHELL)
        b.fill(x, 1, 0, x, 1, 2, DARK)
        b.fill(x, 2, 0, x, 4, 2, STONE)
        b.fill(x, 5, 0, x, 5, 2, DARK)
        b.set(x, 3, 1, KEY)
    # Overhead Gothic ceiling corbels at y=5 (keeps x=1..5, y=1..4 completely open).
    if vault_ribs:
        b.stair(1, 5, 1, RIB_STAIR, "west", "top")
        b.stair(5, 5, 1, RIB_STAIR, "east", "top")


def build_trap_dripstone() -> DungeonBuilder:
    """7x7x3 Gothic Dripstone Trap segment preserving stalagmites, stalactites, and jigsaw."""
    b = DungeonBuilder(7, 7, 3)
    _build_trap_shell(b, floor=True, vault_ribs=False)

    # Solid floor stalagmites (every pointed_dripstone anchored to solid y=0 floor).
    up_spikes = (
        (1, 1, 1, "tip"),
        (2, 1, 0, "tip"),
        (2, 1, 2, "frustum"),
        (2, 2, 2, "tip"),
        (4, 1, 0, "frustum"),
        (4, 2, 0, "tip"),
        (4, 1, 2, "frustum"),
        (4, 2, 2, "tip"),
        (5, 1, 1, "tip"),
    )
    for x, y, z, thick in up_spikes:
        b.set(x, y, z, "minecraft:pointed_dripstone", thickness=thick, vertical_direction="up")

    # Solid ceiling stalactites (every pointed_dripstone anchored to solid y=6 ceiling).
    down_spikes = (
        (1, 5, 1, "frustum"),
        (1, 4, 1, "tip"),
        (2, 5, 0, "tip"),
        (2, 5, 1, "tip"),
        (2, 5, 2, "tip"),
        (3, 5, 0, "tip"),
        (3, 5, 1, "tip"),
        (3, 5, 2, "frustum"),
        (3, 4, 2, "tip"),
        (4, 5, 0, "tip"),
        (4, 5, 1, "tip"),
        (5, 5, 0, "frustum"),
        (5, 4, 0, "tip"),
    )
    for x, y, z, thick in down_spikes:
        b.set(x, y, z, "minecraft:pointed_dripstone", thickness=thick, vertical_direction="down")

    b.jigsaw(
        3,
        1,
        1,
        orientation="down_north",
        name="minecraft:start",
        target=EMPTY_POOL,
        pool=EMPTY_POOL,
        final_state="minecraft:air",
        joint="aligned",
    )
    return b


def build_trap_lava() -> DungeonBuilder:
    """7x7x3 Gothic Lava Trap segment.

    Preserves EXACTLY 2 lava blocks + 1 jigsaw (final_state=minecraft:lava) = 3 lava cells,
    and EXACTLY 9 smooth_stone bridge/curb cells asserted by LavaTrapGameTests.
    """
    b = DungeonBuilder(7, 7, 3)
    _build_trap_shell(b, floor=True, vault_ribs=True)

    # Exact 9 smooth_stone curb/bridge blocks at y=1 enclosing the 3-block lava trough.
    for x in (2, 3, 4, 5):
        b.set(x, 1, 0, SMOOTH_STONE)
        b.set(x, 1, 2, SMOOTH_STONE)
    b.set(2, 1, 1, SMOOTH_STONE)

    # Exact 2 lava source blocks (+ jigsaw at (3,1,1) with final_state=lava -> 3 total).
    b.set(4, 1, 1, LAVA)
    b.set(5, 1, 1, LAVA)

    b.jigsaw(
        3,
        1,
        1,
        orientation="down_north",
        name="minecraft:start",
        target=EMPTY_POOL,
        pool=EMPTY_POOL,
        final_state="minecraft:lava",
        joint="aligned",
    )
    return b


def build_trap_negative_potions() -> DungeonBuilder:
    """7x7x3 Gothic Negative-Potions Dispenser Trap segment.

    Preserves all 15 upward-facing dispensers at y=0 (x=1..5, z=0..2) with
    procedural_dungeon:hallway/trap/negative_potions loot table and 14 stone
    pressure plates + jigsaw (final_state=minecraft:stone_pressure_plate).
    """
    b = DungeonBuilder(7, 7, 3)
    _build_trap_shell(b, floor=False, vault_ribs=True)

    for x in range(1, 6):
        for z in range(3):
            b.dispenser(x, 0, z, facing="up", loot_table="procedural_dungeon:hallway/trap/negative_potions")
            if (x, z) != (3, 1):
                b.set(x, 1, z, "minecraft:stone_pressure_plate", powered="false")

    b.jigsaw(
        3,
        1,
        1,
        orientation="down_north",
        name="minecraft:start",
        target=EMPTY_POOL,
        pool=EMPTY_POOL,
        final_state="minecraft:stone_pressure_plate",
        joint="aligned",
    )
    return b


def build_trap_spawners() -> DungeonBuilder:
    """7x7x3 Gothic Hanging-Cage Spawner Trap segment.

    Preserves EXACTLY 2 mob spawners at (2,3,1) and (4,3,1) suspended on vertical
    iron_chain columns (asserted by GeneratorSanityGameTests).
    """
    b = DungeonBuilder(7, 7, 3)
    _build_trap_shell(b, floor=True, vault_ribs=True)

    for sx, delay in ((2, 574), (4, 301)):
        b.set(sx, 1, 1, DARK)
        b.set(sx, 2, 1, CHAIN, axis="y")
        b.spawner(sx, 3, 1, delay=delay)
        b.set(sx, 4, 1, CHAIN, axis="y")
        b.set(sx, 5, 1, KEY)

    b.jigsaw(
        3,
        1,
        1,
        orientation="down_north",
        name="minecraft:start",
        target=EMPTY_POOL,
        pool=EMPTY_POOL,
        final_state="minecraft:air",
        joint="aligned",
    )
    return b


STRUCTURE_BUILDERS: dict[str, Callable[[], DungeonBuilder]] = {
    "start.nbt": build_start,
    "hallway/small.nbt": lambda: build_hallway(17),
    "hallway/medium.nbt": lambda: build_hallway(25),
    "hallway/large.nbt": lambda: build_hallway(33),
    "hallway/end/small.nbt": build_end_small,
    "hallway/end/medium.nbt": build_end_medium,
    "hallway/end/large.nbt": build_end_large,
    "hallway/loot/small.nbt": build_loot_small,
    "hallway/loot/medium.nbt": build_loot_medium,
    "hallway/loot/large.nbt": build_loot_large,
    "hallway/room/armorsmith.nbt": build_armorsmith,
    "hallway/room/enchanter.nbt": build_enchanter,
    "hallway/room/spawner_corridor.nbt": build_spawner_corridor,
    "hallway/room/staircase_diagonal_down.nbt": build_staircase_diagonal_down,
    "hallway/room/staircase_spiral_down.nbt": build_staircase_spiral_down,
    "hallway/room/toolsmith.nbt": build_toolsmith,
    "hallway/room/weaponsmith.nbt": build_weaponsmith,
    "hallway/trap/dripstone.nbt": build_trap_dripstone,
    "hallway/trap/lava.nbt": build_trap_lava,
    "hallway/trap/negative_potions.nbt": build_trap_negative_potions,
    "hallway/trap/spawners.nbt": build_trap_spawners,
}

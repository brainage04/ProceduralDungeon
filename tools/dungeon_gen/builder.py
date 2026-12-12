"""Gothic architectural voxel builder for ProceduralDungeon MC 26.3 structures.

Builds vaulted stone-brick and deepslate-brick rooms exclusively from blocks mapped
across all 21 ProceduralDungeon themes or in the mod's shared furnishing palette.
"""

from __future__ import annotations

from typing import Any

from .nbt import (
    DATA_VERSION,
    TAG_COMPOUND,
    TAG_DOUBLE,
    TAG_FLOAT,
    TAG_INT,
    TAG_STRING,
    Byte,
    Double,
    Float,
    Int,
    IntArray,
    ListTag,
    Short,
    encode_nbt_gzip,
)

# Theme-mapped structural Gothic palette (100% transformed by FusedDungeonProcessor
# across all 21 ProceduralDungeon themes via frameRules, postRules, and theme_shapes).
AIR = "minecraft:air"
SHELL = "minecraft:cobblestone"
STONE = "minecraft:stone_bricks"
DARK = "minecraft:deepslate_bricks"
KEY = "minecraft:chiseled_stone_bricks"
RIB_STAIR = "minecraft:deepslate_brick_stairs"
STONE_STAIR = "minecraft:stone_brick_stairs"
RIB_SLAB = "minecraft:deepslate_tile_slab"
STONE_SLAB = "minecraft:stone_brick_slab"
PILLAR_WALL = "minecraft:cobbled_deepslate_wall"
STONE_WALL = "minecraft:cobblestone_wall"

# Shared Gothic furnishings, woodwork, ironwork, and lighting (MC 26.3 safe).
IRON_BARS = "minecraft:iron_bars"
CHAIN = "minecraft:iron_chain"
SOUL_LANTERN = "minecraft:soul_lantern"
LANTERN = "minecraft:lantern"
SOUL_WALL_TORCH = "minecraft:soul_wall_torch"
BOOKSHELF = "minecraft:bookshelf"
OAK_LOG = "minecraft:oak_log"
OAK_STAIR = "minecraft:oak_stairs"
OAK_FENCE = "minecraft:oak_fence"
SPRUCE_STAIR = "minecraft:spruce_stairs"
SPRUCE_SLAB = "minecraft:spruce_slab"
SPRUCE_FENCE = "minecraft:spruce_fence"
DARK_OAK_STAIR = "minecraft:dark_oak_stairs"
DARK_OAK_SLAB = "minecraft:dark_oak_slab"
BARREL = "minecraft:barrel"
CAULDRON = "minecraft:cauldron"
WAXED_COPPER = "minecraft:waxed_copper_block"
IRON_BLOCK = "minecraft:iron_block"
GOLD_BLOCK = "minecraft:gold_block"
LAPIS_BLOCK = "minecraft:lapis_block"
LAVA = "minecraft:lava"
SMOOTH_STONE = "minecraft:smooth_stone"


def _default_props(block_id: str, props: dict[str, str]) -> dict[str, str]:
    merged = dict(props)
    if block_id.endswith("_stairs"):
        merged.setdefault("facing", "north")
        merged.setdefault("half", "bottom")
        merged.setdefault("shape", "straight")
        merged.setdefault("waterlogged", "false")
    elif block_id.endswith("_slab"):
        merged.setdefault("type", "bottom")
        merged.setdefault("waterlogged", "false")
    elif block_id.endswith("_wall"):
        merged.setdefault("east", "none")
        merged.setdefault("north", "none")
        merged.setdefault("south", "none")
        merged.setdefault("up", "true")
        merged.setdefault("waterlogged", "false")
        merged.setdefault("west", "none")
    elif block_id == IRON_BARS or block_id.endswith("_fence"):
        merged.setdefault("east", "false")
        merged.setdefault("north", "false")
        merged.setdefault("south", "false")
        merged.setdefault("waterlogged", "false")
        merged.setdefault("west", "false")
    elif block_id == CHAIN:
        merged.setdefault("axis", "y")
        merged.setdefault("waterlogged", "false")
    elif block_id in (SOUL_LANTERN, LANTERN):
        merged.setdefault("hanging", "false")
        merged.setdefault("waterlogged", "false")
    elif block_id == OAK_LOG:
        merged.setdefault("axis", "y")
    elif block_id == BARREL:
        merged.setdefault("facing", "north")
        merged.setdefault("open", "false")
    elif block_id == "minecraft:chest":
        merged.setdefault("facing", "north")
        merged.setdefault("type", "single")
        merged.setdefault("waterlogged", "false")
    elif block_id in ("minecraft:furnace", "minecraft:blast_furnace", "minecraft:smoker"):
        merged.setdefault("facing", "north")
        merged.setdefault("lit", "false")
    elif block_id == "minecraft:dispenser":
        merged.setdefault("facing", "up")
        merged.setdefault("triggered", "false")
    elif block_id == "minecraft:stone_pressure_plate":
        merged.setdefault("powered", "false")
    elif block_id == "minecraft:anvil":
        merged.setdefault("facing", "north")
    elif block_id == "minecraft:grindstone":
        merged.setdefault("face", "floor")
        merged.setdefault("facing", "north")
    elif block_id == "minecraft:loom":
        merged.setdefault("facing", "north")
    elif block_id == "minecraft:white_bed":
        merged.setdefault("facing", "east")
        merged.setdefault("occupied", "false")
        merged.setdefault("part", "foot")
    elif block_id == "minecraft:oak_wall_sign":
        merged.setdefault("facing", "north")
        merged.setdefault("waterlogged", "false")
    elif block_id == "minecraft:pointed_dripstone":
        merged.setdefault("thickness", "tip")
        merged.setdefault("vertical_direction", "down")
        merged.setdefault("waterlogged", "false")
    elif block_id == "minecraft:trial_spawner":
        merged.setdefault("ominous", "false")
        merged.setdefault("trial_spawner_state", "waiting_for_players")
    elif block_id == LAVA:
        merged.setdefault("level", "0")
    return dict(sorted(merged.items()))


class DungeonBuilder:
    """Bounded 3D voxel builder emitting MC 26.3 Structure NBT."""

    def __init__(self, sx: int, sy: int, sz: int, *, fill_air: bool = True) -> None:
        self.sx = sx
        self.sy = sy
        self.sz = sz
        self.blocks: dict[tuple[int, int, int], tuple[str, dict[str, str], dict[str, Any] | None]] = {}
        self.entities: list[dict[str, Any]] = []
        if fill_air:
            self.fill(0, 0, 0, sx - 1, sy - 1, sz - 1, AIR)

    def _check_bounds(self, x: int, y: int, z: int) -> None:
        if not (0 <= x < self.sx and 0 <= y < self.sy and 0 <= z < self.sz):
            raise ValueError(
                f"Coordinate {(x, y, z)} out of bounds for {(self.sx, self.sy, self.sz)}"
            )

    def set(
        self,
        x: int,
        y: int,
        z: int,
        block_id: str,
        *,
        nbt: dict[str, Any] | None = None,
        **props: str,
    ) -> None:
        self._check_bounds(x, y, z)
        self.blocks[(x, y, z)] = (block_id, _default_props(block_id, props), nbt)

    def get(self, x: int, y: int, z: int) -> str | None:
        entry = self.blocks.get((x, y, z))
        return None if entry is None else entry[0]

    def fill(
        self,
        x0: int,
        y0: int,
        z0: int,
        x1: int,
        y1: int,
        z1: int,
        block_id: str,
        **props: str,
    ) -> None:
        ax, bx = min(x0, x1), max(x0, x1)
        ay, by = min(y0, y1), max(y0, y1)
        az, bz = min(z0, z1), max(z0, z1)
        for x in range(ax, bx + 1):
            for y in range(ay, by + 1):
                for z in range(az, bz + 1):
                    self.set(x, y, z, block_id, **props)

    def clear(self, x0: int, y0: int, z0: int, x1: int, y1: int, z1: int) -> None:
        self.fill(x0, y0, z0, x1, y1, z1, AIR)

    def hollow_shell(self) -> None:
        """Build a watertight 1-block shell enclosing the entire bounding box."""
        self.fill(0, 0, 0, self.sx - 1, 0, self.sz - 1, STONE)
        self.fill(0, self.sy - 1, 0, self.sx - 1, self.sy - 1, self.sz - 1, SHELL)
        for y in range(1, self.sy - 1):
            self.fill(0, y, 0, self.sx - 1, y, 0, STONE)
            self.fill(0, y, self.sz - 1, self.sx - 1, y, self.sz - 1, STONE)
            self.fill(0, y, 1, 0, y, self.sz - 2, STONE)
            self.fill(self.sx - 1, y, 1, self.sx - 1, y, self.sz - 2, STONE)
        for y in (1, self.sy - 2):
            self.fill(0, y, 0, self.sx - 1, y, 0, DARK)
            self.fill(0, y, self.sz - 1, self.sx - 1, y, self.sz - 1, DARK)
            self.fill(0, y, 1, 0, y, self.sz - 2, DARK)
            self.fill(self.sx - 1, y, 1, self.sx - 1, y, self.sz - 2, DARK)
        # Corner exterior shafts use SHELL so theme postRules weather outer corners cleanly.
        for cx in (0, self.sx - 1):
            for cz in (0, self.sz - 1):
                self.fill(cx, 0, cz, cx, self.sy - 1, cz, SHELL)

    def pavement(self, aisle_xs: tuple[int, ...] = (), aisle_zs: tuple[int, ...] = ()) -> None:
        """Floor pavement with dark aisle bands and keystones."""
        self.fill(0, 0, 0, self.sx - 1, 0, self.sz - 1, SHELL)
        if self.sx >= 3 and self.sz >= 3:
            self.fill(1, 0, 1, self.sx - 2, 0, self.sz - 2, STONE)
        for x in aisle_xs:
            self.fill(x, 0, 1, x, 0, self.sz - 2, DARK)
        for z in aisle_zs:
            self.fill(1, 0, z, self.sx - 2, 0, z, DARK)
        for x in aisle_xs:
            for z in aisle_zs:
                self.set(x, 0, z, KEY)
        cx, cz = self.sx // 2, self.sz // 2
        if 1 <= cx <= self.sx - 2 and 1 <= cz <= self.sz - 2:
            self.set(cx, 0, cz, KEY)

    def gothic_pier(
        self,
        x: int,
        z: int,
        *,
        y_base: int = 1,
        y_top: int = 5,
        shaft: str = PILLAR_WALL,
    ) -> None:
        """Gothic pier: dark plinth, slender wall/column shaft, chiseled capital, dark springer."""
        self.set(x, y_base, z, DARK)
        for y in range(y_base + 1, y_top - 1):
            self.set(x, y, z, shaft)
        if y_top - 1 > y_base:
            self.set(x, y_top - 1, z, KEY)
        self.set(x, y_top, z, DARK)

    def stair(
        self,
        x: int,
        y: int,
        z: int,
        block_id: str,
        facing: str,
        half: str = "bottom",
    ) -> None:
        self.set(x, y, z, block_id, facing=facing, half=half, shape="straight")

    def slab(self, x: int, y: int, z: int, block_id: str, slab_type: str = "top") -> None:
        self.set(x, y, z, block_id, type=slab_type)

    def hanging_lantern(
        self,
        x: int,
        y_lantern: int,
        z: int,
        *,
        y_ceiling: int = 6,
        block_id: str = SOUL_LANTERN,
    ) -> None:
        """Strictly vertical iron_chain (axis=y) from y_ceiling-1 down to hanging lantern."""
        for y in range(y_ceiling - 1, y_lantern, -1):
            self.set(x, y, z, CHAIN, axis="y")
        self.set(x, y_lantern, z, block_id, hanging="true")

    def doorway_3x3(self, face: str, center: int, *, y_floor: int = 0) -> None:
        """Carve a 3x3 doorway (y_floor+1..y_floor+3) framed by Gothic jambs and keystone."""
        if face in ("north", "south"):
            z = 0 if face == "north" else self.sz - 1
            self.clear(center - 1, y_floor + 1, z, center + 1, y_floor + 3, z)
            for dx in (-2, 2):
                x = center + dx
                if 0 <= x < self.sx:
                    self.fill(x, y_floor + 1, z, x, y_floor + 4, z, DARK)
                    self.set(x, y_floor + 3, z, KEY)
            if y_floor + 4 < self.sy - 1:
                self.set(center - 1, y_floor + 4, z, DARK)
                self.set(center, y_floor + 4, z, KEY)
                self.set(center + 1, y_floor + 4, z, DARK)
        elif face in ("west", "east"):
            x = 0 if face == "west" else self.sx - 1
            self.clear(x, y_floor + 1, center - 1, x, y_floor + 3, center + 1)
            for dz in (-2, 2):
                z = center + dz
                if 0 <= z < self.sz:
                    self.fill(x, y_floor + 1, z, x, y_floor + 4, z, DARK)
                    self.set(x, y_floor + 3, z, KEY)
            if y_floor + 4 < self.sy - 1:
                self.set(x, y_floor + 4, center - 1, DARK)
                self.set(x, y_floor + 4, center, KEY)
                self.set(x, y_floor + 4, center + 1, DARK)
        else:
            raise ValueError(f"Unknown doorway face: {face}")

    def jigsaw(
        self,
        x: int,
        y: int,
        z: int,
        *,
        orientation: str,
        name: str,
        target: str,
        pool: str,
        final_state: str = "minecraft:cobblestone",
        joint: str = "rollable",
    ) -> None:
        nbt: dict[str, Any] = {
            "components": {},
            "final_state": final_state,
            "id": "minecraft:jigsaw",
            "joint": joint,
            "name": name,
            "placement_priority": Int(0),
            "pool": pool,
            "selection_priority": Int(0),
            "target": target,
        }
        self.set(x, y, z, "minecraft:jigsaw", nbt=nbt, orientation=orientation)

    def chest(
        self,
        x: int,
        y: int,
        z: int,
        *,
        facing: str,
        loot_table: str,
        chest_type: str = "single",
    ) -> None:
        nbt: dict[str, Any] = {
            "LootTable": loot_table,
            "components": {},
            "id": "minecraft:chest",
        }
        self.set(
            x,
            y,
            z,
            "minecraft:chest",
            nbt=nbt,
            facing=facing,
            type=chest_type,
            waterlogged="false",
        )

    def furnace_like(self, x: int, y: int, z: int, block_id: str, *, facing: str) -> None:
        nbt: dict[str, Any] = {
            "Items": ListTag(TAG_COMPOUND, ()),
            "RecipesUsed": {},
            "components": {},
            "cooking_time_spent": Short(0),
            "cooking_total_time": Short(0),
            "id": block_id,
            "lit_time_remaining": Short(0),
            "lit_total_time": Short(0),
        }
        self.set(x, y, z, block_id, nbt=nbt, facing=facing, lit="false")

    def spawner(self, x: int, y: int, z: int, *, delay: int = 120) -> None:
        nbt: dict[str, Any] = {
            "Delay": Short(delay),
            "MaxNearbyEntities": Short(6),
            "MaxSpawnDelay": Short(800),
            "MinSpawnDelay": Short(200),
            "RequiredPlayerRange": Short(16),
            "SpawnCount": Short(4),
            "SpawnData": {"entity": {}},
            "SpawnPotentials": ListTag(TAG_COMPOUND, ()),
            "SpawnRange": Short(4),
            "components": {},
            "id": "minecraft:mob_spawner",
        }
        self.set(x, y, z, "minecraft:spawner", nbt=nbt)

    def trial_spawner(self, x: int, y: int, z: int, *, entity_id: str = "minecraft:pillager") -> None:
        potential = {
            "data": {"entity": {"id": entity_id}},
            "weight": Int(1),
        }
        nbt: dict[str, Any] = {
            "components": {},
            "id": "minecraft:trial_spawner",
            "normal_config": {"spawn_potentials": ListTag(TAG_COMPOUND, (potential,))},
            "ominous_config": {"spawn_potentials": ListTag(TAG_COMPOUND, (potential,))},
            "spawn_data": {"entity": {"id": entity_id}},
        }
        self.set(
            x,
            y,
            z,
            "minecraft:trial_spawner",
            nbt=nbt,
            ominous="false",
            trial_spawner_state="waiting_for_players",
        )

    def dispenser(
        self,
        x: int,
        y: int,
        z: int,
        *,
        facing: str = "up",
        loot_table: str,
    ) -> None:
        nbt: dict[str, Any] = {
            "LootTable": loot_table,
            "components": {},
            "id": "minecraft:dispenser",
        }
        self.set(x, y, z, "minecraft:dispenser", nbt=nbt, facing=facing, triggered="false")

    def enchanting_table(self, x: int, y: int, z: int) -> None:
        self.set(
            x,
            y,
            z,
            "minecraft:enchanting_table",
            nbt={"components": {}, "id": "minecraft:enchanting_table"},
        )

    def barrel(self, x: int, y: int, z: int, *, facing: str = "up") -> None:
        nbt: dict[str, Any] = {
            "Items": ListTag(TAG_COMPOUND, ()),
            "components": {},
            "id": "minecraft:barrel",
        }
        self.set(x, y, z, BARREL, nbt=nbt, facing=facing, open="false")

    def wall_sign(self, x: int, y: int, z: int, *, facing: str, lines: tuple[str, str, str, str]) -> None:
        nbt: dict[str, Any] = {
            "allow_op_features": Byte(1),
            "back_text": {
                "color": "black",
                "has_glowing_text": Byte(0),
                "messages": ListTag(TAG_STRING, ("", "", "", "")),
            },
            "components": {},
            "front_text": {
                "color": "black",
                "has_glowing_text": Byte(0),
                "messages": ListTag(TAG_STRING, lines),
            },
            "id": "minecraft:sign",
            "is_waxed": Byte(0),
        }
        self.set(x, y, z, "minecraft:oak_wall_sign", nbt=nbt, facing=facing, waterlogged="false")

    def bed(self, x_foot: int, y: int, z_foot: int, *, facing: str = "east") -> None:
        dx, dz = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}[facing]
        self.set(
            x_foot,
            y,
            z_foot,
            "minecraft:white_bed",
            facing=facing,
            occupied="false",
            part="foot",
        )
        self.set(
            x_foot + dx,
            y,
            z_foot + dz,
            "minecraft:white_bed",
            facing=facing,
            occupied="false",
            part="head",
        )

    def armor_stand(
        self,
        bx: int,
        by: int,
        bz: int,
        *,
        yaw: float = 180.0,
        uuid: tuple[int, int, int, int] = (1001, 2002, 3003, 4004),
    ) -> None:
        """Add an armor_stand entity for DungeonStructureVariantProvider to equip per tier."""
        self._check_bounds(bx, by, bz)
        self.entities.append(
            {
                "blockPos": ListTag(TAG_INT, (Int(bx), Int(by), Int(bz))),
                "nbt": {
                    "AbsorptionAmount": Float(0.0),
                    "Air": Short(300),
                    "Brain": {"memories": {}},
                    "DeathTime": Short(0),
                    "DisabledSlots": Int(0),
                    "FallFlying": Byte(0),
                    "Fire": Short(0),
                    "Health": Float(20.0),
                    "HurtByTimestamp": Int(0),
                    "HurtTime": Short(0),
                    "Invisible": Byte(0),
                    "Invulnerable": Byte(0),
                    "Motion": ListTag(TAG_DOUBLE, (Double(0.0), Double(0.0), Double(0.0))),
                    "NoBasePlate": Byte(0),
                    "OnGround": Byte(1),
                    "PortalCooldown": Int(0),
                    "Pos": ListTag(TAG_DOUBLE, (Double(bx + 0.5), Double(float(by)), Double(bz + 0.5))),
                    "Pose": {},
                    "Rotation": ListTag(TAG_FLOAT, (Float(yaw), Float(0.0))),
                    "ShowArms": Byte(0),
                    "Small": Byte(0),
                    "UUID": IntArray(uuid),
                    "attributes": ListTag(
                        TAG_COMPOUND,
                        ({"base": Double(0.7), "id": "minecraft:movement_speed"},),
                    ),
                    "current_impulse_context_reset_grace_time": Int(0),
                    "fall_distance": Double(0.0),
                    "id": "minecraft:armor_stand",
                },
                "pos": ListTag(TAG_DOUBLE, (Double(bx + 0.5), Double(float(by)), Double(bz + 0.5))),
            }
        )

    def auto_connect(self) -> None:
        """Compute clean horizontal connection states for iron bars, fences, and walls."""
        non_solid_connect = {
            AIR,
            LAVA,
            SOUL_LANTERN,
            LANTERN,
            SOUL_WALL_TORCH,
            CHAIN,
            "minecraft:stone_pressure_plate",
            "minecraft:pointed_dripstone",
            "minecraft:oak_wall_sign",
            "minecraft:chest",
            "minecraft:enchanting_table",
            "minecraft:anvil",
            "minecraft:grindstone",
            "minecraft:white_bed",
            CAULDRON,
        }

        def is_full_solid(bid: str | None) -> bool:
            if bid is None or bid in non_solid_connect:
                return False
            if bid.endswith("_stairs") or bid.endswith("_slab") or bid.endswith("_wall") or bid.endswith("_fence") or bid == IRON_BARS:
                return False
            return True

        dirs = (("north", 0, -1), ("south", 0, 1), ("east", 1, 0), ("west", -1, 0))
        dir_vec = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}
        opp_dir = {"north": "south", "south": "north", "east": "west", "west": "east"}
        cw_dir = {"north": "east", "east": "south", "south": "west", "west": "north"}
        ccw_dir = {"north": "west", "west": "south", "south": "east", "east": "north"}

        def can_take_stair_shape(half: str, facing: str, nx: int, ny: int, nz: int) -> bool:
            entry = self.blocks.get((nx, ny, nz))
            if entry is None or not entry[0].endswith("_stairs"):
                return True
            return entry[1].get("facing") != facing or entry[1].get("half") != half

        # ProceduralDungeon places templates with UPDATE_KNOWN_SHAPE (VariantSinglePoolElement.java:59),
        # so block connection and stair shape states must match vanilla rules in NBT.
        updated: dict[tuple[int, int, int], tuple[str, dict[str, str], dict[str, Any] | None]] = {}
        for (x, y, z), (bid, props, nbt) in self.blocks.items():
            if bid == IRON_BARS:
                new_props = dict(props)
                for dname, dx, dz in dirs:
                    nb = self.get(x + dx, y, z + dz)
                    # IronBarsBlock.java:93-95 connects to IronBarsBlock, BlockTags.WALLS, and solid faces.
                    new_props[dname] = (
                        "true"
                        if (nb is not None and (nb == IRON_BARS or nb.endswith("_wall") or is_full_solid(nb)))
                        else "false"
                    )
                updated[(x, y, z)] = (bid, dict(sorted(new_props.items())), nbt)
            elif bid.endswith("_fence"):
                new_props = dict(props)
                for dname, dx, dz in dirs:
                    nb = self.get(x + dx, y, z + dz)
                    new_props[dname] = "true" if (nb is not None and (nb.endswith("_fence") or is_full_solid(nb))) else "false"
                updated[(x, y, z)] = (bid, dict(sorted(new_props.items())), nbt)
            elif bid.endswith("_wall"):
                new_props = dict(props)
                above_entry = self.blocks.get((x, y + 1, z))
                above_bid = None if above_entry is None else above_entry[0]
                above_props = {} if above_entry is None else above_entry[1]
                # WallBlock.java:198,240-245 promotes arms to tall under full faces, bottom/double slabs, and bottom stairs.
                above_tall = above_bid is not None and (
                    above_bid.endswith("_wall")
                    or is_full_solid(above_bid)
                    or (above_bid.endswith("_slab") and above_props.get("type") in ("bottom", "double"))
                    or (above_bid.endswith("_stairs") and above_props.get("half") == "bottom")
                )
                for dname, dx, dz in dirs:
                    nb = self.get(x + dx, y, z + dz)
                    if nb is not None and (nb.endswith("_wall") or nb == IRON_BARS or is_full_solid(nb)):
                        new_props[dname] = "tall" if above_tall else "low"
                    else:
                        new_props[dname] = "none"
                straight_ns = new_props["north"] != "none" and new_props["south"] != "none" and new_props["east"] == "none" and new_props["west"] == "none"
                straight_ew = new_props["east"] != "none" and new_props["west"] != "none" and new_props["north"] == "none" and new_props["south"] == "none"
                new_props["up"] = "false" if (not above_tall and (straight_ns or straight_ew)) else "true"
                updated[(x, y, z)] = (bid, dict(sorted(new_props.items())), nbt)
            elif bid.endswith("_stairs"):
                facing = props["facing"]
                half = props["half"]
                fx, fz = dir_vec[facing]
                bx, bz = dir_vec[opp_dir[facing]]
                shape = "straight"
                front = self.blocks.get((x + fx, y, z + fz))
                if front is not None and front[0].endswith("_stairs") and front[1].get("half") == half:
                    ff = front[1]["facing"]
                    if ff in (cw_dir[facing], ccw_dir[facing]):
                        ox, oz = dir_vec[opp_dir[ff]]
                        if can_take_stair_shape(half, facing, x + ox, y, z + oz):
                            shape = "outer_left" if ff == ccw_dir[facing] else "outer_right"
                if shape == "straight":
                    back = self.blocks.get((x + bx, y, z + bz))
                    if back is not None and back[0].endswith("_stairs") and back[1].get("half") == half:
                        bf = back[1]["facing"]
                        if bf in (cw_dir[facing], ccw_dir[facing]):
                            sx, sz = dir_vec[bf]
                            if can_take_stair_shape(half, facing, x + sx, y, z + sz):
                                shape = "inner_left" if bf == ccw_dir[facing] else "inner_right"
                if shape != props.get("shape"):
                    new_props = dict(props)
                    new_props["shape"] = shape
                    updated[(x, y, z)] = (bid, dict(sorted(new_props.items())), nbt)
        self.blocks.update(updated)

    def to_nbt_dict(self) -> dict[str, Any]:
        self.auto_connect()
        palette_list: list[dict[str, Any]] = []
        palette_index: dict[tuple[str, tuple[tuple[str, str], ...]], int] = {}

        def get_state_idx(block_id: str, props: dict[str, str]) -> int:
            key = (block_id, tuple(sorted(props.items())))
            idx = palette_index.get(key)
            if idx is None:
                idx = len(palette_list)
                entry: dict[str, Any] = {"id": block_id}
                if props:
                    entry["properties"] = dict(sorted(props.items()))
                palette_list.append(entry)
                palette_index[key] = idx
            return idx

        block_entries: list[dict[str, Any]] = []
        for (x, y, z) in sorted(self.blocks.keys(), key=lambda p: (p[1], p[2], p[0])):
            block_id, props, nbt = self.blocks[(x, y, z)]
            entry: dict[str, Any] = {
                "pos": ListTag(TAG_INT, (Int(x), Int(y), Int(z))),
                "state": Int(get_state_idx(block_id, props)),
            }
            if nbt is not None:
                entry["nbt"] = nbt
            block_entries.append(entry)

        return {
            "DataVersion": Int(DATA_VERSION),
            "blocks": ListTag(TAG_COMPOUND, tuple(block_entries)),
            "entities": ListTag(TAG_COMPOUND, tuple(self.entities)),
            "palette": ListTag(TAG_COMPOUND, tuple(palette_list)),
            "size": ListTag(TAG_INT, (Int(self.sx), Int(self.sy), Int(self.sz))),
        }

    def to_bytes(self) -> bytes:
        return encode_nbt_gzip(self.to_nbt_dict())

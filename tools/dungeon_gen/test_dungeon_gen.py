"""Verification suite for all 21 ProceduralDungeon Gothic dungeon structures."""

from __future__ import annotations

import math
import unittest
from collections import Counter, deque
from pathlib import Path
from typing import Any

from .generate import STRUCTURE_DIR
from .nbt import DATA_VERSION, decode_nbt_gzip
from .structures import STRUCTURE_BUILDERS

# Exact jigsaw contract for all 21 structures (pos, orient, name, target, pool, final, joint).
EXPECTED_JIGSAWS: dict[str, list[tuple[tuple[int, int, int], str, str, str, str, str, str]]] = {
    "start.nbt": [
        ((0, 0, 6), "west_up", "minecraft:empty", "minecraft:start", "procedural_dungeon:dungeon/hallway", "minecraft:cobblestone", "rollable"),
        ((6, 0, 0), "north_up", "minecraft:empty", "minecraft:start", "procedural_dungeon:dungeon/hallway", "minecraft:cobblestone", "rollable"),
        ((6, 0, 6), "up_west", "minecraft:start", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
        ((6, 0, 12), "south_up", "minecraft:empty", "minecraft:start", "procedural_dungeon:dungeon/hallway", "minecraft:cobblestone", "rollable"),
        ((12, 0, 6), "east_up", "minecraft:empty", "minecraft:start", "procedural_dungeon:dungeon/hallway", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/small.nbt": [
        ((3, 0, 0), "north_up", "minecraft:start", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
        ((3, 0, 8), "up_north", "minecraft:empty", "minecraft:start", "procedural_dungeon:dungeon/hallway/trap", "minecraft:cobblestone", "aligned"),
        ((3, 0, 16), "south_up", "minecraft:empty", "minecraft:end", "procedural_dungeon:dungeon/hallway/end", "minecraft:cobblestone", "rollable"),
        ((6, 0, 4), "east_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
        ((6, 0, 12), "east_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/medium.nbt": [
        ((3, 0, 0), "north_up", "minecraft:start", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
        ((3, 0, 8), "up_north", "minecraft:empty", "minecraft:start", "procedural_dungeon:dungeon/hallway/trap", "minecraft:cobblestone", "aligned"),
        ((3, 0, 16), "up_north", "minecraft:empty", "minecraft:start", "procedural_dungeon:dungeon/hallway/trap", "minecraft:cobblestone", "aligned"),
        ((3, 0, 24), "south_up", "minecraft:empty", "minecraft:end", "procedural_dungeon:dungeon/hallway/end", "minecraft:cobblestone", "rollable"),
        ((6, 0, 4), "east_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
        ((6, 0, 12), "east_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
        ((6, 0, 20), "east_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/large.nbt": [
        ((3, 0, 0), "north_up", "minecraft:start", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
        ((3, 0, 8), "up_north", "minecraft:empty", "minecraft:start", "procedural_dungeon:dungeon/hallway/trap", "minecraft:cobblestone", "aligned"),
        ((3, 0, 16), "up_north", "minecraft:empty", "minecraft:start", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "aligned"),
        ((3, 0, 24), "up_north", "minecraft:empty", "minecraft:start", "procedural_dungeon:dungeon/hallway/trap", "minecraft:cobblestone", "aligned"),
        ((3, 0, 32), "south_up", "minecraft:empty", "minecraft:end", "procedural_dungeon:dungeon/hallway/end", "minecraft:cobblestone", "rollable"),
        ((6, 0, 4), "east_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
        ((6, 0, 12), "east_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
        ((6, 0, 20), "east_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
        ((6, 0, 28), "east_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/end/small.nbt": [
        ((0, 0, 4), "west_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
        ((4, 0, 0), "north_up", "minecraft:end", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
        ((4, 0, 8), "south_up", "minecraft:empty", "minecraft:loot", "procedural_dungeon:dungeon/hallway/loot", "minecraft:cobblestone", "rollable"),
        ((8, 0, 4), "east_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/end/medium.nbt": [
        ((0, 0, 6), "west_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
        ((6, 0, 0), "north_up", "minecraft:end", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
        ((6, 0, 12), "south_up", "minecraft:empty", "minecraft:loot", "procedural_dungeon:dungeon/hallway/loot", "minecraft:cobblestone", "rollable"),
        ((12, 0, 6), "east_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/end/large.nbt": [
        ((0, 0, 8), "west_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
        ((8, 0, 0), "north_up", "minecraft:end", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
        ((8, 0, 16), "south_up", "minecraft:empty", "minecraft:loot", "procedural_dungeon:dungeon/hallway/loot", "minecraft:cobblestone", "rollable"),
        ((16, 0, 8), "east_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/loot/small.nbt": [
        ((3, 0, 0), "north_up", "minecraft:loot", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/loot/medium.nbt": [
        ((4, 0, 0), "north_up", "minecraft:loot", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/loot/large.nbt": [
        ((5, 0, 0), "north_up", "minecraft:loot", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/room/armorsmith.nbt": [
        ((4, 0, 0), "north_up", "minecraft:room", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/room/enchanter.nbt": [
        ((4, 0, 0), "north_up", "minecraft:room", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/room/spawner_corridor.nbt": [
        ((4, 0, 0), "north_up", "minecraft:room", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/room/staircase_diagonal_down.nbt": [
        ((3, 0, 0), "north_up", "minecraft:hallway", "minecraft:empty", "procedural_dungeon:dungeon/hallway", "minecraft:cobblestone", "rollable"),
        ((3, 7, 10), "south_up", "minecraft:room", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/room/staircase_spiral_down.nbt": [
        ((0, 0, 3), "west_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
        ((3, 0, 0), "north_up", "minecraft:empty", "minecraft:room", "procedural_dungeon:dungeon/hallway/room", "minecraft:cobblestone", "rollable"),
        ((3, 0, 6), "south_up", "minecraft:hallway", "minecraft:empty", "procedural_dungeon:dungeon/hallway", "minecraft:cobblestone", "rollable"),
        ((6, 0, 3), "east_up", "minecraft:hallway", "minecraft:empty", "procedural_dungeon:dungeon/hallway", "minecraft:cobblestone", "rollable"),
        ((0, 7, 3), "west_up", "minecraft:room", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
        ((3, 7, 0), "north_up", "minecraft:room", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
        ((3, 7, 6), "south_up", "minecraft:room", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
        ((6, 7, 3), "east_up", "minecraft:room", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/room/toolsmith.nbt": [
        ((4, 0, 0), "north_up", "minecraft:room", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/room/weaponsmith.nbt": [
        ((4, 0, 0), "north_up", "minecraft:room", "minecraft:empty", "minecraft:empty", "minecraft:cobblestone", "rollable"),
    ],
    "hallway/trap/dripstone.nbt": [
        ((3, 1, 1), "down_north", "minecraft:start", "minecraft:empty", "minecraft:empty", "minecraft:air", "aligned"),
    ],
    "hallway/trap/lava.nbt": [
        ((3, 1, 1), "down_north", "minecraft:start", "minecraft:empty", "minecraft:empty", "minecraft:lava", "aligned"),
    ],
    "hallway/trap/negative_potions.nbt": [
        ((3, 1, 1), "down_north", "minecraft:start", "minecraft:empty", "minecraft:empty", "minecraft:stone_pressure_plate", "aligned"),
    ],
    "hallway/trap/spawners.nbt": [
        ((3, 1, 1), "down_north", "minecraft:start", "minecraft:empty", "minecraft:empty", "minecraft:air", "aligned"),
    ],
}

EXPECTED_SIZES: dict[str, list[int]] = {
    "start.nbt": [13, 7, 13],
    "hallway/small.nbt": [7, 7, 17],
    "hallway/medium.nbt": [7, 7, 25],
    "hallway/large.nbt": [7, 7, 33],
    "hallway/end/small.nbt": [9, 7, 9],
    "hallway/end/medium.nbt": [13, 7, 13],
    "hallway/end/large.nbt": [17, 7, 17],
    "hallway/loot/small.nbt": [7, 7, 7],
    "hallway/loot/medium.nbt": [9, 7, 9],
    "hallway/loot/large.nbt": [11, 7, 11],
    "hallway/room/armorsmith.nbt": [9, 7, 9],
    "hallway/room/enchanter.nbt": [9, 7, 9],
    "hallway/room/spawner_corridor.nbt": [9, 7, 18],
    "hallway/room/staircase_diagonal_down.nbt": [7, 14, 11],
    "hallway/room/staircase_spiral_down.nbt": [7, 14, 7],
    "hallway/room/toolsmith.nbt": [9, 7, 9],
    "hallway/room/weaponsmith.nbt": [9, 7, 9],
    "hallway/trap/dripstone.nbt": [7, 7, 3],
    "hallway/trap/lava.nbt": [7, 7, 3],
    "hallway/trap/negative_potions.nbt": [7, 7, 3],
    "hallway/trap/spawners.nbt": [7, 7, 3],
}

# Blocks guaranteed to be replaced across all 21 ProceduralDungeon themes by FusedDungeonProcessor.
THEME_MAPPED_BLOCKS = {
    "minecraft:cobblestone",
    "minecraft:stone_bricks",
    "minecraft:chiseled_stone_bricks",
    "minecraft:deepslate_bricks",
    "minecraft:cobblestone_stairs",
    "minecraft:stone_brick_stairs",
    "minecraft:mossy_stone_brick_stairs",
    "minecraft:deepslate_brick_stairs",
    "minecraft:cobblestone_slab",
    "minecraft:stone_slab",
    "minecraft:stone_brick_slab",
    "minecraft:mossy_stone_brick_slab",
    "minecraft:deepslate_tile_slab",
    "minecraft:cobblestone_wall",
    "minecraft:mossy_stone_brick_wall",
    "minecraft:cobbled_deepslate_wall",
}

# Blocks allowed across all themes without leaking foreign rock palettes.
ALLOWED_SHARED_BLOCKS = {
    "minecraft:air",
    "minecraft:jigsaw",
    "minecraft:anvil",
    "minecraft:barrel",
    "minecraft:blast_furnace",
    "minecraft:bookshelf",
    "minecraft:cartography_table",
    "minecraft:cauldron",
    "minecraft:chest",
    "minecraft:crafting_table",
    "minecraft:dark_oak_slab",
    "minecraft:dark_oak_stairs",
    "minecraft:dispenser",
    "minecraft:enchanting_table",
    "minecraft:fletching_table",
    "minecraft:furnace",
    "minecraft:gold_block",
    "minecraft:grindstone",
    "minecraft:iron_bars",
    "minecraft:iron_block",
    "minecraft:iron_chain",
    "minecraft:lantern",
    "minecraft:lapis_block",
    "minecraft:lava",
    "minecraft:loom",
    "minecraft:oak_fence",
    "minecraft:oak_log",
    "minecraft:oak_stairs",
    "minecraft:oak_wall_sign",
    "minecraft:pointed_dripstone",
    "minecraft:smithing_table",
    "minecraft:smoker",
    "minecraft:smooth_stone",
    "minecraft:soul_lantern",
    "minecraft:soul_wall_torch",
    "minecraft:spawner",
    "minecraft:spruce_fence",
    "minecraft:spruce_slab",
    "minecraft:spruce_stairs",
    "minecraft:stone_pressure_plate",
    "minecraft:trial_spawner",
    "minecraft:waxed_copper_block",
    "minecraft:white_bed",
}

INTERACTIVE_BLOCKS = {
    "minecraft:chest",
    "minecraft:barrel",
    "minecraft:furnace",
    "minecraft:blast_furnace",
    "minecraft:smoker",
    "minecraft:dispenser",
    "minecraft:crafting_table",
    "minecraft:smithing_table",
    "minecraft:cartography_table",
    "minecraft:loom",
    "minecraft:grindstone",
    "minecraft:anvil",
    "minecraft:enchanting_table",
}

UNWAXED_COPPER_IDS = {
    "minecraft:copper_block",
    "minecraft:exposed_copper",
    "minecraft:weathered_copper",
    "minecraft:oxidized_copper",
    "minecraft:cut_copper",
    "minecraft:exposed_cut_copper",
    "minecraft:weathered_cut_copper",
    "minecraft:oxidized_cut_copper",
    "minecraft:copper_bulb",
    "minecraft:copper_grate",
    "minecraft:chiseled_copper",
    "minecraft:copper_door",
    "minecraft:copper_trapdoor",
    "minecraft:lightning_rod",
}


def _decode_grid(path: Path) -> tuple[dict[str, Any], dict[tuple[int, int, int], tuple[str, dict[str, str], dict[str, Any] | None]]]:
    tag = decode_nbt_gzip(path.read_bytes())
    pal = tag["palette"]
    grid: dict[tuple[int, int, int], tuple[str, dict[str, str], dict[str, Any] | None]] = {}
    for block in tag["blocks"]:
        st = pal[block["state"]]
        grid[tuple(block["pos"])] = (st["id"], st.get("properties", {}), block.get("nbt"))
    return tag, grid


def _collision_top(bid: str, props: dict[str, str]) -> float:
    if bid in ("minecraft:air", "minecraft:soul_wall_torch", "minecraft:oak_wall_sign", "minecraft:stone_pressure_plate"):
        return 0.0
    if bid == "minecraft:white_bed":
        return 0.5625
    if bid.endswith("_slab") and props.get("type") == "bottom":
        return 0.5
    if bid in ("minecraft:lantern", "minecraft:soul_lantern"):
        return 0.5
    if bid == "minecraft:pointed_dripstone":
        return 0.5
    if bid == "minecraft:chest":
        return 0.875
    if bid == "minecraft:enchanting_table":
        return 0.75
    return 1.0


def _enterable(grid: dict[tuple[int, int, int], Any], pos: tuple[int, int, int]) -> bool:
    entry = grid.get(pos)
    if entry is None:
        return False
    bid, props, _ = entry
    if bid == "minecraft:lava":
        return False
    return _collision_top(bid, props) <= 0.6


def _standable(grid: dict[tuple[int, int, int], Any], pos: tuple[int, int, int]) -> bool:
    x, y, z = pos
    below = grid.get((x, y - 1, z))
    if below is None or below[0] == "minecraft:lava":
        return False
    if _collision_top(below[0], below[1]) <= 0.6:
        return False
    return _enterable(grid, (x, y, z)) and _enterable(grid, (x, y + 1, z))


def _is_full_solid_support(bid: str, props: dict[str, str]) -> bool:
    if bid in (
        "minecraft:air",
        "minecraft:lava",
        "minecraft:soul_lantern",
        "minecraft:lantern",
        "minecraft:soul_wall_torch",
        "minecraft:iron_chain",
        "minecraft:iron_bars",
        "minecraft:stone_pressure_plate",
        "minecraft:pointed_dripstone",
        "minecraft:oak_wall_sign",
        "minecraft:chest",
        "minecraft:white_bed",
    ):
        return False
    if bid.endswith("_stairs") or bid.endswith("_slab") or bid.endswith("_wall") or bid.endswith("_fence"):
        return False
    return True


class DungeonGenTest(unittest.TestCase):
    def test_exact_21_structures_match_generator_byte_for_byte(self) -> None:
        self.assertEqual(len(STRUCTURE_BUILDERS), 21)
        disk_files = sorted(str(p.relative_to(STRUCTURE_DIR)) for p in STRUCTURE_DIR.rglob("*.nbt"))
        self.assertEqual(disk_files, sorted(STRUCTURE_BUILDERS.keys()))
        for rel, fn in sorted(STRUCTURE_BUILDERS.items()):
            with self.subTest(structure=rel):
                expected = fn().to_bytes()
                actual = (STRUCTURE_DIR / rel).read_bytes()
                self.assertEqual(actual, expected, f"{rel} does not match deterministic generator output")

    def test_data_version_sizes_and_jigsaw_contracts(self) -> None:
        for rel, expected_jigsaws in sorted(EXPECTED_JIGSAWS.items()):
            with self.subTest(structure=rel):
                tag, grid = _decode_grid(STRUCTURE_DIR / rel)
                self.assertEqual(tag["DataVersion"], DATA_VERSION)
                self.assertEqual(tag["size"], EXPECTED_SIZES[rel])
                actual_jigsaws = []
                for pos, (bid, props, nbt) in sorted(grid.items()):
                    if bid == "minecraft:jigsaw":
                        assert nbt is not None
                        actual_jigsaws.append(
                            (
                                pos,
                                props.get("orientation"),
                                nbt.get("name"),
                                nbt.get("target"),
                                nbt.get("pool"),
                                nbt.get("final_state"),
                                nbt.get("joint"),
                            )
                        )
                self.assertEqual(sorted(actual_jigsaws), sorted(expected_jigsaws))

    def test_mc26_3_safety_and_theme_palette_cleanliness(self) -> None:
        allowed_all = THEME_MAPPED_BLOCKS | ALLOWED_SHARED_BLOCKS
        for rel in sorted(STRUCTURE_BUILDERS.keys()):
            with self.subTest(structure=rel):
                _, grid = _decode_grid(STRUCTURE_DIR / rel)
                for pos, (bid, _, _) in grid.items():
                    self.assertNotEqual(bid, "minecraft:bell", f"Forbidden bell at {pos}")
                    self.assertNotIn(bid, UNWAXED_COPPER_IDS, f"Unwaxed copper/lightning_rod {bid} at {pos}")
                    self.assertIn(bid, allowed_all, f"Block {bid} at {pos} is neither theme-mapped nor shared")

    def test_survival_support_and_liquid_containment(self) -> None:
        for rel in sorted(STRUCTURE_BUILDERS.keys()):
            with self.subTest(structure=rel):
                tag, grid = _decode_grid(STRUCTURE_DIR / rel)
                sx, sy, sz = tag["size"]
                for (x, y, z), (bid, props, _) in grid.items():
                    if bid in ("minecraft:lantern", "minecraft:soul_lantern"):
                        if props.get("hanging") == "true":
                            above = grid.get((x, y + 1, z))
                            self.assertIsNotNone(above, f"Hanging lantern at {(x,y,z)} has nothing above")
                            assert above is not None
                            ok = (
                                above[0] == "minecraft:iron_chain"
                                or above[0].endswith("_wall")
                                or (above[0].endswith("_slab") and above[1].get("type") in ("bottom", "double"))
                                or _is_full_solid_support(above[0], above[1])
                            )
                            self.assertTrue(ok, f"Hanging lantern at {(x,y,z)} unsupported by {above[0]}")
                        else:
                            below = grid.get((x, y - 1, z))
                            self.assertIsNotNone(below)
                            assert below is not None
                            self.assertTrue(_is_full_solid_support(below[0], below[1]))
                    elif bid == "minecraft:iron_chain":
                        self.assertEqual(props.get("axis"), "y", f"Non-vertical chain at {(x,y,z)}")
                    elif bid == "minecraft:soul_wall_torch":
                        dx, dz = {"north": (0, 1), "south": (0, -1), "east": (-1, 0), "west": (1, 0)}[props["facing"]]
                        back = grid.get((x + dx, y, z + dz))
                        self.assertIsNotNone(back)
                        assert back is not None
                        self.assertTrue(_is_full_solid_support(back[0], back[1]), f"Torch at {(x,y,z)} unsupported")
                    elif bid == "minecraft:oak_wall_sign":
                        dx, dz = {"north": (0, 1), "south": (0, -1), "east": (-1, 0), "west": (1, 0)}[props["facing"]]
                        back = grid.get((x + dx, y, z + dz))
                        self.assertIsNotNone(back)
                        assert back is not None
                        self.assertTrue(_is_full_solid_support(back[0], back[1]), f"Wall sign at {(x,y,z)} unsupported")
                    elif bid == "minecraft:pointed_dripstone":
                        dy = -1 if props["vertical_direction"] == "up" else 1
                        sup = grid.get((x, y + dy, z))
                        self.assertIsNotNone(sup)
                        assert sup is not None
                        ok = sup[0] == "minecraft:pointed_dripstone" or _is_full_solid_support(sup[0], sup[1])
                        self.assertTrue(ok, f"Dripstone at {(x,y,z)} unsupported by {sup[0]}")
                    elif bid == "minecraft:chest":
                        above = grid.get((x, y + 1, z))
                        if above is not None:
                            self.assertFalse(_is_full_solid_support(above[0], above[1]), f"Chest at {(x,y,z)} blocked above by {above[0]}")
                    elif bid == "minecraft:lava" and not rel.startswith("hallway/trap/"):
                        # Non-trap lava must be strictly enclosed on bottom and all 4 horizontal sides.
                        below = grid.get((x, y - 1, z))
                        self.assertIsNotNone(below)
                        assert below is not None
                        self.assertNotEqual(below[0], "minecraft:air")
                        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                            nb = grid.get((x + dx, y, z + dz))
                            self.assertIsNotNone(nb, f"Lava at {(x,y,z)} reaches boundary")
                            assert nb is not None
                            self.assertNotEqual(nb[0], "minecraft:air", f"Lava at {(x,y,z)} can spill to {(x+dx,y,z+dz)}")

    def test_doorway_alignment_walkability_and_interactive_reachability(self) -> None:
        for rel in sorted(STRUCTURE_BUILDERS.keys()):
            if rel.startswith("hallway/trap/"):
                continue
            with self.subTest(structure=rel):
                tag, grid = _decode_grid(STRUCTURE_DIR / rel)
                sx, sy, sz = tag["size"]
                # Verify every horizontal jigsaw has an open 3x3 doorway directly above it.
                ports: list[tuple[int, int, int]] = []
                for (jx, jy, jz), (bid, props, _) in grid.items():
                    if bid != "minecraft:jigsaw":
                        continue
                    orient = props["orientation"]
                    if orient.startswith(("north", "south", "east", "west")):
                        self.assertEqual(grid[(jx, jy + 1, jz)][0], "minecraft:air")
                        self.assertEqual(grid[(jx, jy + 2, jz)][0], "minecraft:air")
                        self.assertEqual(grid[(jx, jy + 3, jz)][0], "minecraft:air")
                        for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                            cand = (jx + dx, jy + 1, jz + dz)
                            if 0 <= cand[0] < sx and 0 <= cand[1] < sy and 0 <= cand[2] < sz and _standable(grid, cand):
                                ports.append(cand)
                self.assertTrue(ports, f"{rel} has no standable jigsaw ports")

                # BFS walkable area inside piece.
                seen = set(ports)
                q = deque(ports)
                while q:
                    x, y, z = q.popleft()
                    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        for dy in (-1, 0, 1):
                            nxt = (x + dx, y + dy, z + dz)
                            if nxt not in seen and _standable(grid, nxt):
                                seen.add(nxt)
                                q.append(nxt)

                # All same-level ports must be mutually reachable.
                port_ys = {p[1] for p in ports}
                if len(port_ys) == 1:
                    root = ports[0]
                    reach_from_root = {root}
                    q2 = deque([root])
                    while q2:
                        x, y, z = q2.popleft()
                        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                            for dy in (-1, 0, 1):
                                nxt = (x + dx, y + dy, z + dz)
                                if nxt not in reach_from_root and _standable(grid, nxt):
                                    reach_from_root.add(nxt)
                                    q2.append(nxt)
                    for p in ports:
                        self.assertIn(p, reach_from_root, f"{rel}: port {p} unreachable from {root}")

                # Check every interactive block has unobstructed line of sight <= 4.5 blocks from a walkable cell.
                for (bx, by, bz), (bid, _, _) in grid.items():
                    if bid not in INTERACTIVE_BLOCKS:
                        continue
                    tx, ty, tz = bx + 0.5, by + 0.5, bz + 0.5
                    ok = False
                    for sx0, sy0, sz0 in seen:
                        ex, ey, ez = sx0 + 0.5, sy0 + 1.62, sz0 + 0.5
                        dist = math.dist((ex, ey, ez), (tx, ty, tz))
                        if dist > 4.5:
                            continue
                        steps = max(1, int(dist / 0.2))
                        clear = True
                        for s in range(1, steps):
                            t = (s * 0.2) / dist
                            cx = math.floor(ex + (tx - ex) * t)
                            cy = math.floor(ey + (ty - ey) * t)
                            cz = math.floor(ez + (tz - ez) * t)
                            if (cx, cy, cz) == (bx, by, bz):
                                break
                            if not _enterable(grid, (cx, cy, cz)):
                                clear = False
                                break
                        if clear:
                            ok = True
                            break
                    self.assertTrue(ok, f"{rel}: interactive {bid} at {(bx, by, bz)} has no reachable sightline")

    def test_gameplay_entities_and_functional_counts(self) -> None:
        # start.nbt: shaft center clear, starter chests, bookshelves, bed, workstations.
        _, g = _decode_grid(STRUCTURE_DIR / "start.nbt")
        for y in range(1, 6):
            self.assertEqual(g[(6, y, 6)][0], "minecraft:air", "start_shaft center column must be open")
        c = Counter(bid for bid, _, _ in g.values())
        self.assertEqual(c["minecraft:chest"], 4)
        self.assertGreaterEqual(c["minecraft:bookshelf"], 5)
        self.assertEqual(c["minecraft:white_bed"], 2)
        self.assertEqual(c["minecraft:furnace"], 6)
        self.assertEqual(c["minecraft:blast_furnace"], 2)
        self.assertEqual(c["minecraft:smoker"], 2)
        self.assertEqual(c["minecraft:anvil"], 1)
        self.assertEqual(c["minecraft:grindstone"], 1)
        self.assertEqual(c["minecraft:smithing_table"], 1)

        # End chambers: exact spawner & chest counts.
        for rel, spawners, chests in (
            ("hallway/end/small.nbt", 2, 1),
            ("hallway/end/medium.nbt", 4, 2),
            ("hallway/end/large.nbt", 8, 4),
        ):
            _, g = _decode_grid(STRUCTURE_DIR / rel)
            c = Counter(bid for bid, _, _ in g.values())
            self.assertEqual(c["minecraft:spawner"], spawners, rel)
            self.assertEqual(c["minecraft:chest"], chests, rel)

        # Loot vaults: chests, mineral piles, and Easter-egg wall sign.
        _, g = _decode_grid(STRUCTURE_DIR / "hallway/loot/small.nbt")
        c = Counter(bid for bid, _, _ in g.values())
        self.assertEqual(c["minecraft:chest"], 1)
        self.assertGreater(c["minecraft:waxed_copper_block"], 15)

        _, g = _decode_grid(STRUCTURE_DIR / "hallway/loot/medium.nbt")
        c = Counter(bid for bid, _, _ in g.values())
        self.assertEqual(c["minecraft:chest"], 2)
        self.assertGreater(c["minecraft:iron_block"], 15)

        _, g = _decode_grid(STRUCTURE_DIR / "hallway/loot/large.nbt")
        c = Counter(bid for bid, _, _ in g.values())
        self.assertEqual(c["minecraft:chest"], 4)
        self.assertGreater(c["minecraft:gold_block"], 20)
        self.assertEqual(c["minecraft:oak_wall_sign"], 1)

        # Smith rooms: armor_stand entity + unique loot table + stations.
        for room in ("armorsmith", "toolsmith", "weaponsmith"):
            tag, g = _decode_grid(STRUCTURE_DIR / f"hallway/room/{room}.nbt")
            self.assertEqual(len(tag["entities"]), 1, room)
            self.assertEqual(tag["entities"][0]["nbt"]["id"], "minecraft:armor_stand")
            self.assertEqual(tag["entities"][0]["blockPos"], [3, 1, 7])
            loot_tables = [nbt.get("LootTable") for bid, _, nbt in g.values() if bid == "minecraft:chest" and nbt]
            self.assertEqual(loot_tables, [f"procedural_dungeon:{room}"])

        # Enchanter: enchanting_table + >=15 bookshelves + lapis pile + 2 chests.
        _, g = _decode_grid(STRUCTURE_DIR / "hallway/room/enchanter.nbt")
        c = Counter(bid for bid, _, _ in g.values())
        self.assertEqual(c["minecraft:enchanting_table"], 1)
        self.assertGreaterEqual(c["minecraft:bookshelf"], 15)
        self.assertGreaterEqual(c["minecraft:lapis_block"], 6)
        self.assertEqual(c["minecraft:chest"], 2)

        # Spawner corridor: 2 trial spawners.
        _, g = _decode_grid(STRUCTURE_DIR / "hallway/room/spawner_corridor.nbt")
        c = Counter(bid for bid, _, _ in g.values())
        self.assertEqual(c["minecraft:trial_spawner"], 2)

        # Traps: exact functional counts.
        _, g = _decode_grid(STRUCTURE_DIR / "hallway/trap/lava.nbt")
        c = Counter(bid for bid, _, _ in g.values())
        self.assertEqual(c["minecraft:lava"], 2)
        self.assertEqual(c["minecraft:smooth_stone"], 9)

        _, g = _decode_grid(STRUCTURE_DIR / "hallway/trap/negative_potions.nbt")
        c = Counter(bid for bid, _, _ in g.values())
        self.assertEqual(c["minecraft:dispenser"], 15)
        self.assertEqual(c["minecraft:stone_pressure_plate"], 14)

        _, g = _decode_grid(STRUCTURE_DIR / "hallway/trap/spawners.nbt")
        c = Counter(bid for bid, _, _ in g.values())
        self.assertEqual(c["minecraft:spawner"], 2)

        _, g = _decode_grid(STRUCTURE_DIR / "hallway/trap/dripstone.nbt")
        c = Counter(bid for bid, _, _ in g.values())
        self.assertGreaterEqual(c["minecraft:pointed_dripstone"], 20)

    def test_baked_connections_stair_shapes_and_waxed_copper_profiles(self) -> None:
        import json

        dirs = (("north", 0, -1), ("south", 0, 1), ("east", 1, 0), ("west", -1, 0))
        opp = {"north": "south", "south": "north", "east": "west", "west": "east"}
        for rel in sorted(STRUCTURE_BUILDERS.keys()):
            with self.subTest(structure=rel):
                _, g = _decode_grid(STRUCTURE_DIR / rel)
                for (x, y, z), (bid, props, _) in g.items():
                    if bid == "minecraft:iron_bars":
                        for dname, dx, dz in dirs:
                            nb = g.get((x + dx, y, z + dz))
                            if nb is not None and nb[0].endswith("_wall"):
                                self.assertEqual(
                                    props.get(dname),
                                    "true",
                                    f"{rel}: iron_bars at {(x, y, z)} missing {dname} connection to wall",
                                )
                                self.assertNotEqual(
                                    nb[1].get(opp[dname]),
                                    "none",
                                    f"{rel}: wall at {(x + dx, y, z + dz)} missing {opp[dname]} connection to iron_bars",
                                )

        _, loot_small = _decode_grid(STRUCTURE_DIR / "hallway/loot/small.nbt")
        self.assertEqual(loot_small[(1, 2, 2)][1]["north"], "true")

        _, armor = _decode_grid(STRUCTURE_DIR / "hallway/room/armorsmith.nbt")
        self.assertEqual(armor[(6, 2, 5)][1]["north"], "true")
        self.assertEqual(armor[(2, 2, 7)][1]["south"], "tall")
        self.assertEqual(armor[(4, 2, 7)][1]["south"], "tall")

        _, corridor = _decode_grid(STRUCTURE_DIR / "hallway/room/spawner_corridor.nbt")
        self.assertEqual(corridor[(2, 1, 16)][1]["shape"], "inner_left")
        self.assertEqual(corridor[(6, 1, 16)][1]["shape"], "inner_right")

        dungeon_proc_root = (
            STRUCTURE_DIR.parents[4]
            / "generated"
            / "data"
            / "procedural_dungeon"
            / "worldgen"
            / "processor_list"
            / "dungeon"
        )
        profile_root = dungeon_proc_root / "profile"
        for theme, expected_outputs in (
            ("cobblestone", {"minecraft:raw_copper_block", "minecraft:copper_ore", "minecraft:deepslate_copper_ore"}),
            ("nether_fortress", {"minecraft:raw_copper_block", "minecraft:nether_quartz_ore"}),
            ("end_stone", {"minecraft:raw_copper_block"}),
        ):
            profile_path = profile_root / theme / "tier_1" / "hallway" / "loot" / "small.json"
            data = json.loads(profile_path.read_text(encoding="utf-8"))
            outputs: set[str] = set()
            for proc in data["processors"]:
                for group in proc.get("pre_rule_groups", ()):
                    for rule in group:
                        if rule.get("input") == "minecraft:waxed_copper_block":
                            outputs.add(rule["output"])
            self.assertEqual(outputs, expected_outputs, f"{theme}: missing waxed_copper_block mineral rules")

        for proc_file in sorted(dungeon_proc_root.rglob("*.json")):
            text = proc_file.read_text(encoding="utf-8")
            self.assertNotIn(
                '"minecraft:copper_block"',
                text,
                f"{proc_file.relative_to(dungeon_proc_root)}: stale unwaxed copper_block input rule",
            )


if __name__ == "__main__":
    unittest.main()

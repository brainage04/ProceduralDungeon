"""The dungeon's structure files against the shared building rules (tools/mc-buildkit, docs/RULES.md there).

    python3 -m tools.dungeon_gen.builds [--all] [--write]

Exit status 1 when a changed piece breaks a rule more often than build_rules.json records. `--all` reads the unchanged pieces too, which a
new version of the rules needs. `--write` records the present counts.
"""

from __future__ import annotations

import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
KIT = HERE.parent / "mc-buildkit"
if not (KIT / "mc_buildkit").is_dir():
    raise SystemExit("tools/mc-buildkit is empty: run git submodule update --init tools/mc-buildkit")
sys.path.insert(0, str(KIT))

import mc_buildkit  # noqa: E402  found through the path set above
from mc_buildkit import load, record  # noqa: E402  found through the path set above

SOURCES = HERE.parents[1] / "common/src/main"
STRUCTURES = "data/procedural_dungeon/structure/dungeon"
RECORD = HERE / "build_rules.json"
UNPLACED = "hallway/room/staircase_diagonal_up"  # its jigsaws face into the piece, so no dungeon can join it (ThemeStairsGameTests)


def pieces() -> dict[str, Path]:
    found = {}
    for root in (SOURCES / "resources" / STRUCTURES, SOURCES / "generated" / STRUCTURES):
        found |= {p.relative_to(root).with_suffix("").as_posix(): p for p in root.rglob("*.nbt")}
    del found[UNPLACED]
    return dict(sorted(found.items()))


def findings(path: Path) -> list:
    out = []
    for grid in load.pieces(path):
        doors = [pos for pos, words in grid.markers if words and words[0] == "door"]
        out += mc_buildkit.run_all(grid, mc_buildkit.Ctx(archetype="dungeon", entrances=doors))
    return out


def main(argv: list[str]) -> int:
    worse, report = record.check(pieces(), RECORD, findings, write="--write" in argv, every="--all" in argv)
    print(*report, sep="\n")
    return 1 if worse else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))

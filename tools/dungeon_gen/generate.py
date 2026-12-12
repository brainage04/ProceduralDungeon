"""CLI entry point to regenerate or verify all 21 ProceduralDungeon structures."""

from __future__ import annotations

import argparse
from pathlib import Path

from .structures import STRUCTURE_BUILDERS

REPO_ROOT = Path(__file__).resolve().parents[2]
STRUCTURE_DIR = (
    REPO_ROOT
    / "common"
    / "src"
    / "main"
    / "resources"
    / "data"
    / "procedural_dungeon"
    / "structure"
    / "dungeon"
)


def generate_all(*, check: bool = False) -> list[str]:
    """Write all 21 structures (or verify byte-for-byte parity when check=True)."""
    mismatches: list[str] = []
    for rel_path, fn in sorted(STRUCTURE_BUILDERS.items()):
        builder = fn()
        payload = builder.to_bytes()
        out_path = STRUCTURE_DIR / rel_path
        if check:
            if not out_path.is_file() or out_path.read_bytes() != payload:
                mismatches.append(rel_path)
        else:
            out_path.parent.mkdir(parents=True, exist_ok=True)
            out_path.write_bytes(payload)
    return mismatches


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--check",
        action="store_true",
        help="Verify all 21 .nbt files match generator output without writing.",
    )
    args = parser.parse_args()
    mismatches = generate_all(check=args.check)
    if args.check:
        if mismatches:
            print(f"MISMATCH ({len(mismatches)}): {', '.join(mismatches)}")
            return 1
        print(f"OK: all {len(STRUCTURE_BUILDERS)} structures match byte-for-byte.")
        return 0
    print(f"Generated {len(STRUCTURE_BUILDERS)} Gothic dungeon structures in {STRUCTURE_DIR}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

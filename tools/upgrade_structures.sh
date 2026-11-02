#!/usr/bin/env bash
# Upgrades every structure template the mod ships
# (common/src/{main/resources,main/generated}/data/procedural_dungeon/structure/**.nbt) that is older than the game to
# the game's DataVersion, through the game's own structure datafixer, and proves the result: each template holds, tag
# for tag, what the game makes of the template at REV (default HEAD) read through the datafixer, so blocks, palettes,
# every block entity's and entity's complete NBT and any other key are unchanged (BundledStructureDataVersionTest).
# A template older than the game is datafixed on every read, and every room, corridor, stair and entrance of a dungeon
# is read from one; the datagen providers write the current form (StructureBuilder stamps the game's DataVersion), so
# this is for templates written some other way, for the generated ones committed before that, and for the next game
# version. Run it on a tree whose templates differ from REV only by that upgrade: the proof fails on any other change.
#
#   tools/upgrade_structures.sh [REV]
#
# Runs on this host (the templates are rewritten in this checkout), through heavy.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/.." && pwd)
cd "$root"
rev=${1:-HEAD}
templates=(common/src/main/resources/data/procedural_dungeon/structure
           common/src/main/generated/data/procedural_dungeon/structure)
baseline=$(mktemp -d)
trap 'rm -rf "$baseline"' EXIT
# The templates as committed at REV, at their repository paths: the proof reads these through the datafixer, as the
# game read them.
git archive "$rev" "${templates[@]}" | tar -x -C "$baseline"
test_class='com.github.brainage04.procedural_dungeon.structure.BundledStructureDataVersionTest'
# What the datafixer changed, then what was proven (the tests print, and their JUnit report keeps, the lines).
unit() {
    heavy --quick --mem 6G --label upgrade-structures --lock "$root/.gametest.lock" -- ./gradlew --no-daemon --console=plain --max-workers=2 \
        '-Dorg.gradle.jvmargs=-Xmx1g' :fabric:test "$@"
}
unit -Pstructure_upgrade=true --tests "$test_class.upgradeWhenAsked"
grep -ho 'STRUCTURE_[A-Z]* .*' "fabric/build/test-results/test/TEST-$test_class.xml" || true
unit "-Pstructure_baseline=$baseline" --tests "$test_class"
grep -ho 'STRUCTURE_[A-Z]* .*' "fabric/build/test-results/test/TEST-$test_class.xml" || true

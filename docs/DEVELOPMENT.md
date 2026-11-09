# Development

`./gradlew build` creates one production JAR per loader under `build/libs`; Fabric data generation and production GameTests remain available, and NeoForge GameTests run on a NeoForge server against the release JAR with `./gradlew :neoforge:runProductionServerGameTest`.

`./gradlew :fabric:runPlaytest` starts a Fabric development client for playtesting. It replaces the world `procedural_dungeon_playtest` with a fresh one, builds a dungeon of a random theme and tier, puts you in its start room in survival, and gives you gear for the tier: enchanted armour, sword, bow, pickaxe and axe, a shield, food, golden apples, torches, blocks, and a grindstone, anvil, books, and 30 levels for trying the salvage. `-PplaytestTheme=<theme>` and `-PplaytestTier=<1-5>` pick them instead, and `/playtest [theme] [tier]` builds another dungeon in the same world.

Run both loaders' server GameTests with `./gradlew runAllGameTests`. Client GameTests are disabled because the mod has no client fixtures. `./gradlew build` also runs the Fabric development GameTests, because Loom makes `check` depend on `:fabric:runGameTest`; `./gradlew build -x :fabric:runGameTest` builds and runs only the unit tests.

Every bundled structure template is stored at the game's own DataVersion (`common/src/main/generated` and `common/src/main/resources`), so loading one runs no structure datafixer. `BundledStructureDataVersionTest` (the `:fabric:test` lane) fails on a template that is older than the game, and `tools/upgrade_structures.sh [REV]` rewrites the old ones through the game's own datafixer and proves each upgraded file holds, tag for tag, what the game made of the old one. The datagen providers write the current form (a generated variant is datafixed from its source template), so regeneration does not need the tool; a template edited by hand does.

`./gradlew :fabric:publishAllPublicationsToLocalRepository` publishes the Fabric JAR to `build/local-repo` for mods that compile against the [public API](API.md).

Theme and tier specs (`themes.json`, `tiers.json`) are read from the jar. A development run started with `-Dprocedural_dungeon.source_specs=true` reads them from the nearest `common/src/main/resources/procedural_dungeon/` above its working directory instead, so spec edits apply without a rebuild.

## Test tiers

| Tier | When | Command |
|---|---|---|
| T0 unit | every build and push | `./gradlew build -x :fabric:runGameTest` |
| T1 merge gate | every merge into a next branch | T0, the strict check, and `./gradlew :fabric:runGameTest -Pgametest_tier=gate` |
| T2 batch full | nightly, and once before a batch is pushed | `./gradlew :fabric:runGameTest` |
| T3 release | release candidate | `./gradlew runAllGameTests` (Fabric development and production, NeoForge) |

The gate tier runs the tests listed in `fabric/src/gametest/resources/procedural_dungeon_gametest/gate-tests.txt` (every test that takes 3 s or less on its own, and every test with a red history) and fails when a listed test is not registered. Every test runs in T2 and T3.

The Fabric GameTest mod changes how its server runs the tests, never what a test checks (`GameTestBatching` and the mixins in `mixin/gametest`):

- Vanilla runs up to 50 tests of one test environment side by side; batches hold at most `gametest_batch_size` (8) tests instead, so a batch of dungeon builds no longer holds every other test minutes behind.
- The GameTest server writes region files without `DSYNC` (vanilla syncs every chunk write on it). The test world is deleted before every run, and the synced writes kept the server saving for 11 to 18 minutes after the last test. NeoForge's GameTest code does the same (`NeoForgeGameTestChunkWrites`): there the queued synced writes filled a 6 GiB heap.
- Once every test has run, the server of both loaders exits with vanilla's exit code (the number of failed required tests) without saving the test world (`GameTestExit`). The save checked nothing (an exception while saving is only logged), took minutes, and once ran NeoForge's 6 GiB heap out.

`gametest_heap` sets the heap of every server GameTest JVM of both loaders, and each of them exits non-zero at once if it runs out of heap (`-XX:+ExitOnOutOfMemoryError`) instead of collecting a full heap until the job is killed. Every run writes a JUnit report with every test's time to `<loader>/build/gametest-reports/<run>.xml`, and a run that ends without its report fails: the server writes it only once every test has run, and a server that stops early can still exit 0. `-Pgametest_batch_size=1` runs one test at a time, which is how a single test's cost is measured. All of these are Gradle properties in `gradle.properties`.

## Diagnostic commands

These commands need operator permission (level 2). Use a disposable world: they place structures, change force-loaded chunks, reload datapacks, or write structure files.

- `/testdungeonvariants` - places a grid of dungeon variants.
- `/benchmarkdungeons reload|preload|clearpreload|generation` - benchmarks resource reloads and generation, or manages the benchmark's force-loaded chunks.
- `/structuregallery build [spacing]` - places a gallery of structure templates.
- `/structuregallery save` - copies edited gallery structures back into source folders when run from a development checkout.
- `/dungeondebug jobs` - lists the staged builds of the current dimension with their state (running, failed, cancelled, complete), progress and failure reason; unreadable saved records are listed as failed.
- `/dungeondebug retry <job>` - runs a failed build again from the piece that failed (for example after fixing a missing template).
- `/dungeondebug cancel <job>` - stops a running build and releases its chunks; placed rooms stay.
- `/dungeondebug build <theme> <tier> <depth>` - like `/generatedungeon`, but the build's record is kept after it completes, for `verify`.
- `/dungeondebug saveprogress` / `savechunks` - write only the dimension's saved data (build records included), or only its chunks; used with `kill -9` to test crash recovery.
- `/dungeondebug verify` - checks every kept build: every placed (piece, chunk) part has its marker, no dungeon guardian or frame exists twice, and every planned lock is on a closed, locked door. Loads chunks synchronously; development only.

## Staged building and crash safety

- A build stores its layout once and a cursor. A new build's record is written to disk before it places anything (so a crash cannot leave a half-built dungeon that no build knows about); after that it is written with the level's normal saves.
- Each piece is pasted one chunk at a time; the chunk gets a `procedural_dungeon:placed` marker (a Fabric data attachment or NeoForge attachment) in the same step, so the chunk file holds the blocks and the marker together.
- After a clean stop a build resumes from its cursor; after a crash it walks every piece again and skips every part whose marker is present, so looted chests, opened doors, killed guardians and player edits are never undone. Guardians and puzzle frames carry `procedural_dungeon.job/piece/marker` tags and are never spawned twice.
- A chest's `LootTableSeed` is the level seed mixed with the chest's own position, not a draw from the piece's placement random: a piece pastes one chunk part at a time and each part restarts that random from the piece's seed, so a draw left two chests of one room with the same seed (and the same loot) whenever they landed in different parts. The position rule also makes a replayed dungeon roll the same loot again.
- Builds load chunks with Procedural Dungeon's own ticket (load only, never saved, shared between builds); at most 4 builds per dimension hold chunks at once, each keeping about 16 chunks ahead of its cursor.
- A chunk where players spent more than a minute while the build waited for it is left alone, which protects player builds from a delayed build.
- The time budget is half of what the last 20 ticks left of the tick-rate target, measured after Procedural Dungeon's own work, 2-20 ms, shared round-robin across dimensions and builds. API builds with a caller-driven budget are left to their caller.
- `/generatedungeon` and API plans compile their layout on a worldgen worker, as natural generation does, so they do not stall the tick. Because workers and the server thread read the same templates, a mixin makes each template palette's per-block cache a concurrent map (vanilla's `HashMap` threw `ConcurrentModificationException` and crashed the server).
- `placeSynchronously` (benchmarks, `/testdungeonvariants`) generates chunks on the server thread and is for operators only; the playtest uses the staged path.

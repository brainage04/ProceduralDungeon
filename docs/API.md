# Public API

Other server-side mods build dungeons through `com.github.brainage04.procedural_dungeon.api`. Everything outside that package (and `api.impl`, which is not API) can change without notice. `ProceduralDungeonApi.VERSION` is 2, and a change that breaks callers raises it. Procedural Dungeon alone implements `IDungeonPlan` and `IDungeonHandle`: they may gain methods in a compatible change, so callers must not implement them (`IDungeonListener` is the caller's to implement and keeps default methods).

## Depending on Procedural Dungeon

Procedural Dungeon stays a standalone mod; an integrating mod treats it as an optional dependency.

1. Publish the Fabric JAR from a Procedural Dungeon checkout next to yours: `./gradlew :fabric:publishAllPublicationsToLocalRepository`. It writes `io.github.brainage04.procedural_dungeon:procedural_dungeon-fabric:<mod_version>` to `build/local-repo`, with a POM that lists no dependencies.
2. In your mod, find it with the workspace-dependencies plugin and compile against it only:

   ```gradle
   workspaceDependencies {
       siblingMaven("ProceduralDungeon") {
           coordinate.set("io.github.brainage04.procedural_dungeon:procedural_dungeon-fabric:1.0.0")
       }
   }
   dependencies {
       compileOnly "io.github.brainage04.procedural_dungeon:procedural_dungeon-fabric:1.0.0"
   }
   ```

3. Declare it optional: `"suggests": {"procedural_dungeon": "*"}` in `fabric.mod.json`, or a `type="optional"` dependency in `neoforge.mods.toml`.
4. Keep every class that names a Procedural Dungeon type in one package, and load it only when the mod is present (`FabricLoader.getInstance().isModLoaded("procedural_dungeon")`, or `ModList.get().isLoaded(...)` on NeoForge).

## Planning and building

```java
DungeonRequest request = new DungeonRequest("cobblestone", 3, 6, matchSeed, false);
ProceduralDungeonApi.plan(server, request).thenAccept(plan -> plan.ifPresent(compiled -> {
    IDungeonHandle dungeon = ProceduralDungeonApi.build(
            level, compiled, origin, new BuildOptions(true, 1.5, false));
    // Each tick, from your own budget:
    long used = dungeon.advance(4_000_000L);
}));
```

- `plan(server, request)` resolves the theme's pool on the server thread and compiles on a worldgen worker, as natural generation does. The future completes on the server thread. It is empty when no layout fits (try another seed): a request without a room target tries three more seeds derived from its own, in a fixed order, before it is empty, so the plan still depends on the request alone and a seed that fits is planned as it always was (on 2,000 seeds a floor's plan fails 0 times at every tier, 38 times at tier 5 and depth 20 before the rooms grew and 112 without the retry). It throws `IllegalArgumentException` for an unknown theme, a tier below `MIN_TIER` (1) or a depth outside `MIN_DEPTH`-`MAX_DEPTH` (1-20). `ProceduralDungeonApi.themes()` lists every theme name it accepts, in a stable order. `ProceduralDungeonApi.flooded(theme)` says whether the theme's rooms are filled with water (false for a name it does not know). `ProceduralDungeonApi.themeGround(theme)` gives the block a theme's floor is made of (its shape fallback, such as `minecraft:netherrack` for `nether_wastes`), so a caller that carves a dungeon into a world of its own can hold that theme's rock around the floor instead of its own. It is empty for an unknown theme or one that declares no shapes. A handle's `startRoom()` gives the start piece's box, for a caller that has to tell leaving the entrance room from moving inside it.
- A tier has no top. A tier above `MAX_BUILT_TIER` (5) is built from tier 5's rooms, loot tables and branching (`builtTier(tier)`), accepts any room target (`maxRooms(tier)` is `Integer.MAX_VALUE`; a larger target is met by fewer seeds: at tier 30, 30 of 48 seeds met 200, 19 met 300, 6 met 1,000 and 1 met 3,000), and fights at its own tier: its spawners carry it in their spawn data, its guardians in their tier tag (with that tier's health and tier 5's gear) and its puzzle rooms wake at it. Its boss chests carry it in their loot table key (`boss_room/<theme>/tier_8`), which no stored table has: looking the key up gives tier 5's boss table, which rolls the same stacks as tier 5's for a seed but makes its relic at strength 5 + (tier - 5) / 2 and its Victor's Feast with buffs of 30 + 15 × tier seconds, both named for the tier. A data pack table under such a key is used as it is. Natural dungeons and `/generatedungeon` stay at tiers 1-5.
- A plan depends only on the request. The same request always gives the same layout, and one plan can be built any number of times: each build is the same dungeon moved to its origin. `plan.bounds()` is relative to the origin.
- A compiled layout has no dead end. A plain corridor or staircase is kept only when it leads on, through more of them, to a room, a hallway-end nook, a spawner corridor or the start; a trap goes with its corridor. When the dungeon is placed, every horizontal doorway of a piece that no other piece is joined to is filled with the theme's rock (`themeGround`), and a corridor is filled beyond its outermost joined doorways at either end, so the walls a player meets are the theme's and no corridor runs on past its last way out. `totalPieces()` counts only the kept pieces.
- A request may carry a room target, the sixth `DungeonRequest` component (`new DungeonRequest("cobblestone", 1, ProceduralDungeonApi.MAX_DEPTH, seed, false, 12)`; the five-argument constructor means none). A room is a piece a player walks into: a loot room, a smith or the enchanter, a miniboss, puzzle or phantom roost room, the boss room or the boss key vault; the start, corridors, hallway ends, traps, stairs and spawner corridors are not. A target runs from `MIN_ROOMS` (3) to the tier's `maxRooms(tier)`: 30 at tier 1, 50 at tier 2, 80 at tier 3, 100 (`MAX_ROOMS`) at tiers 4 and 5, and no top past tier 5 (owner, 16 Nov 2026: no caps on floors). A deep target past 100 widens the spread and the depth the layout may grow to by the square root of the target over 100 (`roomScale`); the height stays the tier's; at `MAX_DEPTH` about 75-87% of seeds meet their tier's cap (measured on 20 seeds for each theme, and fewer for a larger deep target: 76% at tier 1, 75% at tier 2, 77% at tier 3, 87% at tiers 4 and 5, 80% over all five; the bigger boss and miniboss rooms of the guardian fights cost the 83-90% this used to say). The plan holds exactly that many rooms, boss room and key vault included, or the future is empty: a seed that misses the target logs the rooms it stopped at, and the caller retries with another seed. A targeted plan grows with tier 5's branching whatever its tier, so the target sets its size and the tier its loot and difficulty; `depth` still bounds it, so pass `MAX_DEPTH` (tier 5 never holds 20 rooms at depth 1). `plan.rooms()` counts any plan's rooms, and a target outside the tier's range throws `IllegalArgumentException`.
- `origin` is the start room's entrance socket, or with `surfaceEntrance` the foot of the entrance shaft, which belongs at the surface. `build` throws when any part of the moved dungeon would exceed the level's height or the horizontal world limits (−30,000,000 through 29,999,999).
- A build has its own id, its own chunk tickets (non-persistent, released when it finishes or is cancelled) and its own lock records. Pieces are placed once their chunks are loaded.

`BuildOptions`:

| Option | Meaning |
|---|---|
| `callerDrivesBudget` | Procedural Dungeon's tick never places this build; call `advance(budgetNanos)` yourself. Lets one budget cover every arena. |
| `guardianHealthScale` | Multiplies the boss and miniboss guardians' maximum health when they spawn, for example by player count. |
| `persistent` | The build survives a restart and resumes. Use `false` in worlds you throw away. |

`BuildOptions.DEFAULT` is Procedural Dungeon's own budget, tier health and persistence.

## Following a build

`IDungeonHandle` is a live view: `state()` (`RUNNING`, `FAILED`, `CANCELLED`, `COMPLETE`), `placedPieces()`, `totalPieces()`, `failure()`, `bounds()`, `startSpawn()` (standing room in the start room once the build is complete) and `bossDoor()`. `ProceduralDungeonApi.handle(level, id)` finds a build again, also after a restart for persistent builds. Once `forget` or `reset` drops a build, its old handle throws `IllegalStateException` from everything but `id()` and `level()`.

`ProceduralDungeonApi.listen(listener)` adds an `IDungeonListener`. Every method is a no-op by default and runs on the server thread right after the change:

| Event | When |
|---|---|
| `progressed(dungeon, placed, total)` | a piece was placed |
| `completed(dungeon)` | every piece is placed; after a crash the build re-checks its pieces and this can fire again |
| `failed(dungeon, reason)` | a piece could not be placed and the build stopped |
| `cancelled(dungeon)` | `cancel()` stopped the build |
| `guardianSpawned(dungeon, mob, boss)` | a boss or miniboss spawned, after the health scale |
| `guardianKilled(dungeon, mob, killer, boss)` | a guardian died; `killer` is the credited player or null |
| `unlocked(dungeon, player, key, pos)` | a key opened a door or chest (`key` is `rusted_key`, `miniboss_key` or `boss_key`) |
| `puzzleSolved(dungeon, chest)` | a solved puzzle room's chest was opened |
| `keyDestroyed(dungeon, key)` | a key was destroyed (lava, the void, despawning) |

Only API builds raise events; natural and `/generatedungeon` dungeons raise none. A listener that throws is logged and the others still run.

A boss also gets a boss bar with its name and health, which only the players standing in its room see: it appears on entry, follows the boss's health, and goes when the player leaves, when the boss dies, or when the build is forgotten. Nothing needs registering for it.

## Stopping, reusing and cleaning up

- `dungeon.cancel()` stops placing and releases the build's tickets. Placed blocks, locks and guardians stay.
- `ProceduralDungeonApi.forget(level, box)` drops everything Procedural Dungeon keeps inside the box: builds, placement markers, lock, puzzle and key records, and its tagged entities in loaded chunks, which is every guardian, puzzle frame and mob one of its spawners made, at any tier. Blocks stay, so clear or reuse the area afterwards.
- `ProceduralDungeonApi.reset(dungeon)` builds the same plan in the same place again under a new id with the same options: it forgets the old bounds and re-places every piece, which refills chests, relocks doors and respawns guardians. It costs a placement pass, not a compile.

For an arena in a shared dimension, also clear the area's blocks, items, arrows and XP orbs, and its scheduled block and fluid ticks (`level.getBlockTicks().clearArea(box)`, `level.getFluidTicks().clearArea(box)`). A dimension that is deleted after each match needs none of this.

## Switches

| Switch | Default | Effect |
|---|---|---|
| `/gamerule procedural_dungeon:natural_generation` | `true` | Dungeons start in newly generated chunks, and `/locate` finds them. Chunks that already hold a dungeon start keep it. |
| `/gamerule procedural_dungeon:grindstone_salvage` | `true` | A grindstone turns an enchanted item and a book into an enchanted book, and a relic into Relic Essence. |
| `/gamerule procedural_dungeon:guardian_name_tags` | `false` | Boss and miniboss guardians carry an always-visible name tag, which every client draws from 64 blocks away, through walls. Off, a guardian keeps its custom name, so death messages still name it, but shows no tag; read when a guardian spawns, like its health. |
| `ProceduralDungeonApi.naturalGeneration(Predicate<ResourceKey<Level>>)` | every dimension | Natural generation only in the dimensions the predicate accepts, on top of the game rule. It runs on worldgen threads, so it must be thread-safe. |
| `ProceduralDungeonApi.globalMechanics(Predicate<ServerLevel>)` | every level | Grindstone salvage, the anvil's over-max levels and Relic Essence, and Soulbound apply only in the accepted levels. |
| `ProceduralDungeonApi.eliteLoot(BiFunction<ServerLevel, ResourceKey<LootTable>, ResourceKey<LootTable>>)` | the proposed table | The loot table an elite mob rolls for its extra drop. It is offered `procedural_dungeon:hallway_loot/<theme>/tier_<n>` and returns the table to roll; one that does not exist rolls nothing. At most three kills per spawner pay the roll, whatever the table. |

The predicates can be set before or after the server starts, and the last call wins. The other dungeon enchantments act only through items that come from dungeon loot, so they are not switched.

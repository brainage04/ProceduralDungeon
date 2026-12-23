# Finding dungeons

Dungeons generate naturally in the Overworld, the Nether, and the End, and are built in the background, a few pieces per tick within a small time budget, so world generation stays smooth. Building survives restarts and crashes: a dungeon that was interrupted carries on where it stopped and never places a room twice.

- **Overworld and End:** a ruined surface entrance (ruined archway, sunken courtyard, or ritual descent) marks the spot. A scaffolding column runs down its shaft into the dungeon's start room. In the End, dungeons only generate on solid ground on the outer islands (the End highlands and midlands, like End cities), never on the central dragon island.
- **Nether:** dungeons are buried in the most solid terrain between y=24 and y=104 and have no surface entrance.

Higher tiers are rarer, larger, and more dangerous.

# Progression

- **Boss room (guaranteed):** every dungeon has one boss room at the far end of its deepest route, behind an iron door in a reinforced deepslate frame. The door only opens with the dungeon's **Boss Key**, which waits in a chest in the **boss key vault**, a small side room on another socket of the layout. Inside the boss room are the boss and two boss loot chests, which stay locked until the boss is dead.
- **Miniboss rooms (optional):** miniboss rooms appear randomly in place of ordinary rooms. Each one is guarded by a miniboss, holds one miniboss loot chest that stays locked until the miniboss is dead, and sits behind an iron door that opens with a **Miniboss Key**. The key for each miniboss room is hidden in one of the dungeon's ordinary loot chests.
- **Rusted Keys:** a few end-room chests are locked and need a **Rusted Key**, which is hidden in another loot chest of the same dungeon.

Keys are trial keys (the Boss Key is an ominous trial key) with their own name and a hidden tag, so renaming an ordinary trial key does not make a dungeon key, and dungeon keys do not open trial chamber vaults. Keys are used up when they open a lock. Locked chests and doors cannot be broken or blown up until they are unlocked, hoppers cannot empty them, a chest placed beside a locked chest does not open it, and the chests holding keys are also protected from explosions. A lock that refuses a player says why once per click, however often they click it, knocks once, and a key that opens one clunks.

Boss and miniboss rooms are protected whole while their door is locked or their guardian lives: players cannot mine any block of the room, explosions and outside pistons cannot break or move it, and outside fluids cannot flow in. A locked door stays standing even if the block under it goes. Puzzle rooms with a locked chest are protected the same way until the solved chest is opened. Everywhere else, survival play is unchanged.

Each dungeon has exactly one valid Boss Key. If it is destroyed (burnt, blown up, dropped into the void, left to despawn, cleared with `/clear` or deleted in creative), a new Boss Key appears in the vault chest and the old one stops working, even if a copy of it turns up later. A key in a chest or an offline player's inventory is never replaced. The details are in the [README](../README.md#the-boss-key).

Redstone cannot open a locked boss or miniboss door. Once unlocked, the door responds to redstone normally.

The boss and miniboss are placeholders for now:

| Guardian | Mob | Health | Gear |
|---|---|---|---|
| Dungeon Warden (boss) | Wither skeleton | 60 + 40 per tier | Tier sword and full tier armour |
| Dungeon Sentinel (miniboss) | Vindicator | 30 + 15 per tier | Tier sword |

Vanilla stops a mob's maximum health at 1,024. A guardian, or a mob past tier 5, whose scaling asks for more reads 1,024 and loses health in proportion: a boss meant to have 2,048 health loses half of each hit, so it takes as many hits as its full health and its health bar still shows the share it has left. Vanilla also stops the armour attribute at 30 and stops counting armour against a hit at 20 points, where a hit keeps a fifth of its damage. A mob past tier 5 counts all the armour it asked for, and past 20 points a hit keeps 1/(armour - 15) of its damage: the curve that meets vanilla's at 20 points and falls as fast there, then ever slower, so more armour always helps and the share never reaches 0. Health is a float, so from about tier 160,000 a zombie's armour cuts a 10-damage hit below what its 1,024 health can show, and the hit changes nothing. Only hits that armour reduces in vanilla are cut this way; magic, fire, a fall and the like keep their full damage. Tiers 1-5 keep vanilla's armour exactly.

A guardian's own reach is short, so a party that keeps its distance would never be in danger. Three hits that land while the attacker stands outside its reach, within five seconds, make it answer, at most once every five seconds: the boss fires a soul shockwave that reaches five blocks for 2 plus its tier in damage, and the miniboss charges with Speed and a leap.

The shockwave pushes every player it hits away from the boss, and it reaches five blocks from the boss's body, so a player who hits from further than about five and a half blocks (with a bow, say) is never answered, because the shockwave stops short of that distance. The miniboss keeps its answer, and the hits it has counted, while it has no target to charge at.

A guardian worn down to half its health enrages: it moves 30% faster, hits for up to two more, and answers a party outside its reach twice as often, so a fight that drags on gets more dangerous instead of turning into a grind. The extra damage stops where one hit would take 19 on Hard from a player at full health with no armour (a tier-5 miniboss already hits for 18 there, so it gains under one), and the enrage is saved with the guardian: one that is saved and loaded is still enraged.

A boss room's boss shows a boss bar with its name and health to the players standing in that room, so a player learns who the boss is on entering without the room being advertised from outside: the bar appears on entry and goes when the player leaves, when the boss dies, or when the dungeon's records go.

A guardian keeps its custom name, so death messages still name it, but it carries no always-visible name tag: a name tag is drawn from 64 blocks away, through walls, which would give the boss room away before it was entered. `/gamerule procedural_dungeon:guardian_name_tags true` puts the tags back for a dungeon where that does not matter. The rule is read when a guardian spawns, like its health.

# Structures

Hallways branch from the start room in three lengths:
- Small: 2 hallway rooms + 1 hallway end room
- Medium: 3 hallway rooms + 1 hallway end room
- Large: 4 hallway rooms + 1 hallway end room

Hallway rooms:
- Toolsmith, Armorsmith, and Weaponsmith (armour stands and a chest of tier equipment)
- Enchanter
- Spawner Corridor (2 Pillager Trial Spawners that reward tiered dungeon loot, with better rewards when ominous)
- Spiral Staircases (up and down; branch into 2 hallways and 2 hallway rooms)
- Diagonal Staircases (up and down; end with a hallway)
- Miniboss Room (see [Progression](#progression))
- Phantom Roost (`end_city` theme, tiers 4 and 5): a hall 22 blocks high with two phantom spawners on low plinths at its far end. They release the tier's spawn count of phantoms each cycle (4 at tier 4, 5 at tier 5) up to the room's mob cap, and a player can walk up to them and break them.
- Puzzle Rooms (see below)

Hallway traps (varies by theme):
- Dripstone
- Negative Potions
- Spawners

Hallway end rooms, which branch into 2 hallway rooms and 1 hallway loot room:
- Small: 2 monster spawners
- Medium: 4 monster spawners
- Large: 8 monster spawners

Spawner mobs depend on the theme, and a deeper floor rolls a wider pool of them: every tier spawns the
theme's own mobs, tier 3 adds the theme's veteran (a husk among the cobblestone undead, a witch in the
stronghold) at a low weight, and tier 4 adds its heavyweight (a blaze in the nether fortress, a piglin
brute in the bastion). Some themes also bring in mob types their shallow floors never show, each from
its own tier:

| Theme | Mob (from tier) |
|---|---|
| Stronghold | vindicator (2), evoker (4) |
| Cobblestone | vindicator (3), skeleton horseman (4), evoker (5) |
| Copper | breeze (3) |
| End Stone | breeze (3) |
| Dripstone | breeze (4) |
| Crimson Forest | hoglin (2), zoglin (5) |
| Bastion | hoglin (3), zoglin (5) |
| Sculk | creaking (4) |
| End City | phantom (4) |
| Ocean Ruin | drowned with a trident (3) |
| Soul Sand Valley | skeleton horseman (4) |
| Frozen | stray riding a spider (4) |

These mobs are vanilla's own: an evoker summons its vexes and drops its totem, a hoglin does not spawn
on a nether wart block, and a creaking from a spawner has no heart, so ordinary hits kill it. A rider
gets its own vanilla gear (a skeleton or stray holds its bow) and the tier's armour and speed, and the
trident drowned keeps the rest of its vanilla gear. The pool
is a weighted roll, so the theme's signature mob still dominates. A
deeper floor's mobs also show it in their gear and movement: from tier 3 the undead wear one more
armour and move 3% faster, from tier 4 two more armour and 6% faster, and from tier 4 about one
skeleton or spider in ten spawns with Speed and, from tier 5, one zombie or blaze in ten with
Strength. The vexes a dungeon evoker summons take its floor's mark too: the undead's armour for the
tier, from tier 5 a one in ten chance of Strength, and a life a quarter longer per tier above 3
(vanilla's 30 to 119 seconds becomes 37 to 149 on tier 4 and 45 to 179 on tier 5). Past tier 5
every value keeps growing by the same step each tier, with no top (owner, 16 Nov 2026). Only
vanilla's own limits stop them:

| Past tier 5 | Tier 6 | Tier 10 | Tier 20 | Tier 50 | Vanilla's limit |
|---|---|---|---|---|---|
| Undead and vex armour mark | 3 | 7 | 17 | 47 | vanilla counts 20 at most against a hit; past it a hit keeps 1/(armour - 15) |
| Health and damage dealt | +26% | +66% | +166% | +727% | maximum health 1,024; the rest lowers the damage taken |
| Undead walk speed | +8.8% | +20% | +48% | +132% | movement speed 1,024 (a zombie at about tier 159,000) |
| Chase speed (every melee mob) | x1.04 | x1.19 | x1.56 | x2.69 | |
| Jump strength | +0.03 | +0.15 | +0.45 | +1.35 | 32 (a zombie at tier 1058) |
| Step height | 0.74 | 1.28 | 2.63 | 6.68 | 10 (tier 75) |
| Attack rate (melee swing, bow, potion, blaze volley, brute swing) | x1.05 | x1.25 | x1.75 | x3.25 | twice vanilla's rate (a 20-tick swing every 10 ticks, the hurt window); the rest multiplies damage (x1.63 at tier 50) |
| Share of zombies and blazes with Strength, skeletons and spiders with Speed | 15% | 35% | 85% | 100% | every mob, from tier 23 |
| Strength level | I | II | IV | X | 256 (tier 1280) |
| Elites | 1 in 10 | 1 in 6 | every mob | every mob | every mob, from tier 15 |
| Spawner mobs per spawn, room cap, area cap | 6, 19, 21 | 10, 27, 29 | 20, 47, 49 | 30, 67, 69 | 32,767 (spawners store shorts); the counts stop at tier 30, where the crowd's tick cost is measured, and every tier past it scales strength instead |
| Spawner delay (ticks) | 86-171 | 68-135 | 22-45 | none | none, from tier 25: a spawner spawns on every tick its caps allow |
| Champion cooldown (ticks) | 55 | 35 | none | none | none from tier 17; past it each tier adds a quarter of the champion's hit (x2 at tier 21, x9.25 at tier 50), on the hit itself, past vanilla's 2,048 attack damage; the grasping champion's pull lands the extra share as a hit |
| Elite loot rolls | 2 | 4 | 9 | 24 | |

Strength's level is the tier over 5: none below tier 5, I at 5, II at 10, III at 15. A deep spawner's activation range keeps tier 4's step to tier 5 (4 blocks a tier); its spawn range, spawn count and mob caps stop at tier 30 with the other counts, since vanilla scans the spawn range's box for every mob it places.

From tier 3, one spawner mob in twelve is an elite: a champion of its theme with half again the health, two more armour, knockback resistance of 0.1 per tier and one of three kinds. It pays out twice the experience, and a player's kill also rolls one extra hallway loot table of its theme and tier (tier 5's past it, rolled more times as the table above lists), but only for the first three elites each spawner produces (a spawner never runs out, so the loot is capped; the count starts again when the server restarts). A kill by anything but a player, or with mob drops turned off, pays nothing extra. A mod that embeds the dungeon can choose the table with `ProceduralDungeonApi.eliteLoot`.

A champion's name, such as "Leaping Cobblestone Champion", shows over its head in its kind's colour from up to 64 blocks away, also through walls, as any always-visible name does on a vanilla client. It glows for good, outlined through walls in its mob type's colour: the colour that covers most of that mob's texture (zombies, zombie villagers and bogged dark green; husks, spiders, blazes, piglins and piglin brutes gold; drowned and guardians dark aqua; skeletons, strays, skeleton horses and silverfish grey; wither skeletons, cave spiders, endermen, creakings, evokers and vindicators dark grey, since a black outline would not show; endermites, shulkers and witches dark purple; magma cubes dark red; slimes green; zombified piglins, hoglins and zoglins red; breezes and phantoms dark blue; vexes blue; any other mob white). The server sends each player who sees a champion a team of that colour with the champion in it, so a vanilla client draws the colour and the server keeps no team. It wears glinting armour: what it spawned wearing, and leather in its kind's colour in every empty slot (that leather adds no armour and never drops). It sheds dust of its colour every half second, which also marks the mobs whose model shows no armour. Each kind has one special attack. The champion telegraphs it for one second, standing still, with a sound, a particle shape and an animation, then attacks again after 5, 4 or 3 seconds on tiers 3, 4 and 5:

| Kind | Colour | Effect | Attack, when its target is | Telegraph | Attack |
|---|---|---|---|---|---|
| Leaping | light blue | Speed | 4 to 10 blocks away and in sight | crouches (humanoid mobs), a goat's ram call, a cloud trail to the spot it aims at | pounces at that spot in a riptide spin and hits the first time it reaches its target |
| Crushing | red | Strength, 0.5 more knockback resistance | within 3 blocks | an evoker's call, its 3.5-block ring on the ground, a hop | swings down into a mace smash: every player in the ring takes its attack damage and is thrown up and away |
| Grasping | purple | Resistance | 6 to 16 blocks away and in sight | a breeze's inhale, a purple line to its target | swings and pulls its target toward itself, as a fishing rod does |

Hallway loot rooms:
- Small: 1 chest
- Medium: 2 chests
- Large: 4 chests

No hallway or staircase leads nowhere. A hallway or staircase that would end without reaching a room, a hallway end or a spawner corridor is not built, a doorway with nothing behind it is walled up with the theme's rock, and a hallway stops just past its last doorway instead of running on into a wall. Rooms, hallway ends, spawner corridors and puzzle rooms are where a way ends. Every theme climbs between levels on stairs of its own stone.

Liquids appear only where a piece is built around them: the smiths' forges, the lava in the start room and its shaft, the parkour room's lava pit, the sluice room's water and the sunken courtyard's pool. Walls never turn into lava, and the frozen theme's walls use packed and blue ice, which never melt into water. Corridors, staircases, traps and the start room are built whole, without the crumbled walls of the rooms, so no water or lava from the rock around a natural dungeon gets into them and no doorway of theirs is half blocked. The hallway lava trap (a stone-rimmed lava strip across a corridor) is in no theme's trap pool any more; a dungeon generated before still builds the ones it planned.

## Puzzle rooms

Puzzle rooms are optional dead ends. Each one holds a reward chest of vanilla rarities found in no other chest: one armour trim template, one or two pottery sherds, and sometimes a music disc, plus tier resources and experience. Except in the parkour and stealth rooms, the chest stands against a wall of reinforced deepslate and stays locked until the puzzle is solved. Redstone sealed behind that wall checks the answer and powers the block under the chest, so breaking in or wiring a torch next to the chest does not open it; the wall is unbroken and leaves no window onto that machine, so the only redstone a player sees is the room's own controls. A sign in each room gives the clue, and every copy of a room has the same answer. The chest opens only once a player presses the room's submit button (below), with the right answer set. Submitting the right answer plays a short rising note-block fanfare once to everyone standing in the room or just outside it; a right answer that nobody has submitted is silent, and opening the chest afterwards plays nothing more.

Each family is built per dungeon tier, and a deeper dungeon asks more of the player: the control count, the width of the room and the clue all rise with the tier:

| Tier | Required interactions | Room | Clue |
|---|---|---|---|
| 1 | 3 | 9 wide | The sign states the answer. |
| 2 | 4 | 9 wide | Two or three relations, on the back and side signs. |
| 3 | 5 | 11 wide | Three relations. |
| 4 | 6 | 13 wide | Relations plus a key sign that renames the two answers. |
| 5 | 7 | 13 wide | Relations plus a key sign, with the tightest budget. |

Every machine room (frames, bookshelves, targets, chord, sluice and crafter) also has a submit button on a side wall, near the back, with a sign above it. The button is how a party hands in its answer. Pressing it with the right answer set opens the chest for good: the button goes, the room forgets its cooldown and the fanfare plays. Until a right answer is submitted the chest stays shut, and a player who clicks it is told to press the submit button, whether the controls are right or wrong, so the chest never gives the answer away. The room judges a press five seconds after it, so a party that sets the last control and presses at once is not punished if the answer is right. A press that is judged while the chest still refuses its answer wakes the room: a bell tolls under the warden's last warning for every player in the room and within twelve blocks of it, every player inside the room gets Weakness and Slowness, and a wave of the dungeon's spawner mobs comes into the room. The Weakness and Slowness last 10 seconds at the first tier and 5 seconds more per tier (30 at the fifth, 60 at the eleventh, with no top), at level I up to tier 4, II from tier 5, III from tier 9 and one more every four tiers. The wave is two mobs per tier with no top (two at the first tier, eight at the fourth, ten at the fifth, twenty at the tenth), rolled from the same pool as the floor's spawners (the theme's veteran joins it from tier 3 and its heavyweight from tier 4), with the same tier armour and speed, and with Strength at every dungeon mob's level, the tier over 5 (none below tier 5, I at 5, II at 10, III at 15). A room never holds more than two waves' worth of its own wave mobs (four at the first tier, twenty at the fifth), so pressing again before the first wave is dealt with adds only what is missing. The wave drops no loot and awards no experience, so pressing it is a cost, not a reward, and a room sends at most one wave a minute, even if every player leaves and comes back. The button is there until a right answer is submitted, and goes with it. The parkour and stealth rooms have no mechanism to submit to and no button.

A relation is a statement about two or three controls ("the first and third bells must match", "exactly one of the second, third and fourth rings"); the signs never print the answer from tier 2 up. Each clued control has a small sign with its number, counted 1, 2, 3 from left to right as a player at the door sees them. From tier 4 the back sign is a key that says what the sun and the moon mean (for a lever, "Sun: lever up." and "Moon: lever down."), so a party must read the key before the relations can be used. Each room has an answer of its own (some controls on, some off, never all the same), and its signs leave exactly one answer. Every control starts in the state opposite to its answer (an arrow frame may take two or three quarter turns), a wrong input always costs nothing more than putting it back, and the room supplies what its answer needs: a barrel of books beside the shelves, a barrel of arrows beside the targets, nine disc fragments in the crafter's room.

- **Frames:** arrows in item frames; each must point at the sky, or away from it.
- **Bookshelves:** chiseled bookshelves; each must, or must not, end on its last volume, meaning the last slot the party touched.
- **Targets:** targets, each toggling the copper bulb above it; the bulb must be lit, or dark.
- **Chord:** levers, each ringing a note block when it is pulled down; which of them must be down is the answer.
- **Sluice:** a stream behind two piston gates, with a drain beside the channel; open both gates but keep the drain shut, so the water washes away the torch at the end of the channel. Levers beside the channel, each up or down, carry the clue from the second tier up.
- **Crafter:** craft Music Disc 5 from the nine fragments in the barrel and press the button; the disc drops into a jukebox and plays. Levers beside the machine, each up or down, carry the clue from the second tier up.
- **Parkour:** cross a lava pit on stepping stones and a slime block to reach the chest; one more stone for each tier.
- **Stealth** (Sculk dungeons only): sculk sensors cover the floor, and the shriekers can summon the Warden. The chest is not locked, so the puzzle is to reach it quietly. It is not offered in ordinary pools.

# Rewards

The best loot is reserved for the rooms that are hardest to reach. Ordinary chests never hold enchanted golden apples, heavy cores, Mending, relics, or dungeon enchantments. A chest that can hold netherite scrap or ingots also holds netherite upgrade templates, about one for every ingot of scrap.

- **Miniboss chests:** an enchanted weapon or armour piece at 1.5× the tier's enchantment level, and one exclusive book: an affliction, bane, on-kill, or nova enchantment (below), or a vanilla enchantment one level above its normal maximum (for example Sharpness VI or Protection V). Anvils keep over-max levels when applying these books or combining items that already have them, but never raise a level past the highest one supplied.
- **Boss chests:** one **relic**, a **Victor's Feast** (a golden carrot that feeds like a feast and grants Regeneration, Strength, Resistance, and Fire Resistance), an enchanted golden apple, a weapon and armour piece at twice the tier's enchantment level, and chances at a heavy core, netherite upgrade templates in step with the chest's scrap, Mending, and the rarest enchantments (Annihilation, Stormcaller, Volatile, Cataclysm, Warden's Wrath, Soulbound).

Relics are named, unbreakable items built from the dungeon tier's material, with enchantments above the vanilla maximum and attribute bonuses on top of the item's own stats. Bonuses grow with the tier (`t`). Besides its signature bonuses, every relic except the Phylactery rolls one random **affix** from its pool; each relic is equally likely to drop whatever the size of its pool.

| Relic | Item | Enchantments | Bonuses |
|---|---|---|---|
| Warden's Cleaver | Axe | Sharpness 3+t | +t attack damage |
| Aegis of the Depths | Chestplate | Protection 2+t | +2t max health, +0.05t knockback resistance |
| Stridewalkers | Boots | Feather Falling 3+t | +4t% movement speed, step up full blocks |
| Crown of the Fallen | Helmet | Protection 1+t, Respiration III | +t max health, +t luck |
| Delver's Pick | Pickaxe | Efficiency 4+t, Fortune III | +10t% block break speed |
| Stormstring | Bow | Power 3+t, Stormcaller | |
| Phylactery | Heart of the Sea | | Saves you from death once when held, like a Totem of Undying |

Affix pools (an affix never repeats one of the relic's signature bonuses):

- **Armour** (Aegis, Stridewalkers, Crown): +t max health, +t max absorption, +0.5t armour, +0.5t armour toughness, +0.04t knockback resistance, +0.1t explosion knockback resistance, +2t% movement speed, +10t% sneaking speed, +3t% jump strength, +0.5 step height, +t safe fall distance, −8t% fall damage, +0.1t water movement efficiency, +t oxygen bonus, −10t% burning time, +0.5t luck.
- **Combat** (Warden's Cleaver): +0.5t attack damage, +0.1t attack speed, +0.2t attack knockback, +0.1t sweeping damage ratio, +0.25t attack reach.
- **Mining** (Delver's Pick): +0.5t block reach, +2t mining efficiency, +10t% block break speed, +0.16t submerged mining speed.
- **Mobility** (Stormstring): +2t% movement speed, +10t% sneaking speed, +3t% jump strength, +t safe fall distance.

## Salvage

- **Grindstone + book:** an enchanted item and a plain book make an enchanted book holding all of the item's enchantments except curses. The item stays in the grindstone with only its curses; one book is used, and it costs one experience level per enchantment level (at most 30).
- **Grindstone, relic alone:** grinding an item that carries relic bonuses gives a **Relic Essence** holding those bonuses. The item keeps its enchantments and base stats.
- **Anvil + Relic Essence:** combining an item with an essence moves the bonuses onto it for 10 levels. Armour bonuses fit any armour piece (and move to that piece's slot); weapon and tool bonuses fit any weapon or tool. Essences stack: an item can take any number of them.

The grindstone salvage needs the `procedural_dungeon:grindstone_salvage` game rule (on by default). A mod that embeds Procedural Dungeon can also turn salvage, the anvil's over-max levels and essences, and Soulbound off in its own worlds ([API](API.md#switches)).

## Dungeon enchantments

These enchantments exist only in dungeon reward chests; enchanting tables, villagers, and other loot never roll them.

- **Banes** (weapons, I–V, +2.5 damage per level against their targets, exclusive with Sharpness and Smite): Bane of the Deep (wardens), Bane of the Nether (blazes, ghasts, magma cubes, piglins, hoglins, zoglins, withers, wither skeletons), Bane of the End (the dragon, endermen, endermites, shulkers), Bane of Illagers (raiders and vexes), Duelist (players).
- **Annihilation** (weapons, I–V, boss only): +2.5 damage per level against everything.
- **Afflictions** (weapons, bows, crossbows, and tridents, I–III): each hit applies an effect that lasts longer, and for most grows stronger, per level. Venom (Poison), Withering (Wither), Crippling (Slowness), Blinding (Blindness), Eclipse (Darkness), Famine (Hunger), Infestation (Infested), Updraft (Levitation), Drifting (Slow Falling), Sapping (Mining Fatigue), Vertigo (Nausea), Oozing (Oozing), Enfeebling (Weakness).
- **Stormcaller** (I–III, boss only): each hit has a 15% chance per level to call lightning. From 4 or more blocks away a real bolt strikes the target; closer in, the target takes a lightning jolt instead, so the bolt never hits the attacker.
- **Volatile** (I–III, boss only): a killing blow makes the victim explode without breaking blocks.
- **Cataclysm** (I–III, boss only): like Volatile, with a bigger blast that also breaks no blocks. It cannot share a weapon with Volatile.
- **Siphon** (I–II): a kill heals you 4 health per level.
- **Warding** (I–III): a kill gives you Absorption (level I–III) for 15–25 seconds.
- **Bloodlust** (I–II): a kill gives you Speed and Strength (level I–II) for 8–12 seconds.
- **Insight** (I–III): kills drop 1.5×, 2×, or 2.5× experience.
- **Novas** (I–III): a kill bursts over everything within 3, 4.5, or 6 blocks of the victim for 5, 7, or 9 seconds, with effects at the enchantment's level. Pyre sets them on fire, Plague poisons them, and Dread weakens and slows them.
- **Warden's Wrath** (I–III, boss only): every hit applies Darkness, and has a 10% chance per level to fire a sonic boom that deals 6, 8, or 10 damage through armour.
- **Soulbound** (any enchantable item, boss only): the item stays with you when you die, in the same slot. Curse of Vanishing still destroys it.

Explosions and novas never touch their wielder, the wielder's tamed pets, teammates on the wielder's scoreboard team, or players the wielder cannot hurt (friendly fire off, or PvP disabled). Everyone else in range is affected.

Dungeon items are made of vanilla items and components, so they work for unmodded clients.

# Tiers

Loot tiers:
1. Leather/Wood
2. Copper
3. Iron
4. Diamond
5. Netherite/Gold

Each tier mostly rolls its own material, with smaller chances for the neighbouring tiers.

Spawner tiers (the per-spawner limit is the smaller of MaxNearbyEntities and the room's share of its cap):
1. MaxNearbyEntities=5, MinSpawnDelay=180, MaxSpawnDelay=720, RequiredPlayerRange=16, SpawnCount=1, SpawnRange=4, room cap 9, area cap 11
2. MaxNearbyEntities=9, MinSpawnDelay=158, MaxSpawnDelay=585, RequiredPlayerRange=20, SpawnCount=2, SpawnRange=5, room cap 11, area cap 13
3. MaxNearbyEntities=13, MinSpawnDelay=135, MaxSpawnDelay=450, RequiredPlayerRange=24, SpawnCount=3, SpawnRange=6, room cap 13, area cap 15
4. MaxNearbyEntities=15, MinSpawnDelay=113, MaxSpawnDelay=315, RequiredPlayerRange=28, SpawnCount=4, SpawnRange=7, room cap 15, area cap 17
5. MaxNearbyEntities=17, MinSpawnDelay=90, MaxSpawnDelay=180, RequiredPlayerRange=32, SpawnCount=5, SpawnRange=8, room cap 17, area cap 19

A room's spawners share the room's cap: each spawner's MaxNearbyEntities is the room cap divided by the number of
spawners in the piece (a large end room has 8, a trap 2), never below 1 and never above the tier's value, so a
room's spawners together are never set to more than the room cap. That is a budget and no hard limit: Minecraft counts
each kind of mob separately, and only within a spawner's own spawn range. The hard limit is the tier's area cap: a dungeon spawner
stops spawning while the monsters within 24 blocks of it plus its next batch, riders included, would pass it. That keeps a
large room, repeated trap pieces, and a room beside the boss from stacking into a crowd no player can clear. Every one
of those counts stops at tier 30, where a 20-room floor was measured at a small fraction of a 20 TPS tick, and a deeper
tier keeps that crowd and scales its mobs' health and damage instead (see the deep-tier table above). Dungeon spawners
ignore light. Ordinary spawners outside dungeons keep vanilla behaviour.

# Themes

Each theme restyles the building blocks, picks its own spawner mobs and allowed traps, and adds themed items to the loot. A natural dungeon's theme follows the biome its entrance (or, in the Nether, its start) stands in:

| Theme | Natural biomes |
|---|---|
| `cobblestone`, `stronghold` | plains, forests (dark forest too), cherry grove, taiga, old-growth taiga, windswept hills, stony peaks and shore, savanna, river |
| `deepslate` | the same as `cobblestone` |
| `dripstone`, `amethyst_geode`, `copper` | the same, without dark forest and old-growth taiga |
| `sculk` | dark forest, pale garden, old-growth taiga |
| `desert_tomb` | desert |
| `lush` | jungle, swamp, mangrove swamp |
| `frozen` | snowy plains and taiga, ice spikes, grove, snowy slopes, frozen peaks, jagged peaks, snowy beach, frozen river and ocean |
| `ocean_ruin` | oceans and beaches; it stands on the sea floor |
| `nether_wastes`, `crimson_forest`, `warped_forest`, `basalt_deltas`, `soul_sand_valley` | the biome of the same name |
| `nether_fortress` | any Nether biome |
| `bastion` | the biomes of vanilla bastions (not basalt deltas) |
| `end_stone` | End highlands and midlands |
| `end_city` | End highlands |

The biomes are the tags `procedural_dungeon:has_structure/dungeon/<theme>`, so a data pack can move a theme. The biome is read where the start piece stands, as vanilla reads it for its own jigsaw structures. The entrance ruins weather in their theme's materials: a desert tomb's courtyard is sand and sandstone and an End entrance is End stone, where the shared ruins are mossy cobblestone, cracked bricks, dirt and mud. Cobwebs hang in 0.5 % of a dungeon's air in every dimension.

## Drowned Depths

`drowned_depths` is a flooded prismarine theme in the normal theme rotation, so Dungeon Crawl offers it. It has no structure set, so it never generates naturally. `/generatedungeon procedural_dungeon:drowned_depths <tier> <depth>` and an API request that names it still build it.

- Every air cell of its pieces is water, except the top cell of each column at least 4 cells tall, which stays air under a room's ceiling as a pocket to breathe in. Corridors and staircases, lower than that, are flooded to the top. Puzzle rooms stay dry.
- The palette is prismarine, prismarine bricks, dark prismarine and sea lanterns. The forges' lava is dark prismarine: lava beside water would set to obsidian, and magma under the flood would drag a swimmer down onto a floor that burns.
- Spawners roll drowned, guardians, pufferfish and zombie nautiluses. From tier 3 some nautiluses carry a drowned rider, and every drowned that spawns on its own has a trident, including the one in sixteen vanilla arms with a fishing rod.
- The loot adds prismarine, sea lanterns, nautilus shells, hearts of the sea and conduits.
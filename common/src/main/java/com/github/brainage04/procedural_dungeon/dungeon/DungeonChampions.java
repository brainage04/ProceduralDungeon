package com.github.brainage04.procedural_dungeon.dungeon;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.platform.mixin.world.entity.LivingEntityAccessMixin;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * How a champion (an elite, see {@link DungeonMobEffects}) looks and fights.
 *
 * <p>Every champion wears its name over its head and glinting armour in its kind's colour, sheds
 * dust of that colour and glows for good in its mob type's colour ({@link #glowColour}), so it
 * reads as special at a glance even on a mob whose model shows no armour. Each kind has one special
 * attack, telegraphed for {@link #WIND_UP_TICKS} with a sound, a particle shape and a pose or
 * animation a vanilla client already plays, and repeated after a cooldown that shortens with the
 * floor's tier:
 *
 * <ul>
 *   <li>{@link EnumKind#LEAPING} crouches, marks the spot it aims at, then pounces there in a
 *       riptide spin and hits whoever it reaches;
 *   <li>{@link EnumKind#CRUSHING} marks its slam's ring on the ground, hops, then swings down into
 *       a mace smash that hurts and throws every player inside the ring;
 *   <li>{@link EnumKind#GRASPING} draws a line to its target, then swings and yanks the target
 *       toward itself, as a fishing rod pulls.
 * </ul>
 *
 * <p>Champions also shrug off knockback, more on deeper floors. The attacks run from the mob's own
 * AI step, so a champion with no AI ({@code NoAI}) stands still as any other mob does; a test
 * drives {@link #tick} directly.
 */
public final class DungeonChampions {
    /**
     * Ticks a champion telegraphs before its attack lands: vanilla's spellcaster warm-up ({@code
     * SpellcasterIllager.java:219}), the time an evoker gives a player to see a spell coming.
     */
    public static final int WIND_UP_TICKS = 20;

    /**
     * Ticks before a champion of {@link DungeonMobEffects#ELITE_TIER} attacks again: the evoker's
     * fang interval ({@code Evoker.java:140}). Each tier above takes {@link #COOLDOWN_PER_TIER}
     * off.
     */
    public static final int COOLDOWN_AT_ELITE_TIER = 100;

    public static final int COOLDOWN_PER_TIER = 20;

    /**
     * Ticks each tier past the built tiers takes off a champion's cooldown: tier 5's 60 ticks less
     * 5 a tier reaches 0 at tier 17, when a champion winds up its next attack on the tick after the
     * last one lands, and past that the ticks it would take off become damage ({@link
     * #rateDamage}).
     */
    public static final int COOLDOWN_PER_DEEP_TIER = 5;

    /** Knockback resistance a champion gains per tier of its floor. */
    public static final double KNOCKBACK_RESISTANCE_PER_TIER = 0.1;

    /** Knockback resistance a crushing champion gains on top. */
    public static final double CRUSHING_KNOCKBACK_RESISTANCE = 0.5;

    /** Blocks between a leaping champion and its target that make it pounce. */
    public static final double POUNCE_MIN = 4.0;

    public static final double POUNCE_MAX = 10.0;

    /**
     * Horizontal speed a pounce gets per block to its mark. With {@link #POUNCE_LIFT} and vanilla's
     * gravity of 0.08 a pounce is about 13 ticks in the air, where horizontal speed keeps 0.91 of
     * itself each tick ({@code LivingEntity.BASE_HORIZONTAL_AIR_DRAG}): 1 + 0.91 + ... + 0.91^12 is
     * 7.9 blocks per unit of speed, so 1/7.9 lands the pounce on its mark.
     */
    public static final double POUNCE_SPEED_PER_BLOCK = 0.127;

    /** Upward speed of a pounce. */
    public static final double POUNCE_LIFT = 0.5;

    /** Ticks a pounce spins and can hit its target. */
    public static final int POUNCE_SPIN_TICKS = 20;

    /** Blocks between a crushing champion and its target that make it slam. */
    public static final double SLAM_TRIGGER = 3.0;

    /** The slam's radius: the mace smash's ({@code MaceItem.java:32,117}). */
    public static final double SLAM_RADIUS = MaceItem.SMASH_ATTACK_KNOCKBACK_RADIUS;

    /** The wind-up tick a crushing champion hops on, so it comes down as the slam lands. */
    public static final int SLAM_HOP_TICK = WIND_UP_TICKS - 10;

    /** Blocks between a grasping champion and its target that make it pull. */
    public static final double PULL_MIN = 6.0;

    public static final double PULL_MAX = 16.0;

    /**
     * Share of the distance to the champion a pull adds to its target's speed: a fishing rod's
     * ({@code FishingHook.java:503}).
     */
    public static final double PULL_SCALE = 0.1;

    /** Upward speed of a pull, so ground friction does not eat it at once. */
    public static final double PULL_LIFT = 0.4;

    /** Ticks between two puffs of a champion's dust. */
    public static final int DUST_EVERY = 10;

    /** The living-entity flag of a riptide spin ({@code LivingEntity.java:183}). */
    private static final int SPIN_FLAG = 4;

    private static final double BODY_MIDPOINT_FACTOR = 0.5;
    private static final int DUST_PARTICLE_COUNT = 4;
    private static final double DUST_HORIZONTAL_SPREAD_FACTOR = 0.5;
    private static final double DUST_VERTICAL_SPREAD_FACTOR = 0.4;
    private static final float DUST_PARTICLE_SCALE = 1.5F;
    private static final float ABILITY_SOUND_VOLUME = 1.5F;
    private static final float PULL_SOUND_PITCH = 0.8F;
    private static final float WIND_UP_TURN_SPEED = 30.0F;
    private static final int TELEGRAPH_INTERVAL_TICKS = 4;
    private static final double GROUND_TELEGRAPH_LIFT = 0.1;
    private static final int SLAM_RING_POINTS = 24;
    private static final double MIN_POUNCE_HORIZONTAL_DISTANCE = 1.0E-3;
    private static final int POUNCE_CLOUD_COUNT = 8;
    private static final double POUNCE_CLOUD_HORIZONTAL_SPREAD = 0.3;
    private static final double POUNCE_CLOUD_VERTICAL_SPREAD = 0.1;
    private static final double POUNCE_CLOUD_SPEED = 0.02;
    private static final int SLAM_SMASH_PARTICLE_COUNT = 750;
    private static final float SLAM_KNOCKBACK_POWER = 0.7F;

    private static final @NotNull Identifier KNOCKBACK_RESISTANCE_ID =
            ProceduralDungeon.of("dungeon_champion_knockback_resistance");
    private static final @NotNull Identifier WIND_UP_ID =
            ProceduralDungeon.of("dungeon_champion_wind_up");

    /** The champion whose pounce or slam is landing, and how many times as hard it hits. */
    private static @Nullable Mob striking;

    private static double strikingScale = 1.0;

    private static final @NotNull List<EquipmentSlot> ARMOUR_SLOTS =
            List.of(
                    EquipmentSlot.HEAD,
                    EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS,
                    EquipmentSlot.FEET);
    private static final @NotNull List<Item> LEATHER =
            List.of(
                    Items.LEATHER_HELMET,
                    Items.LEATHER_CHESTPLATE,
                    Items.LEATHER_LEGGINGS,
                    Items.LEATHER_BOOTS);

    /** The glow colour of a mob type that has none of its own: vanilla's untinted outline. */
    public static final @NotNull TeamColor DEFAULT_GLOW = TeamColor.WHITE;

    /**
     * Each mob type's glow colour, from its 26.3 texture ({@code
     * assets/minecraft/textures/entity/...} in the client jar): the hue that covers most of its
     * coloured pixels, the dark or the light team colour of that hue by their brightness, and for a
     * mostly grey texture grey by its brightness. The black textures (wither skeleton, cave spider,
     * enderman) glow dark grey instead, since a black outline does not show in a dark dungeon.
     * Vanilla has no colour per mob to ask: a 26.3 spawn egg is a texture of its own.
     */
    private static final @NotNull Map<EntityType<?>, TeamColor> GLOW_COLOURS =
            Map.ofEntries(
                    Map.entry(EntityTypes.ZOMBIE, TeamColor.DARK_GREEN),
                    Map.entry(EntityTypes.ZOMBIE_VILLAGER, TeamColor.DARK_GREEN),
                    Map.entry(EntityTypes.HUSK, TeamColor.GOLD),
                    Map.entry(EntityTypes.DROWNED, TeamColor.DARK_AQUA),
                    Map.entry(EntityTypes.SKELETON, TeamColor.GRAY),
                    Map.entry(EntityTypes.STRAY, TeamColor.GRAY),
                    Map.entry(EntityTypes.BOGGED, TeamColor.DARK_GREEN),
                    Map.entry(EntityTypes.WITHER_SKELETON, TeamColor.DARK_GRAY),
                    Map.entry(EntityTypes.SKELETON_HORSE, TeamColor.GRAY),
                    Map.entry(EntityTypes.SPIDER, TeamColor.GOLD),
                    Map.entry(EntityTypes.CAVE_SPIDER, TeamColor.DARK_GRAY),
                    Map.entry(EntityTypes.BLAZE, TeamColor.GOLD),
                    Map.entry(EntityTypes.ENDERMAN, TeamColor.DARK_GRAY),
                    Map.entry(EntityTypes.ENDERMITE, TeamColor.DARK_PURPLE),
                    Map.entry(EntityTypes.GUARDIAN, TeamColor.DARK_AQUA),
                    Map.entry(EntityTypes.MAGMA_CUBE, TeamColor.DARK_RED),
                    Map.entry(EntityTypes.SLIME, TeamColor.GREEN),
                    Map.entry(EntityTypes.PIGLIN, TeamColor.GOLD),
                    Map.entry(EntityTypes.PIGLIN_BRUTE, TeamColor.GOLD),
                    Map.entry(EntityTypes.ZOMBIFIED_PIGLIN, TeamColor.RED),
                    Map.entry(EntityTypes.SHULKER, TeamColor.DARK_PURPLE),
                    Map.entry(EntityTypes.SILVERFISH, TeamColor.GRAY),
                    Map.entry(EntityTypes.WITCH, TeamColor.DARK_PURPLE),
                    Map.entry(EntityTypes.BREEZE, TeamColor.DARK_BLUE),
                    Map.entry(EntityTypes.CREAKING, TeamColor.DARK_GRAY),
                    Map.entry(EntityTypes.EVOKER, TeamColor.DARK_GRAY),
                    Map.entry(EntityTypes.VINDICATOR, TeamColor.DARK_GRAY),
                    Map.entry(EntityTypes.VEX, TeamColor.BLUE),
                    Map.entry(EntityTypes.HOGLIN, TeamColor.RED),
                    Map.entry(EntityTypes.ZOGLIN, TeamColor.RED),
                    Map.entry(EntityTypes.PUFFERFISH, TeamColor.YELLOW),
                    Map.entry(EntityTypes.ZOMBIE_NAUTILUS, TeamColor.DARK_AQUA),
                    Map.entry(EntityTypes.PHANTOM, TeamColor.DARK_BLUE));

    /**
     * One glow team per colour, sent to players only: the server's scoreboard never holds them, so
     * nothing is saved and no server team rule (allies, collisions) touches a champion.
     */
    private static final @NotNull Map<TeamColor, PlayerTeam> GLOW_TEAMS = glowTeams();

    /**
     * The glow teams each client already has, by its game connection: a client keeps its scoreboard
     * for as long as that connection lives ({@code ClientPacketListener.java:428}) and warns on a
     * second creation of a team ({@code Scoreboard.java:249-253}). Server thread only.
     */
    private static final @NotNull Map<Object, EnumSet<TeamColor>> SENT_TEAMS = new WeakHashMap<>();

    /** A champion's kind: its title, colours, effect and special attack. */
    public enum EnumKind {
        LEAPING(
                "Leaping",
                ChatFormatting.AQUA,
                DyeColor.LIGHT_BLUE,
                MobEffects.SPEED,
                SoundEvents.GOAT_PREPARE_RAM),
        CRUSHING(
                "Crushing",
                ChatFormatting.RED,
                DyeColor.RED,
                MobEffects.STRENGTH,
                SoundEvents.EVOKER_PREPARE_ATTACK),
        GRASPING(
                "Grasping",
                ChatFormatting.LIGHT_PURPLE,
                DyeColor.PURPLE,
                MobEffects.RESISTANCE,
                SoundEvents.BREEZE_INHALE);

        public final @NotNull String title;
        public final @NotNull ChatFormatting nameColour;
        public final @NotNull DyeColor dye;
        public final @NotNull Holder<MobEffect> effect;
        private final @NotNull SoundEvent windUpSound;

        EnumKind(
                final @NotNull String title,
                final @NotNull ChatFormatting nameColour,
                final @NotNull DyeColor dye,
                final @NotNull Holder<MobEffect> effect,
                final @NotNull SoundEvent windUpSound) {
            this.title = title;
            this.nameColour = nameColour;
            this.dye = dye;
            this.effect = effect;
            this.windUpSound = windUpSound;
        }
    }

    /** Implemented by every {@link Mob} (see {@code MobMixin}): the champion's fight state. */
    public interface StateHolderExtension {
        @Nullable
        State procedural_dungeon$champion();

        void procedural_dungeon$champion(@Nullable State state);
    }

    /** What a champion is doing; kept on the mob in memory only, so a reload starts it afresh. */
    public static final class State {
        private final @NotNull EnumKind kind;
        private final int tier;
        private int age;
        private int cooldown;
        private int windUp = -1;
        private @Nullable Player target;
        private @Nullable Vec3 mark;
        private int spin;

        private State(final @NotNull EnumKind kind, final int tier) {
            this.kind = kind;
            this.tier = tier;
        }

        /** Whether the champion is telegraphing an attack. */
        public boolean windingUp() {
            return this.windUp >= 0;
        }
    }

    private DungeonChampions() {}

    /**
     * Dresses a new champion of {@code kind} at {@code tier}: its name, always shown, its glow, its
     * armour and its knockback resistance. Called once, when the mob becomes an elite.
     */
    public static void dress(
            final @NotNull Mob mob,
            final @NotNull EnumKind kind,
            final int tier,
            final @NotNull Component theme) {
        mob.setCustomName(
                Component.literal(kind.title + " ")
                        .append(theme.copy())
                        .append(" Champion")
                        .withStyle(kind.nameColour));
        mob.setCustomNameVisible(true);
        mob.setGlowingTag(true);
        final int colour = rgb(kind);
        for (int index = 0; index < ARMOUR_SLOTS.size(); index++) {
            final EquipmentSlot slot = ARMOUR_SLOTS.get(index);
            ItemStack worn = mob.getItemBySlot(slot);
            if (worn.isEmpty()) {
                // Worn for its look only: the champion's armour is its attribute bonus, and a
                // piece nobody can loot is no reward for the kill.
                worn = new ItemStack(LEATHER.get(index));
                worn.set(DataComponents.DYED_COLOR, new DyedItemColor(colour));
                worn.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
                mob.setDropChance(slot, 0.0F);
            } else {
                worn = worn.copy();
            }
            worn.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            mob.setItemSlot(slot, worn);
        }
        final AttributeInstance knockback = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (knockback != null) {
            knockback.addOrReplacePermanentModifier(
                    new AttributeModifier(
                            KNOCKBACK_RESISTANCE_ID,
                            knockbackResistanceFor(kind, tier),
                            AttributeModifier.Operation.ADD_VALUE));
        }
    }

    /** The knockback resistance a champion of {@code kind} gains at {@code tier}. */
    public static double knockbackResistanceFor(final @NotNull EnumKind kind, final int tier) {
        final double resistance = KNOCKBACK_RESISTANCE_PER_TIER * tier;
        return kind == EnumKind.CRUSHING ? resistance + CRUSHING_KNOCKBACK_RESISTANCE : resistance;
    }

    /** Ticks a champion at {@code tier} waits between two attacks. */
    public static int cooldownFor(final int tier) {
        return (int) Math.max(0L, askedCooldown(tier));
    }

    /**
     * How many times its hit a champion at {@code tier} deals: 1 while it still has a cooldown, and
     * past that (tier 17) one more share of {@link #WIND_UP_TICKS} for every tick of cooldown its
     * tier would have taken off below 0, so the attacks it cannot fit into the fixed wind-up land
     * as damage: twice the hit at tier 21, with no top (Thomas, 16 Nov 2026: no caps on scaling).
     * The pounce and the slam multiply their hit by it; the pull, which has no hit of its own,
     * lands the attacks past the first as one hit of (this less 1) times the champion's attack
     * damage ({@link #pull}).
     */
    public static double rateDamage(final int tier) {
        final long owed = Math.max(0L, -askedCooldown(tier));
        return 1.0 + (double) owed / WIND_UP_TICKS;
    }

    private static long askedCooldown(final int tier) {
        final int built = Math.min(tier, ProceduralDungeonApi.MAX_BUILT_TIER);
        final long deep = (long) tier - built;
        return COOLDOWN_AT_ELITE_TIER
                - COOLDOWN_PER_TIER * (built - DungeonMobEffects.ELITE_TIER)
                - COOLDOWN_PER_DEEP_TIER * deep;
    }

    /**
     * Runs {@code attack} with {@code state}'s champion hitting {@link #rateDamage} times as hard.
     * The scale goes on the hit itself ({@link DungeonMobEffects#scaledDamage}), not on the
     * champion's attack damage, which vanilla stops at 2048 (Attributes.java:17).
     */
    private static void strike(
            final @NotNull Mob mob, final @NotNull State state, final @NotNull Runnable attack) {
        final Mob outer = striking;
        final double outerScale = strikingScale;
        striking = mob;
        strikingScale = rateDamage(state.tier);
        try {
            attack.run();
        } finally {
            striking = outer;
            strikingScale = outerScale;
        }
    }

    /**
     * How many times as hard a hit from {@code attacker} lands: {@link #rateDamage} while it is a
     * champion's pounce or slam, and 1 for any other hit.
     */
    public static double strikeScale(final @NotNull Mob attacker) {
        return attacker == striking ? strikingScale : 1.0;
    }

    private static float attackDamage(final @NotNull Mob mob) {
        return mob.getAttribute(Attributes.ATTACK_DAMAGE) != null
                ? (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE)
                : (float) Attributes.ATTACK_DAMAGE.value().getDefaultValue();
    }

    /** The colour a champion of {@code type} glows in. */
    public static @NotNull TeamColor glowColour(final @NotNull EntityType<?> type) {
        return GLOW_COLOURS.getOrDefault(type, DEFAULT_GLOW);
    }

    /** The name of the glow team a client is sent for {@code colour}. */
    public static @NotNull String glowTeam(final @NotNull TeamColor colour) {
        return GLOW_TEAMS.get(colour).getName();
    }

    /**
     * {@code player} has started to see {@code mob}: a champion joins its colour's glow team on
     * that player's client. A vanilla client outlines a glowing entity in its team's colour ({@code
     * EntityRenderer.java:240-241}, {@code Entity.java:338-340}) and looks the team up in its own
     * scoreboard by the entity's UUID ({@code Entity.java:2848-2849}), so the team and its member
     * need reach only the client.
     */
    public static void seenBy(final @NotNull Mob mob, final @NotNull ServerPlayer player) {
        if (DungeonMobEffects.eliteTag(mob) == null) {
            return;
        }
        final TeamColor colour = glowColour(mob.getType());
        final PlayerTeam team = GLOW_TEAMS.get(colour);
        final EnumSet<TeamColor> sent =
                SENT_TEAMS.computeIfAbsent(
                        player.connection, key -> EnumSet.noneOf(TeamColor.class));
        if (sent.add(colour)) {
            player.connection.send(
                    ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(team, true));
        }
        player.connection.send(
                ClientboundSetPlayerTeamPacket.createPlayerPacket(
                        team, mob.getScoreboardName(), ClientboundSetPlayerTeamPacket.Action.ADD));
    }

    private static @NotNull Map<TeamColor, PlayerTeam> glowTeams() {
        final Scoreboard detached = new Scoreboard();
        final Map<TeamColor, PlayerTeam> teams = new EnumMap<>(TeamColor.class);
        for (final TeamColor colour : TeamColor.values()) {
            final PlayerTeam team =
                    new PlayerTeam(detached, "pd_glow_" + colour.getSerializedName());
            team.setColor(Optional.of(colour));
            teams.put(colour, team);
        }
        return teams;
    }

    /** The fight state of a champion, or null for any other mob. Public for the tests. */
    public static @Nullable State state(final @NotNull Mob mob) {
        if (mob.entityTags().isEmpty()) {
            return null;
        }
        final StateHolderExtension holder = (StateHolderExtension) mob;
        State state = holder.procedural_dungeon$champion();
        if (state == null) {
            final String tag = DungeonMobEffects.eliteTag(mob);
            if (tag == null) {
                return null;
            }
            final String[] parts = tag.split("\\|");
            int tier = DungeonMobEffects.ELITE_TIER;
            if (parts.length > 1) {
                try {
                    tier = Integer.parseInt(parts[1]);
                } catch (NumberFormatException ignored) {
                    // An older or hand-written tag: fight as the lowest elite tier.
                }
            }
            state = new State(DungeonMobEffects.eliteKind(mob), tier);
            holder.procedural_dungeon$champion(state);
            // A champion saved before champions glowed for good glows from its first tick.
            mob.setGlowingTag(true);
        }
        return state;
    }

    /** One tick of a champion's fight, from the end of the mob's AI step. */
    public static void tick(final @NotNull ServerLevel level, final @NotNull Mob mob) {
        final State state = state(mob);
        if (state == null || !mob.isAlive()) {
            return;
        }
        state.age++;
        if (state.age % DUST_EVERY == 0) {
            level.sendParticles(
                    dust(state.kind),
                    mob.getX(),
                    mob.getY() + mob.getBbHeight() * BODY_MIDPOINT_FACTOR,
                    mob.getZ(),
                    DUST_PARTICLE_COUNT,
                    mob.getBbWidth() * DUST_HORIZONTAL_SPREAD_FACTOR,
                    mob.getBbHeight() * DUST_VERTICAL_SPREAD_FACTOR,
                    mob.getBbWidth() * DUST_HORIZONTAL_SPREAD_FACTOR,
                    0.0);
        }
        if (state.spin > 0) {
            spin(level, mob, state);
        }
        if (state.windingUp()) {
            windUp(level, mob, state);
        } else if (state.cooldown > 0) {
            state.cooldown--;
        } else {
            tryStart(level, mob, state);
        }
    }

    private static void tryStart(
            final @NotNull ServerLevel level, final @NotNull Mob mob, final @NotNull State state) {
        if (!(mob.getTarget() instanceof Player target) || !valid(mob, target)) {
            return;
        }
        final double distance = mob.distanceTo(target);
        final boolean starts =
                switch (state.kind) {
                    case LEAPING ->
                            mob.onGround()
                                    && distance >= POUNCE_MIN
                                    && distance <= POUNCE_MAX
                                    && mob.getSensing().hasLineOfSight(target);
                    case CRUSHING -> distance <= SLAM_TRIGGER;
                    case GRASPING ->
                            distance >= PULL_MIN
                                    && distance <= PULL_MAX
                                    && mob.getSensing().hasLineOfSight(target);
                };
        if (!starts) {
            return;
        }
        state.windUp = 0;
        state.target = target;
        state.mark = target.position();
        final AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.addOrUpdateTransientModifier(
                    new AttributeModifier(
                            WIND_UP_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        level.playSound(
                null,
                mob.getX(),
                mob.getY(),
                mob.getZ(),
                state.kind.windUpSound,
                SoundSource.HOSTILE,
                ABILITY_SOUND_VOLUME,
                1.0F);
        // DATA_POSE is synced (Entity.java:273); a humanoid mob's model crouches on it
        // (HumanoidMobRenderer.java:60).
        if (state.kind == EnumKind.LEAPING) {
            mob.setPose(Pose.CROUCHING);
        }
        telegraph(level, mob, state);
    }

    private static void windUp(
            final @NotNull ServerLevel level, final @NotNull Mob mob, final @NotNull State state) {
        final Player target = state.target;
        if (target == null || !valid(mob, target)) {
            endWindUp(mob, state);
            return;
        }
        state.windUp++;
        mob.getLookControl().setLookAt(target, WIND_UP_TURN_SPEED, WIND_UP_TURN_SPEED);
        if (state.kind == EnumKind.CRUSHING && state.windUp == SLAM_HOP_TICK) {
            final Vec3 movement = mob.getDeltaMovement();
            mob.setDeltaMovement(
                    movement.x, mob.getAttributeValue(Attributes.JUMP_STRENGTH), movement.z);
            mob.needsSync = true;
        }
        if (state.windUp % TELEGRAPH_INTERVAL_TICKS == 0) {
            telegraph(level, mob, state);
        }
        if (state.windUp < WIND_UP_TICKS) {
            return;
        }
        endWindUp(mob, state);
        switch (state.kind) {
            case LEAPING -> pounce(level, mob, state);
            case CRUSHING -> strike(mob, state, () -> slam(level, mob));
            case GRASPING -> pull(level, mob, state, target);
        }
    }

    private static void endWindUp(final @NotNull Mob mob, final @NotNull State state) {
        state.windUp = -1;
        state.cooldown = cooldownFor(state.tier);
        final AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(WIND_UP_ID);
        }
        if (state.kind == EnumKind.LEAPING) {
            mob.setPose(Pose.STANDING);
        }
    }

    /** The particle shape of a wind-up: the pounce's path, the slam's ring, the pull's line. */
    private static void telegraph(
            final @NotNull ServerLevel level, final @NotNull Mob mob, final @NotNull State state) {
        switch (state.kind) {
            case LEAPING ->
                    line(
                            level,
                            ParticleTypes.CLOUD,
                            mob.position(),
                            state.mark,
                            GROUND_TELEGRAPH_LIFT);
            case CRUSHING -> {
                for (int step = 0; step < SLAM_RING_POINTS; step++) {
                    final double angle = Math.PI * 2.0 * step / SLAM_RING_POINTS;
                    level.sendParticles(
                            dust(state.kind),
                            mob.getX() + Math.cos(angle) * SLAM_RADIUS,
                            mob.getY() + GROUND_TELEGRAPH_LIFT,
                            mob.getZ() + Math.sin(angle) * SLAM_RADIUS,
                            1,
                            0.0,
                            0.0,
                            0.0,
                            0.0);
                }
            }
            case GRASPING ->
                    line(
                            level,
                            dust(state.kind),
                            mob.getEyePosition(),
                            state.target
                                    .position()
                                    .add(
                                            0.0,
                                            state.target.getBbHeight() * BODY_MIDPOINT_FACTOR,
                                            0.0),
                            0.0);
        }
    }

    private static void line(
            final @NotNull ServerLevel level,
            final @NotNull ParticleOptions particle,
            final @NotNull Vec3 from,
            final @NotNull Vec3 to,
            final double lift) {
        final Vec3 step = to.subtract(from);
        final int points = Math.max(2, (int) Math.ceil(step.length() * 2.0));
        for (int point = 0; point <= points; point++) {
            final Vec3 at = from.add(step.scale((double) point / points));
            level.sendParticles(particle, at.x, at.y + lift, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** The leaping champion's attack: a riptide spin toward the spot it marked. */
    private static void pounce(
            final @NotNull ServerLevel level, final @NotNull Mob mob, final @NotNull State state) {
        if (!mob.onGround()) {
            return;
        }
        final Vec3 offset = state.mark.subtract(mob.position());
        final Vec3 flat = new Vec3(offset.x, 0.0, offset.z);
        final double distance = flat.length();
        if (distance < MIN_POUNCE_HORIZONTAL_DISTANCE) {
            return;
        }
        final Vec3 velocity =
                flat.scale(Math.min(distance, POUNCE_MAX) * POUNCE_SPEED_PER_BLOCK / distance);
        mob.setDeltaMovement(velocity.x, POUNCE_LIFT, velocity.z);
        mob.needsSync = true;
        state.spin = POUNCE_SPIN_TICKS;
        // The riptide spin a vanilla client draws for any living entity with this synced flag
        // (LivingEntityRenderer.java:170); its ticks let vanilla end it on a wall or a touch.
        final LivingEntityAccessMixin spinning = (LivingEntityAccessMixin) mob;
        spinning.procedural_dungeon$setAutoSpinAttackTicks(POUNCE_SPIN_TICKS);
        spinning.procedural_dungeon$setLivingEntityFlag(SPIN_FLAG, true);
        level.playSound(
                null,
                mob.getX(),
                mob.getY(),
                mob.getZ(),
                SoundEvents.GOAT_LONG_JUMP,
                SoundSource.HOSTILE,
                ABILITY_SOUND_VOLUME,
                1.0F);
        level.sendParticles(
                ParticleTypes.CLOUD,
                mob.getX(),
                mob.getY(),
                mob.getZ(),
                POUNCE_CLOUD_COUNT,
                POUNCE_CLOUD_HORIZONTAL_SPREAD,
                POUNCE_CLOUD_VERTICAL_SPREAD,
                POUNCE_CLOUD_HORIZONTAL_SPREAD,
                POUNCE_CLOUD_SPEED);
    }

    /** A pounce in flight: the first time it reaches its target it swings and hits it. */
    private static void spin(
            final @NotNull ServerLevel level, final @NotNull Mob mob, final @NotNull State state) {
        state.spin--;
        final Player target = state.target;
        final boolean hits =
                target != null && valid(mob, target) && mob.isWithinMeleeAttackRange(target);
        if (hits) {
            mob.swingForAttack(InteractionHand.MAIN_HAND);
            strike(mob, state, () -> mob.doHurtTarget(level, target));
            level.playSound(
                    null,
                    target.getX(),
                    target.getY(),
                    target.getZ(),
                    SoundEvents.GOAT_RAM_IMPACT,
                    SoundSource.HOSTILE,
                    1.0F,
                    1.0F);
            state.spin = 0;
        }
        if (state.spin == 0) {
            final LivingEntityAccessMixin spinning = (LivingEntityAccessMixin) mob;
            spinning.procedural_dungeon$setAutoSpinAttackTicks(0);
            spinning.procedural_dungeon$setLivingEntityFlag(SPIN_FLAG, false);
        }
    }

    /**
     * The crushing champion's attack: a swing into a mace smash. Every player inside {@link
     * #SLAM_RADIUS} takes the champion's own attack damage and is thrown as a mace smash throws
     * ({@code MaceItem.java:110-125}).
     */
    private static void slam(final @NotNull ServerLevel level, final @NotNull Mob mob) {
        mob.swingForAttack(InteractionHand.MAIN_HAND);
        level.levelEvent(
                LevelEvent.PARTICLES_SMASH_ATTACK, mob.getOnPos(), SLAM_SMASH_PARTICLE_COUNT);
        level.playSound(
                null,
                mob.getX(),
                mob.getY(),
                mob.getZ(),
                SoundEvents.MACE_SMASH_GROUND_HEAVY,
                SoundSource.HOSTILE,
                1.0F,
                1.0F);
        final float damage = attackDamage(mob);
        final DamageSource source = level.damageSources().mobAttack(mob);
        for (final Player player :
                level.getEntitiesOfClass(
                        Player.class,
                        mob.getBoundingBox().inflate(SLAM_RADIUS),
                        nearby ->
                                !nearby.isSpectator()
                                        && !(nearby.isCreative() && nearby.getAbilities().flying)
                                        && mob.distanceToSqr(nearby)
                                                <= SLAM_RADIUS * SLAM_RADIUS)) {
            player.hurtServer(level, source, damage);
            final Vec3 direction = player.position().subtract(mob.position());
            final double power =
                    (SLAM_RADIUS - direction.length())
                            * SLAM_KNOCKBACK_POWER
                            * (1.0 - player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            if (power > 0.0) {
                final Vec3 push = direction.normalize().scale(power);
                player.push(push.x, SLAM_KNOCKBACK_POWER, push.z);
                sendMotion(player);
            }
        }
    }

    /**
     * The grasping champion's attack: a swing that yanks its target toward it. Past tier 17 the
     * pulls it cannot fit into its wind-up ({@link #rateDamage} less this one) land as one hit of
     * ({@link #rateDamage} less 1) times its attack damage, since a second pull cannot bring the
     * target closer than the first.
     */
    private static void pull(
            final @NotNull ServerLevel level,
            final @NotNull Mob mob,
            final @NotNull State state,
            final @NotNull Player target) {
        if (mob.distanceTo(target) > PULL_MAX || !mob.getSensing().hasLineOfSight(target)) {
            return;
        }
        mob.swingForAttack(InteractionHand.MAIN_HAND);
        final double owed = rateDamage(state.tier) - 1.0;
        if (owed > 0.0) {
            // A hit knocks its target away from the attacker (LivingEntity.java:1250-1251), which
            // would undo the pull: the target keeps its motion and the pull is added to it.
            final Vec3 before = target.getDeltaMovement();
            target.hurtServer(
                    level,
                    level.damageSources().mobAttack(mob),
                    (float) (attackDamage(mob) * owed));
            target.setDeltaMovement(before);
        }
        final Vec3 toward = mob.position().subtract(target.position()).scale(PULL_SCALE);
        target.push(toward.x, Math.max(toward.y, 0.0) + PULL_LIFT, toward.z);
        sendMotion(target);
        level.playSound(
                null,
                target.getX(),
                target.getY(),
                target.getZ(),
                SoundEvents.FISHING_BOBBER_RETRIEVE,
                SoundSource.HOSTILE,
                ABILITY_SOUND_VOLUME,
                PULL_SOUND_PITCH);
    }

    /**
     * A player moves itself, so a push from the server reaches it only as a motion packet, as the
     * mace's smash sends one ({@code MaceItem.java:124}).
     */
    private static void sendMotion(final @NotNull Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.send(new ClientboundSetEntityMotionPacket(serverPlayer));
        }
    }

    private static boolean valid(final @NotNull Mob mob, final @NotNull Player target) {
        return target.isAlive()
                && !target.isRemoved()
                && !target.isSpectator()
                && !target.isCreative()
                && target.level() == mob.level();
    }

    private static @NotNull DustParticleOptions dust(final @NotNull EnumKind kind) {
        return new DustParticleOptions(rgb(kind), DUST_PARTICLE_SCALE);
    }

    /** The kind's dye colour without its alpha, as dyed leather and dust take it. */
    private static int rgb(final @NotNull EnumKind kind) {
        return ARGB.transparent(kind.dye.getTextureDiffuseColor());
    }
}

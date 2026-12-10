package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonChampions;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobTiers;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.platform.mixin.world.entity.LivingEntityAccessMixin;
import com.github.brainage04.procedural_dungeon.platform.mixin.world.entity.monster.VexAccessMixin;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.TeamColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Champions (elites) read as special and fight with a telegraphed special attack (A-1033, A-1037).
 * The champions here have no AI, so each test drives {@link DungeonChampions#tick} itself and can
 * look at every tick of a wind-up: the pose or hop a vanilla client draws must be there before the
 * attack lands, and nothing may land before it.
 */
public enum ChampionGameTests {
    ;

    private static final @NotNull List<EquipmentSlot> ARMOUR =
            List.of(
                    EquipmentSlot.HEAD,
                    EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS,
                    EquipmentSlot.FEET);

    /**
     * Every kind wears its name over its head in its colour, glinting armour dyed in its colour
     * that nobody can loot and that adds no armour, and resists knockback by its floor's tier; all
     * of it survives a reload. Armour the mob already wore stays and glints too.
     */
    public static void championsGlintAndShowTheirName(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Vec3 at = floor(helper);
        for (final DungeonChampions.EnumKind kind : DungeonChampions.EnumKind.values()) {
            final Mob champion = champion(helper, kind, 3, at, null);
            String problem = lookProblem(champion, kind);
            helper.assertTrue(problem.isEmpty(), kind + ": " + problem);
            final Mob back = DungeonGameTestSuite.reloaded(level, champion);
            problem = lookProblem(back, kind);
            helper.assertTrue(problem.isEmpty(), kind + " after a reload: " + problem);
            // Written out, so that changing the scale is a decision this test notices.
            final double resistance = kind == DungeonChampions.EnumKind.CRUSHING ? 0.8 : 0.3;
            helper.assertTrue(
                    Math.abs(
                                    champion.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)
                                            - resistance)
                            < 1.0E-6,
                    "A tier-3 "
                            + kind
                            + " champion must resist "
                            + resistance
                            + " of knockback, resists "
                            + champion.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            champion.discard();
        }
        final Mob helmeted =
                champion(
                        helper,
                        DungeonChampions.EnumKind.LEAPING,
                        5,
                        at,
                        mob ->
                                mob.setItemSlot(
                                        EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)));
        final ItemStack helmet = helmeted.getItemBySlot(EquipmentSlot.HEAD);
        helper.assertTrue(
                helmet.is(Items.IRON_HELMET) && helmet.hasFoil(),
                "A champion keeps the helmet it wore, glinting, but wears " + helmet);
        helper.assertTrue(
                helmeted.getDropChances().byEquipment(EquipmentSlot.HEAD) > 0.0F,
                "A champion's own helmet keeps vanilla's drop chance");
        helper.assertTrue(
                Math.abs(helmeted.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - 0.5)
                        < 1.0E-6,
                "A tier-5 champion must resist 0.5 of knockback, resists "
                        + helmeted.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        helmeted.discard();
        helper.assertTrue(
                DungeonChampions.cooldownFor(3) == 100
                        && DungeonChampions.cooldownFor(4) == 80
                        && DungeonChampions.cooldownFor(5) == 60,
                "A champion attacks every 100, 80 and 60 ticks on tiers 3, 4 and 5, not "
                        + DungeonChampions.cooldownFor(3)
                        + ", "
                        + DungeonChampions.cooldownFor(4)
                        + " and "
                        + DungeonChampions.cooldownFor(5));
        helper.succeed();
    }

    /**
     * A leaping champion crouches for the whole wind-up, standing still, then pounces at the spot
     * it marked in a riptide spin and hits its target when it reaches it. Too close, it does not
     * pounce; after a pounce it waits out its cooldown.
     */
    public static void leapingChampionCrouchesThenPounces(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Vec3 at = floor(helper);
        final Mob champion = champion(helper, DungeonChampions.EnumKind.LEAPING, 3, at, null);
        withPlayer(
                helper,
                player -> {
                    champion.setTarget(player);
                    champion.setOnGround(true);
                    player.teleportTo(at.x + 2.0, at.y, at.z);
                    DungeonChampions.tick(level, champion);
                    helper.assertTrue(
                            !DungeonChampions.state(champion).windingUp(),
                            "A leaping champion must not pounce at a player 2 blocks away");
                    player.teleportTo(at.x + 6.0, at.y, at.z);
                    // The first tick starts the wind-up and the WIND_UP_TICKS-th after it lands.
                    for (int tick = 0; tick < DungeonChampions.WIND_UP_TICKS; tick++) {
                        DungeonChampions.tick(level, champion);
                        helper.assertTrue(
                                champion.getPose() == Pose.CROUCHING
                                        && !champion.isAutoSpinAttack()
                                        && champion.getAttributeValue(Attributes.MOVEMENT_SPEED)
                                                == 0.0
                                        && player.getHealth() == player.getMaxHealth(),
                                "Wind-up tick "
                                        + tick
                                        + " must crouch, stand still and hurt nobody: pose "
                                        + champion.getPose()
                                        + ", spin "
                                        + champion.isAutoSpinAttack()
                                        + ", speed "
                                        + champion.getAttributeValue(Attributes.MOVEMENT_SPEED)
                                        + ", player health "
                                        + player.getHealth());
                    }
                    DungeonChampions.tick(level, champion);
                    final Vec3 leap = champion.getDeltaMovement();
                    helper.assertTrue(
                            champion.isAutoSpinAttack()
                                    && champion.getPose() == Pose.STANDING
                                    && leap.x > 0.5
                                    && leap.y > 0.0
                                    && champion.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.0,
                            "The pounce must spin toward the player: spin "
                                    + champion.isAutoSpinAttack()
                                    + ", pose "
                                    + champion.getPose()
                                    + ", motion "
                                    + leap);
                    champion.snapTo(player.getX() - 0.8, player.getY(), player.getZ());
                    DungeonChampions.tick(level, champion);
                    helper.assertTrue(
                            player.getHealth() < player.getMaxHealth()
                                    && champion.isSwinging()
                                    && !champion.isAutoSpinAttack(),
                            "A pounce that reaches the player must swing and hit, then stop"
                                    + " spinning: health "
                                    + player.getHealth()
                                    + ", swinging "
                                    + champion.isSwinging()
                                    + ", spin "
                                    + champion.isAutoSpinAttack());
                    champion.snapTo(at.x, at.y, at.z);
                    int waited = 0;
                    while (!DungeonChampions.state(champion).windingUp() && waited < 200) {
                        DungeonChampions.tick(level, champion);
                        waited++;
                    }
                    helper.assertTrue(
                            Math.abs(waited - DungeonChampions.cooldownFor(3)) <= 2,
                            "A tier-3 champion must wait its cooldown of "
                                    + DungeonChampions.cooldownFor(3)
                                    + " ticks before the next pounce, waited "
                                    + waited);
                    champion.discard();
                    helper.succeed();
                });
    }

    /**
     * A crushing champion marks its ring and hops during the wind-up, then swings down into a smash
     * that hurts and throws a player inside the ring and leaves one outside alone.
     */
    public static void crushingChampionHopsThenSlams(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Vec3 at = floor(helper);
        final Mob champion = champion(helper, DungeonChampions.EnumKind.CRUSHING, 3, at, null);
        withPlayer(
                helper,
                inside ->
                        withPlayer(
                                helper,
                                outside -> slamBoth(helper, level, at, champion, inside, outside)));
    }

    /**
     * Past tier 17 a champion's cooldown is spent, so it attacks once per 20-tick wind-up however
     * deep it is; the 5 ticks each further tier would have taken off become damage instead (Thomas,
     * 16 Nov 2026: no caps on scaling). A tier-21 champion has 20 ticks owed on top of its 20-tick
     * wind-up: its slam and its pounce deal twice the hit its attack damage and tier give, even
     * when twice its attack damage is past vanilla's 2048 (Attributes.java:17), and its pull, which
     * has no hit of its own, lands the owed attack as one hit. A tier-17 pull still deals nothing.
     * The player resists every hit (Resistance V, LivingEntity.java:1921-1922), so the amount each
     * hit asked for is read from {@code lastHurt}, which vanilla records before armour and effects
     * (LivingEntity.java:1228).
     */
    public static void deepTierChampionAttackRateBecomesDamage(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Vec3 at = floor(helper);
        withPlayer(
                helper,
                player -> {
                    player.addEffect(
                            new MobEffectInstance(
                                    MobEffects.RESISTANCE, MobEffectInstance.INFINITE_DURATION, 4));
                    helper.assertTrue(
                            DungeonChampions.cooldownFor(17) == 0
                                    && DungeonChampions.cooldownFor(21) == 0,
                            "Tiers 17 and 21 must have no cooldown left");

                    final Mob crushing =
                            champion(helper, DungeonChampions.EnumKind.CRUSHING, 21, at, null);
                    crushing.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1500.0);
                    crushing.setTarget(player);
                    player.teleportTo(at.x + 2.0, at.y, at.z);
                    final float slam =
                            askedHit(level, player, crushing, DungeonChampions.WIND_UP_TICKS);
                    final float slamHit = hit(level, crushing);
                    helper.assertTrue(
                            Math.abs(slam / slamHit - 2.0F) < 1.0E-4F,
                            "A tier 21 slam from 1500 attack damage must ask for twice its "
                                    + slamHit
                                    + " hit, past vanilla's 2048, asked for "
                                    + slam);
                    crushing.discard();

                    final Mob leaping =
                            champion(helper, DungeonChampions.EnumKind.LEAPING, 21, at, null);
                    leaping.setTarget(player);
                    leaping.setOnGround(true);
                    player.teleportTo(at.x + 6.0, at.y, at.z);
                    askedHit(level, player, leaping, DungeonChampions.WIND_UP_TICKS);
                    leaping.snapTo(player.getX() - 0.8, player.getY(), player.getZ());
                    final float pounce = askedHit(level, player, leaping, 0);
                    final float pounceHit = hit(level, leaping);
                    helper.assertTrue(
                            Math.abs(pounce / pounceHit - 2.0F) < 1.0E-4F,
                            "A tier 21 pounce must ask for twice its "
                                    + pounceHit
                                    + " hit, asked for "
                                    + pounce);
                    leaping.discard();

                    for (final int tier : new int[] {17, 21}) {
                        final Mob grasping =
                                champion(
                                        helper, DungeonChampions.EnumKind.GRASPING, tier, at, null);
                        grasping.setTarget(player);
                        player.teleportTo(at.x + 7.0, at.y, at.z);
                        player.setDeltaMovement(Vec3.ZERO);
                        final float pull =
                                askedHit(level, player, grasping, DungeonChampions.WIND_UP_TICKS);
                        final float pullHit = hit(level, grasping);
                        final float wanted = tier == 21 ? pullHit : 0.0F;
                        helper.assertTrue(
                                Math.abs(pull - wanted) < 1.0E-3F * Math.max(1.0F, wanted)
                                        && player.getDeltaMovement().x < -0.5,
                                "A tier %d pull must yank the player and ask for a hit of %s,"
                                                .formatted(tier, wanted)
                                        + " asked for "
                                        + pull
                                        + ", player motion "
                                        + player.getDeltaMovement());
                        grasping.discard();
                    }
                    helper.succeed();
                });
    }

    /**
     * Ticks {@code champion} {@code ticks} times and once more, from a player that has not been
     * hit, and answers the damage the hits of those ticks asked {@code player} to take.
     */
    private static float askedHit(
            final @NotNull ServerLevel level,
            final @NotNull ServerPlayer player,
            final @NotNull Mob champion,
            final int ticks) {
        player.damageCooldownTime = 0;
        setLastHurt(player, 0.0F);
        for (int tick = 0; tick <= ticks; tick++) {
            DungeonChampions.tick(level, champion);
        }
        return lastHurt(player);
    }

    /** The hit {@code champion}'s attack damage and tier give, before its attack rate. */
    private static float hit(final @NotNull ServerLevel level, final @NotNull Mob champion) {
        return DungeonMobEffects.scaledDamage(
                level.damageSources().mobAttack(champion),
                (float) champion.getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    private static float lastHurt(final @NotNull LivingEntity entity) {
        return ((LivingEntityAccessMixin) entity).procedural_dungeon$lastHurt();
    }

    private static void setLastHurt(final @NotNull LivingEntity entity, final float value) {
        ((LivingEntityAccessMixin) entity).procedural_dungeon$setLastHurt(value);
    }

    private static void slamBoth(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull Vec3 at,
            final @NotNull Mob champion,
            final @NotNull ServerPlayer player,
            final @NotNull ServerPlayer outside) {
        outside.teleportTo(at.x - 6.0, at.y, at.z);
        champion.setTarget(player);
        player.teleportTo(at.x + 2.0, at.y, at.z);
        boolean hopped = false;
        for (int tick = 0; tick < DungeonChampions.WIND_UP_TICKS; tick++) {
            DungeonChampions.tick(level, champion);
            hopped |= champion.getDeltaMovement().y > 0.3;
            helper.assertTrue(
                    DungeonChampions.state(champion).windingUp()
                            && player.getHealth() == player.getMaxHealth(),
                    "Wind-up tick " + tick + " must hurt nobody");
        }
        helper.assertTrue(hopped, "A crushing champion must hop before it slams");
        DungeonChampions.tick(level, champion);
        helper.assertTrue(
                champion.isSwinging()
                        && player.getHealth() < player.getMaxHealth()
                        && player.getDeltaMovement().y > 0.5
                        && player.getDeltaMovement().x > 0.0,
                "The slam must swing, then hurt and throw the player inside its ring: swinging "
                        + champion.isSwinging()
                        + ", health "
                        + player.getHealth()
                        + ", motion "
                        + player.getDeltaMovement());
        helper.assertTrue(
                outside.getHealth() == outside.getMaxHealth(),
                "The slam must leave a player outside its ring alone");
        champion.discard();
        helper.succeed();
    }

    /**
     * A grasping champion stands still for the whole wind-up, then swings and pulls its target
     * toward itself. It glows throughout and after, as every champion does.
     */
    public static void graspingChampionGlowsThenPulls(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Vec3 at = floor(helper);
        final Mob champion = champion(helper, DungeonChampions.EnumKind.GRASPING, 3, at, null);
        withPlayer(
                helper,
                player -> {
                    champion.setTarget(player);
                    // The test's 8-block structure (Fabric's empty.snbt) is walled in barriers
                    // (GameTestInfo.java:75, TestInstanceBlockEntity.java:363-396), the wall 8
                    // blocks east of the champion, and a pull needs a line of sight: the player
                    // stands inside.
                    player.teleportTo(at.x + 7.0, at.y, at.z);
                    player.setDeltaMovement(Vec3.ZERO);
                    for (int tick = 0; tick < DungeonChampions.WIND_UP_TICKS; tick++) {
                        DungeonChampions.tick(level, champion);
                        helper.assertTrue(
                                DungeonChampions.state(champion).windingUp()
                                        && champion.hasGlowingTag()
                                        && player.getDeltaMovement().x == 0.0
                                        && !champion.isSwinging(),
                                "Wind-up tick "
                                        + tick
                                        + " must wind up, glow and leave the player be: winding up "
                                        + DungeonChampions.state(champion).windingUp()
                                        + ", glowing "
                                        + champion.hasGlowingTag()
                                        + ", player motion "
                                        + player.getDeltaMovement());
                    }
                    DungeonChampions.tick(level, champion);
                    helper.assertTrue(
                            champion.isSwinging()
                                    && champion.hasGlowingTag()
                                    && player.getDeltaMovement().x < -0.5
                                    && player.getDeltaMovement().y > 0.0,
                            "The pull must swing and yank the player toward the champion: swinging "
                                    + champion.isSwinging()
                                    + ", glowing "
                                    + champion.hasGlowingTag()
                                    + ", player motion "
                                    + player.getDeltaMovement());
                    champion.discard();
                    helper.succeed();
                });
    }

    /**
     * Every champion glows for good, after a reload too, in its mob type's colour (A-1102). A
     * vanilla client outlines a glowing entity in its team's colour ({@code
     * EntityRenderer.java:240-241}, {@code Entity.java:338-340}), so a player who starts to see a
     * champion is sent that colour's team once and the champion as its member; the server's own
     * scoreboard gets no team. An ordinary mob sends no team at all.
     */
    public static void championsGlowInTheirMobsColour(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Vec3 at = floor(helper);
        final Mob first = champion(helper, DungeonChampions.EnumKind.LEAPING, 3, at, null);
        final Mob second = champion(helper, DungeonChampions.EnumKind.GRASPING, 3, at, null);
        helper.assertTrue(first.hasGlowingTag() && second.hasGlowingTag(), "A champion must glow");
        helper.assertTrue(
                DungeonGameTestSuite.reloaded(level, first).hasGlowingTag(),
                "A champion must still glow after a reload");
        final Mob plain = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.SPAWNER);
        plain.snapTo(at.x, at.y, at.z);
        plain.setNoAi(true);
        level.addFreshEntity(plain);

        // Written out, so that changing a colour is a decision this test notices.
        final List<EntityType<?>> types =
                List.of(
                        EntityTypes.ZOMBIE,
                        EntityTypes.SKELETON,
                        EntityTypes.BLAZE,
                        EntityTypes.SLIME,
                        EntityTypes.ENDERMAN);
        final List<TeamColor> colours =
                List.of(
                        TeamColor.DARK_GREEN,
                        TeamColor.GRAY,
                        TeamColor.GOLD,
                        TeamColor.GREEN,
                        TeamColor.DARK_GRAY);
        for (int index = 0; index < types.size(); index++) {
            final TeamColor colour = DungeonChampions.glowColour(types.get(index));
            helper.assertTrue(
                    colour == colours.get(index),
                    types.get(index)
                            + " champions must glow "
                            + colours.get(index)
                            + ", glow "
                            + colour);
        }
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            for (int tier = 1; tier <= 5; tier++) {
                for (final EnumDungeonTheme.WeightedEntitySpec spec :
                        DungeonMobTiers.pool(theme, tier)) {
                    final EntityType<?> type =
                            BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(spec.entity()));
                    final TeamColor colour = DungeonChampions.glowColour(type);
                    helper.assertTrue(
                            colour != DungeonChampions.DEFAULT_GLOW && colour != TeamColor.BLACK,
                            spec.entity()
                                    + " from "
                                    + theme
                                    + " needs a glow colour of its own that shows, has "
                                    + colour);
                }
            }
        }

        final ServerPlayer player = GameTestPlayers.mockServerPlayerInLevel(helper);
        final EmbeddedChannel channel = DungeonGameTestSuite.channelOf(player);
        channel.flushOutbound();
        channel.outboundMessages().clear();
        first.startSeenByPlayer(player);
        second.startSeenByPlayer(player);
        plain.startSeenByPlayer(player);
        channel.flushOutbound();
        final List<ClientboundSetPlayerTeamPacket> sent = new ArrayList<>();
        for (final Object message : channel.outboundMessages()) {
            if (message instanceof ClientboundSetPlayerTeamPacket packet) {
                sent.add(packet);
            }
        }
        final String team = DungeonChampions.glowTeam(TeamColor.DARK_GREEN);
        helper.assertTrue(
                sent.size() == 3,
                "Two zombie champions and a plain zombie must send one team and two members, sent "
                        + sent.size()
                        + " team packets");
        final ClientboundSetPlayerTeamPacket created = sent.get(0);
        helper.assertTrue(
                created.getName().equals(team)
                        && created.getTeamAction() == ClientboundSetPlayerTeamPacket.Action.ADD
                        && created.getParameters()
                                        .flatMap(ClientboundSetPlayerTeamPacket.Parameters::color)
                                        .orElse(null)
                                == TeamColor.DARK_GREEN,
                "The first packet must create " + team + " in dark green");
        for (int index = 1; index < 3; index++) {
            final Mob member = index == 1 ? first : second;
            final ClientboundSetPlayerTeamPacket joined = sent.get(index);
            helper.assertTrue(
                    joined.getName().equals(team)
                            && joined.getTeamAction() == null
                            && joined.getPlayerAction() == ClientboundSetPlayerTeamPacket.Action.ADD
                            && joined.getPlayers().equals(List.of(member.getScoreboardName())),
                    "Packet "
                            + index
                            + " must add the champion to "
                            + team
                            + ", adds "
                            + joined.getPlayers());
        }
        helper.assertTrue(
                level.getScoreboard().getPlayerTeam(team) == null && first.getTeam() == null,
                "The server's own scoreboard must get no glow team");
        first.discard();
        second.discard();
        plain.discard();
        helper.succeed();
    }

    /**
     * A champion with its AI runs its attack from its own AI step: a leaping champion with a target
     * in pouncing range crouches by itself.
     */
    public static void championsAttackOnTheirOwnTicks(final @NotNull GameTestHelper helper) {
        final Vec3 at = floor(helper);
        final Mob champion = champion(helper, DungeonChampions.EnumKind.LEAPING, 3, at, null);
        withPlayer(
                helper,
                player -> {
                    player.teleportTo(at.x + 7.0, at.y, at.z);
                    // Its AI wakes with the player in range: a zombie with AI strolls while the
                    // mock player loads (Zombie.java:135) and can stop within POUNCE_MIN of where
                    // the player lands, then chase it and never pounce.
                    champion.setNoAi(false);
                    champion.setNoGravity(false);
                    champion.setTarget(player);
                    helper.succeedWhen(
                            () ->
                                    helper.assertTrue(
                                            DungeonChampions.state(champion).windingUp()
                                                    || champion.isAutoSpinAttack(),
                                            "A leaping champion with AI never began a pounce"));
                });
    }

    /**
     * The vexes an evoker of a tier-5 floor summons carry the floor's mark: the tier's armour, the
     * tier tag that keeps the mark after a reload, and a life half again vanilla's. The summon is
     * replayed as the evoker's spell makes it ({@code Evoker.java:256-263}: create, finalize,
     * owner, bound origin, life), and a vex with no dungeon owner stays vanilla's.
     */
    public static void evokerVexesCarryTheFloorsMark(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Vec3 at = floor(helper);
        final BlockPos pos = BlockPos.containing(at);
        final Mob evoker = EntityTypes.EVOKER.create(level, EntitySpawnReason.SPAWNER);
        evoker.snapTo(at.x, at.y, at.z);
        evoker.setNoAi(true);
        DungeonMobEffects.apply(evoker, 5, EnumDungeonTheme.COBBLESTONE, pos);
        level.addFreshEntity(evoker);
        final Vex marked = summon(level, evoker, pos, 600);
        final Vex plain = summon(level, null, pos, 600);
        final double armour = marked.getAttributeValue(Attributes.ARMOR);
        final double plainArmour = plain.getAttributeValue(Attributes.ARMOR);
        helper.assertTrue(
                armour >= plainArmour + DungeonMobEffects.ARMOUR_AT_TOP_TIER,
                "A tier-5 evoker's vex must wear the tier's armour: plain "
                        + plainArmour
                        + ", summoned "
                        + armour);
        helper.assertTrue(
                DungeonMobEffects.tierOf(marked) == 5,
                "A tier-5 evoker's vex must carry tier 5, carries "
                        + DungeonMobEffects.tierOf(marked));
        final int life = ((VexAccessMixin) marked).procedural_dungeon$limitedLifeTicks();
        final int plainLife = ((VexAccessMixin) plain).procedural_dungeon$limitedLifeTicks();
        helper.assertTrue(
                life == 900 && plainLife == 600,
                "A tier-5 evoker's vex must live half again as long (900 of 600 ticks), lives "
                        + life
                        + "; one with no dungeon owner must keep 600, keeps "
                        + plainLife);
        final Mob back = DungeonGameTestSuite.reloaded(level, marked);
        final int backLife = ((VexAccessMixin) back).procedural_dungeon$limitedLifeTicks();
        helper.assertTrue(
                back.getAttributeValue(Attributes.ARMOR) == armour
                        && backLife == 900
                        && DungeonMobEffects.tierOf(back) == 5,
                "A reload must keep the vex's mark once, not add it again: armour "
                        + back.getAttributeValue(Attributes.ARMOR)
                        + ", life "
                        + backLife
                        + ", tier "
                        + DungeonMobEffects.tierOf(back));
        evoker.discard();
        helper.succeed();
    }

    /** A vex summoned for {@code owner} (none if null) the way the evoker's spell summons one. */
    private static @NotNull Vex summon(
            final @NotNull ServerLevel level,
            final @Nullable Mob owner,
            final @NotNull BlockPos pos,
            final int life) {
        final Vex vex = EntityTypes.VEX.create(level, EntitySpawnReason.MOB_SUMMONED);
        vex.snapTo(pos, 0.0F, 0.0F);
        vex.finalizeSpawn(
                level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.MOB_SUMMONED, null);
        if (owner != null) {
            vex.setOwner(owner);
        }
        vex.setBoundOrigin(pos);
        vex.setLimitedLife(life);
        return vex;
    }

    /** Empty when {@code champion} looks as a champion of {@code kind} must, or what is wrong. */
    private static @NotNull String lookProblem(
            final @NotNull Mob champion, final DungeonChampions.@NotNull EnumKind kind) {
        final Component name = champion.getCustomName();
        if (!champion.isCustomNameVisible() || name == null) {
            return "its name must always show";
        }
        if (!name.getString().startsWith(kind.title + " ")
                || !name.getString().endsWith(" Champion")
                || !TextColor.fromLegacyFormat(kind.nameColour)
                        .equals(name.getStyle().getColor())) {
            return "its name must be its kind's title in its colour, is " + name;
        }
        final int colour = kind.dye.getTextureDiffuseColor() & 0xFFFFFF;
        for (final EquipmentSlot slot : ARMOUR) {
            final ItemStack piece = champion.getItemBySlot(slot);
            final DyedItemColor dyed = piece.get(DataComponents.DYED_COLOR);
            final ItemAttributeModifiers modifiers = piece.get(DataComponents.ATTRIBUTE_MODIFIERS);
            if (piece.isEmpty() || !piece.hasFoil()) {
                return slot + " must wear glinting armour, wears " + piece;
            }
            if (dyed == null || dyed.rgb() != colour) {
                return slot + " must be dyed " + Integer.toHexString(colour) + ", is " + dyed;
            }
            if (modifiers == null || !modifiers.modifiers().isEmpty()) {
                return slot + " must add no armour, adds " + modifiers;
            }
            if (champion.getDropChances().byEquipment(slot) != 0.0F) {
                return slot + " must never drop";
            }
        }
        return "";
    }

    /** A stone floor under the test's origin, and the point a mob stands on in its middle. */
    private static @NotNull Vec3 floor(final @NotNull GameTestHelper helper) {
        final BlockPos base = helper.absolutePos(new BlockPos(0, 1, 0));
        for (int x = -8; x <= 12; x++) {
            for (int z = -2; z <= 2; z++) {
                helper.getLevel()
                        .setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
            }
        }
        return Vec3.atBottomCenterOf(base);
    }

    /**
     * A tier-{@code tier} champion of {@code kind}, a grown zombie with no AI and no gravity, at
     * {@code at}. {@code before} runs on the zombie before it becomes a champion.
     */
    private static @NotNull Mob champion(
            final @NotNull GameTestHelper helper,
            final DungeonChampions.@NotNull EnumKind kind,
            final int tier,
            final @NotNull Vec3 at,
            final @Nullable Consumer<Mob> before) {
        final ServerLevel level = helper.getLevel();
        for (int attempt = 0; attempt < 300; attempt++) {
            final Mob zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.SPAWNER);
            if (zombie == null || DungeonMobEffects.eliteKind(zombie) != kind) {
                continue;
            }
            zombie.snapTo(at.x, at.y, at.z);
            zombie.setNoAi(true);
            zombie.setNoGravity(true);
            // The mock player joins at 0, 0, 0 and comes here only once it can be hurt; a monster
            // more than 128 blocks from every player is discarded on its next tick unless it is
            // persistent (Mob.java:685-697, MobCategory.java:7).
            zombie.setPersistenceRequired();
            if (before != null) {
                before.accept(zombie);
            }
            DungeonMobEffects.makeElite(
                    zombie, tier, EnumDungeonTheme.COBBLESTONE, BlockPos.containing(at));
            level.addFreshEntity(zombie);
            return zombie;
        }
        throw new IllegalStateException("No " + kind + " champion in 300 zombies");
    }

    /** Runs {@code body} with a vulnerable survival player, once the world is on Normal. */
    private static void withPlayer(
            final @NotNull GameTestHelper helper, final @NotNull Consumer<ServerPlayer> body) {
        helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
        final ServerPlayer player = GameTestPlayers.mockSurvivalPlayerInLevel(helper);
        player.getAbilities().invulnerable = false;
        whenVulnerable(helper, player, 0, () -> body.accept(player));
    }

    /**
     * Waits out the join invulnerability a mock player carries: a player whose client never loads
     * refuses every damage source for 60 ticks, so a hit before then measures nothing.
     */
    private static void whenVulnerable(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerPlayer player,
            final int waited,
            final @NotNull Runnable action) {
        if (player.connection.hasClientLoaded()) {
            action.run();
            return;
        }
        helper.assertTrue(waited < 100, "The mock player never became vulnerable");
        helper.runAfterDelay(1, () -> whenVulnerable(helper, player, waited + 1, action));
    }
}

package com.github.brainage04.procedural_dungeon.guardian;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonEvents;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.rule.DungeonGameRules;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Rotation;
import org.jetbrains.annotations.NotNull;

/**
 * Placeholder guardians of the boss and miniboss rooms: a vanilla mob with tier-scaled health and
 * gear. Room templates mark the spawn point with a data structure block whose metadata is {@link
 * #marker()}.
 */
public enum EnumDungeonGuardian {
    BOSS("boss", EntityTypes.WITHER_SKELETON, "Dungeon Warden", 60.0, 40.0, true, 1.0),
    MINIBOSS("miniboss", EntityTypes.VINDICATOR, "Dungeon Sentinel", 30.0, 15.0, false, 0.8);

    public static final @NotNull String TAG = ProceduralDungeon.MOD_ID + ".guardian";

    /**
     * Prefix of the tag holding the guardian's spawn point (a packed block position), which ties it
     * to its room.
     */
    public static final @NotNull String HOME_TAG_PREFIX =
            ProceduralDungeon.MOD_ID + ".guardian_home=";

    /**
     * Prefix of the tag holding the tier a guardian spawned at, so what it does with its own
     * strength (a shockwave's damage, an enrage) scales with the dungeon it guards.
     */
    public static final @NotNull String TIER_TAG_PREFIX =
            ProceduralDungeon.MOD_ID + ".guardian_tier=";

    /** Attack damage a guardian gains for each tier past the deepest built tier. */
    public static final double ATTACK_PER_DEEP_TIER = 1.0;

    private static final double BLOCK_CENTER_OFFSET = 0.5;
    private static final @NotNull Identifier DEEP_ATTACK_ID =
            ProceduralDungeon.of("guardian_deep_tier_attack");

    private final @NotNull String name;
    private final @NotNull EntityType<? extends Mob> type;
    private final @NotNull String displayName;
    private final double baseHealth;
    private final double healthPerTier;
    private final boolean armored;
    private final double knockbackResistance;

    EnumDungeonGuardian(
            final @NotNull String name,
            final @NotNull EntityType<? extends Mob> type,
            final @NotNull String displayName,
            final double baseHealth,
            final double healthPerTier,
            final boolean armored,
            final double knockbackResistance) {
        this.name = name;
        this.type = type;
        this.displayName = displayName;
        this.baseHealth = baseHealth;
        this.healthPerTier = healthPerTier;
        this.armored = armored;
        this.knockbackResistance = knockbackResistance;
    }

    /**
     * The fraction of a hit's knockback this guardian ignores, 0 to 1. Vanilla scales every knock
     * by it for a living entity, in any combat mode, so the boss cannot be pushed anywhere and the
     * miniboss keeps a fifth of each knock: a party can no longer pin a guardian in a corner and
     * hit it from outside its own reach without an answer.
     */
    public double knockbackResistance() {
        return this.knockbackResistance;
    }

    public @NotNull String marker() {
        return ProceduralDungeon.of(this.name).toString();
    }

    public static @NotNull Optional<EnumDungeonGuardian> fromMarker(
            final @NotNull String metadata) {
        for (final EnumDungeonGuardian guardian : values()) {
            if (guardian.marker().equals(metadata)) {
                return Optional.of(guardian);
            }
        }
        return Optional.empty();
    }

    /** The guardian {@code mob} is, judged by its tag and type. */
    public static @NotNull Optional<EnumDungeonGuardian> of(final @NotNull Mob mob) {
        if (!mob.entityTags().contains(TAG)) {
            return Optional.empty();
        }
        for (final EnumDungeonGuardian guardian : values()) {
            if (guardian.type == mob.getType()) {
                return Optional.of(guardian);
            }
        }
        return Optional.empty();
    }

    public boolean boss() {
        return this == BOSS;
    }

    public double maxHealth(final int tier) {
        return this.baseHealth + this.healthPerTier * tier;
    }

    /**
     * The attack damage a guardian of {@code tier} gains over the deepest built tier's: {@link
     * #ATTACK_PER_DEEP_TIER} a tier, in place of a better sword than netherite.
     */
    public static double attackBonus(final int tier) {
        return ATTACK_PER_DEEP_TIER * Math.max(0, tier - EnumDungeonTier.values().length);
    }

    /** The attack bonus {@code guardian} carries from its tier, or 0. */
    public static double attackBonus(final @NotNull Mob guardian) {
        final AttributeInstance damage = guardian.getAttribute(Attributes.ATTACK_DAMAGE);
        final AttributeModifier modifier =
                damage == null ? null : damage.getModifier(DEEP_ATTACK_ID);
        return modifier == null ? 0.0 : modifier.amount();
    }

    /**
     * Spawns the guardian standing on {@code pos}, facing the room entrance (template north).
     *
     * @return the spawned guardian, or empty if its entity type could not be created
     */
    public @NotNull Optional<Mob> spawn(
            final @NotNull ServerLevelAccessor level,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation,
            final int requestedTier) {
        final Mob mob = this.type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (mob == null) {
            return Optional.empty();
        }

        final int tierNumber = Math.max(1, requestedTier);
        // Netherite, tier 5's gear, is vanilla's last material, so a deeper guardian wears it too.
        final EnumDungeonTier gear =
                EnumDungeonTier.values()[Math.min(tierNumber, EnumDungeonTier.values().length) - 1];
        final float yaw = rotation.rotate(Direction.NORTH).toYRot();
        mob.snapTo(
                pos.getX() + BLOCK_CENTER_OFFSET,
                pos.getY(),
                pos.getZ() + BLOCK_CENTER_OFFSET,
                yaw,
                0.0F);
        mob.setYHeadRot(yaw);
        mob.finalizeSpawn(
                level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);

        final AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(this.maxHealth(tierNumber));
        }
        final AttributeInstance attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null && attackBonus(tierNumber) > 0.0) {
            attack.addOrReplacePermanentModifier(
                    new AttributeModifier(
                            DEEP_ATTACK_ID,
                            attackBonus(tierNumber),
                            AttributeModifier.Operation.ADD_VALUE));
        }
        final AttributeInstance resistance = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (resistance != null) {
            resistance.setBaseValue(this.knockbackResistance);
        }
        mob.setHealth(mob.getMaxHealth());
        equip(mob, EquipmentSlot.MAINHAND, gear.sword);
        if (this.armored) {
            equip(mob, EquipmentSlot.HEAD, gear.helmet);
            equip(mob, EquipmentSlot.CHEST, gear.chestplate);
            equip(mob, EquipmentSlot.LEGS, gear.leggings);
            equip(mob, EquipmentSlot.FEET, gear.boots);
        }
        mob.setCustomName(Component.literal(this.displayName));
        // The name stays, so death messages still name the guardian; only the always-visible tag is
        // a switch, because
        // a client renders it from 64 blocks away, through walls, and so gives the boss room away.
        mob.setCustomNameVisible(
                level.getLevel().getGameRules().get(DungeonGameRules.GUARDIAN_NAME_TAGS));
        mob.setPersistenceRequired();
        mob.addTag(TAG);
        mob.addTag(HOME_TAG_PREFIX + pos.asLong());
        mob.addTag(TIER_TAG_PREFIX + tierNumber);
        level.addFreshEntityWithPassengers(mob);
        DungeonEvents.guardianSpawned(level.getLevel(), mob, this.boss());
        if (this.boss()) {
            GuardianBossBar.adopt(level.getLevel(), mob);
        }
        return Optional.of(mob);
    }

    /**
     * The spawn point of a guardian, or empty for any other mob and for guardians spawned before
     * homes were tagged.
     */
    public static @NotNull Optional<BlockPos> home(final @NotNull Mob mob) {
        if (!mob.entityTags().contains(TAG)) {
            return Optional.empty();
        }
        for (final String tag : mob.entityTags()) {
            if (tag.startsWith(HOME_TAG_PREFIX)) {
                try {
                    return Optional.of(
                            BlockPos.of(Long.parseLong(tag.substring(HOME_TAG_PREFIX.length()))));
                } catch (NumberFormatException ignored) {
                    return Optional.empty();
                }
            }
        }
        return Optional.empty();
    }

    /**
     * The tier a guardian spawned at, or 1 for a guardian tagged before tiers were recorded, so its
     * own answers scale with its dungeon.
     */
    public static int tier(final @NotNull Mob mob) {
        if (!mob.entityTags().contains(TAG)) {
            return 1;
        }
        for (final String tag : mob.entityTags()) {
            if (tag.startsWith(TIER_TAG_PREFIX)) {
                try {
                    return Integer.parseInt(tag.substring(TIER_TAG_PREFIX.length()));
                } catch (NumberFormatException ignored) {
                    return 1;
                }
            }
        }
        return 1;
    }

    private static void equip(
            final @NotNull Mob mob, final @NotNull EquipmentSlot slot, final @NotNull Item item) {
        mob.setItemSlot(slot, new ItemStack(item));
        mob.setDropChance(slot, 0.0F);
    }
}

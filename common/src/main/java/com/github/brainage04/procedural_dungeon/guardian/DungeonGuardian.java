package com.github.brainage04.procedural_dungeon.guardian;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonEvents;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonTier;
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

/**
 * Placeholder guardians of the boss and miniboss rooms: a vanilla mob with tier-scaled health and
 * gear. Room templates mark the spawn point with a data structure block whose metadata is {@link
 * #marker()}.
 */
public enum DungeonGuardian {
    BOSS("boss", EntityTypes.WITHER_SKELETON, "Dungeon Warden", 60.0, 40.0, true, 1.0),
    MINIBOSS("miniboss", EntityTypes.VINDICATOR, "Dungeon Sentinel", 30.0, 15.0, false, 0.8);

    public static final String TAG = ProceduralDungeon.MOD_ID + ".guardian";

    /**
     * Prefix of the tag holding the guardian's spawn point (a packed block position), which ties it
     * to its room.
     */
    public static final String HOME_TAG_PREFIX = ProceduralDungeon.MOD_ID + ".guardian_home=";

    /**
     * Prefix of the tag holding the tier a guardian spawned at, so what it does with its own
     * strength (a shockwave's damage, an enrage) scales with the dungeon it guards.
     */
    public static final String TIER_TAG_PREFIX = ProceduralDungeon.MOD_ID + ".guardian_tier=";

    /** Attack damage a guardian gains for each tier past the deepest built tier. */
    public static final double ATTACK_PER_DEEP_TIER = 1.0;

    private static final Identifier DEEP_ATTACK_ID =
            ProceduralDungeon.of("guardian_deep_tier_attack");

    private final String name;
    private final EntityType<? extends Mob> type;
    private final String displayName;
    private final double baseHealth;
    private final double healthPerTier;
    private final boolean armored;
    private final double knockbackResistance;

    DungeonGuardian(
            String name,
            EntityType<? extends Mob> type,
            String displayName,
            double baseHealth,
            double healthPerTier,
            boolean armored,
            double knockbackResistance) {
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
        return knockbackResistance;
    }

    public String marker() {
        return ProceduralDungeon.of(name).toString();
    }

    public static Optional<DungeonGuardian> fromMarker(String metadata) {
        for (DungeonGuardian guardian : values()) {
            if (guardian.marker().equals(metadata)) {
                return Optional.of(guardian);
            }
        }
        return Optional.empty();
    }

    /** The guardian {@code mob} is, judged by its tag and type. */
    public static Optional<DungeonGuardian> of(Mob mob) {
        if (!mob.entityTags().contains(TAG)) {
            return Optional.empty();
        }
        for (DungeonGuardian guardian : values()) {
            if (guardian.type == mob.getType()) {
                return Optional.of(guardian);
            }
        }
        return Optional.empty();
    }

    public boolean boss() {
        return this == BOSS;
    }

    public double maxHealth(int tier) {
        return baseHealth + healthPerTier * tier;
    }

    /**
     * The attack damage a guardian of {@code tier} gains over the deepest built tier's: {@link
     * #ATTACK_PER_DEEP_TIER} a tier, in place of a better sword than netherite.
     */
    public static double attackBonus(int tier) {
        return ATTACK_PER_DEEP_TIER * Math.max(0, tier - DungeonTier.values().length);
    }

    /** The attack bonus {@code guardian} carries from its tier, or 0. */
    public static double attackBonus(Mob guardian) {
        AttributeInstance damage = guardian.getAttribute(Attributes.ATTACK_DAMAGE);
        AttributeModifier modifier = damage == null ? null : damage.getModifier(DEEP_ATTACK_ID);
        return modifier == null ? 0.0 : modifier.amount();
    }

    /**
     * The share of a hit's health loss {@code mob} takes: 1, or for a guardian whose tier and
     * health scale ask for more health than vanilla allows, its maximum health over the health it
     * asked for. Vanilla stops maximum health at 1024 (Attributes.java:68-70, clamped on every read
     * by AttributeInstance.java:165), so a deeper guardian reads 1024 and loses health in this
     * proportion instead: it takes as many hits as its full health would, and a boss bar, which
     * shows health over maximum health, still shows the share it has left.
     */
    public static float damageTakenScale(Mob mob) {
        if (!mob.entityTags().contains(TAG)) {
            return 1.0F;
        }
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) {
            return 1.0F;
        }
        double asked = unclampedValue(health);
        double max = health.getValue();
        return asked > max ? (float) (max / asked) : 1.0F;
    }

    /**
     * {@code instance}'s value before the attribute's range clamps it: AttributeInstance's own sum
     * (AttributeInstance.java:148-165) without its last step, sanitizeValue, since vanilla offers
     * no unclamped value.
     */
    private static double unclampedValue(AttributeInstance instance) {
        double base = instance.getBaseValue();
        for (AttributeModifier modifier : instance.getModifiers()) {
            if (modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                base += modifier.amount();
            }
        }
        double value = base;
        for (AttributeModifier modifier : instance.getModifiers()) {
            if (modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) {
                value += base * modifier.amount();
            }
        }
        for (AttributeModifier modifier : instance.getModifiers()) {
            if (modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) {
                value *= 1.0 + modifier.amount();
            }
        }
        return value;
    }

    /**
     * Spawns the guardian standing on {@code pos}, facing the room entrance (template north).
     *
     * @return the spawned guardian, or empty if its entity type could not be created
     */
    public Optional<Mob> spawn(
            ServerLevelAccessor level, BlockPos pos, Rotation rotation, int requestedTier) {
        Mob mob = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (mob == null) {
            return Optional.empty();
        }

        int tierNumber = Math.max(1, requestedTier);
        // Netherite, tier 5's gear, is vanilla's last material, so a deeper guardian wears it too.
        DungeonTier gear =
                DungeonTier.values()[Math.min(tierNumber, DungeonTier.values().length) - 1];
        float yaw = rotation.rotate(Direction.NORTH).toYRot();
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
        mob.setYHeadRot(yaw);
        mob.finalizeSpawn(
                level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);

        AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(maxHealth(tierNumber));
        }
        AttributeInstance attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null && attackBonus(tierNumber) > 0.0) {
            attack.addOrReplacePermanentModifier(
                    new AttributeModifier(
                            DEEP_ATTACK_ID,
                            attackBonus(tierNumber),
                            AttributeModifier.Operation.ADD_VALUE));
        }
        AttributeInstance resistance = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (resistance != null) {
            resistance.setBaseValue(knockbackResistance);
        }
        mob.setHealth(mob.getMaxHealth());
        equip(mob, EquipmentSlot.MAINHAND, gear.sword);
        if (armored) {
            equip(mob, EquipmentSlot.HEAD, gear.helmet);
            equip(mob, EquipmentSlot.CHEST, gear.chestplate);
            equip(mob, EquipmentSlot.LEGS, gear.leggings);
            equip(mob, EquipmentSlot.FEET, gear.boots);
        }
        mob.setCustomName(Component.literal(displayName));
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
        DungeonEvents.guardianSpawned(level.getLevel(), mob, boss());
        if (boss()) {
            GuardianBossBar.adopt(level.getLevel(), mob);
        }
        return Optional.of(mob);
    }

    /**
     * The spawn point of a guardian, or empty for any other mob and for guardians spawned before
     * homes were tagged.
     */
    public static Optional<BlockPos> home(Mob mob) {
        if (!mob.entityTags().contains(TAG)) {
            return Optional.empty();
        }
        for (String tag : mob.entityTags()) {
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
    public static int tier(Mob mob) {
        if (!mob.entityTags().contains(TAG)) {
            return 1;
        }
        for (String tag : mob.entityTags()) {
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

    private static void equip(Mob mob, EquipmentSlot slot, Item item) {
        mob.setItemSlot(slot, new ItemStack(item));
        mob.setDropChance(slot, 0.0F);
    }
}

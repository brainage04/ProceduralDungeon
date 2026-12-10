package com.github.brainage04.procedural_dungeon.enchantment;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.advancements.predicates.DistancePredicate;
import net.minecraft.advancements.predicates.MinMaxBounds;
import net.minecraft.advancements.predicates.NbtPredicate;
import net.minecraft.advancements.predicates.entity.EntityPredicate;
import net.minecraft.advancements.predicates.entity.EntityTypePredicate;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.random.WeightedList;
import net.minecraft.util.valueproviders.ConstantFloat;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentTarget;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.item.enchantment.effects.AddValue;
import net.minecraft.world.item.enchantment.effects.AllOf;
import net.minecraft.world.item.enchantment.effects.ApplyMobEffect;
import net.minecraft.world.item.enchantment.effects.DamageEntity;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraft.world.item.enchantment.effects.ExplodeEffect;
import net.minecraft.world.item.enchantment.effects.MultiplyValue;
import net.minecraft.world.item.enchantment.effects.PlaySoundEffect;
import net.minecraft.world.item.enchantment.effects.SpawnParticlesEffect;
import net.minecraft.world.item.enchantment.effects.SummonEntityEffect;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.level.storage.loot.LootContext.EntityTarget;
import net.minecraft.world.level.storage.loot.predicates.AllOfCondition;
import net.minecraft.world.level.storage.loot.predicates.InvertedLootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemEntityPropertyCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.floats.ContextFloatProviders;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * Enchantments only found in dungeon reward chests. They are plain data-driven enchantments, so
 * vanilla clients receive them through registry sync; their names are literal text because clients
 * have no translations for them. None of them are in the enchanting-table, trading, or random-loot
 * tags.
 */
public enum DungeonEnchantments {
    ;

    public static final @NotNull TagKey<Item> AFFLICTION_ENCHANTABLE =
            TagKey.create(Registries.ITEM, ProceduralDungeon.of("enchantable/affliction"));
    public static final @NotNull TagKey<EntityType<?>> SENSITIVE_TO_BANE_OF_THE_DEEP =
            entityTag("sensitive_to_bane_of_the_deep");
    public static final @NotNull TagKey<EntityType<?>> SENSITIVE_TO_BANE_OF_THE_NETHER =
            entityTag("sensitive_to_bane_of_the_nether");
    public static final @NotNull TagKey<EntityType<?>> SENSITIVE_TO_BANE_OF_THE_END =
            entityTag("sensitive_to_bane_of_the_end");
    public static final @NotNull TagKey<EntityType<?>> SENSITIVE_TO_BANE_OF_ILLAGERS =
            entityTag("sensitive_to_bane_of_illagers");

    /**
     * The vanilla damage enchantments that enchant-with-levels loot may roll; unlike {@code
     * #minecraft:exclusive_set/damage} it leaves out the dungeon banes, so those stay reward-only.
     */
    public static final @NotNull TagKey<Enchantment> LOOT_DAMAGE_OPTIONS =
            TagKey.create(Registries.ENCHANTMENT, ProceduralDungeon.of("loot_options/damage"));

    /** Volatile and Cataclysm both detonate the victim, so only one of them fits on a weapon. */
    public static final @NotNull TagKey<Enchantment> DETONATION_EXCLUSIVE =
            TagKey.create(Registries.ENCHANTMENT, ProceduralDungeon.of("exclusive_set/detonation"));

    public static final @NotNull List<Bane> BANES =
            List.of(
                    new Bane(
                            key("bane_of_the_deep"),
                            "Bane of the Deep",
                            Optional.of(SENSITIVE_TO_BANE_OF_THE_DEEP)),
                    new Bane(
                            key("bane_of_the_nether"),
                            "Bane of the Nether",
                            Optional.of(SENSITIVE_TO_BANE_OF_THE_NETHER)),
                    new Bane(
                            key("bane_of_the_end"),
                            "Bane of the End",
                            Optional.of(SENSITIVE_TO_BANE_OF_THE_END)),
                    new Bane(
                            key("bane_of_illagers"),
                            "Bane of Illagers",
                            Optional.of(SENSITIVE_TO_BANE_OF_ILLAGERS)),
                    new Bane(key("duelist"), "Duelist", Optional.empty()));
    public static final @NotNull ResourceKey<Enchantment> ANNIHILATION = key("annihilation");

    public static final @NotNull List<Affliction> AFFLICTIONS =
            List.of(
                    new Affliction(key("venom"), "Venom", MobEffects.POISON, 3.0F, 1.0F, true),
                    new Affliction(
                            key("withering"), "Withering", MobEffects.WITHER, 3.0F, 1.0F, true),
                    new Affliction(
                            key("crippling"), "Crippling", MobEffects.SLOWNESS, 2.0F, 1.0F, true),
                    new Affliction(
                            key("blinding"), "Blinding", MobEffects.BLINDNESS, 1.5F, 1.0F, false),
                    new Affliction(
                            key("eclipse"), "Eclipse", MobEffects.DARKNESS, 3.0F, 2.0F, false),
                    new Affliction(key("famine"), "Famine", MobEffects.HUNGER, 5.0F, 3.0F, true),
                    new Affliction(
                            key("infestation"),
                            "Infestation",
                            MobEffects.INFESTED,
                            5.0F,
                            5.0F,
                            false),
                    new Affliction(
                            key("updraft"), "Updraft", MobEffects.LEVITATION, 0.5F, 0.5F, true),
                    new Affliction(
                            key("drifting"),
                            "Drifting",
                            MobEffects.SLOW_FALLING,
                            3.0F,
                            2.0F,
                            false),
                    new Affliction(
                            key("sapping"), "Sapping", MobEffects.MINING_FATIGUE, 5.0F, 3.0F, true),
                    new Affliction(key("vertigo"), "Vertigo", MobEffects.NAUSEA, 4.0F, 2.0F, false),
                    new Affliction(key("oozing"), "Oozing", MobEffects.OOZING, 10.0F, 5.0F, false),
                    new Affliction(
                            key("enfeebling"),
                            "Enfeebling",
                            MobEffects.WEAKNESS,
                            3.0F,
                            1.0F,
                            true));

    public static final @NotNull ResourceKey<Enchantment> STORMCALLER = key("stormcaller");
    public static final @NotNull ResourceKey<Enchantment> VOLATILE = key("volatile");
    public static final @NotNull ResourceKey<Enchantment> CATACLYSM = key("cataclysm");
    public static final @NotNull ResourceKey<Enchantment> SIPHON = key("siphon");
    public static final @NotNull ResourceKey<Enchantment> WARDING = key("warding");
    public static final @NotNull ResourceKey<Enchantment> BLOODLUST = key("bloodlust");
    public static final @NotNull ResourceKey<Enchantment> INSIGHT = key("insight");
    public static final @NotNull ResourceKey<Enchantment> WARDENS_WRATH = key("wardens_wrath");
    public static final @NotNull ResourceKey<Enchantment> SOULBOUND = key("soulbound");

    /**
     * On-kill bursts that hit everything around the victim except the killer's allies. Vanilla
     * enchantment effects have no area form, so {@link DungeonKillEffects} applies them; their
     * enchantments carry no data-driven effects.
     */
    public static final @NotNull List<Nova> NOVAS =
            List.of(
                    new Nova(
                            key("pyre"),
                            "Pyre",
                            List.of(),
                            true,
                            ParticleTypes.FLAME,
                            SoundEvents.FIRECHARGE_USE),
                    new Nova(
                            key("plague"),
                            "Plague",
                            List.of(MobEffects.POISON),
                            false,
                            ParticleTypes.ITEM_SLIME,
                            SoundEvents.SPLASH_POTION_BREAK),
                    new Nova(
                            key("dread"),
                            "Dread",
                            List.of(MobEffects.WEAKNESS, MobEffects.SLOWNESS),
                            false,
                            ParticleTypes.SQUID_INK,
                            SoundEvents.WITHER_SHOOT));

    /** Beyond this horizontal distance a summoned lightning bolt cannot reach the attacker. */
    private static final double SAFE_LIGHTNING_DISTANCE = 4.0;

    private static final int DAMAGE_MAX_LEVEL = 5;
    private static final int STANDARD_MAX_LEVEL = 3;
    private static final int STANDARD_ANVIL_COST = 4;
    private static final int RARE_ANVIL_COST = 8;

    private static final @NotNull Enchantment.Cost BANE_MIN_COST = Enchantment.dynamicCost(5, 8);
    private static final @NotNull Enchantment.Cost BANE_MAX_COST = Enchantment.dynamicCost(25, 8);
    private static final @NotNull Enchantment.Cost STANDARD_MIN_COST =
            Enchantment.dynamicCost(10, 10);
    private static final @NotNull Enchantment.Cost STANDARD_MAX_COST =
            Enchantment.dynamicCost(40, 10);
    private static final @NotNull Enchantment.Cost SPECIAL_MIN_COST =
            Enchantment.dynamicCost(15, 10);
    private static final @NotNull Enchantment.Cost SPECIAL_MAX_COST =
            Enchantment.dynamicCost(45, 10);
    private static final @NotNull Enchantment.Cost RARE_MIN_COST = Enchantment.dynamicCost(20, 10);
    private static final @NotNull Enchantment.Cost RARE_MAX_COST = Enchantment.dynamicCost(50, 10);
    private static final @NotNull Enchantment.Cost SOULBOUND_MIN_COST =
            Enchantment.constantCost(25);
    private static final @NotNull Enchantment.Cost SOULBOUND_MAX_COST =
            Enchantment.constantCost(50);

    private static final float DAMAGE_PER_LEVEL = 2.5F;
    private static final float STORMCALLER_CHANCE_PER_LEVEL = 0.15F;
    private static final float THUNDER_VOLUME = 5.0F;
    private static final float JOLT_MIN_DAMAGE_BASE = 3.0F;
    private static final float JOLT_MAX_DAMAGE_BASE = 5.0F;
    private static final float JOLT_PARTICLE_VELOCITY = 0.5F;
    private static final float JOLT_SOUND_VOLUME = 0.6F;
    private static final float JOLT_SOUND_PITCH = 1.6F;
    private static final float VOLATILE_BASE_RADIUS = 1.5F;
    private static final float VOLATILE_RADIUS_PER_LEVEL = 0.5F;
    private static final float CATACLYSM_BASE_RADIUS = 2.0F;
    private static final float CATACLYSM_RADIUS_PER_LEVEL = 1.0F;
    private static final float WARDING_BASE_SECONDS = 15.0F;
    private static final float WARDING_SECONDS_PER_LEVEL = 5.0F;
    private static final float BLOODLUST_BASE_SECONDS = 8.0F;
    private static final float BLOODLUST_SECONDS_PER_LEVEL = 4.0F;
    private static final float INSIGHT_BASE_MULTIPLIER = 1.5F;
    private static final float INSIGHT_MULTIPLIER_PER_LEVEL = 0.5F;
    private static final float SONIC_BOOM_BASE_DAMAGE = 6.0F;
    private static final float SONIC_BOOM_DAMAGE_PER_LEVEL = 2.0F;
    private static final float WARDENS_WRATH_DARKNESS_BASE_SECONDS = 3.0F;
    private static final float SONIC_BOOM_VOLUME = 3.0F;
    private static final float SONIC_BOOM_CHANCE_PER_LEVEL = 0.1F;
    private static final @NotNull Vec3 DETONATION_OFFSET = new Vec3(0.0, 0.5, 0.0);

    public static @NotNull List<ResourceKey<Enchantment>> all() {
        final List<ResourceKey<Enchantment>> keys = new ArrayList<>();
        BANES.forEach(bane -> keys.add(bane.key()));
        keys.add(ANNIHILATION);
        AFFLICTIONS.forEach(affliction -> keys.add(affliction.key()));
        keys.add(STORMCALLER);
        keys.add(VOLATILE);
        keys.add(CATACLYSM);
        keys.add(SIPHON);
        keys.add(WARDING);
        keys.add(BLOODLUST);
        keys.add(INSIGHT);
        NOVAS.forEach(nova -> keys.add(nova.key()));
        keys.add(WARDENS_WRATH);
        keys.add(SOULBOUND);
        return List.copyOf(keys);
    }

    public static void bootstrap(final @NotNull BootstrapContext<Enchantment> context) {
        final HolderGetter<Item> items = context.lookup(Registries.ITEM);
        final HolderGetter<Enchantment> enchantments = context.lookup(Registries.ENCHANTMENT);
        final HolderGetter<EntityType<?>> entityTypes = context.lookup(Registries.ENTITY_TYPE);
        final HolderGetter<DamageType> damageTypes = context.lookup(Registries.DAMAGE_TYPE);
        final HolderSet<Item> weapons = items.getOrThrow(ItemTags.WEAPON_ENCHANTABLE);
        final HolderSet<Item> meleeWeapons = items.getOrThrow(ItemTags.MELEE_WEAPON_ENCHANTABLE);
        final HolderSet<Item> afflictionWeapons = items.getOrThrow(AFFLICTION_ENCHANTABLE);

        for (final Bane bane : BANES) {
            final EntityPredicate.Builder target =
                    bane.sensitiveTo()
                            .map(
                                    tag ->
                                            EntityPredicate.Builder.entity()
                                                    .entityType(
                                                            EntityTypePredicate.of(
                                                                    entityTypes, tag)))
                            .orElseGet(
                                    () ->
                                            EntityPredicate.Builder.entity()
                                                    .of(entityTypes, EntityTypes.PLAYER));
            register(
                    context,
                    bane.key(),
                    bane.name(),
                    Enchantment.enchantment(
                                    Enchantment.definition(
                                            weapons,
                                            meleeWeapons,
                                            1,
                                            DAMAGE_MAX_LEVEL,
                                            BANE_MIN_COST,
                                            BANE_MAX_COST,
                                            STANDARD_ANVIL_COST,
                                            EquipmentSlotGroup.MAINHAND))
                            .exclusiveWith(
                                    enchantments.getOrThrow(EnchantmentTags.DAMAGE_EXCLUSIVE))
                            .withEffect(
                                    EnchantmentEffectComponents.DAMAGE,
                                    new AddValue(LevelBasedValue.perLevel(DAMAGE_PER_LEVEL)),
                                    LootItemEntityPropertyCondition.hasProperties(
                                            EntityTarget.THIS, target)));
        }

        // Smite's potency against every target: the rarest reward, only in boss chests.
        register(
                context,
                ANNIHILATION,
                "Annihilation",
                Enchantment.enchantment(
                                Enchantment.definition(
                                        weapons,
                                        meleeWeapons,
                                        1,
                                        DAMAGE_MAX_LEVEL,
                                        RARE_MIN_COST,
                                        RARE_MAX_COST,
                                        RARE_ANVIL_COST,
                                        EquipmentSlotGroup.MAINHAND))
                        .exclusiveWith(enchantments.getOrThrow(EnchantmentTags.DAMAGE_EXCLUSIVE))
                        .withEffect(
                                EnchantmentEffectComponents.DAMAGE,
                                new AddValue(LevelBasedValue.perLevel(DAMAGE_PER_LEVEL))));

        for (final Affliction affliction : AFFLICTIONS) {
            final LevelBasedValue duration =
                    LevelBasedValue.perLevel(
                            affliction.baseSeconds(), affliction.secondsPerLevel());
            final LevelBasedValue amplifier =
                    affliction.amplifierScales()
                            ? LevelBasedValue.perLevel(0.0F, 1.0F)
                            : LevelBasedValue.constant(0.0F);
            register(
                    context,
                    affliction.key(),
                    affliction.name(),
                    Enchantment.enchantment(
                                    Enchantment.definition(
                                            afflictionWeapons,
                                            afflictionWeapons,
                                            1,
                                            STANDARD_MAX_LEVEL,
                                            STANDARD_MIN_COST,
                                            STANDARD_MAX_COST,
                                            STANDARD_ANVIL_COST,
                                            EquipmentSlotGroup.MAINHAND))
                            .withEffect(
                                    EnchantmentEffectComponents.POST_ATTACK,
                                    EnchantmentTarget.ATTACKER,
                                    EnchantmentTarget.VICTIM,
                                    new ApplyMobEffect(
                                            HolderSet.direct(affliction.effect()),
                                            duration,
                                            duration,
                                            amplifier,
                                            amplifier)));
        }

        final LootItemCondition.Builder stormChance =
                LootItemRandomChanceCondition.randomChance(
                        ContextFloatProviders.forEnchantmentLevel(
                                LevelBasedValue.perLevel(STORMCALLER_CHANCE_PER_LEVEL)));
        final LootItemCondition.Builder attackerClear =
                LootItemEntityPropertyCondition.hasProperties(
                        EntityTarget.ATTACKER,
                        EntityPredicate.Builder.entity()
                                .distance(
                                        DistancePredicate.horizontal(
                                                MinMaxBounds.Doubles.atLeast(
                                                        SAFE_LIGHTNING_DISTANCE))));
        register(
                context,
                STORMCALLER,
                "Stormcaller",
                Enchantment.enchantment(
                                Enchantment.definition(
                                        afflictionWeapons,
                                        afflictionWeapons,
                                        1,
                                        STANDARD_MAX_LEVEL,
                                        SPECIAL_MIN_COST,
                                        SPECIAL_MAX_COST,
                                        RARE_ANVIL_COST,
                                        EquipmentSlotGroup.MAINHAND))
                        // From a distance the bolt is real; up close it would strike the attacker
                        // too, so it becomes a
                        // targeted jolt with the same damage type.
                        .withEffect(
                                EnchantmentEffectComponents.POST_ATTACK,
                                EnchantmentTarget.ATTACKER,
                                EnchantmentTarget.VICTIM,
                                AllOf.entityEffects(
                                        new SummonEntityEffect(
                                                HolderSet.direct(
                                                        BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(
                                                                EntityTypes.LIGHTNING_BOLT)),
                                                false),
                                        new PlaySoundEffect(
                                                List.of(SoundEvents.TRIDENT_THUNDER),
                                                ConstantFloat.of(THUNDER_VOLUME),
                                                ConstantFloat.of(1.0F))),
                                AllOfCondition.allOf(stormChance, attackerClear))
                        .withEffect(
                                EnchantmentEffectComponents.POST_ATTACK,
                                EnchantmentTarget.ATTACKER,
                                EnchantmentTarget.VICTIM,
                                AllOf.entityEffects(
                                        new DamageEntity(
                                                LevelBasedValue.perLevel(
                                                        JOLT_MIN_DAMAGE_BASE, 1.0F),
                                                LevelBasedValue.perLevel(
                                                        JOLT_MAX_DAMAGE_BASE, 1.0F),
                                                damageTypes.getOrThrow(DamageTypes.LIGHTNING_BOLT)),
                                        new SpawnParticlesEffect(
                                                ParticleTypes.ELECTRIC_SPARK,
                                                SpawnParticlesEffect.inBoundingBox(),
                                                SpawnParticlesEffect.inBoundingBox(),
                                                SpawnParticlesEffect.fixedVelocity(
                                                        ConstantFloat.of(JOLT_PARTICLE_VELOCITY)),
                                                SpawnParticlesEffect.fixedVelocity(
                                                        ConstantFloat.of(JOLT_PARTICLE_VELOCITY)),
                                                ConstantFloat.of(1.0F)),
                                        new PlaySoundEffect(
                                                List.of(SoundEvents.TRIDENT_THUNDER),
                                                ConstantFloat.of(JOLT_SOUND_VOLUME),
                                                ConstantFloat.of(JOLT_SOUND_PITCH))),
                                AllOfCondition.allOf(
                                        stormChance,
                                        InvertedLootItemCondition.invert(attackerClear))));

        final CompoundTag dead = new CompoundTag();
        dead.putFloat("Health", 0.0F);
        final LootItemCondition.Builder killingBlow =
                LootItemEntityPropertyCondition.hasProperties(
                        EntityTarget.THIS,
                        EntityPredicate.Builder.entity().nbt(new NbtPredicate(dead)));
        // Kills detonate the victim. The blast spares the wielder and the wielder's allies
        // (DungeonAllies); Cataclysm's is only bigger than Volatile's.
        register(
                context,
                VOLATILE,
                "Volatile",
                Enchantment.enchantment(
                                Enchantment.definition(
                                        afflictionWeapons,
                                        afflictionWeapons,
                                        1,
                                        STANDARD_MAX_LEVEL,
                                        SPECIAL_MIN_COST,
                                        SPECIAL_MAX_COST,
                                        RARE_ANVIL_COST,
                                        EquipmentSlotGroup.MAINHAND))
                        .exclusiveWith(enchantments.getOrThrow(DETONATION_EXCLUSIVE))
                        .withEffect(
                                EnchantmentEffectComponents.POST_ATTACK,
                                EnchantmentTarget.ATTACKER,
                                EnchantmentTarget.VICTIM,
                                detonation(
                                        damageTypes,
                                        LevelBasedValue.perLevel(
                                                VOLATILE_BASE_RADIUS, VOLATILE_RADIUS_PER_LEVEL)),
                                killingBlow));
        register(
                context,
                CATACLYSM,
                "Cataclysm",
                Enchantment.enchantment(
                                Enchantment.definition(
                                        afflictionWeapons,
                                        afflictionWeapons,
                                        1,
                                        STANDARD_MAX_LEVEL,
                                        SPECIAL_MIN_COST,
                                        SPECIAL_MAX_COST,
                                        RARE_ANVIL_COST,
                                        EquipmentSlotGroup.MAINHAND))
                        .exclusiveWith(enchantments.getOrThrow(DETONATION_EXCLUSIVE))
                        .withEffect(
                                EnchantmentEffectComponents.POST_ATTACK,
                                EnchantmentTarget.ATTACKER,
                                EnchantmentTarget.VICTIM,
                                detonation(
                                        damageTypes,
                                        LevelBasedValue.perLevel(
                                                CATACLYSM_BASE_RADIUS, CATACLYSM_RADIUS_PER_LEVEL)),
                                killingBlow));

        // Rewards for the killer. Instant Health I heals 4 health, II heals 8.
        registerKillBuff(
                context,
                SIPHON,
                "Siphon",
                afflictionWeapons,
                2,
                buff(MobEffects.INSTANT_HEALTH, LevelBasedValue.constant(1.0F)),
                killingBlow);
        registerKillBuff(
                context,
                WARDING,
                "Warding",
                afflictionWeapons,
                STANDARD_MAX_LEVEL,
                buff(
                        MobEffects.ABSORPTION,
                        LevelBasedValue.perLevel(WARDING_BASE_SECONDS, WARDING_SECONDS_PER_LEVEL)),
                killingBlow);
        registerKillBuff(
                context,
                BLOODLUST,
                "Bloodlust",
                afflictionWeapons,
                2,
                AllOf.entityEffects(
                        buff(
                                MobEffects.SPEED,
                                LevelBasedValue.perLevel(
                                        BLOODLUST_BASE_SECONDS, BLOODLUST_SECONDS_PER_LEVEL)),
                        buff(
                                MobEffects.STRENGTH,
                                LevelBasedValue.perLevel(
                                        BLOODLUST_BASE_SECONDS, BLOODLUST_SECONDS_PER_LEVEL))),
                killingBlow);
        register(
                context,
                INSIGHT,
                "Insight",
                Enchantment.enchantment(
                                Enchantment.definition(
                                        afflictionWeapons,
                                        afflictionWeapons,
                                        1,
                                        STANDARD_MAX_LEVEL,
                                        STANDARD_MIN_COST,
                                        STANDARD_MAX_COST,
                                        STANDARD_ANVIL_COST,
                                        EquipmentSlotGroup.MAINHAND))
                        .withEffect(
                                EnchantmentEffectComponents.MOB_EXPERIENCE,
                                new MultiplyValue(
                                        LevelBasedValue.perLevel(
                                                INSIGHT_BASE_MULTIPLIER,
                                                INSIGHT_MULTIPLIER_PER_LEVEL))));

        for (final Nova nova : NOVAS) {
            register(
                    context,
                    nova.key(),
                    nova.name(),
                    Enchantment.enchantment(
                            Enchantment.definition(
                                    afflictionWeapons,
                                    afflictionWeapons,
                                    1,
                                    STANDARD_MAX_LEVEL,
                                    STANDARD_MIN_COST,
                                    STANDARD_MAX_COST,
                                    STANDARD_ANVIL_COST,
                                    EquipmentSlotGroup.MAINHAND)));
        }

        // Darkness on every hit, and a chance of the Warden's armour-piercing sonic boom.
        final LevelBasedValue boomDamage =
                LevelBasedValue.perLevel(SONIC_BOOM_BASE_DAMAGE, SONIC_BOOM_DAMAGE_PER_LEVEL);
        final LevelBasedValue darknessDuration =
                LevelBasedValue.perLevel(WARDENS_WRATH_DARKNESS_BASE_SECONDS, 1.0F);
        register(
                context,
                WARDENS_WRATH,
                "Warden's Wrath",
                Enchantment.enchantment(
                                Enchantment.definition(
                                        afflictionWeapons,
                                        afflictionWeapons,
                                        1,
                                        STANDARD_MAX_LEVEL,
                                        RARE_MIN_COST,
                                        RARE_MAX_COST,
                                        RARE_ANVIL_COST,
                                        EquipmentSlotGroup.MAINHAND))
                        .withEffect(
                                EnchantmentEffectComponents.POST_ATTACK,
                                EnchantmentTarget.ATTACKER,
                                EnchantmentTarget.VICTIM,
                                new ApplyMobEffect(
                                        HolderSet.direct(MobEffects.DARKNESS),
                                        darknessDuration,
                                        darknessDuration,
                                        LevelBasedValue.constant(0.0F),
                                        LevelBasedValue.constant(0.0F)))
                        .withEffect(
                                EnchantmentEffectComponents.POST_ATTACK,
                                EnchantmentTarget.ATTACKER,
                                EnchantmentTarget.VICTIM,
                                AllOf.entityEffects(
                                        new DamageEntity(
                                                boomDamage,
                                                boomDamage,
                                                damageTypes.getOrThrow(DamageTypes.SONIC_BOOM)),
                                        new SpawnParticlesEffect(
                                                ParticleTypes.SONIC_BOOM,
                                                SpawnParticlesEffect.inBoundingBox(),
                                                SpawnParticlesEffect.inBoundingBox(),
                                                SpawnParticlesEffect.fixedVelocity(
                                                        ConstantFloat.of(0.0F)),
                                                SpawnParticlesEffect.fixedVelocity(
                                                        ConstantFloat.of(0.0F)),
                                                ConstantFloat.of(1.0F)),
                                        new PlaySoundEffect(
                                                List.of(
                                                        BuiltInRegistries.SOUND_EVENT.wrapAsHolder(
                                                                SoundEvents.WARDEN_SONIC_BOOM)),
                                                ConstantFloat.of(SONIC_BOOM_VOLUME),
                                                ConstantFloat.of(1.0F))),
                                LootItemRandomChanceCondition.randomChance(
                                        ContextFloatProviders.forEnchantmentLevel(
                                                LevelBasedValue.perLevel(
                                                        SONIC_BOOM_CHANCE_PER_LEVEL)))));

        // Kept through death; DungeonSoulbound holds these items back from the death drop.
        final HolderSet<Item> anything = items.getOrThrow(ItemTags.VANISHING_ENCHANTABLE);
        register(
                context,
                SOULBOUND,
                "Soulbound",
                Enchantment.enchantment(
                        Enchantment.definition(
                                anything,
                                anything,
                                1,
                                1,
                                SOULBOUND_MIN_COST,
                                SOULBOUND_MAX_COST,
                                RARE_ANVIL_COST,
                                EquipmentSlotGroup.ANY)));
    }

    /**
     * A blast at the victim that breaks no block anywhere (owner, 15 Nov 2026, A-1105): {@code
     * none} keeps every block (ServerLevel.java:1228 in 26.3) and still damages and knocks back
     * entities (ExplodeEffect.java:63-69).
     */
    private static @NotNull ExplodeEffect detonation(
            final @NotNull HolderGetter<DamageType> damageTypes,
            final @NotNull LevelBasedValue radius) {
        return new ExplodeEffect(
                false,
                Optional.of(damageTypes.getOrThrow(DungeonDamageTypes.DUNGEON_BLAST)),
                Optional.empty(),
                Optional.empty(),
                DETONATION_OFFSET,
                radius,
                false,
                ExplosionInteraction.NONE,
                ParticleTypes.EXPLOSION,
                ParticleTypes.EXPLOSION_EMITTER,
                WeightedList.of(),
                SoundEvents.GENERIC_EXPLODE);
    }

    /** {@code effect} for {@code seconds}, amplifier {@code level - 1}. */
    private static @NotNull ApplyMobEffect buff(
            final @NotNull Holder<MobEffect> effect, final @NotNull LevelBasedValue seconds) {
        final LevelBasedValue amplifier = LevelBasedValue.perLevel(0.0F, 1.0F);
        return new ApplyMobEffect(HolderSet.direct(effect), seconds, seconds, amplifier, amplifier);
    }

    private static void registerKillBuff(
            final @NotNull BootstrapContext<Enchantment> context,
            final @NotNull ResourceKey<Enchantment> key,
            final @NotNull String name,
            final @NotNull HolderSet<Item> supported,
            final int maxLevel,
            final @NotNull EnchantmentEntityEffect effect,
            final @NotNull LootItemCondition.Builder killingBlow) {
        register(
                context,
                key,
                name,
                Enchantment.enchantment(
                                Enchantment.definition(
                                        supported,
                                        supported,
                                        1,
                                        maxLevel,
                                        STANDARD_MIN_COST,
                                        STANDARD_MAX_COST,
                                        STANDARD_ANVIL_COST,
                                        EquipmentSlotGroup.MAINHAND))
                        .withEffect(
                                EnchantmentEffectComponents.POST_ATTACK,
                                EnchantmentTarget.ATTACKER,
                                EnchantmentTarget.ATTACKER,
                                effect,
                                killingBlow));
    }

    private static void register(
            final @NotNull BootstrapContext<Enchantment> context,
            final @NotNull ResourceKey<Enchantment> key,
            final @NotNull String name,
            final @NotNull Enchantment.Builder builder) {
        final Enchantment built = builder.build(key.identifier());
        context.register(
                key,
                new Enchantment(
                        Component.literal(name),
                        built.definition(),
                        built.exclusiveSet(),
                        built.effects()));
    }

    private static @NotNull ResourceKey<Enchantment> key(final @NotNull String name) {
        return ResourceKey.create(Registries.ENCHANTMENT, ProceduralDungeon.of(name));
    }

    private static @NotNull TagKey<EntityType<?>> entityTag(final @NotNull String name) {
        return TagKey.create(Registries.ENTITY_TYPE, ProceduralDungeon.of(name));
    }

    /** Smite-strength bonus damage against {@code sensitiveTo}, or against players when empty. */
    public record Bane(
            @NotNull ResourceKey<Enchantment> key,
            @NotNull String name,
            @NotNull Optional<TagKey<EntityType<?>>> sensitiveTo) {}

    /**
     * Applies {@code effect} on every hit for {@code baseSeconds + secondsPerLevel * (level - 1)};
     * the amplifier is {@code level - 1} when {@code amplifierScales}, otherwise 0.
     */
    public record Affliction(
            @NotNull ResourceKey<Enchantment> key,
            @NotNull String name,
            @NotNull Holder<MobEffect> effect,
            float baseSeconds,
            float secondsPerLevel,
            boolean amplifierScales) {}

    /**
     * On a kill, {@code effects} (amplifier {@code level - 1}) and optionally fire hit every
     * non-allied living entity within {@link #radius(int)} of the victim for {@link #seconds(int)}.
     */
    public record Nova(
            @NotNull ResourceKey<Enchantment> key,
            @NotNull String name,
            @NotNull List<Holder<MobEffect>> effects,
            boolean ignites,
            @NotNull ParticleOptions particle,
            @NotNull SoundEvent sound) {
        private static final double BASE_RADIUS = 1.5;
        private static final double RADIUS_PER_LEVEL = 1.5;
        private static final int BASE_DURATION_SECONDS = 3;
        private static final int DURATION_SECONDS_PER_LEVEL = 2;

        public static double radius(final int level) {
            return BASE_RADIUS + RADIUS_PER_LEVEL * level;
        }

        public static int seconds(final int level) {
            return BASE_DURATION_SECONDS + DURATION_SECONDS_PER_LEVEL * level;
        }
    }
}

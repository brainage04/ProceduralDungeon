package com.github.brainage04.procedural_dungeon.enchantment;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageType;
import org.jetbrains.annotations.NotNull;

public enum DungeonDamageTypes {
    ;

    public static final @NotNull ResourceKey<DamageType> DUNGEON_BLAST =
            ResourceKey.create(Registries.DAMAGE_TYPE, ProceduralDungeon.of("dungeon_blast"));

    public static final @NotNull TagKey<DamageType> SPARES_ALLIES =
            TagKey.create(Registries.DAMAGE_TYPE, ProceduralDungeon.of("spares_allies"));

    private static final float BLAST_EXHAUSTION = 0.1F;

    public static void bootstrap(final @NotNull BootstrapContext<DamageType> context) {
        context.register(
                DUNGEON_BLAST, new DamageType("explosion", DamageScaling.ALWAYS, BLAST_EXHAUSTION));
    }
}

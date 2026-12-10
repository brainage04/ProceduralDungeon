package com.github.brainage04.procedural_dungeon.datagen.enchantment;

import com.github.brainage04.procedural_dungeon.enchantment.DungeonDamageTypes;
import com.github.brainage04.procedural_dungeon.enchantment.DungeonEnchantments;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricDynamicRegistryProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.NotNull;

/**
 * Writes the entries {@link DungeonEnchantments#bootstrap} and {@link DungeonDamageTypes#bootstrap}
 * add to the datagen registries.
 */
public final class DungeonEnchantmentProvider extends FabricDynamicRegistryProvider {
    public DungeonEnchantmentProvider(
            final @NotNull FabricPackOutput output,
            final @NotNull CompletableFuture<HolderLookup.Provider> registriesFuture) {
        super(output, registriesFuture);
    }

    @Override
    protected void configure(
            final HolderLookup.@NotNull Provider registries, final @NotNull Entries entries) {
        final HolderLookup.RegistryLookup<Enchantment> enchantments =
                registries.lookupOrThrow(Registries.ENCHANTMENT);
        DungeonEnchantments.all().forEach(key -> entries.add(enchantments.getOrThrow(key)));
        entries.add(
                registries
                        .lookupOrThrow(Registries.DAMAGE_TYPE)
                        .getOrThrow(DungeonDamageTypes.DUNGEON_BLAST));
    }

    @Override
    public @NotNull String getName() {
        return "Procedural Dungeon Enchantments";
    }
}

package com.github.brainage04.procedural_dungeon.mixin;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** A loot table's parts, so a boss table past the built tiers can be made from tier 5's. */
@Mixin(LootTable.class)
public interface LootTableAccessMixin {
    @Invoker("<init>")
    static LootTable proceduralDungeon$create(
            ContextKeySet paramSet,
            Optional<Identifier> randomSequence,
            List<LootPool> pools,
            Optional<Holder<LootItemFunction>> modifier) {
        throw new AssertionError();
    }

    @Accessor("paramSet")
    ContextKeySet proceduralDungeon$paramSet();

    @Accessor("randomSequence")
    Optional<Identifier> proceduralDungeon$randomSequence();

    @Accessor("pools")
    List<LootPool> proceduralDungeon$pools();

    @Accessor("modifier")
    Optional<Holder<LootItemFunction>> proceduralDungeon$modifier();
}

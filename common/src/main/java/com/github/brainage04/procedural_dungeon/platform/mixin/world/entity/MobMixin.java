package com.github.brainage04.procedural_dungeon.platform.mixin.world.entity;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonChampions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives every mob room for a champion's fight state, and runs that fight after its AI step. */
@Mixin(Mob.class)
public abstract class MobMixin implements DungeonChampions.StateHolderExtension {
    @Unique private DungeonChampions.@Nullable State procedural_dungeon$championState;

    @Override
    public DungeonChampions.@Nullable State procedural_dungeon$champion() {
        return this.procedural_dungeon$championState;
    }

    @Override
    public void procedural_dungeon$champion(final DungeonChampions.@Nullable State state) {
        this.procedural_dungeon$championState = state;
    }

    @Inject(method = "serverAiStep", at = @At("TAIL"))
    private void serverAiStep$championTick(final @NotNull CallbackInfo ci) {
        final Mob mob = (Mob) (Object) this;
        if (mob.level() instanceof ServerLevel level) {
            DungeonChampions.tick(level, mob);
        }
    }
}

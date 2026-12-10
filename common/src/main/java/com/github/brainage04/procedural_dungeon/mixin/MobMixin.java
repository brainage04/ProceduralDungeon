package com.github.brainage04.procedural_dungeon.mixin;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonChampions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives every mob room for a champion's fight state, and runs that fight after its AI step. */
@Mixin(Mob.class)
public abstract class MobMixin implements DungeonChampions.StateHolderExtension {
    @Unique private DungeonChampions.State proceduralDungeon$championState;

    @Override
    public DungeonChampions.State procedural_dungeon$champion() {
        return this.proceduralDungeon$championState;
    }

    @Override
    public void procedural_dungeon$champion(final DungeonChampions.State state) {
        this.proceduralDungeon$championState = state;
    }

    @Inject(method = "serverAiStep", at = @At("TAIL"))
    private void proceduralDungeon$championTick(final CallbackInfo ci) {
        final Mob mob = (Mob) (Object) this;
        if (mob.level() instanceof ServerLevel level) {
            DungeonChampions.tick(level, mob);
        }
    }
}

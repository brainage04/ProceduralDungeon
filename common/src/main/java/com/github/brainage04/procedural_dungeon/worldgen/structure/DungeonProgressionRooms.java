package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.lock.EnumDungeonKeyType;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import org.jetbrains.annotations.NotNull;

public enum DungeonProgressionRooms {
    ;

    public static final @NotNull Identifier BOSS_ROOM =
            ProceduralDungeon.of("dungeon/critical/boss_room");
    public static final @NotNull Identifier BOSS_KEY_VAULT =
            ProceduralDungeon.of("dungeon/critical/boss_key_vault");
    public static final @NotNull Identifier MINIBOSS_ROOM =
            ProceduralDungeon.of("dungeon/hallway/room/miniboss");

    public static final @NotNull String BOSS_ROOM_POOL = "critical/boss_room";
    public static final @NotNull String BOSS_KEY_VAULT_POOL = "critical/boss_key_vault";

    public static @NotNull Optional<EnumDungeonKeyType> guardedRoomKey(
            final @NotNull Identifier template) {
        if (template.equals(BOSS_ROOM)) {
            return Optional.of(EnumDungeonKeyType.BOSS);
        }
        if (template.equals(MINIBOSS_ROOM)) {
            return Optional.of(EnumDungeonKeyType.MINIBOSS);
        }
        return Optional.empty();
    }

    public static @NotNull ResourceKey<StructureTemplatePool> pool(
            final @NotNull Identifier variant, final @NotNull String pool) {
        return ResourceKey.create(
                Registries.TEMPLATE_POOL,
                Identifier.fromNamespaceAndPath(
                        variant.getNamespace(), "%s/%s".formatted(variant.getPath(), pool)));
    }
}

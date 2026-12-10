package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.api.impl.ApiDungeons;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public enum ProceduralDungeon {
    ;

    public static final @NotNull String MOD_ID = "procedural_dungeon";
    public static final @NotNull String MOD_NAME = "Procedural Dungeon";
    public static final @NotNull Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    public static @NotNull Identifier of(final @NotNull String namespace) {
        return Identifier.fromNamespaceAndPath(MOD_ID, namespace);
    }

    public static void initialize() {
        LOGGER.info("{} initialising...", MOD_NAME);

        DungeonLockManager.initialize();
        ApiDungeons.initialize();

        LOGGER.info("{} initialised.", MOD_NAME);
    }
}

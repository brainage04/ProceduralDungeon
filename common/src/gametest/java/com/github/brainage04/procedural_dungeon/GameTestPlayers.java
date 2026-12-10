package com.github.brainage04.procedural_dungeon;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;

/** Mock players for GameTests. */
final class GameTestPlayers {
    private GameTestPlayers() {}

    /**
     * A creative player joined to the test level through the server's player list, on an embedded
     * connection. The same steps as 26.3's {@code GameTestHelper#makeMockServerPlayerInLevel},
     * which is deprecated for removal.
     */
    static ServerPlayer mockServerPlayerInLevel(final GameTestHelper helper) {
        return joined(helper, GameType.CREATIVE);
    }

    /**
     * A survival player joined to the test level, so a mob may see it, path to it and hurt it: a
     * creative player is invulnerable and takes no damage.
     */
    static ServerPlayer mockSurvivalPlayerInLevel(final GameTestHelper helper) {
        return joined(helper, GameType.SURVIVAL);
    }

    private static ServerPlayer joined(final GameTestHelper helper, final GameType mode) {
        final ServerLevel level = helper.getLevel();
        final CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
        final ServerPlayer player =
                new ServerPlayer(
                        level.getServer(),
                        level,
                        cookie.gameProfile(),
                        cookie.clientInformation()) {
                    @Override
                    public GameType gameMode() {
                        return mode;
                    }
                };
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }
}

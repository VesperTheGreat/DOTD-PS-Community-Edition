package emu.grasscutter.game.coop;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.GameConstants;
import emu.grasscutter.database.DatabaseHelper;
import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.world.World;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.server.game.GameServer;
import emu.grasscutter.server.game.GameSession;

/**
 * The server-owned host of the shared co-op world: a real Player with a headless session, so the
 * world belongs to the server and outlives every guest. Ported from the Krypt PS arena bot.
 *
 * <p>A headless host must answer what a client would: each time its scene changes (and when its
 * world goes single -> multiplayer) it sits in LOADING until {@code playerSceneInitialized} runs
 * and the state reaches LOADED, otherwise guests can never finish loading or leave. {@link #settle}
 * does that and runs every tick of the co-op loop.
 */
public final class CoopHost {
    static final String USERNAME = "dotd_coopworld";
    static final String NICKNAME = "Co-op World";
    private static final int TRAVELER = 10000007;
    private static volatile Player bot;

    private CoopHost() {}

    private static final class Headless extends GameSession {
        Headless(GameServer server) {
            super(server);
        }

        @Override
        public void send(BasePacket packet) {}

        @Override
        public void close() {}

        @Override
        public boolean isActive() {
            return true;
        }
    }

    static Player get() {
        return bot;
    }

    public static boolean is(Player p) {
        return p != null && bot != null && p.getUid() == bot.getUid();
    }

    /** Logs the host in once. Tick thread only. */
    static synchronized Player ensure() {
        if (bot != null) return bot;
        var server = Grasscutter.getGameServer();
        if (server == null) return null;
        try {
            var account = DatabaseHelper.getAccountByName(USERNAME);
            if (account == null) account = DatabaseHelper.createAccount(USERNAME);
            if (account == null) return null;
            var session = new Headless(server);
            session.setAccount(account);
            Player p = DatabaseHelper.getPlayerByAccount(account, Player.class);
            if (p == null) {
                p = new Player(session);
                DatabaseHelper.generatePlayerUid(p, DatabaseHelper.getNextPlayerId(account.getReservedPlayerUid()));
            }
            session.setPlayer(p);
            p.loadFromDatabase();
            if (p.getAvatars().getAvatarCount() == 0) {
                var traveler = new Avatar(TRAVELER);
                p.addAvatar(traveler, false);
                p.setMainCharacterId(TRAVELER);
                p.setHeadImage(TRAVELER);
                p.getTeamManager().getCurrentSinglePlayerTeamInfo().getAvatars().add(TRAVELER);
            }
            p.setNickname(NICKNAME);
            p.setSignature("Server-owned shared co-op world. /cw join");
            p.setSceneId(3);
            p.getPosition().set(GameConstants.START_POSITION);
            p.save();
            p.onLogin();
            bot = p;
            settle();
            Grasscutter.getLogger().info("[coopworld] server host '{}' is up as uid {}", NICKNAME, p.getUid());
            return p;
        } catch (Throwable error) {
            Grasscutter.getLogger().error("[coopworld] could not start the server host", error);
            return null;
        }
    }

    /** The replies a client would send for its own scene load. Idempotent. Tick thread only. */
    static void settle() {
        Player p = bot;
        if (p == null) return;
        // Keep the host's world multiplayer at all times. The single -> multiplayer swap otherwise
        // happens inside the first guest's join, with the host still loading, and a guest who
        // lands in a loading host's world never leaves the loading screen.
        World world = p.getWorld();
        if (world == null || !world.isMultiplayer()) {
            try {
                World mp = new World(p, true);
                mp.addPlayer(p);
                p.setSceneLoadState(Player.SceneLoadState.LOADING);
                Grasscutter.getLogger().info("[coopworld] host world is now a standing co-op world");
            } catch (Throwable error) {
                Grasscutter.getLogger().warn("[coopworld] could not open the host's co-op world: {}", error.toString());
            }
        }
        var scene = p.getScene();
        if (scene == null) return;
        try {
            if (p.getSceneLoadState() != Player.SceneLoadState.LOADED) {
                p.setSceneLoadState(Player.SceneLoadState.INIT);
                scene.playerSceneInitialized(p);
                p.setSceneLoadState(Player.SceneLoadState.LOADED);
            }
            scene.spawnPlayer(p);
        } catch (Throwable error) {
            Grasscutter.getLogger().warn("[coopworld] host settle failed: {}", error.toString());
        }
    }
}

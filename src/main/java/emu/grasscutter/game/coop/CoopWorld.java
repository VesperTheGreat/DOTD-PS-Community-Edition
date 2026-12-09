package emu.grasscutter.game.coop;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.sandbox.SandboxKit;
import emu.grasscutter.game.world.World;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * The shared co-op world on the progression servers: an always-on world anyone can join with their
 * own characters ({@code /coopworld join}) and leave again ({@code /coopworld leave} or the game's
 * own "back to my world"). Up to {@link #capacity()} players.
 *
 * <p>No world outlives its host — {@code World.removePlayer} disbands it when the host leaves — so
 * the shared world is re-formed every few seconds around an elected member (whoever already hosts
 * the most members), and the other members are walked in through the server's own co-op path
 * (apply + auto-accept). Ported from the Krypt PS arena.
 *
 * <p>Inside the shared world loot is per player: anyone can open a chest and nearby members get the
 * chest rolled for them too; monster ground drops roll once per nearby player. See {@code
 * GadgetChest} and {@code DropSystem}. Ordinary co-op elsewhere is untouched. Off in the sandbox.
 * DOTD_COOP_CAPACITY (default 16), DOTD_COOP_RANGE metres (default 120).
 */
public final class CoopWorld {
    private static final int CAPACITY = intEnv("DOTD_COOP_CAPACITY", 16);
    private static final float RANGE = intEnv("DOTD_COOP_RANGE", 120);
    private static final Set<Integer> members = ConcurrentHashMap.newKeySet();
    private static volatile int hostUid;
    private static volatile World shared;
    private static volatile boolean started;

    private CoopWorld() {}

    /** Only where DOTD_COOPWORLD=1 (the Singapore testing server); never in the sandbox. */
    public static boolean available() {
        return !SandboxKit.enabled() && "1".equals(System.getenv("DOTD_COOPWORLD"));
    }

    public static int capacity() {
        return CAPACITY;
    }

    private static int intEnv(String key, int fallback) {
        try {
            var value = System.getenv(key);
            return value == null || value.isBlank() ? fallback : Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** Whether {@code world} is the shared co-op world right now. */
    public static boolean isShared(World world) {
        // By host rather than by World object: going single -> multiplayer swaps the World.
        return world != null && world.isMultiplayer() && world.getHost() != null
                && world.getHost().getUid() == hostUid && hostUid != 0;
    }

    /**
     * Whether {@code player} sees the full map: inside the shared world every waypoint is usable and
     * there is no fog. Presentation only, never written to the player's own unlocks.
     */
    public static boolean fullMap(Player player) {
        return available() && player != null && (CoopHost.is(player) || isShared(player.getWorld()));
    }

    /** Pushes the whole map of the player's current scene: every waypoint and every area. */
    static void sendFullMap(Player player) {
        try {
            int sceneId = player.getSceneId();
            var points = emu.grasscutter.data.GameData.getScenePointsPerScene().get(sceneId);
            if (points != null && !points.isEmpty())
                player.sendPacket(new emu.grasscutter.server.packet.send.PacketScenePointUnlockNotify(sceneId, points));
            player.sendPacket(new emu.grasscutter.server.packet.send.PacketSceneAreaUnlockNotify(sceneId,
                    emu.grasscutter.server.packet.send.SceneAreaVisibility.ALL));
            // Region borders (Mondstadt's red ring, the nation gates) are the guest's own open states;
            // inside the shared world show them open. Display only: never written to the player.
            var open = emu.grasscutter.net.proto.OpenStateUpdateNotifyOuterClass.OpenStateUpdateNotify.newBuilder();
            for (int id : BORDER_STATES) open.putOpenStateMap(id, 1);
            var packet = new emu.grasscutter.net.packet.BasePacket(emu.grasscutter.net.packet.PacketOpcodes.OpenStateUpdateNotify);
            packet.setData(open);
            player.sendPacket(packet);
            presented.add(player.getUid());
        } catch (Throwable error) {
            Grasscutter.getLogger().warn("[coopworld] could not send the full map to uid {}", player.getUid(), error);
        }
    }

    private static final int[] BORDER_STATES = {47, 48, 1101, 1102};
    private static final java.util.Set<Integer> presented = ConcurrentHashMap.newKeySet();

    /** Gives a player who left the shared world their own open states back. */
    static void restoreMap(Player player) {
        if (player == null || !presented.remove(player.getUid())) return;
        try {
            player.sendPacket(new emu.grasscutter.server.packet.send.PacketOpenStateUpdateNotify(player));
        } catch (Throwable error) {
            Grasscutter.getLogger().warn("[coopworld] could not restore open states for uid {}", player.getUid(), error);
        }
    }

    private static int lastAuthority;

    /**
     * Monsters, gadgets and drops are simulated by the authority peer's client. When that player leaves
     * or finishes loading, re-show every such entity so each client learns the new authority — otherwise
     * monsters stay frozen on a peer that is gone.
     */
    private static void checkAuthority(World world) {
        if (world == null) return;
        int authority = world.getAuthorityPeerId();
        if (authority == lastAuthority) return;
        int before = lastAuthority;
        lastAuthority = authority;
        if (before == 0) return; // the first assignment rode out on the entities' own appear packets
        Grasscutter.getLogger().info("[coopworld] entity authority peer {} -> {}", before, authority);
        for (Player player : new ArrayList<>(world.getPlayers())) {
            if (player == null || CoopHost.is(player) || player.getSceneLoadState() != Player.SceneLoadState.LOADED) continue;
            var scene = player.getScene();
            if (scene == null) continue;
            List<emu.grasscutter.game.entity.GameEntity> simulated = scene.getEntities().values().stream()
                    .filter(e -> e instanceof emu.grasscutter.game.entity.EntityMonster
                            || (e instanceof emu.grasscutter.game.entity.EntityGadget
                                    && !(e instanceof emu.grasscutter.game.entity.EntityClientGadget))
                            || e instanceof emu.grasscutter.game.entity.EntityItem)
                    .toList();
            if (simulated.isEmpty()) continue;
            for (var part : chunks(simulated, 200)) {
                player.sendPacket(new emu.grasscutter.server.packet.send.PacketSceneEntityDisappearNotify(part,
                        emu.grasscutter.net.proto.VisionTypeOuterClass.VisionType.VisionType_VISION_REMOVE));
                player.sendPacket(new emu.grasscutter.server.packet.send.PacketSceneEntityAppearNotify(part,
                        emu.grasscutter.net.proto.VisionTypeOuterClass.VisionType.VisionType_VISION_MEET));
            }
        }
    }

    private static <T> List<List<T>> chunks(List<T> list, int size) {
        List<List<T>> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i += size) out.add(list.subList(i, Math.min(list.size(), i + size)));
        return out;
    }

    /** Whether {@code player} currently hosts the shared world. */
    public static boolean isHost(Player player) {
        return player != null && (CoopHost.is(player)
                || (hostUid != 0 && player.getUid() == hostUid && isMember(player)));
    }

    /** Called once the server is up: logs the server-owned host in so the world always exists. */
    public static void boot() {
        if (!available()) return;
        later(() -> {
            resolveHost();
            start();
        });
    }

    /**
     * A co-op request aimed at the shared world's host (co-op panel, search by UID): the applicant
     * becomes a member and is let straight in, no one has to press accept.
     */
    public static boolean autoAccept(Player host, Player applicant) {
        if (!available() || !isHost(host) || applicant == null || applicant == host) return false;
        World world = host.getWorld();
        if (world != null && world.getPlayerCount() >= CAPACITY) return false;
        if (members.add(applicant.getUid()))
            Grasscutter.getLogger().info("[coopworld] uid {} joined via the co-op panel ({} members)", applicant.getUid(), members.size());
        start();
        int uid = applicant.getUid();
        // Accept on the tick thread with the host settled first, never mid-load.
        later(
                () -> {
                    if (CoopHost.is(host)) CoopHost.settle();
                    if (host.getSceneLoadState() != Player.SceneLoadState.LOADED) {
                        applicant.dropMessage("The shared co-op world is getting ready - you'll be moved in a few seconds.");
                        return; // regather walks them in once the host is LOADED
                    }
                    applicant.getServer().getMultiplayerSystem().applyEnterMpReply(host, uid, true);
                });
        return true;
    }

    public static boolean isMember(Player player) {
        return player != null && members.contains(player.getUid());
    }

    public static int memberCount() {
        return members.size();
    }

    /**
     * Runs world-changing work on the server's tick thread. Moving players between worlds off it
     * deadlocks: {@code World.onTick} locks scenes then the world, {@code addPlayer/removePlayer}
     * lock the world then scenes. Scheduler tasks run after the worlds are ticked.
     */
    static void later(Runnable work) {
        var server = Grasscutter.getGameServer();
        if (server == null) return;
        server.getScheduler()
                .scheduleDelayedTask(
                        () -> {
                            try {
                                work.run();
                            } catch (Throwable error) {
                                Grasscutter.getLogger().error("[coopworld] world work failed", error);
                            }
                        },
                        1);
    }

    private static void start() {
        if (started) return;
        synchronized (CoopWorld.class) {
            if (started) return;
            started = true;
            var ticker =
                    Executors.newSingleThreadScheduledExecutor(
                            r -> {
                                var t = new Thread(r, "coop-world");
                                t.setDaemon(true);
                                return t;
                            });
            ticker.scheduleWithFixedDelay(
                    () -> {
                        later(
                                () -> {
                                    regather();
                                    String note = CoopPeers.seat(shared);
                                    if (note != null) Grasscutter.getLogger().info("[coopworld] peers {}", note);
                                });
                    },
                    3, 3, TimeUnit.SECONDS);
        }
    }

    /** {@code /coopworld join}. */
    public static String join(Player player) {
        if (!available()) return "The shared co-op world is on the Singapore (Testing) region, not this one.";
        if (isMember(player)) return "You are already in the shared co-op world.";
        World world = shared;
        if (world != null && world.getPlayerCount() >= CAPACITY && members.size() >= CAPACITY)
            return "The shared co-op world is full (" + CAPACITY + "). Try again in a bit.";
        members.add(player.getUid());
        start();
        Grasscutter.getLogger().info("[coopworld] uid {} joined ({} members)", player.getUid(), members.size());
        later(CoopWorld::regather);
        Player host = CoopHost.get();
        return "Joining the server's shared co-op world (" + members.size() + "/" + CAPACITY + ")"
                + (host != null ? " - or search UID " + host.getUid() + " in the Co-op menu" : "")
                + ". You'll be moved in a few seconds. /cw leave to go back.";
    }

    /** {@code /coopworld leave}. */
    public static String leave(Player player) {
        if (!members.remove(player.getUid())) return "You are not in the shared co-op world.";
        if (player.getUid() == hostUid) hostUid = 0;
        later(
                () -> {
                    if (player.isInMultiplayer())
                        player.getServer().getMultiplayerSystem().leaveCoop(player);
                    restoreMap(player);
                });
        Grasscutter.getLogger().info("[coopworld] uid {} left ({} members)", player.getUid(), members.size());
        return "Leaving the shared co-op world.";
    }

    /** The client asked to go back to its own world: that is leaving, not a reason to pull them back. */
    public static void onBackToMyWorld(Player player) {
        if (player == null || !members.remove(player.getUid())) return;
        if (player.getUid() == hostUid) hostUid = 0;
        Grasscutter.getLogger().info("[coopworld] uid {} went back to their world ({} members)", player.getUid(), members.size());
        later(() -> restoreMap(player));
    }

    /** Called from Player.onLogout. */
    public static void onQuit(Player player) {
        if (player == null) return;
        members.remove(player.getUid());
        presented.remove(player.getUid());
        if (player.getUid() == hostUid) hostUid = 0;
    }

    private static List<Player> onlineMembers() {
        List<Player> players = new ArrayList<>();
        var server = Grasscutter.getGameServer();
        if (server == null) return players;
        for (int uid : members) {
            Player player = server.getPlayerByUid(uid);
            if (player == null || player.getSession() == null || !player.isOnline()) {
                members.remove(uid);
                continue;
            }
            players.add(player);
        }
        return players;
    }

    /** The current host, electing the member who already hosts the most people when there is none. */
    private static Player resolveHost() {
        var server = Grasscutter.getGameServer();
        if (server == null) return null;
        Player owned = CoopHost.ensure();
        if (owned != null) {
            CoopHost.settle();
            hostUid = owned.getUid();
            return owned;
        }
        Player current = hostUid == 0 ? null : server.getPlayerByUid(hostUid);
        if (current != null && isMember(current) && current.getSession() != null && current.isOnline())
            return current;

        Player best = null;
        int bestScore = -1;
        for (Player player : onlineMembers()) {
            World world = player.getWorld();
            int count = world == null ? 0 : world.getPlayerCount();
            boolean hosting = world != null && world.isMultiplayer() && world.getHost() == player;
            int score = hosting ? count + 100 : count;
            if (score > bestScore) {
                bestScore = score;
                best = player;
            }
        }
        hostUid = best == null ? 0 : best.getUid();
        return best;
    }

    private static boolean settled(Player player) {
        if (CoopHost.is(player)) {
            CoopHost.settle();
            return true;
        }
        return player != null && player.getSceneLoadState() == Player.SceneLoadState.LOADED;
    }

    private static String gather(Player player, Player host) {
        if (!settled(player) || !settled(host) || host == player) return null;
        World hostWorld = host.getWorld();
        if (hostWorld == null || player.getWorld() == hostWorld) return null;
        if (hostWorld.getPlayerCount() >= CAPACITY) return "The shared co-op world is full (" + CAPACITY + ").";
        try {
            var multiplayer = player.getServer().getMultiplayerSystem();
            if (player.isInMultiplayer()) multiplayer.leaveCoop(player);
            multiplayer.applyEnterMp(player, host.getUid());
            multiplayer.applyEnterMpReply(host, player.getUid(), true);
            later(CoopHost::settle);
        } catch (Throwable error) {
            Grasscutter.getLogger().error("[coopworld] could not move uid {} into uid {}'s world", player.getUid(), host.getUid(), error);
            return "Could not put you in the shared co-op world; retrying.";
        }
        return null;
    }

    private static final int STUCK_SECONDS = intEnv("DOTD_COOP_STUCK_SECONDS", 90);
    private static final java.util.Map<Integer, Player.SceneLoadState> lastState = new ConcurrentHashMap<>();
    private static final java.util.Map<Integer, Long> loadingSince = new ConcurrentHashMap<>();

    /**
     * Logs how far each guest's load got (LOADING = no SceneInitFinish yet, INIT = no EnterSceneDone
     * yet) and sends anyone stuck past {@link #STUCK_SECONDS} back to their own world, so a failed
     * join costs a loading screen instead of a force-quit.
     */
    private static void watchLoads(World world) {
        if (world == null) return;
        long now = System.currentTimeMillis();
        for (Player player : new ArrayList<>(world.getPlayers())) {
            if (player == null || CoopHost.is(player)) continue;
            int uid = player.getUid();
            var state = player.getSceneLoadState();
            var before = lastState.put(uid, state);
            if (before != state)
                Grasscutter.getLogger().info("[coopworld] guest uid {} load {} -> {}", uid, before == null ? "join" : before, state);
            if (state == Player.SceneLoadState.LOADED) {
                if (before != state) sendFullMap(player);
                loadingSince.remove(uid);
                continue;
            }
            long since = loadingSince.computeIfAbsent(uid, k -> now);
            if (now - since < STUCK_SECONDS * 1000L) continue;
            loadingSince.remove(uid);
            lastState.remove(uid);
            members.remove(uid);
            Grasscutter.getLogger().warn("[coopworld] guest uid {} stuck at {} for {}s, sending them home", uid, state, STUCK_SECONDS);
            try {
                World home = new World(player);
                home.addPlayer(player);
                player.sendPacket(new emu.grasscutter.server.packet.send.PacketPlayerEnterSceneNotify(
                        player, emu.grasscutter.net.proto.EnterTypeOuterClass.EnterType.EnterType_ENTER_SELF,
                        emu.grasscutter.game.props.EnterReason.TeamKick, player.getSceneId(), player.getPosition()));
                restoreMap(player);
                player.dropMessage("Loading into the shared co-op world timed out, so you're back in your own world. Try /cw join again.");
            } catch (Throwable error) {
                Grasscutter.getLogger().error("[coopworld] could not send uid {} home", uid, error);
            }
        }
        lastState.keySet().removeIf(uid -> world.getPlayers().stream().noneMatch(p -> p.getUid() == uid));
        loadingSince.keySet().retainAll(lastState.keySet());
    }

    /** Re-forms the shared world around every online member. Tick thread only. */
    static void regather() {
        Player host = resolveHost();
        if (host == null) {
            shared = null;
            return;
        }
        shared = host.getWorld();
        watchLoads(shared);
        checkAuthority(shared);
        for (Player player : onlineMembers()) {
            if (player == host || CoopHost.is(player) || player.getWorld() == host.getWorld()) continue;
            String note = gather(player, host);
            if (note != null) player.dropMessage(note);
        }
    }

    /** Status line for {@code /coopworld}. */
    public static String status(Player player) {
        Player host = hostUid == 0 ? null : Grasscutter.getGameServer().getPlayerByUid(hostUid);
        return "Shared co-op world: " + members.size() + "/" + CAPACITY + " members"
                + (host != null ? ", hosted by " + host.getNickname() + " (UID " + host.getUid()
                        + " - search it in the Co-op menu to join)" : ", nobody hosting yet")
                + (isMember(player) ? ". You are in it." : ". /coopworld join to hop in.");
    }

    /** Players within the member range of {@code origin}; the closest one if nobody is in range. */
    public static List<Player> near(List<Player> players, GameEntity origin) {
        List<Player> out = new ArrayList<>();
        Player closest = null;
        double best = Double.MAX_VALUE;
        for (Player p : players) {
            if (p == null || !p.isOnline() || origin == null || origin.getPosition() == null) continue;
            var avatar = p.getTeamManager().getCurrentAvatarEntity();
            var pos = avatar != null ? avatar.getPosition() : p.getPosition();
            if (pos == null) continue;
            double d = pos.computeDistance(origin.getPosition());
            if (d <= RANGE) out.add(p);
            if (d < best) {
                best = d;
                closest = p;
            }
        }
        if (out.isEmpty() && closest != null) out.add(closest);
        return out;
    }

    /** Players other than {@code opener} in the same scene within range of {@code origin}. */
    public static List<Player> mates(Player opener, GameEntity origin) {
        List<Player> out = new ArrayList<>();
        if (opener == null || opener.getScene() == null) return out;
        for (Player p : near(opener.getScene().getPlayers(), origin)) if (p != opener) out.add(p);
        return out;
    }
}

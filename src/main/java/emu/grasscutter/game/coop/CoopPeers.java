package emu.grasscutter.game.coop;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.world.World;
import emu.grasscutter.server.packet.send.PacketScenePlayerInfoNotify;
import emu.grasscutter.server.packet.send.PacketSceneTeamUpdateNotify;
import emu.grasscutter.server.packet.send.PacketSyncScenePlayTeamEntityNotify;
import emu.grasscutter.server.packet.send.PacketSyncTeamEntityNotify;
import emu.grasscutter.server.packet.send.PacketWorldPlayerInfoNotify;
import emu.grasscutter.server.packet.send.PacketWorldPlayerRTTNotify;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps peer ids (co-op slots) at 1..n in the shared co-op world. The peer id is what ties a
 * rendered avatar to the client driving it, and {@code World.getNextPeerId} only ever climbs, so in
 * a world people keep joining and leaving the numbers would run away. A free slot goes to the next
 * arrival, anyone already seated correctly is never moved, and after a change the world is told
 * again who sits where. Ported from the Krypt PS arena. Tick thread only.
 */
public final class CoopPeers {
    private CoopPeers() {}

    private static final Map<Integer, String> announced = new ConcurrentHashMap<>();

    public static String seat(World world) {
        if (world == null) return null;
        List<Player> players = new ArrayList<>();
        for (Player player : world.getPlayers()) {
            if (player != null && player.getSession() != null) players.add(player);
        }
        if (players.isEmpty()) return null;

        Player host = world.getHost();
        players.sort(Comparator.comparing((Player p) -> p != host).thenComparingInt(Player::getUid));

        int[] current = new int[players.size()];
        for (int i = 0; i < players.size(); i++) current[i] = players.get(i).getPeerId();
        int[] seats = assign(current);

        boolean changed = false;
        StringBuilder layout = new StringBuilder();
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            if (player.getPeerId() != seats[i]) {
                player.setPeerId(seats[i]);
                changed = true;
            }
            if (layout.length() > 0) layout.append(' ');
            layout.append(seats[i]).append(':').append(player.getUid());
        }

        String shape = layout.toString();
        int key = System.identityHashCode(world);
        if (!changed && shape.equals(announced.get(key))) return null;
        announced.put(key, shape);
        tell(world, players);
        return (changed ? "reseated " : "re-announced ") + shape;
    }

    static int[] assign(int[] current) {
        boolean[] taken = new boolean[current.length + 1];
        int[] seats = new int[current.length];
        for (int i = 0; i < current.length; i++) {
            int seat = current[i];
            boolean keep = seat >= 1 && seat < taken.length && !taken[seat];
            seats[i] = keep ? seat : 0;
            if (keep) taken[seat] = true;
        }
        int next = 1;
        for (int i = 0; i < seats.length; i++) {
            if (seats[i] != 0) continue;
            while (next < taken.length && taken[next]) next++;
            taken[next] = true;
            seats[i] = next;
        }
        return seats;
    }

    private static void tell(World world, List<Player> players) {
        // Only players who have finished loading: a re-announce landing mid-load is one more way to
        // strand a guest on the loading screen, and SceneInitFinish sends a loader all of this anyway.
        List<Player> loaded = new ArrayList<>();
        for (Player player : players) {
            if (player.hasSentLoginPackets() && player.getSceneLoadState() == Player.SceneLoadState.LOADED)
                loaded.add(player);
        }
        for (Player player : loaded) {
            try {
                player.getSession().send(new PacketWorldPlayerInfoNotify(world));
                player.getSession().send(new PacketScenePlayerInfoNotify(world));
                player.getSession().send(new PacketWorldPlayerRTTNotify(world));
                player.getSession().send(new PacketSyncTeamEntityNotify(player));
                player.getSession().send(new PacketSyncScenePlayTeamEntityNotify(player));
            } catch (Throwable error) {
                Grasscutter.getLogger().error("[coopworld] could not re-seat uid {}", player.getUid(), error);
            }
        }
        for (Player player : players) {
            if (!player.hasSentLoginPackets()) continue;
            try {
                var update = new PacketSceneTeamUpdateNotify(player);
                for (Player to : loaded) to.sendPacket(update);
            } catch (Throwable error) {
                Grasscutter.getLogger().error("[coopworld] could not announce the team of uid {}", player.getUid(), error);
            }
        }
    }
}

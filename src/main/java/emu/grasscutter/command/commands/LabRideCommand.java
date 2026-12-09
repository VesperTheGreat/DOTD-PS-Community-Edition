package emu.grasscutter.command.commands;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.command.Command;
import emu.grasscutter.command.CommandHandler;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.binout.ScenePointEntry;
import emu.grasscutter.game.lab.Lab;
import emu.grasscutter.game.lab.LabFeedback;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.server.event.player.PlayerTeleportEvent.TeleportType;
import emu.grasscutter.server.packet.send.PacketCreateVehicleRsp;
import java.util.LinkedHashMap;
import java.util.Map;
import picocli.CommandLine;

/**
 * Diamonds Lab: summons a Waverider or Beidou's ship from the nearest Waverider waypoint, the way the
 * official waypoint does it — the boat belongs to a SceneVehicleSummonPoint, appears on that point's water
 * spot, and the owner is sent CreateVehicleRsp. Without those two the client hid the boat and offered no
 * F prompt. The boat spawns just ahead of the player; nobody is teleported.
 */
@Command(
        label = "ride",
        aliases = {"boat", "waverider"},
        targetRequirement = Command.TargetRequirement.ONLINE)
public final class LabRideCommand implements CommandHandler {
    static final Map<String, Integer> VEHICLES = new LinkedHashMap<>();

    static {
        VEHICLES.put("boat", 45001001);
        VEHICLES.put("beidou", 45001002);
    }

    private static final double AHEAD = 4;

    @Override
    public CommandLine createCommandLine(Player sender, Player targetPlayer) {
        return new CommandLine(new Root(sender));
    }

    @CommandLine.Command(name = "ride")
    private static final class Root implements Runnable {
        private final Player sender;

        @CommandLine.Parameters(index = "0", arity = "0..1", paramLabel = "<boat|beidou>")
        private String kind;

        private Root(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            if (sender == null) return;
            String key = kind == null ? "boat" : kind.toLowerCase();
            Integer gadgetId = VEHICLES.get(key);
            if (gadgetId == null) {
                sender.dropMessage("Rides: /ride boat (Waverider) or /ride beidou (Beidou's ship).");
                return;
            }
            final int id = gadgetId;
            Grasscutter.getGameServer().getScheduler().scheduleDelayedTask(() -> spawn(sender, key, id), 1);
        }
    }

    /** Nearest Waverider waypoint in the player's scene, or null. */
    private static ScenePointEntry nearestSummonPoint(Player player) {
        var ids = GameData.getScenePointsPerScene().get(player.getSceneId());
        if (ids == null) return null;
        ScenePointEntry best = null;
        double bestDist = Double.MAX_VALUE;
        for (int pointId : ids) {
            var entry = GameData.getScenePointEntryById(player.getSceneId(), pointId);
            if (entry == null || entry.getPointData() == null) continue;
            var data = entry.getPointData();
            if (!"SceneVehicleSummonPoint".equals(data.getType()) || data.getTranPos() == null) continue;
            double d = data.getTranPos().computeDistance(player.getPosition());
            if (d < bestDist) {
                bestDist = d;
                best = entry;
            }
        }
        return best;
    }

    /** The point's water spot closest to the player (the official waypoint picks one the same way). */
    private static Position waterSpot(Position from, ScenePointEntry entry) {
        var data = entry.getPointData();
        Position[] spots = data.getBornPointList();
        if (spots == null || spots.length == 0) return data.getTranPos().clone();
        Position best = spots[0];
        for (Position spot : spots) if (spot.computeDistance(from) < best.computeDistance(from)) best = spot;
        return best.clone();
    }

    /** Tick thread only. Never moves the player: the boat appears just ahead of them, facing their way. */
    static void spawn(Player player, String key, int gadgetId) {
        try {
            if (player.getScene() == null) return;
            ScenePointEntry point = nearestSummonPoint(player);
            int pointId = point != null ? point.getPointData().getId() : 0;
            Position rot = player.getRotation().clone();
            double yaw = Math.toRadians(rot.getY());
            Position pos = player.getPosition().clone();
            pos.addX((float) (Math.sin(yaw) * AHEAD));
            pos.addZ((float) (Math.cos(yaw) * AHEAD));
            // Spawns the boat, clears the owner's previous one, and tells the owner it is theirs.
            player.sendPacket(new PacketCreateVehicleRsp(player, gadgetId, pointId, pos, rot));
            Grasscutter.getLogger().info("[ride] {} uid {} point {} at {}", key, player.getUid(), pointId, pos);
            player.dropMessage("Your " + key + " is right in front of you — walk up and press F. It floats best on water.");
            LabFeedback.used(player, "ride");
        } catch (Throwable error) {
            Grasscutter.getLogger().warn("[ride] {} failed for uid {}", key, player.getUid(), error);
            player.dropMessage("Couldn't summon that boat here.");
        }
    }
}

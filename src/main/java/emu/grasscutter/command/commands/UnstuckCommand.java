package emu.grasscutter.command.commands;

import emu.grasscutter.GameConstants;
import emu.grasscutter.command.Command;
import emu.grasscutter.command.CommandHandler;
import emu.grasscutter.command.CommandOutput;
import emu.grasscutter.data.GameData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.server.event.player.PlayerTeleportEvent.TeleportType;
import picocli.CommandLine;

@Command(
        label = "unstuck",
        aliases = {"stuck"},
        targetRequirement = Command.TargetRequirement.ONLINE,
        threading = true)
public final class UnstuckCommand implements CommandHandler {

    @Override
    public CommandLine createCommandLine(Player sender, Player targetPlayer) {
        return new CommandLine(new Root(sender, targetPlayer));
    }

    static boolean usable(Position position) {
        return position != null
                && Float.isFinite(position.getX())
                && Float.isFinite(position.getY())
                && Float.isFinite(position.getZ());
    }

    static Position fallback(int sceneId, Position spawn) {
        if (usable(spawn)) return new Position(spawn);
        return sceneId == 3 ? new Position(GameConstants.START_POSITION) : null;
    }

    @CommandLine.Command(name = "unstuck")
    private static final class Root implements Runnable {
        private final Player sender;
        private final Player targetPlayer;

        private Root(Player sender, Player targetPlayer) {
            this.sender = sender;
            this.targetPlayer = targetPlayer;
        }

        @Override
        public void run() {
            Player target = sender;
            if (target == null || target.getWorld() == null || target.getScene() == null) return;

            int sceneId = target.getSceneId();
            var unlocked = target.getUnlockedScenePoints(sceneId);

            Position origin = target.getPosition();
            Integer bestId = null;
            Position bestPos = null;
            double bestDist = Double.MAX_VALUE;
            for (int pointId : unlocked) {
                if (target.isScenePointForceLocked(sceneId, pointId)) continue;
                var entry = GameData.getScenePointEntryById(sceneId, pointId);
                if (entry == null || entry.getPointData() == null) continue;
                var point = entry.getPointData();
                Position p = point.getTranPos() != null ? point.getTranPos() : point.getPos();
                if (!usable(p)) continue;
                double dx = p.getX() - origin.getX();
                double dy = p.getY() - origin.getY();
                double dz = p.getZ() - origin.getZ();
                double d = dx * dx + dy * dy + dz * dz;
                if (d < bestDist) {
                    bestDist = d;
                    bestId = pointId;
                    bestPos = p;
                }
            }

            Position rot = null;
            if (bestId != null) {
                var bestPoint = GameData.getScenePointEntryById(sceneId, bestId).getPointData();
                rot = bestPoint.getTranRot() != null ? bestPoint.getTranRot() : bestPoint.getRot();
            } else {
                var config = target.getScene().getScriptManager().getConfig();
                bestPos = config != null ? config.resolveBornPos() : null;
                bestPos = fallback(sceneId, bestPos);
                if (bestPos == null) {
                    CommandOutput.sendMessage(sender, "No safe recovery position is available in this scene.");
                    return;
                }
                if (config != null) rot = config.resolveBornRot();
            }
            if (usable(rot)) {
                target.getRotation().set(rot);
            }

            target.getStaminaManager().stopSustainedStaminaHandler();

            for (var entity : target.getTeamManager().getActiveTeam()) {
                if (!entity.isAlive()) {
                    target.getTeamManager().reviveAvatar(entity.getAvatar());
                }
            }

            boolean transferred =
                    target.getWorld()
                            .transferPlayerToScene(
                                    target, sceneId, TeleportType.COMMAND, new Position(bestPos));
            if (!transferred) {
                CommandOutput.sendMessage(
                        sender,
                        "Unstuck failed to transfer "
                                + target.getNickname()
                                + "; please relog and try /unstuck again.");
                return;
            }

            CommandOutput.sendMessage(
                    sender,
                    "Unstuck: teleported "
                            + target.getNickname()
                            + (bestId != null
                                    ? " to the nearest unlocked waypoint (point " + bestId + ")."
                                    : " to the safe scene spawn."));
        }
    }
}

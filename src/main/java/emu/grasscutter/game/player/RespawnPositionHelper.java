package emu.grasscutter.game.player;

import emu.grasscutter.GameConstants;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.binout.ScenePointEntry;
import emu.grasscutter.data.common.PointData;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.utils.Utils;
import java.util.Set;

/** Nearest unlocked teleport waypoint for open-world revive. */
public final class RespawnPositionHelper {
    private RespawnPositionHelper() {}

    public static Position find(Player player) {
        if (player == null) {
            return GameConstants.START_POSITION.clone();
        }
        Position deathPos = player.getPosition();
        int sceneId = player.getSceneId();
        Set<Integer> unlocked;
        try {
            unlocked = player.getUnlockedScenePoints(sceneId);
        } catch (Throwable t) {
            Grasscutter.getLogger()
                    .warn("getUnlockedScenePoints failed sceneId={}", sceneId, t);
            return fallback(player, deathPos);
        }
        if (unlocked == null || unlocked.isEmpty()) {
            Grasscutter.getLogger()
                    .info(
                            "No unlocked scene points for uid={} sceneId={}, use safe spawn",
                            player.getUid(),
                            sceneId);
            return fallback(player, deathPos);
        }

        ScenePointEntry best = null;
        double bestDist = Double.MAX_VALUE;
        for (Integer pointId : unlocked) {
            if (pointId == null || player.isScenePointForceLocked(sceneId, pointId)) continue;
            ScenePointEntry entry;
            try {
                entry = GameData.getScenePointEntryById(sceneId, pointId);
            } catch (Throwable ignored) {
                continue;
            }
            if (entry == null || entry.getPointData() == null) continue;
            PointData pd = entry.getPointData();
            if (!isTeleportWaypoint(pd.getType())) continue;
            Position pos = pd.getTranPos();
            if (pos == null) pos = pd.getPos();
            if (!usable(pos)) continue;
            double dist = Utils.getDist(pos, deathPos);
            if (dist < bestDist) {
                bestDist = dist;
                best = entry;
            }
        }
        if (best == null) {
            Grasscutter.getLogger()
                    .info(
                            "No matching teleport waypoint for uid={} sceneId={} unlocked={}, use safe spawn",
                            player.getUid(),
                            sceneId,
                            unlocked.size());
            return fallback(player, deathPos);
        }
        PointData pd = best.getPointData();
        Position out = pd.getTranPos();
        if (out == null) out = pd.getPos();
        return out.clone();
    }

    static boolean usable(Position position) {
        return position != null
                && Float.isFinite(position.getX())
                && Float.isFinite(position.getY())
                && Float.isFinite(position.getZ());
    }

    private static Position fallback(Player player, Position deathPos) {
        var scene = player.getScene();
        if (scene != null && scene.getScriptManager() != null) {
            var config = scene.getScriptManager().getConfig();
            if (config != null && usable(config.resolveBornPos())) {
                return new Position(config.resolveBornPos());
            }
        }
        if (player.getSceneId() == 3) return GameConstants.START_POSITION.clone();
        return deathPos.clone();
    }

    private static boolean isTeleportWaypoint(String type) {
        if (type == null) return false;
        // 7.0 scene points use TransPointNormal; older data may use SceneTransPoint.
        return "SceneTransPoint".equals(type)
                || "TransPointNormal".equals(type)
                || "TransPoint".equals(type)
                || type.contains("TransPoint");
    }
}

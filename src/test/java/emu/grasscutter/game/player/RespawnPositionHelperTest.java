package emu.grasscutter.game.player;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.GameConstants;
import emu.grasscutter.game.world.Position;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class RespawnPositionHelperTest {
    @Test
    void tutorialDrowningWithoutWaypointsUsesSafeSpawn() {
        var player = player(3, Set.of());
        Position result = RespawnPositionHelper.find(player);
        assertEquals(GameConstants.START_POSITION.getX(), result.getX());
        assertEquals(GameConstants.START_POSITION.getY(), result.getY());
        assertEquals(GameConstants.START_POSITION.getZ(), result.getZ());
        assertNotSame(GameConstants.START_POSITION, result);
        assertNotSame(player.getPosition(), result);
    }

    @Test
    void invalidWaypointsAlsoUseSafeTutorialSpawn() {
        Position result = RespawnPositionHelper.find(player(3, Set.of(Integer.MAX_VALUE)));
        assertEquals(GameConstants.START_POSITION.getX(), result.getX());
        assertEquals(GameConstants.START_POSITION.getY(), result.getY());
    }

    @Test
    void dungeonWithoutSpawnDoesNotTeleportToOverworldBeach() {
        var player = player(200, Set.of());
        Position result = RespawnPositionHelper.find(player);
        assertEquals(player.getPosition().getX(), result.getX());
        assertEquals(player.getPosition().getY(), result.getY());
        assertNotSame(player.getPosition(), result);
    }

    @Test
    void rejectsNonFiniteWaypointCoordinates() {
        assertFalse(RespawnPositionHelper.usable(null));
        assertFalse(RespawnPositionHelper.usable(new Position(Float.NaN, 1, 2)));
        assertFalse(RespawnPositionHelper.usable(new Position(1, Float.POSITIVE_INFINITY, 2)));
        assertTrue(RespawnPositionHelper.usable(new Position(1, 2, 3)));
    }

    private static Player player(int scene, Set<Integer> points) {
        return new Player() {
            @Override public int getSceneId() { return scene; }
            @Override public Position getPosition() { return new Position(100, -50, 200); }
            @Override public Set<Integer> getUnlockedScenePoints(int id) { return points; }
        };
    }
}

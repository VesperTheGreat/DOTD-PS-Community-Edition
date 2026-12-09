package emu.grasscutter.command.commands;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.GameConstants;
import emu.grasscutter.command.Command;
import emu.grasscutter.game.world.Position;
import org.junit.jupiter.api.Test;

final class UnstuckCommandTest {
    @Test
    void tutorialWithoutWaypointsUsesStartPosition() {
        Position result = UnstuckCommand.fallback(3, null);
        assertNotNull(result);
        assertNotSame(GameConstants.START_POSITION, result);
        assertEquals(GameConstants.START_POSITION.getX(), result.getX());
        assertEquals(GameConstants.START_POSITION.getY(), result.getY());
        assertEquals(GameConstants.START_POSITION.getZ(), result.getZ());
    }

    @Test
    void authoredSpawnIsCopiedWithoutChangingScene() {
        var spawn = new Position(1, 2, 3);
        var result = UnstuckCommand.fallback(200, spawn);
        assertNotSame(spawn, result);
        assertEquals(spawn.getX(), result.getX());
        assertEquals(spawn.getY(), result.getY());
        assertEquals(spawn.getZ(), result.getZ());
    }

    @Test
    void missingDungeonSpawnDoesNotEscapeToOverworld() {
        assertNull(UnstuckCommand.fallback(200, null));
    }

    @Test
    void invalidCoordinatesAreNotRecoveryDestinations() {
        assertFalse(UnstuckCommand.usable(null));
        assertFalse(UnstuckCommand.usable(new Position(Float.NaN, 0, 0)));
        assertFalse(UnstuckCommand.usable(new Position(0, Float.POSITIVE_INFINITY, 0)));
        assertFalse(UnstuckCommand.usable(new Position(0, 0, Float.NEGATIVE_INFINITY)));
        assertNull(UnstuckCommand.fallback(200, new Position(Float.NaN, 0, 0)));
        assertTrue(UnstuckCommand.usable(UnstuckCommand.fallback(3, new Position(Float.NaN, 0, 0))));
    }

    @Test
    void recoveryRemainsPermissionlessAndConsoleSafe() {
        assertEquals("", UnstuckCommand.class.getAnnotation(Command.class).permission());
        assertEquals(0, new UnstuckCommand().createCommandLine(null, null).execute());
    }
}

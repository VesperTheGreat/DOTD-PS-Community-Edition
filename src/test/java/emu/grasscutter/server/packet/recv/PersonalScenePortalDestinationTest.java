package emu.grasscutter.server.packet.recv;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.common.PointData;
import org.junit.jupiter.api.Test;

final class PersonalScenePortalDestinationTest {
    @Test
    void capeOathPortal25StaysInItsCurrentScene() {
        var point = point("{\"$type\":\"SceneTransPoint\",\"type\":\"PORTAL\",\"gadgetId\":70110003}");
        assertEquals(0, point.getTranSceneId());
        assertEquals(3, HandlerPersonalSceneJumpReq.destinationScene(3, point));
        assertEquals(9, HandlerPersonalSceneJumpReq.destinationScene(9, point));
    }

    @Test
    void explicitCrossSceneDestinationWins() {
        assertEquals(5, HandlerPersonalSceneJumpReq.destinationScene(3,
                point("{\"$type\":\"SceneTransPoint\",\"type\":\"PORTAL\",\"tranSceneId\":5}")));
    }

    @Test
    void unknownAndWaypointTypesCannotDefaultToPortalTransfers() {
        assertEquals(0, HandlerPersonalSceneJumpReq.destinationScene(3,
                point("{\"$type\":\"SceneTransPoint\"}")));
        assertEquals(0, HandlerPersonalSceneJumpReq.destinationScene(3,
                point("{\"$type\":\"DungeonEntry\",\"type\":\"PORTAL\"}")));
    }

    private PointData point(String json) {
        return new Gson().fromJson(json, PointData.class);
    }
}

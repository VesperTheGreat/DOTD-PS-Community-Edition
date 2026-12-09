package emu.grasscutter.game.managers;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.common.PointData;
import org.junit.jupiter.api.Test;

final class ChenyuStatueRecognitionTest {
    @Test
    void chenyuPoint1204IsAStatueWithoutSpringVolume() {
        var point = new Gson().fromJson(
                "{\"$type\":\"SceneTransPoint\",\"type\":\"TOWER\",\"gadgetId\":70110004,\"npcId\":1291,\"areaId\":47}",
                PointData.class);
        assertEquals(0, point.getMaxSpringVolume());
        assertTrue(StatueTalkQuests.isStatuePoint(point));
        assertTrue(StatueTalkQuests.isGoddessNpc(1291));
    }

    @Test
    void ordinaryWaypointsAndAbyssPortalAreNotStatues() {
        var gson = new Gson();
        for (int gadget : new int[] {70110002, 70010006, 70800001}) {
            assertFalse(StatueTalkQuests.isStatuePoint(gson.fromJson(
                    "{\"$type\":\"SceneTransPoint\",\"gadgetId\":" + gadget + "}", PointData.class)));
        }
        assertFalse(StatueTalkQuests.isStatuePoint(null));
    }
}

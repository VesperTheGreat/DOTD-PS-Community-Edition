package emu.grasscutter.game.managers;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.common.PointData;
import org.junit.jupiter.api.Test;

final class StatueTalkQuestsTest {
    @Test
    void chenyuStatue1204WithoutSpringVolumeIsStillAStatue() {
        var point = point("{\"$type\":\"SceneTransPoint\",\"type\":\"TOWER\",\"gadgetId\":70110004,\"npcId\":1291,\"areaId\":47}");
        assertEquals(0, point.getMaxSpringVolume());
        assertTrue(StatueTalkQuests.isStatuePoint(point));
        assertTrue(StatueTalkQuests.isGoddessNpc(1291));
    }

    @Test
    void existingStatueVariantsRemainRecognised() {
        assertTrue(StatueTalkQuests.isStatuePoint(point("{\"maxSpringVolume\":5000}")));
        for (int gadget : new int[] {70130009, 70130010, 70130011, 73176017}) {
            assertTrue(StatueTalkQuests.isStatuePoint(point("{\"gadgetId\":" + gadget + "}")));
        }
    }

    @Test
    void ordinaryWaypointsAndPortalsDoNotBecomeStatues() {
        assertFalse(StatueTalkQuests.isStatuePoint(null));
        assertFalse(StatueTalkQuests.isStatuePoint(point("{\"gadgetId\":70110002}")));
        assertFalse(StatueTalkQuests.isStatuePoint(point("{\"gadgetId\":70110003,\"type\":\"PORTAL\"}")));
    }

    private PointData point(String json) {
        return new Gson().fromJson(json, PointData.class);
    }
}

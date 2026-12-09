package emu.grasscutter.server.packet.send;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.excels.world.WeatherData;
import emu.grasscutter.game.props.ClimateType;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Regression for quest 35901 storm leakage after a cross-scene transfer. */
final class PacketSceneAreaWeatherNotifyTest {
    private static final Gson JSON = new Gson();

    private static WeatherData area(int id, int scene, int gadget) {
        return JSON.fromJson(
                "{\"areaID\":" + id + ",\"sceneID\":" + scene + ",\"gadgetID\":" + gadget + "}",
                WeatherData.class);
    }

    @Test
    void questStormIsSentWithItsRealWeatherGadgetInMondstadt() {
        var data = area(3, 3, 70020003);
        var proto = PacketSceneAreaWeatherNotify.forScene(3, 3, ClimateType.CLIMATE_SUNNY, data);
        assertEquals(3, proto.getWeatherAreaId());
        assertEquals(70020003, proto.getWeatherGadgetId());
        assertEquals(ClimateType.CLIMATE_SUNNY.getValue(), proto.getClimateType());
    }

    @Test
    void stormGadgetDoesNotLeakIntoTheNextDungeonScene() {
        var data = area(3, 3, 70020003);
        var proto =
                PacketSceneAreaWeatherNotify.forScene(1004, 3, ClimateType.CLIMATE_CLOUDY, data);
        assertEquals(0, proto.getWeatherAreaId());
        assertEquals(0, proto.getWeatherGadgetId());
        assertEquals(ClimateType.CLIMATE_SUNNY.getValue(), proto.getClimateType());
        // The player's saved selection is not overwritten; scene 3 can reuse it.
        assertEquals(
                3,
                PacketSceneAreaWeatherNotify.forScene(3, 3, ClimateType.CLIMATE_SUNNY, data)
                        .getWeatherAreaId());
    }

    @Test
    void weatherAreaIdsAreNotSceneIds() {
        var data = area(2150, 4, 70020001);
        assertEquals(
                2150,
                PacketSceneAreaWeatherNotify.forScene(4, 2150, ClimateType.CLIMATE_SUNNY, data)
                        .getWeatherAreaId());
        assertEquals(
                0,
                PacketSceneAreaWeatherNotify.forScene(2150, 2150, ClimateType.CLIMATE_SUNNY, data)
                        .getWeatherAreaId());
    }

    @Test
    void directClimateChangesWithNoAreaStayAvailable() {
        var proto = PacketSceneAreaWeatherNotify.forScene(3, 0, ClimateType.CLIMATE_CLOUDY, null);
        assertEquals(0, proto.getWeatherAreaId());
        assertEquals(0, proto.getWeatherGadgetId());
        assertEquals(ClimateType.CLIMATE_CLOUDY.getValue(), proto.getClimateType());
    }

    @Test
    void theValueMapReachesTheClientForItsOwnScene() {
        var proto = PacketSceneAreaWeatherNotify.forScene(
                3, 1004, ClimateType.CLIMATE_RAIN, null,
                Map.of(1004, "Weather_Rainy"), 0);
        assertEquals("Weather_Rainy", proto.getWeatherValueMapOrThrow(1004));
        assertEquals(1004, proto.getWeatherAreaId());
    }

    @Test
    void aForeignAreaClearsTheValueMapAndTheClientGadget() {
        var data = area(3, 3, 70020003);
        var proto = PacketSceneAreaWeatherNotify.forScene(
                1004, 3, ClimateType.CLIMATE_RAIN, data,
                Map.of(1004, "Weather_Rainy"), 70020009);
        assertEquals(0, proto.getWeatherValueMapCount());
        assertEquals(0, proto.getWeatherGadgetId());
        assertEquals(0, proto.getWeatherAreaId());
        // Sunny, never rain, inside a dungeon the area does not belong to.
        assertEquals(ClimateType.CLIMATE_SUNNY.getValue(), proto.getClimateType());
    }

    @Test
    void theClientGadgetIsPreferredOverTheExcelRow() {
        var data = area(3, 3, 70020003);
        var proto = PacketSceneAreaWeatherNotify.forScene(
                3, 3, ClimateType.CLIMATE_SUNNY, data, Map.of(), 70020009);
        assertEquals(70020009, proto.getWeatherGadgetId());
    }

    @Test
    void clientReportedWeatherValuesRideTheNotify() {
        var proto = PacketSceneAreaWeatherNotify.forScene(
                3, 1004, ClimateType.CLIMATE_RAIN, null,
                Map.of(1004, "Weather_Rainy"), 0);
        assertEquals("Weather_Rainy", proto.getWeatherValueMapOrThrow(1004));
        assertEquals(ClimateType.CLIMATE_RAIN.getValue(), proto.getClimateType());
    }

    @Test
    void foreignAreaClearsTheReportedValuesAndGadgetToo() {
        var data = area(3, 3, 70020003);
        var proto = PacketSceneAreaWeatherNotify.forScene(
                1004, 3, ClimateType.CLIMATE_RAIN, data,
                Map.of(3, "Weather_Rainy"), 70020003);
        assertEquals(0, proto.getWeatherValueMapCount());
        assertEquals(0, proto.getWeatherGadgetId());
        assertEquals(0, proto.getWeatherAreaId());
    }

    @Test
    void anExplicitGadgetWinsOverTheExcelRow() {
        var data = area(5, 3, 70020005);
        var proto = PacketSceneAreaWeatherNotify.forScene(
                3, 5, ClimateType.CLIMATE_RAIN, data, Map.of(), 70020099);
        assertEquals(70020099, proto.getWeatherGadgetId());
        // And without one, the row's own gadget still applies.
        assertEquals(70020005, PacketSceneAreaWeatherNotify.forScene(
                3, 5, ClimateType.CLIMATE_RAIN, data, Map.of(), 0).getWeatherGadgetId());
    }
}

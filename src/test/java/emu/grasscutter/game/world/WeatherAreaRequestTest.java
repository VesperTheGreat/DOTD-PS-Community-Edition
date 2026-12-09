package emu.grasscutter.game.world;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.excels.world.WeatherData;
import emu.grasscutter.game.props.ClimateType;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The client's SetSceneWeatherAreaReq → the weather the scene should receive. */
final class WeatherAreaRequestTest {
    private static final Gson JSON = new Gson();

    private static WeatherData row(
            int areaId, int weatherAreaId, int scene, int priority, String value, String climate) {
        return JSON.fromJson(
                "{\"areaID\":" + areaId
                        + ",\"weatherAreaId\":" + weatherAreaId
                        + ",\"sceneID\":" + scene
                        + ",\"priority\":" + priority
                        + ",\"templateName\":\"" + value + "\""
                        + ",\"defaultClimate\":\"" + climate + "\""
                        + ",\"gadgetID\":" + (70020000 + areaId) + "}",
                WeatherData.class);
    }

    private static final Collection<WeatherData> EXCEL = List.of(
            row(1, 1, 3, 100, "Weather_Sunny", "CLIMATE_SUNNY"),
            row(1004, 1004, 3, 50, "Weather_Standard", "CLIMATE_SUNNY"),
            // Most rows for the rain value say rain; a few outliers say otherwise.
            row(2001, 2001, 3, 50, "Weather_Rainy", "CLIMATE_RAIN"),
            row(2002, 2002, 5, 50, "Weather_Rainy", "CLIMATE_RAIN"),
            row(2003, 2003, 7, 50, "Weather_Rainy", "CLIMATE_SUNNY"),
            // Same weatherAreaId in two scenes: the current scene's row must win.
            row(3001, 3001, 3, 10, "Weather_Snowman", "CLIMATE_SNOW"),
            row(3002, 3001, 9, 90, "Weather_Snowman", "CLIMATE_SNOW"));

    @Test
    void rainValueResolvesToTheRainClimate() {
        var resolved = WeatherAreaRequest.resolve(
                3, false, Map.of(2001, "Weather_Rainy"), 0, EXCEL);
        assertNotNull(resolved);
        assertEquals(ClimateType.CLIMATE_RAIN, resolved.climate());
        assertEquals(2001, resolved.areaId());
        assertEquals("Weather_Rainy", resolved.values().get(2001));
    }

    @Test
    void modalClimateBeatsTheOutlierRows() {
        var resolved = WeatherAreaRequest.resolve(
                3, false, Map.of(2003, "Weather_Rainy"), 0, EXCEL);
        assertNotNull(resolved);
        assertEquals(ClimateType.CLIMATE_RAIN, resolved.climate());
    }

    @Test
    void lockedWeatherIsIgnored() {
        assertNull(WeatherAreaRequest.resolve(
                3, true, Map.of(2001, "Weather_Rainy"), 0, EXCEL));
    }

    @Test
    void sameSceneRowWinsTheAreaLookup() {
        var resolved = WeatherAreaRequest.resolve(
                3, false, Map.of(3001, "Weather_Snowman"), 0, EXCEL);
        assertNotNull(resolved);
        // Scene 9's higher-priority row belongs to another scene; scene 3's row is the one.
        assertEquals(3, EXCEL.stream()
                .filter(r -> r.getAreaID() == resolved.areaId())
                .findFirst()
                .orElseThrow()
                .getSceneID());
        assertEquals(ClimateType.CLIMATE_SNOW, resolved.climate());
    }

    @Test
    void unknownValueStillReachesTheSceneWithNoClimateChange() {
        var resolved = WeatherAreaRequest.resolve(
                3, false, Map.of(9999, "Weather_FromANewerClient"), 0, EXCEL);
        assertNotNull(resolved);
        assertEquals(ClimateType.CLIMATE_NONE, resolved.climate());
        assertEquals(9999, resolved.areaId());
    }

    @Test
    void emptyRequestDoesNothing() {
        assertNull(WeatherAreaRequest.resolve(3, false, Map.of(), 0, EXCEL));
    }
}

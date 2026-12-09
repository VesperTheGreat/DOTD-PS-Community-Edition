package emu.grasscutter.game.world;

import emu.grasscutter.data.excels.world.WeatherData;
import emu.grasscutter.game.props.ClimateType;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Resolves a client SetSceneWeatherAreaReq into the weather to apply. The client drives
 * overworld weather: when the player's weather area changes it reports the area's weather
 * value (a TemplateName from WeatherExcelConfigData, e.g. "Weather_Rainy") and expects the
 * server to echo a SceneAreaWeatherNotify. Pure logic so the derivation is testable.
 */
public final class WeatherAreaRequest {
    private WeatherAreaRequest() {}

    /**
     * @param areaId the primary weather area to store (0 = keep the current one)
     * @param climate derived from the value's rows; CLIMATE_NONE = keep the current one
     * @param gadget the gadget the client asked for, else the row's (0 = none)
     * @param values the value map to echo in SceneAreaWeatherNotify
     */
    public record Resolved(int areaId, ClimateType climate, int gadget, Map<Integer, String> values) {}

    public static Resolved resolve(
            int sceneId,
            boolean weatherLocked,
            Map<Integer, String> values,
            int reqGadget,
            Collection<WeatherData> weatherData) {
        if (weatherLocked || values == null || values.isEmpty()) {
            return null;
        }

        var climateByValue = modalClimateByValue(weatherData);
        var rowByArea = bestRowByArea(sceneId, weatherData);

        // Primary entry: same-scene rows first, then excel priority, then the lowest area id
        // for determinism. This is the area id stored on the player, so scene init can
        // restore a sensible climate. An area with no excel row still counts, at the lowest
        // rank, so the client's value reaches the scene unchanged.
        int bestRank = -1;
        int bestArea = 0;
        String bestValue = null;
        ClimateType rowClimate = ClimateType.CLIMATE_NONE;
        for (var entry : values.entrySet()) {
            int area = entry.getKey();
            String value = entry.getValue();
            var row = rowByArea.get(area);
            int rank;
            ClimateType fallbackClimate;
            if (row == null) {
                rank = 0;
                fallbackClimate = ClimateType.CLIMATE_NONE;
            } else {
                boolean sameScene = row.getSceneID() > 0 && row.getSceneID() == sceneId;
                rank = (sameScene ? 2_000_000_000 : 1_000_000_000) + row.getPriority();
                fallbackClimate = row.getDefaultClimate();
            }
            if (rank > bestRank) {
                bestRank = rank;
                bestArea = area;
                bestValue = value;
                rowClimate = fallbackClimate;
            }
        }
        if (bestValue == null) {
            return null;
        }

        ClimateType climate = climateByValue.get(bestValue);
        if (climate == null) {
            climate = rowClimate;
        }

        var gadgetRow = rowByArea.get(bestArea);
        int gadget = reqGadget;
        if (gadget <= 0
                && gadgetRow != null
                && gadgetRow.getSceneID() == sceneId) {
            gadget = gadgetRow.getGadgetID();
        }

        return new Resolved(gadgetRow != null ? gadgetRow.getWeatherAreaId() : bestArea,
                climate, gadget, values);
    }

    /** One row per weather area id: same-scene rows first, then priority, then lowest id. */
    static Map<Integer, WeatherData> bestRowByArea(int sceneId, Collection<WeatherData> weatherData) {
        var byArea = new HashMap<Integer, WeatherData>();
        for (var row : weatherData) {
            int area = row.getWeatherAreaId();
            if (area <= 0) continue;
            var existing = byArea.get(area);
            if (existing == null || rankOf(sceneId, row) > rankOf(sceneId, existing)) {
                byArea.put(area, row);
            }
        }
        return byArea;
    }

    private static long rankOf(int sceneId, WeatherData row) {
        boolean sameScene = row.getSceneID() > 0 && row.getSceneID() == sceneId;
        return (sameScene ? 2_000_000_000L : 1_000_000_000L) * 1_000L
                + (long) row.getPriority() * 1_000L
                + Math.floorMod(row.getAreaID(), 1_000L);
    }

    /** Most common climate per weather value across the excel; ties break on enum order. */
    static Map<String, ClimateType> modalClimateByValue(Collection<WeatherData> weatherData) {
        var votes = new HashMap<String, Map<ClimateType, Integer>>();
        for (var row : weatherData) {
            var value = row.getTemplateName();
            if (value == null || value.isEmpty()) continue;
            votes.computeIfAbsent(value, k -> new HashMap<>())
                    .merge(row.getDefaultClimate(), 1, Integer::sum);
        }
        var result = new HashMap<String, ClimateType>();
        for (var entry : votes.entrySet()) {
            ClimateType best = null;
            int bestCount = 0;
            for (var vote : entry.getValue().entrySet()) {
                var climate = vote.getKey();
                if (climate == null) continue;
                int count = vote.getValue();
                if (count > bestCount
                        || (count == bestCount && best != null && climate.ordinal() < best.ordinal())) {
                    best = climate;
                    bestCount = count;
                }
            }
            if (best != null) {
                result.put(entry.getKey(), best);
            }
        }
        return result;
    }
}

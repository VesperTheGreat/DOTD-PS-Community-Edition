package emu.grasscutter.server.packet.send;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.world.WeatherData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ClimateType;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.SceneAreaWeatherNotifyOuterClass.SceneAreaWeatherNotify;
import java.util.Map;

public class PacketSceneAreaWeatherNotify extends BasePacket {

    /**
     * Player.weatherId holds the last selected weather area. It persists across
     * scene transfers, but weather areas and their gadgets belong to a specific
     * scene. Do not send Mondstadt's storm gadget into a dungeon or another map.
     *
     * Keep the stored area unchanged so returning to the original scene can
     * restore its weather after SceneInitFinishReq.
     */
    static SceneAreaWeatherNotify forScene(
            int sceneId, int weatherId, ClimateType climate, WeatherData weatherData) {
        return forScene(sceneId, weatherId, climate, weatherData, Map.of(), 0);
    }

    static SceneAreaWeatherNotify forScene(
            int sceneId,
            int weatherId,
            ClimateType climate,
            WeatherData weatherData,
            Map<Integer, String> weatherValues,
            int gadget) {
        boolean foreignArea = weatherData != null
                && weatherData.getSceneID() > 0
                && weatherData.getSceneID() != sceneId;
        int effectiveWeatherId = foreignArea ? 0 : weatherId;
        ClimateType effectiveClimate =
                foreignArea ? ClimateType.CLIMATE_SUNNY : climate;
        int effectiveGadget = foreignArea
                ? 0
                : (gadget > 0
                        ? gadget
                        : weatherData != null ? weatherData.getGadgetID() : 0);

        var builder = SceneAreaWeatherNotify.newBuilder()
                .setWeatherAreaId(effectiveWeatherId)
                .setClimateType(effectiveClimate.getValue());
        if (!foreignArea && effectiveGadget > 0) {
            builder.setWeatherGadgetId(effectiveGadget);
        }
        if (!foreignArea && weatherValues != null && !weatherValues.isEmpty()) {
            builder.putAllWeatherValueMap(weatherValues);
        }
        return builder.build();
    }

    public PacketSceneAreaWeatherNotify(Player player) {
        super(PacketOpcodes.SceneAreaWeatherNotify);
        var weatherData = GameData.getWeatherDataMap().get(player.getWeatherId());
        // The value map is scene-scoped: it was reported for that scene, and a dungeon
        // entered afterwards must not receive the overworld's rain values.
        boolean valuesInScene = player.getWeatherValuesScene() == player.getSceneId();
        this.setData(forScene(
                player.getSceneId(),
                player.getWeatherId(),
                player.getClimate(),
                weatherData,
                valuesInScene ? player.getWeatherValues() : Map.of(),
                valuesInScene ? player.getWeatherGadget() : 0));
    }
}

package emu.grasscutter.server.packet.recv;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.PlayerProperty;
import emu.grasscutter.game.world.WeatherAreaRequest;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.SetSceneWeatherAreaReqOuterClass.SetSceneWeatherAreaReq;
import emu.grasscutter.server.game.GameSession;

/**
 * The client drives overworld weather: on every weather-area transition it reports the
 * new areas and their weather values. There is no response message, so the broadcast of
 * SceneAreaWeatherNotify from Player.setWeatherArea is the client's confirmation —
 * without this handler the request died silently and the sky never changed.
 */
@Opcodes(PacketOpcodes.SetSceneWeatherAreaReq)
public final class HandlerSetSceneWeatherAreaReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = SetSceneWeatherAreaReq.parseFrom(payload);
        Player player = session.getPlayer();
        if (player == null || player.getScene() == null) return;

        var resolved = WeatherAreaRequest.resolve(
                player.getSceneId(),
                player.getProperty(PlayerProperty.PROP_IS_WEATHER_LOCKED) == 1,
                req.getWeatherValueMapMap(),
                req.getWeatherGadgetId(),
                GameData.getWeatherDataMap().values());
        if (resolved == null) return;

        player.setWeatherArea(
                resolved.values(), resolved.areaId(), resolved.climate(), resolved.gadget());
    }
}

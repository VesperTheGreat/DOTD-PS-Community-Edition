package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetScenePointReqOuterClass.GetScenePointReq;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketGetScenePointRsp;

@Opcodes(PacketOpcodes.GetScenePointReq)
public class HandlerGetScenePointReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        GetScenePointReq req = GetScenePointReq.parseFrom(payload);
        int reqSceneId = req.getSceneId();

        int sceneId = (reqSceneId > 0 && reqSceneId < 1000) ? reqSceneId : session.getPlayer().getSceneId();
        // In co-op the client asks for the HOST's points (belong_uid = host uid) and drops a reply that
        // names anyone else, so answer about the uid it asked for.
        // Only the shared co-op world is changed; everywhere else answers exactly as before.
        var player = session.getPlayer();
        if (emu.grasscutter.game.coop.CoopWorld.fullMap(player)) {
            int belongUid = req.getBelongUid() != 0 ? req.getBelongUid() : player.getUid();
            session.send(new PacketGetScenePointRsp(player, sceneId, belongUid, true));
            return;
        }
        session.send(new PacketGetScenePointRsp(player, sceneId));
    }
}

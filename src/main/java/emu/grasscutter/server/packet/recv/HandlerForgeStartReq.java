package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.ForgeStartReqOuterClass;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.ForgeStartReq)
public class HandlerForgeStartReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        ForgeStartReqOuterClass.ForgeStartReq req =
                ForgeStartReqOuterClass.ForgeStartReq.parseFrom(payload);
        if (req.getForgeCount() <= 0) {
            session.send(new emu.grasscutter.server.packet.send.PacketForgeStartRsp(
                    emu.grasscutter.net.proto.RetcodeOuterClass.Retcode.RET_FAIL));
            return;
        }
        session.getPlayer().getForgingManager().handleForgeStartReq(req);
    }
}

package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.ForgeQueueManipulateReqOuterClass.ForgeQueueManipulateReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.ForgeQueueManipulateReq)
public class HandlerForgeQueueManipulateReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        ForgeQueueManipulateReq req = ForgeQueueManipulateReq.parseFrom(payload);
        var player = session.getPlayer();
        synchronized (player.getForgingManager()) {
            if (req.getForgeQueueId() <= 0
                    || req.getForgeQueueId() > player.getActiveForges().size()
                    || req.getManipulateType()
                            == emu.grasscutter.net.proto.ForgeQueueManipulateTypeOuterClass
                                    .ForgeQueueManipulateType.UNRECOGNIZED) {
                var response = emu.grasscutter.net.proto.ForgeQueueManipulateRspOuterClass
                        .ForgeQueueManipulateRsp.newBuilder()
                        .setRetcode(emu.grasscutter.net.proto.RetcodeOuterClass.Retcode
                                .RET_FORGE_QUEUE_NOT_FOUND_VALUE)
                        .setManipulateTypeValue(req.getManipulateTypeValue());
                var packet = new BasePacket(PacketOpcodes.ForgeQueueManipulateRsp);
                packet.setData(response);
                session.send(packet);
                return;
            }
            player.getForgingManager().handleForgeQueueManipulateReq(req);
        }
    }
}

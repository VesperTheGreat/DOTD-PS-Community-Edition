package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.ReliquaryDecomposeReqOuterClass.ReliquaryDecomposeReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.ReliquaryDecomposeReq)
public class HandlerReliquaryDecomposeReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        ReliquaryDecomposeReq req = ReliquaryDecomposeReq.parseFrom(payload);
        if (!validInput(req)) {
            reject(session);
            return;
        }
        var player = session.getPlayer();
        synchronized (player.getInventory()) {
            for (long guid : req.getGuidListList()) {
                var item = player.getInventory().getItemByGuid(guid);
                if (item == null
                        || item.getItemType() != emu.grasscutter.game.inventory.ItemType.ITEM_RELIQUARY
                        || !item.isDestroyable()) {
                    reject(session);
                    return;
                }
            }
            session
                    .getServer()
                    .getCombineSystem()
                    .decomposeReliquaries(
                            player, req.getConfigId(), req.getTargetCount(), req.getGuidListList());
        }
    }

    static boolean validInput(ReliquaryDecomposeReq req) {
        return req.getTargetCount() > 0
                && req.getGuidListCount() == (long) req.getTargetCount() * 3
                && new java.util.HashSet<>(req.getGuidListList()).size() == req.getGuidListCount();
    }

    private static void reject(GameSession session) {
        session.send(new emu.grasscutter.server.packet.send.PacketReliquaryDecomposeRsp(
                emu.grasscutter.net.proto.RetcodeOuterClass.Retcode.RET_RELIQUARY_DECOMPOSE_PARAM_ERROR));
    }
}

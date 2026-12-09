package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.SetEquipLockStateReqOuterClass.SetEquipLockStateReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.SetEquipLockStateReq)
public class HandlerSetEquipLockStateReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        SetEquipLockStateReq req = SetEquipLockStateReq.parseFrom(payload);
        var equip = session.getPlayer().getInventory().getItemByGuid(req.getTargetEquipGuid());
        if (equip == null || equip.getItemData() == null || !equip.getItemData().isEquip()) {
            session.send(new emu.grasscutter.server.packet.send.PacketSetEquipLockStateRsp(
                    req.getTargetEquipGuid(), req.getIsLocked(),
                    emu.grasscutter.net.proto.RetcodeOuterClass.Retcode.RET_ITEM_NOT_EXIST_VALUE));
            return;
        }

        session
                .getServer()
                .getInventorySystem()
                .lockEquip(session.getPlayer(), req.getTargetEquipGuid(), req.getIsLocked());
    }
}

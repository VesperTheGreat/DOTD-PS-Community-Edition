package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.inventory.GameItem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.SetEquipLockStateRspOuterClass.SetEquipLockStateRsp;

public class PacketSetEquipLockStateRsp extends BasePacket {

    public PacketSetEquipLockStateRsp(GameItem equip) {
        this(equip.getGuid(), equip.isLocked(), 0);
    }

    public PacketSetEquipLockStateRsp(long guid, boolean locked, int retcode) {
        super(PacketOpcodes.SetEquipLockStateRsp);

        this.buildHeader(0);

        SetEquipLockStateRsp proto =
                SetEquipLockStateRsp.newBuilder()
                        .setTargetEquipGuid(guid)
                        .setIsLocked(locked)
                        .setRetcode(retcode)
                        .build();

        this.setData(proto);
    }
}

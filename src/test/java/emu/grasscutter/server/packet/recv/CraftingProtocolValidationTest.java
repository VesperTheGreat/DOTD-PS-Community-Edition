package emu.grasscutter.server.packet.recv;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.CombineReqOuterClass.CombineReq;
import emu.grasscutter.net.proto.CombineRspOuterClass.CombineRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.SetEquipLockStateRspOuterClass.SetEquipLockStateRsp;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketSetEquipLockStateRsp;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

final class CraftingProtocolValidationTest {
    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void invalidCraftCountIsRejectedBeforeAccessingInventory(int count) throws Exception {
        var session = new RecordingSession();
        var req = CombineReq.newBuilder().setCombineId(1).setCombineCount(count).build();
        new HandlerCombineReq().handle(session, new byte[0], req.toByteArray());
        assertNotNull(session.packet);
        assertEquals(PacketOpcodes.CombineRsp, session.packet.getOpcode());
        assertEquals(Retcode.RET_COMBINE_COUNT_TOO_LARGE_VALUE,
                CombineRsp.parseFrom(session.packet.getData()).getRetcode());
    }

    @Test
    void missingEquipmentLockReplyPreservesGuidAndFailure() throws Exception {
        long guid = 0x100000001L;
        var packet = new PacketSetEquipLockStateRsp(guid, true, Retcode.RET_ITEM_NOT_EXIST_VALUE);
        assertEquals(PacketOpcodes.SetEquipLockStateRsp, packet.getOpcode());
        var rsp = SetEquipLockStateRsp.parseFrom(packet.getData());
        assertEquals(guid, rsp.getTargetEquipGuid());
        assertTrue(rsp.getIsLocked());
        assertEquals(Retcode.RET_ITEM_NOT_EXIST_VALUE, rsp.getRetcode());
    }

    private static final class RecordingSession extends GameSession {
        BasePacket packet;

        RecordingSession() {
            super(null);
        }

        @Override
        public void send(BasePacket packet) {
            assertNull(this.packet);
            this.packet = packet;
        }
    }
}

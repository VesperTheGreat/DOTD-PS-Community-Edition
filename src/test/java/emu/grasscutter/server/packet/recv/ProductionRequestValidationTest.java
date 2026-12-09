package emu.grasscutter.server.packet.recv;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.ForgeStartReqOuterClass.ForgeStartReq;
import emu.grasscutter.net.proto.ForgeStartRspOuterClass.ForgeStartRsp;
import emu.grasscutter.net.proto.PlayerCompoundMaterialReqOuterClass.PlayerCompoundMaterialReq;
import emu.grasscutter.net.proto.PlayerCompoundMaterialRspOuterClass.PlayerCompoundMaterialRsp;
import emu.grasscutter.net.proto.ReliquaryDecomposeReqOuterClass.ReliquaryDecomposeReq;
import emu.grasscutter.net.proto.ReliquaryDecomposeRspOuterClass.ReliquaryDecomposeRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(ServerResourceFixture.class)
final class ProductionRequestValidationTest {
    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectInvalidForgeCountWithoutTouchingInventory(int count) throws Exception {
        var session = new RecordingSession();
        var request = ForgeStartReq.newBuilder().setForgeId(1).setForgeCount(count).build();
        new HandlerForgeStartReq().handle(session, new byte[0], request.toByteArray());
        assertEquals(PacketOpcodes.ForgeStartRsp, session.packet.getOpcode());
        assertEquals(Retcode.RET_FAIL_VALUE, ForgeStartRsp.parseFrom(session.packet.getData()).getRetcode());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectInvalidCompoundCountWithoutTouchingInventory(int count) throws Exception {
        var session = new RecordingSession();
        var request = PlayerCompoundMaterialReq.newBuilder().setCompoundId(1).setCount(count).build();
        new HandlerPlayerCompoundMaterialReq().handle(session, new byte[0], request.toByteArray());
        assertEquals(PacketOpcodes.PlayerCompoundMaterialRsp, session.packet.getOpcode());
        assertEquals(Retcode.RET_FAIL_VALUE,
                PlayerCompoundMaterialRsp.parseFrom(session.packet.getData()).getRetcode());
    }

    @Test
    void strongboxRejectsDuplicateGuidsBeforeInventoryAccess() throws Exception {
        var session = new RecordingSession();
        var request = ReliquaryDecomposeReq.newBuilder().setConfigId(1).setTargetCount(1)
                .addAllGuidList(List.of(1L, 1L, 1L)).build();
        new HandlerReliquaryDecomposeReq().handle(session, new byte[0], request.toByteArray());
        assertEquals(PacketOpcodes.ReliquaryDecomposeRsp, session.packet.getOpcode());
        assertEquals(Retcode.RET_RELIQUARY_DECOMPOSE_PARAM_ERROR_VALUE,
                ReliquaryDecomposeRsp.parseFrom(session.packet.getData()).getRetcode());
        assertTrue(HandlerReliquaryDecomposeReq.validInput(request.toBuilder().clearGuidList()
                .addAllGuidList(List.of(1L, 2L, 3L)).build()));
        assertFalse(HandlerReliquaryDecomposeReq.validInput(request.toBuilder()
                .setTargetCount(Integer.MAX_VALUE).build()));
    }

    private static final class RecordingSession extends GameSession {
        BasePacket packet;

        RecordingSession() {
            super(null);
        }

        @Override
        public void send(BasePacket value) {
            assertNull(packet);
            packet = value;
        }
    }
}

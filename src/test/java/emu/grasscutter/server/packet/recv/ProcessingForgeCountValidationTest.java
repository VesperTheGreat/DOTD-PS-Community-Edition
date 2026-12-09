package emu.grasscutter.server.packet.recv;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.ForgeStartReqOuterClass.ForgeStartReq;
import emu.grasscutter.net.proto.ForgeStartRspOuterClass.ForgeStartRsp;
import emu.grasscutter.net.proto.PlayerCompoundMaterialReqOuterClass.PlayerCompoundMaterialReq;
import emu.grasscutter.net.proto.PlayerCompoundMaterialRspOuterClass.PlayerCompoundMaterialRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

final class ProcessingForgeCountValidationTest {
    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void processingRejectsInvalidCountBeforeAccessingPlayer(int count) throws Exception {
        var session = new RecordingSession();
        var req = PlayerCompoundMaterialReq.newBuilder().setCompoundId(1).setCount(count).build();
        new HandlerPlayerCompoundMaterialReq().handle(session, new byte[0], req.toByteArray());
        assertNotNull(session.packet);
        assertEquals(PacketOpcodes.PlayerCompoundMaterialRsp, session.packet.getOpcode());
        assertEquals(Retcode.RET_FAIL_VALUE,
                PlayerCompoundMaterialRsp.parseFrom(session.packet.getData()).getRetcode());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void forgingRejectsInvalidCountBeforeAccessingPlayer(int count) throws Exception {
        var session = new RecordingSession();
        var req = ForgeStartReq.newBuilder().setForgeId(1).setForgeCount(count).build();
        new HandlerForgeStartReq().handle(session, new byte[0], req.toByteArray());
        assertNotNull(session.packet);
        assertEquals(PacketOpcodes.ForgeStartRsp, session.packet.getOpcode());
        assertEquals(Retcode.RET_FAIL_VALUE,
                ForgeStartRsp.parseFrom(session.packet.getData()).getRetcode());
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

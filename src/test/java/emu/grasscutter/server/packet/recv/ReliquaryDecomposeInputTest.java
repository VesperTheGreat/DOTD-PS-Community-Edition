package emu.grasscutter.server.packet.recv;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.net.proto.ReliquaryDecomposeReqOuterClass.ReliquaryDecomposeReq;
import org.junit.jupiter.api.Test;
import java.util.List;

final class ReliquaryDecomposeInputTest {
    @Test
    void acceptsThreeDistinctArtifactsPerOutput() {
        assertTrue(HandlerReliquaryDecomposeReq.validInput(request(1, List.of(1L, 2L, 3L))));
        assertTrue(HandlerReliquaryDecomposeReq.validInput(
                request(2, List.of(1L, 2L, 3L, 4L, 5L, 6L))));
    }

    @Test
    void rejectsDuplicateGuidsBeforeRemovingAnyArtifact() {
        assertFalse(HandlerReliquaryDecomposeReq.validInput(request(1, List.of(1L, 1L, 1L))));
    }

    @Test
    void rejectsEmptyNegativeMismatchedAndOverflowingCounts() {
        assertFalse(HandlerReliquaryDecomposeReq.validInput(request(0, List.of())));
        assertFalse(HandlerReliquaryDecomposeReq.validInput(request(-1, List.of())));
        assertFalse(HandlerReliquaryDecomposeReq.validInput(request(1, List.of(1L, 2L))));
        assertFalse(HandlerReliquaryDecomposeReq.validInput(request(1431655766, List.of(1L, 2L))));
    }

    private static ReliquaryDecomposeReq request(int count, List<Long> guids) {
        return ReliquaryDecomposeReq.newBuilder()
                .setConfigId(1).setTargetCount(count).addAllGuidList(guids).build();
    }
}

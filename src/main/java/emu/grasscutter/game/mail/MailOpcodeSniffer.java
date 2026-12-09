package emu.grasscutter.game.mail;

import com.google.protobuf.CodedInputStream;
import com.google.protobuf.WireFormat;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.recv.HandlerGetMailItemReq;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 7.2 has no known CmdId for GetMailItemReq, ReadMailNotify or DelMailReq, so claiming, reading and
 * deleting mail never reach a handler. Each of them is a lone packed {@code repeated uint32
 * mail_id_list}; their field numbers are kept from 7.1 (claim 12, read 14, delete 15). An unknown
 * opcode is taken for one of them only when, within two minutes of the mailbox opening, its whole
 * payload is that one packed field and every id in it is one of the player's own client mail ids.
 * The opcode learnt is logged once so the real CmdId can be pinned in PacketOpcodes.
 *
 * Every match is handled as a claim, never a delete: 7.2 renumbered the fields, and the claim
 * button arrived as opcode 29775 on field 15 (7.1's delete), which wiped the mail unpaid. A
 * claim is idempotent (isAttachmentGot) and also marks the mail read; a delete cannot be undone.
 */
public final class MailOpcodeSniffer {
    private static final long WINDOW_MS = 120_000;
    private static final Map<Integer, Long> mailboxOpenedAt = new ConcurrentHashMap<>();
    private static final Map<Integer, String> learnt = new ConcurrentHashMap<>();

    private MailOpcodeSniffer() {}

    public static void mailboxOpened(int uid) {
        mailboxOpenedAt.put(uid, System.currentTimeMillis());
    }

    public static boolean tryHandle(GameSession session, int opcode, byte[] header, byte[] payload) {
        var player = session.getPlayer();
        if (player == null || payload == null || payload.length < 2) return false;
        Long opened = mailboxOpenedAt.get(player.getUid());
        if (opened == null || System.currentTimeMillis() - opened > WINDOW_MS) return false;

        int field;
        List<Integer> ids = new ArrayList<>();
        try {
            var in = CodedInputStream.newInstance(payload);
            int tag = in.readTag();
            if (WireFormat.getTagWireType(tag) != WireFormat.WIRETYPE_LENGTH_DELIMITED) return false;
            field = WireFormat.getTagFieldNumber(tag);
            int limit = in.pushLimit(in.readRawVarint32());
            while (in.getBytesUntilLimit() > 0) ids.add(in.readUInt32());
            in.popLimit(limit);
            if (!in.isAtEnd()) return false;
        } catch (Exception e) {
            return false;
        }
        if (ids.isEmpty()) return false;
        int count = player.getAllMail().size();
        for (int id : ids) if (id < 1 || id > count) return false;

        String kind = "GetMailItemReq (field " + field + ")";
        try {
            var claim = emu.grasscutter.net.proto.GetMailItemReqOuterClass.GetMailItemReq.newBuilder()
                    .addAllMailIdList(ids).build().toByteArray();
            new HandlerGetMailItemReq().handle(session, header, claim);
        } catch (Exception e) {
            Grasscutter.getLogger().warn("[mail] fallback for opcode {} failed", opcode, e);
            return true;
        }
        learnt.putIfAbsent(opcode, kind);
        Grasscutter.getLogger().info("[mail] uid={} opcode {} handled as {} (ids {})", player.getUid(), opcode, kind, ids);
        return true;
    }
}

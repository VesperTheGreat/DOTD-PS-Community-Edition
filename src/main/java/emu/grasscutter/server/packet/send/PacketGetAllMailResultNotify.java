package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetAllMailResultNotifyOuterClass.GetAllMailResultNotify;
import emu.grasscutter.utils.Utils;
import java.time.Instant;
import java.util.List;

public final class PacketGetAllMailResultNotify extends BasePacket {
    /**
     * @param player The player to fetch the mail for.
     * @param gifts Is the mail for gifts?
     */
    public PacketGetAllMailResultNotify(Player player, boolean gifts) {
        super(PacketOpcodes.GetAllMailResultNotify);

        var packet =
                GetAllMailResultNotify.newBuilder()
                        .setTransaction(player.getUid() + "-" + Utils.getCurrentSeconds() + "-" + 0)
                        .setIsCollected(gifts)
                        .setPageIndex(1)
                        .setTotalPageCount(1);

        synchronized (player) {
            var inbox = player.getAllMail();
            if (!gifts && !inbox.isEmpty()) {
                packet.addAllMailList(
                        inbox.stream()
                                .filter(mail -> mail.stateValue == 1)
                                .filter(mail -> mail.expireTime > Instant.now().getEpochSecond())
                                .map(mail -> mail.toProto(player))
                                .toList());
            } else {
                // TODO: Implement the gift mailbox.
                packet.addAllMailList(List.of());
            }
        }

        // 7.2 moved page_index and total_page_count to numbers no dump has recovered (they are
        // parked at 20000+ in the proto). Both must read 1 or the mailbox never finishes loading,
        // so 1 is written at every number this message does not otherwise use; the client skips
        // the ones that are not its fields.
        var out = new java.io.ByteArrayOutputStream();
        try {
            packet.build().writeTo(out);
            var cos = com.google.protobuf.CodedOutputStream.newInstance(out);
            for (int f : PAGE_FIELD_CANDIDATES) cos.writeUInt32(f, 1);
            cos.flush();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        this.setData(out.toByteArray());
    }

    /** Field numbers 1..15 other than transaction 2, retcode 5, mail_list 6 and is_collected 12. */
    private static final int[] PAGE_FIELD_CANDIDATES = {1, 3, 4, 7, 8, 9, 10, 11, 13, 14, 15};
}

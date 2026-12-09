package emu.grasscutter.server.packet.recv;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.entity.EntityAvatar;
import emu.grasscutter.game.quest.enums.QuestContent;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.EvtDoSkillSuccNotifyOuterClass.EvtDoSkillSuccNotify;
import emu.grasscutter.server.game.GameSession;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

@Opcodes(PacketOpcodes.EvtDoSkillSuccNotify)
public class HandlerEvtDoSkillSuccNotify extends PacketHandler {
    private static final AtomicInteger LOGGED = new AtomicInteger();

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        EvtDoSkillSuccNotify notify = EvtDoSkillSuccNotify.parseFrom(payload);

        var player = session.getPlayer();
        int skillId = notify.getSkillId();
        int casterId = notify.getCasterId();

        // 7.2 field numbers are unverified: if the parsed skill id is not one of the caster's skills,
        // recover it (and the caster) from the raw varints of the payload.
        EntityAvatar caster =
                player.getScene() != null && player.getScene().getEntityById(casterId) instanceof EntityAvatar ea
                        ? ea
                        : player.getTeamManager().getCurrentAvatarEntity();
        Set<Integer> skills = new HashSet<>();
        if (caster != null && caster.getAvatar().getSkillDepot() != null) {
            caster.getAvatar().getSkillDepot().getSkillsAndEnergySkill().forEach(skills::add);
        }
        int parsed = skillId;
        if (!skills.isEmpty() && !skills.contains(skillId)) {
            for (long v : varints(payload)) {
                if (v > 0 && v < Integer.MAX_VALUE && skills.contains((int) v)) {
                    skillId = (int) v;
                    break;
                }
            }
            if (caster != null && player.getScene().getEntityById(casterId) == null) casterId = caster.getId();
        }
        if (LOGGED.getAndIncrement() < 200) {
            Grasscutter.getLogger()
                    .info(
                            "[skill] uid={} parsed skill={} caster={} -> using skill={} caster={} depot={}",
                            player.getUid(), parsed, notify.getCasterId(), skillId, casterId, skills);
        }

        player.getAbilityManager().onSkillStart(session.getPlayer(), skillId, casterId);

        player.getStaminaManager().handleEvtDoSkillSuccNotify(session, skillId, casterId);
        player.getEnergyManager().handleEvtDoSkillSuccNotify(session, skillId, casterId);
        player.getQuestManager().queueEvent(QuestContent.QUEST_CONTENT_SKILL, skillId);
    }

    private static final java.util.Set<Integer> SNIFFED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Unregistered packets that carry one of the active avatar's skill ids count as a cast for quests. */
    public static boolean trySniff(GameSession session, int opcode, byte[] payload) {
        if (payload == null || payload.length == 0 || payload.length > 96
                || session.getState() != GameSession.SessionState.ACTIVE) return false;
        var player = session.getPlayer();
        if (player == null || player.getTeamManager() == null) return false;
        var caster = player.getTeamManager().getCurrentAvatarEntity();
        if (caster == null || caster.getAvatar().getSkillDepot() == null) return false;
        Set<Integer> skills = new HashSet<>();
        caster.getAvatar().getSkillDepot().getSkillsAndEnergySkill().forEach(skills::add);
        long[] vs;
        try { vs = varints(payload); } catch (Exception e) { return false; }
        for (long v : vs) {
            if (v > 0 && v < Integer.MAX_VALUE && skills.contains((int) v)) {
                if (SNIFFED.add(opcode)) {
                    Grasscutter.getLogger().info("[skill] unregistered opcode {} carries skill {} (uid={}); fed to quests",
                            opcode, v, player.getUid());
                }
                player.getQuestManager().queueEvent(QuestContent.QUEST_CONTENT_SKILL, (int) v);
                return true;
            }
        }
        return false;
    }

    private static long[] varints(byte[] b) {
        var out = new java.util.ArrayList<Long>();
        int i = 0;
        while (i < b.length) {
            long key = 0;
            int shift = 0;
            while (i < b.length) {
                int x = b[i++] & 0xff;
                key |= (long) (x & 0x7f) << shift;
                shift += 7;
                if ((x & 0x80) == 0 || shift > 63) break;
            }
            int wt = (int) (key & 7);
            if (wt == 0) {
                long v = 0;
                shift = 0;
                while (i < b.length) {
                    int x = b[i++] & 0xff;
                    v |= (long) (x & 0x7f) << shift;
                    shift += 7;
                    if ((x & 0x80) == 0 || shift > 63) break;
                }
                out.add(v);
            } else if (wt == 2) {
                long len = 0;
                shift = 0;
                while (i < b.length) {
                    int x = b[i++] & 0xff;
                    len |= (long) (x & 0x7f) << shift;
                    shift += 7;
                    if ((x & 0x80) == 0 || shift > 63) break;
                }
                i += (int) Math.min(len, b.length - i);
            } else if (wt == 5) {
                i += 4;
            } else if (wt == 1) {
                i += 8;
            } else {
                break;
            }
        }
        return out.stream().mapToLong(Long::longValue).toArray();
    }
}

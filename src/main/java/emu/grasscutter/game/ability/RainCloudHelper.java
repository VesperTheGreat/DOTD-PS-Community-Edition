package emu.grasscutter.game.ability;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.config.Configuration;
import emu.grasscutter.game.entity.EntityAvatar;
import emu.grasscutter.game.entity.EntityClientGadget;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.world.Scene;
import java.util.ArrayList;

/**
 * The rain shaman's rain cloud ({@code Shaman_HealRain_Field}, gadget 42103002).
 *
 * <p>Officially the cloud retires itself: its ability {@code Shaman_HealRain} attaches
 * {@code HealRain_Feild_LifeTime}, whose {@code onThinkInterval} removes it (guarded by the
 * caster's {@code _LIFETAG} global value), whose {@code onRemoved} applies
 * {@code HealRain_Feild_Kill}, whose {@code onRemoved} is {@code KillSelf}. Nothing here ticks
 * modifier think intervals (the same gap {@code HutaoC6Helper} and {@code QiqiEHealHelper} work
 * around), so that chain never runs: every rain dance leaves its cloud standing, and each carries
 * the full {@code Eff_Monster_Shaman_Water_SupportAttack_HealRain} effect. Stacked clouds are the
 * "pillar of light" that crashed a player's client (about twenty in one spot).
 */
public final class RainCloudHelper {
    /** The rain cloud the rain dance spawns (both plain and TowerDefenceV4 variants use it). */
    public static final int RAIN_CLOUD = 42103002;

    /** The official life is the dance plus a short linger; nothing ticks, so hold the deadline here. */
    private static final double LIFETIME_SECONDS = 25d;

    private RainCloudHelper() {}

    public static boolean isRainCloud(int gadgetId) {
        return gadgetId == RAIN_CLOUD;
    }

    /**
     * Server copy: the per-owner stale cleanup in {@code ActionCreateGadget} already keeps one per
     * caster, but without a lifetime it outlives the caster entirely.
     */
    public static void onServerCloudCreated(Scene scene, EntityGadget gadget) {
        if (scene == null || gadget == null || !isRainCloud(gadget.getGadgetId())) {
            return;
        }
        scheduleRetire(scene, gadget.getId(), gadget.getOwner(), "server");
    }

    /**
     * Client copy: arrives via {@code EvtCreateGadgetNotify} for a gadget the client simulated and
     * will never retire on its own. Retire the caster's older clouds first so repeated dances
     * replace rather than pile up, then schedule this one's removal.
     */
    public static void onClientCloudCreated(Scene scene, EntityClientGadget gadget) {
        if (scene == null || gadget == null || !isRainCloud(gadget.getGadgetId())) {
            return;
        }

        int casterId = gadget.getOriginalOwnerEntityId();
        for (GameEntity entity : new ArrayList<>(scene.getEntities().values())) {
            if (!(entity instanceof EntityClientGadget other) || other == gadget) {
                continue;
            }
            if (!isRainCloud(other.getGadgetId())
                    || other.getOriginalOwnerEntityId() != casterId) {
                continue;
            }
            scene.onPlayerDestroyGadget(other.getId());
            Grasscutter.getLogger()
                    .debug(
                            "[RainCloud] retired stale client cloud entity={} caster={}",
                            other.getId(),
                            casterId);
        }

        scheduleRetire(scene, gadget.getId(), scene.getEntityById(casterId), "client");
    }

    private static void scheduleRetire(Scene scene, int entityId, GameEntity caster, String side) {
        // Never touch an avatar-owned chain - those belong to the client's own skill objects.
        if (caster instanceof EntityAvatar) {
            return;
        }

        int tickRateMs = Math.max(1, Configuration.GAME_INFO.tickRateMs);
        int ticks = (int) Math.ceil(LIFETIME_SECONDS * 1000d / tickRateMs);
        scene.getScheduler()
                .scheduleDelayedTask(
                        () -> {
                            GameEntity entity = scene.getEntityById(entityId);
                            if (entity == null || !entity.isAlive()) {
                                return;
                            }
                            if (entity instanceof EntityClientGadget clientGadget) {
                                scene.onPlayerDestroyGadget(clientGadget.getId());
                            } else if (entity instanceof EntityGadget serverGadget) {
                                scene.killEntity(serverGadget);
                            }
                            Grasscutter.getLogger()
                                    .debug("[RainCloud] retired {} cloud entity={}", side, entityId);
                        },
                        ticks);
    }
}

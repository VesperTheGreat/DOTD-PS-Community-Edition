package emu.grasscutter.game.lab;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ClimateType;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Chaos weather: another nation's sky over yours. Climate is display state on the player (never saved),
 * so this cannot damage a save. Rolls for everyone every 30 minutes, or for one player with /chaos.
 */
public final class LabChaos {
    private LabChaos() {}

    private static final Object[][] SKIES = {
        {ClimateType.CLIMATE_THUNDERSTORM, "an Inazuma thunderstorm"},
        {ClimateType.CLIMATE_SNOW, "a Dragonspine blizzard"},
        {ClimateType.CLIMATE_RAIN, "a Sumeru monsoon"},
        {ClimateType.CLIMATE_DESERT, "a Sumeru sandstorm"},
        {ClimateType.CLIMATE_MIST, "Fontaine fog"},
        {ClimateType.CLIMATE_SUNNY, "a blazing Natlan sun"},
    };
    private static final long PERIOD_MS = 30 * 60_000L;
    private static final AtomicBoolean started = new AtomicBoolean();

    private static Object[] pick() {
        return SKIES[ThreadLocalRandom.current().nextInt(SKIES.length)];
    }

    public static void apply(Player p, Object[] sky) {
        try {
            p.setClimate((ClimateType) sky[0]);
        } catch (Throwable ignored) {
        }
    }

    /** /chaos for one player. */
    private static final java.util.Map<Integer, Long> cooldown = new java.util.concurrent.ConcurrentHashMap<>();

    public static void roll(Player p) {
        long now = System.currentTimeMillis();
        Long last = cooldown.get(p.getUid());
        if (last != null && now - last < 120_000) {
            p.dropMessage("The sky is still settling — try /chaos again in a minute or two.");
            return;
        }
        cooldown.put(p.getUid(), now);
        Object[] sky = pick();
        apply(p, sky);
        p.dropMessage("🌪 Chaos weather: " + sky[1] + " rolls in over you!");
        LabFeedback.used(p, "chaos");
    }

    /** Starts the server-wide rotation once. */
    public static void ensureStarted() {
        if (!Lab.enabled() || !started.compareAndSet(false, true)) return;
        Grasscutter.getGameServer().getScheduler().scheduleAsyncTask(() -> {
            while (true) {
                try {
                    Thread.sleep(PERIOD_MS);
                    Object[] sky = pick();
                    for (Player p : Grasscutter.getGameServer().getPlayers().values()) {
                        apply(p, sky);
                        p.dropMessage("🌪 Chaos weather: " + sky[1] + " rolls over Teyvat!");
                    }
                    Grasscutter.getLogger().info("[lab] chaos weather {}", sky[1]);
                } catch (InterruptedException stop) {
                    return;
                } catch (Throwable error) {
                    Grasscutter.getLogger().warn("[lab] chaos weather tick failed", error);
                }
            }
        });
    }
}

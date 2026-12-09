package emu.grasscutter.game.lab;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.game.entity.EntityMonster;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.props.FightProperty;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.game.world.Scene;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Diamonds Lab spawns: the Boss Rift (a random open-world boss next to you, five minutes to kill it, and
 * everyone near it paid) and elite packs (ordinary monsters with five times the HP and bonus loot).
 * Kills are detected by polling for the entity, so no combat code is touched.
 */
public final class LabSpawns {
    private LabSpawns() {}

    /** Bosses that stand on their own outside an arena or domain. */
    private static final Object[][] BOSSES = {
        {20040101, "Electro Hypostasis"}, {20040201, "Anemo Hypostasis"}, {20040301, "Geo Hypostasis"},
        {20040401, "Hydro Hypostasis"}, {20040501, "Cryo Hypostasis"}, {20040601, "Pyro Hypostasis"},
        {20040701, "Dendro Hypostasis"}, {22060101, "Golden Wolflord"}, {22100101, "Iniquitous Baptist"},
        {24010401, "Ruin Serpent"}, {24021101, "Perpetual Mechanical Array"}, {24030301, "Aeonblight Drake"},
        {24070101, "Icewind Suite"}, {23090101, "Super-Heavy Landrover"},
    };

    private static final Object[][] ELITES = {
        {21020101, "Mitachurl"}, {21020401, "Frostarm Lawachurl"}, {22010101, "Pyro Abyss Mage"},
        {23010101, "Fatui Cryogunner"}, {24010201, "Ruin Hunter"}, {25210101, "Eremite Axe Vanguard"},
        {26300401, "Radiant Glacial Wolf"},
    };

    private static final int RIFT_SECONDS = 300;
    private static final long RIFT_COOLDOWN_MS = 10 * 60_000L;
    private static final long ELITE_COOLDOWN_MS = 3 * 60_000L;
    private static final double REWARD_RANGE = 80;

    private static final Map<Integer, Long> riftCooldown = new ConcurrentHashMap<>();
    private static final Map<Integer, Long> eliteCooldown = new ConcurrentHashMap<>();

    private static int level(Player p) {
        return Math.min(100, 30 + p.getWorldLevel() * 8);
    }

    private static Position near(Player p, double distance) {
        Position pos = p.getPosition().clone();
        double angle = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        pos.addX((float) (Math.cos(angle) * distance));
        pos.addZ((float) (Math.sin(angle) * distance));
        return pos;
    }

    private static void tick(Runnable work) {
        Grasscutter.getGameServer().getScheduler().scheduleDelayedTask(() -> {
            try {
                work.run();
            } catch (Throwable error) {
                Grasscutter.getLogger().warn("[lab] spawn task failed", error);
            }
        }, 1);
    }

    private static List<Player> around(Scene scene, GameEntity origin) {
        List<Player> out = new ArrayList<>();
        for (Player p : scene.getPlayers()) {
            if (p.getPosition().computeDistance(origin.getPosition()) <= REWARD_RANGE) out.add(p);
        }
        return out;
    }

    private static void broadcast(String text) {
        for (Player p : Grasscutter.getGameServer().getPlayers().values()) p.dropMessage(text);
    }

    // ---------------------------------------------------------------- Boss Rift

    public static String rift(Player p) {
        long now = System.currentTimeMillis();
        Long last = riftCooldown.get(p.getUid());
        if (last != null && now - last < RIFT_COOLDOWN_MS)
            return "The rift is still closing — try again in " + ((RIFT_COOLDOWN_MS - (now - last)) / 60_000 + 1) + " min.";
        riftCooldown.put(p.getUid(), now);
        tick(() -> openRift(p));
        return null;
    }

    private static void openRift(Player p) {
        Scene scene = p.getScene();
        if (scene == null) return;
        List<Object[]> pool = new ArrayList<>(List.of(BOSSES));
        java.util.Collections.shuffle(pool);
        for (Object[] pick : pool) {
            var data = GameData.getMonsterDataMap().get((int) pick[0]);
            if (data == null) continue;
            var boss = new EntityMonster(scene, data, near(p, 8), p.getRotation().clone(), level(p));
            scene.addEntity(boss);
            String name = (String) pick[1];
            broadcast("⚡ A Boss Rift opened near " + p.getNickname() + ": " + name + " (Lv." + level(p) + ")! "
                    + RIFT_SECONDS / 60 + " minutes to bring it down — everyone nearby gets paid.");
            Grasscutter.getLogger().info("[lab] rift {} ({}) for uid {}", name, pick[0], p.getUid());
            watch(scene, boss.getId(), System.currentTimeMillis() + RIFT_SECONDS * 1000L, name, true);
            LabFeedback.used(p, "rift");
            return;
        }
        p.dropMessage("No rift boss could be summoned here.");
    }

    // ---------------------------------------------------------------- Elite packs

    public static String elite(Player p) {
        long now = System.currentTimeMillis();
        Long last = eliteCooldown.get(p.getUid());
        if (last != null && now - last < ELITE_COOLDOWN_MS)
            return "The next elite pack is still gathering — try again in " + ((ELITE_COOLDOWN_MS - (now - last)) / 60_000 + 1) + " min.";
        eliteCooldown.put(p.getUid(), now);
        tick(() -> spawnElites(p));
        return null;
    }

    private static void spawnElites(Player p) {
        Scene scene = p.getScene();
        if (scene == null) return;
        Object[] pick = ELITES[ThreadLocalRandom.current().nextInt(ELITES.length)];
        var data = GameData.getMonsterDataMap().get((int) pick[0]);
        if (data == null) {
            p.dropMessage("The elite pack failed to gather.");
            return;
        }
        int count = 3 + ThreadLocalRandom.current().nextInt(3);
        int level = Math.min(100, level(p) + 10);
        for (int i = 0; i < count; i++) {
            var elite = new EntityMonster(scene, data, near(p, 6 + i), p.getRotation().clone(), level);
            float hp = elite.getFightProperty(FightProperty.FIGHT_PROP_MAX_HP) * 5f;
            elite.setFightProperty(FightProperty.FIGHT_PROP_MAX_HP, hp);
            elite.setFightProperty(FightProperty.FIGHT_PROP_CUR_HP, hp);
            scene.addEntity(elite);
            watch(scene, elite.getId(), System.currentTimeMillis() + 15 * 60_000L, "Elite " + pick[1], false);
        }
        p.dropMessage("💀 An elite pack of " + count + " " + pick[1] + "s (Lv." + level + ", 5x HP) surrounds you!");
        LabFeedback.used(p, "elite");
    }

    // ---------------------------------------------------------------- shared

    /** Polls every 2 s: gone and dead = killed (pay out), deadline passed = despawn. */
    private static void watch(Scene scene, int entityId, long deadline, String name, boolean rift) {
        var scheduler = Grasscutter.getGameServer().getScheduler();
        final int[] task = new int[1];
        final GameEntity[] last = new GameEntity[1];
        task[0] = scheduler.scheduleDelayedRepeatingTask(() -> {
            try {
                GameEntity e = scene.getEntityById(entityId);
                if (e != null) last[0] = e;
                if (e == null || !e.isAlive()) {
                    scheduler.cancelTask(task[0]);
                    if (last[0] != null && !last[0].isAlive()) pay(scene, last[0], name, rift);
                    return;
                }
                if (System.currentTimeMillis() > deadline) {
                    scheduler.cancelTask(task[0]);
                    scene.removeEntity(e);
                    if (rift) broadcast("The Boss Rift closed — " + name + " got away.");
                }
            } catch (Throwable error) {
                scheduler.cancelTask(task[0]);
                Grasscutter.getLogger().warn("[lab] watch {} failed", name, error);
            }
        }, 10, 10);
    }

    private static void pay(Scene scene, GameEntity dead, String name, boolean rift) {
        var winners = around(scene, dead);
        for (Player p : winners) {
            var inv = p.getInventory();
            if (rift) {
                inv.addItem(201, 160, ActionReason.Gm);
                inv.addItem(202, 100_000, ActionReason.Gm);
                inv.addItem(104003, 5, ActionReason.Gm);
                p.dropMessage("Boss Rift cleared! +160 Primogems, +100,000 Mora, +5 Hero's Wit.");
            } else {
                inv.addItem(201, 40, ActionReason.Gm);
                inv.addItem(202, 20_000, ActionReason.Gm);
                p.dropMessage(name + " down! +40 Primogems, +20,000 Mora.");
            }
        }
        if (rift && !winners.isEmpty())
            broadcast("🏆 " + name + " fell! " + winners.size() + " player" + (winners.size() == 1 ? "" : "s") + " got paid.");
    }
}

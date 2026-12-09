package emu.grasscutter.game.sandbox;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.command.CommandMap;
import emu.grasscutter.game.player.Player;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * The Singapore (Sandbox) region: a separate game server over the shared accounts, with its own
 * player database. Switched on by the DOTD_SANDBOX environment variable. The first time a player
 * enters the sandbox world they are maxed out once — AR 60, world level 8, `give all` (every
 * character, weapon and material) and the whole map unlocked — and the uid is
 * recorded so a later login never hands out duplicates.
 */
public final class SandboxKit {
    private static final boolean ON = System.getenv("DOTD_SANDBOX") != null;
    private static final Path DONE = Paths.get("sandbox_maxed.txt");
    private static final Set<Integer> done = ConcurrentHashMap.newKeySet();
    private static final ScheduledExecutorService timer =
            Executors.newSingleThreadScheduledExecutor(r -> {
                var t = new Thread(r, "sandbox-kit");
                t.setDaemon(true);
                return t;
            });

    static {
        if (ON) {
            try {
                if (Files.exists(DONE))
                    for (var line : Files.readAllLines(DONE, StandardCharsets.UTF_8))
                        if (!line.isBlank()) done.add(Integer.parseInt(line.trim()));
            } catch (Exception e) {
                Grasscutter.getLogger().warn("[sandbox] cannot read {}: {}", DONE, e.toString());
            }
        }
    }

    public static boolean enabled() {
        return ON;
    }

    /** Called at the end of Player.onLogin. Waits for the world to finish loading first. */
    public static void onLogin(Player player) {
        if (!ON || done.contains(player.getUid())) return;
        timer.schedule(() -> apply(player, 0), 20, TimeUnit.SECONDS);
    }

    private static void apply(Player player, int attempt) {
        if (!player.isOnline()) return;
        if (player.getScene() == null) {
            if (attempt < 12) timer.schedule(() -> apply(player, attempt + 1), 10, TimeUnit.SECONDS);
            return;
        }
        if (!done.add(player.getUid())) return;
        try {
            Files.writeString(DONE, player.getUid() + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception e) {
            Grasscutter.getLogger().warn("[sandbox] cannot record uid {}: {}", player.getUid(), e.toString());
        }
        Grasscutter.getLogger().info("[sandbox] maxing uid {}", player.getUid());
        player.setLevel(60);
        // Run as the player, exactly as if they had typed it: the console path parses these
        // differently and every one of them came back as a usage error.
        var map = CommandMap.getInstance();
        for (var cmd : List.of("give all", "prop wl 8", "unlock all")) {
            try {
                map.invoke(player, player, cmd);
            } catch (Throwable t) {
                Grasscutter.getLogger().warn("[sandbox] '{}' failed for uid {}: {}", cmd, player.getUid(), t.toString());
            }
        }
        player.dropMessage("Welcome to the Diamonds sandbox: everything is unlocked and maxed. "
                + "Use /give, /tp, /prop god on and the rest; commands only ever affect you.");
    }

    private SandboxKit() {}
}

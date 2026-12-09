package emu.grasscutter.game.lab;

import emu.grasscutter.GameConstants;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.player.Player;
import java.io.FileWriter;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * "Lab Feedback", a friend-list bot on Diamonds Lab only. It welcomes players with the list of Lab
 * features, asks for a 1-5 rating a minute after a feature is first used, and appends every rating to
 * lab_ratings.jsonl in the server's working directory (the Discord bot reads that file).
 */
public final class LabFeedback {
    public static final String RATINGS_FILE = "lab_ratings.jsonl";
    private static final long ASK_DELAY_MS = 60_000;

    /** uid -> feature currently awaiting a rating. */
    private static final Map<Integer, String> pending = new ConcurrentHashMap<>();
    /** uid:feature already asked this session. */
    private static final Map<String, Boolean> asked = new ConcurrentHashMap<>();

    static final String[][] FEATURES = {
        {"ride", "/ride boat (or /ride beidou) — a Waverider from the nearest Waverider waypoint, wherever you are"},
        {"rift", "/rift — open a Boss Rift: a random boss next to you, 5 minutes to kill it, everyone nearby gets paid"},
        {"elite", "/elite — spawn an elite pack: huge HP, extra loot"},
        {"chaos", "/chaos — roll chaos weather over your region (it also rolls by itself every 30 min)"},
        {"gacha_chest", "Gacha chests — any chest you open has a 15% chance to give a free wish"},
    };

    private LabFeedback() {}

    private static String name(String key) {
        return switch (key) {
            case "ride" -> "vehicles anywhere (/ride)";
            case "rift" -> "the Boss Rift";
            case "elite" -> "the elite pack";
            case "chaos" -> "chaos weather";
            case "gacha_chest" -> "gacha chests";
            default -> key;
        };
    }

    private static void say(Player p, String text) {
        try {
            var chat = p.getServer().getChatSystem();
            if (chat != null) chat.sendPrivateMessageFromBot(GameConstants.SERVER_LAB_UID, p.getUid(), text);
        } catch (Throwable ignored) {
        }
    }

    /** Welcome on login: what the Lab has, and how ratings work. */
    public static void onLogin(Player p) {
        if (!Lab.enabled() || p == null) return;
        var server = Grasscutter.getGameServer();
        if (server == null) return;
        LabChaos.ensureStarted();
        server.getScheduler().scheduleAsyncTask(() -> {
            try {
                Thread.sleep(12_000);
            } catch (InterruptedException ignored) {
            }
            if (!p.isOnline()) return;
            var sb = new StringBuilder("Welcome to DIAMONDS LAB — the experimental server. Things here may break or be reset.\nTry:\n");
            for (var f : FEATURES) sb.append("• ").append(f[1]).append('\n');
            sb.append("After you try something I'll ask you to rate it 1-5. You can also just message me: e.g. \"rift 4 too easy\".");
            say(p, sb.toString());
        });
    }

    /** /lab: the feature list in the chat window. */
    public static void listFeatures(Player p) {
        var sb = new StringBuilder("DIAMONDS LAB features:\n");
        for (var f : FEATURES) sb.append("• ").append(f[1]).append('\n');
        sb.append("Rate them by messaging Lab Feedback in your friends list.");
        p.dropMessage(sb.toString());
    }

    /** Called by each Lab feature after it is used successfully. */
    public static void used(Player p, String feature) {
        if (!Lab.enabled() || p == null || feature == null) return;
        if (asked.putIfAbsent(p.getUid() + ":" + feature, true) != null) return;
        var server = Grasscutter.getGameServer();
        if (server == null) return;
        server.getScheduler().scheduleAsyncTask(() -> {
            try {
                Thread.sleep(ASK_DELAY_MS);
            } catch (InterruptedException ignored) {
            }
            if (!p.isOnline()) return;
            pending.put(p.getUid(), feature);
            say(p, "How was " + name(feature) + "? Reply with a number 1-5, plus anything you want to tell Zandy.");
        });
    }

    /** A private message sent to the Lab Feedback bot. */
    public static void handleReply(Player p, String message) {
        if (p == null || message == null) return;
        String text = message.trim();
        String feature = pending.get(p.getUid());
        // "rift 4 too easy" names the feature explicitly.
        String[] words = text.split("\\s+", 2);
        for (var f : FEATURES) {
            if (words.length > 0 && words[0].equalsIgnoreCase(f[0])) {
                feature = f[0];
                text = words.length > 1 ? words[1].trim() : "";
                break;
            }
        }
        int score = 0;
        if (!text.isEmpty() && Character.isDigit(text.charAt(0))) {
            score = text.charAt(0) - '0';
            text = text.substring(1).trim();
        }
        if (feature == null) {
            say(p, "Tell me which feature first, e.g. \"ride 5 love it\". Features: ride, rift, elite, chaos, gacha_chest.");
            return;
        }
        if (score < 1 || score > 5) {
            say(p, "Rate " + name(feature) + " with a number from 1 to 5 (e.g. \"4 fun but laggy\").");
            return;
        }
        pending.remove(p.getUid());
        record(p, feature, score, text);
        say(p, "Thanks! " + "★".repeat(score) + "☆".repeat(5 - score) + " for " + name(feature) + " — Zandy will see it.");
    }

    private static synchronized void record(Player p, String feature, int score, String comment) {
        String safe = comment.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
        String nick = String.valueOf(p.getNickname()).replace("\\", "\\\\").replace("\"", "\\\"");
        String line = "{\"at\":\"" + Instant.now() + "\",\"uid\":" + p.getUid() + ",\"nickname\":\"" + nick
                + "\",\"feature\":\"" + feature + "\",\"score\":" + score + ",\"comment\":\"" + safe + "\"}\n";
        try (var w = new FileWriter(RATINGS_FILE, true)) {
            w.write(line);
        } catch (Exception e) {
            Grasscutter.getLogger().warn("[lab] could not save a rating", e);
        }
        Grasscutter.getLogger().info("[lab] rating uid {} {}={} {}", p.getUid(), feature, score, comment);
    }
}

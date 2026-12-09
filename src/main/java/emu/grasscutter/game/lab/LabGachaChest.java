package emu.grasscutter.game.lab;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ActionReason;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Gacha chests: 15% of the chests a player opens also roll one free wish on the standard rates
 * (0.6% 5-star character, 5.1% 4-star character, otherwise a 3-star weapon). A character you already own
 * pays Masterless Starglitter instead. Never touches pity or wish history.
 */
public final class LabGachaChest {
    private LabGachaChest() {}

    private static final int[] FIVE = {10000016, 10000003, 10000041, 10000035, 10000042, 10000069, 10000079};
    private static final int[] FOUR = {10000032, 10000023, 10000031, 10000025, 10000043, 10000014, 10000034,
            10000020, 10000024, 10000027};
    private static final int[] THREE = {11301, 11302, 12301, 13301, 14301, 15301};

    public static void onChestOpened(Player p) {
        if (!Lab.enabled() || p == null) return;
        var rng = ThreadLocalRandom.current();
        if (rng.nextDouble() >= 0.15) return;
        try {
            double roll = rng.nextDouble();
            String got;
            if (roll < 0.006) got = character(p, FIVE[rng.nextInt(FIVE.length)], 10, "★★★★★");
            else if (roll < 0.057) got = character(p, FOUR[rng.nextInt(FOUR.length)], 2, "★★★★");
            else {
                int w = THREE[rng.nextInt(THREE.length)];
                p.getInventory().addItem(w, 1, ActionReason.Gm);
                got = "★★★ " + itemName(w);
            }
            p.dropMessage("🎰 Gacha chest! You pulled " + got);
            LabFeedback.used(p, "gacha_chest");
        } catch (Throwable error) {
            Grasscutter.getLogger().warn("[lab] gacha chest failed for uid {}", p.getUid(), error);
        }
    }

    private static String character(Player p, int avatarId, int glitter, String stars) {
        String name = avatarName(avatarId);
        if (p.getAvatars().hasAvatar(avatarId)) {
            p.getInventory().addItem(221, glitter, ActionReason.Gm);
            return stars + " " + name + " (already owned: +" + glitter + " Masterless Starglitter)";
        }
        p.addAvatar(avatarId);
        return stars + " " + name + "!";
    }

    private static String avatarName(int id) {
        return switch (id) {
            case 10000016 -> "Diluc"; case 10000003 -> "Jean"; case 10000041 -> "Mona"; case 10000035 -> "Qiqi";
            case 10000042 -> "Keqing"; case 10000069 -> "Tighnari"; case 10000079 -> "Dehya";
            case 10000032 -> "Bennett"; case 10000023 -> "Xiangling"; case 10000031 -> "Fischl";
            case 10000025 -> "Xingqiu"; case 10000043 -> "Sucrose"; case 10000014 -> "Barbara";
            case 10000034 -> "Noelle"; case 10000020 -> "Razor"; case 10000024 -> "Beidou"; case 10000027 -> "Ningguang";
            default -> "a new character";
        };
    }

    private static String itemName(int id) {
        return switch (id) {
            case 11301 -> "Cool Steel";
            case 11302 -> "Harbinger of Dawn";
            case 12301 -> "Ferrous Shadow";
            case 13301 -> "White Tassel";
            case 14301 -> "Magic Guide";
            case 15301 -> "Raven Bow";
            default -> "a weapon";
        };
    }
}

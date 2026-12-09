package emu.grasscutter.game.progression;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.mail.Mail;
import emu.grasscutter.game.mail.Mail.MailContent;
import emu.grasscutter.game.mail.Mail.MailItem;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.sandbox.SandboxKit;
import emu.grasscutter.utils.Utils;
import java.time.Instant;
import java.util.ArrayList;

/**
 * Daily login calendar: the first time a player is in game on a given game day (Singapore, reset at
 * 04:00), they are mailed that day's gift. Gifts follow a 28-day calendar where every day is
 * different and each seventh day carries Intertwined Fates; it advances one step per day logged
 * in, so a missed day is never a lost gift, and loops after day 28. Players who stay online across
 * the reset get the next day's gift without relogging. The sandbox has no calendar.
 */
public final class DailyLogin {
    private DailyLogin() {}

    private static final int PRIMO = 201, MORA = 202, WIT = 104003, MYSTIC_ORE = 104013,
            FRAGILE_RESIN = 220007, INTERTWINED = 223, ACQUAINT = 224, CROWN = 104319,
            STARGLITTER = 221, STARDUST = 222, ADVENTURER_EXP = 104002, FINE_ORE = 104012;
    static final int DAILY_PRIMOS = 1600;

    /** {itemId, count, itemId, count, ...} per day. */
    static final int[][] CALENDAR = {
        {PRIMO, 1600, MORA, 50_000},
        {WIT, 20, MORA, 30_000},
        {MYSTIC_ORE, 30, MORA, 30_000},
        {ACQUAINT, 2, STARDUST, 75},
        {FRAGILE_RESIN, 1, PRIMO, 60},
        {ADVENTURER_EXP, 60, FINE_ORE, 60, MORA, 40_000},
        {INTERTWINED, 2, PRIMO, 1600},
        {PRIMO, 200, MORA, 80_000},
        {WIT, 30, ADVENTURER_EXP, 40},
        {MYSTIC_ORE, 40, FINE_ORE, 40},
        {STARGLITTER, 5, ACQUAINT, 1},
        {FRAGILE_RESIN, 1, MORA, 100_000},
        {PRIMO, 240, WIT, 20},
        {INTERTWINED, 3, CROWN, 1},
        {PRIMO, 1600, MORA, 120_000},
        {WIT, 40, MORA, 50_000},
        {MYSTIC_ORE, 50, MORA, 50_000},
        {ACQUAINT, 3, STARDUST, 150},
        {FRAGILE_RESIN, 2},
        {ADVENTURER_EXP, 100, FINE_ORE, 100, MORA, 60_000},
        {INTERTWINED, 3, PRIMO, 200},
        {PRIMO, 300, MORA, 150_000},
        {WIT, 50, MYSTIC_ORE, 50},
        {STARGLITTER, 10, INTERTWINED, 1},
        {FRAGILE_RESIN, 2, PRIMO, 100},
        {MORA, 300_000, ADVENTURER_EXP, 100},
        {ACQUAINT, 5, STARDUST, 300},
        {INTERTWINED, 5, CROWN, 1, PRIMO, 400},
    };

    /** Called from the player tick once login packets are out; cheap when already claimed. */
    public static void check(Player player) {
        if (SandboxKit.enabled()) return;
        long today = Boost.gameDay(Instant.now()).toEpochDay();
        if (player.getDailyLoginGameDay() >= today) return;

        int count = player.getDailyLoginCount() + 1;
        int index = (count - 1) % CALENDAR.length;
        player.setDailyLoginGameDay(today);
        player.setDailyLoginCount(count);

        var items = new ArrayList<MailItem>();
        var gift = CALENDAR[index];
        // Every day pays DAILY_PRIMOS flat; the calendar's own primogem lines are replaced by it.
        items.add(new MailItem(PRIMO, DAILY_PRIMOS));
        for (int i = 0; i + 1 < gift.length; i += 2)
            if (gift[i] != PRIMO) items.add(new MailItem(gift[i], gift[i + 1]));

        int day = index + 1;
        var body = new StringBuilder()
                .append("Thanks for coming back to the dark, Traveler.\n\n")
                .append("Today's gift is attached. Log in on any day to collect the next one; ")
                .append("a missed day never skips a gift, and day 28 starts the calendar over.\n\n")
                .append("Days logged in: ").append(count).append('\n')
                .append("Next Intertwined Fates: day ").append(nextFateDay(index)).append(" of 28");
        if (Boost.active())
            body.append("\n\nIt's a double-boost weekend: EXP, Mora, drops and ley lines are x")
                    .append(fmt(Boost.weekendFactor())).append(" on top of the usual rates until Monday 04:00 SGT.");

        var mail = new Mail(
                new MailContent("Daily Login · Day " + day + " of 28", body.toString(), "Diamonds Of The Dark"),
                items,
                Utils.getCurrentSeconds() + 30L * 86400,
                day % 7 == 0 ? 1 : 0);
        player.sendMail(mail);
        player.save();
        Grasscutter.getLogger().info("[daily] uid {} day {} (login #{})", player.getUid(), day, count);
    }

    private static int nextFateDay(int index) {
        for (int i = 1; i <= CALENDAR.length; i++) {
            int j = (index + i) % CALENDAR.length;
            var g = CALENDAR[j];
            for (int k = 0; k < g.length; k += 2) if (g[k] == INTERTWINED) return j + 1;
        }
        return 7;
    }

    private static String fmt(float f) {
        return f == Math.rint(f) ? String.valueOf((int) f) : String.valueOf(f);
    }
}

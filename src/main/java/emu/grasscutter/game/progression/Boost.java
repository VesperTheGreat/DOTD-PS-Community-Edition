package emu.grasscutter.game.progression;

import emu.grasscutter.game.sandbox.SandboxKit;
import java.time.*;

/**
 * Double-boost weekends: from Saturday 04:00 to Monday 04:00 Singapore time (the game's daily
 * reset), every world reward and every bit of Adventure EXP is multiplied once more on top of the
 * configured rates. So 5x EXP becomes 10x, 3x drops 6x. The sandbox has no progression and is
 * never boosted.
 *
 * <p>{@code DOTD_WEEKEND_BOOST} sets the weekend factor (default 2, 1 switches it off);
 * {@code DOTD_BOOST_ALWAYS=1} applies it every day, for testing.
 */
public final class Boost {
    public static final ZoneId ZONE = ZoneId.of("Asia/Singapore");
    private static final int RESET_HOUR = 4;
    private static final float FACTOR = parse(System.getenv("DOTD_WEEKEND_BOOST"), 2f);
    private static final boolean ALWAYS = "1".equals(System.getenv("DOTD_BOOST_ALWAYS"));

    private Boost() {}

    /** The game day a moment belongs to: the calendar date in Singapore, rolling over at 04:00. */
    public static LocalDate gameDay(Instant now) {
        return now.atZone(ZONE).minusHours(RESET_HOUR).toLocalDate();
    }

    public static boolean isWeekend(Instant now) {
        var day = gameDay(now).getDayOfWeek();
        return day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
    }

    public static boolean active() {
        if (SandboxKit.enabled() || FACTOR == 1f) return false;
        return ALWAYS || isWeekend(Instant.now());
    }

    /** The extra multiplier right now: {@code FACTOR} during a boost, otherwise 1. */
    public static float factor() {
        return active() ? FACTOR : 1f;
    }

    public static float weekendFactor() {
        return FACTOR;
    }

    private static float parse(String s, float fallback) {
        try {
            return s == null || s.isBlank() ? fallback : Math.max(1f, Float.parseFloat(s.trim()));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}

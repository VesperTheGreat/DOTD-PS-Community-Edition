package emu.grasscutter.game.inventory;

import static emu.grasscutter.config.Configuration.GAME_OPTIONS;

import emu.grasscutter.config.ConfigContainer;
import emu.grasscutter.game.props.ActionReason;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

/**
 * Applies the configured reward multipliers to items as they are granted.
 *
 * <p>Stock LunaGC declares {@code rates.mora} and {@code rates.leyLines} in its config and never
 * reads either one, so a server that set them looked boosted and was not. This is where they are
 * actually applied, alongside a {@code rates.drops} for everything else a world reward pays.
 *
 * <p>The multiplier is deliberately keyed on {@link ActionReason} rather than applied at the bottom
 * of the inventory. A blanket multiplier on every item that enters the bag would also multiply
 * gacha results, shop purchases, mail attachments, crafting output and quest items — the last of
 * those quietly breaks quests, because a step that hands over one key would hand over ten and the
 * matching "give item" step then has nine left over. Only the reasons that mean "the world paid
 * you" are scaled, and everything else is passed through untouched.
 */
public final class RewardRates {
    private RewardRates() {}

    /** Mora. Scaled by its own rate wherever it comes from a world reward. */
    private static final int MORA = 202;

    /**
     * The reasons that count as a world reward: killing something, opening something, or clearing a
     * dungeon. Quest, shop, gacha, mail and crafting reasons are absent on purpose.
     */
    private static final Set<ActionReason> WORLD_REWARDS =
            EnumSet.of(
                    ActionReason.MonsterDie,
                    ActionReason.OpenChest,
                    ActionReason.OpenWorldBossChest,
                    ActionReason.DungeonStatueDrop);

    /** Ley-line blossoms get their own rate, which is the one the config has always named. */
    private static final Set<ActionReason> LEY_LINE_REWARDS =
            EnumSet.of(ActionReason.OpenBlossomChest);

    /**
     * Scales one item in place.
     *
     * @return the same item, so this can be used inline.
     */
    public static GameItem scale(GameItem item, ActionReason reason) {
        if (item == null || reason == null) return item;

        float rate = rateFor(item.getItemId(), reason, GAME_OPTIONS.rates);
        if (WORLD_REWARDS.contains(reason) || LEY_LINE_REWARDS.contains(reason))
            rate *= emu.grasscutter.game.progression.Boost.factor();
        if (rate == 1.0f) return item;

        item.setCount(multiply(item.getCount(), rate));
        return item;
    }

    /** Human-readable summary of the active rates, logged once at startup. */
    public static String describe() {
        var rates = GAME_OPTIONS.rates;
        return String.format(
                "adventureExp x%.2f, mora x%.2f, drops x%.2f, leyLines x%.2f; weekend boost x%.2f (%s now)",
                rates.adventureExp, rates.mora, rates.drops, rates.leyLines,
                emu.grasscutter.game.progression.Boost.weekendFactor(),
                emu.grasscutter.game.progression.Boost.active() ? "on" : "off");
    }

    /** Scales every item in a batch in place. */
    public static void scaleAll(Collection<GameItem> items, ActionReason reason) {
        if (items == null || reason == null) return;
        for (var item : items) scale(item, reason);
    }

    /**
     * The whole policy, as a pure function of its inputs so it can be tested without standing up a
     * config file. Package-visible for the test; callers use {@link #scale}.
     */
    static float rateFor(int itemId, ActionReason reason, ConfigContainer.GameOptions.Rates rates) {
        // A ley-line blossom pays mora and materials together, and both are the ley-line reward —
        // so the whole chest takes the ley-line rate rather than being split across two.
        if (LEY_LINE_REWARDS.contains(reason)) return rates.leyLines;

        if (!WORLD_REWARDS.contains(reason)) return 1.0f;
        return itemId == MORA ? rates.mora : rates.drops;
    }

    /**
     * Multiplies a count, saturating rather than wrapping.
     *
     * <p>A count that overflows int does not read as "a lot", it reads as a negative number, and a
     * negative count in the bag is a corrupt save rather than a generous one.
     */
    static int multiply(int count, float rate) {
        if (count <= 0 || rate <= 0f) return count;
        long scaled = (long) Math.floor(count * (double) rate);
        if (scaled < 1) return 1;
        return (int) Math.min(scaled, Integer.MAX_VALUE);
    }
}

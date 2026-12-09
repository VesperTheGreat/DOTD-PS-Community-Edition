package emu.grasscutter.command.commands;

import emu.grasscutter.command.Command;
import emu.grasscutter.command.CommandHandler;
import emu.grasscutter.game.lab.Lab;
import emu.grasscutter.game.player.Player;
import picocli.CommandLine;

/** Diamonds Lab: /chaos. Only on the Lab server (DOTD_LAB=1). */
@Command(label = "chaos", aliases = {"chaosweather"}, targetRequirement = Command.TargetRequirement.ONLINE)
public final class LabChaosCommand implements CommandHandler {
    @Override
    public CommandLine createCommandLine(Player sender, Player targetPlayer) {
        return new CommandLine(new Root(sender));
    }

    @CommandLine.Command(name = "chaos")
    private static final class Root implements Runnable {
        private final Player sender;

        private Root(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            if (sender == null) return;
            if (!Lab.enabled()) {
                sender.dropMessage("That's a Diamonds Lab feature — use the Diamonds Lab region.");
                return;
            }
            emu.grasscutter.game.lab.LabChaos.roll(sender);
        }
    }
}

package emu.grasscutter.command.commands;

import emu.grasscutter.command.Command;
import emu.grasscutter.command.CommandHandler;
import emu.grasscutter.game.lab.Lab;
import emu.grasscutter.game.player.Player;
import picocli.CommandLine;

/** Diamonds Lab: /elite. Only on the Lab server (DOTD_LAB=1). */
@Command(label = "elite", aliases = {"elites"}, targetRequirement = Command.TargetRequirement.ONLINE)
public final class LabEliteCommand implements CommandHandler {
    @Override
    public CommandLine createCommandLine(Player sender, Player targetPlayer) {
        return new CommandLine(new Root(sender));
    }

    @CommandLine.Command(name = "elite")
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
            String note = emu.grasscutter.game.lab.LabSpawns.elite(sender); if (note != null) sender.dropMessage(note);
        }
    }
}

package emu.grasscutter.command.commands;

import emu.grasscutter.command.Command;
import emu.grasscutter.command.CommandHandler;
import emu.grasscutter.command.CommandOutput;
import emu.grasscutter.game.coop.CoopWorld;
import emu.grasscutter.game.player.Player;
import picocli.CommandLine;
import picocli.CommandLine.Parameters;

/** {@code /coopworld [join|leave]} — the shared co-op world. Anyone may use it; it only moves the caller. */
@Command(
        label = "coopworld",
        aliases = {"cw", "sharedworld"},
        targetRequirement = Command.TargetRequirement.ONLINE)
public final class CoopWorldCommand implements CommandHandler {
    @Override
    public CommandLine createCommandLine(Player sender, Player targetPlayer) {
        return new CommandLine(new Root(sender));
    }

    @CommandLine.Command(name = "coopworld")
    private static final class Root implements Runnable {
        private final Player sender;

        @Parameters(index = "0", arity = "0..1", paramLabel = "<join|leave>")
        private String action;

        private Root(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            if (sender == null) {
                CommandOutput.sendMessage(null, "Only a player can join the shared co-op world.");
                return;
            }
            String a = action == null ? "" : action.toLowerCase();
            String reply =
                    switch (a) {
                        case "join", "j", "in" -> CoopWorld.join(sender);
                        case "leave", "l", "out" -> CoopWorld.leave(sender);
                        default -> CoopWorld.status(sender);
                    };
            CommandOutput.sendMessage(sender, reply);
        }
    }
}

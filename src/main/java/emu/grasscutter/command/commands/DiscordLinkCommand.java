package emu.grasscutter.command.commands;

import emu.grasscutter.command.Command;
import emu.grasscutter.command.CommandHandler;
import emu.grasscutter.command.CommandOutput;
import emu.grasscutter.game.player.Player;
import java.nio.file.Files;
import java.nio.file.Path;
import picocli.CommandLine;

@Command(label = "discordlink", inlineTarget = false, threading = true)
public final class DiscordLinkCommand implements CommandHandler {
    @Override
    public CommandLine createCommandLine(Player sender, Player targetPlayer) {
        return new CommandLine(new Root(sender));
    }

    @CommandLine.Command(name = "discordlink")
    private static final class Root implements Runnable {
        private final Player sender;
        @CommandLine.Parameters(index = "0") private String code;
        private Root(Player sender) { this.sender = sender; }
        @Override
        public void run() {
            if (sender == null || !code.matches("[a-f0-9]{24}")) return;
            try {
                Path request = Path.of("data", "darkness-" + code + ".req");
                if (!Files.exists(request) || System.currentTimeMillis() - Files.getLastModifiedTime(request).toMillis() > 600000) {
                    CommandOutput.sendMessage(sender, "Start a new /link in Darkness first.");
                    return;
                }
                Files.writeString(Path.of("data", "darkness-" + code + ".proof"), Integer.toString(sender.getUid()));
                CommandOutput.sendMessage(sender, "Ownership confirmed. Click Verify in Darkness within 10 minutes.");
            } catch (Exception e) {
                CommandOutput.sendMessage(sender, "Link verification is unavailable. Try again later.");
            }
        }
    }
}

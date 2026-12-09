package emu.grasscutter.command.commands;

import emu.grasscutter.command.Command;
import emu.grasscutter.command.CommandHandler;
import emu.grasscutter.command.CommandOutput;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.PlayerProperty;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.server.event.player.PlayerTeleportEvent.TeleportType;
import picocli.CommandLine;

/**
 * Sandbox flight: lifts the caller straight up from where they stand and makes sure the glider is
 * usable, so they can open it and fly anywhere. Movement is client-side in this game, so this is as
 * close to free flight as a server can get; with stamina off the glide never runs out.
 */
@Command(
        label = "fly",
        aliases = {"up", "lift"},
        permission = "player.fly",
        targetRequirement = Command.TargetRequirement.ONLINE,
        threading = true)
public final class FlyCommand implements CommandHandler {
    private static final int DEFAULT_HEIGHT = 150;
    private static final int MAX_HEIGHT = 1500;

    @Override
    public CommandLine createCommandLine(Player sender, Player targetPlayer) {
        return new CommandLine(new Root(sender));
    }

    @CommandLine.Command(name = "fly")
    private static final class Root implements Runnable {
        private final Player sender;

        @CommandLine.Parameters(index = "0", arity = "0..1", paramLabel = "<height>",
                description = "metres to rise (default 150, max 1500)")
        private Integer height;

        private Root(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            Player me = sender;
            if (me == null) return;
            int h = height == null ? DEFAULT_HEIGHT : Math.max(1, Math.min(MAX_HEIGHT, height));

            if (me.getProperty(PlayerProperty.PROP_IS_FLYABLE) == 0) {
                me.setProperty(PlayerProperty.PROP_IS_FLYABLE, 1, true);
            }

            Position from = me.getPosition();
            Position to = new Position(from.getX(), from.getY() + h, from.getZ());
            boolean ok = me.getWorld().transferPlayerToScene(me, me.getSceneId(), TeleportType.COMMAND, to);
            CommandOutput.sendMessage(me, ok
                    ? "Up " + h + " m. Jump and open your glider to fly. /fly <height> to go higher."
                    : "Couldn't lift you here.");
        }
    }
}

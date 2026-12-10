package io.github.thesilver0913.xenon.command;

import java.util.Arrays;
import java.util.List;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.util.ChatComponentText;

import io.github.thesilver0913.xenon.profile.TickProfiler;

/** {@code /xenon profile [秒数|stop]}：サーバーの1tickの内訳を測る（H1）。OP（権限レベル2）だけ */
public final class XenonCommand extends CommandBase {

    private static final int DEFAULT_SECONDS = 30, MAX_SECONDS = 600;

    @Override
    public String getCommandName() {
        return "xenon";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/xenon profile [seconds (default 30, max 600) | stop]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length < 1 || !"profile".equals(args[0])) throw new WrongUsageException(getCommandUsage(sender));
        if (args.length >= 2 && "stop".equals(args[1])) {
            if (!TickProfiler.active) {
                sender.addChatMessage(new ChatComponentText("Project Xenon: no tick profile is running"));
                return;
            }
            TickProfiler.stop();
            return;
        }
        int seconds = args.length >= 2 ? parseIntBounded(sender, args[1], 1, MAX_SECONDS) : DEFAULT_SECONDS;
        if (TickProfiler.active) {
            sender.addChatMessage(
                new ChatComponentText("Project Xenon: a tick profile is already running (/xenon profile stop)"));
            return;
        }
        TickProfiler.start(seconds, sender);
        sender.addChatMessage(
            new ChatComponentText(
                "Project Xenon: measuring RTM tick time for " + seconds
                    + " s. The report goes to the server log and here."));
    }

    @Override
    @SuppressWarnings("rawtypes")
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "profile");
        if (args.length == 2 && "profile".equals(args[0])) return getListOfStringsMatchingLastWord(
            args,
            Arrays.asList("30", "60", "stop")
                .toArray(new String[0]));
        return null;
    }
}

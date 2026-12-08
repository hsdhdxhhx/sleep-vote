package io.github.hsdhdxhhx.sleepvote;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public final class SleepVoteCommand implements CommandExecutor, TabCompleter {

    private final SleepVotePlugin plugin;
    private final SleepManager sleepManager;

    public SleepVoteCommand(SleepVotePlugin plugin, SleepManager sleepManager) {
        this.plugin = plugin;
        this.sleepManager = sleepManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(sleepManager.formatMessage("messages.usage", null));
            return true;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "reload" -> handleReload(sender);
            case "status" -> handleStatus(sender);
            default -> sender.sendMessage(sleepManager.formatMessage("messages.usage", null));
        }
        return true;
    }

    private void handleReload(CommandSender sender) {
        if (!sender.hasPermission("sleepvote.admin")) {
            sender.sendMessage(sleepManager.formatMessage("messages.no-permission", null));
            return;
        }
        plugin.reloadPluginConfig();
        sender.sendMessage(sleepManager.formatMessage("messages.reloaded", null));
    }

    private void handleStatus(CommandSender sender) {
        if (!sender.hasPermission("sleepvote.status")) {
            sender.sendMessage(sleepManager.formatMessage("messages.no-permission", null));
            return;
        }

        if (sender instanceof Player player) {
            World world = player.getWorld();
            if (!sleepManager.isWorldEnabled(world)) {
                sender.sendMessage(sleepManager.formatMessage("messages.status-disabled-world", null));
                return;
            }
            sendWorldStatus(sender, world);
            return;
        }

        boolean foundAny = false;
        for (World world : Bukkit.getWorlds()) {
            if (sleepManager.isWorldEnabled(world)) {
                sendWorldStatus(sender, world);
                foundAny = true;
            }
        }
        if (!foundAny) {
            sender.sendMessage(sleepManager.formatMessage("messages.status-disabled-world", null));
        }
    }

    private void sendWorldStatus(CommandSender sender, World world) {
        SleepManager.WorldSleepStatus status = sleepManager.getStatus(world);
        sender.sendMessage(sleepManager.formatMessage("messages.status-header", status));
        sender.sendMessage(sleepManager.formatMessage("messages.status-line", status));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            if (sender.hasPermission("sleepvote.status") && "status".startsWith(prefix)) {
                completions.add("status");
            }
            if (sender.hasPermission("sleepvote.admin") && "reload".startsWith(prefix)) {
                completions.add("reload");
            }
        }
        return completions;
    }
}

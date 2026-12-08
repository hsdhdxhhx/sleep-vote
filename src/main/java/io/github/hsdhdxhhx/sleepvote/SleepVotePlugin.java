package io.github.hsdhdxhhx.sleepvote;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class SleepVotePlugin extends JavaPlugin {

    private SleepManager sleepManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.sleepManager = new SleepManager(this);

        getServer().getPluginManager().registerEvents(new SleepListener(this, sleepManager), this);

        PluginCommand command = getCommand("sleepvote");
        if (command != null) {
            SleepVoteCommand executor = new SleepVoteCommand(this, sleepManager);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
    }

    @Override
    public void onDisable() {
        if (sleepManager != null) {
            sleepManager.shutdown();
        }
    }

    public void reloadPluginConfig() {
        reloadConfig();
        if (sleepManager != null) {
            sleepManager.reload();
        }
    }
}

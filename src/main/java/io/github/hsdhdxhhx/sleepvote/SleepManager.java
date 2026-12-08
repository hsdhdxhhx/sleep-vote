package io.github.hsdhdxhhx.sleepvote;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class SleepManager {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final SleepVotePlugin plugin;
    private final Map<UUID, Set<UUID>> sleepingByWorld = new HashMap<>();
    private final Map<UUID, BukkitTask> pendingSkips = new HashMap<>();

    private Set<String> enabledWorlds = new HashSet<>();
    private int requiredPercentage;
    private long skipDelayTicks;
    private boolean clearWeather;
    private boolean ignoreCreative;
    private boolean ignoreSpectator;

    public SleepManager(SleepVotePlugin plugin) {
        this.plugin = plugin;
        loadSettings();
    }

    public void reload() {
        cancelAllPendingSkips();
        loadSettings();
        for (World world : Bukkit.getWorlds()) {
            if (isWorldEnabled(world)) {
                evaluateWorld(world, false);
            } else {
                sleepingByWorld.remove(world.getUID());
            }
        }
    }

    public void shutdown() {
        cancelAllPendingSkips();
        sleepingByWorld.clear();
    }

    private void loadSettings() {
        FileConfiguration config = plugin.getConfig();
        List<String> worlds = config.getStringList("enabled-worlds");
        Set<String> normalized = new HashSet<>();
        for (String worldName : worlds) {
            if (worldName != null && !worldName.isBlank()) {
                normalized.add(worldName.trim().toLowerCase());
            }
        }
        this.enabledWorlds = normalized;
        this.requiredPercentage = Math.max(1, Math.min(100, config.getInt("required-percentage", 50)));
        this.skipDelayTicks = Math.max(0L, config.getLong("skip-delay-ticks", 40L));
        this.clearWeather = config.getBoolean("clear-weather", true);
        this.ignoreCreative = config.getBoolean("ignore-creative", true);
        this.ignoreSpectator = config.getBoolean("ignore-spectator", true);
    }

    public boolean isWorldEnabled(World world) {
        if (world == null || world.getEnvironment() != World.Environment.NORMAL) {
            return false;
        }
        if (enabledWorlds.isEmpty()) {
            return true;
        }
        return enabledWorlds.contains(world.getName().toLowerCase());
    }

    public boolean isEligible(Player player) {
        if (player == null || !player.isOnline()) {
            return false;
        }
        if (player.hasPermission("sleepvote.ignore")) {
            return false;
        }
        GameMode mode = player.getGameMode();
        if (ignoreCreative && mode == GameMode.CREATIVE) {
            return false;
        }
        if (ignoreSpectator && mode == GameMode.SPECTATOR) {
            return false;
        }
        return true;
    }

    public boolean isSleepableTime(World world) {
        long time = world.getTime();
        return (time >= 12541L && time <= 23458L) || world.isThundering();
    }

    public void handleBedEnter(Player player, World world) {
        if (!isWorldEnabled(world)) {
            return;
        }
        sleepingByWorld.computeIfAbsent(world.getUID(), k -> new HashSet<>()).add(player.getUniqueId());
        evaluateWorld(world, true);
    }

    public void handleBedLeave(Player player, World world) {
        Set<UUID> sleeping = sleepingByWorld.get(world.getUID());
        boolean removed = sleeping != null && sleeping.remove(player.getUniqueId());
        if (sleeping != null && sleeping.isEmpty()) {
            sleepingByWorld.remove(world.getUID());
        }
        if (!isWorldEnabled(world)) {
            return;
        }
        if (removed) {
            evaluateWorld(world, isSleepableTime(world));
        }
    }

    public void handlePlayerRemovedFromWorld(Player player, World world) {
        if (world == null) {
            return;
        }
        Set<UUID> sleeping = sleepingByWorld.get(world.getUID());
        if (sleeping != null) {
            sleeping.remove(player.getUniqueId());
            if (sleeping.isEmpty()) {
                sleepingByWorld.remove(world.getUID());
            }
        }
        if (isWorldEnabled(world)) {
            evaluateWorld(world, false);
        }
    }

    public void handleNaturalNightSkip(World world) {
        cancelPendingSkip(world.getUID());
        sleepingByWorld.remove(world.getUID());
    }

    public void evaluateWorld(World world, boolean sendActionBar) {
        if (!isWorldEnabled(world)) {
            return;
        }

        WorldSleepStatus status = getStatus(world);
        UUID worldId = world.getUID();

        if (!isSleepableTime(world) || status.eligible() == 0) {
            cancelPendingSkip(worldId);
            return;
        }

        boolean thresholdMet = status.sleeping() > 0 && status.sleeping() >= status.required();

        if (sendActionBar) {
            if (thresholdMet) {
                broadcastActionBar(world, formatMessage("messages.actionbar-skipping", status));
            } else {
                broadcastActionBar(world, formatMessage("messages.actionbar-status", status));
            }
        }

        if (thresholdMet) {
            scheduleSkip(world);
        } else {
            cancelPendingSkip(worldId);
        }
    }

    public WorldSleepStatus getStatus(World world) {
        Set<UUID> tracked = sleepingByWorld.get(world.getUID());
        int eligible = 0;
        int sleeping = 0;

        Set<UUID> validOnline = new HashSet<>();
        for (Player player : world.getPlayers()) {
            validOnline.add(player.getUniqueId());
            if (!isEligible(player)) {
                continue;
            }
            eligible++;
            if (player.isSleeping() || (tracked != null && tracked.contains(player.getUniqueId()))) {
                sleeping++;
            }
        }

        if (tracked != null) {
            tracked.retainAll(validOnline);
            if (tracked.isEmpty()) {
                sleepingByWorld.remove(world.getUID());
            }
        }

        int required = eligible > 0 ? Math.max(1, (int) Math.ceil(eligible * (requiredPercentage / 100.0))) : 0;
        int percentage = eligible > 0 ? (int) Math.round((sleeping * 100.0) / eligible) : 0;
        return new WorldSleepStatus(world.getName(), sleeping, eligible, required, percentage);
    }

    private void scheduleSkip(World world) {
        UUID worldId = world.getUID();
        if (pendingSkips.containsKey(worldId)) {
            return;
        }

        long delay = Math.max(1L, skipDelayTicks);
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            pendingSkips.remove(worldId);
            World target = Bukkit.getWorld(worldId);
            if (target == null || !isWorldEnabled(target) || !isSleepableTime(target)) {
                return;
            }
            WorldSleepStatus current = getStatus(target);
            if (current.sleeping() <= 0 || current.sleeping() < current.required()) {
                return;
            }

            sleepingByWorld.remove(worldId);
            target.setTime(0L);
            if (clearWeather) {
                target.setStorm(false);
                target.setThundering(false);
            }

            Component skippedMsg = formatMessage("messages.night-skipped", current);
            broadcastActionBar(target, skippedMsg);
        }, delay);

        pendingSkips.put(worldId, task);
    }

    private void cancelPendingSkip(UUID worldId) {
        BukkitTask task = pendingSkips.remove(worldId);
        if (task != null) {
            task.cancel();
        }
    }

    private void cancelAllPendingSkips() {
        for (BukkitTask task : pendingSkips.values()) {
            task.cancel();
        }
        pendingSkips.clear();
    }

    private void broadcastActionBar(World world, Component message) {
        if (message.equals(Component.empty())) {
            return;
        }
        for (Player player : world.getPlayers()) {
            player.sendActionBar(message);
        }
    }

    public Component formatMessage(String path, WorldSleepStatus status) {
        String raw = plugin.getConfig().getString(path, "");
        if (raw == null || raw.isEmpty()) {
            return Component.empty();
        }
        if (status != null) {
            raw = raw.replace("{world}", status.worldName())
                    .replace("{sleeping}", String.valueOf(status.sleeping()))
                    .replace("{eligible}", String.valueOf(status.eligible()))
                    .replace("{required}", String.valueOf(status.required()))
                    .replace("{percentage}", String.valueOf(status.percentage()));
        }
        return LEGACY.deserialize(raw);
    }

    public record WorldSleepStatus(
            String worldName,
            int sleeping,
            int eligible,
            int required,
            int percentage
    ) {
    }
}

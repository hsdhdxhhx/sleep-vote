# SleepVote

Percentage-based night skipping plugin for Paper 1.21+ servers. Tracks sleeping players per enabled overworld and skips the night once enough eligible players are in bed.

## Features

- Tracks sleeping players independently in each configured overworld.
- Skips the night and optionally clears weather when the sleeping percentage reaches the configured threshold.
- Excludes Creative/Spectator players (configurable) and players with the `sleepvote.ignore` permission.
- Displays actionbar progress updates when players enter or leave beds.
- Configurable short delay before advancing time to morning.

## Commands and Permissions

| Command | Description | Permission | Default |
| --- | --- | --- | --- |
| `/sleepvote status` | Show current sleeping count and percentage | `sleepvote.status` | `true` |
| `/sleepvote reload` | Reload `config.yml` | `sleepvote.admin` | `op` |
| - | Exclude player from sleep vote calculations | `sleepvote.ignore` | `false` |

Alias: `/sv`

## Default Configuration

```yaml
enabled-worlds:
  - world

required-percentage: 50
skip-delay-ticks: 40
clear-weather: true

ignore-creative: true
ignore-spectator: true

messages:
  actionbar-status: "&fSleeping: &a{sleeping}&7/&f{eligible} &7(&e{percentage}%&7)"
  actionbar-skipping: "&aSkipping night..."
  night-skipped: "&eGood morning. Night was skipped."
  status-header: "&eSleepVote status for &f{world}&e:"
  status-line: "&7Sleeping: &f{sleeping}/{eligible} &7({percentage}%, required: {required})"
  status-disabled-world: "&cSleepVote is not enabled in this world."
  reloaded: "&aSleepVote configuration reloaded."
  no-permission: "&cYou do not have permission to use this command."
  usage: "&cUsage: /sleepvote <status|reload>"
```

## Requirements

- Paper or Purpur 1.21+
- Java 21+

## Support

If this plugin is useful to your server, you can donate via Bitcoin:
`bc1qs80pt6h38dfefuq058tmclzxmm9fmlzqqzmyqy`

# MountAMate

MountAMate is a lightweight Paper plugin that lets players give each other piggyback rides. It is aimed at survival and event servers that want to add a playful social feature without dragging in unnecessary dependencies.

## Features
- **Right-click mounting:** Players with the required permission can right-click to pick someone up or be picked up depending on your configuration.
- **Optional ride requests:** Require the other player to accept a request through clickable chat buttons.
- **Personal opt-out:** Each player can disable mounting for themselves, including on servers that allow direct mounting.
- **Mount sound:** Play a configurable sound for both players when mounting succeeds.
- **Safety net:** The plugin prevents passenger loops and checks whether the selected carrier is already busy.
- **Comfortable controls:** One sneak is all it takes for the carrier to drop their passenger.
- **Configurable messages:** Customize MiniMessage text and the prefix in `config.yml`, and optionally send player notifications to the action bar.
- **Quick admin feedback:** Querying the version and reloading the configuration are both one command away.

## Getting started
1. Use a Paper 26.3 server running Java 25. Download the plugin or build it with `./gradlew build` (`.\gradlew.bat build` on Windows), then copy `MountAMate.jar` into the server's `plugins/` folder. Local builds put the JAR in `build/libs/`.
2. Restart the server. On first launch MountAMate generates a configuration file and registers the required events and commands.
3. Grant `mountamate.use` to both players. By default, the player who right-clicks becomes the rider.
4. Carrier wants to dismount? Sneak and the passenger hops off safely.

## Ride requests

Set `requireConsent: true` to replace direct mounts with requests. Right-click another player within five blocks to send a request. The recipient can click **Accept** or **Decline** in chat or use `/mountamate accept` or `/mountamate deny`. Each player can receive one pending request at a time. Requests expire after 300 server ticks (15 seconds at 20 TPS) and are cleared if either player disconnects, opts out, or the plugin configuration is reloaded.

On acceptance, both players must still be within five blocks in the same world. The plugin checks permissions, opt-out, WorldGuard and passenger availability again. `clickerIsRider` determines who rides and who carries.

Use `/mountamate toggle` to opt out or back in. Opted-out players cannot send or receive ride requests or take part in direct mounts. The preference is stored by player UUID in `plugins/MountAMate/players.yml`.

## Configuration
The configuration is created on first start at `plugins/MountAMate/config.yml`. Default values:

```yaml
clickerIsRider: true          # true: the clicking player rides. false: the clicked player rides.
requireConsent: false
prefix: '<gold><bold>[MountAMate]</bold> <white>'
sendMessagesToActionBar: false
sendMessageOnWorldGuardDeny: true
mountSound:
  enabled: true
  key: 'minecraft:entity.experience_orb.pickup'
  volume: 0.5
  pitch: 1.0
messages:
  noSelf: '<red>You can''t carry yourself!'
  carrierBusy: '<yellow><carrier> is already carrying someone.'
  riderBusy: '<yellow><rider> is already carrying someone and can''t be mounted.'
  loop: '<red>That would create a passenger loop.'
  mountFail: '<red>Could not perform the mount.'
  mountSuccess:
    carrier: '<aqua><rider> is now on your shoulders! <gray>(Press Shift to dismount)</gray>'
    rider: '<green>You are now on <carrier>''s shoulders! Press <white>Shift</white> to dismount.'
  regionDeny: '<red>You can''t mount players in this region.'
  request:
    sent: '<green>Ride request sent to <recipient>.'
    incomingCarrier: '<aqua><requester> wants to ride on your shoulders. <accept> <deny>'
    incomingRider: '<aqua><requester> wants to carry you. <accept> <deny>'
    acceptButton: '<green>[Accept]'
    denyButton: '<red>[Decline]'
    pending: '<yellow>That player already has a pending ride request.'
    expired: '<yellow>The ride request expired.'
    none: '<yellow>That ride request is no longer available.'
    unavailable: '<yellow>Both players need permission to mount.'
    denied: '<yellow>Your ride request was declined.'
    deniedSelf: '<yellow>You declined the ride request.'
    tooFar: '<yellow>You must be within 5 blocks of each other.'
  preferences:
    optIn: '<green>Mounting is enabled for you.'
    optOut: '<yellow>Mounting is disabled for you.'
    disabledSelf: '<yellow>Mounting is disabled for you. Use /mountamate toggle to enable it.'
    disabledOther: '<yellow>That player has disabled mounting.'
    saveFailed: '<red>Could not save your mounting preference.'
  reload: '<green>MountAMate config reloaded.'
  version:
    line: '<aqua>MountAMate version: <white><version>'
  help:
    header: '<aqua>MountAMate Commands:'
    accept: '<gray>/mountamate accept</gray><dark_gray> - accepts a ride request</dark_gray>'
    deny: '<gray>/mountamate deny</gray><dark_gray> - declines a ride request</dark_gray>'
    toggle: '<gray>/mountamate toggle</gray><dark_gray> - turns mounting on or off for you</dark_gray>'
    version: '<gray>/mountamate version</gray><dark_gray> - shows the plugin version</dark_gray>'
    reload: '<gray>/mountamate reload</gray><dark_gray> - reloads the config</dark_gray>'
```

All messages understand MiniMessage syntax. In ride request prompts, keep `<accept>` and `<deny>` to display the clickable buttons. Use `acceptButton` and `denyButton` to customize their labels.

Set `sendMessagesToActionBar` to `true` to show player notifications in the action bar. Ride request prompts and command help appear in chat. The server console receives command replies as text.

Set `mountSound.enabled` to `false` for silent mounts. Use a namespaced sound key such as `minecraft:entity.experience_orb.pickup`, a non-negative volume and a pitch between `0.5` and `2.0`.

## WorldGuard

With WorldGuard 7.0.22 and WorldEdit 7.4.6 installed, MountAMate registers the `allow-mountamate` state flag. Mounting is denied by default. To allow it in a region, run `/rg flag <region> allow-mountamate allow`. The flag is checked at the location of the player who right-clicks, regardless of `clickerIsRider`.

Set `sendMessageOnWorldGuardDeny` to `false` to hide the denial message.

## Commands & permissions
| Command | Description | Recommended permission |
| --- | --- | --- |
| `/mountamate` | Shows available commands. | All players |
| `/mountamate accept` | Accepts the pending incoming ride request. | Both players need `mountamate.use` to mount |
| `/mountamate deny` | Declines the pending incoming ride request. | All players |
| `/mountamate toggle` | Toggles your personal mounting preference. | All players |
| `/mountamate version` | Displays the currently loaded plugin version. | `mountamate.admin` to run + optional `mountamate.version` for tab completion |
| `/mountamate reload` | Reloads `config.yml`. | `mountamate.admin` to run + optional `mountamate.reload` for tab completion |

## Support & contribution
Contributions, bug reports, and feature requests are welcome! Fork the repository, create a branch for your changes, and open a pull request.

Enjoy giving your players piggyback rides with MountAMate!

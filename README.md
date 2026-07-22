# MountAMate

MountAMate is a lightweight Paper plugin that lets players give each other piggyback rides. It is aimed at survival and event servers that want to add a playful social feature without dragging in unnecessary dependencies.

## Features
- **Right-click mounting:** Players with the required permission can right-click to pick someone up or be picked up depending on your configuration.
- **Safety net:** The plugin prevents passenger loops and checks whether the selected carrier is already busy.
- **Comfortable controls:** One sneak is all it takes for the carrier to drop their passenger.
- **Configurable messages:** Every message uses MiniMessage and can be customized—prefix included—in `config.yml`.
- **Quick admin feedback:** Querying the version and reloading the configuration are both one command away.

## Getting started
1. Download the latest release or build the plugin yourself (see below) and drop the resulting `MountAMate.jar` into the `plugins/` folder of your Paper server.
2. Restart the server. On first launch MountAMate generates a configuration file and registers the required events and commands.
3. Grant the `mountamate.use` permission to the players you want to allow mounting. They can now right-click other players to pick them up.
4. Carrier wants to dismount? Sneak and the passenger hops off safely.

## Configuration
The configuration is created on first start at `plugins/MountAMate/config.yml`. Default values:

```yaml
clickerIsRider: true          # true: the clicking player rides. false: the clicked player rides.
prefix: '<gold><bold>[MountAMate]</bold> <white>'
messages:
  noSelf: '<red>You can\'t carry yourself!'
  carrierBusy: '<yellow><carrier> is already carrying someone.'
  riderBusy: '<yellow><rider> is already carrying someone and can''t be mounted.'
  loop: '<red>That would create a passenger loop.'
  mountFail: '<red>Could not perform the mount.'
  mountSuccess:
    carrier: '<aqua><rider> is now on your shoulders! <gray>(Press Shift to dismount)</gray>'
    rider: '<green>You are now on <carrier>\'s shoulders! Press <white>Shift</white> to dismount.'
  eject:
    carrier: '<yellow>You have <rider> ejected.'
    rider: '<yellow><carrier> has ejected you.'
  reload: '<green>MountAMate config reloaded.'
  version:
    line: '<aqua>MountAMate version: <white><version>'
  help:
    header: '<aqua>MountAMate Commands:'
    version: '<gray>/mountamate version</gray><dark_gray> - shows the plugin version</dark_gray>'
    reload: '<gray>/mountamate reload</gray><dark_gray> - reloads the config</dark_gray>'
```

All messages understand MiniMessage syntax. Use `<carrier>` and `<rider>` placeholders to insert names dynamically.

## Commands & permissions
| Command | Description | Recommended permission |
| --- | --- | --- |
| `/mountamate` | Shows the help when no arguments are provided. | `mountamate.admin` |
| `/mountamate version` | Displays the currently loaded plugin version. | `mountamate.admin` to run + optional `mountamate.version` for tab completion |
| `/mountamate reload` | Reloads `config.yml`. | `mountamate.admin` to run + optional `mountamate.reload` for tab completion |

## Support & contribution
Contributions, bug reports, and feature requests are welcome! Fork the repository, create a branch for your changes, and open a pull request.

Enjoy giving your players piggyback rides with MountAMate!

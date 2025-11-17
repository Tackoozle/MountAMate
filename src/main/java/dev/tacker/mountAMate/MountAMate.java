package dev.tacker.mountAMate;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public final class MountAMate extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final Component armorStandName = Component.text("MountAMate_ArmorStand");

    @Override
    public void onEnable() {
        initConfig();

        Bukkit.getPluginManager().registerEvents(this, this);

        PluginCommand cmd = getCommand("mountamate");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }

        getLogger().info("MountAMate enabled.");
    }

    @Override
    public void onDisable() {
        getLogger().info("MountAMate disabled.");
    }

    private void initConfig() {
        getConfig().addDefault("clickerIsRider", true);
        getConfig().addDefault("prefix", "<gold><bold>[MountAMate]</bold> <white>");

        for (Msg m : Msg.values()) {
            getConfig().addDefault(m.path(), m.def());
        }

        getConfig().options().copyDefaults(true);
        saveConfig();
    }


    @EventHandler
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Player))
            return;
        if (!event.getHand().equals(EquipmentSlot.HAND))
            return;

        //ignore citizens
        if (event.getRightClicked().hasMetadata("NPC"))
            return;

        Player clicker = event.getPlayer();
        Player clicked = (Player) event.getRightClicked();

        if (!clicker.hasPermission("mountamate.use"))
            return;

        boolean clickerIsRider = getConfig().getBoolean("clickerIsRider");
        Player rider = clickerIsRider ? clicker : clicked;
        Player carrier = clickerIsRider ? clicked : clicker;

        if (rider.getUniqueId().equals(carrier.getUniqueId())) {
            rider.sendMessage(msg(Msg.NO_SELF));
            return;
        }

        /*if (rider.isInsideVehicle()) {
            rider.leaveVehicle();
        }*/

        if (!carrier.getPassengers().isEmpty()) {
            clicker.sendMessage(msg(Msg.CARRIER_BUSY, Placeholder.unparsed("carrier", carrier.getName())));
            return;
        }

        if (isInPassengerTree(rider, carrier)) {
            clicker.sendMessage(msg(Msg.LOOP));
            return;
        }

        ArmorStand armorStand = (ArmorStand) carrier.getWorld().spawnEntity(carrier.getLocation(), EntityType.ARMOR_STAND);
        //armorStand.setMarker(true);
        armorStand.setInvisible(false);
        armorStand.setInvulnerable(true);
        armorStand.setPersistent(false);
        armorStand.setCustomNameVisible(false);
        armorStand.setGravity(false);
        armorStand.getAttribute(Attribute.SCALE).setBaseValue(0.3);
        armorStand.customName(armorStandName);

        if (carrier.addPassenger(armorStand) && armorStand.addPassenger(rider)) {
            event.setCancelled(true);
            carrier.sendMessage(msg(Msg.MOUNT_SUCCESS_CARRIER, Placeholder.unparsed("rider", rider.getName())));
            rider.sendMessage(msg(Msg.MOUNT_SUCCESS_RIDER, Placeholder.unparsed("carrier", carrier.getName())));
        } else {
            armorStand.remove();
            clicker.sendMessage(msg(Msg.MOUNT_FAIL));
        }
    }

    @EventHandler
    public void onPlayerToggleSneak(PlayerToggleSneakEvent event) {
        /*Player player = event.getPlayer();
        if (!event.isSneaking())
            return;

        //player is rider
        Entity vehicle = player.getVehicle();
        if (vehicle instanceof ArmorStand ve && vehicle.customName() != null && vehicle.customName().equals(armorStandName)) {
            if (vehicle.getVehicle() instanceof Player carrier) {
                player.leaveVehicle();
                vehicle.remove();
                carrier.sendMessage(msg(Msg.EJECTED_CARRIER, Placeholder.unparsed("rider", player.getName())));
                player.sendMessage(msg(Msg.EJECTED_RIDER, Placeholder.unparsed("carrier", carrier.getName())));
            }
        }

        //player is carrier
        if (!player.getPassengers().isEmpty()) {
            if (player.getPassengers().getFirst() instanceof ArmorStand armorStand
                && armorStand.customName() != null && armorStand.customName().equals(armorStandName)) {
                if (armorStand.getPassengers().getFirst() != null && armorStand.getPassengers().getFirst() instanceof Player rider) {
                    player.sendMessage("ejected: " + rider.getName());
                    rider.sendMessage("ejected by: " + player.getName());
                    armorStand.remove();
                }
            }
        }*/
        Player player = event.getPlayer();
        if (!event.isSneaking())
            return;

        // ░░░ PLAYER ALS CARRIER ░░░
        if (!player.getPassengers().isEmpty()) {
            // Entferne Rider und ArmorStand
            for (Entity passenger : player.getPassengers()) {
                if (passenger instanceof ArmorStand && passenger.customName().equals(armorStandName)) {
                    for (Entity e : passenger.getPassengers()) {
                        if (e instanceof Player rider) {
                            rider.leaveVehicle();
                        }
                    }
                    passenger.remove();
                }
            }
            return;
        }

        // ░░░ PLAYER ALS RIDER ░░░
        Entity vehicle = player.getVehicle();
        if (vehicle instanceof ArmorStand && vehicle.customName().equals(armorStandName)) {
            Player carrier = (Player) vehicle.getVehicle(); // Der echte Carrier sitzt unter diesem Stand
            player.leaveVehicle();
            vehicle.remove();
        }
    }

    private boolean isInPassengerTree(Entity root, Entity target) {
        if (root == null)
            return false;
        for (Entity p : root.getPassengers()) {
            if (p.getUniqueId().equals(target.getUniqueId()))
                return true;
            if (isInPassengerTree(p, target))
                return true;
        }
        Entity vehicle = root.getVehicle();
        while (vehicle != null) {
            if (vehicle.getUniqueId().equals(target.getUniqueId()))
                return true;
            vehicle = vehicle.getVehicle();
        }
        return false;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (!sender.hasPermission("mountamate.admin"))
            return false;

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "version":
            case "v": {
                String version = getDescription().getVersion();
                sender.sendMessage(msg(Msg.VERSION_LINE, Placeholder.unparsed("version", version)));
                return true;
            }
            case "reload":
            case "rl": {
                reloadConfig();
                sender.sendMessage(msg(Msg.RELOAD));
                return true;
            }
            default:
                sendHelp(sender);
                return true;
        }
    }

    /* ===== Commands ===== */

    private void sendHelp(CommandSender s) {
        s.sendMessage(msg(Msg.HELP_HEADER));
        s.sendMessage(msg(Msg.HELP_VERSION));
        s.sendMessage(msg(Msg.HELP_RELOAD));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            String start = args[0].toLowerCase();
            if (sender.hasPermission("mountamate.version") && "version".startsWith(start))
                out.add("version");
            if (sender.hasPermission("mountamate.reload") && "reload".startsWith(start))
                out.add("reload");
        }
        return out;
    }

    /**
     * MiniMessage-Helper: Prefix + Text (aus Enum) + optionale Platzhalter
     */
    private Component msg(Msg key, TagResolver... resolvers) {
        String raw = getConfig().getString(key.path(), key.def());
        String prefix = getConfig().getString("prefix", "<gold><bold>[MountAMate]</bold> <white>");
        return miniMessage.deserialize(prefix + raw, TagResolver.resolver(resolvers));
    }

    public enum Msg {
        NO_SELF("messages.noSelf", "<red>You can't carry yourself!"),
        CARRIER_BUSY("messages.carrierBusy", "<yellow><carrier> is already carrying someone."),
        LOOP("messages.loop", "<red>That would create a passenger loop."),
        MOUNT_FAIL("messages.mountFail", "<red>Could not perform the mount."),
        MOUNT_SUCCESS_CARRIER("messages.mountSuccess.carrier", "<aqua><rider> is now on your shoulders! <gray>(Press Shift to dismount)</gray>"),
        MOUNT_SUCCESS_RIDER("messages.mountSuccess.rider", "<green>You are now on <carrier>'s shoulders! Press <white>Shift</white> to dismount."),
        EJECTED_CARRIER("messages.eject.carrier", "<yellow>You have <rider> ejected."),
        EJECTED_RIDER("messages.eject.rider", "<yellow><carrier> has ejected you."),
        RELOAD("messages.reload", "<green>MountAMate config reloaded."),
        VERSION_LINE("messages.version.line", "<aqua>MountAMate version: <white><version>"),
        HELP_HEADER("messages.help.header", "<aqua>MountAMate Commands:"),
        HELP_VERSION("messages.help.version", "<gray>/mountamate version</gray><dark_gray> - shows the plugin version</dark_gray>"),
        HELP_RELOAD("messages.help.reload", "<gray>/mountamate reload</gray><dark_gray> - reloads the config</dark_gray>"),
        ;


        private final String path;
        private final String def;

        Msg(String path, String def) {
            this.path = path;
            this.def = def;
        }

        public String path() {
            return path;
        }

        public String def() {
            return def;
        }
    }
}

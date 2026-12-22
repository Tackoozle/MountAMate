package dev.tacker.mountAMate;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.util.Location;
import com.sk89q.worldguard.LocalPlayer;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import com.sk89q.worldguard.protection.flags.Flag;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.flags.registry.FlagConflictException;
import com.sk89q.worldguard.protection.flags.registry.FlagRegistry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class MountAMate extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private static final long REQUEST_LIFETIME_TICKS = 15 * 20L;
    private static final double REQUEST_RANGE_SQUARED = 5 * 5;
    private static final String DEFAULT_MOUNT_SOUND = "minecraft:entity.experience_orb.pickup";

    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final Map<UUID, MountRequest> requests = new HashMap<>();
    private final YamlConfiguration playerPreferences = new YamlConfiguration();
    private File preferencesFile;
    private String mountSound;
    private float mountSoundVolume;
    private float mountSoundPitch;
    private boolean useWorldGuard;

    @Override
    public void onEnable() {
        initConfig();
        loadMountSound();
        preferencesFile = new File(getDataFolder(), "players.yml");
        if (preferencesFile.isFile()) {
            try {
                playerPreferences.load(preferencesFile);
            } catch (IOException | InvalidConfigurationException e) {
                throw new IllegalStateException("Could not load MountAMate player preferences", e);
            }
        }

        Bukkit.getPluginManager().registerEvents(this, this);

        PluginCommand cmd = getCommand("mountamate");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }


        getLogger().info("MountAMate enabled.");
    }

    @Override
    public void onLoad() {
        if (getServer().getPluginManager().getPlugin("WorldGuard") != null) {
            getLogger().info("Hooking into WorldGuard...");
            useWorldGuard = MountFlag.register(this);
        }
    }

    @Override
    public void onDisable() {
        requests.clear();
        getLogger().info("MountAMate disabled.");
    }

    private void initConfig() {
        getConfig().addDefault("clickerIsRider", true);
        getConfig().addDefault("requireConsent", false);
        getConfig().addDefault("mountSound.enabled", true);
        getConfig().addDefault("mountSound.key", DEFAULT_MOUNT_SOUND);
        getConfig().addDefault("mountSound.volume", 0.5);
        getConfig().addDefault("mountSound.pitch", 1.0);
        getConfig().addDefault("prefix", "<gold><bold>[MountAMate]</bold> <white>");
        getConfig().addDefault("sendMessagesToActionBar", false);
        getConfig().addDefault("sendMessageOnWorldGuardDeny", true);

        for (Msg m : Msg.values()) {
            getConfig().addDefault(m.path(), m.def());
        }

        getConfig().options().copyDefaults(true);
        saveConfig();
    }


    @EventHandler(ignoreCancelled = true)
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Player clicked))
            return;
        if (!event.getHand().equals(EquipmentSlot.HAND))
            return;

        if (clicked.hasMetadata("NPC"))
            return;

        Player clicker = event.getPlayer();
        if (!hasMountPermission(clicker, clicked) || !canMount(clicker, clicked, clicker))
            return;

        boolean clickerIsRider = getConfig().getBoolean("clickerIsRider", true);
        Player rider = clickerIsRider ? clicker : clicked;
        Player carrier = clickerIsRider ? clicked : clicker;
        if (!canCarry(rider, carrier, clicker))
            return;

        if (getConfig().getBoolean("requireConsent")) {
            if (areNearby(clicker, clicked)) {
                requestMount(clicker, clicked, clickerIsRider);
            } else {
                sendMessage(clicker, Msg.REQUEST_TOO_FAR);
            }
        } else if (mount(rider, carrier, clicker)) {
            event.setCancelled(true);
        }
    }

    private boolean hasMountPermission(Player first, Player second) {
        return first.hasPermission("mountamate.use") && second.hasPermission("mountamate.use");
    }

    private boolean canMount(Player clicker, Player clicked, Player feedback) {
        if (isOptedOut(clicker) || isOptedOut(clicked)) {
            sendMessage(feedback, isOptedOut(feedback) ? Msg.OPTED_OUT_SELF : Msg.OPTED_OUT_OTHER);
            return false;
        }
        if (useWorldGuard && !MountFlag.isAllowed(clicker)) {
            if (getConfig().getBoolean("sendMessageOnWorldGuardDeny", true))
                sendMessage(feedback, Msg.REGION_DENY);
            return false;
        }
        return true;
    }

    private boolean canCarry(Player rider, Player carrier, Player feedback) {
        if (rider.getUniqueId().equals(carrier.getUniqueId())) {
            sendMessage(feedback, Msg.NO_SELF);
            return false;
        }

        if (!carrier.getPassengers().isEmpty()) {
            sendMessage(feedback, Msg.CARRIER_BUSY, Placeholder.unparsed("carrier", carrier.getName()));
            return false;
        }

        if (!rider.getPassengers().isEmpty()) {
            sendMessage(feedback, Msg.RIDER_BUSY, Placeholder.unparsed("rider", rider.getName()));
            return false;
        }

        if (isInPassengerTree(rider, carrier)) {
            sendMessage(feedback, Msg.LOOP);
            return false;
        }
        return true;
    }

    private boolean mount(Player rider, Player carrier, Player feedback) {
        // Paper checks whether the mount is allowed before leaving the current vehicle.
        if (!carrier.addPassenger(rider)) {
            sendMessage(feedback, Msg.MOUNT_FAIL);
            return false;
        }
        if (mountSound != null) {
            rider.playSound(rider.getLocation(), mountSound, mountSoundVolume, mountSoundPitch);
            carrier.playSound(carrier.getLocation(), mountSound, mountSoundVolume, mountSoundPitch);
        }
        sendMessage(carrier, Msg.MOUNT_SUCCESS_CARRIER, Placeholder.unparsed("rider", rider.getName()));
        sendMessage(rider, Msg.MOUNT_SUCCESS_RIDER, Placeholder.unparsed("carrier", carrier.getName()));
        return true;
    }

    private void loadMountSound() {
        mountSound = null;
        if (!getConfig().getBoolean("mountSound.enabled", true))
            return;

        String configuredKey = getConfig().getString("mountSound.key", DEFAULT_MOUNT_SOUND);
        NamespacedKey key = NamespacedKey.fromString(configuredKey);
        double volume = getConfig().getDouble("mountSound.volume", 0.5);
        double pitch = getConfig().getDouble("mountSound.pitch", 1.0);
        if (key == null || !Double.isFinite(volume) || volume < 0 || volume > Float.MAX_VALUE
                || !Double.isFinite(pitch) || pitch < 0.5 || pitch > 2.0) {
            getLogger().warning("Invalid mountSound settings. Mount sounds are disabled until the settings are corrected.");
            return;
        }
        mountSound = key.toString();
        mountSoundVolume = (float) volume;
        mountSoundPitch = (float) pitch;
    }

    private boolean areNearby(Player first, Player second) {
        return first.getWorld().equals(second.getWorld())
                && first.getLocation().distanceSquared(second.getLocation()) <= REQUEST_RANGE_SQUARED;
    }

    private void requestMount(Player clicker, Player clicked, boolean clickerIsRider) {
        UUID recipient = clicked.getUniqueId();
        MountRequest request = new MountRequest(UUID.randomUUID(), clicker.getUniqueId(), clickerIsRider);
        if (requests.putIfAbsent(recipient, request) != null) {
            sendMessage(clicker, Msg.REQUEST_PENDING);
            return;
        }

        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (requests.remove(recipient, request)) {
                Player requester = Bukkit.getPlayer(request.requester());
                Player target = Bukkit.getPlayer(recipient);
                if (requester != null) sendMessage(requester, Msg.REQUEST_EXPIRED);
                if (target != null) sendMessage(target, Msg.REQUEST_EXPIRED);
            }
        }, REQUEST_LIFETIME_TICKS);

        Component accept = miniMessage.deserialize(messageText(Msg.ACCEPT_BUTTON))
                .clickEvent(ClickEvent.runCommand("/mountamate accept " + request.id()));
        Component deny = miniMessage.deserialize(messageText(Msg.DENY_BUTTON))
                .clickEvent(ClickEvent.runCommand("/mountamate deny " + request.id()));
        Msg prompt = clickerIsRider ? Msg.REQUEST_INCOMING_CARRIER : Msg.REQUEST_INCOMING_RIDER;
        clicked.sendMessage(msg(prompt, Placeholder.unparsed("requester", clicker.getName()),
                Placeholder.component("accept", accept), Placeholder.component("deny", deny)));
        sendMessage(clicker, Msg.REQUEST_SENT, Placeholder.unparsed("recipient", clicked.getName()));
    }

    private void respondToRequest(Player recipient, String[] args, boolean accept) {
        MountRequest request = requests.get(recipient.getUniqueId());
        if (request == null || args.length > 2 || (args.length == 2 && !request.id().toString().equals(args[1]))) {
            sendMessage(recipient, Msg.REQUEST_NONE);
            return;
        }
        requests.remove(recipient.getUniqueId());

        Player requester = Bukkit.getPlayer(request.requester());
        if (!accept) {
            sendMessage(recipient, Msg.REQUEST_DENIED_SELF);
            if (requester != null) sendMessage(requester, Msg.REQUEST_DENIED);
            return;
        }
        if (requester == null) {
            sendMessage(recipient, Msg.REQUEST_NONE);
            return;
        }
        if (!areNearby(requester, recipient)) {
            sendMessage(recipient, Msg.REQUEST_TOO_FAR);
            sendMessage(requester, Msg.REQUEST_TOO_FAR);
            return;
        }
        if (!hasMountPermission(requester, recipient)) {
            sendMessage(recipient, Msg.REQUEST_UNAVAILABLE);
            sendMessage(requester, Msg.REQUEST_UNAVAILABLE);
            return;
        }

        Player rider = request.clickerIsRider() ? requester : recipient;
        Player carrier = request.clickerIsRider() ? recipient : requester;
        if (canMount(requester, recipient, recipient) && canCarry(rider, carrier, recipient)) {
            mount(rider, carrier, recipient);
        }
    }

    private boolean isOptedOut(Player player) {
        return playerPreferences.getBoolean(player.getUniqueId().toString());
    }

    private void toggleOptOut(Player player) {
        String key = player.getUniqueId().toString();
        boolean wasOptedOut = isOptedOut(player);
        playerPreferences.set(key, wasOptedOut ? null : true);
        try {
            File temporary = new File(getDataFolder(), "players.yml.tmp");
            playerPreferences.save(temporary);
            Files.move(temporary.toPath(), preferencesFile.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            playerPreferences.set(key, wasOptedOut ? true : null);
            getLogger().warning("Could not save MountAMate player preferences: " + e.getMessage());
            sendMessage(player, Msg.PREFERENCE_FAILED);
            return;
        }
        if (!wasOptedOut) {
            removeRequestsFor(player.getUniqueId());
        }
        sendMessage(player, wasOptedOut ? Msg.OPT_IN : Msg.OPT_OUT);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        removeRequestsFor(event.getPlayer().getUniqueId());
    }

    private void removeRequestsFor(UUID player) {
        requests.remove(player);
        requests.values().removeIf(request -> request.requester().equals(player));
    }

    private record MountRequest(UUID id, UUID requester, boolean clickerIsRider) {}

    @EventHandler
    public void onPlayerToggleSneak(PlayerToggleSneakEvent event) {
        Player player = event.getPlayer();
        if (!event.isSneaking())
            return;

        if (player.getPassengers().isEmpty())
            return;

        Entity entity = player.getPassengers().getFirst();
        if (!(entity instanceof Player passenger))
            return;

        if (!passenger.isInsideVehicle())
            return;

        passenger.leaveVehicle();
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
        if (args.length == 0) {
            if (!(sender instanceof Player) && !sender.hasPermission("mountamate.admin"))
                return false;
            sendHelp(sender);
            return true;
        }

        String subcommand = args[0].toLowerCase(Locale.ROOT);
        if (sender instanceof Player player) {
            switch (subcommand) {
                case "toggle" -> {
                    toggleOptOut(player);
                    return true;
                }
                case "accept", "deny" -> {
                    respondToRequest(player, args, subcommand.equals("accept"));
                    return true;
                }
            }
        }

        if (!sender.hasPermission("mountamate.admin"))
            return false;

        switch (subcommand) {
            case "version":
            case "v": {
                String version = getDescription().getVersion();
                sendMessage(sender, Msg.VERSION_LINE, Placeholder.unparsed("version", version));
                return true;
            }
            case "reload":
            case "rl": {
                reloadConfig();
                loadMountSound();
                requests.clear();
                sendMessage(sender, Msg.RELOAD);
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
        if (s instanceof Player) {
            s.sendMessage(msg(Msg.HELP_ACCEPT));
            s.sendMessage(msg(Msg.HELP_DENY));
            s.sendMessage(msg(Msg.HELP_TOGGLE));
        }
        if (s.hasPermission("mountamate.admin")) {
            s.sendMessage(msg(Msg.HELP_VERSION));
            s.sendMessage(msg(Msg.HELP_RELOAD));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            String start = args[0].toLowerCase(Locale.ROOT);
            if (sender instanceof Player) {
                for (String subcommand : List.of("accept", "deny", "toggle")) {
                    if (subcommand.startsWith(start)) out.add(subcommand);
                }
            }
            if (sender.hasPermission("mountamate.version") && "version".startsWith(start))
                out.add("version");
            if (sender.hasPermission("mountamate.reload") && "reload".startsWith(start))
                out.add("reload");
        }
        return out;
    }

    private void sendMessage(CommandSender recipient, Msg key, TagResolver... resolvers) {
        Component message = msg(key, resolvers);
        if (recipient instanceof Player player && getConfig().getBoolean("sendMessagesToActionBar", false)) {
            player.sendActionBar(message);
        } else {
            recipient.sendMessage(message);
        }
    }

    /**
     * MiniMessage-Helper: Prefix + Text (aus Enum) + optionale Platzhalter
     */
    private Component msg(Msg key, TagResolver... resolvers) {
        String prefix = getConfig().getString("prefix", "<gold><bold>[MountAMate]</bold> <white>");
        return miniMessage.deserialize(prefix + messageText(key), TagResolver.resolver(resolvers));
    }

    private String messageText(Msg key) {
        return getConfig().getString(key.path(), key.def());
    }

    public enum Msg {
        NO_SELF("messages.noSelf", "<red>You can't carry yourself!"),
        CARRIER_BUSY("messages.carrierBusy", "<yellow><carrier> is already carrying someone."),
        RIDER_BUSY("messages.riderBusy", "<yellow><rider> is already carrying someone and can't be mounted."),
        LOOP("messages.loop", "<red>That would create a passenger loop."),
        MOUNT_FAIL("messages.mountFail", "<red>Could not perform the mount."),
        MOUNT_SUCCESS_CARRIER("messages.mountSuccess.carrier", "<aqua><rider> is now on your shoulders! <gray>(Press Shift to dismount)</gray>"),
        MOUNT_SUCCESS_RIDER("messages.mountSuccess.rider", "<green>You are now on <carrier>'s shoulders! Press <white>Shift</white> to dismount."),
        REGION_DENY("messages.regionDeny", "<red>You can't mount players in this region."),
        REQUEST_SENT("messages.request.sent", "<green>Ride request sent to <recipient>."),
        REQUEST_INCOMING_CARRIER("messages.request.incomingCarrier", "<aqua><requester> wants to ride on your shoulders. <accept> <deny>"),
        REQUEST_INCOMING_RIDER("messages.request.incomingRider", "<aqua><requester> wants to carry you. <accept> <deny>"),
        ACCEPT_BUTTON("messages.request.acceptButton", "<green>[Accept]"),
        DENY_BUTTON("messages.request.denyButton", "<red>[Decline]"),
        REQUEST_PENDING("messages.request.pending", "<yellow>That player already has a pending ride request."),
        REQUEST_EXPIRED("messages.request.expired", "<yellow>The ride request expired."),
        REQUEST_NONE("messages.request.none", "<yellow>That ride request is no longer available."),
        REQUEST_UNAVAILABLE("messages.request.unavailable", "<yellow>Both players need permission to mount."),
        REQUEST_DENIED("messages.request.denied", "<yellow>Your ride request was declined."),
        REQUEST_DENIED_SELF("messages.request.deniedSelf", "<yellow>You declined the ride request."),
        REQUEST_TOO_FAR("messages.request.tooFar", "<yellow>You must be within 5 blocks of each other."),
        OPT_IN("messages.preferences.optIn", "<green>Mounting is enabled for you."),
        OPT_OUT("messages.preferences.optOut", "<yellow>Mounting is disabled for you."),
        OPTED_OUT_SELF("messages.preferences.disabledSelf", "<yellow>Mounting is disabled for you. Use /mountamate toggle to enable it."),
        OPTED_OUT_OTHER("messages.preferences.disabledOther", "<yellow>That player has disabled mounting."),
        PREFERENCE_FAILED("messages.preferences.saveFailed", "<red>Could not save your mounting preference."),
        RELOAD("messages.reload", "<green>MountAMate config reloaded."),
        VERSION_LINE("messages.version.line", "<aqua>MountAMate version: <white><version>"),
        HELP_HEADER("messages.help.header", "<aqua>MountAMate Commands:"),
        HELP_ACCEPT("messages.help.accept", "<gray>/mountamate accept</gray><dark_gray> - accepts a ride request</dark_gray>"),
        HELP_DENY("messages.help.deny", "<gray>/mountamate deny</gray><dark_gray> - declines a ride request</dark_gray>"),
        HELP_TOGGLE("messages.help.toggle", "<gray>/mountamate toggle</gray><dark_gray> - turns mounting on or off for you</dark_gray>"),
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

    public static class MountFlag {

        public static StateFlag ALLOW_MOUNTAMATE;

        public static boolean register(JavaPlugin plugin) {
            FlagRegistry registry = WorldGuard.getInstance().getFlagRegistry();
            try {
                StateFlag flag = new StateFlag("allow-mountamate", false);
                registry.register(flag);
                ALLOW_MOUNTAMATE = flag;
                return true;
            } catch (FlagConflictException e) {
                // Already registered, e.g. left over from a previous /reload. Reuse the
                // existing flag instead of leaving ALLOW_MOUNTAMATE null.
                Flag<?> existing = registry.get("allow-mountamate");
                if (existing instanceof StateFlag stateFlag) {
                    ALLOW_MOUNTAMATE = stateFlag;
                    return true;
                }
                plugin.getLogger().warning("Could not register WorldGuard flag 'allow-mountamate': " + e.getMessage());
                return false;
            }
        }

        public static boolean isAllowed(Player player) {
            Location loc = BukkitAdapter.adapt(player.getLocation());
            LocalPlayer lp = WorldGuardPlugin.inst().wrapPlayer(player);
            return WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery().getApplicableRegions(loc).testState(lp, ALLOW_MOUNTAMATE);
        }
    }
}

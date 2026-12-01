package com.havoc.privatechest;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.DoubleChest;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PrivateChest extends JavaPlugin implements Listener {
    private final Map<String, UUID> claims = new HashMap<>();
    private final Map<String, Integer> claimSlots = new HashMap<>();
    private File dataFile;
    private File messagesFile;
    private YamlConfiguration messages;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists()) getDataFolder().mkdirs();
        saveResource("messages.yml", false);
        dataFile = new File(getDataFolder(), "data.yml");
        messagesFile = new File(getDataFolder(), "messages.yml");
        loadClaims();
        loadMessages();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("PrivateChest enabled. Loaded " + claims.size() + " claims.");
    }

    @Override
    public void onDisable() {
        saveClaims();
    }

    private void loadMessages() {
        messages = YamlConfiguration.loadConfiguration(messagesFile);
    }

    private void loadClaims() {
        claims.clear();
        claimSlots.clear();
        YamlConfiguration data = YamlConfiguration.loadConfiguration(dataFile);
        if (!data.isConfigurationSection("claims")) return;
        for (String key : data.getConfigurationSection("claims").getKeys(false)) {
            String owner = data.getString("claims." + key);
            if (owner != null) {
                try {
                    claims.put(key, UUID.fromString(owner));
                    claimSlots.put(key, data.getInt("slots." + key, 0));
                } catch (IllegalArgumentException ignored) {
                    getLogger().warning("Invalid owner UUID for chest key " + key);
                }
            }
        }
    }

    private void saveClaims() {
        YamlConfiguration data = new YamlConfiguration();
        for (Map.Entry<String, UUID> entry : claims.entrySet()) {
            data.set("claims." + entry.getKey(), entry.getValue().toString());
            data.set("slots." + entry.getKey(), claimSlots.getOrDefault(entry.getKey(), 0));
        }
        try {
            data.save(dataFile);
        } catch (IOException e) {
            getLogger().severe("Could not save data.yml: " + e.getMessage());
        }
    }

    private String color(String input) {
        return ChatColor.translateAlternateColorCodes('&', input == null ? "" : input);
    }

    private void msg(CommandSender sender, String key) {
        sender.sendMessage(color(messages.getString("prefix", "") +
                messages.getString(key, "&cMissing message: " + key)));
    }

    private String key(Location location) {
        return location.getWorld().getName() + "," + location.getBlockX() + "," +
                location.getBlockY() + "," + location.getBlockZ();
    }

    private Location targetedChest(Player player) {
        Block block = player.getTargetBlockExact(5);
        if (block == null || (block.getType() != Material.CHEST &&
                block.getType() != Material.TRAPPED_CHEST)) return null;
        return block.getLocation();
    }

    private int ownedCount(UUID owner) {
        int count = 0;
        for (UUID value : claims.values()) if (value.equals(owner)) count++;
        return count;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            msg(sender, "player-only");
            return true;
        }
        if (args.length == 0) {
            msg(player, "usage");
            return true;
        }

        if (args[0].equalsIgnoreCase("claim")) {
            if (args.length != 2) {
                msg(player, "usage");
                return true;
            }

            int slot;
            try {
                slot = Integer.parseInt(args[1]);
            } catch (NumberFormatException ex) {
                msg(player, "slot-invalid");
                return true;
            }

            if (slot < 1 || slot > 2) {
                msg(player, "slot-invalid");
                return true;
            }

            Location target = targetedChest(player);
            if (target == null) {
                msg(player, "look-at-chest");
                return true;
            }

            String targetKey = key(target);
            if (claims.containsKey(targetKey)) {
                msg(player, "already-claimed");
                return true;
            }

            if (ownedCount(player.getUniqueId()) >= 2) {
                msg(player, "slot-limit");
                return true;
            }

            for (Map.Entry<String, UUID> entry : claims.entrySet()) {
                if (entry.getValue().equals(player.getUniqueId()) &&
                        claimSlots.getOrDefault(entry.getKey(), 0) == slot) {
                    msg(player, "slot-taken");
                    return true;
                }
            }

            claims.put(targetKey, player.getUniqueId());
            claimSlots.put(targetKey, slot);
            saveClaims();

            player.sendMessage(color(messages.getString("prefix", "") +
                    messages.getString("claimed", "&aClaimed slot %slot%.")
                            .replace("%slot%", String.valueOf(slot))));
            return true;
        }

        if (args[0].equalsIgnoreCase("delete")) {
            Location target = targetedChest(player);
            if (target == null) {
                msg(player, "look-at-chest");
                return true;
            }

            String targetKey = key(target);
            UUID owner = claims.get(targetKey);
            if (owner == null) {
                msg(player, "not-claimed");
                return true;
            }
            if (!owner.equals(player.getUniqueId())) {
                msg(player, "not-owner");
                return true;
            }

            claims.remove(targetKey);
            claimSlots.remove(targetKey);
            saveClaims();
            msg(player, "deleted");
            return true;
        }

        msg(player, "usage");
        return true;
    }

    private UUID ownerOf(Location location) {
        if (location == null || location.getWorld() == null) return null;
        return claims.get(key(location));
    }

    private Location locationOfHolder(InventoryHolder holder) {
        if (holder instanceof BlockState state) return state.getLocation();

        if (holder instanceof DoubleChest doubleChest) {
            InventoryHolder left = doubleChest.getLeftSide();
            InventoryHolder right = doubleChest.getRightSide();
            Location leftLocation = left instanceof BlockState state ? state.getLocation() : null;
            Location rightLocation = right instanceof BlockState state ? state.getLocation() : null;

            if (leftLocation != null && ownerOf(leftLocation) != null) return leftLocation;
            if (rightLocation != null && ownerOf(rightLocation) != null) return rightLocation;
        }
        return null;
    }

    // Only inventories whose chest location is actually registered as private are protected.
    // Public chests are therefore not treated as private by hopper protection.
    private boolean isProtectedInventory(Inventory inventory) {
        if (inventory == null || inventory.getHolder() == null) {
            return false;
        }

        Location location = locationOfHolder(inventory.getHolder());
        return location != null && ownerOf(location) != null;
    }

    @EventHandler
    public void onOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;

        Location chestLocation = locationOfHolder(event.getInventory().getHolder());
        if (chestLocation == null) return;

        UUID owner = ownerOf(chestLocation);
        if (owner != null && !owner.equals(player.getUniqueId())) {
            event.setCancelled(true);
            msg(player, "protected");
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        Location location = event.getBlock().getLocation();
        UUID owner = ownerOf(location);
        if (owner == null) return;

        if (!owner.equals(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            msg(event.getPlayer(), "chest-broken");
            return;
        }

        claims.remove(key(location));
        claimSlots.remove(key(location));
        saveClaims();
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null) return;

        UUID owner = ownerOf(event.getClickedBlock().getLocation());
        if (owner != null && !owner.equals(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            msg(event.getPlayer(), "protected");
        }
    }

    @EventHandler
    public void onHopperMove(InventoryMoveItemEvent event) {
        if (isProtectedInventory(event.getSource()) ||
                isProtectedInventory(event.getDestination())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onExplosion(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> ownerOf(block.getLocation()) != null);
    }
}

package dev.afkmarket;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Gives selection wands and stores each player's two selected corners. */
public class WandManager implements Listener {
    private final NamespacedKey key;
    private final Map<UUID, Location> pos1 = new HashMap<>();
    private final Map<UUID, Location> pos2 = new HashMap<>();

    public WandManager(JavaPlugin plugin) {
        this.key = new NamespacedKey(plugin, "wand");
    }

    public void give(Player p, String type, String displayName) {
        ItemStack item = new ItemStack(Material.GOLDEN_AXE);
        ItemMeta m = item.getItemMeta();
        m.setDisplayName(displayName);
        m.setLore(List.of(ChatColor.GRAY + "Left click a block: position 1",
                ChatColor.GRAY + "Right click a block: position 2"));
        m.getPersistentDataContainer().set(key, PersistentDataType.STRING, type);
        item.setItemMeta(m);
        p.getInventory().addItem(item);
    }

    /** Returns the player's selection, or null if incomplete / in different worlds. */
    public Region getSelection(Player p) {
        Location a = pos1.get(p.getUniqueId());
        Location b = pos2.get(p.getUniqueId());
        if (a == null || b == null || !a.getWorld().equals(b.getWorld())) return null;
        return new Region(a, b);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action act = e.getAction();
        if (act != Action.LEFT_CLICK_BLOCK && act != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = e.getItem();
        if (item == null || !item.hasItemMeta()) return;
        if (!item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.STRING)) return;

        e.setCancelled(true);
        Player p = e.getPlayer();
        Location loc = e.getClickedBlock().getLocation();
        String where = loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ();
        if (act == Action.LEFT_CLICK_BLOCK) {
            pos1.put(p.getUniqueId(), loc);
            p.sendMessage(ChatColor.GREEN + "Position 1 set to " + where);
        } else {
            pos2.put(p.getUniqueId(), loc);
            p.sendMessage(ChatColor.GREEN + "Position 2 set to " + where);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        pos1.remove(e.getPlayer().getUniqueId());
        pos2.remove(e.getPlayer().getUniqueId());
    }
}

package dev.afkmarket;

import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public class BlackMarketManager implements CommandExecutor, TabCompleter, Listener {
    /**
     * Trade editor layout (54 slots), 2 trades per row, 12 trades total:
     *   slots 0,1,2 = trade A: [cost 1][cost 2 (optional)][result]
     *   slots 4,5,6 = trade B: [cost 1][cost 2 (optional)][result]
     *   slots 3,7,8 = divider panes
     */
    private static final int TRADES = 12;

    private static class EditorHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    private final AfkMarketPlugin plugin;
    private final NamespacedKey tag;
    private final Random random = new Random();
    private Region region;
    private UUID current;
    private BukkitTask despawnTask;

    public BlackMarketManager(AfkMarketPlugin plugin) {
        this.plugin = plugin;
        this.tag = new NamespacedKey(plugin, "blackmarket");
        this.region = Region.load(plugin.getConfig().getConfigurationSection("blackmarket.region"));
    }

    // ---------------------------------------------------------------- spawning

    public void start() {
        long interval = Math.max(1, plugin.getConfig().getLong("blackmarket.interval-minutes", 60)) * 60L * 20L;
        Bukkit.getScheduler().runTaskTimer(plugin, this::spawn, interval, interval);
    }

    public boolean spawn() {
        if (region == null) return false;
        World w = Bukkit.getWorld(region.world);
        if (w == null) return false;
        despawn(false);

        Location loc = null;
        for (int i = 0; i < 40 && loc == null; i++) {
            int x = randBetween(region.minX, region.maxX);
            int z = randBetween(region.minZ, region.maxZ);
            int y = w.getHighestBlockYAt(x, z);
            Material m = w.getBlockAt(x, y, z).getType();
            if (m.isSolid() && !m.isAir() && w.getBlockAt(x, y + 1, z).isPassable()) {
                loc = new Location(w, x + 0.5, y + 1, z + 0.5);
            }
        }
        if (loc == null) return false;

        FileConfigHelper cfg = new FileConfigHelper();
        Villager v = w.spawn(loc, Villager.class, vil -> {
            vil.setCustomName(ChatColor.translateAlternateColorCodes('&', cfg.name()));
            vil.setCustomNameVisible(true);
            vil.setProfession(cfg.profession());
            vil.setVillagerLevel(5);
            vil.setVillagerExperience(1);
            vil.setInvulnerable(true);
            vil.setPersistent(true);
            vil.setRemoveWhenFarAway(false);
            vil.getPersistentDataContainer().set(tag, PersistentDataType.BYTE, (byte) 1);
            vil.setRecipes(buildRecipes());
        });
        current = v.getUniqueId();

        long ticks = Math.max(1, plugin.getConfig().getLong("blackmarket.duration-minutes", 15)) * 60L * 20L;
        despawnTask = Bukkit.getScheduler().runTaskLater(plugin, () -> despawn(true), ticks);

        if (plugin.getConfig().getBoolean("blackmarket.broadcast", true)) {
            Bukkit.broadcastMessage(ChatColor.GOLD + "[Black Market] " + ChatColor.YELLOW
                    + "The dealer has appeared! Gone in " + plugin.getConfig().getInt("blackmarket.duration-minutes", 15) + " minutes.");
        }
        return true;
    }

    public void despawn(boolean announce) {
        if (despawnTask != null) { despawnTask.cancel(); despawnTask = null; }
        if (current == null) return;
        Entity e = Bukkit.getEntity(current);
        if (e != null) e.remove();
        current = null;
        if (announce && plugin.getConfig().getBoolean("blackmarket.broadcast", true)) {
            Bukkit.broadcastMessage(ChatColor.GOLD + "[Black Market] " + ChatColor.YELLOW + "The dealer has vanished.");
        }
    }

    private int randBetween(int a, int b) { return a + random.nextInt(b - a + 1); }

    /** Cleans up leftover dealers (e.g. after a restart or when a chunk loads late). */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) {
            if (en.getPersistentDataContainer().has(tag, PersistentDataType.BYTE) && !en.getUniqueId().equals(current)) {
                Bukkit.getScheduler().runTask(plugin, en::remove);
            }
        }
    }

    // ------------------------------------------------------------------ trades

    private List<MerchantRecipe> buildRecipes() {
        List<MerchantRecipe> list = new ArrayList<>();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("blackmarket.trades");
        if (sec == null) return list;
        int maxUses = Math.max(1, plugin.getConfig().getInt("blackmarket.max-uses", 5));
        for (String k : sec.getKeys(false)) {
            ItemStack c1 = sec.getItemStack(k + ".cost1");
            ItemStack c2 = sec.getItemStack(k + ".cost2");
            ItemStack res = sec.getItemStack(k + ".result");
            if (c1 == null || res == null) continue;
            MerchantRecipe r = new MerchantRecipe(res, 0, maxUses, false);
            r.addIngredient(c1);
            if (c2 != null) r.addIngredient(c2);
            r.setIgnoreDiscounts(true);
            list.add(r);
        }
        return list;
    }

    private void openEditor(Player p) {
        Inventory inv = Bukkit.createInventory(new EditorHolder(), 54, ChatColor.DARK_GRAY + "Black Market Trades");
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta pm = pane.getItemMeta();
        pm.setDisplayName(" ");
        pane.setItemMeta(pm);
        for (int row = 0; row < 6; row++) { inv.setItem(row * 9 + 3, pane); inv.setItem(row * 9 + 7, pane); inv.setItem(row * 9 + 8, pane); }

        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("blackmarket.trades");
        if (sec != null) {
            int t = 0;
            for (String k : sec.getKeys(false)) {
                if (t >= TRADES) break;
                int base = baseSlot(t++);
                inv.setItem(base, sec.getItemStack(k + ".cost1"));
                inv.setItem(base + 1, sec.getItemStack(k + ".cost2"));
                inv.setItem(base + 2, sec.getItemStack(k + ".result"));
            }
        }
        p.openInventory(inv);
        p.sendMessage(ChatColor.GOLD + "Each trade = [cost 1][cost 2 optional][result]. Close the menu to save. "
                + ChatColor.GRAY + "(Use creative mode - items placed here are consumed.)");
    }

    private int baseSlot(int trade) { return (trade / 2) * 9 + (trade % 2) * 4; }

    private boolean isDivider(int slot) { int c = slot % 9; return c == 3 || c == 7 || c == 8; }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof EditorHolder)) return;
        if (e.getClickedInventory() == e.getInventory() && isDivider(e.getSlot())) e.setCancelled(true);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getInventory().getHolder() instanceof EditorHolder)) return;
        for (int s : e.getRawSlots()) if (s < 54 && isDivider(s)) { e.setCancelled(true); return; }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof EditorHolder)) return;
        Inventory inv = e.getInventory();
        plugin.getConfig().set("blackmarket.trades", null);
        int saved = 0;
        for (int t = 0; t < TRADES; t++) {
            int base = baseSlot(t);
            ItemStack c1 = inv.getItem(base), c2 = inv.getItem(base + 1), res = inv.getItem(base + 2);
            if (c1 == null || c1.getType().isAir() || res == null || res.getType().isAir()) continue;
            String path = "blackmarket.trades." + saved++;
            plugin.getConfig().set(path + ".cost1", c1.clone());
            plugin.getConfig().set(path + ".cost2", (c2 == null || c2.getType().isAir()) ? null : c2.clone());
            plugin.getConfig().set(path + ".result", res.clone());
        }
        plugin.saveConfig();
        e.getPlayer().sendMessage(ChatColor.GREEN + "Saved " + saved + " trade(s). Applies to the next dealer that spawns (/blackmarket spawn).");
    }

    // ---------------------------------------------------------------- commands

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        if (args.length == 0) { p.sendMessage(ChatColor.YELLOW + "/blackmarket <wand|setarea|spawn|despawn|trades|info>"); return true; }
        switch (args[0].toLowerCase()) {
            case "wand" -> {
                plugin.getWands().give(p, "blackmarket", ChatColor.GOLD + "Black Market Wand");
                p.sendMessage(ChatColor.GREEN + "Select two corners, then run /blackmarket setarea.");
            }
            case "setarea" -> {
                Region sel = plugin.getWands().getSelection(p);
                if (sel == null) { p.sendMessage(ChatColor.RED + "Select both corners with the wand first (same world)."); return true; }
                region = sel;
                region.save(plugin.getConfig().createSection("blackmarket.region"));
                plugin.saveConfig();
                p.sendMessage(ChatColor.GREEN + "Black Market area saved.");
            }
            case "spawn" -> p.sendMessage(spawn() ? ChatColor.GREEN + "Dealer spawned."
                    : ChatColor.RED + "Couldn't spawn - set an area first or the area has no valid ground.");
            case "despawn" -> { despawn(true); p.sendMessage(ChatColor.GREEN + "Dealer removed."); }
            case "trades" -> openEditor(p);
            case "info" -> p.sendMessage(ChatColor.GOLD + "Area: " + (region == null ? "not set" :
                    region.world + " " + region.minX + "," + region.minZ + " -> " + region.maxX + "," + region.maxZ)
                    + "  Active: " + (current != null));
            default -> p.sendMessage(ChatColor.YELLOW + "/blackmarket <wand|setarea|spawn|despawn|trades|info>");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        return a.length == 1 ? List.of("wand", "setarea", "spawn", "despawn", "trades", "info") : List.of();
    }

    // ------------------------------------------------------------ config helper

    private class FileConfigHelper {
        String name() { return plugin.getConfig().getString("blackmarket.name", "&6Black Market Dealer"); }

        Villager.Profession profession() {
            String id = plugin.getConfig().getString("blackmarket.profession", "cleric").toLowerCase();
            Villager.Profession pr = Registry.VILLAGER_PROFESSION.get(NamespacedKey.minecraft(id));
            return pr != null ? pr : Villager.Profession.CLERIC;
        }
    }
}

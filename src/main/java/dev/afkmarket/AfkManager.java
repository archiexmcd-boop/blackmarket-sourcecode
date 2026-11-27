package dev.afkmarket;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class AfkManager implements CommandExecutor, TabCompleter {
    private final AfkMarketPlugin plugin;
    private Region region;
    private final Map<UUID, Integer> remaining = new HashMap<>();

    public AfkManager(AfkMarketPlugin plugin) {
        this.plugin = plugin;
        this.region = Region.load(plugin.getConfig().getConfigurationSection("afk.region"));
    }

    private int time() { return Math.max(1, plugin.getConfig().getInt("afk.time", 60)); }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                UUID id = p.getUniqueId();
                if (region == null || !region.contains(p.getLocation())) {
                    remaining.remove(id);
                    continue;
                }
                int left = remaining.getOrDefault(id, time());
                p.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(
                        ChatColor.AQUA + "\u231A " + ChatColor.GRAY + "AFK REWARD: " + ChatColor.AQUA + left + "s"));
                if (left <= 0) {
                    reward(p);
                    remaining.put(id, time());
                } else {
                    remaining.put(id, left - 1);
                }
            }
        }, 20L, 20L);
    }

    private void reward(Player p) {
        FileConfiguration cfg = plugin.getConfig();
        if ("item".equalsIgnoreCase(cfg.getString("afk.reward.type", "command"))) {
            ItemStack it = cfg.getItemStack("afk.reward.item");
            if (it != null) {
                p.getInventory().addItem(it.clone()).values()
                        .forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
            }
        } else {
            String cmd = cfg.getString("afk.reward.command", "").replace("%player%", p.getName());
            if (!cmd.isBlank()) Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
        }
        p.sendMessage(ChatColor.GREEN + "You received your AFK reward!");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        if (args.length == 0) {
            p.sendMessage(ChatColor.YELLOW + "/afk <wand|setarea|setreward|settime|info>");
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "wand" -> {
                plugin.getWands().give(p, "afk", ChatColor.AQUA + "AFK Area Wand");
                p.sendMessage(ChatColor.GREEN + "Select two corners, then run /afk setarea.");
            }
            case "setarea" -> {
                Region sel = plugin.getWands().getSelection(p);
                if (sel == null) { p.sendMessage(ChatColor.RED + "Select both corners with the wand first (same world)."); return true; }
                region = sel;
                region.save(plugin.getConfig().createSection("afk.region"));
                plugin.saveConfig();
                remaining.clear();
                p.sendMessage(ChatColor.GREEN + "AFK area saved.");
            }
            case "setreward" -> {
                FileConfiguration cfg = plugin.getConfig();
                if (args.length >= 2 && args[1].equalsIgnoreCase("command")) {
                    if (args.length < 3) { p.sendMessage(ChatColor.RED + "/afk setreward command <command> (use %player%)"); return true; }
                    cfg.set("afk.reward.type", "command");
                    cfg.set("afk.reward.command", String.join(" ", Arrays.copyOfRange(args, 2, args.length)));
                    p.sendMessage(ChatColor.GREEN + "Reward set to a command.");
                } else {
                    ItemStack hand = p.getInventory().getItemInMainHand();
                    if (hand.getType().isAir()) {
                        p.sendMessage(ChatColor.RED + "Hold the reward item (whole stack is given), or use /afk setreward command <cmd>.");
                        return true;
                    }
                    cfg.set("afk.reward.type", "item");
                    cfg.set("afk.reward.item", hand.clone());
                    p.sendMessage(ChatColor.GREEN + "Reward set to " + hand.getAmount() + "x " + hand.getType());
                }
                plugin.saveConfig();
            }
            case "settime" -> {
                if (args.length < 2) { p.sendMessage(ChatColor.RED + "/afk settime <seconds>"); return true; }
                try {
                    int s = Integer.parseInt(args[1]);
                    if (s < 1) throw new NumberFormatException();
                    plugin.getConfig().set("afk.time", s);
                    plugin.saveConfig();
                    remaining.clear();
                    p.sendMessage(ChatColor.GREEN + "AFK time set to " + s + "s.");
                } catch (NumberFormatException ex) {
                    p.sendMessage(ChatColor.RED + "Enter a whole number of seconds.");
                }
            }
            case "info" -> {
                p.sendMessage(ChatColor.AQUA + "Area: " + (region == null ? "not set" :
                        region.world + " " + region.minX + "," + region.minY + "," + region.minZ + " -> " + region.maxX + "," + region.maxY + "," + region.maxZ));
                p.sendMessage(ChatColor.AQUA + "Time: " + time() + "s  Reward: " + plugin.getConfig().getString("afk.reward.type"));
            }
            default -> p.sendMessage(ChatColor.YELLOW + "/afk <wand|setarea|setreward|settime|info>");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        if (a.length == 1) return List.of("wand", "setarea", "setreward", "settime", "info");
        if (a.length == 2 && a[0].equalsIgnoreCase("setreward")) return List.of("command");
        return List.of();
    }
}

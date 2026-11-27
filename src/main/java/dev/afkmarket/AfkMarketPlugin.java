package dev.afkmarket;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

public class AfkMarketPlugin extends JavaPlugin {
    private WandManager wands;
    private AfkManager afk;
    private BlackMarketManager market;
    private TabManager tab;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        wands = new WandManager(this);
        afk = new AfkManager(this);
        market = new BlackMarketManager(this);
        tab = new TabManager(this);

        getServer().getPluginManager().registerEvents(wands, this);
        getServer().getPluginManager().registerEvents(market, this);
        getServer().getPluginManager().registerEvents(new ChatCooldownManager(this), this);
        getServer().getPluginManager().registerEvents(new ChatManager(this), this);

        getCommand("afk").setExecutor(afk);
        getCommand("afk").setTabCompleter(afk);
        getCommand("blackmarket").setExecutor(market);
        getCommand("blackmarket").setTabCompleter(market);

        afk.start();
        market.start();
        tab.start();
    }

    @Override
    public void onDisable() {
        if (market != null) market.despawn(false);
    }

    public WandManager getWands() { return wands; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (cmd.getName().equalsIgnoreCase("afkmarket") && args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            sender.sendMessage(ChatColor.GREEN + "AfkMarket config reloaded (chat, cooldown, tab). Area/reward changes need no reload.");
            return true;
        }
        sender.sendMessage(ChatColor.YELLOW + "/afkmarket reload");
        return true;
    }
}

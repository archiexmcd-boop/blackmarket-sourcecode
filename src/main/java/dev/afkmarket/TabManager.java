package dev.afkmarket;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

/** Hearts + ping in the tab list, and hearts under nametags. */
public class TabManager {
    private final AfkMarketPlugin plugin;

    public TabManager(AfkMarketPlugin plugin) { this.plugin = plugin; }

    public void start() {
        if (!plugin.getConfig().getBoolean("tab.enabled", true)) return;

        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        Objective o = sb.getObjective("am_hearts");
        if (o == null) o = sb.registerNewObjective("am_hearts", Criteria.HEALTH, ChatColor.RED + "\u2764");
        o.setDisplaySlot(DisplaySlot.BELOW_NAME);

        long ticks = Math.max(5, plugin.getConfig().getLong("tab.update-ticks", 20));
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                int hp = (int) Math.ceil(p.getHealth());
                int ping = p.getPing();
                ChatColor pc = ping < 80 ? ChatColor.GREEN : ping < 150 ? ChatColor.YELLOW : ChatColor.RED;
                String shown = plugin.getConfig().getBoolean("tab.use-nicknames", true)
                        ? LegacyComponentSerializer.legacySection().serialize(p.displayName()) : p.getName();
                p.setPlayerListName(ChatColor.WHITE + shown + " "
                        + ChatColor.RED + hp + "\u2764 " + ChatColor.DARK_GRAY + "\u00B7 " + pc + ping + "ms");
            }
        }, 20L, ticks);
    }
}

package dev.afkmarket;

import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Blocks messages sent faster than the configured cooldown. */
public class ChatCooldownManager implements Listener {
    private final AfkMarketPlugin plugin;
    private final Map<UUID, Long> lastChat = new ConcurrentHashMap<>();

    public ChatCooldownManager(AfkMarketPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        if (!plugin.getConfig().getBoolean("chat-cooldown.enabled", true)) return;
        Player p = e.getPlayer();
        if (p.hasPermission("afkmarket.chat.bypass")) return;

        long cooldownMs = (long) (plugin.getConfig().getDouble("chat-cooldown.seconds", 1.5) * 1000);
        long now = System.currentTimeMillis();
        long last = lastChat.getOrDefault(p.getUniqueId(), 0L);
        long left = cooldownMs - (now - last);

        if (left > 0) {
            e.setCancelled(true);
            p.sendMessage(ChatColor.YELLOW + "\u26A1 " + ChatColor.GRAY + "Please wait "
                    + ChatColor.RED + String.format("%.2fs", left / 1000.0)
                    + ChatColor.GRAY + " to chat again!");
        } else {
            lastChat.put(p.getUniqueId(), now);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { lastChat.remove(e.getPlayer().getUniqueId()); }
}

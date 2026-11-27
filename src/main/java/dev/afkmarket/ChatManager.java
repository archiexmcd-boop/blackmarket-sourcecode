package dev.afkmarket;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.ArrayList;
import java.util.List;

/** Premium chat formatting: LuckPerms prefix/suffix, nicknames, rank colours, hover card, click-to-message. */
public class ChatManager implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final LegacyComponentSerializer LEGACY =
            LegacyComponentSerializer.builder().character('&').hexColors().build();

    private final AfkMarketPlugin plugin;
    private LuckPermsHook lp;

    public ChatManager(AfkMarketPlugin plugin) {
        this.plugin = plugin;
        if (Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            LuckPermsHook hook = new LuckPermsHook();
            if (hook.isAvailable()) {
                this.lp = hook;
                plugin.getLogger().info("LuckPerms found - chat will use ranks, prefixes and suffixes.");
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        if (!plugin.getConfig().getBoolean("chat.enabled", true)) return;
        e.renderer(ChatRenderer.viewerUnaware((source, displayName, message) -> render(source, displayName, message)));
    }

    private Component render(Player p, Component displayName, Component message) {
        var cfg = plugin.getConfig();

        String prefix = lp != null ? lp.prefix(p) : "";
        String suffix = lp != null ? lp.suffix(p) : "";
        String group = lp != null ? lp.group(p) : "Member";
        String nameMeta = lp != null ? lp.metaValue(p, "name-color") : null;
        String chatMeta = lp != null ? lp.metaValue(p, "chat-color") : null;

        // Keep a space between prefix / name / suffix even if the rank's prefix or suffix has none
        if (!prefix.isEmpty() && !prefix.endsWith(" ")) prefix += " ";
        if (!suffix.isEmpty() && !suffix.startsWith(" ")) suffix = " " + suffix;

        TextColor nameColor = color(nameMeta != null ? nameMeta : cfg.getString("chat.default-name-color"), NamedTextColor.WHITE);
        TextColor msgColor = color(chatMeta != null ? chatMeta : cfg.getString("chat.default-message-color"), NamedTextColor.GRAY);

        // Nickname support: nick plugins (EssentialsX, CMI, etc.) set the player's display name
        Component shown = cfg.getBoolean("chat.use-nicknames", true) ? displayName : Component.text(p.getName());
        String shownPlain = PlainTextComponentSerializer.plainText().serialize(shown);
        boolean nicked = !shownPlain.equals(p.getName());

        // Hover card
        List<Component> lines = new ArrayList<>();
        boolean first = true;
        for (String line : cfg.getStringList("chat.hover")) {
            lines.add(MM.deserialize(line,
                    Placeholder.unparsed("player", shownPlain),
                    Placeholder.unparsed("group", group),
                    Placeholder.unparsed("ping", String.valueOf(p.getPing())),
                    Placeholder.unparsed("hearts", String.valueOf((int) Math.ceil(p.getHealth())))));
            if (first && nicked) {
                lines.add(MM.deserialize("<dark_gray>\u258F</dark_gray> <gray>Real name: <white><real>",
                        Placeholder.unparsed("real", p.getName())));
            }
            first = false;
        }
        Component name = shown.colorIfAbsent(nameColor)
                .hoverEvent(HoverEvent.showText(Component.join(JoinConfiguration.newlines(), lines)))
                .clickEvent(ClickEvent.suggestCommand(cfg.getString("chat.click-command", "/msg <player> ").replace("<player>", p.getName())));

        // Message: players with afkmarket.chat.color may use &c / &#rrggbb codes
        Component msg = message;
        if (p.hasPermission("afkmarket.chat.color")) {
            msg = LEGACY.deserialize(PlainTextComponentSerializer.plainText().serialize(message));
        }
        msg = msg.colorIfAbsent(msgColor);

        return MM.deserialize(cfg.getString("chat.format", "<prefix><name><suffix> <dark_gray>\u00BB</dark_gray> <message>"),
                Placeholder.component("prefix", legacy(prefix)),
                Placeholder.component("name", name),
                Placeholder.component("suffix", legacy(suffix)),
                Placeholder.component("message", msg));
    }

    private Component legacy(String s) { return LEGACY.deserialize(s.replace('\u00A7', '&')); }

    private TextColor color(String s, TextColor fallback) {
        if (s == null || s.isBlank()) return fallback;
        TextColor named = NamedTextColor.NAMES.value(s.toLowerCase());
        if (named != null) return named;
        TextColor hex = TextColor.fromHexString(s.startsWith("#") ? s : "#" + s);
        return hex != null ? hex : fallback;
    }
}

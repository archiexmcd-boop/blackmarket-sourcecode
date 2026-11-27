package dev.afkmarket;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.cacheddata.CachedMetaData;
import net.luckperms.api.model.user.User;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Only loaded when LuckPerms is installed. */
public class LuckPermsHook {
    private final LuckPerms lp;

    public LuckPermsHook() { this.lp = Bukkit.getServicesManager().load(LuckPerms.class); }

    public boolean isAvailable() { return lp != null; }

    private CachedMetaData meta(Player p) { return lp.getPlayerAdapter(Player.class).getMetaData(p); }

    public String prefix(Player p) { String s = meta(p).getPrefix(); return s == null ? "" : s; }

    public String suffix(Player p) { String s = meta(p).getSuffix(); return s == null ? "" : s; }

    public String metaValue(Player p, String key) { return meta(p).getMetaValue(key); }

    public String group(Player p) {
        User u = lp.getPlayerAdapter(Player.class).getUser(p);
        String g = u.getPrimaryGroup();
        return g.isEmpty() ? g : Character.toUpperCase(g.charAt(0)) + g.substring(1);
    }
}

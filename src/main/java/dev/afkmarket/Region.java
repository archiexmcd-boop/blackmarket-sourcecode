package dev.afkmarket;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;

public class Region {
    public final String world;
    public final int minX, minY, minZ, maxX, maxY, maxZ;

    public Region(Location a, Location b) {
        this(a.getWorld().getName(),
                Math.min(a.getBlockX(), b.getBlockX()), Math.min(a.getBlockY(), b.getBlockY()), Math.min(a.getBlockZ(), b.getBlockZ()),
                Math.max(a.getBlockX(), b.getBlockX()), Math.max(a.getBlockY(), b.getBlockY()), Math.max(a.getBlockZ(), b.getBlockZ()));
    }

    public Region(String world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        this.world = world;
        this.minX = minX; this.minY = minY; this.minZ = minZ;
        this.maxX = maxX; this.maxY = maxY; this.maxZ = maxZ;
    }

    public boolean contains(Location l) {
        if (l.getWorld() == null || !l.getWorld().getName().equals(world)) return false;
        return l.getBlockX() >= minX && l.getBlockX() <= maxX
                && l.getBlockY() >= minY && l.getBlockY() <= maxY
                && l.getBlockZ() >= minZ && l.getBlockZ() <= maxZ;
    }

    public void save(ConfigurationSection s) {
        s.set("world", world);
        s.set("min-x", minX); s.set("min-y", minY); s.set("min-z", minZ);
        s.set("max-x", maxX); s.set("max-y", maxY); s.set("max-z", maxZ);
    }

    public static Region load(ConfigurationSection s) {
        if (s == null || !s.contains("world")) return null;
        return new Region(s.getString("world"),
                s.getInt("min-x"), s.getInt("min-y"), s.getInt("min-z"),
                s.getInt("max-x"), s.getInt("max-y"), s.getInt("max-z"));
    }
}

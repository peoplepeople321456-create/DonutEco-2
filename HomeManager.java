package me.donuteco;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class HomeManager {
    private final DonutEco plugin;
    private final File file;
    private final Map<UUID, Map<String, Location>> homes = new HashMap<>();

    public HomeManager(DonutEco plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "homes.yml");
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        for (String uid : cfg.getKeys(false)) {
            ConfigurationSection sec = cfg.getConfigurationSection(uid);
            if (sec == null) continue;
            try {
                Map<String, Location> m = new LinkedHashMap<>();
                for (String name : sec.getKeys(false)) {
                    Location l = sec.getLocation(name);
                    if (l != null) m.put(name.toLowerCase(), l);
                }
                homes.put(UUID.fromString(uid), m);
            } catch (Exception e) {
                plugin.getLogger().warning("Skipping bad homes entry " + uid);
            }
        }
    }

    public Map<String, Location> of(UUID u) {
        return homes.computeIfAbsent(u, k -> new LinkedHashMap<>());
    }

    public Location get(UUID u, String name) {
        return of(u).get(name.toLowerCase());
    }

    public Set<String> names(UUID u) {
        return of(u).keySet();
    }

    public void set(UUID u, String name, Location l) {
        of(u).put(name.toLowerCase(), l);
        save();
    }

    public boolean delete(UUID u, String name) {
        boolean r = of(u).remove(name.toLowerCase()) != null;
        if (r) save();
        return r;
    }

    public int max(Player p) {
        int max = plugin.getConfig().getInt("homes.default-max", 1);
        for (int i = 100; i > max; i--) {
            if (p.hasPermission("donuteco.homes." + i)) return i;
        }
        return max;
    }

    public synchronized void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (var e : homes.entrySet())
            for (var h : e.getValue().entrySet())
                cfg.set(e.getKey() + "." + h.getKey(), h.getValue());
        try {
            plugin.getDataFolder().mkdirs();
            cfg.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save homes: " + ex.getMessage());
        }
    }
}

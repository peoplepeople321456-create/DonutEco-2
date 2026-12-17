package me.donuteco;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class EconomyManager {
    private final DonutEco plugin;
    private final File file;
    private final Map<UUID, Double> bal = new ConcurrentHashMap<>();
    private static final String[] SUFFIX = {"", "K", "M", "B", "T"};

    public EconomyManager(DonutEco plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "balances.yml");
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        for (String k : cfg.getKeys(false)) {
            try {
                bal.put(UUID.fromString(k), cfg.getDouble(k));
            } catch (IllegalArgumentException ignored) {}
        }
    }

    public double get(UUID u) {
        return bal.getOrDefault(u, plugin.getConfig().getDouble("start-balance", 100.0));
    }

    public void set(UUID u, double v) {
        bal.put(u, Math.max(0, v));
    }

    public synchronized void add(UUID u, double v) {
        bal.put(u, get(u) + v);
    }

    public boolean has(UUID u, double v) {
        return get(u) >= v;
    }

    public synchronized boolean take(UUID u, double v) {
        double cur = get(u);
        if (cur < v) return false;
        bal.put(u, cur - v);
        return true;
    }

    public synchronized void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, Double> e : bal.entrySet()) cfg.set(e.getKey().toString(), e.getValue());
        try {
            plugin.getDataFolder().mkdirs();
            cfg.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save balances: " + ex.getMessage());
        }
    }

    public List<Map.Entry<UUID, Double>> top(int n) {
        return bal.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .limit(n).toList();
    }

    public static String format(double v) {
        int i = 0;
        while (v >= 1000 && i < SUFFIX.length - 1) {
            v /= 1000;
            i++;
        }
        String s = String.format(Locale.US, "%.2f", v);
        if (s.contains(".")) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return "$" + s + SUFFIX[i];
    }

    /** Parses 100, 1.5k, 2m, 3b, 1t, $500. Returns null if invalid or not positive. */
    public static Double parse(String in) {
        if (in == null || in.isEmpty()) return null;
        String s = in.toLowerCase(Locale.ROOT).replace("$", "").replace(",", "");
        double mult = 1;
        char last = s.charAt(s.length() - 1);
        switch (last) {
            case 'k' -> mult = 1e3;
            case 'm' -> mult = 1e6;
            case 'b' -> mult = 1e9;
            case 't' -> mult = 1e12;
            default -> {}
        }
        if (mult != 1) s = s.substring(0, s.length() - 1);
        try {
            double v = Double.parseDouble(s) * mult;
            if (Double.isNaN(v) || Double.isInfinite(v) || v <= 0) return null;
            return Math.floor(v * 100) / 100;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static String name(UUID u) {
        String n = Bukkit.getOfflinePlayer(u).getName();
        return n == null ? "Unknown" : n;
    }
}

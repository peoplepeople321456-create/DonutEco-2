package me.donuteco;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class AuctionManager {
    public record Listing(int id, UUID seller, String sellerName, ItemStack item, double price, long expires) {}

    private final DonutEco plugin;
    private final File file;
    private final Map<Integer, Listing> listings = new LinkedHashMap<>();
    private final Map<UUID, List<ItemStack>> claims = new HashMap<>();
    private int nextId = 1;

    public AuctionManager(DonutEco plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "auction.yml");
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        nextId = cfg.getInt("next-id", 1);
        ConfigurationSection ls = cfg.getConfigurationSection("listings");
        if (ls != null) {
            for (String k : ls.getKeys(false)) {
                try {
                    ItemStack it = ls.getItemStack(k + ".item");
                    if (it == null) continue;
                    int id = Integer.parseInt(k);
                    listings.put(id, new Listing(id, UUID.fromString(ls.getString(k + ".seller")),
                            ls.getString(k + ".name", "?"), it, ls.getDouble(k + ".price"), ls.getLong(k + ".expires")));
                } catch (Exception e) {
                    plugin.getLogger().warning("Skipping bad listing " + k);
                }
            }
        }
        ConfigurationSection cs = cfg.getConfigurationSection("claims");
        if (cs != null) {
            for (String k : cs.getKeys(false)) {
                List<ItemStack> items = new ArrayList<>();
                for (Object o : cs.getList(k, List.of())) if (o instanceof ItemStack i) items.add(i);
                try {
                    claims.put(UUID.fromString(k), items);
                } catch (IllegalArgumentException ignored) {}
            }
        }
    }

    public synchronized Listing add(Player p, ItemStack item, double price, long expires) {
        Listing l = new Listing(nextId++, p.getUniqueId(), p.getName(), item, price, expires);
        listings.put(l.id(), l);
        save();
        return l;
    }

    public Listing get(int id) {
        return listings.get(id);
    }

    public synchronized boolean remove(int id) {
        boolean r = listings.remove(id) != null;
        if (r) save();
        return r;
    }

    public List<Listing> all() {
        List<Listing> l = new ArrayList<>(listings.values());
        l.sort((a, b) -> Integer.compare(b.id(), a.id()));
        return l;
    }

    public List<Listing> by(UUID u) {
        return all().stream().filter(l -> l.seller().equals(u)).toList();
    }

    public synchronized void addClaim(UUID u, ItemStack item) {
        claims.computeIfAbsent(u, k -> new ArrayList<>()).add(item);
        save();
    }

    public synchronized List<ItemStack> takeClaims(UUID u) {
        List<ItemStack> l = claims.remove(u);
        save();
        return l == null ? new ArrayList<>() : l;
    }

    public int claimCount(UUID u) {
        return claims.getOrDefault(u, List.of()).size();
    }

    public synchronized void expireOld() {
        long now = System.currentTimeMillis();
        boolean changed = false;
        for (Iterator<Listing> it = listings.values().iterator(); it.hasNext(); ) {
            Listing l = it.next();
            if (l.expires() <= now) {
                claims.computeIfAbsent(l.seller(), k -> new ArrayList<>()).add(l.item());
                it.remove();
                changed = true;
            }
        }
        if (changed) save();
    }

    public synchronized void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("next-id", nextId);
        for (Listing l : listings.values()) {
            String p = "listings." + l.id();
            cfg.set(p + ".seller", l.seller().toString());
            cfg.set(p + ".name", l.sellerName());
            cfg.set(p + ".item", l.item());
            cfg.set(p + ".price", l.price());
            cfg.set(p + ".expires", l.expires());
        }
        for (var e : claims.entrySet()) cfg.set("claims." + e.getKey(), e.getValue());
        try {
            plugin.getDataFolder().mkdirs();
            cfg.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save auction: " + ex.getMessage());
        }
    }
}

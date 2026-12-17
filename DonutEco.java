package me.donuteco;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class DonutEco extends JavaPlugin {
    public static final String PREFIX = "&6&lDonut &8» &7";

    public EconomyManager eco;
    public HomeManager homes;
    public AuctionManager auction;
    public AuctionGui gui;
    private final Map<Material, Double> worth = new EnumMap<>(Material.class);

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadWorth();

        eco = new EconomyManager(this);
        homes = new HomeManager(this);
        auction = new AuctionManager(this);
        gui = new AuctionGui(this);

        Commands cmds = new Commands(this);
        for (String n : List.of("balance", "pay", "baltop", "eco", "sell", "worth",
                "sethome", "home", "delhome", "homes", "ah")) {
            var c = getCommand(n);
            if (c != null) {
                c.setExecutor(cmds);
                c.setTabCompleter(cmds);
            }
        }
        Bukkit.getPluginManager().registerEvents(gui, this);

        long mins = getConfig().getLong("autosave-minutes", 5) * 60 * 20;
        Bukkit.getScheduler().runTaskTimerAsynchronously(this, () -> eco.save(), mins, mins);
        Bukkit.getScheduler().runTaskTimer(this, () -> auction.expireOld(), 1200L, 1200L);
    }

    @Override
    public void onDisable() {
        if (eco != null) eco.save();
        if (auction != null) auction.save();
    }

    private void loadWorth() {
        worth.clear();
        ConfigurationSection sec = getConfig().getConfigurationSection("worth");
        if (sec == null) return;
        for (String k : sec.getKeys(false)) {
            Material m = Material.matchMaterial(k);
            if (m != null) worth.put(m, sec.getDouble(k));
            else getLogger().warning("Unknown material in worth: " + k);
        }
    }

    /** Price per item, or -1 if it can't be sold. */
    public double worth(Material m) {
        return worth.getOrDefault(m, -1.0);
    }

    public Map<Material, Double> worthMap() {
        return worth;
    }
}

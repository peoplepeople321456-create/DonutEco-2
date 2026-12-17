package me.donuteco;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.regex.Pattern;

public class Commands implements CommandExecutor, TabCompleter {
    private final DonutEco pl;
    private static final Pattern NAME = Pattern.compile("[a-zA-Z0-9_]{1,16}");
    private final Set<UUID> pendingTp = new HashSet<>();

    public Commands(DonutEco pl) {
        this.pl = pl;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        switch (cmd.getName().toLowerCase()) {
            case "balance" -> balance(s, a);
            case "pay" -> pay(s, a);
            case "baltop" -> baltop(s);
            case "eco" -> ecoAdmin(s, a);
            case "sell" -> sell(s, a);
            case "worth" -> worth(s);
            case "sethome" -> setHome(s, a);
            case "home" -> home(s, a);
            case "delhome" -> delHome(s, a);
            case "homes" -> homes(s);
            case "ah" -> ah(s, a);
            default -> {}
        }
        return true;
    }

    private Player player(CommandSender s) {
        if (s instanceof Player p) return p;
        Util.msg(s, "&cPlayers only.");
        return null;
    }

    // ---------------- Economy ----------------

    private void balance(CommandSender s, String[] a) {
        if (a.length > 0) {
            OfflinePlayer t = Bukkit.getOfflinePlayerIfCached(a[0]);
            if (t == null) {
                Util.msg(s, "&cPlayer not found.");
                return;
            }
            Util.msg(s, "&f" + t.getName() + "&7's balance: &a" + EconomyManager.format(pl.eco.get(t.getUniqueId())));
            return;
        }
        Player p = player(s);
        if (p == null) return;
        Util.msg(p, "Balance: &a" + EconomyManager.format(pl.eco.get(p.getUniqueId())));
    }

    private void pay(CommandSender s, String[] a) {
        Player p = player(s);
        if (p == null) return;
        if (a.length < 2) {
            Util.msg(p, "&cUsage: /pay <player> <amount>");
            return;
        }
        Player t = Bukkit.getPlayerExact(a[0]);
        if (t == null) {
            Util.msg(p, "&cThat player isn't online.");
            return;
        }
        if (t.equals(p)) {
            Util.msg(p, "&cYou can't pay yourself.");
            return;
        }
        Double amt = EconomyManager.parse(a[1]);
        if (amt == null) {
            Util.msg(p, "&cInvalid amount. Try 500, 1.5k, 2m...");
            return;
        }
        if (!pl.eco.take(p.getUniqueId(), amt)) {
            Util.msg(p, "&cYou don't have enough money.");
            return;
        }
        pl.eco.add(t.getUniqueId(), amt);
        Util.msg(p, "&7Paid &f" + t.getName() + " &a" + EconomyManager.format(amt) + "&7.");
        Util.msg(t, "&f" + p.getName() + " &7paid you &a" + EconomyManager.format(amt) + "&7.");
    }

    private void baltop(CommandSender s) {
        Util.msg(s, "&6Top balances:");
        int i = 1;
        for (var e : pl.eco.top(10)) {
            s.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(
                    "&e#" + i++ + " &f" + EconomyManager.name(e.getKey()) + " &8- &a" + EconomyManager.format(e.getValue())));
        }
    }

    private void ecoAdmin(CommandSender s, String[] a) {
        if (!s.hasPermission("donuteco.admin")) {
            Util.msg(s, "&cNo permission.");
            return;
        }
        if (a.length < 3) {
            Util.msg(s, "&cUsage: /eco <give|take|set> <player> <amount>");
            return;
        }
        OfflinePlayer t = Bukkit.getOfflinePlayerIfCached(a[1]);
        if (t == null) {
            Util.msg(s, "&cPlayer not found.");
            return;
        }
        Double amt = EconomyManager.parse(a[2]);
        if (amt == null) {
            Util.msg(s, "&cInvalid amount.");
            return;
        }
        UUID u = t.getUniqueId();
        switch (a[0].toLowerCase()) {
            case "give" -> pl.eco.add(u, amt);
            case "take" -> pl.eco.set(u, pl.eco.get(u) - amt);
            case "set" -> pl.eco.set(u, amt);
            default -> {
                Util.msg(s, "&cUsage: /eco <give|take|set> <player> <amount>");
                return;
            }
        }
        Util.msg(s, "&f" + t.getName() + "&7 now has &a" + EconomyManager.format(pl.eco.get(u)));
    }

    // ---------------- Sell ----------------

    private void sell(CommandSender s, String[] a) {
        Player p = player(s);
        if (p == null) return;
        boolean all = a.length > 0 && a[0].equalsIgnoreCase("all");
        double total = 0;
        int count = 0;

        if (all) {
            ItemStack[] c = p.getInventory().getStorageContents();
            for (int i = 0; i < c.length; i++) {
                ItemStack it = c[i];
                if (it == null) continue;
                double w = pl.worth(it.getType());
                if (w < 0) continue;
                total += w * it.getAmount();
                count += it.getAmount();
                c[i] = null;
            }
            p.getInventory().setStorageContents(c);
        } else {
            ItemStack it = p.getInventory().getItemInMainHand();
            double w = pl.worth(it.getType());
            if (it.getType().isAir() || w < 0) {
                Util.msg(p, "&cYou can't sell that. See &f/worth&c.");
                return;
            }
            total = w * it.getAmount();
            count = it.getAmount();
            p.getInventory().setItemInMainHand(null);
        }

        if (count == 0) {
            Util.msg(p, "&cYou have nothing sellable.");
            return;
        }
        pl.eco.add(p.getUniqueId(), total);
        Util.msg(p, "&7Sold &fx" + count + " &7items for &a" + EconomyManager.format(total) + "&7.");
    }

    private void worth(CommandSender s) {
        Util.msg(s, "&6Sell prices (per item):");
        List<Map.Entry<Material, Double>> l = new ArrayList<>(pl.worthMap().entrySet());
        l.sort(Map.Entry.comparingByValue());
        StringBuilder sb = new StringBuilder();
        for (var e : l) sb.append("&f").append(Util.nice(e.getKey())).append(" &a").append(EconomyManager.format(e.getValue())).append("&8, ");
        s.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(sb.toString()));
    }

    // ---------------- Homes ----------------

    private void setHome(CommandSender s, String[] a) {
        Player p = player(s);
        if (p == null) return;
        String name = a.length > 0 ? a[0].toLowerCase() : "home";
        if (!NAME.matcher(name).matches()) {
            Util.msg(p, "&cHome names: letters, numbers, underscore (max 16).");
            return;
        }
        boolean exists = pl.homes.get(p.getUniqueId(), name) != null;
        if (!exists && pl.homes.names(p.getUniqueId()).size() >= pl.homes.max(p)) {
            Util.msg(p, "&cYou've reached your home limit (&f" + pl.homes.max(p) + "&c).");
            return;
        }
        pl.homes.set(p.getUniqueId(), name, p.getLocation());
        Util.msg(p, "&7Home &f" + name + " &7" + (exists ? "updated." : "set."));
    }

    private void home(CommandSender s, String[] a) {
        Player p = player(s);
        if (p == null) return;
        Set<String> names = pl.homes.names(p.getUniqueId());
        if (names.isEmpty()) {
            Util.msg(p, "&cYou have no homes. Use &f/sethome&c.");
            return;
        }
        String name;
        if (a.length > 0) name = a[0].toLowerCase();
        else if (names.contains("home")) name = "home";
        else if (names.size() == 1) name = names.iterator().next();
        else {
            Util.msg(p, "&7Your homes: &f" + String.join("&7, &f", names));
            return;
        }
        Location loc = pl.homes.get(p.getUniqueId(), name);
        if (loc == null) {
            Util.msg(p, "&cNo home named &f" + name + "&c.");
            return;
        }
        teleport(p, loc, name);
    }

    private void teleport(Player p, Location loc, String name) {
        int delay = pl.getConfig().getInt("homes.teleport-delay", 3);
        if (delay <= 0 || p.hasPermission("donuteco.home.bypass")) {
            p.teleportAsync(loc);
            Util.msg(p, "&7Teleported to &f" + name + "&7.");
            return;
        }
        if (!pendingTp.add(p.getUniqueId())) {
            Util.msg(p, "&cYou're already teleporting.");
            return;
        }
        Location start = p.getLocation().getBlock().getLocation();
        Util.msg(p, "&7Teleporting in &f" + delay + "s&7, don't move!");
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            pendingTp.remove(p.getUniqueId());
            if (!p.isOnline()) return;
            if (!p.getLocation().getBlock().getLocation().equals(start)) {
                Util.msg(p, "&cTeleport cancelled, you moved.");
                return;
            }
            p.teleportAsync(loc);
            Util.msg(p, "&7Teleported to &f" + name + "&7.");
        }, delay * 20L);
    }

    private void delHome(CommandSender s, String[] a) {
        Player p = player(s);
        if (p == null) return;
        if (a.length < 1) {
            Util.msg(p, "&cUsage: /delhome <name>");
            return;
        }
        if (pl.homes.delete(p.getUniqueId(), a[0])) Util.msg(p, "&7Home &f" + a[0].toLowerCase() + " &7deleted.");
        else Util.msg(p, "&cNo home named &f" + a[0] + "&c.");
    }

    private void homes(CommandSender s) {
        Player p = player(s);
        if (p == null) return;
        Set<String> names = pl.homes.names(p.getUniqueId());
        Util.msg(p, "&7Homes (&f" + names.size() + "&7/&f" + pl.homes.max(p) + "&7): &f" + (names.isEmpty() ? "none" : String.join("&7, &f", names)));
    }

    // ---------------- Auction ----------------

    private void ah(CommandSender s, String[] a) {
        Player p = player(s);
        if (p == null) return;
        if (a.length == 0) {
            pl.gui.open(p, 0, false);
            return;
        }
        switch (a[0].toLowerCase()) {
            case "sell", "list" -> listItem(p, a);
            case "mine" -> pl.gui.open(p, 0, true);
            case "claim" -> pl.gui.claim(p);
            default -> Util.msg(p, "&cUsage: /ah [sell <price>|mine|claim]");
        }
    }

    private void listItem(Player p, String[] a) {
        if (a.length < 2) {
            Util.msg(p, "&cUsage: /ah sell <price>");
            return;
        }
        Double price = EconomyManager.parse(a[1]);
        if (price == null) {
            Util.msg(p, "&cInvalid price. Try 500, 1.5k, 2m...");
            return;
        }
        double min = pl.getConfig().getDouble("auction.min-price", 1);
        double max = pl.getConfig().getDouble("auction.max-price", 1e12);
        if (price < min || price > max) {
            Util.msg(p, "&cPrice must be between &a" + EconomyManager.format(min) + " &cand &a" + EconomyManager.format(max) + "&c.");
            return;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            Util.msg(p, "&cHold the item you want to sell.");
            return;
        }
        if (pl.auction.by(p.getUniqueId()).size() >= pl.getConfig().getInt("auction.max-listings", 5)) {
            Util.msg(p, "&cYou've reached the max number of listings.");
            return;
        }
        long hours = pl.getConfig().getLong("auction.duration-hours", 48);
        pl.auction.add(p, hand.clone(), price, System.currentTimeMillis() + hours * 3_600_000L);
        p.getInventory().setItemInMainHand(null);
        String what = "&fx" + hand.getAmount() + " " + Util.nice(hand.getType());
        Util.msg(p, "&7Listed " + what + " &7for &a" + EconomyManager.format(price) + "&7.");
        if (pl.getConfig().getBoolean("auction.broadcast", true)) {
            Bukkit.broadcast(LegacyComponentSerializer.legacyAmpersand().deserialize(
                    DonutEco.PREFIX + "&f" + p.getName() + " &7listed " + what + " &7on &e/ah &7for &a" + EconomyManager.format(price)));
        }
    }

    // ---------------- Tab complete ----------------

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        String n = cmd.getName().toLowerCase();
        if (s instanceof Player p && (n.equals("home") || n.equals("delhome")) && a.length == 1)
            return filter(new ArrayList<>(pl.homes.names(p.getUniqueId())), a[0]);
        if (n.equals("sell") && a.length == 1) return filter(List.of("hand", "all"), a[0]);
        if (n.equals("ah") && a.length == 1) return filter(List.of("sell", "mine", "claim"), a[0]);
        if (n.equals("ah") || n.equals("sethome") || n.equals("worth")) return List.of();
        if (n.equals("eco") && a.length == 1) return filter(List.of("give", "take", "set"), a[0]);
        if (n.equals("pay") && a.length == 2) return List.of();
        return null; // default: online player names
    }

    private List<String> filter(List<String> l, String prefix) {
        String p = prefix.toLowerCase();
        return l.stream().filter(x -> x.toLowerCase().startsWith(p)).toList();
    }
}

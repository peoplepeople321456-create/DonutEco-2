package me.donuteco;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class AuctionGui implements Listener {
    private final DonutEco plugin;

    public AuctionGui(DonutEco plugin) {
        this.plugin = plugin;
    }

    public static class Holder implements InventoryHolder {
        final int page;
        final boolean mine;
        final int[] ids = new int[45]; // 0 = empty slot
        Inventory inv;

        Holder(int page, boolean mine) {
            this.page = page;
            this.mine = mine;
        }

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    public void open(Player p, int page, boolean mine) {
        List<AuctionManager.Listing> list = mine ? plugin.auction.by(p.getUniqueId()) : plugin.auction.all();
        int pages = Math.max(1, (int) Math.ceil(list.size() / 45.0));
        page = Math.max(0, Math.min(page, pages - 1));

        Holder h = new Holder(page, mine);
        String title = mine ? "&8Your Listings" : "&8Auction House &7(" + (page + 1) + "/" + pages + ")";
        Inventory inv = Bukkit.createInventory(h, 54, Util.c(title));
        h.inv = inv;

        long now = System.currentTimeMillis();
        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= list.size()) break;
            AuctionManager.Listing l = list.get(idx);
            ItemStack d = l.item().clone();
            ItemMeta m = d.getItemMeta();
            List<Component> lore = m.hasLore() && m.lore() != null ? new ArrayList<>(m.lore()) : new ArrayList<>();
            lore.add(Util.c("&8&m                "));
            lore.add(Util.c("&7Price: &a" + EconomyManager.format(l.price())));
            lore.add(Util.c("&7Seller: &f" + l.sellerName()));
            lore.add(Util.c("&7Expires: &f" + Util.timeLeft(l.expires() - now)));
            lore.add(Util.c(l.seller().equals(p.getUniqueId()) ? "&cClick to cancel listing" : "&eClick to buy"));
            m.lore(lore);
            d.setItemMeta(m);
            inv.setItem(i, d);
            h.ids[i] = l.id();
        }

        ItemStack filler = icon(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 45; i < 54; i++) inv.setItem(i, filler);
        if (page > 0) inv.setItem(45, icon(Material.ARROW, "&ePrevious Page"));
        if (page < pages - 1) inv.setItem(53, icon(Material.ARROW, "&eNext Page"));
        inv.setItem(48, mine
                ? icon(Material.CHEST, "&aAll Listings", "&7Click to browse everything")
                : icon(Material.PLAYER_HEAD, "&aYour Listings", "&7Click to see/cancel yours"));
        inv.setItem(49, icon(Material.CLOCK, "&bRefresh", "&7Balance: &a" + EconomyManager.format(plugin.eco.get(p.getUniqueId()))));
        int claims = plugin.auction.claimCount(p.getUniqueId());
        inv.setItem(50, icon(Material.ENDER_CHEST, "&dClaim Items", "&7Expired/cancelled items: &f" + claims));
        p.openInventory(inv);
    }

    private ItemStack icon(Material m, String name, String... lore) {
        ItemStack i = new ItemStack(m);
        ItemMeta mt = i.getItemMeta();
        mt.displayName(Util.c(name));
        if (lore.length > 0) mt.lore(Arrays.stream(lore).map(Util::c).toList());
        i.setItemMeta(mt);
        return i;
    }

    public void claim(Player p) {
        List<ItemStack> items = plugin.auction.takeClaims(p.getUniqueId());
        if (items.isEmpty()) {
            Util.msg(p, "&cYou have nothing to claim.");
            return;
        }
        int given = 0;
        for (ItemStack it : items) {
            Map<Integer, ItemStack> left = p.getInventory().addItem(it);
            if (left.isEmpty()) given++;
            else left.values().forEach(r -> plugin.auction.addClaim(p.getUniqueId(), r));
        }
        Util.msg(p, "&7Claimed &f" + given + " &7stack(s)." + (given < items.size() ? " &cInventory full, run &f/ah claim &cagain later." : ""));
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        int s = e.getRawSlot();

        if (s >= 45) {
            switch (s) {
                case 45 -> { if (h.page > 0) open(p, h.page - 1, h.mine); }
                case 53 -> open(p, h.page + 1, h.mine);
                case 48 -> open(p, 0, !h.mine);
                case 49 -> open(p, h.page, h.mine);
                case 50 -> { claim(p); open(p, h.page, h.mine); }
                default -> {}
            }
            return;
        }

        int id = h.ids[s];
        if (id == 0) return;
        AuctionManager.Listing l = plugin.auction.get(id);
        if (l == null) {
            Util.msg(p, "&cThat listing is no longer available.");
            open(p, h.page, h.mine);
            return;
        }

        // Cancel own listing
        if (l.seller().equals(p.getUniqueId())) {
            if (!plugin.auction.remove(id)) return;
            if (!p.getInventory().addItem(l.item().clone()).isEmpty()) plugin.auction.addClaim(p.getUniqueId(), l.item());
            Util.msg(p, "&7Listing cancelled. Item returned (or use &f/ah claim&7).");
            open(p, h.page, h.mine);
            return;
        }

        // Buy
        if (!plugin.eco.has(p.getUniqueId(), l.price())) {
            Util.msg(p, "&cYou can't afford that. Price: &a" + EconomyManager.format(l.price()));
            return;
        }
        if (p.getInventory().firstEmpty() == -1) {
            Util.msg(p, "&cYour inventory is full.");
            return;
        }
        if (!plugin.auction.remove(id)) {
            Util.msg(p, "&cSomeone else just bought that.");
            open(p, h.page, h.mine);
            return;
        }
        plugin.eco.take(p.getUniqueId(), l.price());
        double tax = plugin.getConfig().getDouble("auction.tax-percent", 5.0);
        double net = l.price() * (1 - tax / 100.0);
        plugin.eco.add(l.seller(), net);
        p.getInventory().addItem(l.item().clone());

        String what = "&fx" + l.item().getAmount() + " " + Util.nice(l.item().getType());
        Util.msg(p, "&7Bought " + what + " &7for &a" + EconomyManager.format(l.price()) + "&7.");
        Player seller = Bukkit.getPlayer(l.seller());
        if (seller != null) Util.msg(seller, "&f" + p.getName() + " &7bought your " + what + " &7and you earned &a" + EconomyManager.format(net) + "&7.");
        open(p, h.page, h.mine);
    }
}

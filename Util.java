package me.donuteco;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;

public final class Util {
    private static final LegacyComponentSerializer LEG = LegacyComponentSerializer.legacyAmpersand();

    private Util() {}

    public static Component c(String s) {
        return LEG.deserialize(s).decoration(TextDecoration.ITALIC, false);
    }

    public static void msg(CommandSender s, String m) {
        s.sendMessage(LEG.deserialize(DonutEco.PREFIX + m));
    }

    public static String timeLeft(long ms) {
        if (ms <= 0) return "expired";
        long m = ms / 60000;
        long h = m / 60;
        if (h > 0) return h + "h " + (m % 60) + "m";
        return Math.max(1, m) + "m";
    }

    public static String nice(Material m) {
        StringBuilder sb = new StringBuilder();
        for (String p : m.name().toLowerCase().split("_")) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }
}

package net.frozenorb.qlib.command.parameter;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import net.frozenorb.qlib.visibility.FrozenVisibilityHandler;
import net.frozenorb.qlib.qLib;
import net.frozenorb.qlib.command.ParameterType;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class OfflinePlayerParameterType implements ParameterType<OfflinePlayer> {

    @Override
    public OfflinePlayer transform(CommandSender sender, String source) {
        if (sender instanceof Player && (source.equalsIgnoreCase("self") || source.equals(""))) {
            return (Player)sender;
        }

        Player player = playerCheck(sender, source);
        if(player != null && player.isOnline()) return player;

        return qLib.getInstance().getServer().getOfflinePlayer(source);
    }

    public Player playerCheck(CommandSender sender, String value) {
        Player player = Bukkit.getPlayerExactByDisguise(value);
        if (player == null) player = Bukkit.getPlayerExact(value);
        if (player == null) player = Bukkit.getPlayerByDisguise(value);
        if (player == null) player = Bukkit.getPlayer(value);
        if (player == null || !(sender instanceof Player viewer)) return player;
        if (!FrozenVisibilityHandler.treatAsOnline(player, viewer)) return null;
        if (player.isDisguised() && viewer != player && !viewer.hasPermission("basic.staff")
                && !org.bukkit.util.StringUtil.startsWithIgnoreCase(player.getDisguisedName(), value)) return null;
        return player;
    }


    @Override
    public List<String> tabComplete(Player sender, Set<String> flags, String source) {
        ArrayList<String> completions = new ArrayList<String>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!FrozenVisibilityHandler.treatAsOnline(player, sender)) continue;
            completions.add(player.getDisguisedName());
        }
        return completions;
    }
}


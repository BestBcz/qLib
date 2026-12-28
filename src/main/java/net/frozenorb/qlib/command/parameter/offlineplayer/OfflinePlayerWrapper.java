package net.frozenorb.qlib.command.parameter.offlineplayer;

import java.util.UUID;

import net.frozenorb.qlib.visibility.FrozenVisibilityHandler;
import net.frozenorb.qlib.qLib;
import net.frozenorb.qlib.util.Callback;
import net.frozenorb.qlib.util.UUIDUtils;
import org.bukkit.command.CommandSender;
import net.minecraft.server.v1_8_R3.EntityPlayer;
import net.minecraft.server.v1_8_R3.MinecraftServer;
import net.minecraft.server.v1_8_R3.PlayerInteractManager;
import com.mojang.authlib.GameProfile;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.v1_8_R3.CraftServer;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

public class OfflinePlayerWrapper {

    private String source;
    private UUID uniqueId;
    private String name;
    private CommandSender commandSender;

    public OfflinePlayerWrapper(CommandSender commandSender, String source) {
        this.commandSender = commandSender;
        this.source = source;
    }

    public OfflinePlayerWrapper(String source) {
        this.source = source;
    }

    public void loadAsync(final Callback<Player> callback) {
        new BukkitRunnable(){

            public void run() {
                final Player player = OfflinePlayerWrapper.this.loadSync();
                new BukkitRunnable(){

                    public void run() {
                        callback.callback(player);
                    }
                }.runTask(qLib.getInstance());
            }

        }.runTaskAsynchronously(qLib.getInstance());
    }

    public Player loadSync() {
        if (!(this.source.charAt(0) != '\"' && this.source.charAt(0) != '\'' || this.source.charAt(this.source.length() - 1) != '\"' && this.source.charAt(this.source.length() - 1) != '\'')) {
            this.source = this.source.replace("'", "").replace("\"", "");
            this.uniqueId = UUIDUtils.uuid(this.source);
            if (this.uniqueId == null) {
                this.name = this.source;
                return null;
            }
            this.name = UUIDUtils.name(this.uniqueId);
            if (Bukkit.getPlayer(this.uniqueId) != null) {
                return Bukkit.getPlayer(this.uniqueId);
            }
            if (!Bukkit.getOfflinePlayer(this.uniqueId).hasPlayedBefore()) {
                return null;
            }
            MinecraftServer server = ((CraftServer)Bukkit.getServer()).getServer();
            EntityPlayer entity = new EntityPlayer(server, server.getWorldServer(0), new GameProfile(this.uniqueId, this.name), new PlayerInteractManager(server.getWorldServer(0)));
            CraftPlayer player = entity.getBukkitEntity();
            if (player != null) {
                player.loadData();
            }
            return player;
        }
        if (commandSender != null && playerCheck(commandSender, source) != null) {
            return playerCheck(commandSender, source);
        }

        this.uniqueId = UUIDUtils.uuid(this.source);
        if (this.uniqueId == null) {
            this.name = this.source;
            return null;
        }
        this.name = UUIDUtils.name(this.uniqueId);
        if (Bukkit.getPlayer(this.uniqueId) != null) {
            return Bukkit.getPlayer(this.uniqueId);
        }
        if (!Bukkit.getOfflinePlayer(this.uniqueId).hasPlayedBefore()) {
            return null;
        }
        MinecraftServer server = ((CraftServer)Bukkit.getServer()).getServer();
        EntityPlayer entity = new EntityPlayer(server, server.getWorldServer(0), new GameProfile(this.uniqueId, this.name), new PlayerInteractManager(server.getWorldServer(0)));
        CraftPlayer player = entity.getBukkitEntity();
        if (player != null) {
            player.loadData();
        }
        return player;
    }

    public UUID getUniqueId() {
        return this.uniqueId;
    }

    public String getName() {
        return this.name;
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

}


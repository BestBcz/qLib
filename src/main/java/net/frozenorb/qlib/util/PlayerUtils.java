package net.frozenorb.qlib.util;

import net.frozenorb.qlib.protocol.InventoryAdapter;
import net.frozenorb.qlib.protocol.PingAdapter;
import net.frozenorb.qlib.qLib;
import net.minecraft.server.v1_8_R3.*;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.potion.PotionEffect;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.*;
import java.util.List;
import org.bukkit.Location;

public final class PlayerUtils {

    public static boolean is18(Player player) {
        return net.frozenorb.qlib.tab.TabUtils.is18(player);
    }

    private PlayerUtils() {
    }

    public static void resetInventory(Player player) {
        PlayerUtils.resetInventory(player, null);
    }

    public static void resetInventory(Player player, GameMode gameMode) {
        player.setHealth(player.getMaxHealth());
        player.setFallDistance(0.0f);
        player.setFoodLevel(20);
        player.setSaturation(10.0f);
        player.setLevel(0);
        player.setExp(0.0f);
        if (!player.hasMetadata("ModMode")) {
            player.getInventory().clear();
            player.getInventory().setArmorContents(null);
        }
        player.setFireTicks(0);
        for (PotionEffect potionEffect : player.getActivePotionEffects()) {
            player.removePotionEffect(potionEffect.getType());
        }
        if (gameMode != null && player.getGameMode() != gameMode) {
            player.setGameMode(gameMode);
        }
    }

    public static Player getDamageSource(Entity damager) {
        Projectile projectile;
        Player playerDamager = null;
        if (damager instanceof Player) {
            playerDamager = (Player)damager;
        } else if (damager instanceof Projectile && (projectile = (Projectile)damager).getShooter() instanceof Player) {
            playerDamager = (Player)projectile.getShooter();
        }
        return playerDamager;
    }

    public static boolean hasOpenInventory(Player player) {
        return PlayerUtils.hasOwnInventoryOpen(player) || PlayerUtils.hasOtherInventoryOpen(player);
    }

    public static boolean hasOwnInventoryOpen(Player player) {
        return InventoryAdapter.getCurrentlyOpen().contains(player.getUniqueId());
    }

    public static boolean hasOtherInventoryOpen(Player player) {
        return ((CraftPlayer)player).getHandle().activeContainer.windowId != 0;
    }

    public static int getPing(Player player) {
        return ((CraftPlayer)player).getHandle().ping;
    }

    public static boolean isLagging(Player player) {
        return !PingAdapter.getLastReply().containsKey(player.getUniqueId()) || MinecraftServer.currentTick - PingAdapter.getLastReply().get(player.getUniqueId()) > 40;
    }

    public static void animateDeath(Player player) {
        int radius = Bukkit.getViewDistance() * 16;
        for (Entity entity : player.getNearbyEntities(radius, radius, radius)) {
            if (entity instanceof Player watcher && watcher != player && watcher.canSee(player)) animateDeath(player, watcher);
        }
    }

    public static void animateDeath(Player player, Player watcher) {
        int id = EntityUtils.getFakeEntityId();
        Location loc = player.getLocation();
        var manager = PacketEvents.getAPI().getPlayerManager();
        var spawn = new WrapperPlayServerSpawnPlayer(id, player.getUniqueId(),
                new Vector3d(loc.getX(), loc.getY(), loc.getZ()), loc.getYaw(), loc.getPitch(),
                List.of(new EntityData<>(6, EntityDataTypes.FLOAT, 0F)));
        manager.sendPacket(watcher, spawn);
        manager.sendPacket(watcher, new WrapperPlayServerEntityStatus(id, 3));
        Bukkit.getScheduler().runTaskLater(qLib.getInstance(), () -> {
            if (watcher.isOnline()) manager.sendPacket(watcher, new WrapperPlayServerDestroyEntities(id));
        }, 40L);
    }
}

package net.frozenorb.qlib.boss;

import com.google.common.base.Preconditions;
import net.frozenorb.qlib.util.EntityUtils;
import net.frozenorb.qlib.qLib;
import net.md_5.bungee.api.ChatColor;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.*;
import net.minecraft.server.v1_8_R3.MinecraftServer;
import net.frozenorb.qlib.tab.TabUtils;
import org.bukkit.Location;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.beans.ConstructorProperties;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class FrozenBossBarHandler {
    private static boolean initiated = false;
    private static final Map<UUID, BarData> displaying = new HashMap<>();
    private static final Map<UUID, Integer> lastUpdatedPosition = new HashMap<>();

    public static void init() {
        Preconditions.checkState(!initiated);
        initiated = true;
        Bukkit.getScheduler().runTaskTimer(qLib.getInstance(), () -> {
            for (UUID uuid : displaying.keySet()) {
                Player player = Bukkit.getPlayer(uuid);
                if (player == null) continue;
                int interval = TabUtils.is18(player) ? 3 : 60;
                Integer updated = lastUpdatedPosition.get(uuid);
                if (updated != null && MinecraftServer.currentTick - updated < interval) continue;
                FrozenBossBarHandler.updatePosition(player);
                lastUpdatedPosition.put(player.getUniqueId(), MinecraftServer.currentTick);
            }
        }, 1L, 1L);
        Bukkit.getPluginManager().registerEvents(new Listener(){

            @EventHandler
            public void onPlayerQuit(PlayerQuitEvent event) {
                FrozenBossBarHandler.removeBossBar(event.getPlayer());
            }

            @EventHandler
            public void onPlayerTeleport(PlayerTeleportEvent event) {
                Player player = event.getPlayer();
                if (!displaying.containsKey(player.getUniqueId())) {
                    return;
                }
                BarData data = displaying.get(player.getUniqueId());
                String message = data.message;
                float health = data.health;
                FrozenBossBarHandler.removeBossBar(player);
                FrozenBossBarHandler.setBossBar(player, message, health);
            }
        }, qLib.getInstance());
    }

    public static void setBossBar(Player player, String message, float health) {
        try {
            if (message == null) {
                FrozenBossBarHandler.removeBossBar(player);
                return;
            }
            Preconditions.checkArgument(health >= 0.0f && health <= 1.0f, "Health must be between 0 and 1");
            if (message.length() > 64) {
                message = message.substring(0, 64);
            }
            message = ChatColor.translateAlternateColorCodes('&', message);
            if (!displaying.containsKey(player.getUniqueId())) {
                FrozenBossBarHandler.sendSpawnPacket(player, message, health);
            } else {
                FrozenBossBarHandler.sendUpdatePacket(player, message, health);
            }
            displaying.get(player.getUniqueId()).message = message;
            displaying.get(player.getUniqueId()).health = health;
        }
        catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void removeBossBar(Player player) {
        if (!displaying.containsKey(player.getUniqueId())) {
            return;
        }
        int entityId = displaying.get(player.getUniqueId()).entityId;
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, new WrapperPlayServerDestroyEntities(entityId));
        displaying.remove(player.getUniqueId());
        lastUpdatedPosition.remove(player.getUniqueId());
    }

    private static List<EntityData<?>> metadata(boolean modern, String message, float health) {
        var data = new java.util.ArrayList<EntityData<?>>();
        data.add(new EntityData<>(2, EntityDataTypes.STRING, message));
        data.add(new EntityData<>(6, EntityDataTypes.FLOAT, health * (modern ? 300 : 200)));
        if (modern) data.add(new EntityData<>(20, EntityDataTypes.INT, 880));
        return data;
    }

    private static Vector3d position(Player player, boolean modern) {
        Location loc = player.getLocation();
        if (modern) loc.add(loc.getDirection().multiply(32));
        else loc.setY(-200);
        return new Vector3d(loc.getX(), loc.getY(), loc.getZ());
    }

    private static void sendSpawnPacket(Player player, String message, float health) {
        int id = EntityUtils.getFakeEntityId();
        boolean modern = TabUtils.is18(player);
        var packet = new WrapperPlayServerSpawnLivingEntity(id, UUID.randomUUID(),
                modern ? EntityTypes.WITHER : EntityTypes.ENDER_DRAGON, position(player, modern),
                0, 0, 0, new Vector3d(0, 0, 0), metadata(modern, message, health));
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, packet);
        displaying.put(player.getUniqueId(), new BarData(id, message, health));
    }

    private static void sendUpdatePacket(Player player, String message, float health) {
        BarData stored = displaying.get(player.getUniqueId());
        if (stored.health == health && stored.message.equals(message)) return;
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, new WrapperPlayServerEntityMetadata(
                stored.entityId, metadata(TabUtils.is18(player), message, health)));
    }

    private static void updatePosition(Player player) {
        BarData bar = displaying.get(player.getUniqueId());
        if (bar == null) return;
        PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                new WrapperPlayServerEntityTeleport(bar.entityId, position(player, TabUtils.is18(player)), 0, 0, false));
    }

    private static class BarData {
        private final int entityId;
        private String message;
        private float health;

        @ConstructorProperties(value={"entityId", "message", "health"})
        public BarData(int entityId, String message, float health) {
            this.entityId = entityId;
            this.message = message;
            this.health = health;
        }
    }

}


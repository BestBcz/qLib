package net.frozenorb.qlib.npc;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.*;
import lombok.Getter;
import net.frozenorb.qlib.util.EntityUtils;
import net.frozenorb.qlib.tab.PlayerInfoPacketMod;
import net.frozenorb.qlib.qLib;
import lombok.Setter;
import com.mojang.authlib.GameProfile;
import org.bukkit.Bukkit;
import org.bukkit.Location;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Getter @Setter
public class NPC {

    @Getter private static List<NPC> npcs = new ArrayList<>();

    private String displayName;
    private UUID uuid;
    private String name, skin;
    private Location location;
    private List<UUID> viewers;

    public NPC(String displayName, UUID uuid, String name, String skin, Location location) {
        this.displayName = displayName;
        this.uuid = uuid;
        this.name = name;
        this.skin = skin;
        this.location = location;
        this.viewers = new ArrayList<>();
        npcs.add(this);
    }

    public NPC(String displayName, UUID uuid, String name, String skin, List<UUID> viewers) {
        this.displayName = displayName;
        this.uuid = uuid;
        this.name = name;
        this.skin = skin;
        this.viewers = viewers;
        npcs.add(this);
    }

    public void send() {
        if (location == null) throw new IllegalStateException("Missing NPC location");
        int id = EntityUtils.getFakeEntityId();
        GameProfile profile = new GameProfile(uuid, name);
        for (var player : Bukkit.getOnlinePlayers()) {
            if (!viewers.isEmpty() && !viewers.contains(player.getUniqueId())) continue;
            if (player.getWorld() != location.getWorld()) continue;
            new PlayerInfoPacketMod(name, 0, profile, 0).sendToPlayer(player);
            PacketEvents.getAPI().getPlayerManager().sendPacket(player, new WrapperPlayServerSpawnPlayer(
                    id, uuid, new Vector3d(location.getX(), location.getY(), location.getZ()),
                    location.getYaw(), location.getPitch(), List.of(new EntityData<>(6, EntityDataTypes.FLOAT, 20F))));
            Bukkit.getScheduler().runTaskLater(qLib.getInstance(), () -> {
                if (player.isOnline() && Bukkit.getPlayer(uuid) == null) {
                    new PlayerInfoPacketMod(name, -1, profile, 4).sendToPlayer(player);
                }
            }, 20L);
        }
    }
}

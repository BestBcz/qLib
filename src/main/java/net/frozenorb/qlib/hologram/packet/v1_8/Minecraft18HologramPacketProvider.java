package net.frozenorb.qlib.hologram.packet.v1_8;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.*;
import java.util.List;
import java.util.UUID;
import net.frozenorb.qlib.hologram.construct.HologramLine;
import net.frozenorb.qlib.hologram.packet.HologramPacket;
import net.frozenorb.qlib.hologram.packet.HologramPacketProvider;
import org.bukkit.ChatColor;
import org.bukkit.Location;

public class Minecraft18HologramPacketProvider implements HologramPacketProvider {
    @Override
    public HologramPacket getPacketsFor(Location location, HologramLine line) {
        int id = line.getSkullId();
        Vector3d position = new Vector3d(location.getX(), location.getY() - 2, location.getZ());
        // Always emit native 1.8 metadata. ViaRewind owns the legacy display entities.
        var spawn = new WrapperPlayServerSpawnLivingEntity(id, UUID.randomUUID(), EntityTypes.ARMOR_STAND,
                position, 0, 0, 0, new Vector3d(0, 0, 0), metadata(line));
        return new HologramPacket(List.of(spawn), List.of(id));
    }

    public static List<EntityData<?>> metadata(HologramLine line) {
        String text = ChatColor.translateAlternateColorCodes('&', line.getText());
        return List.of(new EntityData<>(0, EntityDataTypes.BYTE, (byte) 32),
                new EntityData<>(2, EntityDataTypes.STRING, text),
                new EntityData<>(3, EntityDataTypes.BYTE, (byte) ("blank".equalsIgnoreCase(text) ? 0 : 1)));
    }
}

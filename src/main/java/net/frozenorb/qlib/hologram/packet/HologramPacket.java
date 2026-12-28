package net.frozenorb.qlib.hologram.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.bukkit.entity.Player;

@AllArgsConstructor
@Getter
public class HologramPacket {
    private final List<PacketWrapper<?>> packets;
    private final List<Integer> entityIds;

    public void sendToPlayer(Player player) {
        packets.forEach(packet -> PacketEvents.getAPI().getPlayerManager().sendPacket(player, packet));
    }
}

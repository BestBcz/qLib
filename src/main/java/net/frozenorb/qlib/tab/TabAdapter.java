package net.frozenorb.qlib.tab;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnPlayer;
import java.util.UUID;
import net.frozenorb.qlib.qLib;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;

public final class TabAdapter extends PacketListenerAbstract {
    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.isCancelled() || event.getPacketType() != PacketType.Play.Server.SPAWN_PLAYER) return;
        Player viewer = event.getPlayer();
        if (viewer == null) return;
        WrapperPlayServerSpawnPlayer spawn = new WrapperPlayServerSpawnPlayer(event);
        UUID id = spawn.getUUID();
        int entity = spawn.getEntityId();
        // Preserve the real profile through spawn. Never remove profiles belonging to fake entities.
        Bukkit.getScheduler().runTask(qLib.getInstance(), () -> {
            if (!viewer.isOnline() || FrozenTabHandler.getLayoutProvider() == null) return;
            FrozenTab tab = FrozenTabHandler.getTabs().get(viewer.getUniqueId());
            if (tab == null || !tab.isInitiated() || Bukkit.getPluginManager().getPlugin("UHC") != null) return;
            Player target = Bukkit.getPlayer(id);
            if (target instanceof CraftPlayer craft && target.getEntityId() == entity && viewer.canSee(target)) {
                new PlayerInfoPacketMod(target.getDisguisedName(), -1, craft.getPublicProfile(), 4).sendToPlayer(viewer);
            }
        });
    }
}

package net.frozenorb.qlib.protocol;

import com.github.retrooper.packetevents.event.*;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientKeepAlive;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerKeepAlive;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import net.minecraft.server.v1_8_R3.MinecraftServer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public class PingAdapter extends PacketListenerAbstract implements Listener {
    private record Probe(Object session, long id, long sentAt) {}
    private static final Map<UUID, Probe> pending = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> ping = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> lastReply = new ConcurrentHashMap<>();

    public PingAdapter() {
        super(PacketListenerPriority.MONITOR);
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.isCancelled() || event.getPacketType() != PacketType.Play.Server.KEEP_ALIVE) return;
        User user = event.getUser();
        if (user.getUUID() != null) {
            sent(user.getUUID(), user, new WrapperPlayServerKeepAlive(event).getId(), System.nanoTime());
        }
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.isCancelled() || event.getPacketType() != PacketType.Play.Client.KEEP_ALIVE) return;
        User user = event.getUser();
        if (user.getUUID() != null) {
            reply(user.getUUID(), user, new WrapperPlayClientKeepAlive(event).getId(),
                    System.nanoTime(), MinecraftServer.currentTick);
        }
    }

    static void sent(UUID player, Object session, long id, long now) {
        pending.put(player, new Probe(session, id, now));
    }

    static void reply(UUID player, Object session, long id, long now, int tick) {
        pending.computeIfPresent(player, (key, probe) -> {
            if (probe.session != session || probe.id != id) return probe;
            ping.put(key, (int) TimeUnit.NANOSECONDS.toMillis(now - probe.sentAt));
            lastReply.put(key, tick);
            return null;
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        pending.remove(id);
        ping.remove(id);
        lastReply.remove(id);
    }

    public static void clear() {
        pending.clear();
        ping.clear();
        lastReply.clear();
    }

    public static int getAveragePing() {
        return (int) ping.values().stream().mapToInt(Integer::intValue).average().orElse(0);
    }

    public static Map<UUID, Integer> getPing() { return ping; }
    public static Map<UUID, Integer> getLastReply() { return lastReply; }
}

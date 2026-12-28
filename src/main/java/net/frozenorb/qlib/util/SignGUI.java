package net.frozenorb.qlib.util;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientUpdateSign;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerOpenSignEditor;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonParseException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

public class SignGUI extends PacketListenerAbstract implements Listener {
    private record Session(Player player, Location location, Vector3i position, SignGUIListener response) {}
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();
    private final Plugin plugin;

    public SignGUI(Plugin plugin) {
        this.plugin = plugin;
        PacketEvents.getAPI().getEventManager().registerListener(this);
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.isCancelled() || event.getPacketType() != PacketType.Play.Client.UPDATE_SIGN) return;
        UUID id = event.getUser().getUUID();
        Session session = id == null ? null : sessions.get(id);
        if (session == null || event.getPlayer() != session.player) return;
        WrapperPlayClientUpdateSign sign = new WrapperPlayClientUpdateSign(event);
        if (!session.position.equals(sign.getBlockPosition())) return;
        event.setCancelled(true);
        String[] lines = sign.getTextLines().clone();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!sessions.remove(id, session) || !restore(session)) return;
            for (int i = 0; i < lines.length; i++) lines[i] = plainText(lines[i]);
            if (session.response != null) session.response.onSignDone(session.player, lines);
        });
    }

    static String plainText(String line) {
        // Native 1.8 strings and ViaRewind text components both encode the sign as JSON.
        if (line == null || line.isEmpty()) return "";
        if (line.charAt(0) != '"' && line.charAt(0) != '{') return line;
        try {
            JsonElement value = new JsonParser().parse(line);
            if (value.isJsonObject()) value = value.getAsJsonObject().get("text");
            return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
        } catch (JsonParseException malformed) {
            return line;
        }
    }

    public void open(Player player, String[] defaultText, SignGUIListener response) {
        if (!Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(plugin, () -> open(player, defaultText, response));
            return;
        }
        UUID id = player.getUniqueId();
        if (Bukkit.getPlayer(id) != player) return;
        Session old = sessions.remove(id);
        if (old != null) restore(old);
        Location loc = player.getLocation();
        Vector3i pos = new Vector3i(loc.getBlockX(), 0, loc.getBlockZ());
        Location target = new Location(loc.getWorld(), pos.x, pos.y, pos.z);
        String[] lines = {"", "", "", ""};
        if (defaultText != null) {
            for (int i = 0; i < Math.min(defaultText.length, 4); i++) {
                if (defaultText[i] != null) lines[i] = defaultText[i];
            }
        }
        Session session = new Session(player, target, pos, response);
        sessions.put(id, session);
        player.sendBlockChange(target, Material.SIGN_POST, (byte) 0);
        player.sendSignChange(target, lines);
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, new WrapperPlayServerOpenSignEditor(pos, true));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (sessions.remove(id, session)) restore(session);
        }, 20L * 120);
    }

    private boolean restore(Session session) {
        Player player = session.player;
        Location loc = session.location;
        if (Bukkit.getPlayer(player.getUniqueId()) != player || player.getWorld() != loc.getWorld()) return false;
        if (player.getWorld().isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) {
            Block actual = loc.getBlock();
            player.sendBlockChange(loc, actual.getType(), actual.getData());
        }
        return true;
    }

    @EventHandler public void onQuit(PlayerQuitEvent event) { sessions.remove(event.getPlayer().getUniqueId()); }
    @EventHandler public void onWorldChange(PlayerChangedWorldEvent event) { sessions.remove(event.getPlayer().getUniqueId()); }

    public void destroy() {
        PacketEvents.getAPI().getEventManager().unregisterListener(this);
        HandlerList.unregisterAll(this);
        sessions.values().forEach(this::restore);
        sessions.clear();
    }

    public interface SignGUIListener {
        void onSignDone(Player player, String[] lines);
    }
}

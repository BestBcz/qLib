package net.frozenorb.qlib.tab;

import net.frozenorb.qlib.qLib;
import com.mojang.authlib.GameProfile;
import com.github.retrooper.packetevents.PacketEvents;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TabUtils {

    private static final Map<String, GameProfile> cache = new ConcurrentHashMap<>();

    public static boolean is18(Player player) {
        var version = PacketEvents.getAPI().getPlayerManager().getClientVersion(player);
        return version == null || version.getProtocolVersion() > 5;
    }

    public static GameProfile getOrCreateProfile(String name, UUID id) {
        GameProfile player = cache.get(name);
        if (player == null) {
            player = new GameProfile(id, name);
            player.getProperties().putAll(FrozenTabHandler.getDefaultPropertyMap());
            cache.put(name, player);
        }
        return player;
    }

    public static GameProfile getOrCreateProfile(String name) {
        return TabUtils.getOrCreateProfile(name, new UUID(qLib.RANDOM.nextLong(), qLib.RANDOM.nextLong()));
    }
}


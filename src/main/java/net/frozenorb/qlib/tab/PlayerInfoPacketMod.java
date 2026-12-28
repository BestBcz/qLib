package net.frozenorb.qlib.tab;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfo;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfo.Action;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfo.PlayerData;
import com.mojang.authlib.GameProfile;
import java.util.List;
import org.bukkit.entity.Player;

public final class PlayerInfoPacketMod {
    private final Action action;
    private final UserProfile profile;
    private final int ping;

    public PlayerInfoPacketMod(String name, int ping, GameProfile profile, int action) {
        this.action = Action.values()[action];
        this.ping = ping;
        List<TextureProperty> textures = profile.getProperties().values().stream()
                .map(p -> new TextureProperty(p.getName(), p.getValue(), p.getSignature())).toList();
        this.profile = new UserProfile(profile.getId(), name, textures);
    }

    public void sendToPlayer(Player player) {
        PlayerData data = new PlayerData(null, profile, GameMode.SURVIVAL, ping);
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, new WrapperPlayServerPlayerInfo(action, data));
    }
}

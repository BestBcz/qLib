package net.frozenorb.qlib.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.util.LegacyComponent;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams.*;
import java.util.Collection;
import java.util.List;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

public final class ScoreboardTeamPacketMod {
    private static final String SOURCE = "ScoreboardTeamPacketMod";
    private final String name;
    private final String prefix;
    private final String suffix;
    private final TeamMode mode;
    private final List<String> members;

    public ScoreboardTeamPacketMod(String name, String prefix, String suffix, Collection<String> players, int mode) {
        this.name = ScoreboardTextSanitizer.sanitizeTeamName(SOURCE, name);
        this.prefix = ScoreboardTextSanitizer.sanitizeTeamPart(SOURCE, "prefix", this.name, prefix);
        this.suffix = ScoreboardTextSanitizer.sanitizeTeamPart(SOURCE, "suffix", this.name, suffix);
        this.mode = TeamMode.values()[mode];
        this.members = players == null ? List.of() : players.stream()
                .map(entry -> ScoreboardTextSanitizer.sanitizeTeamEntry(SOURCE, this.name, entry)).toList();
    }

    public ScoreboardTeamPacketMod(String name, Collection<String> players, int mode) {
        this(name, "", "", players, mode);
    }

    public void sendToPlayer(Player player) {
        if (player == null || !player.isOnline()) return;
        ScoreBoardTeamInfo info = null;
        if (mode == TeamMode.CREATE || mode == TeamMode.UPDATE) {
            info = new ScoreBoardTeamInfo(new LegacyComponent(name), new LegacyComponent(prefix), new LegacyComponent(suffix),
                    NameTagVisibility.ALWAYS, CollisionRule.ALWAYS, NamedTextColor.WHITE, OptionData.ALL);
        }
        // Cached team descriptions are shared. A wrapper carries its own viewer-specific buffer.
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, new WrapperPlayServerTeams(name, mode, info, members));
    }
}

package net.frozenorb.qlib.nametag;

import java.util.ArrayList;

import net.frozenorb.qlib.packet.ScoreboardTeamPacketMod;
import net.frozenorb.qlib.packet.ScoreboardTextSanitizer;

public final class NametagInfo {

    private final String name;
    private final String prefix;
    private final String suffix;
    private final ScoreboardTeamPacketMod teamAddPacket;

    protected NametagInfo(String name, String prefix, String suffix) {
        this.name = ScoreboardTextSanitizer.clampTeamName(name, ScoreboardTextSanitizer.MAX_TEAM_NAME_LENGTH);
        this.prefix = ScoreboardTextSanitizer.clamp(prefix, ScoreboardTextSanitizer.MAX_TEAM_PART_LENGTH);
        this.suffix = ScoreboardTextSanitizer.clamp(suffix, ScoreboardTextSanitizer.MAX_TEAM_PART_LENGTH);
        this.teamAddPacket = new ScoreboardTeamPacketMod(this.name, this.prefix, this.suffix, new ArrayList<>(), 0);
    }

    public boolean equals(Object other) {
        if (other instanceof NametagInfo) {
            NametagInfo otherNametag = (NametagInfo)other;
            return this.name.equals(otherNametag.name) && this.prefix.equals(otherNametag.prefix) && this.suffix.equals(otherNametag.suffix);
        }
        return false;
    }

    public String getName() {
        return this.name;
    }

    public String getPrefix() {
        return this.prefix;
    }

    public String getSuffix() {
        return this.suffix;
    }

    public ScoreboardTeamPacketMod getTeamAddPacket() {
        return this.teamAddPacket;
    }
}

package net.frozenorb.qlib.tab;

import net.frozenorb.qlib.packet.ScoreboardTeamPacketMod;
import net.frozenorb.qlib.packet.ScoreboardTextSanitizer;
import com.github.retrooper.packetevents.PacketEvents;
import net.minecraft.server.v1_8_R3.EntityPlayer;
import com.mojang.authlib.GameProfile;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerListHeaderAndFooter;

import java.util.*;

public final class FrozenTab {

    private final Player player;
    private final Map<String, String> previousNames = new HashMap<>();
    private final Map<String, Integer> previousPings = new HashMap<>();
    private String lastHeader = "{\"translate\":\"\"}";
    private String lastFooter = "{\"translate\":\"\"}";
    private final Set<String> createdTeams = new HashSet<>();
    private TabLayout initialLayout;
    private boolean initiated = false;
    private final StringBuilder removeColorCodesBuilder = new StringBuilder();

    public FrozenTab(Player player) {
        this.player = player;
    }

    private void createAndAddMember(String name, String member) {
        ScoreboardTeamPacketMod scoreboardTeamAdd = new ScoreboardTeamPacketMod("$" + name, "", "", Collections.singletonList(member), 0);
        scoreboardTeamAdd.sendToPlayer(this.player);
    }

    private void init() {
        if (!this.initiated) {
            this.initiated = true;
            TabLayout initialLayout = TabLayout.createEmpty(this.player);
            if (!initialLayout.is18()) {
                for (Player n : Bukkit.getOnlinePlayers()) {
                    if (player.canSee(n)) this.updateTabList(n.getDisguisedName(), -1, ((CraftPlayer)n).getPublicProfile(), 4);
                }
            }
            for (String s : initialLayout.getTabNames()) {
                this.updateTabList(s, -1, 0);
                String teamName = s.replaceAll("\u00a7", "");
                if (this.createdTeams.contains(teamName)) continue;
                this.createAndAddMember(teamName, s);
                this.createdTeams.add(teamName);
            }
            this.initialLayout = initialLayout;
        }
    }

    private void updateScore(String score, String prefix, String suffix) {
        ScoreboardTeamPacketMod scoreboardTeamModify = new ScoreboardTeamPacketMod(score, prefix, suffix, null, 2);
        scoreboardTeamModify.sendToPlayer(this.player);
    }

    private void updateTabList(String name, int ping, int action) {
        this.updateTabList(name, ping, TabUtils.getOrCreateProfile(name), action);
    }

    private void updateTabList(String name, int ping, GameProfile profile, int action) {
        PlayerInfoPacketMod playerInfoPacketMod = new PlayerInfoPacketMod(name, ping, profile, action);
        playerInfoPacketMod.sendToPlayer(this.player);
    }

    protected void update() {

        if (FrozenTabHandler.getLayoutProvider() != null) {
            TabLayout tabLayout = FrozenTabHandler.getLayoutProvider().provide(this.player);
            if (tabLayout == null) {
                if (this.initiated) {
                    this.reset();
                }
                return;
            }
            this.init();
            for (int y = 0; y < TabLayout.HEIGHT; ++y) {
                for (int x = 0; x < TabLayout.WIDTH; ++x) {
                    String entry = tabLayout.getStringAt(x, y);
                    int ping = -1 + tabLayout.getPingAt(x, y);
                    String entryName = this.initialLayout.getStringAt(x, y);
                    this.removeColorCodesBuilder.setLength(0);
                    this.removeColorCodesBuilder.append('$');
                    this.removeColorCodesBuilder.append(entryName);
                    int j = 0;
                    for (int i = 0; i < this.removeColorCodesBuilder.length(); ++i) {
                        if ('\u00a7' == this.removeColorCodesBuilder.charAt(i)) continue;
                        this.removeColorCodesBuilder.setCharAt(j++, this.removeColorCodesBuilder.charAt(i));
                    }
                    this.removeColorCodesBuilder.delete(j, this.removeColorCodesBuilder.length());
                    String teamName = this.removeColorCodesBuilder.toString();
                    if (this.previousNames.containsKey(entryName)) {
                        if (!this.previousNames.get(entryName).equals(entry)) {
                            this.update(entryName, teamName, entry, ping);
                            continue;
                        }
                    } else {
                        this.update(entryName, teamName, entry, ping);
                        continue;
                    }
                    if (!this.previousPings.containsKey(entryName) || this.pingToBars(this.previousPings.get(entryName)) == this.pingToBars(ping)) continue;
                    this.updateTabList(entryName, ping, 2);
                    this.previousPings.put(entryName, ping);
                }
            }
            boolean sendHeader = false;
            boolean sendFooter = false;
            String header = tabLayout.getHeader();
            String footer = tabLayout.getFooter();
            if (!header.equals(this.lastHeader)) {
                sendHeader = true;
            }
            if (!footer.equals(this.lastFooter)) {
                sendFooter = true;
            }
            if (tabLayout.is18() && (sendHeader || sendFooter)) {
                PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                        new WrapperPlayServerPlayerListHeaderAndFooter(header, footer));
                this.lastHeader = header;
                this.lastFooter = footer;
            }
        }
    }

    private void reset() {
        this.initiated = false;
        for (String s : this.initialLayout.getTabNames()) {
            this.updateTabList(s, -1, 4);
        }
        for (String name : createdTeams) {
            new ScoreboardTeamPacketMod("$" + name, Collections.emptyList(), 1).sendToPlayer(player);
        }
        createdTeams.clear();
        previousNames.clear();
        previousPings.clear();
        if (initialLayout.is18()) {
            lastHeader = lastFooter = TabLayout.EMPTY_TAB_HEADERFOOTER;
            PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                    new WrapperPlayServerPlayerListHeaderAndFooter(lastHeader, lastFooter));
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!player.canSee(online)) continue;
            EntityPlayer handle = ((CraftPlayer) online).getHandle();
            this.updateTabList(online.getDisguisedName(), handle.ping, ((CraftPlayer) online).getPublicProfile(), 0);
        }
    }

    static String[] formatEntryParts(String entry) {
        if (entry == null || entry.isEmpty()) {
            return new String[]{"", ""};
        }
        if (entry.length() <= 16) {
            return new String[]{ScoreboardTextSanitizer.clamp(entry, 16), ""};
        }
        int split = 16;
        if (Character.isHighSurrogate(entry.charAt(split - 1)) && Character.isLowSurrogate(entry.charAt(split))) {
            split--;
        }
        if (split > 0 && entry.charAt(split - 1) == ChatColor.COLOR_CHAR) {
            split--;
        }
        String prefix = ScoreboardTextSanitizer.clamp(entry.substring(0, split), 16);
        String suffixBody = entry.substring(split);
        if (suffixBody.isEmpty()) {
            return new String[]{prefix, ""};
        }
        String lastColors = ChatColor.getLastColors(prefix);
        String suffixPrefix = lastColors.isEmpty() ? ChatColor.RESET.toString() : lastColors;
        suffixPrefix = ScoreboardTextSanitizer.clamp(suffixPrefix, 16);
        int maxSuffixBody = Math.max(0, 16 - suffixPrefix.length());
        String suffix = suffixPrefix + ScoreboardTextSanitizer.clamp(suffixBody, maxSuffixBody);
        return new String[]{prefix, suffix};
    }

    private void update(String entryName, String teamName, String entry, int ping) {
        String[] entryStrings = formatEntryParts(entry);
        String prefix = entryStrings[0];
        String suffix = entryStrings[1];
        this.updateScore(teamName, prefix, suffix);
        this.updateTabList(entryName, ping, 2);
        this.previousNames.put(entryName, entry);
        this.previousPings.put(entryName, ping);
    }

    private int pingToBars(int ping) {
        if (ping < 0) {
            return 5;
        }
        if (ping < 150) {
            return 0;
        }
        if (ping < 300) {
            return 1;
        }
        if (ping < 600) {
            return 2;
        }
        if (ping < 1000) {
            return 3;
        }
        if (ping < 32767) {
            return 4;
        }
        return 5;
    }

    public boolean isInitiated() {
        return this.initiated;
    }
}

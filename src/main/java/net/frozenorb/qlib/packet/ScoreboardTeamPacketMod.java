package net.frozenorb.qlib.packet;

import lombok.SneakyThrows;
import net.minecraft.server.v1_7_R4.PacketPlayOutScoreboardTeam;
import org.bukkit.craftbukkit.v1_7_R4.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.util.Collection;

public final class ScoreboardTeamPacketMod {
    private final PacketPlayOutScoreboardTeam packet = new PacketPlayOutScoreboardTeam();
    private static Field aField;
    private static Field bField;
    private static Field cField;
    private static Field dField;
    private static Field eField;
    private static Field fField;
    private static Field gField;

    public ScoreboardTeamPacketMod(String name, String prefix, String suffix, Collection<String> players, int paramInt) {
        String safeName = ScoreboardTextSanitizer.sanitizeTeamName("ScoreboardTeamPacketMod", name);
        try {
            aField.set(this.packet, safeName);
            fField.set(this.packet, paramInt);
            if (paramInt == 0 || paramInt == 2) {
                String safePrefix = ScoreboardTextSanitizer.sanitizeTeamPart("ScoreboardTeamPacketMod", "prefix", safeName, prefix);
                String safeSuffix = ScoreboardTextSanitizer.sanitizeTeamPart("ScoreboardTeamPacketMod", "suffix", safeName, suffix);
                bField.set(this.packet, safeName);
                cField.set(this.packet, safePrefix);
                dField.set(this.packet, safeSuffix);
                gField.set(this.packet, 3);
            }
        }
        catch (Exception e) {
            e.printStackTrace();
        }
        if (paramInt == 0) {
            this.addAll(safeName, players);
        }
    }

    public ScoreboardTeamPacketMod(String name, Collection<String> players, int paramInt) {
        String safeName = ScoreboardTextSanitizer.sanitizeTeamName("ScoreboardTeamPacketMod", name);
        try {
            gField.set(this.packet, 3);
            aField.set(this.packet, safeName);
            fField.set(this.packet, paramInt);
        }
        catch (Exception e) {
            e.printStackTrace();
        }
        this.addAll(safeName, players);
    }

    @SneakyThrows
    public void sendToPlayer(Player bukkitPlayer) {
        if (!(bukkitPlayer instanceof CraftPlayer)) {
            return;
        }
        net.minecraft.server.v1_7_R4.EntityPlayer handle = ((CraftPlayer) bukkitPlayer).getHandle();
        if (handle == null || handle.playerConnection == null) {
            return;
        }
        handle.playerConnection.sendPacket(this.packet);
    }

    @SuppressWarnings("unchecked")
    private void addAll(String safeName, Collection<String> col) {
        if (col == null) {
            return;
        }
        try {
            Collection<String> target = (Collection<String>) eField.get(this.packet);
            for (String entry : col) {
                target.add(ScoreboardTextSanitizer.sanitizeTeamEntry("ScoreboardTeamPacketMod", safeName, entry));
            }
        }
        catch (Exception e) {
            e.printStackTrace();
        }
    }

    static {
        try {
            aField = PacketPlayOutScoreboardTeam.class.getDeclaredField("a");
            bField = PacketPlayOutScoreboardTeam.class.getDeclaredField("b");
            cField = PacketPlayOutScoreboardTeam.class.getDeclaredField("c");
            dField = PacketPlayOutScoreboardTeam.class.getDeclaredField("d");
            eField = PacketPlayOutScoreboardTeam.class.getDeclaredField("e");
            fField = PacketPlayOutScoreboardTeam.class.getDeclaredField("f");
            gField = PacketPlayOutScoreboardTeam.class.getDeclaredField("g");
            aField.setAccessible(true);
            bField.setAccessible(true);
            cField.setAccessible(true);
            dField.setAccessible(true);
            eField.setAccessible(true);
            fField.setAccessible(true);
            gField.setAccessible(true);
        }
        catch (Exception e) {
            e.printStackTrace();
        }
    }
}


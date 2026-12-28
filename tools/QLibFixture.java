import java.nio.file.Files;
import net.minecraft.server.v1_8_R3.IScoreboardCriteria;
import net.minecraft.server.v1_8_R3.PacketPlayOutScoreboardScore;
import net.minecraft.server.v1_8_R3.PacketPlayOutScoreboardObjective;
import net.minecraft.server.v1_8_R3.Scoreboard;
import net.minecraft.server.v1_8_R3.ScoreboardScore;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.HashMap;
import net.frozenorb.qlib.qLib;
import net.frozenorb.qlib.boss.FrozenBossBarHandler;
import net.frozenorb.qlib.hologram.FrozenHologramHandler;
import net.frozenorb.qlib.hologram.construct.Hologram;
import net.frozenorb.qlib.packet.ScoreboardTeamPacketMod;
import net.frozenorb.qlib.protocol.event.PlayerCloseInventoryEvent;
import net.frozenorb.qlib.protocol.event.PlayerOpenInventoryEvent;
import net.frozenorb.qlib.tab.FrozenTabHandler;
import net.frozenorb.qlib.tab.TabLayout;
import net.frozenorb.qlib.tab.TabUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

/** Loaded only by r3-test.py in an empty server directory. */
public class QLibFixture extends JavaPlugin implements Listener {
    private final Map<UUID, Integer> opened = new HashMap<>(), closed = new HashMap<>();
    private Hologram hologram;

    @Override public void onLoad() {
        try {
            Path folder = Path.of("plugins/qLib");
            Files.createDirectories(folder);
            Files.writeString(folder.resolve("config.yml"),
                    "testing: true\nRedis:\n  Host: 127.0.0.2\nBackboneRedis:\n  Host: 127.0.0.3\n" +
                    "UUIDCache:\n  Backend: net.frozenorb.qlib.uuid.impl.BukkitUUIDCache\n",
                    java.nio.file.StandardOpenOption.CREATE_NEW);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Override public void onEnable() {
        if (!qLib.testing) throw new AssertionError("testing disabled");
        Bukkit.getPluginManager().registerEvents(this, this);
    }

    @EventHandler public void opened(PlayerOpenInventoryEvent event) {
        record(event.getPlayer(), opened, "OPEN");
    }
    @EventHandler public void closed(PlayerCloseInventoryEvent event) {
        record(event.getPlayer(), closed, "CLOSE");
    }

    private void record(Player player, Map<UUID, Integer> count, String msg) {
        if (!Bukkit.isPrimaryThread()) throw new AssertionError("async event");
        player.sendMessage("INV_" + msg + count.merge(player.getUniqueId(), 1, Integer::sum));
    }

    @Override public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args[0].equals("create")) {
            Player anchor = Bukkit.getPlayerExact("Test47");
            Scoreboard board = new Scoreboard();
            var objective = board.registerObjective("guard", IScoreboardCriteria.b);
            var score = new ScoreboardScore(board, objective, "SharedScoreEntry123456789");
            score.setScore(72);
            var shared = new PacketPlayOutScoreboardScore(score);
            hologram = FrozenHologramHandler.createHologram().at(anchor.getLocation()).addLines("QLIB_HOLO").build();
            hologram.send();
            FrozenTabHandler.setLayoutProvider(player -> {
                TabLayout layout = TabLayout.create(player);
                layout.set(0, 0, "QLIB_TAB", 35);
                layout.setHeader("QLIB_HEADER");
                return layout;
            });
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (TabUtils.is18(p) != (p == anchor)) throw new AssertionError(p.getName());
                // Query the actual mixed-client world, including the layer above the legacy carpet plane.
                var owner = ((org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer) p).getHandle();
                int x = anchor.getLocation().getBlockX(), z = anchor.getLocation().getBlockZ();
                p.getWorld().getBlockAt(x, 64, z).setType(org.bukkit.Material.STONE, false);
                p.getWorld().getBlockAt(x, 65, z).setType(org.bukkit.Material.CARPET, false);
                var above = new net.minecraft.server.v1_8_R3.AxisAlignedBB(x + .1, 65.02, z + .1, x + .9, 65.03, z + .9);
                if (owner.world.getCubes(owner, above).isEmpty() == (p == anchor)) {
                    throw new AssertionError("wrong client collision shape for " + p.getName());
                }
                owner.playerConnection.sendPacket(new PacketPlayOutScoreboardObjective(objective, 0));
                owner.playerConnection.sendPacket(shared);
                FrozenBossBarHandler.setBossBar(p, "QLIB_BAR", .5f);
                new ScoreboardTeamPacketMod("LongTeamNameExceeding16", "01234567890123456", "qSuffix",
                        java.util.List.of("qEntry"), 0).sendToPlayer(p);
                qLib.getInstance().getSignGUI().open(p, new String[]{"LineA"}, (player, lines) -> {
                    if (!Bukkit.isPrimaryThread()) throw new AssertionError("async sign");
                    player.sendMessage("SIGN_" + lines[0] + "_OK");
                });
            }
        } else if (args[0].equals("change")) {
            hologram.setLine(0, "QLIB_NEW");
            for (Player p : Bukkit.getOnlinePlayers()) FrozenBossBarHandler.setBossBar(p, "BAR_NEW", .25f);
        } else if (args[0].equals("remove")) {
            hologram.removeLine(0);
            hologram.destroy();
            FrozenTabHandler.setLayoutProvider(p -> null);
            for (Player p : Bukkit.getOnlinePlayers()) {
                FrozenBossBarHandler.removeBossBar(p);
                new ScoreboardTeamPacketMod("LongTeamNameExceeding16", java.util.List.of(), 1).sendToPlayer(p);
            }
        }
        Bukkit.getScheduler().runTaskLater(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage("DONE_" + args[0]);
        }, 12L);
        return true;
    }
}

package net.frozenorb.qlib.hologram.type;


import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import lombok.Getter;
import net.frozenorb.qlib.hologram.packet.v1_8.Minecraft18HologramPacketProvider;
import net.frozenorb.qlib.hologram.builder.HologramBuilder;
import net.frozenorb.qlib.hologram.construct.Hologram;
import net.frozenorb.qlib.hologram.construct.HologramLine;
import net.frozenorb.qlib.qLib;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

public class BaseHologram implements Hologram {

    @Getter private Location location;
    @Getter private Collection<UUID> viewers;

    @Getter private final Set<UUID> currentWatchers = new HashSet<>();

    private List<HologramLine> lines = new ArrayList<>();
    private static final Minecraft18HologramPacketProvider PACKETS = new Minecraft18HologramPacketProvider();
    private final Map<UUID, int[]> sent = new HashMap<>();

    public BaseHologram(HologramBuilder builder) {

        if (builder.getLocation() == null) {
            throw new IllegalArgumentException("Please provide a location for the hologram using HologramBuilder#at(Location)");
        }

        this.viewers = builder.getViewers() == null ? null : new HashSet<>(builder.getViewers());
        this.location = builder.getLocation();

        builder.getLines().forEach(line -> this.lines.add(new HologramLine(line)));

    }

    public void send() {
        Collection<UUID> viewers = this.viewers;

        if (viewers == null) {
            viewers = Bukkit.getServer().getOnlinePlayers().stream().map(Player::getUniqueId).collect(Collectors.toList());
        }

        viewers.stream().filter(viewer -> Bukkit.getServer().getPlayer(viewer) != null).map(Bukkit.getServer()::getPlayer).forEach(this::show);
    }


    public void destroy() {
        for (UUID id : new HashSet<>(currentWatchers)) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) destroy0(player);
            else forget(id);
        }
    }

    @Override
    public void delete() {
        this.destroy();
    }

    @Override
    public void move(Location location) {
        for (UUID id : new HashSet<>(currentWatchers)) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) destroy0(player);
            else forget(id);
        }
        this.location = location;
        this.update();
    }


    public void addLines(String... lines) {

        for (String line : lines) {
            this.lines.add(new HologramLine(line));
        }

        this.update();
    }

    @Override
    public void removeLine(int paramVarArgs) {
        this.lines.remove(paramVarArgs);

        this.update();
    }


    public void setLine(int index, String line) {

        if (index > this.lines.size() - 1) {
            this.lines.add(new HologramLine(line));
        } else if (this.lines.get(index) != null) {
            this.lines.get(index).setText(line);
        } else {
            this.lines.set(index, new HologramLine(line));
        }

        this.update();
    }


    public void setLines(Collection<String> lines) {
        Collection<UUID> viewers = this.viewers;

        if (viewers == null) {
            viewers = qLib.getInstance().getServer().getOnlinePlayers().stream().map(Player::getUniqueId).collect(Collectors.toList());
        }

        viewers.stream().filter(viewer -> qLib.getInstance().getServer().getPlayer(viewer) != null).map(qLib.getInstance().getServer()::getPlayer).forEach(this::destroy0);

        this.lines.clear();

        lines.forEach(line -> this.lines.add(new HologramLine(line)));

        this.update();
    }


    public List<String> getLines() {

        List<String> lines = new ArrayList<>();

        for (HologramLine line : this.lines) {
            lines.add(line.getText());
        }

        return lines;
    }

    public List<HologramLine> getRawLines() {
        return this.lines;
    }

    public void show(Player player) {
        if (!canShow(player)) return;
        destroy0(player);
        Location next = location.clone().add(0, lines.size() * 0.23D, 0);
        for (HologramLine line : lines) {
            PACKETS.getPacketsFor(next, line).sendToPlayer(player);
            next.subtract(0, 0.23D, 0);
        }
        sent.put(player.getUniqueId(), lineIds());
        currentWatchers.add(player.getUniqueId());
    }

    private boolean canShow(Player player) {
        return player.isOnline() && player.getWorld().equals(location.getWorld())
                && (viewers == null || viewers.contains(player.getUniqueId()));
    }

    private int[] lineIds() {
        return lines.stream().mapToInt(HologramLine::getSkullId).toArray();
    }

    public void forget(UUID id) {
        currentWatchers.remove(id);
        sent.remove(id);
    }

    public void destroy0(Player player) {
        int[] previous = sent.get(player.getUniqueId());
        forget(player.getUniqueId());
        if (previous != null && previous.length > 0 && player.isOnline()) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(player, new WrapperPlayServerDestroyEntities(previous));
        }
    }

    public void update() {
        for (Player player : Bukkit.getOnlinePlayers()) update(player);
    }

    public void update(Player player) {
        if (!canShow(player)) {
            destroy0(player);
            return;
        }
        if (!Arrays.equals(sent.get(player.getUniqueId()), lineIds())) {
            show(player);
            return;
        }
        for (HologramLine line : lines) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                    new WrapperPlayServerEntityMetadata(line.getSkullId(), Minecraft18HologramPacketProvider.metadata(line)));
        }
    }
}

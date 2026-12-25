package net.frozenorb.qlib.nametag;

import com.google.common.base.Preconditions;
import com.google.common.primitives.Ints;
import net.frozenorb.qlib.qLib;
import net.frozenorb.qlib.packet.ScoreboardTeamPacketMod;
import net.frozenorb.qlib.packet.ScoreboardTextSanitizer;
import org.bukkit.craftbukkit.v1_7_R4.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

public class FrozenNametagHandler {

    public static final Map<UUID, Map<UUID, NametagInfo>> teamMap = new ConcurrentHashMap<>(); // prob change to uuid ok
    private static final List<NametagInfo> registeredTeams = new CopyOnWriteArrayList<>();
    private static final Map<NametagKey, NametagInfo> registeredTeamLookup = new ConcurrentHashMap<>();
    private static final Object teamCreateLock = new Object();
    private static final AtomicInteger teamCreateIndex = new AtomicInteger(1);
    private static final List<NametagProvider> providers = new CopyOnWriteArrayList<>();
    private static boolean nametagRestrictionEnabled = false;
    private static String nametagRestrictBypass = "";
    private static boolean initiated = false;
    private static boolean async = true;
    private static int updateInterval = 2; //surely that cant be just it idk lets try yes yes

    private FrozenNametagHandler() {
    }

    public static void init() {
        if (qLib.getInstance().getConfig().getBoolean("disableNametags", false)) {
            return;
        }

        Preconditions.checkState(!FrozenNametagHandler.initiated);
        FrozenNametagHandler.initiated = true;
        FrozenNametagHandler.nametagRestrictionEnabled = qLib.getInstance().getConfig().getBoolean("NametagPacketRestriction.Enabled", false);
        FrozenNametagHandler.nametagRestrictBypass = qLib.getInstance().getConfig().getString("NametagPacketRestriction.BypassPrefix").replace("&", "§");
        new NametagThread().start();
        qLib.getInstance().getServer().getPluginManager().registerEvents(new NametagListener(), qLib.getInstance());
        registerProvider(new NametagProvider.DefaultNametagProvider());
    }

    public static void registerProvider(NametagProvider newProvider) {
        synchronized (providers) {
            List<NametagProvider> updated = new ArrayList<>(providers);
            updated.add(newProvider);
            updated.sort((a, b) -> Ints.compare(b.getWeight(), a.getWeight()));
            providers.clear();
            providers.addAll(updated);
        }
    }

    public static void reloadPlayer(Player toRefresh) {
        NametagUpdate update = new NametagUpdate(toRefresh.getUniqueId());
        if (FrozenNametagHandler.async) {
            NametagThread.getPendingUpdates().put(update, true);
        }
        else {
            applyUpdate(update);
        }
    }

    public static void reloadOthersFor(Player refreshFor) {
        for (Player toRefresh : qLib.getInstance().getServer().getOnlinePlayers()) {
            if (refreshFor == toRefresh) {
                continue;
            }
            reloadPlayer(toRefresh, refreshFor);
        }
    }

    public static void reloadPlayer(Player toRefresh, Player refreshFor) {
        NametagUpdate update = new NametagUpdate(toRefresh.getUniqueId(), refreshFor.getUniqueId());
        if (FrozenNametagHandler.async) {
            NametagThread.getPendingUpdates().put(update, true);
        }
        else {
            applyUpdate(update);
        }
    }

    protected static void applyUpdate(NametagUpdate nametagUpdate) {
        Player toRefreshPlayer = qLib.getInstance().getServer().getPlayer(nametagUpdate.getToRefresh()); // does this work with disguises lol idk LOL why dont we just use uuids
        if (toRefreshPlayer == null) {
            return;
        }
        if (nametagUpdate.getRefreshFor() == null) {
            for (Player refreshFor : qLib.getInstance().getServer().getOnlinePlayers()) {
                reloadPlayerInternal(toRefreshPlayer, refreshFor);
            }
        }
        else {
            Player refreshForPlayer = qLib.getInstance().getServer().getPlayer(nametagUpdate.getRefreshFor());
            if (refreshForPlayer != null) {
                reloadPlayerInternal(toRefreshPlayer, refreshForPlayer);
            }
        }
    }

    protected static void reloadPlayerInternal(Player toRefresh, Player refreshFor) {
        if (!refreshFor.hasMetadata("qLibNametag-LoggedIn")) {
            return;
        }

        NametagInfo provided = null;

        int index = 0;
        while (provided == null && index < providers.size()) {
            provided = providers.get(index).fetchNametag(toRefresh, refreshFor);
            index++;
        }
        if (provided == null) return;

        if (!(refreshFor instanceof CraftPlayer)) {
            return;
        }
        net.minecraft.server.v1_7_R4.EntityPlayer refreshHandle = ((CraftPlayer) refreshFor).getHandle();
        if (refreshHandle == null || refreshHandle.playerConnection == null || refreshHandle.playerConnection.networkManager == null) {
            return;
        }

        int version = refreshHandle.playerConnection.networkManager.getVersion();
        if (version > 5 && nametagRestrictionEnabled) {
            String prefix = provided.getPrefix();

            if (prefix != null && !prefix.equalsIgnoreCase(nametagRestrictBypass)) {
                return;
            }
        }

        Map<UUID, NametagInfo> infoMap = teamMap.computeIfAbsent(refreshFor.getUniqueId(), id -> new ConcurrentHashMap<>());

        new ScoreboardTeamPacketMod(provided.getName(), Collections.singletonList(toRefresh.getName()), 3).sendToPlayer(refreshFor);

        infoMap.put(toRefresh.getUniqueId(), provided);
    }

    public static void initiatePlayer(Player player) {
        for (NametagInfo teamInfo : FrozenNametagHandler.registeredTeams) {
            teamInfo.getTeamAddPacket().sendToPlayer(player);
        }
    }

    protected static NametagInfo getOrCreate(String prefix, String suffix) {
        String safePrefix = ScoreboardTextSanitizer.sanitizeTeamPart("FrozenNametagHandler", "prefix", "", prefix);
        String safeSuffix = ScoreboardTextSanitizer.sanitizeTeamPart("FrozenNametagHandler", "suffix", "", suffix);
        NametagKey key = new NametagKey(safePrefix, safeSuffix);

        NametagInfo existing = registeredTeamLookup.get(key);
        if (existing != null) {
            return existing;
        }

        NametagInfo created;
        synchronized (teamCreateLock) {
            existing = registeredTeamLookup.get(key);
            if (existing != null) {
                return existing;
            }
            created = new NametagInfo(String.valueOf(teamCreateIndex.getAndIncrement()), safePrefix, safeSuffix);
            registeredTeams.add(created);
            registeredTeamLookup.put(key, created);
        }

        ScoreboardTeamPacketMod addPacket = created.getTeamAddPacket();
        qLib instance = qLib.getInstance();
        if (instance != null && instance.getServer() != null) {
            for (Player player : instance.getServer().getOnlinePlayers()) {
                addPacket.sendToPlayer(player);
            }
        }
        return created;
    }

    private static final class NametagKey {
        private final String prefix;
        private final String suffix;

        private NametagKey(String prefix, String suffix) {
            this.prefix = prefix;
            this.suffix = suffix;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof NametagKey)) return false;
            NametagKey that = (NametagKey) o;
            return prefix.equals(that.prefix) && suffix.equals(that.suffix);
        }

        @Override
        public int hashCode() {
            return 31 * prefix.hashCode() + suffix.hashCode();
        }
    }

    protected static Map<UUID, Map<UUID, NametagInfo>> getTeamMap() {
        return FrozenNametagHandler.teamMap;
    }

    public static boolean isNametagRestrictionEnabled() {
        return FrozenNametagHandler.nametagRestrictionEnabled;
    }

    public static void setNametagRestrictionEnabled(boolean nametagRestrictionEnabled) {
        FrozenNametagHandler.nametagRestrictionEnabled = nametagRestrictionEnabled;
    }

    public static String getNametagRestrictBypass() {
        return FrozenNametagHandler.nametagRestrictBypass;
    }

    public static void setNametagRestrictBypass(String nametagRestrictBypass) {
        FrozenNametagHandler.nametagRestrictBypass = nametagRestrictBypass;
    }

    public static boolean isInitiated() {
        return FrozenNametagHandler.initiated;
    }

    public static boolean isAsync() {
        return FrozenNametagHandler.async;
    }

    public static void setAsync(boolean async) {
        FrozenNametagHandler.async = async;
    }

    public static int getUpdateInterval() {
        return FrozenNametagHandler.updateInterval;
    }

    public static void setUpdateInterval(int updateInterval) {
        FrozenNametagHandler.updateInterval = updateInterval;
    }


}
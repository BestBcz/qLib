package net.frozenorb.qlib;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import net.frozenorb.qlib.autoreboot.AutoRebootHandler;
import net.frozenorb.qlib.boss.FrozenBossBarHandler;
import net.frozenorb.qlib.chat.ChatHandler;
import net.frozenorb.qlib.command.FrozenCommandHandler;
import net.frozenorb.qlib.economy.FrozenEconomyHandler;
import net.frozenorb.qlib.event.HalfHourEvent;
import net.frozenorb.qlib.event.HourEvent;
import net.frozenorb.qlib.hologram.FrozenHologramHandler;
import net.frozenorb.qlib.nametag.FrozenNametagHandler;
import net.frozenorb.qlib.protocol.InventoryAdapter;
import net.frozenorb.qlib.protocol.LagCheck;
import net.frozenorb.qlib.protocol.PingAdapter;
import net.frozenorb.qlib.redis.RedisCommand;
import net.frozenorb.qlib.redstone.RedstoneListener;
import net.frozenorb.qlib.scoreboard.FrozenScoreboardHandler;
import net.frozenorb.qlib.serialization.*;
import net.frozenorb.qlib.tab.FrozenTabHandler;
import net.frozenorb.qlib.tab.TabAdapter;
import net.frozenorb.qlib.util.ItemUtils;
import net.frozenorb.qlib.util.SignGUI;
import net.frozenorb.qlib.util.TPSUtils;
import net.frozenorb.qlib.uuid.FrozenUUIDCache;
import net.frozenorb.qlib.visibility.FrozenVisibilityHandler;
import net.frozenorb.qlib.xpacket.FrozenXPacketHandler;
import net.frozenorb.qlib.protocol.ClientMovementListener;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.BlockVector;
import org.bukkit.util.Vector;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;

import java.util.Calendar;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class qLib extends JavaPlugin {

    private static qLib instance;
    private long localRedisLastError;
    private long backboneRedisLastError;
    public static boolean testing;
    @Getter private static boolean minehq = true;
    public static final Random RANDOM;

    public static final Gson GSON = (new GsonBuilder()).registerTypeHierarchyAdapter(PotionEffect.class, new PotionEffectAdapter()).registerTypeHierarchyAdapter(ItemStack.class, new ItemStackAdapter()).registerTypeHierarchyAdapter(Location.class, new LocationAdapter()).registerTypeHierarchyAdapter(Vector.class, new VectorAdapter()).registerTypeAdapter(BlockVector.class, new BlockVectorAdapter()).setPrettyPrinting().serializeNulls().create();
    public static final Gson PLAIN_GSON = (new GsonBuilder()).registerTypeHierarchyAdapter(PotionEffect.class, new PotionEffectAdapter()).registerTypeHierarchyAdapter(ItemStack.class, new ItemStackAdapter()).registerTypeHierarchyAdapter(Location.class, new LocationAdapter()).registerTypeHierarchyAdapter(Vector.class, new VectorAdapter()).registerTypeAdapter(BlockVector.class, new BlockVectorAdapter()).serializeNulls().create();

    // public static final Gson GSON;

    //public static final Gson PLAIN_GSON;
    @Getter private SignGUI signGUI;
    private final java.util.List<PacketListenerAbstract> listeners = new java.util.ArrayList<>();
    private ScheduledExecutorService hourExecutor;
    private boolean chatInitialized;
    private JedisPool localJedisPool;
    private JedisPool backboneJedisPool;

    public void onEnable() {
        instance = this;
        testing = this.getConfig().getBoolean("testing", false);
        this.saveDefaultConfig();

        try {
            this.localJedisPool = new JedisPool(new JedisPoolConfig(), this.getConfig().getString("Redis.Host"), 6379, 20000, (this.getConfig().getString("Redis.Password").equals("") ? null : this.getConfig().getString("Redis.Password")), this.getConfig().getInt("Redis.DbId", 0));
        }
        catch (Exception e) {
            this.localJedisPool = null;
            e.printStackTrace();
            this.getLogger().warning("Couldn't connect to a Redis instance at " + this.getConfig().getString("Redis.Host") + ".");
        }
        try {
            this.backboneJedisPool = new JedisPool(new JedisPoolConfig(), this.getConfig().getString("BackboneRedis.Host"), 6379, 20000, (this.getConfig().getString("BackboneRedis.Password").equals("") ? null : this.getConfig().getString("BackboneRedis.Password")), this.getConfig().getInt("BackboneRedis.DbId", 0));
        }
        catch (Exception e) {
            this.backboneJedisPool = null;
            e.printStackTrace();
            this.getLogger().warning("Couldn't connect to a Backbone Redis instance at " + this.getConfig().getString("BackboneRedis.Host") + ".");
        }
        //bridge = this.getConfig().getBoolean("Bridge", true);
        Bukkit.getPluginManager().registerEvents(new ClientMovementListener(), this);
        Bukkit.getOnlinePlayers().forEach(ClientMovementListener::apply);
        FrozenCommandHandler.init();
        FrozenNametagHandler.init();
        FrozenScoreboardHandler.init();
        FrozenUUIDCache.init();
        FrozenXPacketHandler.init();
        FrozenBossBarHandler.init();
        FrozenTabHandler.init();
        AutoRebootHandler.init();
        FrozenVisibilityHandler.init();
        ChatHandler.init();
        chatInitialized = true;
        FrozenHologramHandler.init();
        FrozenCommandHandler.registerAll(this);
        FrozenCommandHandler.registerPackage(this, "net.frozenorb.qlib.chat.commands");
        this.getServer().getScheduler().scheduleSyncRepeatingTask(this, new TPSUtils(), 1L, 1L);
        ItemUtils.load();
        this.getServer().getMessenger().registerOutgoingPluginChannel(this, "BungeeCord");
        InventoryAdapter inventory = new InventoryAdapter();
        PingAdapter ping = new PingAdapter();
        listeners.add(inventory);
        listeners.add(ping);
        listeners.add(new TabAdapter());
        listeners.forEach(PacketEvents.getAPI().getEventManager()::registerListener);
        Bukkit.getPluginManager().registerEvents(inventory, this);
        Bukkit.getPluginManager().registerEvents(ping, this);
        new LagCheck().runTaskTimer(this, 100L, 100L);
        Bukkit.getPluginManager().registerEvents(new RedstoneListener(), this);
        this.setupHourEvents();
        signGUI = new SignGUI(this);
    }

    public void onDisable() {
        if (hourExecutor != null) hourExecutor.shutdownNow();
        if (chatInitialized) ChatHandler.getDetector().close();
        if (signGUI != null) signGUI.destroy();
        for (PacketListenerAbstract listener : listeners) PacketEvents.getAPI().getEventManager().unregisterListener(listener);
        listeners.clear();
        InventoryAdapter.getCurrentlyOpen().clear();
        PingAdapter.clear();
        if (FrozenEconomyHandler.isInitiated()) {
            FrozenEconomyHandler.saveAll();
        }
        if (localJedisPool != null) localJedisPool.close();
        if (backboneJedisPool != null) backboneJedisPool.close();
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public <T> T runRedisCommand(RedisCommand<T> redisCommand) {
        if (testing) {
            return null;
        }
        Jedis jedis = this.localJedisPool.getResource();
        T result = null;
        try {
            result = redisCommand.execute(jedis);
        }
        catch (Exception e) {
            e.printStackTrace();
            this.localRedisLastError = System.currentTimeMillis();
            if (jedis != null) {
                this.localJedisPool.returnBrokenResource(jedis);
                jedis = null;
            }
        }
        finally {
            if (jedis != null) {
                this.localJedisPool.returnResource(jedis);
            }
        }
        return result;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public <T> T runBackboneRedisCommand(RedisCommand<T> redisCommand) {
        if (testing) {
            return null;
        }
        Jedis jedis = this.backboneJedisPool.getResource();
        T result = null;
        try {
            result = redisCommand.execute(jedis);
        }
        catch (Exception e) {
            e.printStackTrace();
            this.backboneRedisLastError = System.currentTimeMillis();
            if (jedis != null) {
                this.backboneJedisPool.returnBrokenResource(jedis);
                jedis = null;
            }
        }
        finally {
            if (jedis != null) {
                this.backboneJedisPool.returnResource(jedis);
            }
        }
        return result;
    }

    @Deprecated
    public long getLocalRedisLastError() {
        return this.localRedisLastError;
    }

    @Deprecated
    public long getBackboneRedisLastError() {
        return this.backboneRedisLastError;
    }

    private void setupHourEvents() {
        hourExecutor = Executors.newSingleThreadScheduledExecutor(new ThreadFactoryBuilder().setNameFormat("qLib - Hour Event Thread").setDaemon(true).build());
        int minOfHour = Calendar.getInstance().get(12);
        int minToHour = 60 - minOfHour;
        int minToHalfHour = minToHour >= 30 ? minToHour : 30 - minOfHour;
        hourExecutor.scheduleAtFixedRate(() -> Bukkit.getScheduler().runTask(this, () -> Bukkit.getPluginManager().callEvent(new HourEvent(Calendar.getInstance().get(11)))), minToHour, 60L, TimeUnit.MINUTES);
        hourExecutor.scheduleAtFixedRate(() -> Bukkit.getScheduler().runTask(this, () -> Bukkit.getPluginManager().callEvent(new HalfHourEvent(Calendar.getInstance().get(11), Calendar.getInstance().get(12)))), minToHalfHour, 30L, TimeUnit.MINUTES);
    }

    public static qLib getInstance() {
        return instance;
    }

    public JedisPool getLocalJedisPool() {
        return this.localJedisPool;
    }

    public JedisPool getBackboneJedisPool() {
        return this.backboneJedisPool;
    }


    static {
        testing = false;
        RANDOM = new Random();
        //GSON = new GsonBuilder().registerTypeHierarchyAdapter(PotionEffect.class, new PotionEffectAdapter()).registerTypeHierarchyAdapter(ItemStack.class, new ItemStackAdapter()).registerTypeHierarchyAdapter(Location.class, new LocationAdapter()).registerTypeHierarchyAdapter(Vector.class, new VectorAdapter()).registerTypeAdapter(BlockVector.class, new BlockVectorAdapter()).setPrettyPrinting().serializeNulls().create();
        //PLAIN_GSON = new GsonBuilder().registerTypeHierarchyAdapter(PotionEffect.class, new PotionEffectAdapter()).registerTypeHierarchyAdapter(ItemStack.class, new ItemStackAdapter()).registerTypeHierarchyAdapter(Location.class, new LocationAdapter()).registerTypeHierarchyAdapter(Vector.class, new VectorAdapter()).registerTypeAdapter(BlockVector.class, new BlockVectorAdapter()).serializeNulls().create();
    }

}


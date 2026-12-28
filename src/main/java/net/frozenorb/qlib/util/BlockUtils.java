package net.frozenorb.qlib.util;

import java.util.*;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.v1_8_R3.*;
import net.minecraft.server.v1_8_R3.*;
import com.google.common.collect.*;

public class BlockUtils {

    private static final Set<Material> INTERACTABLE = ImmutableSet.of(Material.FENCE_GATE, Material.FURNACE, Material.BURNING_FURNACE, Material.BREWING_STAND, Material.CHEST, Material.HOPPER, Material.DISPENSER, Material.WOODEN_DOOR, Material.STONE_BUTTON, Material.WOOD_BUTTON, Material.TRAPPED_CHEST, Material.TRAP_DOOR, Material.LEVER, Material.DROPPER, Material.ENCHANTMENT_TABLE, Material.BED_BLOCK, Material.ANVIL, Material.BEACON);

    public static boolean isInteractable(Block block) {
        return isInteractable(block.getType());
    }

    public static boolean isInteractable(Material material) {
        return BlockUtils.INTERACTABLE.contains(material);
    }

    public static boolean setBlockFast(World world, int x, int y, int z, int blockId, byte data) {
        if (y < 0 || y >= world.getMaxHeight()) return false;
        net.minecraft.server.v1_8_R3.Block block = net.minecraft.server.v1_8_R3.Block.getById(blockId);
        if (block == null || blockId < 0 || blockId > 4095) return false;
        BlockPosition pos = new BlockPosition(x, y, z);
        // R3's chunk setter updates sections, height maps, lighting and tile entities.
        return ((CraftWorld)world).getHandle().getChunkAt(x >> 4, z >> 4)
                .a(pos, block.fromLegacyData(data & 15)) != null;
    }
}

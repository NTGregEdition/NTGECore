package com.ntge.ntgecore.worldgen;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;

/** Single ore blocks scattered over a Y range, like GTNH's small ores. */
final class SmallOre {

    private static final int SEND_TO_CLIENTS = 2;

    final String blockName;
    final int dimension;
    private final int minY;
    private final int maxY;
    private final int attempts;
    private Block block;

    SmallOre(String blockName, int dimension, int minY, int maxY, int attempts) {
        if (minY > maxY || attempts < 1) {
            throw new IllegalArgumentException("Invalid small ore definition: " + blockName);
        }
        this.blockName = blockName;
        this.dimension = dimension;
        this.minY = minY;
        this.maxY = maxY;
        this.attempts = attempts;
    }

    boolean resolve() {
        block = Block.getBlockFromName(blockName);
        return block != null && block != Blocks.air;
    }

    void generate(World world, Random random, int chunkX, int chunkZ) {
        int tries = Math.max(1, attempts / 2 + random.nextInt(attempts) / 2);
        int originX = (chunkX << 4) + 8;
        int originZ = (chunkZ << 4) + 8;
        for (int i = 0; i < tries; i++) {
            int x = originX + random.nextInt(16);
            int z = originZ + random.nextInt(16);
            int y = minY + random.nextInt(maxY - minY + 1);
            place(world, x, y, z, block);
        }
    }

    /** Replaces one block of host rock with the ore, in the matching rock variant. */
    static void place(World world, int x, int y, int z, Block block) {
        int slot = HostRocks.slotOf(world.getBlock(x, y, z), world.getBlockMetadata(x, y, z));
        if (slot >= 0) {
            world.setBlock(x, y, z, block, slot, SEND_TO_CLIENTS);
        }
    }
}

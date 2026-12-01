package com.ntge.ntgecore.worldgen;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

import net.minecraft.block.Block;

/** Which rock a GT-style ore sits in. The slot becomes the ore block's metadata, so it must match NTM's BlockGtOre. */
final class HostRocks {

    static final String GT_ORE_PREFIX = "hbm:tile.ore_gt_";

    private static final Logger LOG = Logger.getLogger("NtgeCore");
    private static final int SLOTS = 16;

    private static final class Host {

        final String blockName;
        final int meta;
        final int slot;

        Host(String blockName, int meta, int slot) {
            this.blockName = blockName;
            this.meta = meta;
            this.slot = slot;
        }
    }

    private static final Host[] HOSTS = {
            new Host("minecraft:stone", 0, 0),
            new Host("chisel:granite", 0, 1),
            new Host("etfuturum:stone", 1, 1),
            new Host("chisel:diorite", 0, 2),
            new Host("etfuturum:stone", 3, 2),
            new Host("chisel:andesite", 0, 3),
            new Host("etfuturum:stone", 5, 3),
            new Host("chisel:limestone", 0, 4),
            new Host("chisel:marble", 0, 5),
            new Host("hbm:tile.basalt", 0, 6),
            new Host("minecraft:netherrack", 0, 7),
            new Host("minecraft:end_stone", 0, 8),
            new Host("hbm:tile.moon_rock", 0, 9),
            new Host("hbm:tile.duna_rock", 0, 10),
            new Host("hbm:tile.ike_stone", 0, 11),
            new Host("hbm:tile.eve_rock", 0, 12),
            new Host("hbm:tile.dres_rock", 0, 13),
            new Host("hbm:tile.moho_stone", 0, 14),
            new Host("hbm:tile.minmus_stone", 0, 15)
    };

    private static final Map<Block, int[]> SLOT_BY_META = new HashMap<Block, int[]>();
    private static final Set<Block> GT_ORES = new HashSet<Block>();

    private HostRocks() {
    }

    static void resolve() {
        for (Host host : HOSTS) {
            Block block = Block.getBlockFromName(host.blockName);
            if (block == null) {
                LOG.info("Host rock '" + host.blockName + "' isn't installed, GT ores won't spawn in it");
                continue;
            }
            int[] byMeta = SLOT_BY_META.get(block);
            if (byMeta == null) {
                byMeta = new int[SLOTS];
                Arrays.fill(byMeta, -1);
                SLOT_BY_META.put(block, byMeta);
            }
            byMeta[host.meta] = host.slot;
        }
    }

    static void markGtOre(String blockName, Block block) {
        if (blockName.startsWith(GT_ORE_PREFIX)) {
            GT_ORES.add(block);
        }
    }

    static boolean isGtOre(Block block) {
        return GT_ORES.contains(block);
    }

    /** NTM's BlockOre keeps granite..marble in metas 11-15, after its 11 planets. Other rocks have none. */
    static int legacyMeta(int slot) {
        return slot >= 1 && slot <= 5 ? 10 + slot : -1;
    }

    /** @return the ore metadata for this rock, or -1 if ore may not replace it */
    static int slotOf(Block block, int meta) {
        int[] byMeta = SLOT_BY_META.get(block);
        return byMeta == null || meta < 0 || meta >= SLOTS ? -1 : byMeta[meta];
    }
}

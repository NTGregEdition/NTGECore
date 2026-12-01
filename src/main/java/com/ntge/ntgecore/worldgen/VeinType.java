package com.ntge.ntgecore.worldgen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

/** A vein with GregTech's four ore roles. Which role sits in which layer is decided by Vein. */
final class VeinType {

    private static final Logger LOG = Logger.getLogger("NtgeCore");

    static final int PRIMARY = 0;
    static final int SECONDARY = 1;
    static final int BETWEEN = 2;
    static final int SPORADIC = 3;
    private static final int ROLES = 4;

    static final class Ore {

        final String blockName;
        final int weight;

        Ore(String blockName, int weight) {
            this.blockName = blockName;
            this.weight = weight;
        }
    }

    final String name;
    final int dimension;
    final int weight;
    final int minY;
    final int maxY;
    final int size;
    final int density;
    private final String[] roleNames;

    private final Block[] roles = new Block[ROLES];
    private final Block[] smallRoles = new Block[ROLES];
    private Block[] resolved;

    /** GregTech's own numbers: size and density are its mSize and mDensity, minY..maxY its vein height range. */
    VeinType(String name, int dimension, int weight, int minY, int maxY, int size, int density,
            String primary, String secondary, String between, String sporadic) {
        if (weight < 1 || minY > maxY || size < 1 || density < 1
                || (primary == null && secondary == null && between == null && sporadic == null)) {
            throw new IllegalArgumentException("Invalid ore vein definition: " + name);
        }
        this.name = name;
        this.dimension = dimension;
        this.weight = weight;
        this.minY = minY;
        this.maxY = maxY;
        this.size = size;
        this.density = density;
        this.roleNames = new String[] {primary, secondary, between, sporadic};
    }

    /**
     * NTM's own veins: width in blocks, ore chance 0-1 and weighted ores, as VeinDefinitions lists them.
     * The ores take the roles in order of weight; the height is not needed any more.
     */
    VeinType(String name, int dimension, int weight, int minY, int maxY, int width, int height, float oreChance, Ore... ores) {
        this(name, dimension, weight, minY, maxY, Math.max(8, width / 2), Math.max(1, Math.round(oreChance * 10F)),
                byRank(ores, PRIMARY), byRank(ores, SECONDARY), byRank(ores, BETWEEN), byRank(ores, SPORADIC));
    }

    private static String byRank(Ore[] ores, int rank) {
        List<Ore> sorted = new ArrayList<Ore>();
        Collections.addAll(sorted, ores);
        Collections.sort(sorted, new Comparator<Ore>() {
            @Override
            public int compare(Ore a, Ore b) {
                return b.weight - a.weight;
            }
        });
        return rank < sorted.size() ? sorted.get(rank).blockName : null;
    }

    boolean resolve() {
        List<Block> found = new ArrayList<Block>();
        for (int role = 0; role < ROLES; role++) {
            String blockName = roleNames[role];
            if (blockName == null) {
                continue;
            }
            Block block = Block.getBlockFromName(blockName);
            if (block == null || block == Blocks.air) {
                LOG.warning("Vein '" + name + "': block '" + blockName + "' not found, skipping it");
                continue;
            }
            HostRocks.markGtOre(blockName, block);
            roles[role] = block;
            found.add(block);

            String smallName = GtVeins.smallOreName(blockName);
            Block small = smallName == null ? null : Block.getBlockFromName(smallName);
            smallRoles[role] = small == Blocks.air ? null : small;
        }
        resolved = found.toArray(new Block[found.size()]);
        return resolved.length > 0;
    }

    Block[] resolvedBlocks() {
        return resolved;
    }

    Block role(int role) {
        return roles[role];
    }

    Block smallRole(int role) {
        return smallRoles[role];
    }
}

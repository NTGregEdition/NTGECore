package com.ntge.ntgecore.worldgen;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.world.World;

/** One ore vein, laid out and filled the way GregTech's WorldgenGTOreLayer does it. */
final class Vein {

    static final int ORE_PLACED = 0;
    static final int NO_OVERLAP = 1;
    static final int NO_OVERLAP_AIR_BLOCK = 2;

    private static final int SEND_TO_CLIENTS = 2;
    // GregTech shifts each chunk's share of a vein by 2 blocks so filling never reaches an ungenerated chunk
    private static final int CHUNK_BIAS = 2;
    private static final int STONE_SAMPLES = 9;
    private static final int STONE_SAMPLES_NEEDED = 5;

    final VeinType type;
    private final int minY;
    private final int westX;
    private final int eastX;
    private final int northZ;
    private final int southZ;
    private final long generationSeed;

    /** @param seedX block coordinate of the vein's seed chunk */
    Vein(VeinType type, Random rng, int seedX, int seedZ) {
        this.type = type;
        this.minY = type.minY + rng.nextInt(Math.max(1, type.maxY - type.minY - 5));
        this.westX = seedX - rng.nextInt(type.size);
        this.eastX = seedX + 16 + rng.nextInt(type.size);
        this.northZ = seedZ - rng.nextInt(type.size);
        this.southZ = seedZ + 16 + rng.nextInt(type.size);
        this.generationSeed = rng.nextLong();
    }

    private final class Fill {

        final World world;
        final Random rng;
        final Block host;
        final int planetMeta;
        final boolean dryRun;
        final int limitWestX;
        final int limitEastX;
        final int limitNorthZ;
        final int limitSouthZ;
        final int localDensity;
        int level = minY - 1;
        boolean placed;

        Fill(World world, Random rng, Block host, int planetMeta, boolean dryRun,
                int limitWestX, int limitEastX, int limitNorthZ, int limitSouthZ, int localDensity) {
            this.world = world;
            this.rng = rng;
            this.host = host;
            this.planetMeta = planetMeta;
            this.dryRun = dryRun;
            this.limitWestX = limitWestX;
            this.limitEastX = limitEastX;
            this.limitNorthZ = limitNorthZ;
            this.limitSouthZ = limitSouthZ;
            this.localDensity = localDensity;
        }

        void layer(boolean secondary, boolean between, boolean primary) {
            if (dryRun && placed) {
                return;
            }
            for (int x = limitWestX; x < limitEastX; x++) {
                int chanceX = Math.max(1, Math.max(Math.abs(westX - x), Math.abs(eastX - x)) / localDensity);
                for (int z = limitNorthZ; z < limitSouthZ; z++) {
                    int chanceZ = Math.max(1, Math.max(Math.abs(southZ - z), Math.abs(northZ - z)) / localDensity);
                    if (primary && (rng.nextInt(chanceZ) == 0 || rng.nextInt(chanceX) == 0) && type.role(VeinType.PRIMARY) != null) {
                        if (put(x, z, VeinType.PRIMARY) && dryRun) {
                            return;
                        }
                        continue;
                    }
                    if (between && (rng.nextInt(chanceZ) == 0 || rng.nextInt(chanceX) == 0) && type.role(VeinType.BETWEEN) != null) {
                        if (put(x, z, VeinType.BETWEEN) && dryRun) {
                            return;
                        }
                        continue;
                    }
                    if (secondary && (rng.nextInt(chanceZ) == 0 || rng.nextInt(chanceX) == 0) && type.role(VeinType.SECONDARY) != null) {
                        if (put(x, z, VeinType.SECONDARY) && dryRun) {
                            return;
                        }
                        continue;
                    }
                    // sporadic ore is thinned to a seventh, as in GregTech
                    if (rng.nextInt(7) == 0 && (rng.nextInt(chanceZ) == 0 || rng.nextInt(chanceX) == 0) && type.role(VeinType.SPORADIC) != null
                            && put(x, z, VeinType.SPORADIC) && dryRun) {
                        return;
                    }
                }
            }
            level++;
        }

        private boolean put(int x, int z, int role) {
            Block ore = type.role(role);
            Block target = world.getBlock(x, level, z);
            int targetMeta = world.getBlockMetadata(x, level, z);
            int slot = HostRocks.slotOf(target, targetMeta);
            int meta;
            if (HostRocks.isGtOre(ore)) {
                meta = slot;
            } else if (target.isReplaceableOreGen(world, x, level, z, host)) {
                meta = planetMeta;
            } else {
                meta = HostRocks.legacyMeta(slot);
            }
            if (meta < 0) {
                return false;
            }
            if (!dryRun) {
                world.setBlock(x, level, z, ore, meta, SEND_TO_CLIENTS);
            }
            placed = true;
            return true;
        }
    }

    /**
     * Fills this vein's share of one chunk, or just tests whether it could.
     *
     * @param chunkX block coordinate of the chunk's corner
     * @param seedX block coordinate of the seed chunk's corner
     */
    int generate(World world, Random rng, int chunkX, int chunkZ, int seedX, int seedZ, Block host, int planetMeta, boolean dryRun) {
        int limitWestX = Math.max(westX, chunkX + CHUNK_BIAS);
        int limitEastX = Math.min(eastX, chunkX + CHUNK_BIAS + 16);
        int limitNorthZ = Math.max(northZ, chunkZ + CHUNK_BIAS);
        int limitSouthZ = Math.min(southZ, chunkZ + CHUNK_BIAS + 16);
        if (limitWestX >= limitEastX || limitNorthZ >= limitSouthZ) {
            return stoneBelow(world, chunkX, chunkZ) ? NO_OVERLAP : NO_OVERLAP_AIR_BLOCK;
        }

        rng.setSeed(generationSeed);
        int dx = chunkX / 16 - seedX / 16;
        int dz = chunkZ / 16 - seedZ / 16;
        // the five chunks around the seed always get full density because the square root is truncated
        int localDensity = Math.max(1, type.density / (int) Math.sqrt(2 + dx * dx + dz * dz));

        Fill fill = new Fill(world, rng, host, planetMeta, dryRun, limitWestX, limitEastX, limitNorthZ, limitSouthZ, localDensity);
        fill.layer(true, false, false);
        fill.layer(true, false, false);
        fill.layer(true, false, false);
        fill.layer(true, true, false);
        fill.layer(false, true, false);
        fill.layer(false, true, true);
        fill.layer(false, true, true);
        fill.layer(false, false, true);
        fill.layer(false, false, true);

        if (!fill.placed) {
            return NO_OVERLAP_AIR_BLOCK;
        }
        if (!dryRun) {
            scatterSmallOres(world, rng, chunkX, chunkZ, fill);
        }
        return ORE_PLACED;
    }

    private boolean stoneBelow(World world, int chunkX, int chunkZ) {
        int hits = 0;
        for (int i = 0; i < STONE_SAMPLES; i++) {
            int x = chunkX + 7;
            int y = minY + i;
            int z = chunkZ + 9;
            if (HostRocks.slotOf(world.getBlock(x, y, z), world.getBlockMetadata(x, y, z)) >= 0) {
                hits++;
            }
        }
        return hits >= STONE_SAMPLES_NEEDED;
    }

    /** GregTech's "placer ores": single small ores of each role scattered through the whole chunk. */
    private void scatterSmallOres(World world, Random rng, int chunkX, int chunkZ, Fill fill) {
        int count = (fill.limitEastX - fill.limitWestX) * (fill.limitSouthZ - fill.limitNorthZ)
                * type.density / 10 * VeinDefinitions.PLACER_ORES_MULTIPLIER;
        for (int i = 0; i < count; i++) {
            for (int role = 0; role < 4; role++) {
                int x = rng.nextInt(16) + chunkX + CHUNK_BIAS;
                int z = rng.nextInt(16) + chunkZ + CHUNK_BIAS;
                int y = role == VeinType.SPORADIC ? rng.nextInt(190) + 10 : rng.nextInt(160) + 10;
                Block small = type.smallRole(role);
                if (small != null) {
                    SmallOre.place(world, x, y, z, small);
                }
            }
        }
    }
}

package com.ntge.ntgecore.worldgen;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.logging.Logger;

import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

public final class OreVeinGenerator implements IWorldGenerator {

    private static final Logger LOG = Logger.getLogger("NtgeCore");
    private static final int SEND_TO_CLIENTS = 2;

    private final VeinType[] definitions = allVeins();
    private final Map<Integer, List<VeinType>> veinTypesByDimension = new HashMap<Integer, List<VeinType>>();
    private final Map<Integer, List<SmallOre>> smallOresByDimension = new HashMap<Integer, List<SmallOre>>();
    private final Map<Integer, Block> customHostRocks = new HashMap<Integer, Block>();
    private final Set<Integer> planetDimensions = new HashSet<Integer>();
    private final Map<Long, Vein> veinCache = new HashMap<Long, Vein>();
    private OreBlocks oreBlocks;
    private Method celestialGetMeta;
    private boolean ready;

    private OreVeinGenerator() {
    }

    public static void register() {
        GameRegistry.registerWorldGenerator(new OreVeinGenerator(), Integer.MAX_VALUE);
    }

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkProvider chunkGenerator, IChunkProvider chunkProvider) {
        prepareOnce();

        int dimension = world.provider.dimensionId;
        List<SmallOre> smallOres = smallOresByDimension.get(dimension);
        if (smallOres != null) {
            for (SmallOre smallOre : smallOres) {
                smallOre.generate(world, random, chunkX, chunkZ);
            }
        }

        List<VeinType> types = veinTypesByDimension.get(dimension);
        if (types == null) {
            return;
        }

        Block host = hostRock(dimension);
        int meta = oreMeta(world, dimension);
        removeForeignOres(world, chunkX, chunkZ, host);
        processPopulatedChunk(world, chunkProvider, chunkX + 1, chunkZ, host);
        processPopulatedChunk(world, chunkProvider, chunkX, chunkZ + 1, host);
        processPopulatedChunk(world, chunkProvider, chunkX + 1, chunkZ + 1, host);

        // every seed chunk within two chunks can reach into this one
        for (int seedX = chunkX - 2; seedX <= chunkX + 2; seedX++) {
            for (int seedZ = chunkZ - 2; seedZ <= chunkZ + 2; seedZ++) {
                if (isOreChunk(seedX, seedZ)) {
                    generateVein(world, random, types, host, meta, chunkX, chunkZ, seedX, seedZ);
                }
            }
        }
    }

    private void prepareOnce() {
        if (ready) {
            return;
        }

        Map<Integer, Integer> dimensionOverrides = SpacePlanets.resolveDimensionOverrides();
        HostRocks.resolve();
        NtmOreSpawns.disable();

        for (VeinDefinitions.HostRock hostRock : VeinDefinitions.CUSTOM_HOST_ROCKS) {
            Block block = Block.getBlockFromName(hostRock.blockName);
            if (block == null) {
                LOG.warning("Host rock '" + hostRock.blockName + "' not found, skipping its planet");
                continue;
            }
            customHostRocks.put(actualDimension(dimensionOverrides, hostRock.dimension), block);
        }

        List<VeinType> usable = new ArrayList<VeinType>();
        for (VeinType type : definitions) {
            if (!type.resolve()) {
                LOG.warning("Vein '" + type.name + "' has no ores available, skipping it");
                continue;
            }
            if (needsCustomHost(type.dimension) && !customHostRocks.containsKey(actualDimension(dimensionOverrides, type.dimension))) {
                LOG.warning("Vein '" + type.name + "' skipped: its planet's host rock isn't installed");
                continue;
            }
            usable.add(type);
            addToDimension(type, actualDimension(dimensionOverrides, type.dimension));
        }

        for (SmallOre smallOre : GtVeins.SMALL_ORES) {
            int actual = actualDimension(dimensionOverrides, smallOre.dimension);
            if (!smallOre.resolve()) {
                LOG.warning("Small ore '" + smallOre.blockName + "' not found, skipping it");
                continue;
            }
            if (needsCustomHost(smallOre.dimension) && !customHostRocks.containsKey(actual)) {
                continue;
            }
            List<SmallOre> inDimension = smallOresByDimension.get(actual);
            if (inDimension == null) {
                inDimension = new ArrayList<SmallOre>();
                smallOresByDimension.put(actual, inDimension);
            }
            inDimension.add(smallOre);
        }

        oreBlocks = OreBlocks.create(usable);

        for (int planetDimension : VeinDefinitions.PLANET_DIMENSIONS) {
            planetDimensions.add(actualDimension(dimensionOverrides, planetDimension));
        }
        try {
            celestialGetMeta = Class.forName("com.hbm.dim.CelestialBody").getMethod("getMeta", World.class);
        } catch (Exception e) {
            celestialGetMeta = null;
        }

        ready = true;
        LOG.info(usable.size() + " ore veins active");
    }

    private int oreMeta(World world, int dimension) {
        if (celestialGetMeta == null || !planetDimensions.contains(dimension)) {
            return 0;
        }
        try {
            return ((Integer) celestialGetMeta.invoke(null, world)).intValue();
        } catch (Exception e) {
            return 0;
        }
    }

    private static VeinType[] allVeins() {
        VeinType[] all = Arrays.copyOf(VeinDefinitions.VEINS, VeinDefinitions.VEINS.length + GtVeins.VEINS.length);
        System.arraycopy(GtVeins.VEINS, 0, all, VeinDefinitions.VEINS.length, GtVeins.VEINS.length);
        return all;
    }

    private static int actualDimension(Map<Integer, Integer> overrides, int defaultDimension) {
        Integer actual = overrides.get(defaultDimension);
        return actual != null ? actual.intValue() : defaultDimension;
    }

    private static boolean needsCustomHost(int dimension) {
        for (VeinDefinitions.HostRock hostRock : VeinDefinitions.CUSTOM_HOST_ROCKS) {
            if (hostRock.dimension == dimension) {
                return true;
            }
        }
        return false;
    }

    private void addToDimension(VeinType type, int actualDimension) {
        List<VeinType> inDimension = veinTypesByDimension.get(actualDimension);
        if (inDimension == null) {
            inDimension = new ArrayList<VeinType>();
            veinTypesByDimension.put(actualDimension, inDimension);
        }
        inDimension.add(type);
    }

    private Block hostRock(int dimension) {
        Block custom = customHostRocks.get(dimension);
        if (custom != null) {
            return custom;
        }
        if (dimension == VeinDefinitions.NETHER) {
            return Blocks.netherrack;
        }
        return dimension == VeinDefinitions.END ? Blocks.end_stone : Blocks.stone;
    }

    private static boolean isOreChunk(int chunkX, int chunkZ) {
        return VeinMath.floorMod(chunkX, VeinDefinitions.ORE_CHUNK_SPACING) == 1
                && VeinMath.floorMod(chunkZ, VeinDefinitions.ORE_CHUNK_SPACING) == 1;
    }

    private void generateVein(World world, Random random, List<VeinType> types, Block host, int meta,
            int chunkX, int chunkZ, int seedX, int seedZ) {
        int dimension = world.provider.dimensionId;
        long key = VeinMath.hash64(world.getSeed(), seedX, dimension, seedZ);
        if (!veinCache.containsKey(key)) {
            veinCache.put(key, findVein(world, types, host, meta, key, chunkX << 4, chunkZ << 4, seedX << 4, seedZ << 4));
        }
        Vein vein = veinCache.get(key);
        if (vein != null) {
            vein.generate(world, random, chunkX << 4, chunkZ << 4, seedX << 4, seedZ << 4, host, meta, false);
        }
    }

    /** Picks the seed chunk's vein: random types are tried until one finds stone to grow in, as GregTech does. */
    private static Vein findVein(World world, List<VeinType> types, Block host, int meta, long key, int chunkX, int chunkZ, int seedX, int seedZ) {
        if (new Random(key).nextInt(100) >= VeinDefinitions.VEIN_CHANCE_PERCENT) {
            return null;
        }
        int failedPlacements = 0;
        for (int attempt = 0; attempt < VeinDefinitions.VEIN_ATTEMPTS && failedPlacements < VeinDefinitions.PLACEMENT_ATTEMPTS; attempt++) {
            Random rng = new Random(VeinMath.mix64(key + attempt));
            Vein vein = new Vein(pickType(types, rng), rng, seedX, seedZ);
            int result = vein.generate(world, rng, chunkX, chunkZ, seedX, seedZ, host, meta, true);
            if (result != Vein.NO_OVERLAP_AIR_BLOCK) {
                return vein;
            }
            failedPlacements++;
        }
        return null;
    }

    private static VeinType pickType(List<VeinType> types, Random rand) {
        int totalWeight = 0;
        for (VeinType type : types) {
            totalWeight += type.weight;
        }

        int roll = rand.nextInt(totalWeight);
        for (VeinType type : types) {
            roll -= type.weight;
            if (roll < 0) {
                return type;
            }
        }
        return types.get(types.size() - 1);
    }

    private void processPopulatedChunk(World world, IChunkProvider chunkProvider, int chunkX, int chunkZ, Block host) {
        if (chunkProvider.chunkExists(chunkX, chunkZ) && world.getChunkFromChunkCoords(chunkX, chunkZ).isTerrainPopulated) {
            removeForeignOres(world, chunkX, chunkZ, host);
        }
    }

    private void removeForeignOres(World world, int chunkX, int chunkZ, Block host) {
        Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        int maxY = world.getHeight() - 1;

        for (int y = 1; y <= maxY; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    Block block = chunk.getBlock(x, y, z);
                    if (block != host && block != Blocks.air && oreBlocks.contains(block)) {
                        world.setBlock(baseX + x, y, baseZ + z, host, 0, SEND_TO_CLIENTS);
                    }
                }
            }
        }
    }
}

package com.ntge.ntgecore.worldgen;

final class VeinMath {

    private static final long PRIME_X = 0x9E3779B97F4A7C15L;
    private static final long PRIME_Y = 0xC2B2AE3D27D4EB4FL;
    private static final long PRIME_Z = 0x165667B19E3779F9L;

    private VeinMath() {
    }

    static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    static long hash64(long seed, int x, int y, int z) {
        return mix64(seed + x * PRIME_X + y * PRIME_Y + z * PRIME_Z);
    }

    static int floorMod(int value, int divisor) {
        int remainder = value % divisor;
        return remainder < 0 ? remainder + divisor : remainder;
    }
}

package com.ntge.ntgecore.worldgen;

import java.lang.reflect.Field;
import java.util.logging.Logger;

/** Turns off NTM's own ore blobs, so the veins are the only source of ore. */
final class NtmOreSpawns {

    private static final Logger LOG = Logger.getLogger("NtgeCore");
    private static final String CONFIG_CLASS = "com.hbm.config.WorldConfig";

    private static final String[] ORE_SPAWN_FIELDS = {
            "ironSpawn", "tinSpawn", "tinDunaSpawn", "tinIkeSpawn", "tinDresSpawn", "uraniumSpawn", "thoriumSpawn",
            "titaniumSpawn", "sulfurSpawn", "aluminiumSpawn", "copperSpawn", "nickelSpawn", "zincSpawn", "mineralSpawn",
            "fluoriteSpawn", "niterSpawn", "tungstenSpawn", "leadSpawn", "berylliumSpawn", "ligniteSpawn", "asbestosSpawn",
            "rareSpawn", "lithiumSpawn", "cinnebarSpawn", "cobaltSpawn"
    };

    private NtmOreSpawns() {
    }

    static void disable() {
        Class<?> config;
        try {
            config = Class.forName(CONFIG_CLASS);
        } catch (ClassNotFoundException e) {
            return;
        }
        for (String name : ORE_SPAWN_FIELDS) {
            set(config, name, Integer.valueOf(0));
        }
        set(config, "netherOre", Boolean.FALSE);
    }

    private static void set(Class<?> config, String fieldName, Object value) {
        try {
            Field field = config.getField(fieldName);
            if (field.getType() == int.class) {
                field.setInt(null, ((Integer) value).intValue());
            } else {
                field.setBoolean(null, ((Boolean) value).booleanValue());
            }
        } catch (Exception e) {
            LOG.warning("NTM: couldn't turn off '" + fieldName + "': " + e);
        }
    }
}

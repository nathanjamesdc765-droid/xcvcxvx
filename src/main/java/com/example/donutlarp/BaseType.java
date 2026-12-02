package com.example.donutlarp;

/** The kinds of bases that can be generated. {@code radius} is the half-size of the footprint. */
enum BaseType {
    DIRT_HUT(5),
    COBBLE_BUNKER(6),
    OBSIDIAN_VAULT(5),
    UNDERGROUND_STASH(6),
    QUARTZ_MANSION(8);

    final int radius;

    BaseType(int radius) {
        this.radius = radius;
    }

    static BaseType parse(String s) {
        if (s == null) return null;
        try {
            return valueOf(s.trim().toUpperCase().replace('-', '_').replace(' ', '_'));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}

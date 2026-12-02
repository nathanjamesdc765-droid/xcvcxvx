package com.example.donutlarp;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.EntityType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Builds the different kinds of random player-style bases. */
final class BaseGenerator {

    private static final Material[] BEDS = {
            Material.RED_BED, Material.BLUE_BED, Material.WHITE_BED, Material.GREEN_BED, Material.BLACK_BED
    };

    private final DonutLarp plugin;

    BaseGenerator(DonutLarp plugin) {
        this.plugin = plugin;
    }

    /**
     * @param gy y of the ground block at the centre of the base (the floor is built on this level)
     */
    void generate(World world, BaseType type, int x, int gy, int z, Random r) {
        Pen p = new Pen(plugin, world, x, gy, z, r.nextInt(4), r);
        switch (type) {
            case DIRT_HUT -> dirtHut(p, r);
            case COBBLE_BUNKER -> cobbleBunker(p, r);
            case OBSIDIAN_VAULT -> obsidianVault(p, r);
            case UNDERGROUND_STASH -> undergroundStash(p, r);
            case QUARTZ_MANSION -> quartzMansion(p, r);
        }
    }

    // ------------------------------------------------------------------ dirt hut

    private void dirtHut(Pen p, Random r) {
        int hw = 2 + r.nextInt(2);
        int hd = 2 + r.nextInt(2);
        int h = 3;
        Material[][] palettes = {
                {Material.DIRT, Material.OAK_PLANKS},
                {Material.OAK_PLANKS, Material.COBBLESTONE},
                {Material.COBBLESTONE, Material.DIRT},
                {Material.SPRUCE_PLANKS, Material.DIRT},
                {Material.DIRT}
        };
        Material[] pal = palettes[r.nextInt(palettes.length)];

        p.clear(-hw - 1, -hd - 1, hw + 1, hd + 1, h + 3);
        p.foundation(-hw, -hd, hw, hd, Material.DIRT);
        p.shell(-hw, 0, -hd, hw, h + 1, hd, pal, 0.04);

        // open doorway on the front
        p.fill(0, 1, hd, 0, 2, hd, Material.AIR);
        p.wallSign(1, 2, hd + 1, BlockFace.SOUTH, "Base of", plugin.fakeName(r), "KEEP OUT");

        p.set(-hw + 1, 1, -hd + 1, Material.CRAFTING_TABLE);
        p.facing(-hw + 2, 1, -hd + 1, Material.FURNACE, BlockFace.SOUTH);
        p.container(hw - 1, 1, -hd + 1, Material.CHEST, BlockFace.SOUTH, "starter");
        if (r.nextDouble() < 0.4) {
            p.container(hw - 1, 1, 0, Material.CHEST, BlockFace.SOUTH, "starter");
        }
        p.bed(-hw + 1, 1, 0, BlockFace.SOUTH, BEDS[r.nextInt(BEDS.length)]);
        p.set(hw - 1, 1, hd - 1, Material.TORCH);

        guards(p, r, 1, hw - 1, hd - 1);
    }

    // ------------------------------------------------------------------ cobble bunker

    private void cobbleBunker(Pen p, Random r) {
        int hw = 3 + r.nextInt(2);
        int hd = 3 + r.nextInt(2);
        int h = 4;
        Material[] pal = {Material.COBBLESTONE, Material.STONE_BRICKS, Material.MOSSY_COBBLESTONE, Material.STONE};

        p.clear(-hw - 1, -hd - 1, hw + 1, hd + 1, h + 3);
        p.foundation(-hw, -hd, hw, hd, Material.COBBLESTONE);
        p.shell(-hw, 0, -hd, hw, h + 1, hd, pal, 0.03);

        p.fill(0, 1, hd, 0, 2, hd, Material.AIR);
        p.set(hw, 2, 0, Material.IRON_BARS);
        p.set(-hw, 2, 0, Material.IRON_BARS);
        p.set(0, 2, -hd, Material.IRON_BARS);
        p.wallSign(1, 2, hd + 1, BlockFace.SOUTH, "Base of", plugin.fakeName(r), "NO TRESPASSING");

        p.container(-hw + 1, 1, -hd + 1, Material.CHEST, BlockFace.SOUTH, "mid");
        p.container(0, 1, -hd + 1, Material.CHEST, BlockFace.SOUTH, "mid");
        p.container(hw - 1, 1, -hd + 1, Material.CHEST, BlockFace.SOUTH, "mid");
        p.facing(-hw + 1, 1, 0, Material.FURNACE, BlockFace.EAST);
        p.set(0, 1, 0, Material.ENCHANTING_TABLE);
        p.facing(hw - 1, 1, 0, Material.ANVIL, BlockFace.NORTH);
        p.set(-hw + 1, 1, hd - 1, Material.BREWING_STAND);
        p.container(hw - 1, 1, hd - 1, Material.BARREL, BlockFace.UP, "mid");
        p.hangingLantern(0, h, 0);
        p.hangingLantern(0, h, hd - 1);

        guards(p, r, 1, hw - 1, hd - 1);
    }

    // ------------------------------------------------------------------ obsidian vault

    private void obsidianVault(Pen p, Random r) {
        int hw = 3, hd = 3, h = 4;
        Material[] pal = {Material.OBSIDIAN, Material.CRYING_OBSIDIAN};

        p.clear(-hw - 1, -hd - 1, hw + 1, hd + 1, h + 3);
        p.foundation(-hw, -hd, hw, hd, Material.OBSIDIAN);
        p.shell(-hw, 0, -hd, hw, h + 1, hd, pal, 0.0);

        p.fill(0, 1, hd, 0, 2, hd, Material.AIR);
        p.wallSign(1, 2, hd + 1, BlockFace.SOUTH, "Base of", plugin.fakeName(r), "DO NOT RAID");

        // glowing corners on the roof
        for (int sx : new int[]{-2, 2}) {
            for (int sz : new int[]{-2, 2}) {
                p.set(sx, h + 1, sz, Material.SEA_LANTERN);
            }
        }

        p.shulker(-2, 1, -2, "rich");
        p.shulker(0, 1, -2, "rich");
        p.shulker(2, 1, -2, "rich");
        p.facing(-2, 1, 0, Material.ENDER_CHEST, BlockFace.EAST);
        p.facing(2, 1, 0, Material.ENDER_CHEST, BlockFace.WEST);
        p.set(0, 1, 0, Material.NETHERITE_BLOCK);
        p.container(-2, 1, 2, Material.CHEST, BlockFace.NORTH, "rich");
        p.container(2, 1, 2, Material.CHEST, BlockFace.NORTH, "rich");

        guards(p, r, 1, 2, 2);
    }

    // ------------------------------------------------------------------ underground stash

    private void undergroundStash(Pen p, Random r) {
        int depth = 7 + r.nextInt(5); // 7..11
        int ry = -depth;              // interior floor level, interior spans ry..ry+2
        Material[] pal = {Material.STONE_BRICKS, Material.COBBLESTONE, Material.MOSSY_STONE_BRICKS};

        p.shell(-4, ry - 1, -3, 4, ry + 3, 3, pal, 0.0);

        // ladder shaft up to a hidden trapdoor at ground level
        for (int y = ry; y <= -1; y++) {
            if (y >= ry + 3) p.set(0, y, -3, Material.COBBLESTONE);
            p.facing(0, y, -2, Material.LADDER, BlockFace.SOUTH);
        }
        p.set(0, 0, -2, Material.OAK_TRAPDOOR);

        for (int cx : new int[]{-3, -1, 1, 3}) {
            p.container(cx, ry, 2, Material.CHEST, BlockFace.NORTH, "rich");
        }
        p.shulker(-3, ry, 0, "rich");
        p.shulker(3, ry, 0, "rich");
        p.container(3, ry, -2, Material.BARREL, BlockFace.UP, "mid");
        p.set(-3, ry, -2, Material.TORCH);
        p.set(0, ry, 0, Material.TORCH);
        p.wallSign(0, ry + 1, 2, BlockFace.NORTH, "Stash of", plugin.fakeName(r), "");

        guards(p, r, ry, 3, 2);
    }

    // ------------------------------------------------------------------ quartz mansion

    private void quartzMansion(Pen p, Random r) {
        int hw = 5, hd = 4;
        Material[] pal = {Material.QUARTZ_BRICKS, Material.SMOOTH_QUARTZ, Material.QUARTZ_BLOCK};

        p.clear(-hw - 1, -hd - 1, hw + 1, hd + 1, 13);
        p.foundation(-hw, -hd, hw, hd, Material.STONE_BRICKS);
        p.shell(-hw, 0, -hd, hw, 10, hd, pal, 0.0);

        // second floor
        p.fill(-hw + 1, 5, -hd + 1, hw - 1, 5, hd - 1, Material.QUARTZ_BLOCK);

        // door and windows
        p.fill(0, 1, hd, 0, 3, hd, Material.AIR);
        for (int y : new int[]{2, 3, 7, 8}) {
            for (int z : new int[]{-2, 0, 2}) {
                p.set(hw, y, z, Material.GLASS);
                p.set(-hw, y, z, Material.GLASS);
            }
            for (int x : new int[]{-3, 3}) {
                p.set(x, y, hd, Material.GLASS);
            }
            for (int x : new int[]{-3, 0, 3}) {
                p.set(x, y, -hd, Material.GLASS);
            }
        }
        p.wallSign(2, 2, hd + 1, BlockFace.SOUTH, "Mansion of", plugin.fakeName(r), "PRIVATE");

        // ladder to the second floor (replaces the hole in the slab)
        for (int y = 1; y <= 6; y++) {
            p.facing(0, y, -hd + 1, Material.LADDER, BlockFace.SOUTH);
        }

        // ground floor: workshop + mid-tier storage
        p.container(-4, 1, -3, Material.CHEST, BlockFace.SOUTH, "mid");
        p.container(-2, 1, -3, Material.CHEST, BlockFace.SOUTH, "mid");
        p.container(2, 1, -3, Material.CHEST, BlockFace.SOUTH, "mid");
        p.container(4, 1, -3, Material.CHEST, BlockFace.SOUTH, "mid");
        p.set(-4, 1, 0, Material.CRAFTING_TABLE);
        p.facing(-3, 1, 0, Material.FURNACE, BlockFace.EAST);
        p.set(0, 1, 0, Material.ENCHANTING_TABLE);
        p.facing(3, 1, 0, Material.ANVIL, BlockFace.NORTH);
        p.set(4, 1, 0, Material.BREWING_STAND);

        // upper floor: the good stuff
        for (int x : new int[]{-4, -2, 2, 4}) {
            p.shulker(x, 6, -3, "rich");
            p.container(x, 6, 3, Material.CHEST, BlockFace.NORTH, "rich");
        }
        p.facing(-4, 6, 0, Material.ENDER_CHEST, BlockFace.EAST);
        p.facing(4, 6, 0, Material.ENDER_CHEST, BlockFace.WEST);
        p.set(0, 6, 0, Material.DIAMOND_BLOCK);

        // lighting
        for (int sx : new int[]{-3, 3}) {
            for (int sz : new int[]{-2, 2}) {
                p.hangingLantern(sx, 4, sz);
                p.hangingLantern(sx, 9, sz);
                p.set(sx, 10, sz, Material.SEA_LANTERN);
            }
        }

        guards(p, r, 1, 4, 3);
    }

    // ------------------------------------------------------------------ guards

    private void guards(Pen p, Random r, int y, int rx, int rz) {
        int max = plugin.getConfig().getInt("guards.max", 2);
        if (max <= 0) return;
        List<EntityType> types = new ArrayList<>();
        for (String s : plugin.getConfig().getStringList("guards.types")) {
            try {
                types.add(EntityType.valueOf(s.toUpperCase()));
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("Unknown guard type: " + s);
            }
        }
        if (types.isEmpty()) return;

        int count = r.nextInt(max + 1);
        for (int i = 0; i < count; i++) {
            int dx = r.nextInt(2 * rx + 1) - rx;
            int dz = r.nextInt(2 * rz + 1) - rz;
            p.spawn(dx, y, dz, types.get(r.nextInt(types.size())));
        }
    }
}

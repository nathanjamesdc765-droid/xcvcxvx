package com.example.donutlarp;

import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Lantern;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;

import java.util.Random;

/**
 * A tiny drawing helper that works in local coordinates: (0,0,0) is the ground block at the
 * centre of the base, +z is the "front" (door side), +y is up. Everything is rotated by
 * {@code rot} * 90 degrees when it is written into the world so bases face random directions.
 */
final class Pen {

    private final DonutLarp plugin;
    private final World world;
    private final int ox, oy, oz, rot;
    final Random random;

    Pen(DonutLarp plugin, World world, int ox, int oy, int oz, int rot, Random random) {
        this.plugin = plugin;
        this.world = world;
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.rot = ((rot % 4) + 4) % 4;
        this.random = random;
    }

    // ------------------------------------------------------------------ coordinates

    private int wx(int dx, int dz) {
        return switch (rot) {
            case 0 -> ox + dx;
            case 1 -> ox - dz;
            case 2 -> ox - dx;
            default -> ox + dz;
        };
    }

    private int wz(int dx, int dz) {
        return switch (rot) {
            case 0 -> oz + dz;
            case 1 -> oz + dx;
            case 2 -> oz - dz;
            default -> oz - dx;
        };
    }

    Block at(int dx, int dy, int dz) {
        return world.getBlockAt(wx(dx, dz), oy + dy, wz(dx, dz));
    }

    /** Converts a face in local space (SOUTH = towards the door) to a real world face. */
    BlockFace face(BlockFace local) {
        if (local.getModY() != 0) return local;
        int mx = local.getModX(), mz = local.getModZ();
        int rx, rz;
        switch (rot) {
            case 0 -> { rx = mx; rz = mz; }
            case 1 -> { rx = -mz; rz = mx; }
            case 2 -> { rx = -mx; rz = -mz; }
            default -> { rx = mz; rz = -mx; }
        }
        if (rx == 1) return BlockFace.EAST;
        if (rx == -1) return BlockFace.WEST;
        if (rz == 1) return BlockFace.SOUTH;
        return BlockFace.NORTH;
    }

    // ------------------------------------------------------------------ basic building

    void set(int dx, int dy, int dz, Material m) {
        at(dx, dy, dz).setType(m, false);
    }

    void fill(int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    set(x, y, z, m);
                }
            }
        }
    }

    /** Removes anything (trees, bumps) standing above ground level in the given footprint. */
    void clear(int x1, int z1, int x2, int z2, int height) {
        fill(x1, 1, z1, x2, height, z2, Material.AIR);
    }

    /** Fills holes under the footprint down to solid terrain so nothing floats. */
    void foundation(int x1, int z1, int x2, int z2, Material m) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                for (int y = -1; y >= -10; y--) {
                    Block b = at(x, y, z);
                    if (b.getType().isSolid()) break;
                    b.setType(m, false);
                }
            }
        }
    }

    /** Mostly the first material of the palette, sometimes one of the others (patchy look). */
    Material pick(Material[] palette) {
        if (palette.length == 1 || random.nextDouble() < 0.7) return palette[0];
        return palette[1 + random.nextInt(palette.length - 1)];
    }

    /**
     * Hollow box: the outer layer is built from the palette (walls may randomly be missing with
     * probability {@code decay}; floor and roof never are), the inside is cleared to air.
     */
    void shell(int x1, int y1, int z1, int x2, int y2, int z2, Material[] palette, double decay) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    boolean structural = y == y1 || y == y2;
                    boolean edge = structural || x == x1 || x == x2 || z == z1 || z == z2;
                    if (!edge) {
                        set(x, y, z, Material.AIR);
                    } else if (!structural && random.nextDouble() < decay) {
                        set(x, y, z, Material.AIR);
                    } else {
                        set(x, y, z, pick(palette));
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ furniture

    /** Places a directional block (furnace, anvil, ladder, chest ...) facing a local direction. */
    void facing(int dx, int dy, int dz, Material m, BlockFace local) {
        Block b = at(dx, dy, dz);
        b.setType(m, false);
        BlockData data = b.getBlockData();
        if (data instanceof Directional dir) {
            dir.setFacing(face(local));
            b.setBlockData(dir, false);
        }
    }

    /** Places a container (chest, barrel ...) and fills it from the given loot tier. */
    void container(int dx, int dy, int dz, Material type, BlockFace local, String tier) {
        facing(dx, dy, dz, type, local);
        fillContainer(at(dx, dy, dz), tier);
    }

    /** Places a randomly coloured shulker box filled from the given loot tier. */
    void shulker(int dx, int dy, int dz, String tier) {
        DyeColor[] colors = DyeColor.values();
        Material m = Material.valueOf(colors[random.nextInt(colors.length)].name() + "_SHULKER_BOX");
        Block b = at(dx, dy, dz);
        b.setType(m, false);
        fillContainer(b, tier);
    }

    private void fillContainer(Block b, String tier) {
        if (b.getState() instanceof Container c) {
            plugin.fillInventory(c.getInventory(), tier, random);
        }
    }

    /** A bed whose head points in the given local direction (foot is at dx,dy,dz). */
    void bed(int dx, int dy, int dz, BlockFace headLocal, Material bedMaterial) {
        BlockFace f = face(headLocal);
        Block foot = at(dx, dy, dz);
        Block head = foot.getRelative(f);
        foot.setType(bedMaterial, false);
        head.setType(bedMaterial, false);

        Bed footData = (Bed) foot.getBlockData();
        footData.setPart(Bed.Part.FOOT);
        footData.setFacing(f);
        foot.setBlockData(footData, false);

        Bed headData = (Bed) head.getBlockData();
        headData.setPart(Bed.Part.HEAD);
        headData.setFacing(f);
        head.setBlockData(headData, false);
    }

    void hangingLantern(int dx, int dy, int dz) {
        Block b = at(dx, dy, dz);
        b.setType(Material.LANTERN, false);
        Lantern lantern = (Lantern) b.getBlockData();
        lantern.setHanging(true);
        b.setBlockData(lantern, false);
    }

    /** A wall sign facing {@code outLocal} (it hangs on the wall behind it). */
    void wallSign(int dx, int dy, int dz, BlockFace outLocal, String... lines) {
        facing(dx, dy, dz, Material.OAK_WALL_SIGN, outLocal);
        Block b = at(dx, dy, dz);
        if (b.getState() instanceof Sign sign) {
            SignSide side = sign.getSide(Side.FRONT);
            for (int i = 0; i < lines.length && i < 4; i++) {
                String line = lines[i];
                side.setLine(i, line.length() > 15 ? line.substring(0, 15) : line);
            }
            sign.update(true, false);
        }
    }

    /** Spawns a mob at a local position if there is room and a floor. */
    void spawn(int dx, int dy, int dz, org.bukkit.entity.EntityType type) {
        Block b = at(dx, dy, dz);
        if (b.isEmpty() && at(dx, dy + 1, dz).isEmpty() && at(dx, dy - 1, dz).getType().isSolid()) {
            world.spawnEntity(b.getLocation().add(0.5, 0, 0.5), type);
        }
    }
}

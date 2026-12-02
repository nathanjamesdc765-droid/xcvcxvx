package com.example.donutlarp;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.logging.Logger;

/** Weighted loot table parsed from lines like "DIAMOND:1-3:4". */
final class LootTable {

    private record Entry(Material material, int min, int max, int weight) {}

    private final List<Entry> entries = new ArrayList<>();
    private int totalWeight;

    static LootTable parse(List<String> lines, Logger log) {
        LootTable table = new LootTable();
        for (String line : lines) {
            try {
                String[] parts = line.split(":");
                Material material = Material.matchMaterial(parts[0].trim());
                if (material == null || !material.isItem()) {
                    log.warning("Unknown loot item: " + line);
                    continue;
                }
                String[] range = parts[1].trim().split("-");
                int min = Integer.parseInt(range[0].trim());
                int max = range.length > 1 ? Integer.parseInt(range[1].trim()) : min;
                int weight = parts.length > 2 ? Integer.parseInt(parts[2].trim()) : 1;
                if (weight <= 0 || max < min || min <= 0) {
                    log.warning("Bad loot entry: " + line);
                    continue;
                }
                table.entries.add(new Entry(material, min, max, weight));
                table.totalWeight += weight;
            } catch (RuntimeException ex) {
                log.warning("Could not parse loot entry '" + line + "' (expected MATERIAL:min-max:weight)");
            }
        }
        return table;
    }

    boolean isEmpty() {
        return entries.isEmpty();
    }

    ItemStack roll(Random random) {
        int pick = random.nextInt(totalWeight);
        for (Entry e : entries) {
            pick -= e.weight();
            if (pick < 0) {
                int amount = e.min() + random.nextInt(e.max() - e.min() + 1);
                return new ItemStack(e.material(), Math.min(amount, e.material().getMaxStackSize()));
            }
        }
        return null; // unreachable
    }
}

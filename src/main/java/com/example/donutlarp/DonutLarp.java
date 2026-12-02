package com.example.donutlarp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

public final class DonutLarp extends JavaPlugin implements Listener, TabExecutor {

    private record BasePos(String world, int x, int z, BaseType type) {}

    private static final String[] TIERS = {"starter", "mid", "rich"};
    private static final String[] NAME_A = {"Donut", "Cracked", "Sweaty", "xX", "Sigma", "Baker", "Tryhard", "Epic", "Dark", "Pro"};
    private static final String[] NAME_B = {"Lord", "King", "Gamer", "Slayer", "Hunter", "Noob", "God", "YT", "Raider", "Farmer"};

    private final Random random = new Random();
    private final List<BasePos> bases = new ArrayList<>();
    private final Map<String, LootTable> tables = new HashMap<>();
    private BaseGenerator generator;
    private File dataFile;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        dataFile = new File(getDataFolder(), "bases.yml");
        generator = new BaseGenerator(this);
        loadLoot();
        loadBases();

        var cmd = getCommand("larp");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }
        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("DonutLarp enabled. Known bases: " + bases.size());
    }

    // ------------------------------------------------------------------ loot + names (used by Pen)

    private void loadLoot() {
        tables.clear();
        for (String tier : TIERS) {
            LootTable t = LootTable.parse(getConfig().getStringList("loot." + tier), getLogger());
            if (t.isEmpty()) getLogger().warning("Loot tier '" + tier + "' is empty - those containers will be empty!");
            tables.put(tier, t);
        }
    }

    void fillInventory(Inventory inv, String tier, Random r) {
        LootTable table = tables.get(tier);
        if (table == null || table.isEmpty()) return;
        int min = Math.min(inv.getSize(), Math.max(1, getConfig().getInt("tiers." + tier + ".min", 4)));
        int max = Math.min(inv.getSize(), Math.max(min, getConfig().getInt("tiers." + tier + ".max", 10)));
        int count = min + r.nextInt(max - min + 1);

        List<Integer> slots = new ArrayList<>();
        for (int s = 0; s < inv.getSize(); s++) slots.add(s);
        Collections.shuffle(slots, r);
        for (int n = 0; n < count && n < slots.size(); n++) {
            ItemStack item = table.roll(r);
            if (item != null) inv.setItem(slots.get(n), item);
        }
    }

    String fakeName(Random r) {
        List<String> custom = getConfig().getStringList("names");
        if (!custom.isEmpty()) return custom.get(r.nextInt(custom.size()));
        return NAME_A[r.nextInt(NAME_A.length)] + NAME_B[r.nextInt(NAME_B.length)]
                + (r.nextBoolean() ? String.valueOf(r.nextInt(999)) : "");
    }

    // ------------------------------------------------------------------ persistence

    private void loadBases() {
        bases.clear();
        if (!dataFile.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(dataFile);
        for (String s : yml.getStringList("bases")) {
            String[] p = s.split(";");
            if (p.length < 3) continue;
            try {
                BaseType type = p.length > 3 ? BaseType.parse(p[3]) : null;
                bases.add(new BasePos(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), type));
            } catch (NumberFormatException ignored) {
            }
        }
    }

    private void saveBases() {
        YamlConfiguration yml = new YamlConfiguration();
        List<String> out = new ArrayList<>();
        for (BasePos b : bases) {
            out.add(b.world() + ";" + b.x() + ";" + b.z() + ";" + (b.type() == null ? "" : b.type().name()));
        }
        yml.set("bases", out);
        try {
            yml.save(dataFile);
        } catch (IOException e) {
            getLogger().warning("Could not save bases.yml: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ natural generation

    private BaseType randomType() {
        Map<BaseType, Integer> weights = new EnumMap<>(BaseType.class);
        ConfigurationSection sec = getConfig().getConfigurationSection("natural.type-weights");
        int total = 0;
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                BaseType t = BaseType.parse(key);
                int w = sec.getInt(key, 0);
                if (t != null && w > 0) {
                    weights.put(t, w);
                    total += w;
                }
            }
        }
        if (total == 0) return BaseType.DIRT_HUT;
        int pick = random.nextInt(total);
        for (Map.Entry<BaseType, Integer> e : weights.entrySet()) {
            pick -= e.getValue();
            if (pick < 0) return e.getKey();
        }
        return BaseType.DIRT_HUT;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!event.isNewChunk()) return;
        var cfg = getConfig();
        if (!cfg.getBoolean("natural.enabled", true)) return;

        World world = event.getWorld();
        List<String> allowed = cfg.getStringList("natural.worlds");
        if (allowed.isEmpty() ? world.getEnvironment() != World.Environment.NORMAL
                              : !allowed.contains(world.getName())) return;

        if (random.nextDouble() >= cfg.getDouble("natural.chance-per-new-chunk", 0.01)) return;

        int x = event.getChunk().getX() * 16 + 8;
        int z = event.getChunk().getZ() * 16 + 8;

        Location spawn = world.getSpawnLocation();
        if (Math.hypot(x - spawn.getX(), z - spawn.getZ()) < cfg.getDouble("natural.min-distance-from-spawn", 100)) return;
        if (tooClose(world.getName(), x, z, cfg.getDouble("natural.min-distance-between-bases", 150))) return;

        BaseType type = randomType();
        int radius = type.radius;

        BasePos reservation = new BasePos(world.getName(), x, z, type);
        bases.add(reservation); // reserve now so neighbouring chunks don't also roll a base

        int minCx = (x - radius - 2) >> 4, maxCx = (x + radius + 2) >> 4;
        int minCz = (z - radius - 2) >> 4, maxCz = (z + radius + 2) >> 4;
        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                futures.add(world.getChunkAtAsync(cx, cz));
            }
        }
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).whenComplete((v, err) ->
                Bukkit.getScheduler().runTask(this, () -> {
                    if (err != null || !placeNatural(world, x, z, type)) {
                        bases.remove(reservation);
                    } else {
                        saveBases();
                    }
                }));
    }

    private boolean placeNatural(World world, int cx, int cz, BaseType type) {
        Integer gy = sampleGround(world, cx, cz, type.radius);
        if (gy == null) return false;
        generator.generate(world, type, cx, gy, cz, random);
        getLogger().info("Generated " + type + " at " + world.getName() + " " + cx + ", " + gy + ", " + cz);
        return true;
    }

    /** Average ground height under the footprint, or null if it is water, too steep or out of range. */
    private Integer sampleGround(World world, int cx, int cz, int radius) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        long sum = 0;
        int samples = 0;
        for (int i = -1; i < 8; i++) { // -1 = centre point
            int x = cx, z = cz;
            if (i >= 0) {
                double a = Math.PI / 4 * i;
                x = cx + (int) Math.round((radius - 1) * Math.cos(a));
                z = cz + (int) Math.round((radius - 1) * Math.sin(a));
            }
            int y = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            if (world.getBlockAt(x, y, z).isLiquid()) return null;
            min = Math.min(min, y);
            max = Math.max(max, y);
            sum += y;
            samples++;
        }
        if (max - min > getConfig().getInt("natural.max-slope", 4)) return null;
        int gy = (int) Math.round((double) sum / samples);
        if (gy < world.getMinHeight() + 30 || gy > world.getMaxHeight() - 20) return null;
        return gy;
    }

    private boolean tooClose(String world, int x, int z, double dist) {
        for (BasePos b : bases) {
            if (b.world().equals(world) && Math.hypot(b.x() - x, b.z() - z) < dist) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ commands

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(Component.text("/larp spawn [type] | locate | types | reload", NamedTextColor.GOLD));
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> {
                reloadConfig();
                loadLoot();
                sender.sendMessage(Component.text("DonutLarp reloaded.", NamedTextColor.GREEN));
            }
            case "types" -> {
                StringBuilder sb = new StringBuilder();
                for (BaseType t : BaseType.values()) sb.append(sb.isEmpty() ? "" : ", ").append(t.name().toLowerCase(Locale.ROOT));
                sender.sendMessage(Component.text("Base types: " + sb + " (or 'random')", NamedTextColor.YELLOW));
            }
            case "spawn" -> {
                if (!(sender instanceof Player p)) {
                    sender.sendMessage(Component.text("Players only.", NamedTextColor.RED));
                    return true;
                }
                BaseType type;
                if (args.length > 1 && !args[1].equalsIgnoreCase("random")) {
                    type = BaseType.parse(args[1]);
                    if (type == null) {
                        p.sendMessage(Component.text("Unknown type. Use /larp types.", NamedTextColor.RED));
                        return true;
                    }
                } else {
                    type = randomType();
                }
                Location l = p.getLocation();
                // Build a few blocks in front of the player so they don't end up inside the walls.
                int x = l.getBlockX() + (int) Math.round(l.getDirection().getX() * (type.radius + 2));
                int z = l.getBlockZ() + (int) Math.round(l.getDirection().getZ() * (type.radius + 2));
                int gy = p.getWorld().getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
                generator.generate(p.getWorld(), type, x, gy, z, random);
                bases.add(new BasePos(p.getWorld().getName(), x, z, type));
                saveBases();
                p.sendMessage(Component.text("Spawned " + type.name().toLowerCase(Locale.ROOT)
                        + " at " + x + ", " + gy + ", " + z + ".", NamedTextColor.LIGHT_PURPLE));
            }
            case "locate" -> {
                if (!(sender instanceof Player p)) {
                    sender.sendMessage(Component.text("Players only.", NamedTextColor.RED));
                    return true;
                }
                BasePos best = null;
                double bestDist = Double.MAX_VALUE;
                for (BasePos b : bases) {
                    if (!b.world().equals(p.getWorld().getName())) continue;
                    double d = Math.hypot(b.x() - p.getLocation().getX(), b.z() - p.getLocation().getZ());
                    if (d < bestDist) {
                        bestDist = d;
                        best = b;
                    }
                }
                if (best == null) {
                    p.sendMessage(Component.text("No larp bases known in this world yet.", NamedTextColor.YELLOW));
                } else {
                    p.sendMessage(Component.text("Nearest base: "
                            + (best.type() == null ? "unknown" : best.type().name().toLowerCase(Locale.ROOT))
                            + " at X " + best.x() + ", Z " + best.z()
                            + " (" + Math.round(bestDist) + " blocks away)", NamedTextColor.LIGHT_PURPLE));
                }
            }
            default -> sender.sendMessage(Component.text("Unknown subcommand.", NamedTextColor.RED));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("spawn", "locate", "types", "reload")) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) out.add(s);
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("spawn")) {
            for (BaseType t : BaseType.values()) {
                String n = t.name().toLowerCase(Locale.ROOT);
                if (n.startsWith(args[1].toLowerCase(Locale.ROOT))) out.add(n);
            }
            if ("random".startsWith(args[1].toLowerCase(Locale.ROOT))) out.add("random");
        }
        return out;
    }
}

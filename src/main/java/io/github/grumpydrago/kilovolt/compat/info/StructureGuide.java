package io.github.grumpydrago.kilovolt.compat.info;

import io.github.grumpydrago.kilovolt.multiblock.BessBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.HydroPlantBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.LargeWindBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.MultiblockPattern;
import io.github.grumpydrago.kilovolt.multiblock.SteamPlantBlockEntity;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.block.Block;

/**
 * How to build each power station, for recipe viewers and the guide book. Fixed-shape plants come straight from
 * their {@link MultiblockPattern}; the open-ended ones (wind tower height, number of battery racks) show a
 * smallest working example.
 *
 * @param id       short name, e.g. {@code steam_plant}
 * @param layers   {@code layers[y][z]}: bottom layer first, front row (where the player stands) first;
 *                 {@code 'C'} is the controller, {@code ' '} is anything
 * @param key      the block for each other letter
 * @param tooltips how many {@code tooltip.kilovolt.<controller>.N} lines describe it
 */
public record StructureGuide(String id, Block controller, String[][] layers, Map<Character, Block> key,
                             double ratedWatts, int tooltips) {

    public StructureGuide {
        key = java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(key)); // stable order for datagen
    }

    public static List<StructureGuide> all() {
        List<StructureGuide> out = new ArrayList<>();
        out.add(of("steam_plant", KVBlocks.STEAM_PLANT_CONTROLLER.get(), SteamPlantBlockEntity.PATTERN,
                SteamPlantBlockEntity.RATED_WATTS));
        out.add(of("hydro_plant", KVBlocks.HYDRO_PLANT_CONTROLLER.get(), HydroPlantBlockEntity.PATTERN,
                HydroPlantBlockEntity.RATED_WATTS));
        out.add(of("pumped_storage", KVBlocks.PUMPED_STORAGE_CONTROLLER.get(), HydroPlantBlockEntity.PATTERN,
                HydroPlantBlockEntity.RATED_WATTS));
        out.add(of("gas_turbine", KVBlocks.GAS_TURBINE_CONTROLLER.get(),
                io.github.grumpydrago.kilovolt.multiblock.GasTurbineBlockEntity.PATTERN,
                io.github.grumpydrago.kilovolt.multiblock.GasTurbineBlockEntity.RATED_WATTS));
        out.add(of("large_arc_furnace", KVBlocks.LARGE_ARC_FURNACE_CONTROLLER.get(),
                io.github.grumpydrago.kilovolt.multiblock.LargeArcFurnaceBlockEntity.PATTERN,
                io.github.grumpydrago.kilovolt.multiblock.LargeArcFurnaceBlockEntity.RATED_WATTS));
        String[][] wind = new String[LargeWindBlockEntity.MIN_TOWER + 2][];
        wind[0] = new String[] {"G"};
        for (int y = 1; y <= LargeWindBlockEntity.MIN_TOWER; y++) {
            wind[y] = new String[] {"T"};
        }
        wind[wind.length - 1] = new String[] {"C"};
        out.add(new StructureGuide("large_wind", KVBlocks.WIND_NACELLE.get(), wind,
                Map.of('G', KVBlocks.GENERATOR_TERMINAL.get(), 'T', KVBlocks.WIND_TOWER.get()),
                LargeWindBlockEntity.RATED_WATTS, 3));
        out.add(new StructureGuide("bess", KVBlocks.BESS_CONTROLLER.get(), new String[][] {
                {" C ", "RRR", "RRR"},
                {"   ", "RRR", "RRR"},
        }, Map.of('R', KVBlocks.BESS_RACK.get()), BessBlockEntity.PCS_WATTS, 3));
        return out;
    }

    private static StructureGuide of(String id, Block controller, MultiblockPattern pattern, double watts) {
        Map<Character, Block> key = new LinkedHashMap<>();
        pattern.key().forEach((ch, part) -> {
            if (part.block() != null) {
                key.put(ch, part.block());
            }
        });
        return new StructureGuide(id, controller, pattern.layers(), key, watts, 3);
    }

    /** The guide for the plant whose controller is {@code controller}, if any. */
    public static java.util.Optional<StructureGuide> forController(Block controller) {
        return all().stream().filter(g -> g.controller() == controller).findFirst();
    }

    /** This layout as a pattern, to place or preview it around a controller. */
    public MultiblockPattern pattern() {
        Map<Character, MultiblockPattern.Part> parts = new java.util.HashMap<>();
        key.forEach((ch, block) -> parts.put(ch, MultiblockPattern.Part.of(block)));
        return new MultiblockPattern(layers, parts);
    }

    public int height() {
        return layers.length;
    }

    public int depth() {
        int d = 0;
        for (String[] layer : layers) {
            d = Math.max(d, layer.length);
        }
        return d;
    }

    public int width() {
        int w = 0;
        for (String[] layer : layers) {
            for (String row : layer) {
                w = Math.max(w, row.length());
            }
        }
        return w;
    }

    /** The block at a cell, or null for "anything". */
    public Block at(int x, int y, int z) {
        if (y >= layers.length || z >= layers[y].length || x >= layers[y][z].length()) {
            return null;
        }
        char ch = layers[y][z].charAt(x);
        return ch == 'C' ? controller : key.get(ch);
    }

    /** Every block it takes, in order of first appearance, with counts (controller included). */
    public Map<Block, Integer> materials() {
        Map<Block, Integer> out = new LinkedHashMap<>();
        out.put(controller, 1);
        for (String[] layer : layers) {
            for (String row : layer) {
                for (char ch : row.toCharArray()) {
                    Block b = key.get(ch);
                    if (b != null) {
                        out.merge(b, 1, Integer::sum);
                    }
                }
            }
        }
        return out;
    }

    public String tooltipKey(int line) {
        return controller.getDescriptionId().replace("block.kilovolt.", "tooltip.kilovolt.") + "." + line;
    }
}

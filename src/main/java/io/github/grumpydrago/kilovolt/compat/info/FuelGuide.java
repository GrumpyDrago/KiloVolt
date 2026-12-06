package io.github.grumpydrago.kilovolt.compat.info;

import io.github.grumpydrago.kilovolt.blockentity.DieselGeneratorBlockEntity;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVDataMaps;
import io.github.grumpydrago.kilovolt.registry.KVDataMaps.LiquidFuel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * The liquid fuels page for recipe viewers: every fluid the {@code kilovolt:liquid_fuels} data map lists (from any
 * mod, or added by a pack), with its heat and what it runs.
 */
public record FuelGuide(Fluid fluid, LiquidFuel fuel) {

    public static List<FuelGuide> all() {
        List<FuelGuide> out = new ArrayList<>();
        BuiltInRegistries.FLUID.getDataMap(KVDataMaps.LIQUID_FUELS).forEach((key, fuel) -> {
            Fluid fluid = BuiltInRegistries.FLUID.get(key);
            boolean flowing = fluid instanceof FlowingFluid f && f.getSource() != fluid;
            if (fluid != Fluids.EMPTY && !flowing) {
                out.add(new FuelGuide(fluid, fuel));
            }
        });
        out.sort(Comparator.comparing(g -> BuiltInRegistries.FLUID.getKey(g.fluid()).toString()));
        return out;
    }

    public String path() {
        var key = BuiltInRegistries.FLUID.getKey(fluid);
        return key.getNamespace() + "/" + key.getPath();
    }

    /** The page's text, one line each. */
    public List<Component> lines() {
        double heat = fuel.joulesPerBucket();
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("info.kilovolt.fuel.heat", Units.energy(heat)));
        if (fuel.engine()) {
            double electric = heat * DieselGeneratorBlockEntity.EFFICIENCY;
            double fullLoad = heat / (DieselGeneratorBlockEntity.RATED_WATTS / DieselGeneratorBlockEntity.EFFICIENCY);
            lines.add(Component.translatable("info.kilovolt.fuel.engine", Units.energy(electric)));
            lines.add(Component.translatable("info.kilovolt.fuel.runtime", Units.seconds(fullLoad))
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else {
            lines.add(Component.translatable("info.kilovolt.fuel.boiler_only").withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }
}

package io.github.grumpydrago.kilovolt.compat.info;

import io.github.grumpydrago.kilovolt.grid.OverheadLines;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.CircuitType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/** The cable chart for recipe viewers and the guide book: every cable and overhead line with its ratings. */
public record ConductorGuide(Item item, CableSpec spec, boolean overhead) {

    public static List<ConductorGuide> all() {
        List<ConductorGuide> out = new ArrayList<>();
        KVItems.CABLE_ITEMS.forEach(i -> out.add(new ConductorGuide(i.get(), i.get().spec(), false)));
        KVItems.WIRE_COILS.forEach(i -> out.add(new ConductorGuide(i.get(), i.get().spec(), true)));
        return out;
    }

    /** The chart row, one line each. */
    public List<Component> lines() {
        double volts = spec.voltageClass().systemVolts();
        CircuitType circuit = CircuitType.SINGLE_PHASE;
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("info.kilovolt.conductor.class", spec.voltageClass().name(),
                Units.volts(volts)));
        lines.add(Component.translatable("info.kilovolt.conductor.rating", Units.amps(spec.ratedAmps()),
                Units.watts(spec.ratedWatts(volts, circuit))));
        if (overhead) {
            lines.add(Component.translatable("info.kilovolt.conductor.span",
                    (int) OverheadLines.maxSpan(spec.voltageClass())));
        } else {
            lines.add(Component.translatable("info.kilovolt.conductor.run",
                    String.format(Locale.ROOT, "%.0f", spec.maxRunMetres(volts, 0.05, circuit))));
        }
        lines.add(Component.translatable("info.kilovolt.conductor.size", spec.equivalentSize(),
                String.format(Locale.ROOT, "%.3f", spec.ohmsPerMetre() * 1000)).withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }
}

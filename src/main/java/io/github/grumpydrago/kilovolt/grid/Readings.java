package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.blockentity.ElectricalBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.FeLoadBankBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.FeOutletBlockEntity;
import io.github.grumpydrago.kilovolt.sim.grid.ThermalStage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** Builds {@link Reading}s for blocks and turns them into text (multimeter chat and Jade tooltip). */
public final class Readings {
    private Readings() {}

    /** Server side. Null when the block isn't electrical. */
    public static @Nullable Reading at(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof FeLoadBankBlockEntity bank) {
            return Reading.feOnly(Reading.Kind.FE_LOAD_BANK, bank.averageFePerTick());
        }
        if (!(be instanceof ElectricalBlockEntity electrical)) {
            return null;
        }
        GridManager grid = GridManager.getIfPresent(level);
        Reading reading = grid == null ? null : grid.read(pos, electrical.readingKind());
        if (reading != null && be instanceof FeOutletBlockEntity outlet) {
            reading = reading.withFePerTick(outlet.deliveredFePerTick());
        }
        return reading;
    }

    /**
     * @param detailed include the whole-grid summary line (multimeter)
     */
    public static List<Component> lines(Reading r, boolean detailed) {
        List<Component> out = new ArrayList<>();
        if (!r.onGrid()) {
            out.add(Component.translatable("readout.kilovolt.fe_received", Units.fe(r.fePerTick())));
            return out;
        }
        if (!r.energised()) {
            out.add(Component.translatable("readout.kilovolt.dead").withStyle(ChatFormatting.RED));
            return out;
        }

        double pu = r.voltsPerUnit();
        out.add(Component.translatable("readout.kilovolt.voltage",
                Units.volts(r.volts()), coloured(Units.percent(pu), voltageColour(pu))));

        if (r.ratedAmps() > 0) {
            double f = r.loadFraction();
            out.add(Component.translatable("readout.kilovolt.current_rated",
                    Units.amps(r.amps()), Units.amps(r.ratedAmps()), coloured(Units.percent(f), loadColour(f))));
        } else if (r.amps() > 0.05) {
            out.add(Component.translatable("readout.kilovolt.current", Units.amps(r.amps())));
        }
        if (r.stage() != ThermalStage.NORMAL) {
            out.add(Component.translatable("readout.kilovolt.stage." + r.stage().name().toLowerCase(java.util.Locale.ROOT))
                    .withStyle(r.stage() == ThermalStage.WARM ? ChatFormatting.YELLOW : ChatFormatting.RED));
        }

        switch (r.kind()) {
            case GENERATOR -> out.add(Component.translatable("readout.kilovolt.output", Units.watts(r.outputWatts())));
            case HEATER, FE_OUTLET -> {
                double sat = r.demandWatts() > 0 ? r.servedWatts() / r.demandWatts() : 1;
                out.add(Component.translatable("readout.kilovolt.load",
                        Units.watts(r.servedWatts()), Units.watts(r.demandWatts()))
                        .withStyle(sat >= 0.99 ? ChatFormatting.RESET : ChatFormatting.GOLD));
            }
            default -> { }
        }
        if (r.kind() == Reading.Kind.FE_OUTLET) {
            out.add(Component.translatable("readout.kilovolt.fe_delivered", Units.fe(r.fePerTick())));
        }
        if (detailed) {
            out.add(Component.translatable("readout.kilovolt.grid", r.gridNodes(), Units.watts(r.gridDemandWatts()),
                    Units.watts(r.gridGenerationWatts()), Units.watts(r.gridLossWatts()))
                    .withStyle(ChatFormatting.GRAY));
        }
        return out;
    }

    private static MutableComponent coloured(String text, ChatFormatting colour) {
        return Component.literal(text).withStyle(colour);
    }

    /** Green within 5 % of nominal, yellow within 10 %, red beyond. */
    static ChatFormatting voltageColour(double pu) {
        double dev = Math.abs(1 - pu);
        return dev <= 0.05 ? ChatFormatting.GREEN : dev <= 0.10 ? ChatFormatting.YELLOW : ChatFormatting.RED;
    }

    /** Green up to 80 % of rating, yellow up to 100 %, red when overloaded. */
    static ChatFormatting loadColour(double fraction) {
        return fraction <= 0.8 ? ChatFormatting.GREEN : fraction <= 1.0 ? ChatFormatting.YELLOW : ChatFormatting.RED;
    }
}

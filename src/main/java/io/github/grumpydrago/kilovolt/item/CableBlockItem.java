package io.github.grumpydrago.kilovolt.item;

import io.github.grumpydrago.kilovolt.block.CableBlock;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.CircuitType;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.fml.loading.FMLEnvironment;

/** Cable item with the player-facing rating tooltip (real cross-section only while holding Shift). */
public class CableBlockItem extends BlockItem {
    private final CableSpec spec;

    public CableBlockItem(CableBlock block, Properties properties) {
        super(block, properties);
        this.spec = block.spec();
    }

    public CableSpec spec() {
        return spec;
    }

    /** The cable item for a spec (light / standard / heavy LV). */
    public static Item forSpec(CableSpec spec) {
        for (var item : KVItems.CABLE_ITEMS) {
            if (item.get().spec() == spec) {
                return item.get();
            }
        }
        throw new IllegalArgumentException("No cable item for " + spec.id());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        double volts = spec.voltageClass().systemVolts();
        CircuitType circuit = CircuitType.SINGLE_PHASE;
        tooltip.add(Component.translatable("tooltip.kilovolt.cable.rating", Units.amps(spec.ratedAmps()),
                Units.watts(spec.ratedWatts(volts, circuit)), Units.volts(volts)).withStyle(ChatFormatting.GRAY));
        if (spec.twoCore()) {
            tooltip.add(Component.translatable("tooltip.kilovolt.cable.two_core").withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.kilovolt.cable.run",
                String.format(Locale.ROOT, "%.0f", spec.maxRunMetres(volts, 0.05, circuit)))
                .withStyle(ChatFormatting.GRAY));
        if (shiftDown()) {
            tooltip.add(Component.translatable("tooltip.kilovolt.cable.detail", spec.equivalentSize(),
                    String.format(Locale.ROOT, "%.2f", spec.ohmsPerMetre() * 1000)).withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.kilovolt.hold_shift").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static boolean shiftDown() {
        return FMLEnvironment.dist.isClient() && ClientKeys.shift();
    }

    /** Isolated so the client-only Screen class is only touched on the client. */
    private static final class ClientKeys {
        static boolean shift() {
            return net.minecraft.client.gui.screens.Screen.hasShiftDown();
        }
    }
}

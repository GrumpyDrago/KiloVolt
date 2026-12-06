package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.grid.BatteryCharge;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import io.github.grumpydrago.kilovolt.sim.storage.BatteryChemistry;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A 48 V battery module. Batteries touching each other form a rack; put an inverter's back against the
 * rack to use it. The front shows the charge in five steps ({@link #CHARGE}).
 */
public class BatteryBlock extends TickingEntityBlock {
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 4);

    private final BatteryChemistry chemistry;

    public BatteryBlock(BatteryChemistry chemistry, Properties properties,
                        Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        this.chemistry = chemistry;
        registerDefaultState(stateDefinition.any().setValue(CHARGE, 0));
    }

    public BatteryChemistry chemistry() {
        return chemistry;
    }

    @Override
    protected boolean comparatorOutput() {
        return true;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHARGE);
    }

    /** 0 when empty, 4 when (nearly) full. */
    public static int level(double soc) {
        return soc <= 0.005 ? 0 : Math.min(4, 1 + (int) (soc * 4));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt.battery.spec", Units.energy(chemistry.capacityWh * 3600),
                Units.watts(chemistry.dischargeRateC * chemistry.capacityWh),
                Units.watts(chemistry.chargeRateC * chemistry.capacityWh)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.battery.life",
                Units.percent(chemistry.roundTripEfficiency()),
                String.format(Locale.ROOT, "%.0f", chemistry.cycleLife)).withStyle(ChatFormatting.GRAY));
        BatteryCharge charge = stack.get(KVDataComponents.BATTERY.get());
        if (charge != null) {
            double cap = chemistry.capacityWh * charge.health();
            tooltip.add(Component.translatable("tooltip.kilovolt.battery.charge",
                    Units.percent(cap > 0 ? charge.energyWh() / cap : 0), Units.percent(charge.health()))
                    .withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable("tooltip.kilovolt.battery.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}

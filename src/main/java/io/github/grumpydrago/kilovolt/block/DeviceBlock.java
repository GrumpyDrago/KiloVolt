package io.github.grumpydrago.kilovolt.block;

import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** A full-cube electrical device (generator, outlet, ...) that joins the grid. */
public class DeviceBlock extends TickingEntityBlock implements ElectricalBlock {
    public DeviceBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
    }
}

package io.github.grumpydrago.kilovolt.block;

import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** A full-cube electrical device (generator, outlet, ...) that joins the grid. */
public class DeviceBlock extends TickingEntityBlock implements ElectricalBlock {
    public DeviceBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
    }

    /** The FE outlet's sockets sit 7 px up on each side. */
    @Override
    public float cableEntryHeight(net.minecraft.world.level.block.state.BlockState state,
                                  net.minecraft.core.Direction side) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(this).getPath().equals("fe_outlet")
                ? 7f : Float.NaN;
    }
}

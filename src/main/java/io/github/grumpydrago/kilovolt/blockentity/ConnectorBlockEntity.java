package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Grid node for a wire connector; the wires themselves live in {@code OverheadWires}. */
public class ConnectorBlockEntity extends ElectricalBlockEntity {
    public ConnectorBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.CONNECTOR.get(), pos, state);
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.connector(getBlockState().getBlock() instanceof ConnectorBlock c
                ? c.voltageClass() : VoltageClass.LV);
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.CONNECTOR;
    }
}

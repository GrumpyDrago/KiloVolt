package io.github.grumpydrago.kilovolt.block;

import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** The standing lamp: an E27 fitting that comes with an incandescent bulb. */
public class LampBlock extends LightFixtureBlock {
    public LampBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(Fixture.LAMP, properties, type);
    }
}

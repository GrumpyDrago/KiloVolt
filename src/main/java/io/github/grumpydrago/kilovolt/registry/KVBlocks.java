package io.github.grumpydrago.kilovolt.registry;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.CableBlock;
import io.github.grumpydrago.kilovolt.block.DeviceBlock;
import io.github.grumpydrago.kilovolt.block.HeaterBlock;
import io.github.grumpydrago.kilovolt.block.TickingEntityBlock;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.Cables;
import java.util.List;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class KVBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(KiloVolt.MOD_ID);

    public static final DeferredBlock<CableBlock> LIGHT_LV_CABLE = cable(Cables.LIGHT_LV, 2, MapColor.COLOR_LIGHT_GRAY);
    public static final DeferredBlock<CableBlock> STANDARD_LV_CABLE = cable(Cables.STANDARD_LV, 3, MapColor.COLOR_BLACK);
    public static final DeferredBlock<CableBlock> HEAVY_LV_CABLE = cable(Cables.HEAVY_LV, 4, MapColor.COLOR_ORANGE);

    public static final DeferredBlock<DeviceBlock> CREATIVE_GENERATOR = BLOCKS.register("creative_generator",
            () -> new DeviceBlock(device().mapColor(MapColor.COLOR_PURPLE).strength(-1f, 3_600_000f),
                    KVBlockEntities.CREATIVE_GENERATOR));

    public static final DeferredBlock<HeaterBlock> RESISTIVE_HEATER = BLOCKS.register("resistive_heater",
            () -> new HeaterBlock(device().mapColor(MapColor.COLOR_RED)
                    .lightLevel(s -> s.getValue(HeaterBlock.LIT) ? 9 : 0), KVBlockEntities.RESISTIVE_HEATER));

    public static final DeferredBlock<DeviceBlock> FE_OUTLET = BLOCKS.register("fe_outlet",
            () -> new DeviceBlock(device().mapColor(MapColor.METAL), KVBlockEntities.FE_OUTLET));

    public static final DeferredBlock<TickingEntityBlock> FE_LOAD_BANK = BLOCKS.register("fe_load_bank",
            () -> new TickingEntityBlock(device().mapColor(MapColor.COLOR_CYAN), KVBlockEntities.FE_LOAD_BANK));

    public static final List<DeferredBlock<CableBlock>> CABLES = List.of(LIGHT_LV_CABLE, STANDARD_LV_CABLE, HEAVY_LV_CABLE);

    private static DeferredBlock<CableBlock> cable(CableSpec spec, int radius, MapColor color) {
        return BLOCKS.register(spec.id() + "_cable", () -> new CableBlock(spec, radius,
                BlockBehaviour.Properties.of().mapColor(color).strength(0.3f).sound(SoundType.WOOL).noOcclusion()));
    }

    private static BlockBehaviour.Properties device() {
        return BlockBehaviour.Properties.of().strength(2.0f, 6.0f).sound(SoundType.METAL);
    }

    private KVBlocks() {}
}

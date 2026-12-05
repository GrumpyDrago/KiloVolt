package io.github.grumpydrago.kilovolt.registry;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.CableBlock;
import io.github.grumpydrago.kilovolt.block.CableRouteBlock;
import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import io.github.grumpydrago.kilovolt.block.DistributionBoardBlock;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.LampBlock;
import io.github.grumpydrago.kilovolt.block.JunctionBoxBlock;
import io.github.grumpydrago.kilovolt.block.UtilityPoleBlock;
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

    // ---- Phase 3: routes and overhead lines ----
    public static final DeferredBlock<CableRouteBlock> CABLE_TRAY = route("cable_tray", CableRouteBlock.Kind.TRAY,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5f, 6f).sound(SoundType.METAL)
                    .noOcclusion());
    public static final DeferredBlock<CableRouteBlock> CABLE_TRENCH = route("cable_trench",
            CableRouteBlock.Kind.TRENCH, BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(1.5f, 6f).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<CableRouteBlock> CATWALK = route("catwalk", CableRouteBlock.Kind.CATWALK,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2f, 6f).sound(SoundType.METAL)
                    .noOcclusion());
    public static final DeferredBlock<CableRouteBlock> CONDUIT = route("conduit", CableRouteBlock.Kind.CONDUIT,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1f, 6f).sound(SoundType.METAL)
                    .noOcclusion());
    public static final List<DeferredBlock<CableRouteBlock>> ROUTES =
            List.of(CABLE_TRAY, CABLE_TRENCH, CATWALK, CONDUIT);

    public static final DeferredBlock<JunctionBoxBlock> JUNCTION_BOX = BLOCKS.register("junction_box",
            () -> new JunctionBoxBlock(device().mapColor(MapColor.COLOR_GRAY), KVBlockEntities.JUNCTION_BOX));

    public static final DeferredBlock<ConnectorBlock> LV_WIRE_CONNECTOR = BLOCKS.register("lv_wire_connector",
            () -> new ConnectorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE)
                    .strength(1f, 3f).sound(SoundType.STONE).noOcclusion(), KVBlockEntities.CONNECTOR));

    public static final DeferredBlock<UtilityPoleBlock> UTILITY_POLE = BLOCKS.register("utility_pole",
            () -> new UtilityPoleBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2f)
                    .sound(SoundType.WOOD).ignitedByLava()));

    // ---- Phase 4: distribution and protection ----
    public static final DeferredBlock<InlineDeviceBlock> CIRCUIT_BREAKER = inline("circuit_breaker",
            InlineDeviceBlock.Type.BREAKER, MapColor.QUARTZ);
    public static final DeferredBlock<InlineDeviceBlock> FUSE = inline("fuse", InlineDeviceBlock.Type.FUSE,
            MapColor.TERRACOTTA_WHITE);
    public static final DeferredBlock<InlineDeviceBlock> ISOLATOR_SWITCH = inline("isolator_switch",
            InlineDeviceBlock.Type.ISOLATOR, MapColor.COLOR_RED);
    public static final DeferredBlock<InlineDeviceBlock> CONTACTOR = inline("contactor",
            InlineDeviceBlock.Type.CONTACTOR, MapColor.COLOR_GRAY);
    public static final DeferredBlock<InlineDeviceBlock> ENERGY_METER = inline("energy_meter",
            InlineDeviceBlock.Type.METER, MapColor.COLOR_LIGHT_GRAY);
    public static final List<DeferredBlock<InlineDeviceBlock>> INLINE_DEVICES =
            List.of(CIRCUIT_BREAKER, FUSE, ISOLATOR_SWITCH, CONTACTOR, ENERGY_METER);

    public static final DeferredBlock<DistributionBoardBlock> DISTRIBUTION_BOARD = BLOCKS.register(
            "distribution_board", () -> new DistributionBoardBlock(device().mapColor(MapColor.QUARTZ),
                    KVBlockEntities.DISTRIBUTION_BOARD));

    public static final DeferredBlock<LampBlock> LAMP = BLOCKS.register("lamp", () -> new LampBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.5f).sound(SoundType.GLASS)
                    .lightLevel(s -> s.getValue(HeaterBlock.LIT) ? 15 : 0), KVBlockEntities.LAMP));

    public static final List<DeferredBlock<CableBlock>> CABLES = List.of(LIGHT_LV_CABLE, STANDARD_LV_CABLE, HEAVY_LV_CABLE);

    private static DeferredBlock<InlineDeviceBlock> inline(String name, InlineDeviceBlock.Type type, MapColor color) {
        return BLOCKS.register(name, () -> new InlineDeviceBlock(type, device().mapColor(color),
                KVBlockEntities.INLINE_DEVICE));
    }

    private static DeferredBlock<CableRouteBlock> route(String name, CableRouteBlock.Kind kind,
                                                       BlockBehaviour.Properties properties) {
        return BLOCKS.register(name, () -> new CableRouteBlock(kind, properties));
    }

    private static DeferredBlock<CableBlock> cable(CableSpec spec, int radius, MapColor color) {
        return BLOCKS.register(spec.id() + "_cable", () -> new CableBlock(spec, radius,
                BlockBehaviour.Properties.of().mapColor(color).strength(0.3f).sound(SoundType.WOOL).noOcclusion()));
    }

    private static BlockBehaviour.Properties device() {
        return BlockBehaviour.Properties.of().strength(2.0f, 6.0f).sound(SoundType.METAL);
    }

    private KVBlocks() {}
}

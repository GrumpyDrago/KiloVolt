package io.github.grumpydrago.kilovolt.client.dev;

import io.github.grumpydrago.kilovolt.block.CableRouteBlock;
import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import io.github.grumpydrago.kilovolt.block.JunctionBoxBlock;
import io.github.grumpydrago.kilovolt.block.RouteCable;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.OverheadLines;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.sim.Cables;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The test scene photographed by {@link AutoShot}, built on the integrated server.
 * Everything is placed relative to {@code origin} (the ground at 0, 0 in a superflat world).
 *
 * <pre>
 * z = -9  generator, heavy cable, FE outlet, load bank
 * z = -4  generator, light cable with a T branch to a second heater
 * z =  0  generator, junction, cable tray (4 cables, slot 1 fed), junction, heater
 * z =  3  same with a catwalk (3 cables)
 * z =  6  cable trench
 * z =  9  conduit
 * z = 14+ utility poles with connectors and overhead wires
 * </pre>
 */
final class ScreenshotScene {
    private ScreenshotScene() {}

    static void build(ServerLevel level, BlockPos o) {
        // z = -9: heavy cable to an FE outlet and load bank
        set(level, o.offset(0, 0, -9), KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        for (int x = 1; x <= 5; x++) {
            set(level, o.offset(x, 0, -9), KVBlocks.HEAVY_LV_CABLE.get().defaultBlockState());
        }
        set(level, o.offset(6, 0, -9), KVBlocks.FE_OUTLET.get().defaultBlockState());
        set(level, o.offset(7, 0, -9), KVBlocks.FE_LOAD_BANK.get().defaultBlockState());

        // z = -4: light cable with a branch, going up and over
        set(level, o.offset(0, 0, -4), KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        for (int x = 1; x <= 4; x++) {
            set(level, o.offset(x, 0, -4), KVBlocks.LIGHT_LV_CABLE.get().defaultBlockState());
        }
        heater(level, o.offset(5, 0, -4), 2);
        for (int z = -5; z >= -6; z--) {
            set(level, o.offset(2, 0, z), KVBlocks.STANDARD_LV_CABLE.get().defaultBlockState());
        }
        set(level, o.offset(2, 1, -6), KVBlocks.STANDARD_LV_CABLE.get().defaultBlockState());
        heater(level, o.offset(2, 2, -6), 4);

        // z = 0..9: cable routes
        routeRow(level, o.offset(0, 0, 0), KVBlocks.CABLE_TRAY.get(), true,
                RouteCable.STANDARD, RouteCable.LIGHT, RouteCable.HEAVY, RouteCable.LIGHT);
        routeRow(level, o.offset(0, 0, 3), KVBlocks.CATWALK.get(), true,
                RouteCable.HEAVY, RouteCable.STANDARD, RouteCable.LIGHT, RouteCable.NONE);
        routeRow(level, o.offset(0, 0, 6), KVBlocks.CABLE_TRENCH.get(), false,
                RouteCable.LIGHT, RouteCable.LIGHT, RouteCable.STANDARD, RouteCable.NONE);
        routeRow(level, o.offset(0, 0, 9), KVBlocks.CONDUIT.get(), false,
                RouteCable.STANDARD, RouteCable.LIGHT, RouteCable.NONE, RouteCable.NONE);

        // z = 14+: poles and overhead lines (a 12-block span, a corner, and a lower side-mounted pair)
        BlockPos p1 = o.offset(0, 0, 14);
        BlockPos p2 = o.offset(12, 0, 14);
        BlockPos p3 = o.offset(12, 0, 26);
        for (BlockPos p : new BlockPos[] {p1, p2, p3}) {
            for (int y = 0; y < 4; y++) {
                set(level, p.above(y), KVBlocks.UTILITY_POLE.get().defaultBlockState());
            }
            set(level, p.above(4), connector(Direction.UP));
        }
        BlockPos s1 = p1.offset(1, 2, 0);
        BlockPos s2 = p2.offset(-1, 2, 0);
        set(level, s1, connector(Direction.EAST));
        set(level, s2, connector(Direction.WEST));
        set(level, p1.offset(-1, 0, 0), KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        set(level, p1.offset(-1, 1, 0), KVBlocks.LIGHT_LV_CABLE.get().defaultBlockState());
        set(level, p1.offset(-1, 2, 0), KVBlocks.LIGHT_LV_CABLE.get().defaultBlockState());
        set(level, p1.offset(-1, 3, 0), KVBlocks.LIGHT_LV_CABLE.get().defaultBlockState());
        set(level, p1.offset(-1, 4, 0), KVBlocks.LIGHT_LV_CABLE.get().defaultBlockState());
        OverheadLines.connect(level, p1.above(4), p2.above(4), Cables.LV_OVERHEAD);
        OverheadLines.connect(level, p2.above(4), p3.above(4), Cables.LV_OVERHEAD);
        OverheadLines.connect(level, s1, s2, Cables.LV_OVERHEAD);
    }

    /** Generator, junction (tap 0), seven route blocks, junction, heater. */
    private static void routeRow(ServerLevel level, BlockPos start, Block route, boolean powered,
                                 RouteCable... slots) {
        if (powered) {
            set(level, start, KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
            set(level, start.east(1), KVBlocks.JUNCTION_BOX.get().defaultBlockState());
            set(level, start.east(9), KVBlocks.JUNCTION_BOX.get().defaultBlockState()
                    .setValue(JunctionBoxBlock.TAP, 0));
            heater(level, start.east(10), 2);
        }
        BlockState state = route.defaultBlockState().setValue(CableRouteBlock.AXIS, Direction.Axis.X);
        for (int i = 0; i < slots.length; i++) {
            state = state.setValue(CableRouteBlock.SLOTS.get(i), slots[i]);
        }
        for (int x = 2; x <= 8; x++) {
            set(level, start.east(x), state);
        }
    }

    private static void heater(ServerLevel level, BlockPos pos, int setting) {
        set(level, pos, KVBlocks.RESISTIVE_HEATER.get().defaultBlockState());
        if (level.getBlockEntity(pos) instanceof ResistiveHeaterBlockEntity heater) {
            heater.setSetting(setting);
        }
    }

    private static BlockState connector(Direction facing) {
        return KVBlocks.LV_WIRE_CONNECTOR.get().defaultBlockState().setValue(ConnectorBlock.FACING, facing);
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
    }
}

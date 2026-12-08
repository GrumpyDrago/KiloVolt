package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.FaultIndicatorBlock;
import io.github.grumpydrago.kilovolt.block.GeneratorBlock;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.blockentity.FaultIndicatorBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.FuelCellBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.ProtectionSpec;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVFluids;
import io.github.grumpydrago.kilovolt.sim.protection.TripCurve;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The fuel cell, and the pole gear: auto-recloser, drop-out fuse and fault passage indicator. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PoleGearGameTests {
    private static final String WIDE = "empty_12x3x3";

    private PoleGearGameTests() {}

    private static BlockPos at(int x) {
        return new BlockPos(x, 1, 1);
    }

    private static void place(GameTestHelper h, int x, Block block) {
        h.setBlock(at(x), block);
    }

    private static void inline(GameTestHelper h, int x, Block block) {
        h.setBlock(at(x), block.defaultBlockState().setValue(InlineDeviceBlock.FACING, Direction.EAST));
    }

    private static void heater(GameTestHelper h, BlockPos pos, int setting) {
        h.setBlock(pos, KVBlocks.RESISTIVE_HEATER.get());
        ResistiveHeaterBlockEntity heater = h.getBlockEntity(pos);
        heater.setSetting(setting); // 0.5, 1, 2, 3, 5 kW
    }

    private static double served(GameTestHelper h, BlockPos pos) {
        return GridManager.get(h.getLevel()).servedWatts(GridManager.NodeKey.block(h.absolutePos(pos)));
    }

    /**
     * A fuel cell on its own holds an island up and carries a 2 kW heater from its hydrogen, giving water back;
     * at that light load it runs well over 50 % efficient.
     */
    @GameTest(template = WIDE, timeoutTicks = 300)
    public static void fuelCellRunsOnHydrogen(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.FUEL_CELL.get().defaultBlockState().setValue(GeneratorBlock.FACING, Direction.EAST));
        FuelCellBlockEntity cell = h.getBlockEntity(at(0));
        cell.hydrogen().fill(new FluidStack(KVFluids.HYDROGEN.fluid().get(), 4000), IFluidHandler.FluidAction.EXECUTE);
        place(h, 1, KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, at(2), 2);
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(served(h, at(2)) > 1900, "heater carried: " + served(h, at(2)));
                    h.assertTrue(cell.hydrogen().getFluidAmount() < 4000, "hydrogen used");
                    h.assertTrue(!cell.water().isEmpty(), "water made");
                })
                .thenExecute(() -> h.assertTrue(FuelCellBlockEntity.efficiency(cell.outputWatts()) > 0.55,
                        "light-load efficiency"))
                .thenSucceed();
    }

    /**
     * A recloser trips on a surge and closes again after its dead times (1 s, 5 s, 15 s); a fourth trip in the same
     * sequence locks it out.
     */
    @GameTest(template = WIDE, timeoutTicks = 900)
    public static void recloserRecloses(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.STANDARD_LV_CABLE.get());
        inline(h, 2, KVBlocks.POLE_RECLOSER.get());
        place(h, 3, KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, at(4), 1);
        InlineDeviceBlockEntity rec = h.getBlockEntity(at(2));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(served(h, at(4)) > 900, "fed through the recloser"))
                .thenExecute(rec::surgeTrip)
                .thenExecute(() -> h.assertTrue(!rec.isClosed(), "tripped"))
                .thenWaitUntil(() -> h.assertTrue(rec.isClosed(), "reclosed after 1 s"))
                .thenExecute(rec::surgeTrip)
                .thenWaitUntil(() -> h.assertTrue(rec.isClosed(), "reclosed after 5 s"))
                .thenExecute(rec::surgeTrip)
                .thenWaitUntil(() -> h.assertTrue(rec.isClosed(), "reclosed after 15 s"))
                .thenExecute(rec::surgeTrip)
                .thenIdle(400)
                .thenExecute(() -> {
                    h.assertTrue(!rec.isClosed(), "still open");
                    h.assertTrue(rec.isLockedOut(), "locked out after the fourth trip");
                })
                .thenSucceed();
    }

    /** A drop-out fuse blows on overload and its carrier drops (the block shows open). */
    @GameTest(template = WIDE, timeoutTicks = 300)
    public static void dropoutFuseBlows(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.STANDARD_LV_CABLE.get());
        inline(h, 2, KVBlocks.DROPOUT_FUSE.get());
        InlineDeviceBlockEntity fuse = h.getBlockEntity(at(2));
        fuse.setSpec(new ProtectionSpec(2, TripCurve.GG));
        place(h, 3, KVBlocks.STANDARD_LV_CABLE.get());
        heater(h, at(4), 2); // about 9 A through a 2 A link
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(fuse.isBlown(), "blown");
                    h.assertBlockProperty(at(2), InlineDeviceBlock.ON, false);
                })
                .thenSucceed();
    }

    /**
     * A fault passage indicator on the cable beyond a breaker latches when overcurrent through it is followed by
     * the breaker clearing it, and resets by hand.
     */
    @GameTest(template = WIDE, timeoutTicks = 600)
    public static void faultIndicatorLatches(GameTestHelper h) {
        place(h, 0, KVBlocks.CREATIVE_GENERATOR.get());
        place(h, 1, KVBlocks.HEAVY_LV_CABLE.get());
        inline(h, 2, KVBlocks.CIRCUIT_BREAKER.get());
        place(h, 3, KVBlocks.HEAVY_LV_CABLE.get());
        place(h, 4, KVBlocks.HEAVY_LV_CABLE.get());
        heater(h, new BlockPos(4, 1, 0), 4);
        heater(h, new BlockPos(4, 1, 2), 4); // 10 kW, about 43 A
        BlockPos fpiPos = new BlockPos(3, 2, 1);
        h.setBlock(fpiPos, KVBlocks.FAULT_INDICATOR.get().defaultBlockState()
                .setValue(FaultIndicatorBlock.FACING, Direction.UP));
        FaultIndicatorBlockEntity fpi = h.getBlockEntity(fpiPos);
        while (fpi.setting() != 10) {
            fpi.nextSetting(); // set below the overload (about 22 A on each of two phases)
        }
        InlineDeviceBlockEntity breaker = h.getBlockEntity(at(2));
        h.startSequence()
                .thenIdle(60)
                .thenExecute(() -> h.assertTrue(!fpi.fault(), "nothing yet while it's still on"))
                .thenExecute(() -> {
                    if (breaker.isClosed()) {
                        breaker.setClosed(false); // the protection clears it (by hand if the MCB hasn't yet)
                    }
                })
                .thenWaitUntil(() -> h.assertBlockProperty(fpiPos, FaultIndicatorBlock.FAULT, true))
                .thenExecute(fpi::reset)
                .thenExecute(() -> h.assertTrue(!fpi.fault(), "reset"))
                .thenSucceed();
    }
}

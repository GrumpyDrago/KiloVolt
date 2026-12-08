package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.MachineBlock;
import io.github.grumpydrago.kilovolt.block.PlantControllerBlock;
import io.github.grumpydrago.kilovolt.block.TransformerBlock;
import io.github.grumpydrago.kilovolt.blockentity.ElectricMachineBlockEntity;
import io.github.grumpydrago.kilovolt.menu.MachineMenu;
import io.github.grumpydrago.kilovolt.multiblock.FuelIntakeBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.GasTurbineBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.LargeArcFurnaceBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.MultiblockPattern;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVFluids;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The processing machines, the gas turbine station and the large arc furnace. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProcessingGameTests {
    private static final String ROW = "empty_12x3x3";
    private static final String BIG = "empty_16x12x16";

    private ProcessingGameTests() {}

    private static BlockPos at(int x) {
        return new BlockPos(x, 1, 1);
    }

    /** Creative generator, a cable, then the machine at x = 2. */
    private static ElectricMachineBlockEntity machine(GameTestHelper h, Block machine, Block cable) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), cable);
        h.setBlock(at(2), machine.defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        return h.getBlockEntity(at(2));
    }

    private static ItemStack output(ElectricMachineBlockEntity m) {
        return m.items().getStackInSlot(ElectricMachineBlockEntity.OUTPUT);
    }

    /** Raw ore crushes into crushed ore (one, and half the time a second), 40 kJ (8 s) at 5 kW on standard cable. */
    @GameTest(template = ROW, timeoutTicks = 500)
    public static void jawCrusherCrushesOre(GameTestHelper h) {
        ElectricMachineBlockEntity c = machine(h, KVBlocks.JAW_CRUSHER.get(), KVBlocks.STANDARD_LV_CABLE.get());
        h.assertTrue(c.insert(new ItemStack(Items.DIRT)).getCount() == 1, "dirt refused");
        c.insert(new ItemStack(Items.RAW_IRON, 2));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(c.drawnWatts() > 4_900, "full 5 kW, got " + c.drawnWatts()))
                .thenWaitUntil(() -> h.assertTrue(c.items().getStackInSlot(0).isEmpty()
                        && c.items().getStackInSlot(1).isEmpty() && c.progress() == 0, "both crushed"))
                .thenExecute(() -> {
                    int crushed = output(c).getCount()
                            + c.items().getStackInSlot(ElectricMachineBlockEntity.BYPRODUCT).getCount();
                    h.assertTrue(output(c).is(KVItems.CRUSHED_IRON_ORE.get()), "crushed iron");
                    h.assertTrue(crushed >= 2 && crushed <= 4, "2 to 4 crushed ore, got " + crushed);
                })
                .thenSucceed();
    }

    /** Flotation waits for water, then makes three concentrate from two crushed ore. */
    @GameTest(template = ROW, timeoutTicks = 400)
    public static void flotationNeedsWater(GameTestHelper h) {
        ElectricMachineBlockEntity f = machine(h, KVBlocks.FLOTATION_CELL.get(), KVBlocks.HEAVY_LV_CABLE.get());
        f.insert(new ItemStack(KVItems.CRUSHED_COPPER_ORE.get(), 2));
        h.startSequence()
                .thenIdle(20)
                .thenExecute(() -> {
                    h.assertTrue(f.status() == MachineMenu.Status.NEEDS_FLUID, "needs water, was " + f.status());
                    h.assertTrue(f.fluids().fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE) == 0,
                            "lava refused");
                    h.assertTrue(f.fluids().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE) == 1000,
                            "water taken");
                })
                .thenWaitUntil(() -> h.assertTrue(output(f).is(KVItems.COPPER_CONCENTRATE.get()) && output(f).getCount() == 3,
                        "three concentrate"))
                .thenExecute(() -> h.assertTrue(f.inputTank().getFluidAmount() == 750, "250 mB used"))
                .thenSucceed();
    }

    /** An electric pump on a water source pushes what it pumps into the machine beside it (not down into the water). */
    @GameTest(template = ROW, timeoutTicks = 400)
    public static void pumpFillsTheMachineBesideIt(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.HEAVY_LV_CABLE.get());
        h.setBlock(new BlockPos(2, 0, 1), Blocks.WATER);
        h.setBlock(at(2), KVBlocks.ELECTRIC_PUMP.get());
        h.setBlock(at(3), KVBlocks.FLOTATION_CELL.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        ElectricMachineBlockEntity cell = h.getBlockEntity(at(3));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(cell.inputTank().getFluidAmount() >= 1000,
                        "the cell is filling: " + cell.inputTank().getFluidAmount() + " mB"))
                .thenExecute(() -> h.assertTrue(cell.inputTank().getFluid().is(Fluids.WATER), "with water"))
                .thenSucceed();
    }

    /** The induction furnace runs plain furnace recipes: raw iron to an ingot in 5 s at 10 kW. */
    @GameTest(template = ROW, timeoutTicks = 300)
    public static void inductionFurnaceSmeltsAnything(GameTestHelper h) {
        ElectricMachineBlockEntity f = machine(h, KVBlocks.INDUCTION_FURNACE.get(), KVBlocks.HEAVY_LV_CABLE.get());
        h.assertTrue(f.insert(new ItemStack(Items.RAW_IRON)).isEmpty(), "smeltable accepted");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(output(f).is(Items.IRON_INGOT), "iron ingot"))
                .thenSucceed();
    }

    /** Water in, hydrogen out into the output tank. */
    @GameTest(template = ROW, timeoutTicks = 1200)
    public static void electrolyserMakesHydrogen(GameTestHelper h) {
        ElectricMachineBlockEntity e = machine(h, KVBlocks.HYDROGEN_ELECTROLYSER.get(), KVBlocks.HEAVY_LV_CABLE.get());
        e.fluids().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(e.outputTank().getFluid().is(KVFluids.HYDROGEN.fluid().get())
                        && e.outputTank().getFluidAmount() >= 100, "hydrogen made"))
                .thenExecute(() -> {
                    FluidStack out = e.fluids().drain(1000, IFluidHandler.FluidAction.SIMULATE);
                    h.assertTrue(out.is(KVFluids.HYDROGEN.fluid().get()), "pipes drain the hydrogen, not the water");
                })
                .thenSucceed();
    }

    /** An MV machine on 11 kV: creative generator, pad transformer stepping up, MV cable, chlor-alkali cell. */
    @GameTest(template = ROW, timeoutTicks = 600)
    public static void chlorAlkaliRunsOnMv(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.PAD_TRANSFORMER.get().defaultBlockState().setValue(TransformerBlock.FACING, Direction.WEST));
        h.setBlock(at(2), KVBlocks.MV_CABLE.get());
        h.setBlock(at(3), KVBlocks.CHLOR_ALKALI_CELL.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        ElectricMachineBlockEntity c = h.getBlockEntity(at(3));
        c.insert(new ItemStack(KVItems.SALT.get(), 2));
        c.fluids().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(c.drawnWatts() > 90_000, "≈ 100 kW at 11 kV, got " + c.drawnWatts()))
                .thenWaitUntil(() -> h.assertTrue(output(c).is(KVItems.CAUSTIC_SODA.get()), "caustic soda"))
                .thenExecute(() -> {
                    h.assertTrue(c.outputTank().getFluid().is(KVFluids.CHLORINE.fluid().get())
                            && c.outputTank().getFluidAmount() == 500, "500 mB chlorine");
                    h.assertTrue(c.inputTank().isEmpty(), "the bucket of water used");
                })
                .thenSucceed();
    }

    /** Builds {@code pattern} for a controller at {@code controller} (relative); returns the relative cells by letter. */
    private static Map<Character, List<BlockPos>> build(GameTestHelper h, MultiblockPattern pattern, BlockPos controller,
                                                        Direction facing, Block controllerBlock, Map<Character, Block> blocks) {
        // Worked out in test coordinates (vanilla's relativePos turns positions half round).
        Map<Character, List<BlockPos>> cells = new HashMap<>();
        pattern.forEachCell(controller, facing, (pos, ch) -> {
            h.setBlock(pos, blocks.get(ch));
            cells.computeIfAbsent(ch, k -> new ArrayList<>()).add(pos.immutable());
        });
        h.setBlock(controller, controllerBlock.defaultBlockState().setValue(PlantControllerBlock.FACING, facing));
        return cells;
    }

    /**
     * A gas turbine black-started from a temporary supply runs on hydrogen by itself, and powers a large arc
     * furnace 11 kV away: sixteen steel in one 3 MJ batch.
     */
    @GameTest(template = BIG, timeoutTicks = 1600)
    public static void gasTurbineRunsLargeArcFurnace(GameTestHelper h) {
        BlockPos turbinePos = new BlockPos(1, 2, 5);
        var turbineCells = build(h, GasTurbineBlockEntity.PATTERN, turbinePos, Direction.EAST,
                KVBlocks.GAS_TURBINE_CONTROLLER.get(), Map.of('A', KVBlocks.COMPRESSOR_CASING.get(),
                        'X', KVBlocks.COMBUSTION_CHAMBER.get(), 'F', KVBlocks.FUEL_INTAKE.get(),
                        'T', KVBlocks.TURBINE_CASING.get(), 'G', KVBlocks.GENERATOR_TERMINAL.get()));
        BlockPos furnacePos = new BlockPos(13, 2, 5);
        var furnaceCells = build(h, LargeArcFurnaceBlockEntity.PATTERN, furnacePos, Direction.WEST,
                KVBlocks.LARGE_ARC_FURNACE_CONTROLLER.get(), Map.of('R', KVBlocks.REFRACTORY_CASING.get(),
                        'E', KVBlocks.GRAPHITE_ELECTRODE.get(), 'T', KVBlocks.FURNACE_TRANSFORMER.get()));
        BlockPos terminal = turbineCells.get('G').getFirst();
        BlockPos transformer = furnaceCells.get('T').getFirst();
        h.assertTrue(terminal.equals(new BlockPos(4, 2, 5)), "terminal at the back, was " + terminal);
        h.assertTrue(transformer.equals(new BlockPos(11, 1, 5)), "furnace transformer low at the back, was " + transformer);
        for (int x = 5; x <= 10; x++) {
            h.setBlock(new BlockPos(x, 2, 5), KVBlocks.MV_CABLE.get());
        }
        h.setBlock(new BlockPos(10, 1, 5), KVBlocks.MV_CABLE.get());
        // Station supply for the starter: creative generator stepped up onto the 11 kV bus.
        h.setBlock(new BlockPos(7, 2, 4), KVBlocks.PAD_TRANSFORMER.get().defaultBlockState()
                .setValue(TransformerBlock.FACING, Direction.NORTH));
        h.setBlock(new BlockPos(7, 2, 3), KVBlocks.CREATIVE_GENERATOR.get());

        FuelIntakeBlockEntity intake = h.getBlockEntity(turbineCells.get('F').getFirst());
        h.assertTrue(intake.tank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE) == 0,
                "water isn't fuel");
        h.assertTrue(intake.tank().fill(new FluidStack(KVFluids.HYDROGEN.fluid().get(), 16_000),
                IFluidHandler.FluidAction.EXECUTE) == 16_000, "hydrogen is");
        GasTurbineBlockEntity turbine = h.getBlockEntity(turbinePos);
        LargeArcFurnaceBlockEntity furnace = h.getBlockEntity(furnacePos);
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(turbine.isFormed(), "turbine formed: " + turbine.structure().problem());
                    h.assertTrue(furnace.isFormed(), "furnace formed: " + furnace.structure().problem());
                })
                .thenWaitUntil(() -> h.assertTrue(turbine.speed() >= GasTurbineBlockEntity.LIGHT_OFF
                        && turbine.availableWatts() > 0, "lit, speed " + turbine.speed()))
                .thenExecute(() -> h.setBlock(new BlockPos(7, 2, 3), Blocks.AIR))
                .thenWaitUntil(() -> h.assertTrue(turbine.speed() >= 1, "full speed on its own, " + turbine.speed()))
                .thenExecute(() -> {
                    h.assertTrue(furnace.insert(new ItemStack(Items.IRON_INGOT, 16)).isEmpty(), "iron in");
                    h.assertTrue(furnace.insert(new ItemStack(Items.COAL, 16)).isEmpty(), "coal in");
                })
                .thenWaitUntil(() -> h.assertTrue(furnace.drawnWatts() > 500_000, "drawing big power, "
                        + furnace.drawnWatts()))
                .thenExecute(() -> h.assertTrue(turbine.outputWatts() > 500_000, "from the turbine, "
                        + turbine.outputWatts()))
                .thenWaitUntil(() -> {
                    ItemStack out = furnace.items().getStackInSlot(LargeArcFurnaceBlockEntity.OUTPUT);
                    h.assertTrue(out.is(KVItems.STEEL_INGOT.get()) && out.getCount() == 16, "sixteen steel, "
                            + out);
                })
                .thenExecute(() -> h.assertTrue(intake.tank().getFluidAmount() < 16_000, "hydrogen burnt"))
                .thenSucceed();
    }
}

package io.github.grumpydrago.kilovolt.registry;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.blockentity.CableBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.CableRouteBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ConnectorBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.DistributionBoardBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.LightFixtureBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.JunctionBoxBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.CreativeGeneratorBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.FeLoadBankBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.FeOutletBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.CapacitorBankBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.AtsBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.BessBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.FireboxHatchBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.HydroPlantBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.LargeWindBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.SteamPlantBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.WaterIntakeBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.BiomassGeneratorBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ChargeControllerBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.GeothermalBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.MicroHydroBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.SolarInverterBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.WindTurbineBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.BatteryBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InverterBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.TransformerBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.UpsBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class KVBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, KiloVolt.MOD_ID);

    @SuppressWarnings("DataFlowIssue") // the datafixer type may be null
    public static final Supplier<BlockEntityType<CableBlockEntity>> CABLE = BLOCK_ENTITIES.register("cable",
            () -> BlockEntityType.Builder.of(CableBlockEntity::new,
                    KVBlocks.CABLES.stream().map(b -> b.get()).toArray(net.minecraft.world.level.block.Block[]::new))
                    .build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<CreativeGeneratorBlockEntity>> CREATIVE_GENERATOR =
            BLOCK_ENTITIES.register("creative_generator", () -> BlockEntityType.Builder.of(
                    CreativeGeneratorBlockEntity::new, KVBlocks.CREATIVE_GENERATOR.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<ResistiveHeaterBlockEntity>> RESISTIVE_HEATER =
            BLOCK_ENTITIES.register("resistive_heater", () -> BlockEntityType.Builder.of(
                    ResistiveHeaterBlockEntity::new, KVBlocks.RESISTIVE_HEATER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<CapacitorBankBlockEntity>> CAPACITOR_BANK =
            BLOCK_ENTITIES.register("capacitor_bank", () -> BlockEntityType.Builder.of(CapacitorBankBlockEntity::new,
                    KVBlocks.LV_CAPACITOR_BANK.get(), KVBlocks.MV_CAPACITOR_BANK.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<FeOutletBlockEntity>> FE_OUTLET =
            BLOCK_ENTITIES.register("fe_outlet", () -> BlockEntityType.Builder.of(
                    FeOutletBlockEntity::new, KVBlocks.FE_OUTLET.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<FeLoadBankBlockEntity>> FE_LOAD_BANK =
            BLOCK_ENTITIES.register("fe_load_bank", () -> BlockEntityType.Builder.of(
                    FeLoadBankBlockEntity::new, KVBlocks.FE_LOAD_BANK.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<CableRouteBlockEntity>> CABLE_ROUTE =
            BLOCK_ENTITIES.register("cable_route", () -> BlockEntityType.Builder.of(CableRouteBlockEntity::new,
                    KVBlocks.ROUTES.stream().map(b -> (net.minecraft.world.level.block.Block) b.get())
                            .toArray(net.minecraft.world.level.block.Block[]::new)).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<JunctionBoxBlockEntity>> JUNCTION_BOX =
            BLOCK_ENTITIES.register("junction_box", () -> BlockEntityType.Builder.of(
                    JunctionBoxBlockEntity::new, KVBlocks.JUNCTION_BOX.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<ConnectorBlockEntity>> CONNECTOR =
            BLOCK_ENTITIES.register("wire_connector", () -> BlockEntityType.Builder.of(ConnectorBlockEntity::new,
                    KVBlocks.CONNECTORS.stream().map(b -> (net.minecraft.world.level.block.Block) b.get())
                            .toArray(net.minecraft.world.level.block.Block[]::new)).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<InlineDeviceBlockEntity>> INLINE_DEVICE =
            BLOCK_ENTITIES.register("inline_device", () -> BlockEntityType.Builder.of(InlineDeviceBlockEntity::new,
                    java.util.stream.Stream.concat(KVBlocks.INLINE_DEVICES.stream(), java.util.stream.Stream.of(
                            KVBlocks.LIGHT_SWITCH, KVBlocks.PHOTOCELL_SWITCH, KVBlocks.POLE_RECLOSER, KVBlocks.DROPOUT_FUSE)).map(b -> (net.minecraft.world.level.block.Block) b.get())
                            .toArray(net.minecraft.world.level.block.Block[]::new)).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<DistributionBoardBlockEntity>> DISTRIBUTION_BOARD =
            BLOCK_ENTITIES.register("distribution_board", () -> BlockEntityType.Builder.of(
                    DistributionBoardBlockEntity::new, KVBlocks.DISTRIBUTION_BOARD.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<LightFixtureBlockEntity>> LAMP =
            BLOCK_ENTITIES.register("lamp", () -> BlockEntityType.Builder.of(
                    LightFixtureBlockEntity::new, KVBlocks.LIGHT_FITTINGS.stream()
                            .map(b -> (net.minecraft.world.level.block.Block) b.get())
                            .toArray(net.minecraft.world.level.block.Block[]::new)).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<io.github.grumpydrago.kilovolt.blockentity.EmergencyLightBlockEntity>>
            EMERGENCY_LIGHT = BLOCK_ENTITIES.register("emergency_light", () -> BlockEntityType.Builder.of(
                    io.github.grumpydrago.kilovolt.blockentity.EmergencyLightBlockEntity::new,
                    KVBlocks.EMERGENCY_LIGHT.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<io.github.grumpydrago.kilovolt.blockentity.FuelCellBlockEntity>>
            FUEL_CELL = BLOCK_ENTITIES.register("fuel_cell", () -> BlockEntityType.Builder.of(
                    io.github.grumpydrago.kilovolt.blockentity.FuelCellBlockEntity::new,
                    KVBlocks.FUEL_CELL.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<io.github.grumpydrago.kilovolt.blockentity.FaultIndicatorBlockEntity>>
            FAULT_INDICATOR = BLOCK_ENTITIES.register("fault_indicator", () -> BlockEntityType.Builder.of(
                    io.github.grumpydrago.kilovolt.blockentity.FaultIndicatorBlockEntity::new,
                    KVBlocks.FAULT_INDICATOR.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<io.github.grumpydrago.kilovolt.blockentity.DrillingRigBlockEntity>>
            DRILLING_RIG = BLOCK_ENTITIES.register("drilling_rig", () -> BlockEntityType.Builder.of(
                    io.github.grumpydrago.kilovolt.blockentity.DrillingRigBlockEntity::new,
                    KVBlocks.DRILLING_RIG.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<TransformerBlockEntity>> TRANSFORMER =
            BLOCK_ENTITIES.register("transformer", () -> BlockEntityType.Builder.of(TransformerBlockEntity::new,
                    KVBlocks.TRANSFORMERS.stream().map(b -> (net.minecraft.world.level.block.Block) b.get())
                            .toArray(net.minecraft.world.level.block.Block[]::new)).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<BatteryBlockEntity>> BATTERY =
            BLOCK_ENTITIES.register("battery", () -> BlockEntityType.Builder.of(BatteryBlockEntity::new,
                    KVBlocks.BATTERIES.stream().map(b -> (net.minecraft.world.level.block.Block) b.get())
                            .toArray(net.minecraft.world.level.block.Block[]::new)).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<InverterBlockEntity>> INVERTER =
            BLOCK_ENTITIES.register("inverter", () -> BlockEntityType.Builder.of(InverterBlockEntity::new,
                    KVBlocks.INVERTERS.stream().map(b -> (net.minecraft.world.level.block.Block) b.get())
                            .toArray(net.minecraft.world.level.block.Block[]::new)).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<UpsBlockEntity>> UPS = BLOCK_ENTITIES.register("ups",
            () -> BlockEntityType.Builder.of(UpsBlockEntity::new, KVBlocks.UPS.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<AtsBlockEntity>> ATS = BLOCK_ENTITIES.register(
            "automatic_transfer_switch", () -> BlockEntityType.Builder.of(AtsBlockEntity::new,
                    KVBlocks.AUTOMATIC_TRANSFER_SWITCH.get()).build(null));

    // ---- Phase 7 ----
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<SolarInverterBlockEntity>> SOLAR_INVERTER = BLOCK_ENTITIES.register(
            "solar_inverter", () -> BlockEntityType.Builder.of(SolarInverterBlockEntity::new,
                    KVBlocks.SOLAR_INVERTER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<ChargeControllerBlockEntity>> CHARGE_CONTROLLER =
            BLOCK_ENTITIES.register("charge_controller", () -> BlockEntityType.Builder.of(
                    ChargeControllerBlockEntity::new, KVBlocks.CHARGE_CONTROLLER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<io.github.grumpydrago.kilovolt.blockentity.GridMonitorBlockEntity>>
            GRID_MONITOR = BLOCK_ENTITIES.register("grid_monitor", () -> BlockEntityType.Builder.of(
                    io.github.grumpydrago.kilovolt.blockentity.GridMonitorBlockEntity::new,
                    KVBlocks.GRID_MONITOR.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<WindTurbineBlockEntity>> WIND_TURBINE = BLOCK_ENTITIES.register(
            "wind_turbine", () -> BlockEntityType.Builder.of(WindTurbineBlockEntity::new,
                    KVBlocks.WIND_TURBINE.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<MicroHydroBlockEntity>> MICRO_HYDRO = BLOCK_ENTITIES.register(
            "micro_hydro_turbine", () -> BlockEntityType.Builder.of(MicroHydroBlockEntity::new,
                    KVBlocks.MICRO_HYDRO_TURBINE.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<GeothermalBlockEntity>> GEOTHERMAL = BLOCK_ENTITIES.register(
            "geothermal_generator", () -> BlockEntityType.Builder.of(GeothermalBlockEntity::new,
                    KVBlocks.GEOTHERMAL_GENERATOR.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<BiomassGeneratorBlockEntity>> BIOMASS_GENERATOR =
            BLOCK_ENTITIES.register("biomass_generator", () -> BlockEntityType.Builder.of(
                    BiomassGeneratorBlockEntity::new, KVBlocks.BIOMASS_GENERATOR.get()).build(null));
    public static final Supplier<BlockEntityType<io.github.grumpydrago.kilovolt.blockentity.DieselGeneratorBlockEntity>>
            DIESEL_GENERATOR = BLOCK_ENTITIES.register("diesel_generator", () -> BlockEntityType.Builder.of(
                    io.github.grumpydrago.kilovolt.blockentity.DieselGeneratorBlockEntity::new,
                    KVBlocks.DIESEL_GENERATOR.get()).build(null));

    // ---- Phase 8 ----
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<FireboxHatchBlockEntity>> FIREBOX_HATCH = BLOCK_ENTITIES.register(
            "firebox_hatch", () -> BlockEntityType.Builder.of(FireboxHatchBlockEntity::new,
                    KVBlocks.FIREBOX_HATCH.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<WaterIntakeBlockEntity>> WATER_INTAKE = BLOCK_ENTITIES.register(
            "water_intake", () -> BlockEntityType.Builder.of(WaterIntakeBlockEntity::new,
                    KVBlocks.WATER_INTAKE.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<SteamPlantBlockEntity>> STEAM_PLANT = BLOCK_ENTITIES.register(
            "steam_plant", () -> BlockEntityType.Builder.of(SteamPlantBlockEntity::new,
                    KVBlocks.STEAM_PLANT_CONTROLLER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<HydroPlantBlockEntity>> HYDRO_PLANT = BLOCK_ENTITIES.register(
            "hydro_plant", () -> BlockEntityType.Builder.of(HydroPlantBlockEntity::new,
                    KVBlocks.HYDRO_PLANT_CONTROLLER.get(), KVBlocks.PUMPED_STORAGE_CONTROLLER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<LargeWindBlockEntity>> LARGE_WIND = BLOCK_ENTITIES.register(
            "large_wind", () -> BlockEntityType.Builder.of(LargeWindBlockEntity::new,
                    KVBlocks.WIND_NACELLE.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<BessBlockEntity>> BESS = BLOCK_ENTITIES.register(
            "bess", () -> BlockEntityType.Builder.of(BessBlockEntity::new, KVBlocks.BESS_CONTROLLER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<io.github.grumpydrago.kilovolt.blockentity.ElectricMachineBlockEntity>>
            ELECTRIC_MACHINE = BLOCK_ENTITIES.register("electric_machine", () -> BlockEntityType.Builder.of(
                    io.github.grumpydrago.kilovolt.blockentity.ElectricMachineBlockEntity::new,
                    KVBlocks.MACHINES.stream().map(b -> (net.minecraft.world.level.block.Block) b.get())
                            .toArray(net.minecraft.world.level.block.Block[]::new)).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<io.github.grumpydrago.kilovolt.blockentity.ElectricPumpBlockEntity>>
            ELECTRIC_PUMP = BLOCK_ENTITIES.register("electric_pump", () -> BlockEntityType.Builder.of(
                    io.github.grumpydrago.kilovolt.blockentity.ElectricPumpBlockEntity::new,
                    KVBlocks.ELECTRIC_PUMP.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<io.github.grumpydrago.kilovolt.multiblock.FuelIntakeBlockEntity>>
            FUEL_INTAKE = BLOCK_ENTITIES.register("fuel_intake", () -> BlockEntityType.Builder.of(
                    io.github.grumpydrago.kilovolt.multiblock.FuelIntakeBlockEntity::new,
                    KVBlocks.FUEL_INTAKE.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<io.github.grumpydrago.kilovolt.multiblock.GasTurbineBlockEntity>>
            GAS_TURBINE = BLOCK_ENTITIES.register("gas_turbine", () -> BlockEntityType.Builder.of(
                    io.github.grumpydrago.kilovolt.multiblock.GasTurbineBlockEntity::new,
                    KVBlocks.GAS_TURBINE_CONTROLLER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<io.github.grumpydrago.kilovolt.multiblock.LargeArcFurnaceBlockEntity>>
            LARGE_ARC_FURNACE = BLOCK_ENTITIES.register("large_arc_furnace", () -> BlockEntityType.Builder.of(
                    io.github.grumpydrago.kilovolt.multiblock.LargeArcFurnaceBlockEntity::new,
                    KVBlocks.LARGE_ARC_FURNACE_CONTROLLER.get()).build(null));

    /**
     * FE capabilities: the outlet offers leftover energy for extraction; the load bank accepts.
     * Items: the biomass generator's fuel slot (hoppers, pipes).
     */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        // Fuel goes in, but automation can't take it back out (a hopper underneath would empty it).
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BIOMASS_GENERATOR.get(),
                (be, side) -> insertOnly(be.fuel()));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FIREBOX_HATCH.get(),
                (be, side) -> insertOnly(be.fuel()));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, WATER_INTAKE.get(), (be, side) -> be.tank());
        // Liquid fuel: pipes fill it but can't drain it.
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, DIESEL_GENERATOR.get(),
                (be, side) -> fillOnly(be.tank()));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FIREBOX_HATCH.get(),
                (be, side) -> fillOnly(be.tank()));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ELECTRIC_MACHINE.get(), (be, side) -> be.io());
        // Machines with tanks: pipes fill the input tank and drain the output tank.
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ELECTRIC_MACHINE.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ELECTRIC_PUMP.get(), (be, side) -> be.output());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FUEL_INTAKE.get(),
                (be, side) -> fillOnly(be.tank()));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, LARGE_ARC_FURNACE.get(), (be, side) -> be.io());
        // Fuel cell: hydrogen in, water out.
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FUEL_CELL.get(), (be, side) -> be.fluids());
        // Drilling rig: bits go in, spoil comes out.
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, DRILLING_RIG.get(), (be, side) -> be.io());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, FE_OUTLET.get(),
                (be, side) -> be.energyPort());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, FE_LOAD_BANK.get(),
                (be, side) -> be.energySink());
    }

    /** A view of {@code tank} that takes fluid in but never gives it out. */
    public static net.neoforged.neoforge.fluids.capability.IFluidHandler fillOnly(
            net.neoforged.neoforge.fluids.capability.IFluidHandler tank) {
        return new net.neoforged.neoforge.fluids.capability.IFluidHandler() {
            @Override
            public int getTanks() {
                return tank.getTanks();
            }

            @Override
            public net.neoforged.neoforge.fluids.FluidStack getFluidInTank(int i) {
                return tank.getFluidInTank(i);
            }

            @Override
            public int getTankCapacity(int i) {
                return tank.getTankCapacity(i);
            }

            @Override
            public boolean isFluidValid(int i, net.neoforged.neoforge.fluids.FluidStack stack) {
                return tank.isFluidValid(i, stack);
            }

            @Override
            public int fill(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
                return tank.fill(resource, action);
            }

            @Override
            public net.neoforged.neoforge.fluids.FluidStack drain(net.neoforged.neoforge.fluids.FluidStack resource,
                                                                  FluidAction action) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }

            @Override
            public net.neoforged.neoforge.fluids.FluidStack drain(int maxDrain, FluidAction action) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
        };
    }

    /** A view of {@code tank} that gives fluid out but takes none in. */
    public static net.neoforged.neoforge.fluids.capability.IFluidHandler drainOnly(
            net.neoforged.neoforge.fluids.capability.IFluidHandler tank) {
        return new net.neoforged.neoforge.fluids.capability.IFluidHandler() {
            @Override
            public int getTanks() {
                return tank.getTanks();
            }

            @Override
            public net.neoforged.neoforge.fluids.FluidStack getFluidInTank(int i) {
                return tank.getFluidInTank(i);
            }

            @Override
            public int getTankCapacity(int i) {
                return tank.getTankCapacity(i);
            }

            @Override
            public boolean isFluidValid(int i, net.neoforged.neoforge.fluids.FluidStack stack) {
                return false;
            }

            @Override
            public int fill(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
                return 0;
            }

            @Override
            public net.neoforged.neoforge.fluids.FluidStack drain(net.neoforged.neoforge.fluids.FluidStack resource,
                                                                  FluidAction action) {
                return tank.drain(resource, action);
            }

            @Override
            public net.neoforged.neoforge.fluids.FluidStack drain(int maxDrain, FluidAction action) {
                return tank.drain(maxDrain, action);
            }
        };
    }

    /** A view of {@code items} that takes items in but never gives them out. */
    public static net.neoforged.neoforge.items.IItemHandler insertOnly(net.neoforged.neoforge.items.IItemHandler items) {
        return new net.neoforged.neoforge.items.IItemHandler() {
            @Override
            public int getSlots() {
                return items.getSlots();
            }

            @Override
            public net.minecraft.world.item.ItemStack getStackInSlot(int slot) {
                return items.getStackInSlot(slot);
            }

            @Override
            public net.minecraft.world.item.ItemStack insertItem(int slot, net.minecraft.world.item.ItemStack stack,
                                                                 boolean simulate) {
                return items.insertItem(slot, stack, simulate);
            }

            @Override
            public net.minecraft.world.item.ItemStack extractItem(int slot, int amount, boolean simulate) {
                return net.minecraft.world.item.ItemStack.EMPTY;
            }

            @Override
            public int getSlotLimit(int slot) {
                return items.getSlotLimit(slot);
            }

            @Override
            public boolean isItemValid(int slot, net.minecraft.world.item.ItemStack stack) {
                return items.isItemValid(slot, stack);
            }
        };
    }

    private KVBlockEntities() {}
}

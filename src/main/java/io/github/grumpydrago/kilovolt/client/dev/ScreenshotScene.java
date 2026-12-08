package io.github.grumpydrago.kilovolt.client.dev;

import io.github.grumpydrago.kilovolt.block.BackupDeviceBlock;
import io.github.grumpydrago.kilovolt.block.CableRouteBlock;
import io.github.grumpydrago.kilovolt.block.InverterBlock;
import io.github.grumpydrago.kilovolt.block.ChargeControllerBlock;
import io.github.grumpydrago.kilovolt.block.GeneratorBlock;
import io.github.grumpydrago.kilovolt.block.GridMonitorBlock;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.block.PlantControllerBlock;
import io.github.grumpydrago.kilovolt.multiblock.BessBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.FireboxHatchBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.HydroPlantBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.MultiblockPattern;
import io.github.grumpydrago.kilovolt.multiblock.SteamPlantBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.BiomassGeneratorBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import io.github.grumpydrago.kilovolt.blockentity.BatteryBlockEntity;
import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import io.github.grumpydrago.kilovolt.block.CrossarmBlock;
import io.github.grumpydrago.kilovolt.block.TransformerBlock;
import io.github.grumpydrago.kilovolt.block.DistributionBoardBlock;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.JunctionBoxBlock;
import io.github.grumpydrago.kilovolt.block.RouteCable;
import io.github.grumpydrago.kilovolt.blockentity.DistributionBoardBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.ProtectionSpec;
import io.github.grumpydrago.kilovolt.sim.protection.TripCurve;
import net.minecraft.world.level.block.Blocks;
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
 * z = -20 storage: battery racks with hybrid and grid-tie inverters, a UPS on battery, an ATS on backup
 * x = 30+ transmission: step-up substation, HV line over a lattice tower, step-down substation,
 *         and (z = 8) an MV overhead line to a pole-mounted transformer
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
        // capacitor banks: an LV one on the heavy cable (two steps in), an MV one on its own
        set(level, o.offset(3, 0, -10), KVBlocks.LV_CAPACITOR_BANK.get().defaultBlockState());
        if (level.getBlockEntity(o.offset(3, 0, -10))
                instanceof io.github.grumpydrago.kilovolt.blockentity.CapacitorBankBlockEntity bank) {
            bank.setSetting(2);
        }
        set(level, o.offset(5, 0, -11), KVBlocks.MV_CAPACITOR_BANK.get().defaultBlockState());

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

        // West of them: trays joining into a T and a corner.
        BlockState joined = CableRouteBlock.straight(KVBlocks.CABLE_TRAY.get().defaultBlockState(), Direction.Axis.X)
                .setValue(CableRouteBlock.SLOTS.get(0), RouteCable.STANDARD)
                .setValue(CableRouteBlock.SLOTS.get(1), RouteCable.LIGHT)
                .setValue(CableRouteBlock.SLOTS.get(2), RouteCable.HEAVY);
        BlockState branch = CableRouteBlock.straight(joined, Direction.Axis.Z);
        for (BlockPos p : new BlockPos[] {o.offset(-7, 0, 0), o.offset(-6, 0, 0), o.offset(-5, 0, 0),
                o.offset(-4, 0, 0), o.offset(-5, 0, 1), o.offset(-5, 0, 2), o.offset(-5, 0, 3), o.offset(-4, 0, 3),
                o.offset(-3, 0, 3)}) {
            set(level, p, p.getX() == o.getX() - 5 && p.getZ() > o.getZ() ? branch : joined);
        }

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

        wallCables(level, o.offset(-20, 0, -8));
        // Unformed plant controllers in a row, fronts to the north.
        int cx = -20;
        for (var c : java.util.List.of(KVBlocks.GAS_TURBINE_CONTROLLER, KVBlocks.STEAM_PLANT_CONTROLLER,
                KVBlocks.HYDRO_PLANT_CONTROLLER, KVBlocks.PUMPED_STORAGE_CONTROLLER,
                KVBlocks.LARGE_ARC_FURNACE_CONTROLLER)) {
            set(level, o.offset(cx, 0, -14), c.get().defaultBlockState()
                    .setValue(io.github.grumpydrago.kilovolt.block.PlantControllerBlock.FACING, Direction.SOUTH));
            cx += 2;
        }
        devices(level, o.offset(0, 0, -14));
        board(level, o.offset(16, 0, 0));
        transmission(level, o.offset(30, 0, 0));
        storage(level, o.offset(0, 0, -20));
        renewables(level, o.offset(0, 0, -30));
        powerStations(level, o.offset(0, 0, -50));
        // An unfinished steam plant: controller and the first boiler layer, for the build preview shot.
        BlockPos unfinished = o.offset(40, 0, -60);
        set(level, unfinished.above(), KVBlocks.STEAM_PLANT_CONTROLLER.get().defaultBlockState()
                .setValue(io.github.grumpydrago.kilovolt.block.PlantControllerBlock.FACING, Direction.SOUTH));
        for (int x = -1; x <= 1; x++) {
            for (int z = 0; z <= 2; z++) {
                set(level, unfinished.offset(x, 0, z), KVBlocks.BOILER_CASING.get().defaultBlockState());
            }
        }
        gridDynamics(level, o.offset(40, 0, -30));
        hazards(level, o.offset(40, 0, -38));
        materials(level, o.offset(60, 0, -30));
        processing(level, o.offset(60, 0, -42));
        lighting(level, o.offset(-45, 0, 0));
    }

    /**
     * The processing machines in a row facing north: the LV ones on a heavy cable (the crusher and flotation cell
     * working), the 11 kV ones beyond on MV cable through a pad transformer (the crystal puller
     * working); behind them a gas turbine station and a large arc furnace.
     */
    private static void processing(ServerLevel level, BlockPos r) {
        BlockState heavy = KVBlocks.HEAVY_LV_CABLE.get().defaultBlockState();
        BlockState mvCable = KVBlocks.MV_CABLE.get().defaultBlockState();
        set(level, r, KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        int x = 1;
        for (var m : KVBlocks.MACHINES) {
            var kind = m.get().machine();
            if (kind.voltageClass != io.github.grumpydrago.kilovolt.sim.VoltageClass.LV
                    || m == KVBlocks.ARC_FURNACE || m == KVBlocks.ELECTROLYTIC_CELL) {
                continue;
            }
            set(level, r.east(x), heavy);
            set(level, r.east(x + 1), heavy);
            machine(level, r.offset(x + 1, 0, -1), m.get(), ItemStack.EMPTY, ItemStack.EMPTY);
            x += 2;
        }
        set(level, r.offset(x + 1, 0, -1), KVBlocks.ELECTRIC_PUMP.get().defaultBlockState());
        load(level, r.offset(2, 0, -1), new ItemStack(Items.RAW_IRON, 64));
        load(level, r.offset(8, 0, -1), new ItemStack(io.github.grumpydrago.kilovolt.registry.KVItems.CRUSHED_COPPER_ORE.get(), 64));
        if (level.getBlockEntity(r.offset(8, 0, -1)) instanceof io.github.grumpydrago.kilovolt.blockentity.ElectricMachineBlockEntity f
                && f.fluids() != null) {
            f.fluids().fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 8000),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            // Upgrades for the screen's tab (15 kW with the speed upgrade, still within the heavy cable).
            f.fitUpgrade(new ItemStack(io.github.grumpydrago.kilovolt.registry.KVItems.YIELD_UPGRADE.get()));
            f.fitUpgrade(new ItemStack(io.github.grumpydrago.kilovolt.registry.KVItems.SPEED_UPGRADE.get()));
        }

        BlockPos mv = r.east(x + 4);
        set(level, mv, KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        set(level, mv.east(1), transformer(KVBlocks.PAD_TRANSFORMER.get(), Direction.WEST));
        int m = 2;
        for (var block : java.util.List.of(KVBlocks.CHLOR_ALKALI_CELL, KVBlocks.POLYMER_REACTOR, KVBlocks.CRYSTAL_PULLER)) {
            set(level, mv.east(m), mvCable);
            set(level, mv.east(m + 1), mvCable);
            machine(level, mv.offset(m + 1, 0, -1), block.get(), ItemStack.EMPTY, ItemStack.EMPTY);
            m += 2;
        }
        load(level, mv.offset(m - 1, 0, -1), new ItemStack(io.github.grumpydrago.kilovolt.registry.KVItems.SILICON.get(), 64));

        // Gas turbine and large arc furnace, controllers facing north, joined by MV cable.
        BlockPos turbine = r.offset(2, 1, -16);
        place(level, io.github.grumpydrago.kilovolt.multiblock.GasTurbineBlockEntity.PATTERN, turbine, Direction.SOUTH,
                java.util.Map.of('A', KVBlocks.COMPRESSOR_CASING.get(), 'X', KVBlocks.COMBUSTION_CHAMBER.get(),
                        'F', KVBlocks.FUEL_INTAKE.get(), 'T', KVBlocks.TURBINE_CASING.get(),
                        'G', KVBlocks.GENERATOR_TERMINAL.get()));
        set(level, turbine, controller(KVBlocks.GAS_TURBINE_CONTROLLER.get(), Direction.SOUTH));
        BlockPos furnace = r.offset(8, 1, -16);
        place(level, io.github.grumpydrago.kilovolt.multiblock.LargeArcFurnaceBlockEntity.PATTERN, furnace,
                Direction.SOUTH, java.util.Map.of('R', KVBlocks.REFRACTORY_CASING.get(),
                        'E', KVBlocks.GRAPHITE_ELECTRODE.get(), 'T', KVBlocks.FURNACE_TRANSFORMER.get()));
        set(level, furnace, controller(KVBlocks.LARGE_ARC_FURNACE_CONTROLLER.get(), Direction.SOUTH));
    }

    private static void load(ServerLevel level, BlockPos pos, ItemStack stack) {
        if (level.getBlockEntity(pos) instanceof io.github.grumpydrago.kilovolt.blockentity.ElectricMachineBlockEntity m) {
            m.insert(stack);
        }
    }

    /**
     * Phase 12: an arc furnace making silicon and an electrolytic cell making aluminium on heavy cable, with the
     * eight ores and four metal blocks behind them.
     */
    private static void materials(ServerLevel level, BlockPos r) {
        BlockState heavy = KVBlocks.HEAVY_LV_CABLE.get().defaultBlockState();
        set(level, r, KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        set(level, r.east(1), heavy);
        machine(level, r.east(2), KVBlocks.ARC_FURNACE.get(), new ItemStack(net.minecraft.world.item.Items.QUARTZ, 16),
                new ItemStack(net.minecraft.world.item.Items.COAL, 16));
        set(level, r.east(3), heavy);
        set(level, r.east(4), heavy);
        machine(level, r.east(5), KVBlocks.ELECTROLYTIC_CELL.get(),
                new ItemStack(io.github.grumpydrago.kilovolt.registry.KVItems.ALUMINA.get(), 64),
                new ItemStack(net.minecraft.world.item.Items.COAL, 16));
        int x = -1;
        for (var ore : KVBlocks.ORES) {
            set(level, r.offset(x++, 0, 2), ore.get().defaultBlockState());
        }
        x++;
        for (var metal : KVBlocks.METAL_BLOCKS) {
            set(level, r.offset(x++, 0, 2), metal.get().defaultBlockState());
        }
    }

    private static void machine(ServerLevel level, BlockPos pos, Block block, ItemStack a, ItemStack b) {
        set(level, pos, block.defaultBlockState().setValue(io.github.grumpydrago.kilovolt.block.MachineBlock.FACING,
                Direction.NORTH));
        if (level.getBlockEntity(pos) instanceof io.github.grumpydrago.kilovolt.blockentity.ElectricMachineBlockEntity m) {
            m.insert(a);
            m.insert(b);
        }
    }

    /**
     * Phase 10: a padlocked isolator and an RCD on a lamp circuit, an MV insulator with a surge arrester, and an
     * armour stand in arc-rated PPE holding insulating gloves.
     */
    private static void hazards(ServerLevel level, BlockPos r) {
        BlockState cable = KVBlocks.STANDARD_LV_CABLE.get().defaultBlockState();
        set(level, r, KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        set(level, r.east(1), cable);
        set(level, r.east(2), KVBlocks.RCD.get().defaultBlockState().setValue(InlineDeviceBlock.FACING, Direction.EAST));
        set(level, r.east(3), cable);
        lamp(level, r.offset(3, 1, 0));
        set(level, r.east(4), KVBlocks.ISOLATOR_SWITCH.get().defaultBlockState()
                .setValue(InlineDeviceBlock.FACING, Direction.EAST));
        if (level.getBlockEntity(r.east(4)) instanceof InlineDeviceBlockEntity isolator) {
            isolator.setClosed(false);
            net.minecraft.world.entity.player.Player fake = net.neoforged.neoforge.common.util.FakePlayerFactory
                    .get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(
                            "kv-electrician".getBytes()), "Electrician"));
            isolator.lock(fake);
        }
        set(level, r.east(5), cable);
        lamp(level, r.offset(5, 1, 0));

        set(level, r.east(8), KVBlocks.MV_INSULATOR.get().defaultBlockState()
                .setValue(io.github.grumpydrago.kilovolt.block.ConnectorBlock.FACING, Direction.UP));
        set(level, r.offset(8, 0, -1), KVBlocks.SURGE_ARRESTER.get().defaultBlockState());

        net.minecraft.world.entity.decoration.ArmorStand stand =
                net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
        if (stand != null) {
            stand.moveTo(r.getX() + 10.5, r.getY(), r.getZ() + 0.5, 0f, 0f);
            stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,
                    new ItemStack(io.github.grumpydrago.kilovolt.registry.KVItems.ARC_FLASH_HOOD.get()));
            stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,
                    new ItemStack(io.github.grumpydrago.kilovolt.registry.KVItems.ARC_FLASH_JACKET.get()));
            stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS,
                    new ItemStack(io.github.grumpydrago.kilovolt.registry.KVItems.ARC_FLASH_TROUSERS.get()));
            stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,
                    new ItemStack(io.github.grumpydrago.kilovolt.registry.KVItems.ARC_FLASH_BOOTS.get()));
            stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                    new ItemStack(io.github.grumpydrago.kilovolt.registry.KVItems.CLASS_2_GLOVES.get()));
            level.addFreshEntity(stand);
        }
    }

    /**
     * Phase 9: an overloaded 5 kW gen set whose under-frequency relay has shed a 5 kW heater (a grid monitor
     * watching it), and a gen-set island beside a creative supply with the tie breaker open.
     */
    private static void gridDynamics(ServerLevel level, BlockPos r) {
        BlockState cable = KVBlocks.STANDARD_LV_CABLE.get().defaultBlockState();
        set(level, r, generator(KVBlocks.BIOMASS_GENERATOR.get(), Direction.EAST));
        if (level.getBlockEntity(r) instanceof BiomassGeneratorBlockEntity biomass) {
            biomass.fuel().insertItem(0, new ItemStack(Items.CHARCOAL, 32), false);
        }
        set(level, r.east(1), cable);
        lamp(level, r.offset(1, 1, 0));
        set(level, r.offset(1, 0, -1), KVBlocks.GRID_MONITOR.get().defaultBlockState()
                .setValue(GridMonitorBlock.FACING, Direction.NORTH));
        set(level, r.east(2), cable);
        heater(level, r.offset(2, 0, 1), 2);
        set(level, r.east(3), KVBlocks.FREQUENCY_RELAY.get().defaultBlockState()
                .setValue(InlineDeviceBlock.FACING, Direction.EAST));
        heater(level, r.east(4), 4);

        set(level, r.east(7), KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        set(level, r.east(8), cable);
        set(level, r.offset(8, 0, -1), KVBlocks.GRID_MONITOR.get().defaultBlockState()
                .setValue(GridMonitorBlock.FACING, Direction.NORTH));
        set(level, r.east(9), KVBlocks.CIRCUIT_BREAKER.get().defaultBlockState()
                .setValue(InlineDeviceBlock.FACING, Direction.EAST).setValue(InlineDeviceBlock.ON, false));
        if (level.getBlockEntity(r.east(9)) instanceof InlineDeviceBlockEntity breaker) {
            breaker.setClosed(false);
        }
        set(level, r.east(10), cable);
        lamp(level, r.offset(10, 1, 0));
        set(level, r.east(11), generator(KVBlocks.BIOMASS_GENERATOR.get(), Direction.WEST));
        if (level.getBlockEntity(r.east(11)) instanceof BiomassGeneratorBlockEntity biomass) {
            biomass.fuel().insertItem(0, new ItemStack(Items.CHARCOAL, 32), false);
        }
    }

    /**
     * Phase 8: a steam plant and a hydro plant each lighting a lamp through a pad transformer; an (empty)
     * pumped-storage plant; a 2 MW wind turbine on an MV line into a BESS that forms the grid and soaks up the
     * wind's surplus, with a lamp off the line.
     */
    private static void powerStations(ServerLevel level, BlockPos r) {
        BlockState mv = KVBlocks.MV_CABLE.get().defaultBlockState();
        BlockState glass = Blocks.GLASS.defaultBlockState();

        // Steam plant, facing south (controller front towards the camera).
        BlockPos steam = r.above();
        place(level, SteamPlantBlockEntity.PATTERN, steam, Direction.SOUTH, java.util.Map.of(
                'B', KVBlocks.BOILER_CASING.get(), 'T', KVBlocks.TURBINE_CASING.get(),
                'F', KVBlocks.FIREBOX_HATCH.get(), 'W', KVBlocks.WATER_INTAKE.get(),
                'G', KVBlocks.GENERATOR_TERMINAL.get()));
        set(level, steam, controller(KVBlocks.STEAM_PLANT_CONTROLLER.get(), Direction.SOUTH));
        if (level.getBlockEntity(r) instanceof FireboxHatchBlockEntity hatch) {
            hatch.fuel().insertItem(0, new ItemStack(Items.COAL, 64), false);
        }
        set(level, r.offset(2, 0, 2), Blocks.WATER.defaultBlockState());
        set(level, r.offset(3, 0, 2), glass);
        set(level, r.offset(2, 0, 1), glass);
        set(level, r.offset(2, 0, 3), glass);
        set(level, r.offset(0, 1, 5), mv);
        set(level, r.offset(0, 1, 6), transformer(KVBlocks.PAD_TRANSFORMER.get(), Direction.SOUTH));
        lamp(level, r.offset(0, 1, 7));

        // Hydro and pumped storage, each under a 10 m water column.
        for (int i = 0; i < 2; i++) {
            BlockPos c = r.offset(8 + i * 6, 1, 0);
            place(level, HydroPlantBlockEntity.PATTERN, c, Direction.SOUTH, java.util.Map.of(
                    'H', KVBlocks.HYDRO_CASING.get(), 'I', KVBlocks.PENSTOCK_INTAKE.get(),
                    'G', KVBlocks.GENERATOR_TERMINAL.get()));
            set(level, c, controller(i == 0 ? KVBlocks.HYDRO_PLANT_CONTROLLER.get()
                    : KVBlocks.PUMPED_STORAGE_CONTROLLER.get(), Direction.SOUTH));
            BlockPos top = c.offset(0, 1, 1);
            for (int y = 1; y <= 10; y++) {
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    set(level, top.above(y).relative(d), glass);
                }
                set(level, top.above(y), Blocks.WATER.defaultBlockState());
            }
            set(level, c.south(3), mv);
            set(level, c.south(4), transformer(KVBlocks.PAD_TRANSFORMER.get(), Direction.SOUTH));
            lamp(level, c.south(5));
        }

        // Large wind turbine → MV line → BESS (forms the grid); a lamp off the line.
        BlockPos base = r.east(22);
        set(level, base, KVBlocks.GENERATOR_TERMINAL.get().defaultBlockState());
        for (int y = 1; y <= 12; y++) {
            set(level, base.above(y), KVBlocks.WIND_TOWER.get().defaultBlockState());
        }
        set(level, base.above(13), controller(KVBlocks.WIND_NACELLE.get(), Direction.NORTH));
        for (int x = 23; x <= 25; x++) {
            set(level, r.east(x), mv);
        }
        set(level, r.offset(24, 0, -1), transformer(KVBlocks.PAD_TRANSFORMER.get(), Direction.NORTH));
        lamp(level, r.offset(24, 0, -2));
        for (int x = 27; x <= 28; x++) {
            for (int y = 0; y <= 1; y++) {
                for (int z = 0; z <= 1; z++) {
                    set(level, r.offset(x, y, z), KVBlocks.BESS_RACK.get().defaultBlockState());
                }
            }
        }
        set(level, r.east(26), controller(KVBlocks.BESS_CONTROLLER.get(), Direction.EAST));
        if (level.getBlockEntity(r.east(26)) instanceof BessBlockEntity bess) {
            bess.setEnergy(500_000);
        }
    }

    private static void place(ServerLevel level, MultiblockPattern pattern, BlockPos controller, Direction facing,
                              java.util.Map<Character, Block> blocks) {
        pattern.forEachCell(controller, facing, (pos, ch) -> set(level, pos, blocks.get(ch).defaultBlockState()));
    }

    private static BlockState controller(Block block, Direction facing) {
        return block.defaultBlockState().setValue(PlantControllerBlock.FACING, facing);
    }

    /**
     * Phase 7: one island formed by a hybrid inverter and fed by a solar array (through a solar inverter), a
     * wind turbine on a mast, a micro-hydro turbine under a water column and a geothermal generator against
     * lava, all joined by a cable behind; the surplus charges the inverter's battery. Beside it a biomass set
     * running a lamp on its own, and an MPPT charge controller filling a battery straight from two panels.
     */
    private static void renewables(ServerLevel level, BlockPos r) {
        BlockState cable = KVBlocks.STANDARD_LV_CABLE.get().defaultBlockState();
        for (int x = 0; x <= 2; x++) {
            for (int z = 0; z <= 1; z++) {
                set(level, r.offset(x, 0, z), KVBlocks.SOLAR_PANEL.get().defaultBlockState());
            }
        }
        set(level, r.east(3), generator(KVBlocks.SOLAR_INVERTER.get(), Direction.EAST));
        set(level, r.east(4), cable);
        lamp(level, r.offset(4, 1, 0));
        set(level, r.east(5), inverter(KVBlocks.HYBRID_INVERTER.get()).setValue(InverterBlock.FACING, Direction.WEST));
        for (int y = 0; y <= 1; y++) {
            set(level, r.offset(6, y, 0), KVBlocks.LFP_BATTERY.get().defaultBlockState());
            battery(level, r.offset(6, y, 0), 0.6);
        }
        for (int x = 4; x <= 14; x++) {
            set(level, r.offset(x, 0, 1), cable);
        }

        for (int y = 0; y <= 5; y++) {
            set(level, r.offset(8, y, 0), cable);
            set(level, r.offset(8, y, 1), KVBlocks.LATTICE_MAST.get().defaultBlockState());
        }
        set(level, r.offset(8, 0, 1), cable);
        set(level, r.offset(8, 6, 0), generator(KVBlocks.WIND_TURBINE.get(), Direction.NORTH));

        set(level, r.east(11), generator(KVBlocks.MICRO_HYDRO_TURBINE.get(), Direction.NORTH));
        for (int y = 1; y <= 3; y++) {
            for (int[] d : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                set(level, r.offset(11 + d[0], y, d[1]), Blocks.GLASS.defaultBlockState());
            }
            set(level, r.offset(11, y, 0), Blocks.WATER.defaultBlockState());
        }

        set(level, r.east(14), generator(KVBlocks.GEOTHERMAL_GENERATOR.get(), Direction.NORTH));
        set(level, r.offset(15, 0, -1), Blocks.BLACKSTONE.defaultBlockState());
        set(level, r.offset(16, 0, 0), Blocks.BLACKSTONE.defaultBlockState());
        set(level, r.offset(15, 0, 1), Blocks.BLACKSTONE.defaultBlockState());
        set(level, r.offset(15, 0, 0), Blocks.LAVA.defaultBlockState());

        set(level, r.east(17), generator(KVBlocks.BIOMASS_GENERATOR.get(), Direction.NORTH));
        if (level.getBlockEntity(r.east(17)) instanceof BiomassGeneratorBlockEntity biomass) {
            biomass.fuel().insertItem(0, new ItemStack(Items.CHARCOAL, 32), false);
        }
        lamp(level, r.east(18));

        for (int x = 20; x <= 21; x++) {
            set(level, r.east(x), KVBlocks.SOLAR_PANEL.get().defaultBlockState());
        }
        set(level, r.east(22), KVBlocks.CHARGE_CONTROLLER.get().defaultBlockState()
                .setValue(ChargeControllerBlock.FACING, Direction.EAST));
        set(level, r.east(23), KVBlocks.NICKEL_IRON_BATTERY.get().defaultBlockState());
        battery(level, r.east(23), 0.3);
    }

    private static BlockState generator(Block block, Direction facing) {
        return block.defaultBlockState().setValue(GeneratorBlock.FACING, facing);
    }

    /**
     * Phase 6: an island run by a hybrid inverter from a 2×2 LiFePO₄ rack; a grid-tie inverter exporting from a
     * lead-acid + nickel-iron rack beside a generator; a UPS carrying a lamp with its supply dead; an ATS on its
     * backup generator because the main is dead.
     */
    private static void storage(ServerLevel level, BlockPos s) {
        double[] charge = {1.0, 0.7, 0.45, 0.15};
        int i = 0;
        for (int x = 0; x <= 1; x++) {
            for (int y = 0; y <= 1; y++) {
                set(level, s.offset(x, y, 0), KVBlocks.LFP_BATTERY.get().defaultBlockState());
                battery(level, s.offset(x, y, 0), charge[i++]);
            }
        }
        set(level, s.east(2), inverter(KVBlocks.HYBRID_INVERTER.get()));
        set(level, s.east(3), KVBlocks.STANDARD_LV_CABLE.get().defaultBlockState());
        lamp(level, s.east(4));

        set(level, s.east(6), KVBlocks.LEAD_ACID_BATTERY.get().defaultBlockState());
        battery(level, s.east(6), 0.8);
        set(level, s.offset(6, 1, 0), KVBlocks.NICKEL_IRON_BATTERY.get().defaultBlockState());
        battery(level, s.offset(6, 1, 0), 0.5);
        set(level, s.east(7), inverter(KVBlocks.GRID_TIE_INVERTER.get()));
        set(level, s.east(8), KVBlocks.STANDARD_LV_CABLE.get().defaultBlockState());
        lamp(level, s.east(9));
        set(level, s.east(10), KVBlocks.STANDARD_LV_CABLE.get().defaultBlockState());
        set(level, s.east(11), KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());

        set(level, s.east(13), KVBlocks.STANDARD_LV_CABLE.get().defaultBlockState());
        set(level, s.east(14), KVBlocks.UPS.get().defaultBlockState().setValue(BackupDeviceBlock.FACING, Direction.EAST));
        lamp(level, s.east(15));

        set(level, s.east(17), KVBlocks.STANDARD_LV_CABLE.get().defaultBlockState());
        set(level, s.east(18), KVBlocks.AUTOMATIC_TRANSFER_SWITCH.get().defaultBlockState()
                .setValue(BackupDeviceBlock.FACING, Direction.EAST));
        set(level, s.offset(18, 0, 1), KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        lamp(level, s.east(19));
    }

    private static void battery(ServerLevel level, BlockPos pos, double soc) {
        if (level.getBlockEntity(pos) instanceof BatteryBlockEntity battery) {
            battery.setCharge(battery.battery().capacityWh() * soc, 1);
        }
    }

    private static BlockState inverter(Block block) {
        return block.defaultBlockState().setValue(InverterBlock.FACING, Direction.EAST);
    }

    /**
     * Phase 5: generator → pad transformer (step-up to 11 kV) → MV breaker → power transformer (step-up to
     * 132 kV) → HV disconnector and breaker → post insulators → HV line over a lattice tower → post insulators
     * on a power transformer (step-down to 11 kV, automatic taps) → MV cable → pad transformer → lamp.
     * From the MV cable a branch climbs a pole to an MV line feeding a pole-mounted transformer and a lamp.
     */
    private static void transmission(ServerLevel level, BlockPos b) {
        set(level, b, KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        set(level, b.east(1), KVBlocks.HEAVY_LV_CABLE.get().defaultBlockState());
        set(level, b.east(2), transformer(KVBlocks.PAD_TRANSFORMER.get(), Direction.WEST));
        set(level, b.east(3), KVBlocks.MV_CABLE.get().defaultBlockState());
        set(level, b.east(4), inline(KVBlocks.MV_CIRCUIT_BREAKER.get()));
        set(level, b.east(5), KVBlocks.MV_CABLE.get().defaultBlockState());
        set(level, b.east(6), transformer(KVBlocks.POWER_TRANSFORMER.get(), Direction.WEST));
        set(level, b.east(7), inline(KVBlocks.HV_DISCONNECTOR.get()));
        set(level, b.east(8), inline(KVBlocks.HV_CIRCUIT_BREAKER.get()));
        BlockPos postA = b.east(9);
        for (int y = 0; y <= 7; y++) {
            set(level, postA.above(y), insulator(KVBlocks.HV_INSULATOR.get(), Direction.UP));
        }

        BlockPos tower = b.east(24);
        for (int y = 0; y <= 12; y++) {
            set(level, tower.above(y), KVBlocks.LATTICE_MAST.get().defaultBlockState());
        }
        for (int dz = -2; dz <= 2; dz++) {
            if (dz != 0) {
                set(level, tower.offset(0, 12, dz), KVBlocks.TOWER_CROSSARM.get().defaultBlockState()
                        .setValue(CrossarmBlock.AXIS, Direction.Axis.Z));
            }
        }
        BlockPos hang = tower.offset(0, 11, 2);
        set(level, hang, insulator(KVBlocks.HV_INSULATOR.get(), Direction.DOWN));
        set(level, tower.offset(0, 11, -2), insulator(KVBlocks.HV_INSULATOR.get(), Direction.DOWN));

        BlockPos stepDown = b.east(39);
        set(level, stepDown, transformer(KVBlocks.POWER_TRANSFORMER.get(), Direction.EAST));
        for (int y = 1; y <= 7; y++) {
            set(level, stepDown.above(y), insulator(KVBlocks.HV_INSULATOR.get(), Direction.UP));
        }
        log("HV span 1", OverheadLines.connect(level, postA.above(7), hang, Cables.HV));
        log("HV span 2", OverheadLines.connect(level, hang, stepDown.above(7), Cables.HV));

        for (int x = 40; x <= 45; x++) {
            set(level, b.east(x), KVBlocks.MV_CABLE.get().defaultBlockState());
        }
        set(level, b.east(46), transformer(KVBlocks.PAD_TRANSFORMER.get(), Direction.EAST));
        set(level, b.east(47), KVBlocks.STANDARD_LV_CABLE.get().defaultBlockState());
        lamp(level, b.east(48));

        // MV branch: up a pole at z = 8, across to a pole-mounted transformer
        for (int z = 1; z <= 7; z++) {
            set(level, b.offset(45, 0, z), KVBlocks.MV_CABLE.get().defaultBlockState());
        }
        BlockPos poleA = b.offset(45, 0, 8);
        BlockPos poleB = b.offset(57, 0, 8);
        for (int y = 0; y <= 5; y++) {
            set(level, poleA.above(y), KVBlocks.MV_CABLE.get().defaultBlockState());
            if (y <= 4) {
                set(level, poleB.above(y), KVBlocks.UTILITY_POLE.get().defaultBlockState());
            }
        }
        set(level, poleA.above(6), insulator(KVBlocks.MV_INSULATOR.get(), Direction.UP));
        set(level, poleB.above(5), transformer(KVBlocks.POLE_TRANSFORMER.get(), Direction.EAST));
        set(level, poleB.above(6), insulator(KVBlocks.MV_INSULATOR.get(), Direction.UP));
        log("MV span", OverheadLines.connect(level, poleA.above(6), poleB.above(6), Cables.MV));
        for (int y = 5; y >= 0; y--) {
            set(level, poleB.offset(1, y, 0), KVBlocks.LIGHT_LV_CABLE.get().defaultBlockState());
        }
        lamp(level, poleB.offset(2, 0, 0));
    }

    private static void log(String what, OverheadLines.Result result) {
        if (result != OverheadLines.Result.OK) {
            com.mojang.logging.LogUtils.getLogger().warn("[AutoShot] {} not strung: {}", what, result);
        }
    }

    private static BlockState transformer(Block block, Direction front) {
        return block.defaultBlockState().setValue(TransformerBlock.FACING, front);
    }

    private static BlockState inline(Block block) {
        return block.defaultBlockState().setValue(InlineDeviceBlock.FACING, Direction.EAST);
    }

    private static BlockState insulator(Block block, Direction facing) {
        return block.defaultBlockState().setValue(ConnectorBlock.FACING, facing);
    }

    /** Phase 4 row: breaker, isolator, meter, fuse, contactor (held on by redstone) and a lamp. */
    private static void devices(ServerLevel level, BlockPos start) {
        set(level, start, KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        Block[] row = {KVBlocks.HEAVY_LV_CABLE.get(), KVBlocks.CIRCUIT_BREAKER.get(), KVBlocks.HEAVY_LV_CABLE.get(),
                KVBlocks.ISOLATOR_SWITCH.get(), KVBlocks.STANDARD_LV_CABLE.get(), KVBlocks.ENERGY_METER.get(),
                KVBlocks.STANDARD_LV_CABLE.get(), KVBlocks.FUSE.get(), KVBlocks.LIGHT_LV_CABLE.get(),
                KVBlocks.CONTACTOR.get(), KVBlocks.LAMP.get()};
        for (int i = 0; i < row.length; i++) {
            BlockState state = row[i].defaultBlockState();
            if (state.hasProperty(InlineDeviceBlock.FACING)) {
                state = state.setValue(InlineDeviceBlock.FACING, Direction.EAST);
            }
            set(level, start.east(i + 1), state);
        }
        set(level, start.offset(10, 1, 0), Blocks.REDSTONE_BLOCK.defaultBlockState());
    }

    /**
     * Distribution board feeding a tray: way 1 (16 A) lights a lamp, way 2 (6 A) is switched off, way 3
     * (6 A) is overloaded by a 5 kW heater and trips, way 4 is empty.
     */
    private static void board(ServerLevel level, BlockPos start) {
        set(level, start, KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        set(level, start.east(1), KVBlocks.HEAVY_LV_CABLE.get().defaultBlockState());
        BlockPos boardPos = start.east(2);
        set(level, boardPos, KVBlocks.DISTRIBUTION_BOARD.get().defaultBlockState()
                .setValue(DistributionBoardBlock.FACING, Direction.EAST));
        BlockState tray = CableRouteBlock.straight(KVBlocks.CABLE_TRAY.get().defaultBlockState(), Direction.Axis.X)
                .setValue(CableRouteBlock.SLOTS.get(0), RouteCable.STANDARD)
                .setValue(CableRouteBlock.SLOTS.get(1), RouteCable.LIGHT)
                .setValue(CableRouteBlock.SLOTS.get(2), RouteCable.LIGHT);
        for (int x = 3; x <= 6; x++) {
            set(level, start.east(x), tray);
        }
        set(level, start.east(7), KVBlocks.JUNCTION_BOX.get().defaultBlockState());
        lamp(level, start.east(8));
        set(level, start.offset(5, 1, 0), KVBlocks.JUNCTION_BOX.get().defaultBlockState()
                .setValue(JunctionBoxBlock.TAP, 2));
        heater(level, start.offset(5, 2, 0), 4);
        if (level.getBlockEntity(boardPos) instanceof DistributionBoardBlockEntity board) {
            board.install(0, new ProtectionSpec(16, TripCurve.B), null);
            board.install(1, new ProtectionSpec(6, TripCurve.B), null);
            board.install(2, new ProtectionSpec(6, TripCurve.B), null);
            board.setWay(1, false);
        }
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
        BlockState state = CableRouteBlock.straight(route.defaultBlockState(), Direction.Axis.X);
        for (int i = 0; i < slots.length; i++) {
            state = state.setValue(CableRouteBlock.SLOTS.get(i), slots[i]);
        }
        for (int x = 2; x <= 8; x++) {
            set(level, start.east(x), state);
        }
    }

    /**
     * Cables on walls and the ceiling: a stone corner (a wall to the north, a ceiling at y 4) with a standard cable
     * run along the floor, up the wall, across the ceiling and back down to a heater; a flat twin cable climbs the
     * wall beside it.
     */
    private static void wallCables(ServerLevel level, BlockPos r) {
        BlockState stone = net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState();
        for (int x = -1; x <= 9; x++) {
            for (int y = 0; y <= 4; y++) {
                set(level, r.offset(x, y, -1), stone);
            }
            set(level, r.offset(x, 4, 0), stone);
        }
        Block standard = KVBlocks.STANDARD_LV_CABLE.get();
        set(level, r.offset(0, 0, 2), KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        Object[][] run = {{1, 0, 2, Direction.DOWN}, {2, 0, 2, Direction.DOWN}, {2, 0, 1, Direction.DOWN},
                {2, 0, 0, Direction.DOWN}, {2, 1, 0, Direction.NORTH}, {2, 2, 0, Direction.NORTH},
                {2, 3, 0, Direction.UP}, {3, 3, 0, Direction.UP}, {4, 3, 0, Direction.UP}, {5, 3, 0, Direction.UP},
                {5, 2, 0, Direction.NORTH}, {5, 1, 0, Direction.NORTH}, {5, 0, 0, Direction.DOWN}};
        for (Object[] c : run) {
            cable(level, r.offset((int) c[0], (int) c[1], (int) c[2]), standard, (Direction) c[3]);
        }
        heater(level, r.offset(6, 0, 0), 2);
        Block twin = KVBlocks.STANDARD_LV_TWIN_CABLE.get();
        set(level, r.offset(8, 0, 2), KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        Object[][] twinRun = {{8, 0, 1, Direction.DOWN}, {8, 0, 0, Direction.DOWN}, {8, 1, 0, Direction.NORTH},
                {8, 2, 0, Direction.NORTH}, {8, 3, 0, Direction.NORTH}};
        for (Object[] c : twinRun) {
            cable(level, r.offset((int) c[0], (int) c[1], (int) c[2]), twin, (Direction) c[3]);
        }
        heater(level, r.offset(9, 3, 0), 1);
        for (Object[] c : run) { // join up now every piece is in place
            BlockPos pos = r.offset((int) c[0], (int) c[1], (int) c[2]);
            set(level, pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos));
        }
        for (Object[] c : twinRun) {
            BlockPos pos = r.offset((int) c[0], (int) c[1], (int) c[2]);
            set(level, pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos));
        }
    }

    private static void cable(ServerLevel level, BlockPos pos, Block cable, Direction surface) {
        set(level, pos, cable.defaultBlockState().setValue(io.github.grumpydrago.kilovolt.block.CableBlock.SURFACE,
                surface));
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

    /** A standing lamp with an incandescent bulb. */
    private static void lamp(ServerLevel level, BlockPos pos) {
        set(level, pos, KVBlocks.LAMP.get().defaultBlockState());
    }

    private static void fit(ServerLevel level, BlockPos pos, io.github.grumpydrago.kilovolt.sim.lighting.Bulb bulb) {
        io.github.grumpydrago.kilovolt.blockentity.LightFixtureBlockEntity.fitNew(level, pos, bulb);
    }

    /**
     * Lighting row (x = -45): a standard cable feeding a lamp, a ceiling-style fitting, a batten, an emergency
     * light, a floodlight and a street light on a pole; beyond it a drilling rig at work.
     */
    private static void lighting(ServerLevel level, BlockPos r) {
        set(level, r, KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        BlockState cable = KVBlocks.STANDARD_LV_CABLE.get().defaultBlockState();
        for (int x = 1; x <= 13; x++) {
            set(level, r.east(x), cable);
        }
        lamp(level, r.offset(2, 0, 1));
        set(level, r.offset(4, 0, 1), KVBlocks.LIGHT_FITTING.get().defaultBlockState()
                .setValue(io.github.grumpydrago.kilovolt.block.MountedLightBlock.FACING, Direction.UP));
        fit(level, r.offset(4, 0, 1), io.github.grumpydrago.kilovolt.sim.lighting.Bulb.LED);
        set(level, r.offset(6, 0, 1), KVBlocks.FLUORESCENT_BATTEN.get().defaultBlockState()
                .setValue(io.github.grumpydrago.kilovolt.block.MountedLightBlock.FACING, Direction.UP));
        fit(level, r.offset(6, 0, 1), io.github.grumpydrago.kilovolt.sim.lighting.Bulb.FLUORESCENT_TUBE);
        set(level, r.offset(8, 0, 1), KVBlocks.EMERGENCY_LIGHT.get().defaultBlockState()
                .setValue(io.github.grumpydrago.kilovolt.block.MountedLightBlock.FACING, Direction.UP));
        set(level, r.offset(10, 0, 1), KVBlocks.FLOODLIGHT.get().defaultBlockState()
                .setValue(io.github.grumpydrago.kilovolt.block.FloodlightBlock.FACING, Direction.SOUTH)
                .setValue(io.github.grumpydrago.kilovolt.block.FloodlightBlock.TILT, 0));
        fit(level, r.offset(10, 0, 1), io.github.grumpydrago.kilovolt.sim.lighting.Bulb.HALOGEN_FLOOD);
        for (int x = 8; x <= 12; x++) { // a wall for the floodlight to light up
            for (int y = 0; y <= 3; y++) {
                set(level, r.offset(x, y, 14), Blocks.WHITE_CONCRETE.defaultBlockState());
            }
        }
        // Street light on a pole, fed by a cable up the pole's side.
        BlockPos pole = r.offset(12, 0, 4);
        for (int y = 0; y <= 4; y++) {
            set(level, pole.above(y), KVBlocks.UTILITY_POLE.get().defaultBlockState());
        }
        for (int z = 1; z <= 3; z++) {
            set(level, r.offset(13, 0, z), cable);
        }
        for (int y = 1; y <= 4; y++) {
            set(level, r.offset(13, y, 3), cable);
        }
        set(level, pole.offset(0, 4, -1), KVBlocks.STREET_LIGHT.get().defaultBlockState()
                .setValue(io.github.grumpydrago.kilovolt.block.StreetLightBlock.FACING, Direction.NORTH));
        fit(level, pole.offset(0, 4, -1), io.github.grumpydrago.kilovolt.sim.lighting.Bulb.LED_MODULE);
        // Ceiling lights under a small roof, switched by a light switch.
        BlockPos roof = r.offset(2, 3, 4);
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 3; z++) {
                set(level, roof.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState());
            }
        }
        for (int y = 0; y < 3; y++) {
            set(level, r.offset(2, y, 7), Blocks.SMOOTH_STONE.defaultBlockState());
            set(level, r.offset(8, y, 7), Blocks.SMOOTH_STONE.defaultBlockState());
        }
        set(level, r.offset(5, 0, 1), cable);
        set(level, r.offset(5, 0, 2), KVBlocks.LIGHT_SWITCH.get().defaultBlockState()
                .setValue(InlineDeviceBlock.FACING, Direction.SOUTH));
        set(level, r.offset(5, 0, 3), cable);
        for (int y = 0; y <= 2; y++) {
            set(level, r.offset(5, y, 4), cable);
        }
        set(level, r.offset(4, 2, 4), KVBlocks.LIGHT_FITTING.get().defaultBlockState()
                .setValue(io.github.grumpydrago.kilovolt.block.MountedLightBlock.FACING, Direction.DOWN));
        fit(level, r.offset(4, 2, 4), io.github.grumpydrago.kilovolt.sim.lighting.Bulb.INCANDESCENT);
        set(level, r.offset(6, 2, 4), KVBlocks.FLUORESCENT_BATTEN.get().defaultBlockState()
                .setValue(io.github.grumpydrago.kilovolt.block.MountedLightBlock.FACING, Direction.DOWN)
                .setValue(io.github.grumpydrago.kilovolt.block.MountedLightBlock.AXIS, Direction.Axis.Z));
        fit(level, r.offset(6, 2, 4), io.github.grumpydrago.kilovolt.sim.lighting.Bulb.LED_TUBE);

        // Drilling rig on a heavy cable, with a steel bit and a chest for its spoil.
        BlockPos rig = r.offset(4, 0, -8);
        set(level, rig.offset(-4, 0, 0), KVBlocks.CREATIVE_GENERATOR.get().defaultBlockState());
        for (int x = -3; x <= -1; x++) {
            set(level, rig.offset(x, 0, 0), KVBlocks.HEAVY_LV_CABLE.get().defaultBlockState());
        }
        set(level, rig, KVBlocks.DRILLING_RIG.get().defaultBlockState()
                .setValue(io.github.grumpydrago.kilovolt.block.DrillingRigBlock.FACING, Direction.SOUTH));
        set(level, rig.above(), Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(rig) instanceof io.github.grumpydrago.kilovolt.blockentity.DrillingRigBlockEntity d) {
            d.items().setStackInSlot(io.github.grumpydrago.kilovolt.blockentity.DrillingRigBlockEntity.BIT,
                    new ItemStack(io.github.grumpydrago.kilovolt.registry.KVItems.STEEL_DRILL_BIT.get()));
        }
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
        if (state.getBlock() == KVBlocks.LAMP.get()) {
            fit(level, pos, io.github.grumpydrago.kilovolt.sim.lighting.Bulb.INCANDESCENT);
        }
        if (state.getBlock() instanceof io.github.grumpydrago.kilovolt.block.CableBlock) {
            // join up to what's already there, as placing one by hand would
            level.setBlock(pos, Block.updateFromNeighbourShapes(state, level, pos), Block.UPDATE_ALL);
        }
    }
}

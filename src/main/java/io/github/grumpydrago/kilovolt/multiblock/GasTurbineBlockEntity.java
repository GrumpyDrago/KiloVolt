package io.github.grumpydrago.kilovolt.multiblock;

import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import io.github.grumpydrago.kilovolt.sim.grid.SourceDynamics;
import io.github.grumpydrago.kilovolt.sim.grid.SourceKind;
import io.github.grumpydrago.kilovolt.sim.renewables.FuelBurner;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Open-cycle gas turbine station: a compressor section (with the fuel intake under the controller and the
 * combustion chamber inside), then a turbine hall with the generator terminal at the back. 1.5 MW at 11 kV,
 * grid-forming, about 33 % efficient. It burns engine fuels: diesel, kerosene, LPG, ethanol, and hydrogen from
 * the electrolyser.
 *
 * <p>Unlike a boiler it needs no time to raise steam: the starter spins it up in {@link #SPIN_UP_SECONDS} and it
 * lights at half speed, so it is the station to call on when demand jumps. The starter runs off the terminal, so
 * like a steam plant a cold turbine needs the terminal live (a black start from a diesel set or batteries); once
 * running it carries on by itself. A redstone signal on the controller shuts it down.
 */
public class GasTurbineBlockEntity extends PlantControllerBlockEntity {
    public static final double RATED_WATTS = 1_500_000;
    public static final double EFFICIENCY = 0.33;
    public static final double SPIN_UP_SECONDS = 15;
    public static final double SPIN_DOWN_SECONDS = 10;
    /** Fraction of full speed where the combustors light and it can take load. */
    public static final double LIGHT_OFF = 0.5;

    public static final MultiblockPattern PATTERN = new MultiblockPattern(new String[][] {
            {"AFA", "AAA", "TTT", "TTT"},
            {"ACA", "AXA", "TTT", "TGT"},
            {"AAA", "AAA", "TTT", "TTT"},
    }, Map.of(
            'A', MultiblockPattern.Part.of(KVBlocks.COMPRESSOR_CASING.get()),
            'X', MultiblockPattern.Part.of(KVBlocks.COMBUSTION_CHAMBER.get()),
            'F', MultiblockPattern.Part.of(KVBlocks.FUEL_INTAKE.get()),
            'T', MultiblockPattern.Part.of(KVBlocks.TURBINE_CASING.get()),
            'G', MultiblockPattern.Part.of(KVBlocks.GENERATOR_TERMINAL.get())));

    private final FuelBurner burner = new FuelBurner(RATED_WATTS, EFFICIENCY);
    private double speed; // 0..1 of rated speed
    private boolean stopped;
    private boolean noFuel;
    private boolean noStation;
    private @Nullable BlockPos intake;

    public GasTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.GAS_TURBINE.get(), pos, state);
    }

    public double speed() {
        return speed;
    }

    @Override
    protected Structure checkStructure(ServerLevel level) {
        MultiblockPattern.Match[] match = new MultiblockPattern.Match[1];
        MultiblockPattern.Mismatch miss = PATTERN.check(level, worldPosition, facing(), match);
        if (miss != null) {
            return Structure.broken(missing(miss));
        }
        intake = match[0].first('F');
        return Structure.formed(match[0].first('G'), match[0]);
    }

    @Override
    protected ElectricalNode node() {
        return ElectricalNode.plant(ElectricalNode.ALL_FACES, VoltageClass.MV.systemVolts(), SourceKind.GRID_FORMING,
                RATED_WATTS, false, false).withDynamics(SourceDynamics.GAS_TURBINE);
    }

    @Override
    public double ratedWatts() {
        return RATED_WATTS;
    }

    /** Nothing below light-off, then rising with speed to full output. */
    @Override
    public double availableWatts() {
        if (stopped || noFuel || speed < LIGHT_OFF) {
            return 0;
        }
        return RATED_WATTS * Math.min(1, (speed - LIGHT_OFF) / (1 - LIGHT_OFF));
    }

    private @Nullable FuelIntakeBlockEntity intake(ServerLevel level) {
        return intake != null && level.getBlockEntity(intake) instanceof FuelIntakeBlockEntity f ? f : null;
    }

    @Override
    protected void run(ServerLevel level, GridManager grid, NodeKey key) {
        outWatts = Math.max(0, grid.sourceWatts(key));
        stopped = level.hasNeighborSignal(worldPosition);
        FuelIntakeBlockEntity fuel = intake(level);
        noFuel = !burner.hasHeat() && (fuel == null || fuel.heatInStock() <= 0);
        noStation = !grid.isEnergised(key);
        boolean cold = speed <= 0;
        // The starter needs station supply; a turning machine keeps itself going.
        boolean drive = !stopped && !noFuel && (!cold || !noStation);
        speed = drive ? Math.min(1, speed + TICK_SECONDS / SPIN_UP_SECONDS)
                : Math.max(0, speed - TICK_SECONDS / SPIN_DOWN_SECONDS);
        if (drive && speed >= LIGHT_OFF) {
            double owed = burner.burn(outWatts, TICK_SECONDS);
            while (owed > 0 && fuel != null) {
                double more = fuel.takeOne();
                if (more <= 0) {
                    break;
                }
                burner.addHeat(more);
                owed = burner.draw(owed);
            }
            if (owed > 0) {
                noFuel = true; // flamed out
            }
        }
        if (cold && speed > 0) {
            // Started from cold on someone else's supply.
            io.github.grumpydrago.kilovolt.progression.Milestone.BLACK_START.awardNear(level, worldPosition);
        }
        grid.setAvailable(key, availableWatts());
        setChanged();
    }

    @Override
    protected void describe(List<Line> lines) {
        lines.add(Line.of("turbine_speed", Units.percent(speed)));
        if (stopped) {
            lines.add(Line.of("shut_down"));
        } else if (speed <= 0 && noStation) {
            lines.add(Line.of("no_station_supply"));
        } else if (speed > 0 && speed < LIGHT_OFF) {
            lines.add(Line.of("spinning_up"));
        }
        double stock = burner.heatJoules();
        if (level instanceof ServerLevel server && intake(server) != null) {
            stock += intake(server).heatInStock();
        }
        if (stock <= 0) {
            lines.add(Line.of("no_fuel"));
        } else {
            lines.add(Line.of("fuel_time", Units.seconds(stock / burner.heatRate(Math.max(outWatts, 0.0)))));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("speed", speed);
        tag.putDouble("heat", burner.heatJoules());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        speed = tag.getDouble("speed");
        burner.setHeatJoules(tag.getDouble("heat"));
    }
}

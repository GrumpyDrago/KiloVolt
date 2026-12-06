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
import io.github.grumpydrago.kilovolt.sim.plant.Boiler;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Coal / biomass steam power station: a 3×3×3 boiler in front of a 3×3×2 turbine hall. The firebox hatch takes
 * solid fuel, the water intake feed water; the generator terminal at the back puts out 11 kV. Grid-forming
 * (a synchronous machine), but it needs about a minute to raise steam, and its auxiliaries (feed pumps, draught
 * fans) need <b>station supply</b>: a cold plant can only fire while its terminal is energised by something else
 * (a hydro plant, a battery, a gen set: a black start). Once it makes steam it supplies itself.
 * A redstone signal on the controller banks the fires. Frequency protection trips it outside 47.5–52.5 Hz.
 */
public class SteamPlantBlockEntity extends PlantControllerBlockEntity {
    public static final double RATED_WATTS = 1_000_000;
    public static final double EFFICIENCY = 0.35;
    public static final double WARMUP_SECONDS = 60;

    public static final MultiblockPattern PATTERN = new MultiblockPattern(new String[][] {
            {"BFB", "BBB", "WBB", "TTT", "TTT"},
            {"BCB", "BBB", "BBB", "TTT", "TGT"},
            {"BBB", "BBB", "BBB", "TTT", "TTT"},
    }, Map.of(
            'B', MultiblockPattern.Part.of(KVBlocks.BOILER_CASING.get()),
            'T', MultiblockPattern.Part.of(KVBlocks.TURBINE_CASING.get()),
            'F', MultiblockPattern.Part.of(KVBlocks.FIREBOX_HATCH.get()),
            'W', MultiblockPattern.Part.of(KVBlocks.WATER_INTAKE.get()),
            'G', MultiblockPattern.Part.of(KVBlocks.GENERATOR_TERMINAL.get())));

    private final Boiler boiler = new Boiler(RATED_WATTS, EFFICIENCY, WARMUP_SECONDS);
    private double heatJoules; // in the firebox now
    private double waterDebtMb; // fractional mB carried between ticks
    private boolean banked;
    private boolean noWater;
    private boolean noStation;
    private @Nullable BlockPos hatch;
    private @Nullable BlockPos intake;

    public SteamPlantBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.STEAM_PLANT.get(), pos, state);
    }

    public Boiler boiler() {
        return boiler;
    }

    @Override
    protected Structure checkStructure(ServerLevel level) {
        MultiblockPattern.Match[] match = new MultiblockPattern.Match[1];
        MultiblockPattern.Mismatch miss = PATTERN.check(level, worldPosition, facing(), match);
        if (miss != null) {
            return Structure.broken(missing(miss));
        }
        hatch = match[0].first('F');
        intake = match[0].first('W');
        return Structure.formed(match[0].first('G'), match[0]);
    }

    @Override
    protected ElectricalNode node() {
        return ElectricalNode.plant(ElectricalNode.ALL_FACES, VoltageClass.MV.systemVolts(), SourceKind.GRID_FORMING,
                RATED_WATTS, false, false).withDynamics(SourceDynamics.STEAM);
    }

    @Override
    public double ratedWatts() {
        return RATED_WATTS;
    }

    @Override
    public double availableWatts() {
        return banked ? 0 : boiler.availableWatts();
    }

    @Override
    protected void run(ServerLevel level, GridManager grid, NodeKey key) {
        outWatts = Math.max(0, grid.sourceWatts(key));
        banked = level.hasNeighborSignal(worldPosition);
        FireboxHatchBlockEntity fuel = hatch != null && level.getBlockEntity(hatch) instanceof FireboxHatchBlockEntity f
                ? f : null;
        WaterIntakeBlockEntity water = intake != null && level.getBlockEntity(intake) instanceof WaterIntakeBlockEntity w
                ? w : null;

        // Feed water for the steam the turbine used.
        waterDebtMb += boiler.waterKg(outWatts, TICK_SECONDS) * 1000;
        int mb = (int) waterDebtMb;
        noWater = water == null || !water.draw(mb);
        waterDebtMb -= mb;

        // Auxiliaries run off the terminal: it must be live (from this plant or from outside).
        noStation = !grid.isEnergised(key);
        double burnt = 0;
        if (!banked && !noWater && !noStation) {
            double want = boiler.firingWatts(outWatts) * TICK_SECONDS;
            while (heatJoules < want && fuel != null) {
                double more = fuel.takeOne();
                if (more <= 0) {
                    break;
                }
                heatJoules += more;
            }
            burnt = Math.min(want, heatJoules);
            heatJoules -= burnt;
        }
        boolean cold = boiler.availableWatts() <= 0;
        boiler.step(TICK_SECONDS, burnt, outWatts);
        if (cold && boiler.availableWatts() > 0 && burnt > 0) {
            io.github.grumpydrago.kilovolt.progression.Milestone.BLACK_START.awardNear(level, worldPosition); // fired up on someone else's supply
        }
        grid.setAvailable(key, availableWatts());
        setChanged();
    }

    @Override
    protected void describe(List<Line> lines) {
        lines.add(Line.of("pressure", Units.percent(boiler.pressure())));
        if (banked) {
            lines.add(Line.of("banked"));
        } else if (noWater) {
            lines.add(Line.of("no_water"));
        } else if (noStation) {
            lines.add(Line.of("no_station_supply"));
        }
        double stock = heatJoules;
        if (hatch != null && level != null && level.getBlockEntity(hatch) instanceof FireboxHatchBlockEntity f) {
            stock += f.heatInStock();
        }
        if (stock <= 0) {
            lines.add(Line.of("no_fuel"));
        } else {
            double heatRate = boiler.firingWatts(Math.max(outWatts, 0.0));
            lines.add(Line.of("fuel_time", Units.seconds(stock / Math.max(heatRate, 1))));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("pressure", boiler.pressure());
        tag.putDouble("heat", heatJoules);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        boiler.setPressure(tag.getDouble("pressure"));
        heatJoules = tag.getDouble("heat");
    }
}

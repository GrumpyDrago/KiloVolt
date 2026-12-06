package io.github.grumpydrago.kilovolt.multiblock;

import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import io.github.grumpydrago.kilovolt.sim.grid.SourceKind;
import io.github.grumpydrago.kilovolt.sim.storage.BatteryChemistry;
import io.github.grumpydrago.kilovolt.sim.storage.BatteryState;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Battery energy storage system: the Power Conversion System (controller) with BESS Battery Racks behind it
 * (every rack touching it or another rack, up to {@link #MAX_RACKS}). LiFePO₄, {@link #RACK_WH} per rack.
 * 11 kV AC on the PCS's front face (the side you placed it from).
 *
 * <ul>
 *   <li>Grid up, no signal: charges (shed first when supply runs short).</li>
 *   <li>Grid up, redstone signal: discharges into the grid (grid-following), e.g. for peak shaving.</li>
 *   <li>No other supply: forms the island from the racks and soaks up any surplus renewables.</li>
 * </ul>
 */
public class BessBlockEntity extends PlantControllerBlockEntity {
    /** Eight 5 kWh LFP modules go into a rack (its recipe), so a rack holds what they did. */
    public static final double RACK_WH = 40_000;
    public static final int MAX_RACKS = 256;
    public static final double PCS_WATTS = 2_000_000;
    public static final double EFFICIENCY = 0.98;
    private static final int MODE_HOLD_TICKS = 10;

    public enum Mode {
        OFF, CHARGING, FORMING, EXPORTING;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private BatteryState battery = new BatteryState(BatteryChemistry.LITHIUM_IRON_PHOSPHATE, 0);
    private int racks;
    private Mode mode = Mode.OFF;
    private int modeAge;
    private double savedEnergy;
    private double savedHealth = 1;

    public BessBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.BESS.get(), pos, state);
    }

    /** Comparator: state of charge. */
    @Override
    protected int comparatorLevel() {
        return io.github.grumpydrago.kilovolt.blockentity.ComparatorSource.fraction(battery.soc());
    }

    public BatteryState battery() {
        return battery;
    }

    public int racks() {
        return racks;
    }

    public Mode mode() {
        return mode;
    }

    @Override
    protected Structure checkStructure(ServerLevel level) {
        int found = countRacks(level, worldPosition.relative(facing()));
        if (found == 0) {
            return Structure.broken(Line.of("no_racks"));
        }
        if (found != racks) {
            double energy = racks == 0 ? savedEnergy : battery.energyWh();
            double health = racks == 0 ? savedHealth : battery.health();
            racks = found;
            battery = new BatteryState(BatteryChemistry.LITHIUM_IRON_PHOSPHATE, racks * RACK_WH);
            battery.set(energy, health);
        }
        return Structure.formed(worldPosition, null);
    }

    private static int countRacks(ServerLevel level, BlockPos start) {
        if (!level.getBlockState(start).is(KVBlocks.BESS_RACK.get())) {
            return 0;
        }
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        int n = 0;
        while (!queue.isEmpty() && n < MAX_RACKS) {
            BlockPos p = queue.poll();
            n++;
            for (Direction d : Direction.values()) {
                BlockPos q = p.relative(d);
                if (level.isLoaded(q) && seen.add(q) && level.getBlockState(q).is(KVBlocks.BESS_RACK.get())) {
                    queue.add(q);
                }
            }
        }
        return n;
    }

    @Override
    protected ElectricalNode node() {
        int faces = ElectricalNode.face(facing().getOpposite());
        double volts = VoltageClass.MV.systemVolts();
        return switch (mode) {
            case CHARGING -> ElectricalNode.plant(faces, volts, null, PCS_WATTS, true, true);
            case FORMING -> ElectricalNode.plant(faces, volts, SourceKind.GRID_FORMING, PCS_WATTS, true, false);
            case EXPORTING -> ElectricalNode.plant(faces, volts, SourceKind.GRID_FOLLOWING, PCS_WATTS, true, false);
            case OFF -> ElectricalNode.plant(faces, volts, null, PCS_WATTS, true, false);
        };
    }

    @Override
    public double ratedWatts() {
        return PCS_WATTS;
    }

    @Override
    public double availableWatts() {
        return Math.min(PCS_WATTS, battery.maxDischargeWatts() * EFFICIENCY);
    }

    @Override
    protected void run(ServerLevel level, GridManager grid, NodeKey key) {
        // Settle last tick's flow against the racks.
        switch (mode) {
            case FORMING, EXPORTING -> {
                outWatts = grid.sourceWatts(key);
                if (outWatts >= 0) {
                    battery.discharge(outWatts / EFFICIENCY, TICK_SECONDS);
                } else {
                    battery.charge(-outWatts * EFFICIENCY, TICK_SECONDS);
                }
            }
            case CHARGING -> {
                double in = grid.servedWatts(key);
                battery.charge(in * EFFICIENCY, TICK_SECONDS);
                outWatts = -in;
            }
            default -> outWatts = 0;
        }

        modeAge++;
        Mode next;
        if (grid.hasGridSupply(key, true)) {
            next = level.hasNeighborSignal(worldPosition) && battery.energyWh() > 1 ? Mode.EXPORTING : Mode.CHARGING;
        } else {
            boolean charged = mode == Mode.FORMING ? battery.maxDischargeWatts() > 0 : battery.energyWh() > 1;
            next = charged ? Mode.FORMING : Mode.OFF;
        }
        if (next != mode && modeAge >= MODE_HOLD_TICKS) {
            mode = next;
            modeAge = 0;
            refreshNode(grid);
        }

        switch (mode) {
            case FORMING, EXPORTING -> {
                grid.setAvailable(key, availableWatts());
                if (mode == Mode.FORMING) {
                    grid.setSink(key, Math.min(PCS_WATTS, battery.maxChargeWatts() / EFFICIENCY));
                }
            }
            case CHARGING -> grid.setDemand(key, Math.min(PCS_WATTS, battery.maxChargeWatts() / EFFICIENCY));
            default -> { }
        }
        setChanged();
    }

    @Override
    protected void describe(List<Line> lines) {
        lines.add(Line.of("bess_" + mode.key()));
        lines.add(Line.of("bess_charge", Units.energy(battery.energyWh() * 3600),
                Units.energy(battery.capacityWh() * 3600), Units.percent(battery.soc()), Integer.toString(racks)));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("energy", racks == 0 ? savedEnergy : battery.energyWh());
        tag.putDouble("health", racks == 0 ? savedHealth : battery.health());
        tag.putString("mode", mode.name());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        savedEnergy = tag.getDouble("energy");
        savedHealth = tag.contains("health") ? tag.getDouble("health") : 1;
        racks = 0; // re-counted at the first check, which restores the charge
        try {
            mode = Mode.valueOf(tag.getString("mode"));
        } catch (IllegalArgumentException e) {
            mode = Mode.OFF;
        }
    }

    /** Test / creative helper. */
    public void setEnergy(double wh) {
        battery.set(wh, battery.health());
        savedEnergy = wh;
    }
}

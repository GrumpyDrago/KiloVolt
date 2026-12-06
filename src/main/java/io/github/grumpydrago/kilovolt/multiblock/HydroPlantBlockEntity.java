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
import io.github.grumpydrago.kilovolt.sim.plant.Reservoir;
import io.github.grumpydrago.kilovolt.sim.renewables.Hydro;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

/**
 * Hydro power station: a 3×3×3 turbine house with a penstock intake on top, fed by the water above it. The head
 * is the unbroken water column straight above the intake (up to {@link #MAX_HEAD} m); the reservoir is all the
 * water source blocks connected to that column (up to {@link #MAX_VOLUME}).
 *
 * <ul>
 *   <li><b>Run-of-river / dam</b>: the river keeps the reservoir topped up; flow scales with its size
 *       (full flow from {@link #FULL_FLOW_VOLUME} m³).</li>
 *   <li><b>Pumped storage</b>: the reservoir is a closed upper basin that starts empty. The machine pumps water
 *       up with surplus power (it absorbs surplus whenever it is forming the island) or with a redstone signal
 *       (pump from the grid), and generates when water is up there. Round trip ~81 %.</li>
 * </ul>
 * Both are synchronous machines: grid-forming at 11 kV.
 */
public class HydroPlantBlockEntity extends PlantControllerBlockEntity {
    public static final double RATED_WATTS = 1_000_000;
    public static final double MAX_FLOW = 2.0; // m³/s
    public static final int MAX_HEAD = 64;
    public static final int MAX_VOLUME = 4096;
    public static final double FULL_FLOW_VOLUME = 1000;
    public static final double EFFICIENCY = Reservoir.EFFICIENCY;
    private static final int SURVEY_TICKS = 100;

    public static final MultiblockPattern PATTERN = new MultiblockPattern(new String[][] {
            {"HHH", "HHH", "HHH"},
            {"HCH", "HHH", "HGH"},
            {"HHH", "HIH", "HHH"},
    }, Map.of(
            'H', MultiblockPattern.Part.of(KVBlocks.HYDRO_CASING.get()),
            'I', MultiblockPattern.Part.of(KVBlocks.PENSTOCK_INTAKE.get()),
            'G', MultiblockPattern.Part.of(KVBlocks.GENERATOR_TERMINAL.get())));

    public enum Mode {
        GENERATING, PUMPING;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final Reservoir reservoir = new Reservoir(0, 0);
    private @Nullable BlockPos intake;
    private int survey;
    private int head;
    private int volume;
    private Mode mode = Mode.GENERATING;

    public HydroPlantBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.HYDRO_PLANT.get(), pos, state);
    }

    public boolean pumped() {
        return getBlockState().is(KVBlocks.PUMPED_STORAGE_CONTROLLER.get());
    }

    /** Comparator: a pumped-storage plant gives its reservoir fill; a plain hydro plant how hard it runs. */
    @Override
    protected int comparatorLevel() {
        return pumped() ? io.github.grumpydrago.kilovolt.blockentity.ComparatorSource.fraction(reservoir.fill())
                : super.comparatorLevel();
    }

    public Reservoir reservoir() {
        return reservoir;
    }

    public int head() {
        return head;
    }

    public int volume() {
        return volume;
    }

    public Mode mode() {
        return mode;
    }

    @Override
    protected Structure checkStructure(ServerLevel level) {
        MultiblockPattern.Match[] match = new MultiblockPattern.Match[1];
        MultiblockPattern.Mismatch miss = PATTERN.check(level, worldPosition, facing(), match);
        if (miss != null) {
            return Structure.broken(missing(miss));
        }
        intake = match[0].first('I');
        return Structure.formed(match[0].first('G'), match[0]);
    }

    @Override
    protected void onFormedChanged(ServerLevel level, boolean formed) {
        survey = 0;
    }

    @Override
    protected ElectricalNode node() {
        boolean pumping = mode == Mode.PUMPING;
        return ElectricalNode.plant(ElectricalNode.ALL_FACES, VoltageClass.MV.systemVolts(),
                pumping ? null : SourceKind.GRID_FORMING, RATED_WATTS, false, pumping).withDynamics(SourceDynamics.HYDRO);
    }

    @Override
    public double ratedWatts() {
        return RATED_WATTS;
    }

    /** Turbine output at full flow for the current head. */
    private double hydraulicWatts() {
        return Math.min(RATED_WATTS, Hydro.power(head, MAX_FLOW, EFFICIENCY));
    }

    /** Most the pump can take (full flow up the current head). */
    public double pumpWatts() {
        return Math.min(RATED_WATTS, Hydro.WATER_DENSITY * Hydro.GRAVITY * MAX_FLOW * head / EFFICIENCY);
    }

    @Override
    public double availableWatts() {
        if (mode == Mode.PUMPING) {
            return 0;
        }
        if (!pumped()) {
            return hydraulicWatts() * Math.min(1, volume / FULL_FLOW_VOLUME);
        }
        return reservoir.fill() > 0 ? hydraulicWatts() : 0;
    }

    @Override
    protected void run(ServerLevel level, GridManager grid, NodeKey key) {
        if (--survey <= 0) {
            survey = SURVEY_TICKS;
            surveyWater(level);
            reservoir.resize(volume, head);
        }
        // Settle last tick's flow.
        if (mode == Mode.PUMPING) {
            double drawn = grid.servedWatts(key);
            reservoir.pump(drawn, TICK_SECONDS);
            outWatts = -drawn;
        } else {
            outWatts = grid.sourceWatts(key);
            if (pumped()) {
                if (outWatts > 0) {
                    reservoir.generate(outWatts, TICK_SECONDS);
                } else if (outWatts < 0) {
                    reservoir.pump(-outWatts, TICK_SECONDS);
                }
            }
        }

        mode = pumped() && level.hasNeighborSignal(worldPosition) && reservoir.fill() < 1 ? Mode.PUMPING
                : Mode.GENERATING;
        refreshNode(grid);
        if (mode == Mode.PUMPING) {
            grid.setDemand(key, pumpWatts());
        } else {
            grid.setAvailable(key, availableWatts());
            grid.setSink(key, pumped() && reservoir.fill() < 1 ? pumpWatts() : 0);
        }
        setChanged();
    }

    /** Head = water column above the intake; volume = water sources connected to it. */
    private void surveyWater(ServerLevel level) {
        head = 0;
        volume = 0;
        if (intake == null) {
            return;
        }
        BlockPos.MutableBlockPos p = intake.mutable();
        while (head < MAX_HEAD) {
            p.move(Direction.UP);
            if (!level.isLoaded(p) || !level.getFluidState(p).is(FluidTags.WATER)) {
                break;
            }
            head++;
        }
        if (head == 0) {
            return;
        }
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(intake.above());
        seen.add(intake.above());
        while (!queue.isEmpty() && volume < MAX_VOLUME) {
            BlockPos q = queue.poll();
            FluidState fluid = level.getFluidState(q);
            if (fluid.isSource()) {
                volume++;
            }
            for (Direction d : Direction.values()) {
                BlockPos n = q.relative(d);
                if (n.getY() > intake.getY() && level.isLoaded(n) && seen.add(n)
                        && level.getFluidState(n).is(FluidTags.WATER)) {
                    queue.add(n);
                }
            }
        }
    }

    @Override
    protected void describe(List<Line> lines) {
        if (head == 0) {
            lines.add(Line.of("no_head"));
            return;
        }
        lines.add(Line.of("hydro", Integer.toString(head), Integer.toString(volume)));
        if (pumped()) {
            lines.add(Line.of("reservoir", Units.percent(reservoir.fill()),
                    Units.energy(reservoir.energyJoules())));
            lines.add(Line.of(mode == Mode.PUMPING ? "pumping" : outWatts < -1 ? "pumping_surplus" : "generating",
                    Units.watts(Math.abs(outWatts))));
        } else if (volume < FULL_FLOW_VOLUME) {
            lines.add(Line.of("small_reservoir", Units.percent(volume / FULL_FLOW_VOLUME)));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("fill", reservoir.fill());
        tag.putDouble("water", reservoir.fill() * reservoir.volume());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // Geometry is re-surveyed after load; keep the water volume until then.
        double water = tag.getDouble("water");
        reservoir.resize(Math.max(water, 1), 0);
        reservoir.setFill(water > 0 ? 1 : 0);
    }
}

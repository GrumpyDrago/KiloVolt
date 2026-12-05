package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.KiloVoltConfig;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.Cables;
import io.github.grumpydrago.kilovolt.sim.CircuitType;
import io.github.grumpydrago.kilovolt.sim.EnergyUnits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The bridge to Forge Energy. Each tick:
 * <ol>
 *   <li>turns the power the grid actually delivered into FE and <b>pushes</b> it into neighbouring
 *       FE acceptors (machines, other mods' cables);</li>
 *   <li>asks the neighbours (simulated) how much they would accept, and tells the grid that as its demand.</li>
 * </ol>
 * It never accepts FE, and keeps no buffer between ticks, so energy can't be duplicated or looped.
 * Anything pushed-but-unaccepted is offered for extraction for the rest of the tick, then discarded.
 */
public class FeOutletBlockEntity extends ElectricalBlockEntity implements ServerTicking {
    /** A 32 A socket at 230 V: 7.36 kW (368 FE/t at the default ratio). */
    public static final double RATED_WATTS = Cables.STANDARD_LV.ratedWatts(ElectricalNode.LV_VOLTS, CircuitType.SINGLE_PHASE);

    @SuppressWarnings("unchecked")
    private final BlockCapabilityCache<IEnergyStorage, Direction>[] neighbours = new BlockCapabilityCache[6];
    private double carry;
    private int leftover;
    private double deliveredAverage;

    private final IEnergyStorage port = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            return 0;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            int amount = Math.max(0, Math.min(maxExtract, leftover));
            if (!simulate) {
                leftover -= amount;
            }
            return amount;
        }

        @Override
        public int getEnergyStored() {
            return leftover;
        }

        @Override
        public int getMaxEnergyStored() {
            return maxFePerTick();
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return false;
        }
    };

    public FeOutletBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.FE_OUTLET.get(), pos, state);
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.load(ElectricalNode.Kind.FE_OUTLET, 0);
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.FE_OUTLET;
    }

    /** Exposed as this block's FE capability (extract-only). */
    public IEnergyStorage energyPort() {
        return port;
    }

    /** Average FE/t actually delivered recently. */
    public double deliveredFePerTick() {
        return deliveredAverage;
    }

    private static double fePerJoule() {
        return KiloVoltConfig.FE_PER_JOULE.get();
    }

    private static int maxFePerTick() {
        return (int) Math.floor(EnergyUnits.wattsToFePerTick(RATED_WATTS, fePerJoule()));
    }

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        double fePerJoule = fePerJoule();
        int maxFe = maxFePerTick();

        // 1. Deliver what the grid actually supplied.
        double budget = carry + EnergyUnits.wattsToFePerTick(grid.servedWatts(worldPosition), fePerJoule);
        int whole = (int) Math.min(Math.floor(budget), Integer.MAX_VALUE);
        carry = budget - whole;
        int remaining = whole;
        for (Direction dir : Direction.values()) {
            if (remaining <= 0) {
                break;
            }
            IEnergyStorage target = neighbour(level, dir);
            if (target != null && target.canReceive()) {
                remaining -= Math.max(0, target.receiveEnergy(remaining, false));
            }
        }
        leftover = remaining;
        deliveredAverage = deliveredAverage * 0.9 + (whole - remaining) * 0.1;

        // 2. Ask the neighbours how much they want next.
        int wanted = 0;
        for (Direction dir : Direction.values()) {
            if (wanted >= maxFe) {
                break;
            }
            IEnergyStorage target = neighbour(level, dir);
            if (target != null && target.canReceive()) {
                wanted += Math.max(0, target.receiveEnergy(maxFe - wanted, true));
            }
        }
        grid.setDemand(worldPosition, EnergyUnits.fePerTickToWatts(Math.min(wanted, maxFe), fePerJoule));
    }

    private IEnergyStorage neighbour(ServerLevel level, Direction dir) {
        BlockCapabilityCache<IEnergyStorage, Direction> cache = neighbours[dir.ordinal()];
        if (cache == null) {
            cache = BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, level,
                    worldPosition.relative(dir), dir.getOpposite());
            neighbours[dir.ordinal()] = cache;
        }
        IEnergyStorage storage = cache.getCapability();
        return storage == port ? null : storage;
    }
}

package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Electric pump: stands on a water source block (a lake, river or sea, which it never drains) and lifts up to
 * {@link #MB_PER_TICK} mB a tick at its rated 2 kW, less on a weak supply. It pushes the water into any fluid
 * handler beside or above it (a flotation cell, an electrolyser, a boiler intake...), and a bucket takes it out
 * by hand. A redstone signal stops it.
 */
public class ElectricPumpBlockEntity extends ElectricalBlockEntity implements ServerTicking, ComparatorSource {
    public static final double RATED_WATTS = 2_000;
    public static final int MB_PER_TICK = 100;
    public static final int CAPACITY_MB = 4_000;
    static final int PUSH_MB = 250;

    private final FluidTank tank = new FluidTank(CAPACITY_MB) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private boolean onWater;
    private boolean stopped;
    private int rescan;
    private double drawn;
    private final io.github.grumpydrago.kilovolt.sim.MotorStart motor = new io.github.grumpydrago.kilovolt.sim.MotorStart();
    /** A pump motor's direct-on-line start. */
    public static final double INRUSH_MULTIPLE = 5;
    private double owedMb;

    public ElectricPumpBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.ELECTRIC_PUMP.get(), pos, state);
    }

    /** An induction motor. */
    public static final double POWER_FACTOR = 0.8;

    public FluidTank tank() {
        return tank;
    }

    /** What pipes and buckets see: water out, nothing in. */
    public IFluidHandler output() {
        return KVBlockEntities.drainOnly(tank);
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.load(ElectricalNode.Kind.LOAD, 0, ElectricalNode.LV_VOLTS, null, POWER_FACTOR);
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.HEATER;
    }

    public double drawnWatts() {
        return drawn;
    }

    public boolean onWater() {
        return onWater;
    }

    private final ComparatorSource.Tracker comparator = new ComparatorSource.Tracker();

    @Override
    public ComparatorSource.Tracker comparatorTracker() {
        return comparator;
    }

    @Override
    public int comparatorSignal() {
        return ComparatorSource.fraction(tank.getFluidAmount() / (double) CAPACITY_MB);
    }

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        drawn = grid.servedWatts(worldPosition);
        if (--rescan <= 0) {
            rescan = 20;
            FluidState below = level.getFluidState(worldPosition.below());
            onWater = below.is(FluidTags.WATER) && below.isSource();
            stopped = level.hasNeighborSignal(worldPosition);
        }
        boolean running = onWater && !stopped && tank.getFluidAmount() < CAPACITY_MB;
        if (running) {
            owedMb += MB_PER_TICK * Math.min(1, drawn / RATED_WATTS);
            int mb = (int) owedMb;
            if (mb > 0) {
                owedMb -= tank.fill(new FluidStack(Fluids.WATER, mb), IFluidHandler.FluidAction.EXECUTE);
                owedMb = Math.min(owedMb, 1);
            }
        }
        motor.tick(running, drawn / RATED_WATTS);
        grid.setDemand(worldPosition, running ? RATED_WATTS * motor.factor(INRUSH_MULTIPLE) : 0);
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN || tank.isEmpty()) {
                continue;
            }
            BlockPos there = worldPosition.relative(side);
            if (level.isLoaded(there)) {
                IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, there, side.getOpposite());
                if (target != null) {
                    FluidUtil.tryFluidTransfer(target, tank, PUSH_MB, true);
                }
            }
        }
    }

    public Component statusMessage() {
        Component name = Component.translatable(getBlockState().getBlock().getDescriptionId());
        if (!onWater) {
            return name.copy().append(": ").append(Component.translatable("message.kilovolt.pump.no_water")
                    .withStyle(ChatFormatting.GOLD));
        }
        if (stopped) {
            return name.copy().append(": ").append(Component.translatable("message.kilovolt.pump.stopped")
                    .withStyle(ChatFormatting.GOLD));
        }
        return name.copy().append(": ").append(Component.translatable("message.kilovolt.pump.running",
                Units.watts(drawn), Units.watts(RATED_WATTS), tank.getFluidAmount(), CAPACITY_MB));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound("tank"));
    }
}

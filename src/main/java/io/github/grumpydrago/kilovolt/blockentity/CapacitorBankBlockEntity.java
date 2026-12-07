package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.CapacitorBankBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.Phase;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import io.github.grumpydrago.kilovolt.sim.grid.IslandSummary;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A three-phase capacitor bank in switched steps. In automatic mode (the default) it watches its island every
 * second and switches in the steps that cancel what the generators are supplying in vars, without going
 * leading; otherwise it holds a fixed number of steps. Several automatic banks on one island take turns (see
 * {@link GridManager#claimReactiveSwitch}). Redstone switches it out.
 */
public class CapacitorBankBlockEntity extends ElectricalBlockEntity implements ServerTicking {
    /** Steps in the bank. */
    public static final int STEPS = 4;
    private static final int AUTO = -1;
    private static final int CONTROL_TICKS = 20;

    /** Size of the bank: LV 4 × 10 kvar, MV 4 × 500 kvar. */
    public enum Size {
        LV(VoltageClass.LV, 10_000),
        MV(VoltageClass.MV, 500_000);

        public final VoltageClass voltageClass;
        public final double varsPerStep;

        Size(VoltageClass voltageClass, double varsPerStep) {
            this.voltageClass = voltageClass;
            this.varsPerStep = varsPerStep;
        }
    }

    /** AUTO, or a fixed number of steps 0..STEPS. */
    private int setting = AUTO;
    /** Steps switched in now. */
    private int steps;

    public CapacitorBankBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.CAPACITOR_BANK.get(), pos, state);
    }

    public Size size() {
        return getBlockState().is(io.github.grumpydrago.kilovolt.registry.KVBlocks.MV_CAPACITOR_BANK.get())
                ? Size.MV : Size.LV;
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.load(ElectricalNode.Kind.LOAD, 0, size().voltageClass.systemVolts(), Phase.THREE, 1);
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.CAPACITOR;
    }

    public boolean automatic() {
        return setting == AUTO;
    }

    public int steps() {
        return steps;
    }

    /** Vars the bank is rated to supply now (at nominal voltage). */
    public double ratedVars() {
        return steps * size().varsPerStep;
    }

    /** Cycles auto → 0 → 1 → ... → STEPS → auto. */
    public void cycleSetting() {
        setting = setting >= STEPS ? AUTO : setting + 1;
        setChanged();
    }

    public void setSetting(int fixedSteps) {
        setting = fixedSteps < 0 ? AUTO : Math.min(fixedSteps, STEPS);
        setChanged();
    }

    public Component settingName() {
        double step = size().varsPerStep;
        return setting == AUTO
                ? Component.translatable("message.kilovolt.capacitor_auto", STEPS, Units.vars(step))
                : Component.translatable("message.kilovolt.capacitor_fixed", setting, Units.vars(setting * step));
    }

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        GridManager.NodeKey key = GridManager.NodeKey.block(worldPosition);
        if (level.hasNeighborSignal(worldPosition)) {
            steps = 0;
        } else if (setting != AUTO) {
            steps = setting;
        } else if (level.getGameTime() % CONTROL_TICKS == Math.floorMod(worldPosition.asLong(), CONTROL_TICKS)) {
            steps = automaticSteps(grid, key);
        }
        grid.setDemandVars(key, 0, -ratedVars());
        BlockState state = getBlockState();
        boolean active = steps > 0 && grid.isEnergised(key);
        if (state.getValue(CapacitorBankBlock.ACTIVE) != active) {
            level.setBlock(worldPosition, state.setValue(CapacitorBankBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Steps that bring the island's generators closest to supplying no vars, without overcorrecting past half a
     * step (which would make the grid leading and push voltages up).
     */
    private int automaticSteps(GridManager grid, GridManager.NodeKey key) {
        IslandSummary island = grid.island(key);
        if (island == null || !island.energised()) {
            return 0;
        }
        double step = size().varsPerStep;
        double own = -grid.servedVars(key); // what this bank supplies now
        double wanted = island.generationVars() + own; // what the generators would supply without it
        int n = Math.max(0, Math.min(STEPS, (int) Math.floor(wanted / step + 0.5)));
        // One controller per island at a time, each acting on a solution that shows the others' last move.
        return n == steps || grid.claimReactiveSwitch(key) ? n : steps;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("setting", setting);
        tag.putInt("steps", steps);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        setting = tag.contains("setting") ? Math.max(AUTO, Math.min(STEPS, tag.getInt("setting"))) : AUTO;
        steps = Math.max(0, Math.min(STEPS, tag.getInt("steps")));
    }
}

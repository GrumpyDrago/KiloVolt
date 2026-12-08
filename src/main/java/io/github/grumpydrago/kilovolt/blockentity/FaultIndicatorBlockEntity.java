package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.FaultIndicatorBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The fault passage indicator's logic (see {@link FaultIndicatorBlock}): overcurrent through what it's clipped to,
 * followed within {@link #WINDOW_TICKS} by that going dead, latches it; {@link #RESET_TICKS} back on clears it.
 */
public class FaultIndicatorBlockEntity extends BlockEntity implements ServerTicking, ComparatorSource {
    /** Trip settings, A. */
    public static final int[] SETTINGS = {10, 25, 50, 100, 200, 400, 800};
    /** How long after the overcurrent the line must go dead for it to count as a fault cleared beyond it. */
    public static final int WINDOW_TICKS = 200;
    /** Back on this long, it resets itself. */
    public static final int RESET_TICKS = 1200;

    private int setting = 100;
    private boolean fault;
    private int overTicks;
    private int liveTicks;
    private double lastAmps;

    public FaultIndicatorBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.FAULT_INDICATOR.get(), pos, state);
    }

    public boolean fault() {
        return fault;
    }

    public int setting() {
        return setting;
    }

    private BlockPos support() {
        return worldPosition.relative(getBlockState().getValue(FaultIndicatorBlock.FACING).getOpposite());
    }

    @Override
    public void serverTick(ServerLevel level) {
        Reading r = GridManager.get(level).read(support(), Reading.Kind.CONNECTOR);
        if (r == null) {
            return; // clipped to something that isn't a conductor
        }
        lastAmps = r.amps();
        boolean live = r.energised() && r.volts() > 0.3 * r.nominalVolts();
        if (lastAmps >= setting) {
            overTicks = WINDOW_TICKS;
        } else if (overTicks > 0) {
            overTicks--;
        }
        if (!fault && overTicks > 0 && !live) {
            set(level, true);
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.6f, 1.8f);
        }
        if (fault) {
            liveTicks = live ? liveTicks + 1 : 0;
            if (liveTicks >= RESET_TICKS) {
                set(level, false);
            }
        }
    }

    private void set(ServerLevel level, boolean f) {
        fault = f;
        liveTicks = 0;
        if (!f) {
            overTicks = 0;
        }
        BlockState state = getBlockState();
        if (state.getValue(FaultIndicatorBlock.FAULT) != f) {
            level.setBlock(worldPosition, state.setValue(FaultIndicatorBlock.FAULT, f), Block.UPDATE_CLIENTS);
        }
        setChanged();
    }

    public void reset() {
        if (level instanceof ServerLevel server) {
            set(server, false);
        }
    }

    public void nextSetting() {
        int next = SETTINGS[0];
        for (int s : SETTINGS) {
            if (s > setting) {
                next = s;
                break;
            }
        }
        setting = next;
        setChanged();
    }

    public Component statusMessage() {
        Component name = Component.translatable(getBlockState().getBlock().getDescriptionId());
        Component state = fault ? Component.translatable("message.kilovolt.fault_indicator.fault")
                .withStyle(ChatFormatting.RED) : Component.translatable("message.kilovolt.fault_indicator.normal");
        return name.copy().append(": ").append(state).append(" ").append(Component.translatable(
                "message.kilovolt.fault_indicator.info", Units.amps(setting), Units.amps(lastAmps)));
    }

    private final ComparatorSource.Tracker comparator = new ComparatorSource.Tracker();

    @Override
    public ComparatorSource.Tracker comparatorTracker() {
        return comparator;
    }

    @Override
    public int comparatorSignal() {
        return fault ? 15 : 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("setting", setting);
        tag.putBoolean("fault", fault);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("setting")) {
            setting = tag.getInt("setting");
        }
        fault = tag.getBoolean("fault");
    }
}

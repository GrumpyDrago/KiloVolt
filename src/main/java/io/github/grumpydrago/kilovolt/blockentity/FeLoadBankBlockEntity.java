package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Creative FE sink for testing: accepts up to {@link #MAX_FE_PER_TICK} FE/t from anything, discards it,
 * and reports the average rate. Plain FE block: it does not join the KiloVolt grid.
 */
public class FeLoadBankBlockEntity extends BlockEntity implements ServerTicking {
    public static final int MAX_FE_PER_TICK = 100_000;
    private static final int WINDOW = 20;

    private final int[] history = new int[WINDOW];
    private int cursor;
    private int receivedThisTick;
    private double average;

    private final IEnergyStorage sink = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accepted = Math.max(0, Math.min(maxReceive, MAX_FE_PER_TICK - receivedThisTick));
            if (!simulate) {
                receivedThisTick += accepted;
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return 0;
        }

        @Override
        public int getMaxEnergyStored() {
            return MAX_FE_PER_TICK;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    };

    public FeLoadBankBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.FE_LOAD_BANK.get(), pos, state);
    }

    public IEnergyStorage energySink() {
        return sink;
    }

    /** Average FE/t received over the last second. */
    public double averageFePerTick() {
        return average;
    }

    @Override
    public void serverTick(ServerLevel level) {
        history[cursor] = receivedThisTick;
        cursor = (cursor + 1) % WINDOW;
        receivedThisTick = 0;
        long sum = 0;
        for (int v : history) {
            sum += v;
        }
        average = sum / (double) WINDOW;
    }
}

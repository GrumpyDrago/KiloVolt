package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.BackupDeviceBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Automatic transfer switch: main (back), backup (right side) and load (front) nodes, two interlocked
 * switches. Transfers to the backup 1 s after the main supply is lost, and back 5 s after it returns;
 * always break-before-make, so the two supplies are never connected together.
 */
public class AtsBlockEntity extends ElectricalBlockEntity implements ServerTicking, ComparatorSource {
    static final int MAIN_SLOT = 10;
    static final int LOAD_SLOT = 11;
    static final int BACKUP_SLOT = 12;
    public static final int TRANSFER_TICKS = 20;
    public static final int RETRANSFER_TICKS = 100;

    public enum Source {
        MAIN, BACKUP, NONE;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private Source source = Source.MAIN;
    private long mainSwitch = -1;
    private long backupSwitch = -1;
    private int mainLost;
    private int mainHealthy;

    public AtsBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.ATS.get(), pos, state);
    }

    public NodeKey mainKey() {
        return NodeKey.slot(worldPosition, MAIN_SLOT);
    }

    public NodeKey backupKey() {
        return NodeKey.slot(worldPosition, BACKUP_SLOT);
    }

    public NodeKey loadKey() {
        return NodeKey.slot(worldPosition, LOAD_SLOT);
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.terminal(0); // unused: three nodes
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.DEVICE;
    }

    @Override
    protected void joinGrid(GridManager grid) {
        Direction facing = getBlockState().getValue(BackupDeviceBlock.FACING);
        grid.register(mainKey(), ElectricalNode.terminal(ElectricalNode.face(facing.getOpposite())));
        grid.register(backupKey(), ElectricalNode.terminal(ElectricalNode.face(BackupDeviceBlock.backupSide(facing))));
        grid.register(loadKey(), ElectricalNode.terminal(ElectricalNode.face(facing)));
        mainSwitch = grid.addSwitch(mainKey(), loadKey(), source == Source.MAIN);
        backupSwitch = grid.addSwitch(backupKey(), loadKey(), source == Source.BACKUP);
    }

    @Override
    protected void leaveGrid(GridManager grid) {
        grid.unregister(mainKey());
        grid.unregister(backupKey());
        grid.unregister(loadKey());
        mainSwitch = backupSwitch = -1;
    }

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        if (!grid.isSolved(mainKey())) {
            return;
        }
        boolean mainLive = grid.hasGridSupply(mainKey(), true);
        boolean backupLive = grid.hasGridSupply(backupKey(), true);
        mainLost = mainLive ? 0 : mainLost + 1;
        mainHealthy = mainLive ? mainHealthy + 1 : 0;
        if (source != Source.MAIN && mainHealthy >= RETRANSFER_TICKS) {
            transfer(level, grid, Source.MAIN);
        } else if (source != Source.BACKUP && mainLost >= TRANSFER_TICKS && backupLive) {
            transfer(level, grid, Source.BACKUP);
        }
    }

    private void transfer(ServerLevel level, GridManager grid, Source to) {
        grid.setSwitch(mainSwitch, false);
        grid.setSwitch(backupSwitch, false);
        if (to == Source.MAIN) {
            grid.setSwitch(mainSwitch, true);
        } else if (to == Source.BACKUP) {
            grid.setSwitch(backupSwitch, true);
        }
        source = to;
        BlockState state = getBlockState();
        boolean backup = to == Source.BACKUP;
        if (state.getValue(BackupDeviceBlock.BACKUP) != backup) {
            level.setBlock(worldPosition, state.setValue(BackupDeviceBlock.BACKUP, backup), Block.UPDATE_CLIENTS);
        }
        level.playSound(null, worldPosition, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.5f, 1.5f);
        setChanged();
    }

    private final ComparatorSource.Tracker comparator = new ComparatorSource.Tracker();

    @Override
    public ComparatorSource.Tracker comparatorTracker() {
        return comparator;
    }

    @Override
    public int comparatorSignal() {
        return source() == Source.BACKUP ? 15 : 0;
    }

    public Source source() {
        return source;
    }

    public Component statusMessage() {
        return Component.translatable("message.kilovolt.ats.status",
                Component.translatable("readout.kilovolt.ats." + source.key()));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("source", source.name());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        try {
            source = Source.valueOf(tag.getString("source"));
        } catch (IllegalArgumentException e) {
            source = Source.MAIN;
        }
    }

    public CompoundTag snapshot(@Nullable GridManager grid) {
        CompoundTag t = new CompoundTag();
        t.putString("source", source.key());
        if (grid != null) {
            t.putBoolean("main", grid.hasGridSupply(mainKey(), true));
            t.putBoolean("backup", grid.hasGridSupply(backupKey(), true));
            t.putDouble("volts", grid.nodeVolts(loadKey()));
        }
        return t;
    }
}

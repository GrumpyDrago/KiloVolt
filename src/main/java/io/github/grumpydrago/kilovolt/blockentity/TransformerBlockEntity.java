package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.block.TransformerBlock;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Two grid nodes (primary and secondary winding) joined by a transformer branch with the kind's ratio,
 * winding resistance and rating. Overloading it heats it like a cable; left CRITICAL it burns out.
 */
public class TransformerBlockEntity extends ElectricalBlockEntity implements ServerTicking {
    static final int PRIMARY_SLOT = 10;
    static final int SECONDARY_SLOT = 11;
    /** The automatic tap changer acts when the secondary is outside nominal ± this. */
    static final double AVR_BAND = 0.015;
    /** Ticks between automatic tap changes (real ones wait 30-60 s; shortened for play). */
    static final int AVR_DELAY_TICKS = 100;
    /** Forward current below which the AVR treats the transformer as unloaded or reversed. */
    static final double AVR_MIN_AMPS = 0.01;

    private int tap;
    private long branchId = -1;
    private double lastAmps;
    private int avrTimer;

    public TransformerBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.TRANSFORMER.get(), pos, state);
    }

    public TransformerBlock.Kind kind() {
        return getBlockState().getBlock() instanceof TransformerBlock b ? b.kind() : TransformerBlock.Kind.POLE;
    }

    public NodeKey primaryKey() {
        return NodeKey.slot(worldPosition, PRIMARY_SLOT);
    }

    public NodeKey secondaryKey() {
        return NodeKey.slot(worldPosition, SECONDARY_SLOT);
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.terminal(0); // unused: registers two windings instead
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.DEVICE;
    }

    @Override
    protected void joinGrid(GridManager grid) {
        TransformerBlock.Kind kind = kind();
        Direction facing = getBlockState().getValue(TransformerBlock.FACING);
        grid.register(primaryKey(), ElectricalNode.terminal(
                ElectricalNode.face(facing.getOpposite()) | ElectricalNode.face(Direction.UP), kind.primaryVolts));
        grid.register(secondaryKey(), ElectricalNode.terminal(ElectricalNode.face(facing), kind.secondaryVolts));
        branchId = grid.addTransformer(primaryKey(), secondaryKey(), kind.ratio(tap), kind.ohms(), kind.reactance(),
                kind.ratedAmps());
    }

    @Override
    protected void leaveGrid(GridManager grid) {
        grid.unregister(primaryKey());
        grid.unregister(secondaryKey());
        branchId = -1;
    }

    // ---- behaviour --------------------------------------------------------------------------

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        lastAmps = grid.branchAmps(branchId);
        TransformerBlock.Kind kind = kind();
        if (kind.automatic && ++avrTimer >= AVR_DELAY_TICKS) {
            avrTimer = 0;
            // Regulate only when feeding forwards: a transformer stepping up runs with its AVR off.
            if (grid.isEnergised(secondaryKey()) && grid.branchFlow(branchId) > AVR_MIN_AMPS) {
                double pu = grid.nodeVolts(secondaryKey()) / kind.secondaryVolts;
                if (pu < 1 - AVR_BAND && tap < kind.taps) {
                    setTap(tap + 1);
                } else if (pu > 1 + AVR_BAND && tap > -kind.taps) {
                    setTap(tap - 1);
                }
            }
        }
    }

    public void interact(Player player) {
        TransformerBlock.Kind kind = kind();
        if (kind.automatic) {
            player.displayClientMessage(Component.translatable("message.kilovolt.transformer.auto",
                    tapLabel(), Units.volts(kind.secondaryVolts)), true);
            return;
        }
        if (isLive()) {
            player.displayClientMessage(Component.translatable("message.kilovolt.transformer.live")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        int next = tap + (player.isShiftKeyDown() ? -1 : 1);
        if (Math.abs(next) > kind.taps) {
            player.displayClientMessage(Component.translatable("message.kilovolt.transformer.limit")
                    .withStyle(ChatFormatting.GOLD), true);
            return;
        }
        setTap(next);
        player.displayClientMessage(Component.translatable("message.kilovolt.transformer.tap", tapLabel(),
                Units.volts(kind.secondaryVolts * (1 + tap * kind.tapStep))), true);
    }

    /** Either winding connected to a live grid. */
    public boolean isLive() {
        if (!(level instanceof ServerLevel server)) {
            return false;
        }
        GridManager grid = GridManager.get(server);
        return grid.isEnergised(primaryKey()) || grid.isEnergised(secondaryKey());
    }

    /** Sets the tap position (no interlock: for tests, automation and the AVR). */
    public void setTap(int tap) {
        TransformerBlock.Kind kind = kind();
        this.tap = Mth.clamp(tap, -kind.taps, kind.taps);
        if (level instanceof ServerLevel server) {
            GridManager.get(server).setTransformerRatio(branchId, kind.ratio(this.tap));
            server.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5f, 0.7f);
        }
        setChanged();
    }

    public int tap() {
        return tap;
    }

    /** Secondary current at the last solve. */
    public double amps() {
        return lastAmps;
    }

    /** e.g. "+2 (+5.0 %)". */
    private String tapLabel() {
        double pct = tap * kind().tapStep * 100;
        return String.format(java.util.Locale.ROOT, "%+d (%+.1f %%)", tap, pct);
    }

    // ---- persistence ------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("tap", tap);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tap = tag.getInt("tap");
    }

    /** Readout data (server side), see {@code Readings}. */
    public CompoundTag snapshot(@Nullable GridManager grid) {
        TransformerBlock.Kind kind = kind();
        CompoundTag t = new CompoundTag();
        t.putDouble("rated", kind.ratedAmps());
        t.putDouble("vpn", kind.primaryVolts);
        t.putDouble("vsn", kind.secondaryVolts);
        t.putDouble("va", kind.ratedVoltAmps);
        t.putString("tap", tapLabel());
        t.putBoolean("auto", kind.automatic);
        t.putDouble("amps", lastAmps);
        if (grid != null) {
            t.putBoolean("live", grid.isEnergised(primaryKey()) || grid.isEnergised(secondaryKey()));
            t.putDouble("vp", grid.nodeVolts(primaryKey()));
            t.putDouble("vs", grid.nodeVolts(secondaryKey()));
            t.putByte("stage", (byte) grid.branchStage(branchId).ordinal());
        }
        return t;
    }
}

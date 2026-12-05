package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.ProtectionSpec;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import io.github.grumpydrago.kilovolt.sim.protection.ProtectionState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Breaker, fuse, isolator, contactor or energy meter. Two grid nodes (line on the back face, load on the
 * front) joined by a switch branch; protective devices watch the current through it every tick.
 */
public class InlineDeviceBlockEntity extends ElectricalBlockEntity implements ServerTicking {
    static final int LINE_SLOT = 10;
    static final int LOAD_SLOT = 11;
    private static final double TICK_SECONDS = 0.05;

    private ProtectionSpec spec;
    private boolean closed;
    private boolean tripped;
    private boolean blown;
    private final ProtectionState protection = new ProtectionState();
    private double energyJoules;
    private double lastAmps;
    private long branchId = -1;

    public InlineDeviceBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.INLINE_DEVICE.get(), pos, state);
        this.closed = state.getValue(InlineDeviceBlock.ON);
        this.spec = type() == InlineDeviceBlock.Type.FUSE ? ProtectionSpec.DEFAULT_FUSE
                : voltageClass() == VoltageClass.LV ? ProtectionSpec.DEFAULT_MCB : ProtectionSpec.DEFAULT_RELAY;
    }

    public VoltageClass voltageClass() {
        return getBlockState().getBlock() instanceof InlineDeviceBlock b ? b.voltageClass() : VoltageClass.LV;
    }

    public InlineDeviceBlock.Type type() {
        return getBlockState().getBlock() instanceof InlineDeviceBlock b ? b.type() : InlineDeviceBlock.Type.ISOLATOR;
    }

    public NodeKey lineKey() {
        return NodeKey.slot(worldPosition, LINE_SLOT);
    }

    public NodeKey loadKey() {
        return NodeKey.slot(worldPosition, LOAD_SLOT);
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.terminal(0); // unused: this device registers two terminals instead
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.DEVICE;
    }

    @Override
    protected void joinGrid(GridManager grid) {
        Direction facing = getBlockState().getValue(InlineDeviceBlock.FACING);
        double volts = voltageClass().systemVolts();
        grid.register(lineKey(), ElectricalNode.terminal(ElectricalNode.face(facing.getOpposite()), volts));
        grid.register(loadKey(), ElectricalNode.terminal(ElectricalNode.face(facing), volts));
        branchId = grid.addSwitch(lineKey(), loadKey(), closed);
    }

    @Override
    protected void leaveGrid(GridManager grid) {
        grid.unregister(lineKey());
        grid.unregister(loadKey());
        branchId = -1;
    }

    // ---- behaviour --------------------------------------------------------------------------

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        lastAmps = closed ? grid.branchAmps(branchId) : 0;
        InlineDeviceBlock.Type type = type();
        if (type.protective) {
            if (protection.update(spec.curve(), lastAmps, spec.amps(), TICK_SECONDS) && closed) {
                trip(level);
            }
        } else if (type == InlineDeviceBlock.Type.CONTACTOR && level.getGameTime() % 2 == 0) {
            boolean signal = level.hasNeighborSignal(worldPosition);
            if (signal != closed) {
                setClosed(signal);
                level.playSound(null, worldPosition, signal ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT,
                        SoundSource.BLOCKS, 0.3f, 1.8f);
            }
        } else if (type == InlineDeviceBlock.Type.METER && closed) {
            double watts = lastAmps * grid.nodeVolts(loadKey());
            energyJoules += watts * TICK_SECONDS;
            if (level.getGameTime() % 100 == 0) {
                setChanged();
            }
        }
    }

    private void trip(ServerLevel level) {
        if (type() == InlineDeviceBlock.Type.FUSE) {
            blown = true;
            level.playSound(null, worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6f, 1.6f);
            level.sendParticles(ParticleTypes.SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0,
                    worldPosition.getZ() + 0.5, 6, 0.15, 0.05, 0.15, 0.01);
        } else {
            tripped = true;
            level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 1f, 0.6f);
        }
        setClosed(false);
    }

    public void interact(Player player) {
        switch (type()) {
            case BREAKER -> {
                if (closed) {
                    setClosed(false);
                    message(player, "message.kilovolt.device.off");
                } else {
                    tripped = false;
                    protection.reset();
                    setClosed(true);
                    message(player, "message.kilovolt.device.on");
                }
                click();
            }
            case FUSE -> {
                if (blown) {
                    player.displayClientMessage(Component.translatable("message.kilovolt.fuse.blown")
                            .withStyle(ChatFormatting.RED), true);
                } else {
                    setClosed(!closed);
                    message(player, closed ? "message.kilovolt.device.on" : "message.kilovolt.device.off");
                    click();
                }
            }
            case ISOLATOR -> {
                setClosed(!closed);
                message(player, closed ? "message.kilovolt.device.on" : "message.kilovolt.device.off");
                click();
            }
            case CONTACTOR -> message(player, "message.kilovolt.contactor");
            case METER -> {
                if (player.isShiftKeyDown()) {
                    energyJoules = 0;
                    setChanged();
                    message(player, "message.kilovolt.meter.reset");
                } else {
                    player.displayClientMessage(Component.translatable("message.kilovolt.meter.reading",
                            Units.energy(energyJoules)), true);
                }
            }
        }
    }

    /** Puts a new fuse into a fuse holder. @return true if the item was used */
    public boolean replaceFuse(ProtectionSpec newSpec, @Nullable Player player) {
        if (!blown && closed) {
            if (player != null) {
                message(player, "message.kilovolt.fuse.intact");
            }
            return false;
        }
        spec = newSpec;
        blown = false;
        protection.setProgress(0);
        setClosed(true);
        click();
        if (player != null) {
            message(player, "message.kilovolt.fuse.replaced");
        }
        return player == null || !player.getAbilities().instabuild;
    }

    /** For tests and automation: as if a player switched it. */
    public void setClosed(boolean closed) {
        this.closed = closed;
        if (level instanceof ServerLevel server) {
            GridManager.get(server).setSwitch(branchId, closed);
            BlockState state = getBlockState();
            if (state.getValue(InlineDeviceBlock.ON) != closed) {
                server.setBlock(worldPosition, state.setValue(InlineDeviceBlock.ON, closed), Block.UPDATE_CLIENTS);
            }
        }
        setChanged();
    }

    /** Switches back on after a trip (the breaker reset lever). */
    public void reset() {
        tripped = false;
        protection.reset();
        setClosed(true);
    }

    private void click() {
        if (level != null) {
            level.playSound(null, worldPosition, closed ? SoundEvents.STONE_BUTTON_CLICK_ON
                    : SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.8f, 1.2f);
        }
    }

    private static void message(Player player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }

    // ---- state ------------------------------------------------------------------------------

    public ProtectionSpec spec() {
        return spec;
    }

    public void setSpec(ProtectionSpec spec) {
        this.spec = spec;
        setChanged();
    }

    public boolean isClosed() {
        return closed;
    }

    public boolean isTripped() {
        return tripped;
    }

    public boolean isBlown() {
        return blown;
    }

    public double amps() {
        return lastAmps;
    }

    public double tripProgress() {
        return protection.progress();
    }

    public double energyJoules() {
        return energyJoules;
    }

    // ---- persistence ------------------------------------------------------------------------

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        ProtectionSpec fromItem = input.get(KVDataComponents.PROTECTION.get());
        if (fromItem != null) {
            spec = fromItem;
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (type().protective) {
            components.set(KVDataComponents.PROTECTION.get(), spec);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("spec", spec.toTag());
        tag.putBoolean("closed", closed);
        tag.putBoolean("tripped", tripped);
        tag.putBoolean("blown", blown);
        tag.putDouble("progress", protection.progress());
        tag.putDouble("energy", energyJoules);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        spec = ProtectionSpec.fromTag(tag.getCompound("spec"), spec);
        if (tag.contains("closed")) {
            closed = tag.getBoolean("closed");
        }
        tripped = tag.getBoolean("tripped");
        blown = tag.getBoolean("blown");
        protection.setProgress(tag.getDouble("progress"));
        energyJoules = tag.getDouble("energy");
    }

    /** Readout data (server side), see {@code Readings}. */
    public CompoundTag snapshot(@Nullable GridManager grid) {
        CompoundTag t = new CompoundTag();
        t.putByte("type", (byte) type().ordinal());
        t.putBoolean("closed", closed);
        t.putBoolean("tripped", tripped);
        t.putBoolean("blown", blown);
        t.putDouble("amps", lastAmps);
        if (type().protective) {
            t.put("spec", spec.toTag());
            t.putDouble("progress", protection.progress());
        }
        if (grid != null) {
            t.putDouble("vin", grid.nodeVolts(lineKey()));
            t.putDouble("vout", grid.nodeVolts(loadKey()));
            t.putBoolean("live", grid.isEnergised(lineKey()));
            t.putDouble("vmax", voltageClass().maxVolts());
        }
        if (type() == InlineDeviceBlock.Type.METER) {
            t.putDouble("energy", energyJoules);
            t.putDouble("watts", grid == null ? 0 : lastAmps * grid.nodeVolts(loadKey()));
        }
        return t;
    }
}

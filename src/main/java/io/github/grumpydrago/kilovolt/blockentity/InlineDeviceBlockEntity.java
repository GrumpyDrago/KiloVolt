package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.api.event.ProtectionOperatedEvent;
import net.neoforged.neoforge.common.NeoForge;

import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.ProtectionSpec;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.Phase;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Breaker, fuse, isolator, contactor, energy meter or under-frequency relay. Two grid nodes (line on the back
 * face, load on the front) joined by a switch branch; protective devices watch the current through it every tick.
 *
 * <p>Breakers <b>sync-check</b> before closing: with both sides live on separate islands, they refuse unless
 * the frequencies agree within {@link #SYNC_HZ} and the voltages within {@link #SYNC_VOLTS}.
 */
public class InlineDeviceBlockEntity extends ElectricalBlockEntity implements ServerTicking {
    public static final int LINE_SLOT = 10;
    public static final int LOAD_SLOT = 11;
    private static final double TICK_SECONDS = 0.05;

    /** Under-frequency relay settings, cycled by right-clicking. */
    public static final double[] UFLS_SETTINGS = {49.2, 49.0, 48.8, 48.6, 48.4};
    /** Ticks below the setting before the relay opens. */
    public static final int UFLS_DELAY_TICKS = 4;
    /** The relay recloses after the frequency has stayed at or above this ... */
    public static final double UFLS_RESTORE_HZ = 49.8;
    /** ... for this long, plus {@link #UFLS_STAGGER_SECONDS_PER_HZ} per Hz its setting is below the first stage. */
    public static final double UFLS_RESTORE_SECONDS = 10;
    public static final double UFLS_STAGGER_SECONDS_PER_HZ = 50;
    public static final double SYNC_HZ = 0.5;
    /** A disconnector may only break "negligible" current (IEC 62271-102: 0.5 A); more draws an arc. */
    public static final double NEGLIGIBLE_AMPS = 0.5;
    public static final double SYNC_VOLTS = 0.10;
    /** Recloser dead times before each reclose, s: three shots, then lockout. */
    public static final int[] RECLOSE_DEAD_SECONDS = {1, 5, 15};
    /** A recloser that stays closed this long forgets the earlier trips (its reset time), s. */
    public static final int RECLOSE_RESET_SECONDS = 60;

    private ProtectionSpec spec;
    /** The phase a single-pole breaker is on; null: by position (see {@link GridManager#autoPhase}). */
    private @Nullable Phase polePhase;
    private boolean closed;
    private boolean tripped;
    private boolean blown;
    private final ProtectionState protection = new ProtectionState();
    /** Meter: energy imported (line side to load side), and exported (back the other way). */
    private double energyJoules;
    private double exportJoules;
    private double lastAmps;
    private long branchId = -1;
    private double setpointHz = 49.0;
    private boolean shed; // opened by the under-frequency relay (as opposed to by hand)
    private int relayTicks; // below the setting (closed) / recovered (shed)
    /** Recloser: trips in the current sequence, and when the next reclose is due (game time; -1: none). */
    private int recloseShot;
    private long recloseAt = -1;
    private int closedTicks;
    private @Nullable java.util.UUID lockOwner;
    private String lockName = "";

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
        // Back from an unloaded chunk: take over what the grid's guard saw meanwhile.
        io.github.grumpydrago.kilovolt.grid.DormantGuards.Outcome away = grid.guards().take(loadKey());
        if (away != null) {
            protection.setProgress(away.progress());
            if (away.tripped() && closed) {
                closed = false;
                if (type() == InlineDeviceBlock.Type.FUSE) {
                    blown = true;
                } else {
                    tripped = true;
                }
                syncAfterLoad = true;
            }
        }
        branchId = grid.addSwitch(lineKey(), loadKey(), closed,
                singlePole() ? spec.phaseMask(polePhase()) : Phase.ALL);
    }

    /** An LV circuit breaker with a single-pole MCB: it carries one phase, {@link #polePhase()}. */
    public boolean singlePole() {
        return type() == InlineDeviceBlock.Type.BREAKER && voltageClass() == VoltageClass.LV && spec.singlePole();
    }

    /** The phase a single-pole breaker is on. */
    public Phase polePhase() {
        return polePhase != null ? polePhase : GridManager.autoPhase(worldPosition);
    }

    /** Moves a single-pole breaker to the next phase (multimeter). @return the new phase, or null if not one */
    public @Nullable Phase cyclePolePhase() {
        if (!singlePole()) {
            return null;
        }
        polePhase = polePhase().next();
        setChanged();
        rejoinGrid();
        return polePhase;
    }

    /** Tripped while unloaded: the block's ON property is put right on the first tick (not during loading). */
    private boolean syncAfterLoad;

    @Override
    protected void leaveGrid(GridManager grid) {
        if (grid.isSuspending() && type().protective && closed && branchId >= 0) {
            // The chunk is unloading but the switch stays in the grid: the grid watches it in our place.
            grid.guards().watch(lineKey(), loadKey(), spec, protection.progress(),
                    type().name().toLowerCase(java.util.Locale.ROOT));
        }
        grid.unregister(lineKey());
        grid.unregister(loadKey());
        branchId = -1;
    }

    // ---- behaviour --------------------------------------------------------------------------

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        if (syncAfterLoad) {
            syncAfterLoad = false;
            setClosed(false);
        }
        lastAmps = closed ? grid.branchAmps(branchId) : 0;
        InlineDeviceBlock.Type type = type();
        if (type.protective) {
            if (protection.update(spec.curve(), lastAmps, spec.amps(), TICK_SECONDS) && closed) {
                trip(level, ProtectionOperatedEvent.Cause.OVERCURRENT);
            }
        }
        if (type == InlineDeviceBlock.Type.RECLOSER) {
            recloserTick(level);
        } else if (type.protective) {
            // handled above
        } else if (type == InlineDeviceBlock.Type.CONTACTOR && level.getGameTime() % 2 == 0) {
            boolean signal = level.hasNeighborSignal(worldPosition);
            if (signal != closed) {
                setClosed(signal);
                level.playSound(null, worldPosition, signal ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT,
                        SoundSource.BLOCKS, 0.3f, 1.8f);
            }
        } else if (type == InlineDeviceBlock.Type.PHOTOCELL && level.getGameTime() % 20 == 0) {
            photocellTick(level);
        } else if (type == InlineDeviceBlock.Type.FREQUENCY_RELAY) {
            relayTick(level, grid.frequency(lineKey()));
        } else if (type == InlineDeviceBlock.Type.METER && closed) {
            double watts = grid.branchFlow(branchId) * grid.nodeVolts(loadKey()); // + line → load
            if (watts >= 0) {
                energyJoules += watts * TICK_SECONDS;
            } else {
                exportJoules -= watts * TICK_SECONDS;
            }
            if (level.getGameTime() % 100 == 0) {
                setChanged();
            }
        }
    }

    /** Photocell: sky light at which it closes (dusk) and opens again (dawn), and the seconds it waits. */
    static final int PHOTOCELL_ON = 8;
    static final int PHOTOCELL_OFF = 11;
    static final int PHOTOCELL_DELAY = 3;
    private int photocellCount;

    /** The sky light the photocell sees, 0–15 (night, rain and shade lower it). */
    public int photocellReading() {
        return level == null ? 15 : level.getBrightness(net.minecraft.world.level.LightLayer.SKY, worldPosition.above())
                - level.getSkyDarken();
    }

    private void photocellTick(ServerLevel level) {
        int sky = photocellReading();
        boolean want = closed ? sky < PHOTOCELL_OFF : sky < PHOTOCELL_ON;
        photocellCount = want != closed ? photocellCount + 1 : 0;
        if (photocellCount >= PHOTOCELL_DELAY) {
            photocellCount = 0;
            setClosed(want);
            level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4f, 1.9f);
        }
    }

    /** recloseAt below this is a dead time still to start counting (loaded from a save). */
    private static final long RELOAD_MARK = 1L << 40;

    private void recloserTick(ServerLevel level) {
        if (recloseAt < -1) { // loaded: the saved dead time runs from now
            recloseAt = level.getGameTime() + (recloseAt + RELOAD_MARK);
        }
        if (closed) {
            if (++closedTicks >= RECLOSE_RESET_SECONDS * 20 && recloseShot > 0) {
                recloseShot = 0; // held for its reset time: the fault has gone
                setChanged();
            }
            return;
        }
        if (!tripped || recloseAt < 0 || level.getGameTime() < recloseAt) {
            return;
        }
        if (syncBlocker() != null) {
            recloseAt = level.getGameTime() + 20; // the far side is live and out of step: wait for it
            return;
        }
        tripped = false;
        recloseAt = -1;
        protection.reset();
        setClosed(true);
        level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 1.4f);
    }

    /** Recloser: whether it has locked out (tripped on its last shot; only a person closes it now). */
    public boolean isLockedOut() {
        return type() == InlineDeviceBlock.Type.RECLOSER && tripped && recloseAt < 0;
    }

    /** Recloser: seconds to its next reclose, or -1. */
    public double secondsToReclose() {
        return recloseAt < 0 || level == null ? -1 : Math.max(0, (recloseAt - level.getGameTime()) / 20.0);
    }

    public int recloseShot() {
        return recloseShot;
    }

    private void relayTick(ServerLevel level, double hz) {
        if (closed) {
            relayTicks = hz > 0 && hz < setpointHz ? relayTicks + 1 : 0;
            if (relayTicks >= UFLS_DELAY_TICKS) {
                shed = true;
                relayTicks = 0;
                double amps = lastAmps;
                setClosed(false);
                level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 1f, 0.8f);
                operated(level, ProtectionOperatedEvent.Cause.UNDER_FREQUENCY, amps);
                io.github.grumpydrago.kilovolt.progression.Milestone.LOAD_SHED.awardNear(level, worldPosition);
            }
        } else if (shed) {
            relayTicks = hz >= UFLS_RESTORE_HZ ? relayTicks + 1 : 0;
            if (relayTicks >= restoreTicks()) {
                shed = false;
                relayTicks = 0;
                setClosed(true);
                level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 1f, 0.8f);
            }
        }
    }

    /** An arc flash at this device, fed from its line side. */
    private void arc(Player player, String key) {
        if (level instanceof ServerLevel server) {
            GridManager grid = GridManager.get(server);
            double capacity = Math.max(io.github.grumpydrago.kilovolt.hazard.Hazards.capacity(grid, lineKey()),
                    io.github.grumpydrago.kilovolt.hazard.Hazards.capacity(grid, loadKey()));
            io.github.grumpydrago.kilovolt.hazard.Hazards.arcFlash(server,
                    net.minecraft.world.phys.Vec3.atCenterOf(worldPosition), voltageClass(), capacity);
        }
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.RED), true);
    }

    /** Earth leakage through someone on the load side (RCD only). */
    public void earthFaultTrip() {
        if (type() == InlineDeviceBlock.Type.RCD && closed && level instanceof ServerLevel server) {
            tripped = true;
            server.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 1f, 0.6f);
            setClosed(false);
            operated(server, ProtectionOperatedEvent.Cause.EARTH_FAULT, lastAmps);
        }
    }

    /** A lightning surge flashed over: protection (breakers, fuses, RCDs) operates. */
    public void surgeTrip() {
        InlineDeviceBlock.Type type = type();
        if (closed && (type.protective || type == InlineDeviceBlock.Type.RCD) && level instanceof ServerLevel server) {
            trip(server, ProtectionOperatedEvent.Cause.SURGE);
        }
    }

    // ---- lockout ----------------------------------------------------------------------------

    public boolean isLocked() {
        return lockOwner != null;
    }

    public String lockName() {
        return lockName;
    }

    /** Whether a padlock fits this kind of device. */
    public boolean lockable() {
        return switch (type()) {
            case BREAKER, ISOLATOR, RCD, FREQUENCY_RELAY, FUSE, RECLOSER -> true;
            default -> false;
        };
    }

    /** Puts {@code player}'s padlock on. @return whether it went on (the item is used) */
    public boolean lock(Player player) {
        if (!lockable()) {
            message(player, "message.kilovolt.lockout.not_lockable");
            return false;
        }
        if (isLocked()) {
            player.displayClientMessage(Component.translatable("message.kilovolt.lockout.locked", lockName), true);
            return false;
        }
        if (closed) {
            message(player, "message.kilovolt.lockout.open_first");
            return false;
        }
        lockOwner = player.getUUID();
        lockName = player.getName().getString();
        shed = false;
        updateLockState();
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1f, 1.2f);
        }
        message(player, "message.kilovolt.lockout.on");
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
            io.github.grumpydrago.kilovolt.progression.Milestone.LOCKOUT.award(sp);
        }
        return true;
    }

    /** Takes the padlock off: only its owner (or a creative player). Gives it back. */
    public boolean unlock(Player player) {
        if (!isLocked()) {
            return false;
        }
        if (!player.getUUID().equals(lockOwner) && !player.getAbilities().instabuild) {
            player.displayClientMessage(Component.translatable("message.kilovolt.lockout.not_yours", lockName)
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        lockOwner = null;
        lockName = "";
        updateLockState();
        if (!player.getAbilities().instabuild) {
            ItemStack lock = new ItemStack(io.github.grumpydrago.kilovolt.registry.KVItems.PADLOCK.get());
            if (!player.getInventory().add(lock)) {
                player.drop(lock, false);
            }
        }
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1f, 1.2f);
        }
        message(player, "message.kilovolt.lockout.off");
        return true;
    }

    private void updateLockState() {
        if (level instanceof ServerLevel server) {
            BlockState state = getBlockState();
            if (state.getValue(InlineDeviceBlock.LOCKED) != isLocked()) {
                server.setBlock(worldPosition, state.setValue(InlineDeviceBlock.LOCKED, isLocked()), Block.UPDATE_CLIENTS);
            }
        }
        setChanged();
    }

    /** Lower stages come back later, so restoring load does not knock the frequency straight down again. */
    public int restoreTicks() {
        double stagger = Math.max(0, UFLS_SETTINGS[0] - setpointHz) * UFLS_STAGGER_SECONDS_PER_HZ;
        return (int) Math.round((UFLS_RESTORE_SECONDS + stagger) * 20);
    }

    /**
     * Sync check for closing a breaker between two live islands.
     *
     * @return why it may not close, or null if it may
     */
    public @Nullable Component syncBlocker() {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        GridManager grid = GridManager.get(server);
        double fa = grid.frequency(lineKey());
        double fb = grid.frequency(loadKey());
        if (fa <= 0 || fb <= 0 || grid.sameIsland(lineKey(), loadKey())) {
            return null; // dead on one side, or already tied through another path
        }
        double nominal = voltageClass().systemVolts();
        double dv = Math.abs(grid.nodeVolts(lineKey()) - grid.nodeVolts(loadKey())) / nominal;
        if (Math.abs(fa - fb) <= SYNC_HZ && dv <= SYNC_VOLTS) {
            return null;
        }
        return Component.translatable("message.kilovolt.device.sync_fail", Units.hertz(fa), Units.hertz(fb),
                Units.percent(dv)).withStyle(ChatFormatting.RED);
    }

    /** Both sides live and on different islands: closing would synchronise them. */
    private boolean tiesLiveIslands() {
        if (!(level instanceof ServerLevel server)) {
            return false;
        }
        GridManager grid = GridManager.get(server);
        return grid.frequency(lineKey()) > 0 && grid.frequency(loadKey()) > 0
                && !grid.sameIsland(lineKey(), loadKey());
    }

    public double setpointHz() {
        return setpointHz;
    }

    public void setSetpointHz(double hz) {
        setpointHz = hz;
        setChanged();
    }

    /** Opened by under-frequency and waiting to restore. */
    public boolean isShed() {
        return shed;
    }

    private void operated(ServerLevel level, ProtectionOperatedEvent.Cause cause, double amps) {
        NeoForge.EVENT_BUS.post(new ProtectionOperatedEvent(level, worldPosition, type().name().toLowerCase(
                java.util.Locale.ROOT), cause, amps));
    }

    private void trip(ServerLevel level, ProtectionOperatedEvent.Cause cause) {
        if (type() == InlineDeviceBlock.Type.FUSE) {
            blown = true;
            level.playSound(null, worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6f, 1.6f);
            level.sendParticles(ParticleTypes.SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0,
                    worldPosition.getZ() + 0.5, 6, 0.15, 0.05, 0.15, 0.01);
        } else {
            tripped = true;
            level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 1f, 0.6f);
        }
        double amps = lastAmps;
        setClosed(false);
        if (type() == InlineDeviceBlock.Type.RECLOSER) {
            closedTicks = 0;
            recloseShot++;
            recloseAt = recloseShot <= RECLOSE_DEAD_SECONDS.length
                    ? level.getGameTime() + RECLOSE_DEAD_SECONDS[recloseShot - 1] * 20L : -1;
        }
        operated(level, cause, amps);
    }

    public void interact(Player player) {
        if (isLocked()) {
            if (player.isShiftKeyDown()) {
                unlock(player);
            } else {
                player.displayClientMessage(Component.translatable("message.kilovolt.lockout.locked", lockName)
                        .withStyle(ChatFormatting.RED), true);
            }
            return;
        }
        switch (type()) {
            case BREAKER, RCD -> {
                if (closed) {
                    setClosed(false);
                    message(player, "message.kilovolt.device.off");
                } else {
                    Component blocker = syncBlocker();
                    if (blocker != null) {
                        player.displayClientMessage(blocker, true);
                        level.playSound(null, worldPosition, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.4f, 1.5f);
                        return;
                    }
                    boolean tying = tiesLiveIslands();
                    tripped = false;
                    protection.reset();
                    setClosed(true);
                    message(player, "message.kilovolt.device.on");
                    if (tying && player instanceof net.minecraft.server.level.ServerPlayer sp) {
                        io.github.grumpydrago.kilovolt.progression.Milestone.SYNCHRONISED.award(sp);
                    }
                }
                click();
            }
            case FREQUENCY_RELAY -> {
                if (player.isShiftKeyDown()) {
                    shed = false;
                    relayTicks = 0;
                    setClosed(!closed);
                    message(player, closed ? "message.kilovolt.device.on" : "message.kilovolt.device.off");
                    click();
                } else {
                    int i = 0;
                    while (i < UFLS_SETTINGS.length && Math.abs(UFLS_SETTINGS[i] - setpointHz) > 1e-6) {
                        i++;
                    }
                    setSetpointHz(UFLS_SETTINGS[(i + 1) % UFLS_SETTINGS.length]);
                    player.displayClientMessage(Component.translatable("message.kilovolt.relay.setting",
                            Units.hertz(setpointHz), Units.seconds(restoreTicks() / 20.0)), true);
                }
            }
            case FUSE -> {
                if (blown) {
                    player.displayClientMessage(Component.translatable("message.kilovolt.fuse.blown")
                            .withStyle(ChatFormatting.RED), true);
                } else if (!closed && syncBlocker() != null) {
                    // A fuse carrier pushed in between two live islands out of step: it flashes over.
                    arc(player, "message.kilovolt.hazard.out_of_phase");
                } else {
                    boolean onLoad = closed && voltageClass() != VoltageClass.LV && lastAmps > NEGLIGIBLE_AMPS;
                    setClosed(!closed);
                    if (onLoad) {
                        // Pulling a drop-out fuse under load: it draws an arc (that's what a load-break tool is for).
                        arc(player, "message.kilovolt.hazard.on_load");
                    } else {
                        message(player, closed ? "message.kilovolt.device.on" : "message.kilovolt.device.off");
                    }
                    click();
                }
            }
            case ISOLATOR -> {
                if (!closed && syncBlocker() != null) {
                    // Closing two live islands together out of step: the contacts flash over.
                    arc(player, "message.kilovolt.hazard.out_of_phase");
                    return;
                }
                boolean onLoad = closed && voltageClass() != VoltageClass.LV && lastAmps > NEGLIGIBLE_AMPS;
                setClosed(!closed);
                if (onLoad) {
                    // A disconnector can't break load current: it draws an arc.
                    arc(player, "message.kilovolt.hazard.on_load");
                } else {
                    message(player, closed ? "message.kilovolt.device.on" : "message.kilovolt.device.off");
                }
                click();
            }
            case CONTACTOR -> message(player, "message.kilovolt.contactor");
            case RECLOSER -> {
                if (player.isShiftKeyDown()) {
                    setSpec(spec.nextRating(ProtectionSpec.RELAY_RATINGS));
                    player.displayClientMessage(Component.translatable("message.kilovolt.recloser.setting",
                            Units.amps(spec.amps())), true);
                    return;
                }
                if (closed) {
                    // Opened by hand: it stays open (no automatic reclose).
                    setClosed(false);
                    recloseAt = -1;
                    message(player, "message.kilovolt.device.off");
                } else {
                    Component blocker = syncBlocker();
                    if (blocker != null) {
                        player.displayClientMessage(blocker, true);
                        return;
                    }
                    tripped = false;
                    recloseAt = -1;
                    recloseShot = 0;
                    protection.reset();
                    setClosed(true);
                    message(player, "message.kilovolt.device.on");
                }
                click();
            }
            case LIGHT_SWITCH -> {
                setClosed(!closed);
                message(player, closed ? "message.kilovolt.device.on" : "message.kilovolt.device.off");
                level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.5f,
                        closed ? 1.6f : 1.3f);
            }
            case PHOTOCELL -> player.displayClientMessage(Component.translatable(closed
                    ? "message.kilovolt.photocell.night" : "message.kilovolt.photocell.day", photocellReading()), true);
            case METER -> {
                if (player.isShiftKeyDown()) {
                    energyJoules = 0;
                    exportJoules = 0;
                    setChanged();
                    message(player, "message.kilovolt.meter.reset");
                } else {
                    player.displayClientMessage(exportJoules > 0
                            ? Component.translatable("message.kilovolt.meter.reading_export",
                                    Units.energy(energyJoules), Units.energy(exportJoules))
                            : Component.translatable("message.kilovolt.meter.reading", Units.energy(energyJoules)),
                            true);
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
        if (closed && isLocked()) {
            return; // locked out: nothing closes it
        }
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

    /**
     * Operated by SCADA (see {@link io.github.grumpydrago.kilovolt.api.Scada}): the motor switches it as a
     * person would, clearing a trip or a load-shed. The caller checks lockout and sync.
     */
    public void remoteSwitch(boolean close) {
        if (close) {
            tripped = false;
            protection.reset();
        }
        shed = false;
        relayTicks = 0;
        setClosed(close);
        click();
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

    /** Energy imported through the meter (line side to load side), J. */
    public double energyJoules() {
        return energyJoules;
    }

    /** Energy exported back through the meter (load side to line side), J. */
    public double exportJoules() {
        return exportJoules;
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
        if (polePhase != null) {
            tag.putByte("polePhase", (byte) polePhase.ordinal());
        }
        tag.putBoolean("closed", closed);
        tag.putBoolean("tripped", tripped);
        tag.putBoolean("blown", blown);
        tag.putDouble("progress", protection.progress());
        tag.putDouble("energy", energyJoules);
        tag.putDouble("export", exportJoules);
        tag.putDouble("setpoint", setpointHz);
        tag.putBoolean("shed", shed);
        if (recloseShot > 0) {
            tag.putInt("recloseShot", recloseShot);
        }
        if (recloseAt >= 0 && level != null) {
            tag.putLong("recloseIn", Math.max(0, recloseAt - level.getGameTime()));
        }
        if (lockOwner != null) {
            tag.putUUID("lockOwner", lockOwner);
            tag.putString("lockName", lockName);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        spec = ProtectionSpec.fromTag(tag.getCompound("spec"), spec);
        polePhase = tag.contains("polePhase")
                ? Phase.SINGLE[Math.floorMod(tag.getByte("polePhase"), 3)] : null;
        if (tag.contains("closed")) {
            closed = tag.getBoolean("closed");
        }
        tripped = tag.getBoolean("tripped");
        blown = tag.getBoolean("blown");
        protection.setProgress(tag.getDouble("progress"));
        energyJoules = tag.getDouble("energy");
        exportJoules = tag.getDouble("export");
        if (tag.contains("setpoint")) {
            setpointHz = tag.getDouble("setpoint");
        }
        shed = tag.getBoolean("shed");
        recloseShot = tag.getInt("recloseShot");
        // Game time isn't known yet while loading: count the remaining dead time from the first tick.
        recloseAt = tag.contains("recloseIn") ? tag.getLong("recloseIn") - RELOAD_MARK : -1;
        lockOwner = tag.hasUUID("lockOwner") ? tag.getUUID("lockOwner") : null;
        lockName = tag.getString("lockName");
    }

    /** Readout data (server side), see {@code Readings}. */
    public CompoundTag snapshot(@Nullable GridManager grid) {
        CompoundTag t = new CompoundTag();
        t.putByte("type", (byte) type().ordinal());
        t.putBoolean("closed", closed);
        t.putBoolean("tripped", tripped);
        t.putBoolean("blown", blown);
        t.putDouble("amps", lastAmps);
        if (type() == InlineDeviceBlock.Type.RECLOSER) {
            t.putInt("shot", recloseShot);
            t.putDouble("reclose", secondsToReclose());
            t.putBoolean("lockout", isLockedOut());
        }
        if (type().protective) {
            t.put("spec", spec.toTag());
            if (singlePole()) {
                t.putByte("phase", (byte) polePhase().ordinal());
            }
            t.putDouble("progress", protection.progress());
        }
        if (grid != null) {
            t.putDouble("vin", grid.nodeVolts(lineKey()));
            t.putDouble("vout", grid.nodeVolts(loadKey()));
            t.putBoolean("live", grid.isEnergised(lineKey()));
            t.putDouble("vmax", voltageClass().maxVolts());
            if (type().protective) {
                t.putDouble("cableAmps", grid.fedConductorAmps(loadKey()));
            }
            t.putDouble("hz", grid.frequency(lineKey()));
        }
        if (isLocked()) {
            t.putString("lock", lockName);
        }
        if (type() == InlineDeviceBlock.Type.FREQUENCY_RELAY) {
            t.putDouble("setpoint", setpointHz);
            t.putBoolean("shed", shed);
        }
        if (type() == InlineDeviceBlock.Type.METER) {
            t.putDouble("energy", energyJoules);
            t.putDouble("export", exportJoules);
            t.putDouble("watts", grid == null ? 0 : grid.branchFlow(branchId) * grid.nodeVolts(loadKey()));
        }
        return t;
    }
}

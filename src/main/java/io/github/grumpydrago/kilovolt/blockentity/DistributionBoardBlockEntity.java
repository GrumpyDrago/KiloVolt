package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.api.event.ProtectionOperatedEvent;
import io.github.grumpydrago.kilovolt.block.DistributionBoardBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.block.WayState;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.ProtectionSpec;
import io.github.grumpydrago.kilovolt.sim.Phase;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.sim.protection.ProtectionState;
import io.github.grumpydrago.kilovolt.grid.Units;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * A board's supply bus (block node, back face only) plus one {@link ElectricalNode.Kind#BOARD_WAY} node per
 * fitted MCB, each joined to the bus by a switch the MCB protects.
 */
public class DistributionBoardBlockEntity extends ElectricalBlockEntity implements ServerTicking {
    private static final double TICK_SECONDS = 0.05;

    private static final class Way {
        @Nullable ProtectionSpec spec;
        /** The phase a single-pole MCB here is on (the busbar it clips to); ignored for a three-pole one. */
        Phase phase;
        boolean closed;
        boolean tripped;
        final ProtectionState protection = new ProtectionState();
        long branchId = -1;
        double amps;

        WayState state() {
            if (spec == null) {
                return WayState.EMPTY;
            }
            return closed ? WayState.ON : tripped ? WayState.TRIPPED : WayState.OFF;
        }
    }

    private final Way[] ways = new Way[DistributionBoardBlock.WAYS];

    public DistributionBoardBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.DISTRIBUTION_BOARD.get(), pos, state);
        for (int i = 0; i < ways.length; i++) {
            ways[i] = new Way();
            ways[i].phase = defaultPhase(i);
        }
    }

    private Direction front() {
        return getBlockState().getValue(DistributionBoardBlock.FACING);
    }

    public NodeKey busKey() {
        return NodeKey.block(worldPosition);
    }

    public NodeKey wayKey(int way) {
        return NodeKey.slot(worldPosition, way);
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.terminal(ElectricalNode.face(front().getOpposite()));
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.DEVICE;
    }

    @Override
    protected void joinGrid(GridManager grid) {
        grid.register(busKey(), describe());
        int outFaces = ElectricalNode.allExcept(front().getOpposite());
        for (int i = 0; i < ways.length; i++) {
            Way way = ways[i];
            if (way.spec != null) {
                grid.register(wayKey(i), ElectricalNode.boardWay(i, outFaces));
                // Back from an unloaded chunk: take over what the grid's guard saw meanwhile.
                io.github.grumpydrago.kilovolt.grid.DormantGuards.Outcome away = grid.guards().take(wayKey(i));
                if (away != null) {
                    way.protection.setProgress(away.progress());
                    if (away.tripped() && way.closed) {
                        way.closed = false;
                        way.tripped = true;
                        syncAfterLoad = true;
                    }
                }
                way.branchId = grid.addSwitch(busKey(), wayKey(i), way.closed, way.spec.phaseMask(way.phase));
            }
        }
    }

    /** A way tripped while unloaded: the block state is put right on the first tick (not during loading). */
    private boolean syncAfterLoad;

    @Override
    protected void leaveGrid(GridManager grid) {
        if (grid.isSuspending()) {
            // The chunk is unloading but the ways stay in the grid: the grid watches them in our place.
            for (int i = 0; i < ways.length; i++) {
                Way way = ways[i];
                if (way.spec != null && way.closed && way.branchId >= 0) {
                    grid.guards().watch(busKey(), wayKey(i), way.spec, way.protection.progress(), null);
                }
            }
        }
        grid.unregister(busKey());
        for (int i = 0; i < ways.length; i++) {
            grid.unregister(wayKey(i));
            ways[i].branchId = -1;
        }
    }

    private void rejoin() {
        if (level instanceof ServerLevel server) {
            GridManager grid = GridManager.get(server);
            leaveGrid(grid);
            joinGrid(grid);
        }
    }

    // ---- behaviour --------------------------------------------------------------------------

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        if (syncAfterLoad) {
            syncAfterLoad = false;
            setChanged();
            syncState();
        }
        for (Way way : ways) {
            if (way.spec == null) {
                continue;
            }
            way.amps = way.closed ? grid.branchAmps(way.branchId) : 0;
            if (way.protection.update(way.spec.curve(), way.amps, way.spec.amps(), TICK_SECONDS) && way.closed) {
                trip(level, way, ProtectionOperatedEvent.Cause.OVERCURRENT);
            }
        }
    }

    private void trip(ServerLevel level, Way way, ProtectionOperatedEvent.Cause cause) {
        double amps = way.amps;
        way.closed = false;
        way.tripped = true;
        GridManager.get(level).setSwitch(way.branchId, false);
        level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 1f, 0.6f);
        syncState();
        NeoForge.EVENT_BUS.post(new ProtectionOperatedEvent(level, worldPosition, "board_way", cause, amps));
    }

    /** A lightning surge flashed over the board: every closed MCB trips. */
    public void surgeTrip() {
        if (level instanceof ServerLevel server) {
            for (Way way : ways) {
                if (way.spec != null && way.closed) {
                    trip(server, way, ProtectionOperatedEvent.Cause.SURGE);
                }
            }
        }
    }

    /**
     * Why a way can't be switched on now, or {@code null} if it can: as with a breaker, closing between two live
     * islands that are out of step is refused.
     */
    public @Nullable Component wayBlocker(int way) {
        if (!(level instanceof ServerLevel server) || ways[way].spec == null || ways[way].closed) {
            return null;
        }
        GridManager grid = GridManager.get(server);
        double fa = grid.frequency(busKey());
        double fb = grid.frequency(wayKey(way));
        if (fa <= 0 || fb <= 0 || grid.sameIsland(busKey(), wayKey(way))) {
            return null;
        }
        double dv = Math.abs(grid.nodeVolts(busKey()) - grid.nodeVolts(wayKey(way))) / ElectricalNode.LV_VOLTS;
        if (Math.abs(fa - fb) <= InlineDeviceBlockEntity.SYNC_HZ && dv <= InlineDeviceBlockEntity.SYNC_VOLTS) {
            return null;
        }
        return Component.translatable("message.kilovolt.device.sync_fail", Units.hertz(fa), Units.hertz(fb),
                Units.percent(dv)).withStyle(ChatFormatting.RED);
    }

    /** Single-pole ways take the phases in turn, as a real board's busbar does: way 1 L1, way 2 L2... */
    public static Phase defaultPhase(int way) {
        return Phase.SINGLE[way % 3];
    }

    /** The phase of the single-pole MCB in {@code way}, or null if it holds none (empty, or three-pole). */
    public @Nullable Phase wayPhase(int way) {
        Way w = ways[way];
        return w.spec != null && w.spec.singlePole() ? w.phase : null;
    }

    /**
     * Moves the single-pole MCB in {@code way} to the next phase (multimeter). @return its new phase, or null if
     * the way holds no single-pole MCB
     */
    public @Nullable Phase cycleWayPhase(int way) {
        if (wayPhase(way) == null) {
            return null;
        }
        Way w = ways[way];
        w.phase = w.phase.next();
        setChanged();
        rejoin();
        return w.phase;
    }

    /** Fits an MCB into an empty way (switched on). @return true if it was fitted */
    public boolean install(int way, ProtectionSpec spec, @Nullable Player player) {
        Way w = ways[way];
        if (w.spec != null) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.kilovolt.board.occupied", way + 1), true);
            }
            return false;
        }
        w.spec = spec;
        w.closed = true;
        w.tripped = false;
        w.protection.setProgress(0);
        rejoin();
        syncState();
        click(true);
        if (player != null) {
            player.displayClientMessage(Component.translatable("message.kilovolt.board.installed",
                    spec.label(), way + 1), true);
            if (level instanceof net.minecraft.server.level.ServerLevel server) {
                server.getServer().execute(() -> io.github.grumpydrago.kilovolt.grid.ProtectionCheck
                        .warnAround(server, worldPosition, player));
            }
        }
        return player == null || !player.getAbilities().instabuild;
    }

    /** Toggles (or, sneaking, removes) the MCB in a way; any other face lists the ways. */
    public void interact(int way, Player player) {
        if (way < 0) {
            player.displayClientMessage(Component.translatable("message.kilovolt.board.help"), true);
            return;
        }
        Way w = ways[way];
        if (w.spec == null) {
            player.displayClientMessage(Component.translatable("message.kilovolt.board.empty", way + 1), true);
            return;
        }
        if (player.isShiftKeyDown()) {
            ItemStack item = remove(way);
            if (!player.getInventory().add(item)) {
                player.drop(item, false);
            }
            return;
        }
        if (!switchWay(way, !w.closed, player)) {
            return;
        }
        player.displayClientMessage(Component.translatable(w.closed ? "message.kilovolt.device.on"
                : "message.kilovolt.device.off"), true);
    }

    /** Takes the MCB out of a way. @return it as an item (empty if there was none) */
    public ItemStack remove(int way) {
        Way w = ways[way];
        if (w.spec == null) {
            return ItemStack.EMPTY;
        }
        ItemStack item = breakerItem(w.spec);
        w.spec = null;
        w.closed = false;
        w.tripped = false;
        rejoin();
        syncState();
        return item;
    }

    /** Whether {@code stack} is an MCB a board way takes (not a fuse or an MV relay). */
    public static boolean fits(ItemStack stack) {
        return stack.getItem() instanceof io.github.grumpydrago.kilovolt.item.ProtectionItem item
                && !item.isFuse() && !item.isRelay();
    }

    /** The ways as item slots holding their MCBs, for the board's screen. */
    public net.neoforged.neoforge.items.IItemHandlerModifiable wayItems() {
        return new net.neoforged.neoforge.items.IItemHandlerModifiable() {
            @Override
            public int getSlots() {
                return ways.length;
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                ProtectionSpec spec = ways[slot].spec;
                return spec == null ? ItemStack.EMPTY : breakerItem(spec);
            }

            @Override
            public void setStackInSlot(int slot, ItemStack stack) {
                // Placing onto a fitted way is a swap (the screen hands the old breaker to the player): the old
                // one comes out first, so it isn't both handed over and left in.
                if (ways[slot].spec != null) {
                    remove(slot);
                }
                if (!stack.isEmpty() && fits(stack)) {
                    install(slot, io.github.grumpydrago.kilovolt.item.ProtectionItem.spec(stack), null);
                }
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (stack.isEmpty() || !fits(stack) || ways[slot].spec != null) {
                    return stack;
                }
                if (!simulate) {
                    install(slot, io.github.grumpydrago.kilovolt.item.ProtectionItem.spec(stack), null);
                }
                return stack.copyWithCount(stack.getCount() - 1);
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (amount <= 0 || ways[slot].spec == null) {
                    return ItemStack.EMPTY;
                }
                return simulate ? breakerItem(ways[slot].spec) : remove(slot);
            }

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return fits(stack);
            }
        };
    }

    /**
     * Switches a way for {@code player}, telling them if it's refused (out of step).
     *
     * @return whether it switched
     */
    public boolean switchWay(int way, boolean on, Player player) {
        Component blocker = on ? wayBlocker(way) : null;
        if (blocker != null) {
            player.displayClientMessage(blocker, true);
            if (level != null) {
                level.playSound(null, worldPosition, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.4f, 1.5f);
            }
            return false;
        }
        setWay(way, on);
        return true;
    }

    /** Switches a way on (resetting a trip) or off, without the sync check. */
    public void setWay(int way, boolean on) {
        Way w = ways[way];
        if (w.spec == null) {
            return;
        }
        w.closed = on;
        if (on) {
            w.tripped = false;
            w.protection.reset();
        }
        if (level instanceof ServerLevel server) {
            GridManager.get(server).setSwitch(w.branchId, on);
        }
        syncState();
        click(on);
    }

    public void dropBreakers() {
        for (Way w : ways) {
            if (w.spec != null) {
                Block.popResource(level, worldPosition, breakerItem(w.spec));
                w.spec = null;
            }
        }
    }

    private static ItemStack breakerItem(ProtectionSpec spec) {
        ItemStack item = new ItemStack(KVItems.CIRCUIT_BREAKER.get());
        item.set(KVDataComponents.PROTECTION.get(), spec);
        return item;
    }

    private void click(boolean on) {
        if (level != null) {
            level.playSound(null, worldPosition, on ? SoundEvents.STONE_BUTTON_CLICK_ON
                    : SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.8f, 1.2f);
        }
    }

    /** Mirrors the ways into the block state (for the model) and marks the data dirty. */
    private void syncState() {
        setChanged();
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        BlockState next = state;
        for (int i = 0; i < ways.length; i++) {
            next = next.setValue(DistributionBoardBlock.WAY_STATES.get(i), ways[i].state());
        }
        if (next != state) {
            level.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
        }
    }

    public WayState wayState(int way) {
        return ways[way].state();
    }

    public @Nullable ProtectionSpec waySpec(int way) {
        return ways[way].spec;
    }

    public double wayAmps(int way) {
        return ways[way].amps;
    }

    // ---- persistence ------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (Way w : ways) {
            CompoundTag t = new CompoundTag();
            if (w.spec != null) {
                t.put("spec", w.spec.toTag());
                t.putByte("phase", (byte) w.phase.ordinal());
                t.putBoolean("closed", w.closed);
                t.putBoolean("tripped", w.tripped);
                t.putDouble("progress", w.protection.progress());
            }
            list.add(t);
        }
        tag.put("ways", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ListTag list = tag.getList("ways", Tag.TAG_COMPOUND);
        for (int i = 0; i < ways.length && i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            Way w = ways[i];
            w.spec = t.contains("spec") ? ProtectionSpec.fromTag(t.getCompound("spec"), ProtectionSpec.DEFAULT_MCB) : null;
            w.phase = t.contains("phase")
                    ? Phase.SINGLE[Math.floorMod(t.getByte("phase"), 3)]
                    : defaultPhase(i);
            w.closed = t.getBoolean("closed");
            w.tripped = t.getBoolean("tripped");
            w.protection.setProgress(t.getDouble("progress"));
        }
    }

    /** Readout data (server side), see {@code Readings}. */
    public CompoundTag snapshot(@Nullable GridManager grid) {
        CompoundTag tag = new CompoundTag();
        if (grid != null) {
            tag.putDouble("bus", grid.nodeVolts(busKey()));
            tag.putBoolean("live", grid.isEnergised(busKey()));
        }
        ListTag list = new ListTag();
        for (int i = 0; i < ways.length; i++) {
            Way w = ways[i];
            CompoundTag t = new CompoundTag();
            t.putByte("state", (byte) w.state().ordinal());
            if (w.spec != null) {
                t.put("spec", w.spec.toTag());
                if (w.spec.singlePole()) {
                    t.putByte("phase", (byte) w.phase.ordinal());
                }
                t.putDouble("amps", w.amps);
                t.putDouble("progress", w.protection.progress());
                if (grid != null) {
                    t.putDouble("cableAmps", grid.fedConductorAmps(wayKey(i)));
                }
            }
            list.add(t);
        }
        tag.put("ways", list);
        return tag;
    }
}

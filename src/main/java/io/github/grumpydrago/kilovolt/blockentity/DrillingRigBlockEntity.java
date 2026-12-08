package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.KiloVoltConfig;
import io.github.grumpydrago.kilovolt.block.DrillingRigBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.item.DrillBitItem;
import io.github.grumpydrago.kilovolt.item.UpgradeItem;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.MotorStart;
import io.github.grumpydrago.kilovolt.sim.Phase;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The drilling rig: a three-phase motor load that cuts out the ground under it, a square {@link #size} blocks a
 * side, one layer at a time from just below the rig down to the bottom of the world. Each block takes energy in
 * proportion to its hardness ({@link #joulesFor}), so a weak supply only slows it; the motor starts direct on line
 * (inrush, see {@link MotorStart}) unless a soft starter is fitted.
 *
 * <ul>
 *   <li><b>Quarry</b> mode takes everything out; <b>ore</b> mode bores through rock (a fraction of the energy,
 *       leaving it in place) and takes out only ores ({@code c:ores}).</li>
 *   <li>It leaves liquids, unbreakable blocks and blocks with contents (chests, spawners...) alone, and skips what
 *       its bit can't cut (a steel bit cuts what an iron pickaxe does).</li>
 *   <li>Spoil collects in its 18-slot hopper and goes out to any container or pipe beside or above it; when that is
 *       full it waits. Every block cut wears the bit; a worn-out bit is used up.</li>
 *   <li>A redstone signal stops it. Claim and protection mods can refuse it a block (it asks as a fake player).</li>
 * </ul>
 */
public class DrillingRigBlockEntity extends ElectricalBlockEntity implements ServerTicking, ComparatorSource {
    public static final double RATED_WATTS = 15_000;
    public static final double POWER_FACTOR = 0.82;
    public static final double INRUSH_MULTIPLE = 6;
    /** Energy to cut a block: a fixed part (lifting and moving the spoil) plus a part per point of hardness. */
    public static final double BASE_JOULES = 4_000;
    public static final double JOULES_PER_HARDNESS = 12_000;
    /** Ore mode: boring through rock it leaves in place costs this fraction of cutting it out. */
    public static final double BORE_FRACTION = 0.15;
    /** Positions looked at per tick while searching for the next block. */
    static final int SCAN_PER_TICK = 128;

    public static final int BIT = 0;
    public static final int UPGRADE_0 = 1;
    public static final int UPGRADES = 2;
    public static final int BUFFER_0 = 3;
    public static final int BUFFER = 18;
    public static final int SLOTS = BUFFER_0 + BUFFER;

    public enum Mode { QUARRY, ORE }

    public enum Status { DRILLING, NO_POWER, NO_BIT, STOPPED, OUTPUT_FULL, FINISHED }

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot == BIT) {
                return stack.getItem() instanceof DrillBitItem;
            }
            if (slot < BUFFER_0) {
                UpgradeItem.Kind k = UpgradeItem.kindOf(stack);
                return k != null && k != UpgradeItem.Kind.YIELD;
            }
            return true;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot < BUFFER_0 ? 1 : 64;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    /** What hoppers and pipes see: bits go in, spoil comes out. */
    private final IItemHandler io = new IItemHandler() {
        @Override
        public int getSlots() {
            return SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot == BIT ? items.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot >= BUFFER_0 ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == BIT && items.isItemValid(slot, stack);
        }
    };

    private int size = 5;
    private Mode mode = Mode.QUARRY;
    /** The layer being worked and the next position in it (index into the square). */
    private int layerY = Integer.MIN_VALUE;
    private int index;
    private boolean finished;
    private @Nullable BlockPos target;
    private boolean targetRemove;
    private double energy;
    private double need;
    private int mined;
    private double drawn;
    private Status status = Status.NO_BIT;
    private final MotorStart motor = new MotorStart();
    private @Nullable FakePlayer fakePlayer;

    public DrillingRigBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.DRILLING_RIG.get(), pos, state);
    }

    public ItemStackHandler items() {
        return items;
    }

    public IItemHandler io() {
        return io;
    }

    public int size() {
        return size;
    }

    public Mode mode() {
        return mode;
    }

    public Status status() {
        return status;
    }

    public int mined() {
        return mined;
    }

    /** The layer being drilled (y), for the screen and the drill string. */
    public int depth() {
        return layerY == Integer.MIN_VALUE ? worldPosition.getY() - 1 : layerY;
    }

    public double progress() {
        return target == null || need <= 0 ? 0 : Math.min(1, energy / need);
    }

    public double drawnWatts() {
        return drawn;
    }

    // ---- upgrades ---------------------------------------------------------------------------

    private int count(UpgradeItem.Kind kind) {
        int n = 0;
        for (int i = UPGRADE_0; i < UPGRADE_0 + UPGRADES; i++) {
            if (UpgradeItem.kindOf(items.getStackInSlot(i)) == kind) {
                n++;
            }
        }
        return n;
    }

    public double ratedWatts() {
        double w = RATED_WATTS;
        for (UpgradeItem.Kind k : UpgradeItem.Kind.values()) {
            w *= Math.pow(k.power, count(k));
        }
        return w;
    }

    private double energyFactor() {
        double f = 1;
        for (UpgradeItem.Kind k : new UpgradeItem.Kind[] {UpgradeItem.Kind.SPEED, UpgradeItem.Kind.EFFICIENCY}) {
            f *= Math.pow(k.energy, count(k));
        }
        ItemStack bit = items.getStackInSlot(BIT);
        return bit.getItem() instanceof DrillBitItem b ? f * b.grade().energyFactor : f;
    }

    public double powerFactor() {
        return count(UpgradeItem.Kind.POWER_FACTOR) > 0 ? UpgradeItem.CORRECTED_POWER_FACTOR : POWER_FACTOR;
    }

    private double inrush() {
        return count(UpgradeItem.Kind.SOFT_STARTER) > 0 ? UpgradeItem.SOFT_START_MULTIPLE : INRUSH_MULTIPLE;
    }

    // ---- settings (from the screen) ---------------------------------------------------------

    /** Changes the square's side by {@code step} (±2) and starts again from the top. */
    public void resize(int step) {
        int max = KiloVoltConfig.DRILL_MAX_SIZE.get() | 1;
        int next = Math.max(1, Math.min(max, size + step));
        if (next != size) {
            size = next;
            restart();
        }
    }

    public void toggleMode() {
        mode = mode == Mode.QUARRY ? Mode.ORE : Mode.QUARRY;
        restart();
    }

    /** Back to the top layer (anything left there, or new, gets drilled again). */
    public void restart() {
        layerY = Integer.MIN_VALUE;
        index = 0;
        finished = false;
        target = null;
        energy = 0;
        setChanged();
        sync();
    }

    // ---- electrical -------------------------------------------------------------------------

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.load(ElectricalNode.Kind.LOAD, 0, ElectricalNode.LV_VOLTS, Phase.THREE, POWER_FACTOR);
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.HEATER;
    }

    // ---- work -------------------------------------------------------------------------------

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        GridManager.NodeKey key = GridManager.NodeKey.block(worldPosition);
        drawn = grid.servedWatts(key);
        double rated = ratedWatts();
        status = decide(level);
        boolean running = status == Status.DRILLING || status == Status.NO_POWER;
        motor.tick(running, drawn / rated);
        grid.setDemand(key, running ? rated * motor.factor(inrush()) : 0, powerFactor());
        if (running) {
            status = drawn > 0.1 * rated ? Status.DRILLING : Status.NO_POWER;
            energy += Math.min(drawn, rated) * 0.05;
            work(level);
        }
        boolean active = status == Status.DRILLING;
        BlockState state = getBlockState();
        if (state.getValue(DrillingRigBlock.ACTIVE) != active) {
            level.setBlock(worldPosition, state.setValue(DrillingRigBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
        if (level.getGameTime() % 10 == 0) {
            pushSpoil(level);
        }
    }

    private Status decide(ServerLevel level) {
        if (!(items.getStackInSlot(BIT).getItem() instanceof DrillBitItem)) {
            return Status.NO_BIT;
        }
        if (finished) {
            return Status.FINISHED;
        }
        if (level.hasNeighborSignal(worldPosition)) {
            return Status.STOPPED;
        }
        if (bufferFull()) {
            return Status.OUTPUT_FULL;
        }
        return Status.DRILLING;
    }

    private boolean bufferFull() {
        for (int i = BUFFER_0; i < SLOTS; i++) {
            ItemStack s = items.getStackInSlot(i);
            if (s.isEmpty() || s.getCount() < s.getMaxStackSize()) {
                return false;
            }
        }
        return true;
    }

    /** Finds the next block, and cuts it once enough energy has gone in. */
    private void work(ServerLevel level) {
        if (target == null && !findNext(level)) {
            return;
        }
        BlockState state = level.getBlockState(target);
        if (!cuttable(level, target, state)) {
            target = null; // changed under us (someone mined it, water flowed in...)
            return;
        }
        if (energy < need) {
            return;
        }
        if (targetRemove && !cut(level, target, state)) {
            target = null;
            return;
        }
        energy -= need;
        energy = Math.min(energy, RATED_WATTS); // no banking a big store of energy while waiting
        target = null;
        ItemStack bit = items.getStackInSlot(BIT);
        if (!DrillBitItem.wearOne(bit)) {
            items.setStackInSlot(BIT, ItemStack.EMPTY);
            level.playSound(null, worldPosition, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 1f, 0.8f);
        } else {
            items.setStackInSlot(BIT, bit); // tell the handler it changed
        }
        setChanged();
    }

    /** Moves the cursor to the next block to cut or bore. @return whether there is one */
    private boolean findNext(ServerLevel level) {
        int half = size / 2;
        int area = size * size;
        int bottom = level.getMinBuildHeight();
        if (layerY == Integer.MIN_VALUE) {
            layerY = worldPosition.getY() - 1;
            index = 0;
        }
        ItemStack tool = ((DrillBitItem) items.getStackInSlot(BIT).getItem()).grade().tool();
        for (int n = 0; n < SCAN_PER_TICK; n++) {
            if (index >= area) {
                index = 0;
                layerY--;
                sync();
                setChanged();
            }
            if (layerY < bottom) {
                finished = true;
                layerY = bottom;
                setChanged();
                sync();
                return false;
            }
            // Serpentine rows, so the head moves to the next cell rather than back across.
            int row = index / size;
            int col = index % size;
            if ((row & 1) == 1) {
                col = size - 1 - col;
            }
            BlockPos p = new BlockPos(worldPosition.getX() - half + col, layerY, worldPosition.getZ() - half + row);
            index++;
            if (!level.isLoaded(p)) {
                continue;
            }
            BlockState state = level.getBlockState(p);
            if (!cuttable(level, p, state)) {
                continue;
            }
            if (state.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(state)) {
                continue; // too hard for this bit
            }
            boolean ore = state.is(Tags.Blocks.ORES);
            targetRemove = mode == Mode.QUARRY || ore;
            double j = joulesFor(state.getDestroySpeed(level, p)) * energyFactor();
            need = targetRemove ? j : j * BORE_FRACTION;
            target = p;
            return true;
        }
        return false;
    }

    /** Energy to cut a block of hardness {@code hardness} with a steel bit and no upgrades, J. */
    public static double joulesFor(float hardness) {
        return BASE_JOULES + JOULES_PER_HARDNESS * Math.max(0, hardness);
    }

    private static boolean cuttable(ServerLevel level, BlockPos p, BlockState state) {
        return !state.isAir() && !state.canBeReplaced() && state.getFluidState().isEmpty()
                && state.getDestroySpeed(level, p) >= 0 && !state.hasBlockEntity();
    }

    /** Cuts the block out into the hopper. @return false if it can't (refused, or the spoil won't fit) */
    private boolean cut(ServerLevel level, BlockPos p, BlockState state) {
        ItemStack tool = ((DrillBitItem) items.getStackInSlot(BIT).getItem()).grade().tool();
        FakePlayer player = player(level);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);
        BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(level, p, state, player);
        if (NeoForge.EVENT_BUS.post(event).isCanceled()) {
            return false;
        }
        List<ItemStack> drops = Block.getDrops(state, level, p, null, player, tool);
        for (ItemStack d : drops) {
            if (!ItemHandlerHelper.insertItemStacked(buffer(), d.copy(), true).isEmpty()) {
                return false;
            }
        }
        level.levelEvent(2001, p, Block.getId(state));
        level.removeBlock(p, false);
        for (ItemStack d : drops) {
            ItemHandlerHelper.insertItemStacked(buffer(), d, false);
        }
        mined++;
        return true;
    }

    private FakePlayer player(ServerLevel level) {
        if (fakePlayer == null || fakePlayer.level() != level) {
            fakePlayer = FakePlayerFactory.getMinecraft(level);
        }
        return fakePlayer;
    }

    /** The spoil slots on their own. */
    private IItemHandler buffer() {
        return new net.neoforged.neoforge.items.wrapper.RangedWrapper(items, BUFFER_0, SLOTS);
    }

    /** Offers the spoil to any container or pipe above or beside the rig. */
    private void pushSpoil(ServerLevel level) {
        for (Direction d : new Direction[] {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST,
                Direction.WEST}) {
            IItemHandler target = level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition.relative(d),
                    d.getOpposite());
            if (target == null) {
                continue;
            }
            for (int i = BUFFER_0; i < SLOTS; i++) {
                ItemStack s = items.getStackInSlot(i);
                if (s.isEmpty()) {
                    continue;
                }
                ItemStack rest = ItemHandlerHelper.insertItemStacked(target, s.copy(), false);
                if (rest.getCount() != s.getCount()) {
                    items.setStackInSlot(i, rest);
                }
            }
        }
    }

    // ---- readouts ---------------------------------------------------------------------------

    private final ComparatorSource.Tracker comparator = new ComparatorSource.Tracker();

    @Override
    public ComparatorSource.Tracker comparatorTracker() {
        return comparator;
    }

    /** How full the spoil hopper is. */
    @Override
    public int comparatorSignal() {
        int filled = 0;
        for (int i = BUFFER_0; i < SLOTS; i++) {
            ItemStack s = items.getStackInSlot(i);
            filled += s.isEmpty() ? 0 : s.getCount() * 64 / s.getMaxStackSize();
        }
        return ComparatorSource.fraction(filled / (64.0 * BUFFER));
    }

    public Component statusMessage() {
        Component name = Component.translatable(getBlockState().getBlock().getDescriptionId());
        Component s = Component.translatable("gui.kilovolt.drilling_rig.status." + status.name().toLowerCase(Locale.ROOT));
        if (status != Status.DRILLING) {
            s = s.copy().withStyle(ChatFormatting.GOLD);
        }
        return name.copy().append(": ").append(s).append(" ").append(Component.translatable(
                "message.kilovolt.drilling_rig.info", depth(), mined, Units.watts(drawn), Units.watts(ratedWatts())));
    }

    public CompoundTag snapshot() {
        CompoundTag t = new CompoundTag();
        t.putString("status", status.name());
        t.putInt("depth", depth());
        t.putInt("mined", mined);
        return t;
    }

    // ---- saving and sync --------------------------------------------------------------------

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        t.putInt("depth", depth());
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Client: the depth the drill string reaches. */
    private int clientDepth = Integer.MIN_VALUE;

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        clientDepth = tag.getInt("depth");
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt,
                             HolderLookup.Provider registries) {
        clientDepth = pkt.getTag().getInt("depth");
    }

    /** Client side: y of the layer the drill string reaches down to. */
    public int clientDepth() {
        return clientDepth == Integer.MIN_VALUE ? worldPosition.getY() - 1 : clientDepth;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putInt("size", size);
        tag.putString("mode", mode.name());
        tag.putInt("layer", layerY);
        tag.putInt("index", index);
        tag.putBoolean("finished", finished);
        tag.putInt("mined", mined);
        tag.putDouble("energy", energy);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        size = Math.max(1, tag.getInt("size") | 1);
        try {
            mode = Mode.valueOf(tag.getString("mode"));
        } catch (IllegalArgumentException e) {
            mode = Mode.QUARRY;
        }
        layerY = tag.contains("layer") ? tag.getInt("layer") : Integer.MIN_VALUE;
        index = tag.getInt("index");
        finished = tag.getBoolean("finished");
        mined = tag.getInt("mined");
        energy = tag.getDouble("energy");
    }
}

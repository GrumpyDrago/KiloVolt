package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.MachineBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.sim.Phase;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.item.UpgradeItem;
import io.github.grumpydrago.kilovolt.menu.MachineMenu;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import io.github.grumpydrago.kilovolt.recipe.MachineInput;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.sim.MotorStart;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * An electric machine (see {@link ElectricRecipe.Machine}): a load at its supply voltage (230 V, or 11 kV for the
 * big ones) that draws its rated power while it has something to make, and makes it once the recipe's energy has
 * gone in. Short supply only slows it down. Two input slots, an output and a byproduct slot; machines that use
 * fluids have an input tank (filled by pipes, buckets or a pump) and an output tank, which pushes into any fluid
 * handler next to it and can be emptied with a bucket. Two upgrade slots (see {@link UpgradeItem}); motor-driven
 * machines draw a starting current several times their rating for a moment (see {@link MotorStart}).
 */
public class ElectricMachineBlockEntity extends ElectricalBlockEntity implements ServerTicking, ComparatorSource,
        MachineHost {
    /** Output fluid pushed into each neighbour per tick, mB. */
    static final int PUSH_MB = 250;

    private final ElectricRecipe.Machine machine;
    private ItemStackHandler items = newItems();
    /** What hoppers and pipes see: insert into the inputs (recipe items only), extract from the outputs. */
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
            return slot < INPUTS && accepts(slot, stack) ? items.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot >= OUTPUT ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot < INPUTS && accepts(slot, stack);
        }
    };
    private final @Nullable FluidTank inputTank;
    private final @Nullable FluidTank outputTank;
    /** Pipes, pumps and buckets: fill the input tank, drain the output tank. */
    private final IFluidHandler fluids;

    private @Nullable RecipeHolder<ElectricRecipe> recipe;
    private boolean dirty = true;
    private double progress; // joules in
    private double drawn; // watts last tick
    private @Nullable FluidStack wanted; // fluid the loaded items need but the tank lacks
    private ItemStackHandler upgrades = newUpgrades();
    private final MotorStart motor = new MotorStart();
    /** {@link #energyFactor()} when the progress was last scaled to it. */
    private double lastEnergyFactor = 1;
    private static final UpgradeItem.Kind[] KINDS = UpgradeItem.Kind.values();
    /**
     * Upgrades fitted, per kind, and the game tick they were counted at: the tick asks for them several times, so
     * they are counted once a tick (and again after any change).
     */
    private final int[] upgradeCounts = new int[KINDS.length];
    private long upgradeCountsAt = Long.MIN_VALUE;

    public ElectricMachineBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.ELECTRIC_MACHINE.get(), pos, state);
        machine = state.getBlock() instanceof MachineBlock m ? m.machine() : ElectricRecipe.Machine.ARC_FURNACE;
        inputTank = machine.inputTank > 0 ? new FluidTank(machine.inputTank, this::fluidUsed) {
            @Override
            protected void onContentsChanged() {
                dirty = true;
                setChanged();
            }
        } : null;
        outputTank = machine.outputTank > 0 ? new FluidTank(machine.outputTank) {
            @Override
            protected void onContentsChanged() {
                dirty = true;
                setChanged();
            }
        } : null;
        fluids = new MachineFluids(inputTank, outputTank);
    }

    private ItemStackHandler newItems() {
        return new ItemStackHandler(SLOTS) {
            @Override
            protected void onContentsChanged(int slot) {
                dirty = true;
                setChanged();
            }
        };
    }

    private ItemStackHandler newUpgrades() {
        return new ItemStackHandler(UPGRADE_SLOTS) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.getItem() instanceof UpgradeItem u && u.fits(machine, level);
            }

            @Override
            protected void onContentsChanged(int slot) {
                upgradeCountsAt = Long.MIN_VALUE;
                upgradesChanged();
                setChanged();
            }
        };
    }

    /**
     * Keeps the item's progress as a fraction when the energy per item changes (upgrades swapped, or the speed
     * upgrades coming into or out of use with the supply), so the change gains or loses nothing mid-item.
     */
    private void upgradesChanged() {
        double factor = energyFactor();
        if (factor != lastEnergyFactor) {
            progress *= factor / lastEnergyFactor;
            lastEnergyFactor = factor;
        }
    }

    /** A single-phase machine that speed upgrades can take past the single-phase limit can be wired to 3φ. */
    @Override
    protected boolean takesThreePhase() {
        return machine.canNeedThreePhase();
    }

    /**
     * On a three-phase supply: a three-phase machine, or one the player wired to all three phases (multimeter,
     * sneak-use). Always true where the world doesn't model phases.
     */
    public boolean onThreePhase() {
        if (machine.threePhase() || !(level instanceof ServerLevel server)) {
            return true;
        }
        GridManager grid = GridManager.get(server);
        return !grid.threePhase() || grid.loadPhase(GridManager.NodeKey.block(worldPosition)) == Phase.THREE;
    }

    /**
     * Whether the fitted upgrades would take the machine past the single-phase limit
     * ({@link ElectricRecipe#THREE_PHASE_ABOVE_WATTS}) while it is on one phase: then the upgrades that raise its
     * power (speed) do nothing until it is wired to all three.
     */
    @Override
    public boolean needsThreePhase() {
        return watts(true) > ElectricRecipe.THREE_PHASE_ABOVE_WATTS && !onThreePhase();
    }

    @Override
    public ItemStackHandler upgrades() {
        return upgrades;
    }

    /** How many of this kind are fitted. */
    public int count(UpgradeItem.Kind kind) {
        long now = level == null ? Long.MIN_VALUE : level.getGameTime();
        if (now != upgradeCountsAt || now == Long.MIN_VALUE) {
            java.util.Arrays.fill(upgradeCounts, 0);
            for (int i = 0; i < upgrades.getSlots(); i++) {
                UpgradeItem.Kind k = UpgradeItem.kindOf(upgrades.getStackInSlot(i));
                if (k != null) {
                    upgradeCounts[k.ordinal()]++;
                }
            }
            upgradeCountsAt = now;
        }
        return upgradeCounts[kind.ordinal()];
    }

    /**
     * Running power with the upgrades that are working, W: all of them, unless the supply is single-phase and they
     * would take it past the limit (see {@link #needsThreePhase()}).
     */
    @Override
    public double ratedWatts() {
        return watts(!needsThreePhase());
    }

    /** Running power with every upgrade counted ({@code all}), or without those that raise the power. */
    private double watts(boolean all) {
        double w = machine.ratedWatts;
        for (UpgradeItem.Kind k : KINDS) {
            int n = count(k);
            if (n > 0 && (all || k.power <= 1)) {
                w *= Math.pow(k.power, n);
            }
        }
        return w;
    }

    /** Energy per item as a multiple of the recipe's, with the upgrades that are working. */
    public double energyFactor() {
        return energyFactor(!needsThreePhase());
    }

    private double energyFactor(boolean all) {
        double f = 1;
        for (UpgradeItem.Kind k : KINDS) {
            int n = count(k);
            if (n > 0 && (all || k.power <= 1)) {
                f *= Math.pow(k.energy, n);
            }
        }
        return f;
    }

    /** Lagging power factor: the machine's own, or 0.95 with a correction upgrade. */
    public double powerFactor() {
        double pf = machine.powerFactor();
        return count(UpgradeItem.Kind.POWER_FACTOR) > 0 ? Math.max(pf, UpgradeItem.CORRECTED_POWER_FACTOR) : pf;
    }

    /** Starting current as a multiple of the running current, with a soft starter if one is fitted. */
    public double inrushMultiple() {
        double k = machine.inrushMultiple();
        return count(UpgradeItem.Kind.SOFT_STARTER) > 0 ? Math.min(k, UpgradeItem.SOFT_START_MULTIPLE) : k;
    }

    /** Energy one item of the current recipe takes, J. */
    private double joules(ElectricRecipe r) {
        return r.joules() * energyFactor();
    }

    /** Puts an upgrade in a free slot. @return whether it went in */
    public boolean fitUpgrade(ItemStack stack) {
        for (int i = 0; i < upgrades.getSlots(); i++) {
            if (upgrades.getStackInSlot(i).isEmpty() && upgrades.isItemValid(i, stack)) {
                upgrades.setStackInSlot(i, stack.copyWithCount(1));
                return true;
            }
        }
        return false;
    }

    @Override
    public ElectricRecipe.Machine machine() {
        return machine;
    }

    @Override
    public ItemStackHandler items() {
        return items;
    }

    public IItemHandler io() {
        return io;
    }

    @Override
    public @Nullable FluidTank inputTank() {
        return inputTank;
    }

    @Override
    public @Nullable FluidTank outputTank() {
        return outputTank;
    }

    /** The fluid capability (null for machines without tanks). */
    public @Nullable IFluidHandler fluids() {
        return machine.hasFluids() ? fluids : null;
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.load(ElectricalNode.Kind.LOAD, 0, machine.volts(),
                machine.threePhase() ? Phase.THREE : null, machine.powerFactor());
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.HEATER;
    }

    private MachineInput input() {
        return new MachineInput(List.of(items.getStackInSlot(0), items.getStackInSlot(1)),
                inputTank == null ? FluidStack.EMPTY : inputTank.getFluid());
    }

    /** Whether some recipe of this machine takes {@code stack} as its fluid. */
    private boolean fluidUsed(FluidStack stack) {
        if (level == null) {
            return true;
        }
        for (RecipeHolder<ElectricRecipe> r : level.getRecipeManager().getAllRecipesFor(machine.type())) {
            if (r.value().fluid().isPresent() && r.value().fluid().get().ingredient().test(stack)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether {@code stack} may go into input {@code slot}: it belongs to some recipe, and goes with what's in the
     * other slot (one kind per slot).
     */
    @Override
    public boolean accepts(int slot, ItemStack stack) {
        if (level == null || stack.isEmpty()) {
            return false;
        }
        ItemStack here = items.getStackInSlot(slot);
        if (!here.isEmpty()) {
            return ItemStack.isSameItemSameComponents(here, stack);
        }
        ItemStack other = items.getStackInSlot(1 - slot);
        if (!other.isEmpty() && ItemStack.isSameItemSameComponents(other, stack)) {
            return false; // stack the same item in one slot
        }
        for (RecipeHolder<ElectricRecipe> r : level.getRecipeManager().getAllRecipesFor(machine.type())) {
            if (r.value().uses(stack) && (other.isEmpty() || r.value().uses(other))) {
                return true;
            }
        }
        return machine.smelts() && other.isEmpty() && smelting(level, stack).isPresent();
    }

    private static Optional<RecipeHolder<SmeltingRecipe>> smelting(Level level, ItemStack stack) {
        return level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level);
    }

    /** Puts as much of {@code stack} as fits into the inputs. @return what's left */
    public ItemStack insert(ItemStack stack) {
        for (int slot = 0; slot < INPUTS && !stack.isEmpty(); slot++) {
            if (!items.getStackInSlot(slot).isEmpty() && accepts(slot, stack)) {
                stack = items.insertItem(slot, stack, false);
            }
        }
        for (int slot = 0; slot < INPUTS && !stack.isEmpty(); slot++) {
            if (accepts(slot, stack)) {
                stack = items.insertItem(slot, stack, false);
            }
        }
        return stack;
    }

    public @Nullable ElectricRecipe recipe() {
        return recipe == null ? null : recipe.value();
    }

    private final ComparatorSource.Tracker comparator = new ComparatorSource.Tracker();

    @Override
    public ComparatorSource.Tracker comparatorTracker() {
        return comparator;
    }

    @Override
    public int comparatorSignal() {
        return ComparatorSource.fraction(progress());
    }

    /** What the machine is doing, for its screen. */
    @Override
    public MachineMenu.Status status() {
        if (recipe == null) {
            return wanted != null ? MachineMenu.Status.NEEDS_FLUID : MachineMenu.Status.IDLE;
        }
        if (!outputFits(recipe.value())) {
            return MachineMenu.Status.OUTPUT_FULL;
        }
        return drawn > 0.1 * ratedWatts() ? MachineMenu.Status.WORKING : MachineMenu.Status.NO_POWER;
    }

    /** 0–1 through the current item. */
    @Override
    public double progress() {
        return recipe == null ? 0 : Math.min(1, progress / joules(recipe.value()));
    }

    @Override
    public double drawnWatts() {
        return drawn;
    }

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        drawn = grid.servedWatts(worldPosition); // last tick's solution
        upgradesChanged(); // the supply may have changed phases: keep the progress as a fraction
        if (dirty) {
            dirty = false;
            refreshRecipe(level);
        }
        boolean working = recipe != null && outputFits(recipe.value());
        double rated = ratedWatts();
        motor.tick(working, drawn / rated);
        if (working) {
            // What a starting motor draws over its rating only spins it up.
            progress += Math.min(drawn, rated) * TICK_SECONDS;
            if (progress >= joules(recipe.value())) {
                finish(level, recipe.value());
            }
        }
        grid.setDemand(worldPosition, working ? rated * motor.factor(inrushMultiple()) : 0, powerFactor());
        boolean active = working && drawn > 0.1 * rated;
        BlockState state = getBlockState();
        if (state.getValue(MachineBlock.ACTIVE) != active) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
        ParticleOptions particle = switch (machine.effect) {
            case SPARKS -> ParticleTypes.ELECTRIC_SPARK;
            case BUBBLES -> ParticleTypes.BUBBLE_POP;
            case SMOKE -> ParticleTypes.SMOKE;
            case DUST -> ParticleTypes.WHITE_ASH;
            case NONE -> null;
        };
        if (active && particle != null && level.getGameTime() % 8 == 0) {
            level.sendParticles(particle, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05,
                    worldPosition.getZ() + 0.5, 3, 0.2, 0.02, 0.2, 0.05);
        }
        if (outputTank != null && !outputTank.isEmpty()) {
            pushFluid(level);
        }
    }

    /** Offers the output tank's fluid to every fluid handler around it. */
    private void pushFluid(ServerLevel level) {
        for (Direction side : Direction.values()) {
            if (outputTank.isEmpty()) {
                return;
            }
            BlockPos there = worldPosition.relative(side);
            if (!level.isLoaded(there)) {
                continue;
            }
            IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, there, side.getOpposite());
            if (target != null && target != fluids) {
                FluidUtil.tryFluidTransfer(target, outputTank, PUSH_MB, true);
            }
        }
    }

    private static final double TICK_SECONDS = 0.05;

    private void refreshRecipe(Level level) {
        RecipeHolder<ElectricRecipe> found = find(level);
        ResourceLocation was = recipe == null ? null : recipe.id();
        recipe = found;
        if (recipe == null || !recipe.id().equals(was)) {
            progress = 0;
        }
        wanted = null;
        if (recipe == null && machine.inputTank > 0) {
            // Items that some recipe takes, but its fluid isn't there (or not enough of it).
            MachineInput in = input();
            for (RecipeHolder<ElectricRecipe> r : level.getRecipeManager().getAllRecipesFor(machine.type())) {
                var f = r.value().fluidOrNull();
                if (f != null && r.value().slotsFor(in) != null && f.getFluids().length > 0) {
                    wanted = f.getFluids()[0].copyWithAmount(f.amount());
                    break;
                }
            }
        }
    }

    /** This machine's recipe for what is loaded; for the induction furnace, else a vanilla furnace recipe. */
    private @Nullable RecipeHolder<ElectricRecipe> find(Level level) {
        Optional<RecipeHolder<ElectricRecipe>> own = level.getRecipeManager().getRecipeFor(machine.type(), input(),
                level);
        if (own.isPresent() || !machine.smelts()) {
            return own.orElse(null);
        }
        ItemStack a = items.getStackInSlot(0);
        ItemStack b = items.getStackInSlot(1);
        if (a.isEmpty() == b.isEmpty()) {
            return null; // one kind of thing to smelt at a time
        }
        ItemStack in = a.isEmpty() ? b : a;
        return smelting(level, in).map(s -> new RecipeHolder<>(s.id(), new ElectricRecipe(machine,
                List.of(new SizedIngredient(s.value().getIngredients().getFirst(), 1)),
                s.value().getResultItem(level.registryAccess()).copy(), ElectricRecipe.SMELTING_JOULES)))
                .filter(r -> !r.value().result().isEmpty()).orElse(null);
    }

    private boolean outputFits(ElectricRecipe r) {
        if (!fits(OUTPUT, r.result())) {
            return false;
        }
        if (r.byproduct().isPresent() && !fits(BYPRODUCT, r.byproduct().get().item())) {
            return false;
        }
        if (!r.fluidResult().isEmpty()) {
            return outputTank != null && outputTank.fill(r.fluidResult(), IFluidHandler.FluidAction.SIMULATE)
                    == r.fluidResult().getAmount();
        }
        return true;
    }

    private boolean fits(int slot, ItemStack add) {
        if (add.isEmpty()) {
            return true;
        }
        ItemStack out = items.getStackInSlot(slot);
        return out.isEmpty() || (ItemStack.isSameItemSameComponents(out, add)
                && out.getCount() + add.getCount() <= out.getMaxStackSize());
    }

    private void put(int slot, ItemStack add) {
        if (add.isEmpty()) {
            return;
        }
        ItemStack out = items.getStackInSlot(slot);
        items.setStackInSlot(slot, out.isEmpty() ? add.copy() : out.copyWithCount(out.getCount() + add.getCount()));
    }

    private void finish(Level level, ElectricRecipe r) {
        int[] slots = r.slotsFor(input());
        if (slots == null || !r.fluidMatches(inputTank == null ? FluidStack.EMPTY : inputTank.getFluid())) {
            dirty = true;
            return;
        }
        for (int i = 0; i < slots.length; i++) {
            items.extractItem(slots[i], r.ingredients().get(i).count(), false);
        }
        if (inputTank != null && r.fluidAmount() > 0) {
            inputTank.drain(r.fluidAmount(), IFluidHandler.FluidAction.EXECUTE);
        }
        put(OUTPUT, r.result());
        put(BYPRODUCT, r.rollByproduct(level.random,
                Math.pow(UpgradeItem.YIELD_FACTOR, count(UpgradeItem.Kind.YIELD))));
        if (outputTank != null && !r.fluidResult().isEmpty()) {
            outputTank.fill(r.fluidResult().copy(), IFluidHandler.FluidAction.EXECUTE);
        }
        progress -= joules(r);
        progress = Math.max(0, Math.min(progress, joules(r)));
        dirty = true;
    }

    /** What it's doing, for a right-click. */
    public Component statusMessage() {
        Component status = workStatusMessage();
        return needsThreePhase() ? status.copy().append(" ").append(threePhaseWarning()) : status;
    }

    /**
     * "Speed upgrades off: X kW needs a three-phase supply", for the status and readouts: switch it to 3φ with a
     * multimeter, or, if its circuit only carries one phase, feed it from a three-phase one.
     */
    public Component threePhaseWarning() {
        return Component.translatable(circuitPhase() != null ? "message.kilovolt.machine.needs_three_phase_circuit"
                : "message.kilovolt.machine.needs_three_phase", Units.watts(watts(true))).withStyle(ChatFormatting.RED);
    }

    private Component workStatusMessage() {
        Component name = Component.translatable(getBlockState().getBlock().getDescriptionId());
        if (recipe == null) {
            if (wanted != null) {
                return name.copy().append(": ").append(Component.translatable("message.kilovolt.machine.needs_fluid",
                        wanted.getAmount(), wanted.getHoverName()).withStyle(ChatFormatting.GOLD));
            }
            boolean empty = items.getStackInSlot(0).isEmpty() && items.getStackInSlot(1).isEmpty();
            return name.copy().append(": ").append(Component.translatable(empty ? "message.kilovolt.machine.idle"
                    : "message.kilovolt.machine.no_recipe").withStyle(ChatFormatting.GOLD));
        }
        if (!outputFits(recipe.value())) {
            return name.copy().append(": ").append(Component.translatable("message.kilovolt.machine.output_full")
                    .withStyle(ChatFormatting.GOLD));
        }
        return name.copy().append(": ").append(Component.translatable("message.kilovolt.machine.making",
                productName(recipe.value()), Units.percent(progress()), Units.watts(drawn),
                Units.watts(ratedWatts())));
    }

    /** The item made, or the fluid if it makes only a fluid. */
    public static Component productName(ElectricRecipe r) {
        return r.result().isEmpty() ? r.fluidResult().getHoverName() : r.result().getHoverName();
    }

    /** For readouts (Jade, multimeter). */
    public CompoundTag snapshot() {
        CompoundTag t = new CompoundTag();
        if (recipe != null) {
            ElectricRecipe r = recipe.value();
            t.putString("item", r.result().isEmpty() ? r.fluidResult().getDescriptionId()
                    : r.result().getDescriptionId());
            t.putDouble("progress", progress());
            t.putBoolean("full", !outputFits(r));
        }
        if (level instanceof ServerLevel server && !GridManager.get(server).loadServable(GridManager.NodeKey.block(worldPosition))) {
            t.putBoolean("noPhase", true);
        }
        if (needsThreePhase()) {
            t.putDouble("needs3ph", watts(true));
            t.putBoolean("needs3phCircuit", circuitPhase() != null);
        }
        return t;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.put("upgrades", upgrades.serializeNBT(registries));
        tag.putDouble("progress", progress);
        tag.putDouble("progressFactor", lastEnergyFactor);
        if (inputTank != null) {
            tag.put("in", inputTank.writeToNBT(registries, new CompoundTag()));
        }
        if (outputTank != null) {
            tag.put("out", outputTank.writeToNBT(registries, new CompoundTag()));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // Older saves have three slots (no byproduct): load, then copy into the full set.
        ItemStackHandler loaded = new ItemStackHandler();
        loaded.deserializeNBT(registries, tag.getCompound("items"));
        items = newItems();
        for (int i = 0; i < Math.min(loaded.getSlots(), SLOTS); i++) {
            items.setStackInSlot(i, loaded.getStackInSlot(i));
        }
        upgrades = newUpgrades();
        upgradeCountsAt = Long.MIN_VALUE;
        if (tag.contains("upgrades")) {
            upgrades.deserializeNBT(registries, tag.getCompound("upgrades"));
        }
        // The energy factor the saved progress was counted against (older saves: every upgrade working).
        lastEnergyFactor = tag.contains("progressFactor") ? tag.getDouble("progressFactor") : energyFactor(true);
        if (!(lastEnergyFactor > 0)) {
            lastEnergyFactor = 1;
        }
        progress = tag.getDouble("progress");
        if (inputTank != null) {
            inputTank.readFromNBT(registries, tag.getCompound("in"));
        }
        if (outputTank != null) {
            outputTank.readFromNBT(registries, tag.getCompound("out"));
        }
        dirty = true;
    }

    /** Keeps the progress across the first recipe lookup after loading. */
    @Override
    public void onLoad() {
        double saved = progress;
        super.onLoad();
        if (level instanceof ServerLevel server) {
            refreshRecipe(server);
            dirty = false;
            progress = recipe == null ? 0 : saved;
        }
    }

    /** Input tank first (fill only), then the output tank (drain only). */
    static final class MachineFluids implements IFluidHandler {
        private final @Nullable FluidTank in;
        private final @Nullable FluidTank out;

        MachineFluids(@Nullable FluidTank in, @Nullable FluidTank out) {
            this.in = in;
            this.out = out;
        }

        private @Nullable FluidTank tank(int i) {
            if (in != null) {
                return i == 0 ? in : i == 1 ? out : null;
            }
            return i == 0 ? out : null;
        }

        @Override
        public int getTanks() {
            return (in != null ? 1 : 0) + (out != null ? 1 : 0);
        }

        @Override
        public FluidStack getFluidInTank(int i) {
            FluidTank t = tank(i);
            return t == null ? FluidStack.EMPTY : t.getFluid();
        }

        @Override
        public int getTankCapacity(int i) {
            FluidTank t = tank(i);
            return t == null ? 0 : t.getCapacity();
        }

        @Override
        public boolean isFluidValid(int i, FluidStack stack) {
            FluidTank t = tank(i);
            return t != null && t == in && in.isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return in == null ? 0 : in.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return out == null ? FluidStack.EMPTY : out.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return out == null ? FluidStack.EMPTY : out.drain(maxDrain, action);
        }
    }
}

package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.menu.MachineMenu;
import io.github.grumpydrago.kilovolt.block.MachineBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import io.github.grumpydrago.kilovolt.recipe.MachineInput;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * An electric machine (arc furnace, electrolytic cell): a 230 V load that draws its rated power while it has
 * something to make, and makes it once the recipe's energy has gone in. Short supply only slows it down.
 * Two input slots and one output; hoppers and hands put things in, hoppers and sneak-use take the output.
 */
public class ElectricMachineBlockEntity extends ElectricalBlockEntity implements ServerTicking, ComparatorSource {
    public static final int INPUTS = ElectricRecipe.MAX_INPUTS;
    public static final int OUTPUT = INPUTS;

    private final ItemStackHandler items = new ItemStackHandler(INPUTS + 1) {
        @Override
        protected void onContentsChanged(int slot) {
            dirty = true;
            setChanged();
        }
    };
    /** What hoppers and pipes see: insert into the inputs (recipe items only), extract from the output. */
    private final IItemHandler io = new IItemHandler() {
        @Override
        public int getSlots() {
            return INPUTS + 1;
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
            return slot == OUTPUT ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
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

    private @Nullable RecipeHolder<ElectricRecipe> recipe;
    private boolean dirty = true;
    private double progress; // joules in
    private double drawn; // watts last tick

    public ElectricMachineBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.ELECTRIC_MACHINE.get(), pos, state);
    }

    public ElectricRecipe.Machine machine() {
        return getBlockState().getBlock() instanceof MachineBlock m ? m.machine() : ElectricRecipe.Machine.ARC_FURNACE;
    }

    public ItemStackHandler items() {
        return items;
    }

    public IItemHandler io() {
        return io;
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.load(ElectricalNode.Kind.LOAD, 0);
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.HEATER;
    }

    private MachineInput input() {
        return new MachineInput(List.of(items.getStackInSlot(0), items.getStackInSlot(1)));
    }

    /**
     * Whether {@code stack} may go into input {@code slot}: it belongs to some recipe, and goes with what's in the
     * other slot (one kind per slot).
     */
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
        for (RecipeHolder<ElectricRecipe> r : level.getRecipeManager().getAllRecipesFor(machine().type())) {
            if (r.value().uses(stack) && (other.isEmpty() || r.value().uses(other))) {
                return true;
            }
        }
        return false;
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
    public MachineMenu.Status status() {
        if (recipe == null) {
            return MachineMenu.Status.IDLE;
        }
        if (!outputFits(recipe.value())) {
            return MachineMenu.Status.OUTPUT_FULL;
        }
        return drawn > 0.1 * machine().ratedWatts ? MachineMenu.Status.WORKING
                : MachineMenu.Status.NO_POWER;
    }

    /** 0–1 through the current item. */
    public double progress() {
        return recipe == null ? 0 : Math.min(1, progress / recipe.value().energy());
    }

    public double drawnWatts() {
        return drawn;
    }

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        drawn = grid.servedWatts(worldPosition); // last tick's solution
        if (dirty) {
            dirty = false;
            refreshRecipe(level);
        }
        boolean working = recipe != null && outputFits(recipe.value());
        if (working) {
            progress += drawn * TICK_SECONDS;
            if (progress >= recipe.value().energy()) {
                finish(recipe.value());
            }
        }
        grid.setDemand(worldPosition, working ? machine().ratedWatts : 0);
        boolean active = working && drawn > 0.1 * machine().ratedWatts;
        BlockState state = getBlockState();
        if (state.getValue(MachineBlock.ACTIVE) != active) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
        if (active && level.getGameTime() % 8 == 0) {
            level.sendParticles(machine() == ElectricRecipe.Machine.ARC_FURNACE ? ParticleTypes.ELECTRIC_SPARK
                    : ParticleTypes.BUBBLE_POP, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05,
                    worldPosition.getZ() + 0.5, 3, 0.2, 0.02, 0.2, 0.05);
        }
    }

    private static final double TICK_SECONDS = 0.05;

    private void refreshRecipe(Level level) {
        Optional<RecipeHolder<ElectricRecipe>> found = level.getRecipeManager()
                .getRecipeFor(machine().type(), input(), level);
        ResourceLocation was = recipe == null ? null : recipe.id();
        recipe = found.orElse(null);
        if (recipe == null || !recipe.id().equals(was)) {
            progress = 0;
        }
    }

    private boolean outputFits(ElectricRecipe r) {
        ItemStack out = items.getStackInSlot(OUTPUT);
        return out.isEmpty() || (ItemStack.isSameItemSameComponents(out, r.result())
                && out.getCount() + r.result().getCount() <= out.getMaxStackSize());
    }

    private void finish(ElectricRecipe r) {
        int[] slots = r.slotsFor(input());
        if (slots == null) {
            dirty = true;
            return;
        }
        for (int i = 0; i < slots.length; i++) {
            items.extractItem(slots[i], r.ingredients().get(i).count(), false);
        }
        ItemStack out = items.getStackInSlot(OUTPUT);
        items.setStackInSlot(OUTPUT, out.isEmpty() ? r.result().copy() : out.copyWithCount(out.getCount()
                + r.result().getCount()));
        progress -= r.energy();
        progress = Math.max(0, Math.min(progress, r.energy()));
        dirty = true;
    }

    /** What it's doing, for a right-click. */
    public Component statusMessage() {
        Component name = Component.translatable(getBlockState().getBlock().getDescriptionId());
        if (recipe == null) {
            boolean empty = items.getStackInSlot(0).isEmpty() && items.getStackInSlot(1).isEmpty();
            return name.copy().append(": ").append(Component.translatable(empty ? "message.kilovolt.machine.idle"
                    : "message.kilovolt.machine.no_recipe").withStyle(ChatFormatting.GOLD));
        }
        if (!outputFits(recipe.value())) {
            return name.copy().append(": ").append(Component.translatable("message.kilovolt.machine.output_full")
                    .withStyle(ChatFormatting.GOLD));
        }
        return name.copy().append(": ").append(Component.translatable("message.kilovolt.machine.making",
                recipe.value().result().getHoverName(), Units.percent(progress()), Units.watts(drawn),
                Units.watts(machine().ratedWatts)));
    }

    /** For readouts (Jade, multimeter). */
    public CompoundTag snapshot() {
        CompoundTag t = new CompoundTag();
        if (recipe != null) {
            t.putString("item", recipe.value().result().getDescriptionId());
            t.putDouble("progress", progress());
            t.putBoolean("full", !outputFits(recipe.value()));
        }
        return t;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putDouble("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        progress = tag.getDouble("progress");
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
}

package io.github.grumpydrago.kilovolt.multiblock;

import io.github.grumpydrago.kilovolt.blockentity.ComparatorSource;
import io.github.grumpydrago.kilovolt.blockentity.MachineHost;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.sim.Phase;
import io.github.grumpydrago.kilovolt.menu.MachineMenu;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import io.github.grumpydrago.kilovolt.recipe.MachineInput;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Industrial electric arc furnace: a 3×3×3 refractory shell with a graphite electrode through the roof and a
 * furnace transformer at the back that takes 11 kV. It draws 1 MW and runs the small arc furnace's recipes up to
 * {@link #BATCH} at a time, using {@link #ENERGY_FACTOR} of the energy each (a big hearth loses less heat).
 * The controller holds the charge: hoppers, pipes and hands load it, and its screen is the machine screen.
 */
public class LargeArcFurnaceBlockEntity extends PlantControllerBlockEntity implements MachineHost {
    public static final double RATED_WATTS = 1_000_000;
    public static final int BATCH = 16;
    public static final double ENERGY_FACTOR = 0.8;

    public static final MultiblockPattern PATTERN = new MultiblockPattern(new String[][] {
            {"RRR", "RRR", "RTR"},
            {"RCR", "R R", "RRR"},
            {"RRR", "RER", "RRR"},
    }, Map.of(
            'R', MultiblockPattern.Part.of(KVBlocks.REFRACTORY_CASING.get()),
            'E', MultiblockPattern.Part.of(KVBlocks.GRAPHITE_ELECTRODE.get()),
            'T', MultiblockPattern.Part.of(KVBlocks.FURNACE_TRANSFORMER.get())));

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            dirty = true;
            setChanged();
        }
    };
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

    private @Nullable RecipeHolder<ElectricRecipe> recipe;
    private int batch;
    private boolean dirty = true;
    private double progress; // joules in
    private double drawn;

    public LargeArcFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.LARGE_ARC_FURNACE.get(), pos, state);
    }

    @Override
    protected Structure checkStructure(ServerLevel level) {
        MultiblockPattern.Match[] match = new MultiblockPattern.Match[1];
        MultiblockPattern.Mismatch miss = PATTERN.check(level, worldPosition, facing(), match);
        if (miss != null) {
            return Structure.broken(missing(miss));
        }
        return Structure.formed(match[0].first('T'), match[0]);
    }

    /** An arc's power factor. */
    public static final double ARC_POWER_FACTOR = 0.75;

    /** A three-phase 11 kV load at the furnace transformer, at an arc's poor power factor. */
    @Override
    protected ElectricalNode node() {
        return ElectricalNode.load(ElectricalNode.Kind.LOAD, 0, VoltageClass.MV.systemVolts(),
                Phase.THREE, ARC_POWER_FACTOR);
    }

    @Override
    public double ratedWatts() {
        return RATED_WATTS;
    }

    @Override
    public double availableWatts() {
        return 0;
    }

    @Override
    public ElectricRecipe.Machine machine() {
        return ElectricRecipe.Machine.ARC_FURNACE;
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
        return null;
    }

    @Override
    public @Nullable FluidTank outputTank() {
        return null;
    }

    @Override
    public double drawnWatts() {
        return drawn;
    }

    public int batch() {
        return batch;
    }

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
            return false;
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

    private MachineInput input() {
        return new MachineInput(List.of(items.getStackInSlot(0), items.getStackInSlot(1)));
    }

    /** Joules for the whole batch. */
    private double batchJoules() {
        return recipe == null ? 0 : recipe.value().joules() * batch * ENERGY_FACTOR;
    }

    @Override
    public double progress() {
        return recipe == null || batch <= 0 ? 0 : Math.min(1, progress / batchJoules());
    }

    @Override
    public MachineMenu.Status status() {
        if (!isFormed() || recipe == null) {
            return MachineMenu.Status.IDLE;
        }
        if (batch <= 0) {
            return MachineMenu.Status.OUTPUT_FULL;
        }
        return drawn > 0.1 * RATED_WATTS ? MachineMenu.Status.WORKING : MachineMenu.Status.NO_POWER;
    }

    @Override
    protected int comparatorLevel() {
        return ComparatorSource.fraction(progress());
    }

    @Override
    protected void run(ServerLevel level, GridManager grid, NodeKey key) {
        drawn = Math.max(0, grid.servedWatts(key));
        outWatts = -drawn;
        if (dirty) {
            dirty = false;
            refresh(level);
        }
        boolean working = recipe != null && batch > 0;
        if (working) {
            progress += drawn * TICK_SECONDS;
            if (progress >= batchJoules()) {
                finish(level);
            }
        }
        grid.setDemand(key, working ? RATED_WATTS : 0, ARC_POWER_FACTOR);
        if (working && drawn > 0.1 * RATED_WATTS && level.getGameTime() % 4 == 0) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, worldPosition.getX() + 0.5, worldPosition.getY() + 1.2,
                    worldPosition.getZ() + 0.5, 6, 0.4, 0.1, 0.4, 0.1);
        }
    }

    @Override
    protected void onFormedChanged(ServerLevel level, boolean formed) {
        drawn = 0;
        outWatts = 0;
    }

    private void refresh(ServerLevel level) {
        Optional<RecipeHolder<ElectricRecipe>> found = level.getRecipeManager().getRecipeFor(machine().type(),
                input(), level);
        ResourceLocation was = recipe == null ? null : recipe.id();
        recipe = found.orElse(null);
        if (recipe == null || !recipe.id().equals(was)) {
            progress = 0;
        }
        batch = recipe == null ? 0 : batchSize(recipe.value());
    }

    /**
     * As many as the inputs, the output stack and the byproduct stack (if every roll comes up) allow, up to
     * {@link #BATCH}. A recipe with a fluid product can't run here: the furnace has no tank to put it in.
     */
    private int batchSize(ElectricRecipe r) {
        int[] slots = r.slotsFor(input());
        if (slots == null || !r.fluidResult().isEmpty()) {
            return 0;
        }
        int n = BATCH;
        for (int i = 0; i < slots.length; i++) {
            n = Math.min(n, items.getStackInSlot(slots[i]).getCount() / r.ingredients().get(i).count());
        }
        n = Math.min(n, room(OUTPUT, r.result()));
        if (r.byproduct().isPresent()) {
            n = Math.min(n, room(BYPRODUCT, r.byproduct().get().item()));
        }
        return Math.max(0, n);
    }

    /** How many lots of {@code add} fit in {@code slot}. */
    private int room(int slot, ItemStack add) {
        if (add.isEmpty()) {
            return BATCH;
        }
        ItemStack there = items.getStackInSlot(slot);
        if (!there.isEmpty() && !ItemStack.isSameItemSameComponents(there, add)) {
            return 0;
        }
        return (add.getMaxStackSize() - there.getCount()) / Math.max(1, add.getCount());
    }

    private void add(int slot, ItemStack add, int lots) {
        if (add.isEmpty() || lots <= 0) {
            return;
        }
        ItemStack there = items.getStackInSlot(slot);
        int count = add.getCount() * lots;
        items.setStackInSlot(slot, there.isEmpty() ? add.copyWithCount(count)
                : there.copyWithCount(there.getCount() + count));
    }

    private void finish(ServerLevel level) {
        ElectricRecipe r = recipe.value();
        int[] slots = r.slotsFor(input());
        if (slots == null || batch <= 0) {
            dirty = true;
            return;
        }
        for (int i = 0; i < slots.length; i++) {
            items.extractItem(slots[i], r.ingredients().get(i).count() * batch, false);
        }
        add(OUTPUT, r.result(), batch);
        if (r.byproduct().isPresent()) {
            int rolled = 0;
            for (int i = 0; i < batch; i++) {
                if (!r.rollByproduct(level.random).isEmpty()) {
                    rolled++;
                }
            }
            add(BYPRODUCT, r.byproduct().get().item(), rolled);
        }
        progress = 0;
        dirty = true;
    }

    /** Right-click: what it's doing (a load, not a generator, so the plant output line doesn't fit). */
    @Override
    public Component statusMessage() {
        MutableComponent msg = Component.translatable(nameKey()).append(": ");
        if (!isFormed()) {
            return super.statusMessage();
        }
        if (recipe == null) {
            return msg.append(Component.translatable("message.kilovolt.machine.idle"));
        }
        if (batch <= 0) {
            return msg.append(Component.translatable("message.kilovolt.machine.output_full"));
        }
        return msg.append(Component.translatable("message.kilovolt.large_arc_furnace.making", batch,
                recipe.value().result().getHoverName(), Units.percent(progress()), Units.watts(drawn),
                Units.watts(RATED_WATTS)));
    }

    @Override
    protected void describe(List<Line> lines) {
        if (recipe != null && batch > 0) {
            lines.add(Line.of("batch", String.valueOf(batch), recipe.value().result().getDescriptionId(),
                    Units.percent(progress())));
        }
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

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            double saved = progress;
            refresh(server);
            dirty = false;
            progress = recipe == null ? 0 : saved;
        }
    }
}

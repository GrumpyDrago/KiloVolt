package io.github.grumpydrago.kilovolt.menu;

import io.github.grumpydrago.kilovolt.block.MachineBlock;
import io.github.grumpydrago.kilovolt.blockentity.MachineHost;
import io.github.grumpydrago.kilovolt.item.UpgradeItem;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * An electric machine's screen: two inputs, the output and byproduct, progress, power draw, and its tanks. Inputs
 * only take items some recipe of this machine uses (the server also checks they go together); outputs are
 * take-only. Single-block machines also have two upgrade slots on a tab to the right.
 */
public class MachineMenu extends AbstractContainerMenu {
    public static final int OWN_SLOTS = MachineHost.SLOTS;
    /** The upgrade slots sit on a tab out to the right of the panel. */
    public static final int UPGRADE_X = 182;
    public static final int UPGRADE_Y = 12;
    /**
     * Data: progress ‰, draw (2 shorts), rating (2 shorts), status, input fluid + mB, output fluid + mB, and 1 if
     * upgrades are idle for want of a three-phase supply.
     */
    public static final int DATA = 11;

    public enum Status { IDLE, WORKING, NO_POWER, OUTPUT_FULL, NEEDS_FLUID }

    private final BlockPos pos;
    private final ElectricRecipe.Machine machine;
    private final ContainerData data;
    private final Level level;
    /** Item, byproduct and (if it takes them) upgrade slots, before the player's inventory. */
    private final int ownSlots;

    /** Server side, over the machine. */
    public MachineMenu(int id, Inventory inv, MachineHost host) {
        this(id, inv, host.getBlockPos(), host.machine(), host.items(), host.upgrades(), host::accepts,
                new ContainerData() {
            @Override
            public int get(int i) {
                return switch (i) {
                    case 0 -> (int) Math.round(host.progress() * 1000);
                    case 1 -> high(host.drawnWatts());
                    case 2 -> low(host.drawnWatts());
                    case 3 -> high(host.ratedWatts());
                    case 4 -> low(host.ratedWatts());
                    case 5 -> host.status().ordinal();
                    case 6 -> fluidId(host.inputTank());
                    case 7 -> host.inputTank() == null ? 0 : host.inputTank().getFluidAmount();
                    case 8 -> fluidId(host.outputTank());
                    case 9 -> host.outputTank() == null ? 0 : host.outputTank().getFluidAmount();
                    default -> host.needsThreePhase() ? 1 : 0;
                };
            }

            @Override
            public void set(int i, int value) {}

            @Override
            public int getCount() {
                return DATA;
            }
        });
    }

    // Data slots travel as shorts: watts go as two 15-bit halves, good to a gigawatt.
    private static int high(double watts) {
        return (int) (Math.max(0, Math.min(Math.round(watts), (1L << 30) - 1)) >>> 15);
    }

    private static int low(double watts) {
        return (int) (Math.max(0, Math.min(Math.round(watts), (1L << 30) - 1)) & 0x7FFF);
    }

    private static int fluidId(@Nullable FluidTank tank) {
        return tank == null ? 0 : BuiltInRegistries.FLUID.getId(tank.getFluid().getFluid());
    }

    /** Client side, from the opening packet. */
    static MachineMenu client(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        boolean single = inv.player.level().getBlockState(pos).getBlock() instanceof MachineBlock;
        ElectricRecipe.Machine machine = inv.player.level().getBlockState(pos).getBlock() instanceof MachineBlock m
                ? m.machine() : ElectricRecipe.Machine.ARC_FURNACE;
        return new MachineMenu(id, inv, pos, machine, new ItemStackHandler(OWN_SLOTS),
                single ? new ItemStackHandler(MachineHost.UPGRADE_SLOTS) : null, null, new SimpleContainerData(DATA));
    }

    public static void writeOpening(FriendlyByteBuf buf, BlockPos pos) {
        buf.writeBlockPos(pos);
    }

    /** @param accepts the server's full check (slot, stack); null on the client: any recipe input will do */
    private MachineMenu(int id, Inventory inv, BlockPos pos, ElectricRecipe.Machine machine, IItemHandler items,
                        @Nullable IItemHandler upgrades,
                        java.util.function.@Nullable BiPredicate<Integer, ItemStack> accepts, ContainerData data) {
        super(KVMenus.MACHINE.get(), id);
        this.pos = pos;
        this.machine = machine;
        this.data = data;
        this.level = inv.player.level();
        for (int i = 0; i < MachineHost.INPUTS; i++) {
            int slot = i;
            addSlot(new SlotItemHandler(items, i, 38 + i * 18, 35) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return accepts != null ? accepts.test(slot, stack) : usedByAnyRecipe(stack);
                }
            });
        }
        for (int i = MachineHost.OUTPUT; i < MachineHost.SLOTS; i++) {
            addSlot(new SlotItemHandler(items, i, 116 + (i - MachineHost.OUTPUT) * 18, 35) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        if (upgrades != null) {
            for (int i = 0; i < upgrades.getSlots(); i++) {
                addSlot(new SlotItemHandler(upgrades, i, UPGRADE_X, UPGRADE_Y + i * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return stack.getItem() instanceof UpgradeItem u && u.fits(machine, level);
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }

                    @Override
                    public int getMaxStackSize(ItemStack stack) {
                        return 1;
                    }
                });
            }
        }
        ownSlots = slots.size();
        MenuLayout.playerInventory(this::addSlot, inv, 8, 84);
        addDataSlots(data);
    }

    private boolean usedByAnyRecipe(ItemStack stack) {
        for (RecipeHolder<ElectricRecipe> r : level.getRecipeManager().getAllRecipesFor(machine.type())) {
            if (r.value().uses(stack)) {
                return true;
            }
        }
        return machine.smelts() && level.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level).isPresent();
    }

    public ElectricRecipe.Machine machine() {
        return machine;
    }

    /** Whether it has the upgrade tab. */
    public boolean hasUpgrades() {
        return ownSlots > OWN_SLOTS;
    }

    public BlockPos pos() {
        return pos;
    }

    public double progress() {
        return data.get(0) / 1000.0;
    }

    private double watts(int hi, int lo) {
        return ((long) data.get(hi) << 15) | (data.get(lo) & 0x7FFF);
    }

    public double drawnWatts() {
        return watts(1, 2);
    }

    public double ratedWatts() {
        return watts(3, 4);
    }

    /** Whether upgrades are idle until the machine is wired to three phases. */
    public boolean needsThreePhase() {
        return data.get(10) != 0;
    }

    public Status status() {
        return Status.values()[Math.floorMod(data.get(5), Status.values().length)];
    }

    /** The input tank's fluid (empty for machines without one). */
    public FluidStack inputFluid() {
        return fluid(6, 7);
    }

    public FluidStack outputFluid() {
        return fluid(8, 9);
    }

    private FluidStack fluid(int id, int amount) {
        Fluid f = BuiltInRegistries.FLUID.byId(data.get(id));
        int mb = data.get(amount);
        return mb <= 0 ? FluidStack.EMPTY : new FluidStack(f, mb);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return MenuLayout.quickMove(this, player, this::moveItemStackTo, index, ownSlots);
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) instanceof MachineHost
                && player.distanceToSqr(pos.getCenter()) <= 64;
    }
}

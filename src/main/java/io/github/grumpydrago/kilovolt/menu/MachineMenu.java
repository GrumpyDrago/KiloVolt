package io.github.grumpydrago.kilovolt.menu;

import io.github.grumpydrago.kilovolt.block.MachineBlock;
import io.github.grumpydrago.kilovolt.blockentity.ElectricMachineBlockEntity;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * Arc furnace / electrolytic cell: two inputs, one output, progress and power draw. Inputs only take items some
 * recipe of this machine uses (the server also checks they go together); the output is take-only.
 */
public class MachineMenu extends AbstractContainerMenu {
    public static final int OWN_SLOTS = ElectricMachineBlockEntity.INPUTS + 1;
    /** Data: progress ‰, draw (10 W), rating (10 W), status. */
    public static final int DATA = 4;

    public enum Status { IDLE, WORKING, NO_POWER, OUTPUT_FULL }

    private final BlockPos pos;
    private final ElectricRecipe.Machine machine;
    private final ContainerData data;
    private final Level level;

    /** Server side, over the block entity. */
    public MachineMenu(int id, Inventory inv, ElectricMachineBlockEntity be) {
        this(id, inv, be.getBlockPos(), be.machine(), be.items(), be::accepts, new ContainerData() {
            @Override
            public int get(int i) {
                return switch (i) {
                    case 0 -> (int) Math.round(be.progress() * 1000);
                    case 1 -> (int) Math.round(be.drawnWatts() / 10);
                    case 2 -> (int) Math.round(be.machine().ratedWatts / 10);
                    default -> be.status().ordinal();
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

    /** Client side, from the opening packet. */
    static MachineMenu client(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        ElectricRecipe.Machine machine = inv.player.level().getBlockState(pos).getBlock() instanceof MachineBlock m
                ? m.machine() : ElectricRecipe.Machine.ARC_FURNACE;
        return new MachineMenu(id, inv, pos, machine, new ItemStackHandler(OWN_SLOTS), null,
                new SimpleContainerData(DATA));
    }

    public static void writeOpening(FriendlyByteBuf buf, BlockPos pos) {
        buf.writeBlockPos(pos);
    }

    /** @param accepts the server's full check (slot, stack); null on the client: any recipe input will do */
    private MachineMenu(int id, Inventory inv, BlockPos pos, ElectricRecipe.Machine machine, IItemHandler items,
                        java.util.function.@org.jetbrains.annotations.Nullable BiPredicate<Integer, ItemStack> accepts,
                        ContainerData data) {
        super(KVMenus.MACHINE.get(), id);
        this.pos = pos;
        this.machine = machine;
        this.data = data;
        this.level = inv.player.level();
        for (int i = 0; i < ElectricMachineBlockEntity.INPUTS; i++) {
            int slot = i;
            addSlot(new SlotItemHandler(items, i, 38 + i * 18, 35) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return accepts != null ? accepts.test(slot, stack) : usedByAnyRecipe(stack);
                }
            });
        }
        addSlot(new SlotItemHandler(items, ElectricMachineBlockEntity.OUTPUT, 116, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        MenuLayout.playerInventory(this::addSlot, inv, 8, 84);
        addDataSlots(data);
    }

    private boolean usedByAnyRecipe(ItemStack stack) {
        for (RecipeHolder<ElectricRecipe> r : level.getRecipeManager().getAllRecipesFor(machine.type())) {
            if (r.value().uses(stack)) {
                return true;
            }
        }
        return false;
    }

    public ElectricRecipe.Machine machine() {
        return machine;
    }

    public double progress() {
        return data.get(0) / 1000.0;
    }

    public double drawnWatts() {
        return data.get(1) * 10.0;
    }

    public double ratedWatts() {
        return data.get(2) * 10.0;
    }

    public Status status() {
        return Status.values()[Math.floorMod(data.get(3), Status.values().length)];
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return MenuLayout.quickMove(this, player, this::moveItemStackTo, index, OWN_SLOTS);
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(pos).getBlock() instanceof MachineBlock
                && player.distanceToSqr(pos.getCenter()) <= 64;
    }
}

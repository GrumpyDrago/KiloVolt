package io.github.grumpydrago.kilovolt.menu;

import io.github.grumpydrago.kilovolt.block.DistributionBoardBlock;
import io.github.grumpydrago.kilovolt.block.WayState;
import io.github.grumpydrago.kilovolt.blockentity.DistributionBoardBlockEntity;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.ProtectionCheck;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * Distribution board: one MCB slot per way (put a breaker in to fit it, take it out to remove it), the way's
 * current and state, the cable it feeds, and a button to switch it on, off or reset it.
 */
public class BoardMenu extends AbstractContainerMenu {
    public static final int WAYS = DistributionBoardBlock.WAYS;
    /** Data per way: state, current (0.1 A), fed cable rating (0.1 A). */
    public static final int DATA = WAYS * 3;
    public static final int ROW_Y = 20;
    public static final int ROW_H = 21;
    public static final int INVENTORY_Y = ROW_Y + WAYS * ROW_H + 14;

    private final BlockPos pos;
    private final ContainerData data;
    private final DistributionBoardBlockEntity board; // null on the client

    public BoardMenu(int id, Inventory inv, DistributionBoardBlockEntity board) {
        this(id, inv, board.getBlockPos(), board.wayItems(), new ContainerData() {
            @Override
            public int get(int i) {
                int way = i / 3;
                return switch (i % 3) {
                    case 0 -> board.wayState(way).ordinal();
                    case 1 -> (int) Math.round(board.wayAmps(way) * 10);
                    default -> {
                        GridManager grid = board.getLevel() instanceof ServerLevel l ? GridManager.getIfPresent(l) : null;
                        yield grid == null ? 0 : (int) Math.round(grid.fedConductorAmps(board.wayKey(way)) * 10);
                    }
                };
            }

            @Override
            public void set(int i, int value) {}

            @Override
            public int getCount() {
                return DATA;
            }
        }, board);
    }

    static BoardMenu client(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        ItemStackHandler items = new ItemStackHandler(WAYS) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return DistributionBoardBlockEntity.fits(stack);
            }
        };
        return new BoardMenu(id, inv, buf.readBlockPos(), items, new SimpleContainerData(DATA), null);
    }

    public static void writeOpening(FriendlyByteBuf buf, BlockPos pos) {
        buf.writeBlockPos(pos);
    }

    private BoardMenu(int id, Inventory inv, BlockPos pos, IItemHandler items, ContainerData data,
                      DistributionBoardBlockEntity board) {
        super(KVMenus.BOARD.get(), id);
        this.pos = pos;
        this.data = data;
        this.board = board;
        for (int i = 0; i < WAYS; i++) {
            addSlot(new SlotItemHandler(items, i, 10, ROW_Y + 2 + i * ROW_H) {
                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        MenuLayout.playerInventory(this::addSlot, inv, 8, INVENTORY_Y);
        addDataSlots(data);
    }

    public WayState state(int way) {
        return WayState.values()[Math.floorMod(data.get(way * 3), WayState.values().length)];
    }

    public double amps(int way) {
        return data.get(way * 3 + 1) / 10.0;
    }

    public double cableAmps(int way) {
        return data.get(way * 3 + 2) / 10.0;
    }

    /** Button {@code way}: switch that way on (resetting a trip) or off. */
    @Override
    public boolean clickMenuButton(Player player, int way) {
        if (board == null || way < 0 || way >= WAYS || board.waySpec(way) == null) {
            return false;
        }
        board.switchWay(way, board.wayState(way) != WayState.ON, player);
        return true;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (board != null && board.getLevel() instanceof ServerLevel level) {
            ProtectionCheck.warnAround(level, pos, player);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return MenuLayout.quickMove(this, player, this::moveItemStackTo, index, WAYS);
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(pos).getBlock() instanceof DistributionBoardBlock
                && player.distanceToSqr(pos.getCenter()) <= 64;
    }
}

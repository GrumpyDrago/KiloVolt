package io.github.grumpydrago.kilovolt.menu;

import io.github.grumpydrago.kilovolt.blockentity.DrillingRigBlockEntity;
import io.github.grumpydrago.kilovolt.item.DrillBitItem;
import io.github.grumpydrago.kilovolt.item.UpgradeItem;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The drilling rig's screen: the bit, two upgrades, the 18-slot spoil hopper (take only), and buttons for the area,
 * the mode and starting again from the top.
 */
public class DrillingRigMenu extends AbstractContainerMenu {
    public static final int BUTTON_SMALLER = 0;
    public static final int BUTTON_BIGGER = 1;
    public static final int BUTTON_MODE = 2;
    public static final int BUTTON_RESTART = 3;
    /** Data: status, progress ‰, depth, mined (2 shorts), drawn (2), rated (2), size, mode. */
    static final int DATA = 11;
    public static final int BIT_X = 8;
    public static final int BIT_Y = 30;
    public static final int UPGRADE_Y = 52;
    public static final int BUFFER_X = 62;
    public static final int BUFFER_Y = 30;
    public static final int INVENTORY_Y = 132;

    private final BlockPos pos;
    private final ContainerData data;
    private final @Nullable DrillingRigBlockEntity rig;

    public DrillingRigMenu(int id, Inventory inv, DrillingRigBlockEntity rig) {
        this(id, inv, rig.getBlockPos(), rig.items(), rig, new ContainerData() {
            @Override
            public int get(int i) {
                return switch (i) {
                    case 0 -> rig.status().ordinal();
                    case 1 -> (int) Math.round(rig.progress() * 1000);
                    case 2 -> rig.depth();
                    case 3 -> rig.mined() >>> 15;
                    case 4 -> rig.mined() & 0x7FFF;
                    case 5 -> high(rig.drawnWatts());
                    case 6 -> low(rig.drawnWatts());
                    case 7 -> high(rig.ratedWatts());
                    case 8 -> low(rig.ratedWatts());
                    case 9 -> rig.size();
                    default -> rig.mode().ordinal();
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

    static DrillingRigMenu client(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        return new DrillingRigMenu(id, inv, buf.readBlockPos(), new ItemStackHandler(DrillingRigBlockEntity.SLOTS),
                null, new SimpleContainerData(DATA));
    }

    private DrillingRigMenu(int id, Inventory inv, BlockPos pos, IItemHandler items,
                            @Nullable DrillingRigBlockEntity rig, ContainerData data) {
        super(KVMenus.DRILLING_RIG.get(), id);
        this.pos = pos;
        this.data = data;
        this.rig = rig;
        addSlot(new SlotItemHandler(items, DrillingRigBlockEntity.BIT, BIT_X, BIT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof DrillBitItem;
            }
        });
        for (int i = 0; i < DrillingRigBlockEntity.UPGRADES; i++) {
            addSlot(new SlotItemHandler(items, DrillingRigBlockEntity.UPGRADE_0 + i, BIT_X + i * 18, UPGRADE_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    UpgradeItem.Kind k = UpgradeItem.kindOf(stack);
                    return k != null && k != UpgradeItem.Kind.YIELD;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        for (int i = 0; i < DrillingRigBlockEntity.BUFFER; i++) {
            addSlot(new SlotItemHandler(items, DrillingRigBlockEntity.BUFFER_0 + i, BUFFER_X + (i % 6) * 18,
                    BUFFER_Y + (i / 6) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        MenuLayout.playerInventory(this::addSlot, inv, 8, INVENTORY_Y);
        addDataSlots(data);
    }

    private static int high(double watts) {
        return (int) (Math.max(0, Math.min(Math.round(watts), (1L << 30) - 1)) >>> 15);
    }

    private static int low(double watts) {
        return (int) (Math.max(0, Math.min(Math.round(watts), (1L << 30) - 1)) & 0x7FFF);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (rig == null) {
            return false;
        }
        switch (id) {
            case BUTTON_SMALLER -> rig.resize(-2);
            case BUTTON_BIGGER -> rig.resize(2);
            case BUTTON_MODE -> rig.toggleMode();
            case BUTTON_RESTART -> rig.restart();
            default -> {
                return false;
            }
        }
        return true;
    }

    public DrillingRigBlockEntity.Status status() {
        var values = DrillingRigBlockEntity.Status.values();
        return values[Math.floorMod(data.get(0), values.length)];
    }

    public double progress() {
        return data.get(1) / 1000.0;
    }

    public int depth() {
        return (short) data.get(2);
    }

    public int mined() {
        return (data.get(3) << 15) | (data.get(4) & 0x7FFF);
    }

    public double drawnWatts() {
        return ((long) data.get(5) << 15) | (data.get(6) & 0x7FFF);
    }

    public double ratedWatts() {
        return ((long) data.get(7) << 15) | (data.get(8) & 0x7FFF);
    }

    public int size() {
        return data.get(9);
    }

    public DrillingRigBlockEntity.Mode mode() {
        var values = DrillingRigBlockEntity.Mode.values();
        return values[Math.floorMod(data.get(10), values.length)];
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return MenuLayout.quickMove(this, player, this::moveItemStackTo, index,
                DrillingRigBlockEntity.SLOTS);
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) instanceof DrillingRigBlockEntity
                && player.distanceToSqr(pos.getCenter()) <= 64;
    }
}

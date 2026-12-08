package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.item.ProtectionItem;
import java.util.function.Supplier;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A two-terminal device placed in a cable run: supply on the back, load on the front ({@link #FACING}
 * points the way power flows, i.e. the way you look when placing it). Cables only connect to those two faces.
 */
public class InlineDeviceBlock extends TickingEntityBlock implements ElectricalBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Contacts closed. */
    public static final BooleanProperty ON = BooleanProperty.create("on");
    /** A lockout padlock is on it (held open). */
    public static final BooleanProperty LOCKED = BooleanProperty.create("locked");

    public enum Type {
        /** MCB: thermal-magnetic trip, right-click to switch / reset. */
        BREAKER(true),
        /** Cartridge fuse: blows once, replace it with a new fuse. */
        FUSE(true),
        /** Manual isolator switch. */
        ISOLATOR(false),
        /** Closed while it receives a redstone signal. */
        CONTACTOR(false),
        /** Counts the energy passing through. */
        METER(false),
        /**
         * Under-frequency load-shedding relay: opens when the supply frequency stays below its setting, closes
         * again once the frequency has recovered (later for lower settings, so loads come back in stages).
         */
        FREQUENCY_RELAY(false),
        /** Residual-current device (30 mA): trips when current leaks to earth through someone on its load side. */
        RCD(false),
        /** A light switch: right-click to switch the lights on its load side. */
        LIGHT_SWITCH(false),
        /** Photocell switch: closes at dusk and opens at dawn (a lighting circuit's dusk-to-dawn control). */
        PHOTOCELL(false),
        /**
         * Auto-recloser: an MV breaker that closes again after a trip (most line faults, a lightning flashover or a
         * branch blown against the line, clear once the power is off), up to three times before it locks out.
         */
        RECLOSER(true);

        public final boolean protective;

        Type(boolean protective) {
            this.protective = protective;
        }
    }

    private final Type type;
    private final VoltageClass voltageClass;

    public InlineDeviceBlock(Type type, Properties properties, Supplier<? extends BlockEntityType<?>> beType) {
        this(type, VoltageClass.LV, properties, beType);
    }

    /** MV / HV switchgear: the same devices, insulated for a higher class. */
    public InlineDeviceBlock(Type type, VoltageClass voltageClass, Properties properties,
                             Supplier<? extends BlockEntityType<?>> beType) {
        super(properties, beType);
        this.type = type;
        this.voltageClass = voltageClass;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ON, type != Type.CONTACTOR && type != Type.PHOTOCELL)
                .setValue(LOCKED, false));
    }

    public Type type() {
        return type;
    }

    public VoltageClass voltageClass() {
        return voltageClass;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ON, LOCKED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public VoltageClass terminalClass(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state,
                                      Direction side) {
        return voltageClass;
    }

    @Override
    public boolean connectsOn(BlockState state, Direction side) {
        Direction facing = state.getValue(FACING);
        return side == facing || side == facing.getOpposite();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof InlineDeviceBlockEntity device) {
            device.interact(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && state.getValue(LOCKED)) {
            Block.popResource(level, pos, new ItemStack(io.github.grumpydrago.kilovolt.registry.KVItems.PADLOCK.get()));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Devices with their own tooltip line (the others' items carry their rating instead). */
    private static final java.util.Set<String> TOOLTIPS = java.util.Set.of("light_switch", "photocell_switch",
            "pole_recloser", "dropout_fuse");

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context,
                                java.util.List<net.minecraft.network.chat.Component> tooltip,
                                net.minecraft.world.item.TooltipFlag flag) {
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(this).getPath();
        if (TOOLTIPS.contains(id)) {
            tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.kilovolt." + id + ".0")
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
            if (!id.endsWith("_switch")) {
                tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.kilovolt." + id + ".1")
                        .withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
            }
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (type == Type.FUSE && stack.getItem() instanceof ProtectionItem item && item.isFuse()) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof InlineDeviceBlockEntity device) {
                if (device.replaceFuse(ProtectionItem.spec(stack), player)) {
                    stack.consume(1, player);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
}

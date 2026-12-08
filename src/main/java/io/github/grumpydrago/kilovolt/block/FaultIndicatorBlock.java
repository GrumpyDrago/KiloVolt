package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.FaultIndicatorBlockEntity;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Fault passage indicator: clip it to the face of an insulator, connector or cable. It watches the current in what
 * it's clipped to; when that goes over its setting and the line then goes dead (protection cleared a fault beyond
 * it) it latches and shows red, so you can walk the line and find the fault between the last red one and the first
 * that isn't. It resets itself once the line has been back on for a minute. Right-click: setting; sneak: reset.
 */
public class FaultIndicatorBlock extends TickingEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty FAULT = BooleanProperty.create("fault");
    /** Drawn on the floor, pointing up. */
    static final AABB FLOOR_BOX = new AABB(5, 0, 5, 11, 7.6, 11);
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.values()) {
            SHAPES.put(d, MountedLightBlock.shape(FLOOR_BOX, MountedLightBlock.xRot(d),
                    MountedLightBlock.yRot(d, Direction.Axis.X)));
        }
    }

    public FaultIndicatorBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(FAULT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FAULT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected boolean comparatorOutput() {
        return true;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof FaultIndicatorBlockEntity fpi) {
            if (player.isShiftKeyDown()) {
                fpi.reset();
            } else {
                fpi.nextSetting();
            }
            player.displayClientMessage(fpi.statusMessage(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt.fault_indicator.0").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.fault_indicator.1").withStyle(ChatFormatting.DARK_GRAY));
    }
}

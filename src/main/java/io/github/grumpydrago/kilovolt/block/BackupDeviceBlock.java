package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.AtsBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.UpsBlockEntity;
import java.util.List;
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
 * Devices that keep a load powered when its supply fails. Supply in at the back, load out at the front
 * ({@link #FACING} is the way power flows, i.e. the way you look when placing it).
 * <ul>
 *   <li>UPS: a built-in battery takes over the load during an outage and recharges afterwards.</li>
 *   <li>Automatic Transfer Switch: a second (backup) supply comes in on the right-hand side; the load is
 *       switched to it when the main supply fails, and back once the main has been healthy for 5 s.</li>
 * </ul>
 */
public class BackupDeviceBlock extends TickingEntityBlock implements ElectricalBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** UPS on battery / ATS on the backup supply. */
    public static final BooleanProperty BACKUP = BooleanProperty.create("backup");

    public enum Kind { UPS, ATS }

    private final Kind kind;

    public BackupDeviceBlock(Kind kind, Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(BACKUP, false));
    }

    public Kind kind() {
        return kind;
    }

    /** The ATS's backup input: the right-hand side when looking the way power flows. */
    public static Direction backupSide(Direction facing) {
        return facing.getClockWise();
    }

    @Override
    protected boolean comparatorOutput() {
        return true;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, BACKUP);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public boolean connectsOn(BlockState state, Direction side) {
        Direction facing = state.getValue(FACING);
        return side == facing || side == facing.getOpposite() || (kind == Kind.ATS && side == backupSide(facing));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide) {
            if (level.getBlockEntity(pos) instanceof UpsBlockEntity ups) {
                player.displayClientMessage(ups.statusMessage(), true);
            } else if (level.getBlockEntity(pos) instanceof AtsBlockEntity ats) {
                player.displayClientMessage(ats.statusMessage(), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        String key = kind == Kind.UPS ? "ups" : "ats";
        tooltip.add(Component.translatable("tooltip.kilovolt." + key).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt." + key + ".faces").withStyle(ChatFormatting.DARK_GRAY));
    }
}

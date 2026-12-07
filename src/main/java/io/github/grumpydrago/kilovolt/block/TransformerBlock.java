package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.TransformerBlockEntity;
import io.github.grumpydrago.kilovolt.grid.Units;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A transformer. The primary (higher-voltage) winding connects through the back and top faces (top for
 * overhead lines via an insulator), the secondary through the front. {@link #FACING} is the way you look
 * when placing it, i.e. the way power normally flows. Transformers work both ways: feed the low side to
 * step up.
 *
 * <p>Distribution transformers have an off-circuit tap changer: right-click raises the secondary voltage one
 * step, sneak-right-click lowers it, only while de-energised. The power transformer has an on-load tap changer
 * with automatic voltage regulation.
 */
public class TransformerBlock extends TickingEntityBlock implements ElectricalBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public enum Kind implements StringRepresentable {
        /** Pole-mounted 11 kV / 230 V, 100 kVA (145 A a phase): a farm, a few houses, a workshop. */
        POLE("pole", 11_000, 230, 100_000, 0.02, 0.04, 2, 0.025, false),
        /** Pad-mounted 11 kV / 230 V, 1000 kVA (1450 A a phase): a street, a factory. */
        PAD("pad", 11_000, 230, 1_000_000, 0.012, 0.05, 2, 0.025, false),
        /** Substation 132 kV / 11 kV, 30 MVA, on-load tap changer with automatic voltage regulation. */
        POWER("power", 132_000, 11_000, 30_000_000, 0.005, 0.10, 8, 0.0125, true);

        private final String name;
        public final double primaryVolts;
        public final double secondaryVolts;
        public final double ratedVoltAmps;
        /** Winding resistance as a fraction of base impedance. */
        public final double resistanceFraction;
        /** Leakage reactance as a fraction of base impedance. */
        public final double reactanceFraction;
        /** Taps either side of the principal tap. */
        public final int taps;
        /** Secondary voltage change per tap. */
        public final double tapStep;
        /** On-load tap changer with AVR (otherwise off-circuit, manual). */
        public final boolean automatic;

        Kind(String name, double primaryVolts, double secondaryVolts, double ratedVoltAmps,
             double resistanceFraction, double reactanceFraction, int taps, double tapStep, boolean automatic) {
            this.name = name;
            this.primaryVolts = primaryVolts;
            this.secondaryVolts = secondaryVolts;
            this.ratedVoltAmps = ratedVoltAmps;
            this.resistanceFraction = resistanceFraction;
            this.reactanceFraction = reactanceFraction;
            this.taps = taps;
            this.tapStep = tapStep;
            this.automatic = automatic;
        }

        /** Primary / secondary voltage ratio at a tap (positive taps raise the secondary). */
        public double ratio(int tap) {
            return primaryVolts / secondaryVolts / (1 + tap * tapStep);
        }

        /** Series resistance referred to the secondary, ohms. */
        public double ohms() {
            return resistanceFraction * secondaryVolts * secondaryVolts / ratedVoltAmps;
        }

        /** Leakage reactance referred to the secondary, ohms. */
        public double reactance() {
            return reactanceFraction * secondaryVolts * secondaryVolts / ratedVoltAmps;
        }

        /** Secondary current rating, amps. */
        public double ratedAmps() {
            return ratedVoltAmps / secondaryVolts;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private static final Map<Kind, VoxelShape> SHAPES = Map.of(
            Kind.POLE, Shapes.or(Block.box(3, 0, 3, 13, 13, 13), Block.box(5, 13, 5, 11, 16, 11)),
            Kind.PAD, Block.box(0, 0, 0, 16, 14, 16),
            Kind.POWER, Shapes.block());

    private final Kind kind;

    public TransformerBlock(Kind kind, Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public Kind kind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(kind);
    }

    /** The front is the secondary (lower voltage); the back and top the primary. */
    @Override
    public io.github.grumpydrago.kilovolt.sim.VoltageClass terminalClass(net.minecraft.world.level.BlockGetter level,
            BlockPos pos, BlockState state, Direction side) {
        return io.github.grumpydrago.kilovolt.sim.VoltageClass.forVolts(
                side == state.getValue(FACING) ? kind.secondaryVolts : kind.primaryVolts);
    }

    /** Primary through the back and top, secondary through the front. */
    @Override
    public boolean connectsOn(BlockState state, Direction side) {
        Direction facing = state.getValue(FACING);
        return side == facing || side == facing.getOpposite() || side == Direction.UP;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt.transformer.rating", Units.voltAmps(kind.ratedVoltAmps),
                Units.volts(kind.primaryVolts), Units.volts(kind.secondaryVolts)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(kind.automatic ? "tooltip.kilovolt.transformer.taps_auto"
                : "tooltip.kilovolt.transformer.taps_manual", kind.taps,
                String.format(java.util.Locale.ROOT, "%.3g %%", kind.tapStep * 100))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.kilovolt.transformer.faces").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof TransformerBlockEntity transformer) {
            transformer.interact(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

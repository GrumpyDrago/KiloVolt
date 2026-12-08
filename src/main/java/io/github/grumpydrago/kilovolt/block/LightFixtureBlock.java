package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.EmergencyLightBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.LightFixtureBlockEntity;
import io.github.grumpydrago.kilovolt.item.BulbItem;
import io.github.grumpydrago.kilovolt.item.UpgradeItem;
import io.github.grumpydrago.kilovolt.sim.lighting.Bulb;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A light fitting. Right-click it with a lamp of the right socket to fit it (the old one comes back); sneak-use with
 * an empty hand takes the lamp out (careful: a lit filament lamp is hot); plain use shows what it's doing. Fittings
 * with a ballast take a Power Factor Corrector (the correction capacitor real fittings have). Its light level
 * follows the lamp's actual output, so a lamp at the end of a long cable glows dimmer.
 */
public class LightFixtureBlock extends DeviceBlock {
    /** The light level the fitting gives now (0: dark). */
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);
    public static final EnumProperty<Fixture.Glow> GLOW = EnumProperty.create("glow", Fixture.Glow.class);

    private final Fixture fixture;

    public LightFixtureBlock(Fixture fixture, Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties.lightLevel(s -> s.getValue(LIGHT)), type);
        this.fixture = fixture;
        registerDefaultState(stateDefinition.any().setValue(LIGHT, 0).setValue(GLOW, Fixture.Glow.WARM));
    }

    public Fixture fixture() {
        return fixture;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIGHT, GLOW);
    }

    @Override
    protected boolean comparatorOutput() {
        return true;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof LightFixtureBlockEntity light)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        Bulb bulb = BulbItem.bulbOf(stack);
        if (bulb != null && fixture.socket != null) {
            if (!level.isClientSide) {
                if (bulb.socket != fixture.socket) {
                    player.displayClientMessage(Component.translatable("message.kilovolt.light.wrong_socket",
                            Component.translatable("tooltip.kilovolt.bulb.socket." + fixture.socket.name()
                                    .toLowerCase(Locale.ROOT))).withStyle(ChatFormatting.GOLD), true);
                } else {
                    ItemStack old = light.swapBulb(stack.copyWithCount(1), player);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    give(player, old);
                    level.playSound(null, pos, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 0.6f, 1.6f);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (fixture.ballast && UpgradeItem.kindOf(stack) == UpgradeItem.Kind.POWER_FACTOR) {
            if (!level.isClientSide) {
                if (light.fitCapacitor()) {
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    player.displayClientMessage(Component.translatable("message.kilovolt.light.capacitor_fitted"),
                            true);
                } else {
                    player.displayClientMessage(Component.translatable("message.kilovolt.light.capacitor_already")
                            .withStyle(ChatFormatting.GOLD), true);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof EmergencyLightBlockEntity emergency) {
            player.displayClientMessage(emergency.statusMessage(), true);
            return InteractionResult.CONSUME;
        }
        if (!(level.getBlockEntity(pos) instanceof LightFixtureBlockEntity light)) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            ItemStack out = light.removeBulb(player);
            if (!out.isEmpty()) {
                give(player, out);
                level.playSound(null, pos, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 0.6f, 1.3f);
            }
            return InteractionResult.CONSUME;
        }
        if (state.getBlock() instanceof FloodlightBlock && state.hasProperty(FloodlightBlock.TILT)) {
            int tilt = (state.getValue(FloodlightBlock.TILT) + 1) % 4;
            level.setBlock(pos, state.setValue(FloodlightBlock.TILT, tilt), Block.UPDATE_ALL);
            player.displayClientMessage(Component.translatable("message.kilovolt.light.tilt",
                    FloodlightBlock.tiltDegrees(tilt)), true);
            return InteractionResult.CONSUME;
        }
        player.displayClientMessage(light.statusMessage(), true);
        return InteractionResult.CONSUME;
    }

    private static void give(Player player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof LightFixtureBlockEntity light) {
            for (ItemStack stack : light.contents()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.kilovolt." + fixture.id() + ".0").withStyle(ChatFormatting.GRAY));
        if (fixture.socket != null) {
            tooltip.add(Component.translatable("tooltip.kilovolt.light.takes", Component.translatable(
                    "tooltip.kilovolt.bulb.socket." + fixture.socket.name().toLowerCase(Locale.ROOT)))
                    .withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.kilovolt.light.use").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}

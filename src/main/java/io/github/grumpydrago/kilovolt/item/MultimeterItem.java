package io.github.grumpydrago.kilovolt.item;

import net.minecraft.nbt.CompoundTag;
import io.github.grumpydrago.kilovolt.blockentity.ElectricalBlockEntity;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.sim.Phase;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Right-click any KiloVolt block to read voltage, current, load and grid totals into chat. Sneak-right-click a
 * single-phase consumer to move it to the next phase (L1 → L2 → L3), for balancing; or a single-pole breaker (in
 * a cable run, or a board way) to move it, and what it feeds, to the next phase.
 */
public class MultimeterItem extends Item {
    public MultimeterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (context.getLevel() instanceof ServerLevel level && player != null && player.isShiftKeyDown()) {
            boolean modelled = GridManager.get(level).threePhase();
            net.minecraft.core.BlockPos pos = context.getClickedPos();
            var blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof io.github.grumpydrago.kilovolt.blockentity.DistributionBoardBlockEntity board) {
                int way = io.github.grumpydrago.kilovolt.block.DistributionBoardBlock.wayAt(level.getBlockState(pos), pos,
                        new net.minecraft.world.phys.BlockHitResult(context.getClickLocation(), context.getClickedFace(),
                                pos, context.isInside()));
                Phase phase = way >= 0 ? board.cycleWayPhase(way) : null;
                player.displayClientMessage(phase == null
                        ? Component.translatable("message.kilovolt.multimeter.way_phase_none")
                                .withStyle(ChatFormatting.GRAY)
                        : Component.translatable(modelled ? "message.kilovolt.multimeter.way_phase"
                                : "message.kilovolt.multimeter.way_phase_off", way + 1, phase.label())
                                .withStyle(ChatFormatting.YELLOW), true);
                return InteractionResult.SUCCESS;
            }
            if (blockEntity instanceof io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity device
                    && device.singlePole()) {
                Phase phase = device.cyclePolePhase();
                player.displayClientMessage(Component.translatable(modelled ? "message.kilovolt.multimeter.pole_phase"
                        : "message.kilovolt.multimeter.pole_phase_off", phase.label())
                        .withStyle(ChatFormatting.YELLOW), true);
                return InteractionResult.SUCCESS;
            }
            if (blockEntity instanceof ElectricalBlockEntity be) {
                Phase fixed = be.circuitPhase();
                if (fixed != null) {
                    player.displayClientMessage(Component.translatable("message.kilovolt.multimeter.phase_fixed",
                            fixed.label()).withStyle(ChatFormatting.GOLD), true);
                    return InteractionResult.SUCCESS;
                }
                Phase phase = be.cyclePhase();
                if (phase != null) {
                    player.displayClientMessage(Component.translatable(modelled
                                    ? "message.kilovolt.multimeter.phase" : "message.kilovolt.multimeter.phase_off",
                                    phase.label()).withStyle(ChatFormatting.YELLOW), true);
                    return InteractionResult.SUCCESS;
                }
            }
            player.displayClientMessage(Component.translatable("message.kilovolt.multimeter.phase_none")
                    .withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.SUCCESS;
        }
        if (context.getLevel() instanceof ServerLevel level && player != null) {
            CompoundTag reading = Readings.snapshot(level, context.getClickedPos());
            if (reading == null) {
                player.displayClientMessage(Component.translatable("message.kilovolt.multimeter.nothing")
                        .withStyle(ChatFormatting.GRAY), true);
            } else {
                player.sendSystemMessage(level.getBlockState(context.getClickedPos()).getBlock().getName()
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
                for (Component line : Readings.lines(reading, true)) {
                    player.sendSystemMessage(line);
                }
            }
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }
}

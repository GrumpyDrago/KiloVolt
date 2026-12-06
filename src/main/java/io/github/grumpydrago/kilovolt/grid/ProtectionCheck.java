package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.blockentity.DistributionBoardBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Warns a player who builds a circuit whose breaker or fuse is rated above the cable it feeds (the cable can
 * overheat before the protection trips). Checked a tick after placing a device, cable or connector, so the
 * new block is in the grid by then; the readouts show the same warning for as long as it's true.
 */
@EventBusSubscriber(modid = KiloVolt.MOD_ID)
public final class ProtectionCheck {
    private ProtectionCheck() {}

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof Player player) {
            BlockPos pos = event.getPos().immutable();
            level.getServer().execute(() -> warnAround(level, pos, player));
        }
    }

    /** Checks the devices at and next to {@code pos}, telling {@code player} about the first oversized one. */
    public static void warnAround(ServerLevel level, BlockPos pos, Player player) {
        Component warning = check(level, pos);
        for (Direction d : Direction.values()) {
            if (warning == null) {
                warning = check(level, pos.relative(d));
            }
        }
        if (warning != null) {
            player.displayClientMessage(warning, true);
        }
    }

    /** The oversized-protection warning for the device at {@code pos}, or null if there's nothing wrong. */
    public static Component check(ServerLevel level, BlockPos pos) {
        GridManager grid = GridManager.getIfPresent(level);
        if (grid == null || !level.isLoaded(pos)) {
            return null;
        }
        if (level.getBlockEntity(pos) instanceof InlineDeviceBlockEntity device && device.type().protective) {
            return Readings.oversized(device.spec(), grid.fedConductorAmps(device.loadKey()));
        }
        if (level.getBlockEntity(pos) instanceof DistributionBoardBlockEntity board) {
            for (int way = 0; way < io.github.grumpydrago.kilovolt.block.DistributionBoardBlock.WAYS; way++) {
                ProtectionSpec spec = board.waySpec(way);
                if (spec != null) {
                    Component warning = Readings.oversized(spec, grid.fedConductorAmps(board.wayKey(way)));
                    if (warning != null) {
                        return Component.translatable("message.kilovolt.board.way_warning", way + 1, warning);
                    }
                }
            }
        }
        return null;
    }
}

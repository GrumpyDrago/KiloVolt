package io.github.grumpydrago.kilovolt.network;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.compat.info.StructureGuide;
import io.github.grumpydrago.kilovolt.multiblock.MultiblockPattern;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server → client: the blocks a power station still needs around its controller, shown as ghost blocks (red
 * where something else is in the way). Sent when a player right-clicks an unformed controller.
 */
public record PreviewPayload(BlockPos controller, List<Ghost> ghosts) implements CustomPacketPayload {
    public static final Type<PreviewPayload> TYPE = new Type<>(KiloVolt.id("structure_preview"));
    /** More than this is not a preview any more. */
    public static final int MAX_GHOSTS = 2048;

    /** A block to place: what goes there, and whether something else is in the way. */
    public record Ghost(BlockPos pos, BlockState state, boolean blocked) {
        static final StreamCodec<ByteBuf, Ghost> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Ghost::pos,
                ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY), Ghost::state,
                ByteBufCodecs.BOOL, Ghost::blocked,
                Ghost::new);
    }

    public static final StreamCodec<ByteBuf, PreviewPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PreviewPayload::controller,
            Ghost.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_GHOSTS)), PreviewPayload::ghosts,
            PreviewPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** What's still missing around {@code controller} (facing into the structure). */
    public static List<Ghost> missing(ServerLevel level, BlockPos controller, Direction facing) {
        List<Ghost> out = new ArrayList<>();
        StructureGuide guide = StructureGuide.forController(level.getBlockState(controller).getBlock()).orElse(null);
        if (guide == null) {
            return out;
        }
        MultiblockPattern pattern = guide.pattern();
        pattern.forEachCell(controller, facing, (pos, letter) -> {
            Block block = guide.key().get(letter);
            if (block == null || out.size() >= MAX_GHOSTS || !level.isLoaded(pos)) {
                return;
            }
            BlockState here = level.getBlockState(pos);
            if (!here.is(block)) {
                out.add(new Ghost(pos.immutable(), block.defaultBlockState(), !here.canBeReplaced()));
            }
        });
        return out;
    }

    /** Sends {@code player} the preview for the controller at {@code controller}. */
    public static void send(ServerPlayer player, BlockPos controller, Direction facing) {
        PacketDistributor.sendToPlayer(player, new PreviewPayload(controller.immutable(),
                missing(player.serverLevel(), controller, facing)));
    }

    /** Set by the client renderer (no client classes referenced here). */
    public static volatile Consumer<PreviewPayload> clientHandler = p -> {};

    static void handle(PreviewPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}

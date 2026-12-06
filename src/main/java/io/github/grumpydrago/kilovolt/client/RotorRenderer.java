package io.github.grumpydrago.kilovolt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.GeneratorBlock;
import io.github.grumpydrago.kilovolt.blockentity.WindTurbineBlockEntity;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Draws the wind turbine's three blades, turning while it generates. The blade is one standalone model drawn
 * three times, 120° apart, around the hub at (8, 8) px on the block's front face (model drawn facing north).
 */
public final class RotorRenderer implements BlockEntityRenderer<WindTurbineBlockEntity> {
    public static final ModelResourceLocation BLADE =
            ModelResourceLocation.standalone(KiloVolt.id("block/wind_turbine_blade"));
    /** Degrees per tick at full speed (~1.7 rev/s: a small turbine near rated wind). */
    private static final float DEGREES_PER_TICK = 30f;

    public RotorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(WindTurbineBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof GeneratorBlock) || be.getLevel() == null) {
            return;
        }
        BakedModel blade = Minecraft.getInstance().getModelManager().getModel(BLADE);
        float angle = state.getValue(GeneratorBlock.ACTIVE)
                ? ((be.getLevel().getGameTime() % 360) + partialTick) * DEGREES_PER_TICK % 360f
                : 15f; // parked
        Direction facing = state.getValue(GeneratorBlock.FACING);

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot() + 180f));
        pose.translate(-0.5, 0, -0.5);
        for (int i = 0; i < 3; i++) {
            pose.pushPose();
            pose.translate(0.5, 0.5, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(angle + i * 120f));
            pose.translate(-0.5, -0.5, 0);
            Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                    buffers.getBuffer(Sheets.cutoutBlockSheet()), state, blade, 1f, 1f, 1f, light, overlay,
                    ModelData.EMPTY, RenderType.cutout());
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(WindTurbineBlockEntity be) {
        return new net.minecraft.world.phys.AABB(be.getBlockPos()).inflate(1.0);
    }

    @EventBusSubscriber(modid = KiloVolt.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {}

        @SubscribeEvent
        public static void models(ModelEvent.RegisterAdditional event) {
            event.register(BLADE);
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(KVBlockEntities.WIND_TURBINE.get(), RotorRenderer::new);
        }
    }
}

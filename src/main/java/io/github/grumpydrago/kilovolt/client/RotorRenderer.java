package io.github.grumpydrago.kilovolt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.GeneratorBlock;
import io.github.grumpydrago.kilovolt.block.PlantControllerBlock;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Draws a wind turbine's three blades, turning while it runs. The blade is one standalone model drawn three
 * times, 120° apart, around the hub at (8, 8) px on the block's front face (model drawn facing north), scaled
 * about the hub for the utility-scale turbine.
 */
public final class RotorRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {
    public static final ModelResourceLocation BLADE =
            ModelResourceLocation.standalone(KiloVolt.id("block/wind_turbine_blade"));

    private final float scale;
    private final float degreesPerTick;

    private RotorRenderer(float scale, float degreesPerTick) {
        this.scale = scale;
        this.degreesPerTick = degreesPerTick;
    }

    private static boolean spinning(BlockState state) {
        if (state.getBlock() instanceof GeneratorBlock) {
            return state.getValue(GeneratorBlock.ACTIVE);
        }
        return state.getBlock() instanceof PlantControllerBlock && state.getValue(PlantControllerBlock.FORMED);
    }

    private static Direction facing(BlockState state) {
        return state.getBlock() instanceof GeneratorBlock ? state.getValue(GeneratorBlock.FACING)
                : state.getValue(PlantControllerBlock.FACING);
    }

    @Override
    public void render(T be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof GeneratorBlock || state.getBlock() instanceof PlantControllerBlock)
                || be.getLevel() == null) {
            return;
        }
        BakedModel blade = Minecraft.getInstance().getModelManager().getModel(BLADE);
        float angle = spinning(state)
                ? ((be.getLevel().getGameTime() % 7200) + partialTick) * degreesPerTick % 360f
                : 15f; // parked
        Direction facing = facing(state);

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot() + 180f));
        pose.translate(-0.5, 0, -0.5);
        for (int i = 0; i < 3; i++) {
            pose.pushPose();
            pose.translate(0.5, 0.5, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(angle + i * 120f));
            pose.scale(scale, scale, 1f);
            pose.translate(-0.5, -0.5, 0);
            Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                    buffers.getBuffer(Sheets.cutoutBlockSheet()), state, blade, 1f, 1f, 1f, light, overlay,
                    ModelData.EMPTY, RenderType.cutout());
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(T be) {
        return new net.minecraft.world.phys.AABB(be.getBlockPos()).inflate(scale + 0.5);
    }

    @Override
    public boolean shouldRenderOffScreen(T be) {
        return scale > 1;
    }

    @Override
    public int getViewDistance() {
        return 128;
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
            // Small: ~1.7 rev/s near rated wind. Large: ~15 rpm, blades 5 blocks long.
            event.registerBlockEntityRenderer(KVBlockEntities.WIND_TURBINE.get(), c -> new RotorRenderer<>(1f, 30f));
            event.registerBlockEntityRenderer(KVBlockEntities.LARGE_WIND.get(), c -> new RotorRenderer<>(5f, 4.5f));
        }
    }
}

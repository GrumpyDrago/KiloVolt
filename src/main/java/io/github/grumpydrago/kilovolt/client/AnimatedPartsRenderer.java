package io.github.grumpydrago.kilovolt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Quaternionf;

/**
 * Draws the moving parts of the exported Blender models ({@link KVAnimations}): fans, rotors, flywheels,
 * rocking jaws, sliding heads. Parts turn while the block is running (an {@code active}, {@code formed},
 * {@code lit}, {@code on} or {@code powered} state that is true, or always for blocks with none of those) and
 * hold their rest pose otherwise. Parts follow the block's horizontal facing like the static model does.
 *
 * <p>Formed power stations are drawn whole from their controller (a {@code body} model plus its moving parts),
 * while their structure blocks are hidden (see {@link io.github.grumpydrago.kilovolt.block.PlantPart}).
 */
public final class AnimatedPartsRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {
    /** Blender animated at 24 frames a second; Minecraft ticks 20 times a second. */
    private static final float FRAMES_PER_TICK = 24f / 20f;
    private static final Set<String> RUNNING = Set.of("active", "formed", "lit", "on", "powered");
    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH,
            Direction.WEST, Direction.EAST};
    private static final Map<String, ModelResourceLocation> MODELS = new HashMap<>();

    static ModelResourceLocation model(String part) {
        return MODELS.computeIfAbsent(part, p -> ModelResourceLocation.standalone(KiloVolt.id("block/anim/" + p)));
    }

    private static String id(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
    }

    private static boolean running(BlockState state) {
        boolean sawFlag = false;
        for (Property<?> property : state.getProperties()) {
            if (property instanceof BooleanProperty flag && RUNNING.contains(flag.getName())) {
                sawFlag = true;
                if (state.getValue(flag)) {
                    return true;
                }
            }
        }
        return !sawFlag;
    }

    private static Direction facing(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property instanceof DirectionProperty dir && dir.getName().equals("facing")) {
                Direction d = state.getValue(dir);
                return d.getAxis().isHorizontal() ? d : null;
            }
        }
        return null;
    }

    @Override
    public void render(T be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        KVAnimations.Block anim = KVAnimations.BLOCKS.get(id(state));
        if (anim == null || be.getLevel() == null) {
            return;
        }
        boolean controller = state.getBlock() instanceof io.github.grumpydrago.kilovolt.block.PlantControllerBlock;
        if (anim.body() != null && !(controller && state.getValue(
                io.github.grumpydrago.kilovolt.block.PlantControllerBlock.FORMED))) {
            return; // a whole station: only drawn once it's formed
        }
        boolean moving = anim.always() || running(state);
        float frame = moving ? ((be.getLevel().getGameTime() % 72_000L) + partialTick) * FRAMES_PER_TICK : 0f;
        VertexConsumer buffer = buffers.getBuffer(Sheets.cutoutBlockSheet());
        RandomSource random = RandomSource.create(42L);

        pose.pushPose();
        Direction facing = facing(state);
        if (facing != null && controller) {
            facing = facing.getOpposite(); // controllers face into their structure; the model's front is the controller's
        }
        if (anim.body() != null && facing != null) {
            // the station is lit from where the player stands, in front of the controller
            int front = net.minecraft.client.renderer.LevelRenderer.getLightColor(be.getLevel(),
                    be.getBlockPos().relative(facing));
            light = net.minecraft.client.renderer.LightTexture.pack(
                    Math.max(net.minecraft.client.renderer.LightTexture.block(light),
                            net.minecraft.client.renderer.LightTexture.block(front)),
                    Math.max(net.minecraft.client.renderer.LightTexture.sky(light),
                            net.minecraft.client.renderer.LightTexture.sky(front)));
        }
        if (facing != null) {  // same turn the blockstate gives the static model (drawn facing north)
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot() + 180f));
            pose.translate(-0.5, 0, -0.5);
        }
        if (anim.body() != null) {
            BakedModel body = Minecraft.getInstance().getModelManager().getModel(model(anim.body()));
            for (Direction side : SIDES) {
                for (BakedQuad quad : body.getQuads(state, side, random, ModelData.EMPTY, RenderType.cutout())) {
                    buffer.putBulkData(pose.last(), quad, 1f, 1f, 1f, 1f, light, overlay, true);
                }
            }
        }
        List<KVAnimations.Part> parts = anim.parts();
        for (int i = 0; i < parts.size(); i++) {
            pose.pushPose();
            for (int link : chain(parts, i)) {
                apply(pose, parts.get(link), frame);
            }
            BakedModel model = Minecraft.getInstance().getModelManager().getModel(model(parts.get(i).model()));
            for (Direction side : SIDES) {
                for (BakedQuad quad : model.getQuads(state, side, random, ModelData.EMPTY, RenderType.cutout())) {
                    // keep the OBJ material colours baked into the quad, and its emissive light for glowing parts
                    buffer.putBulkData(pose.last(), quad, 1f, 1f, 1f, 1f, light, overlay, true);
                }
            }
            pose.popPose();
        }
        pose.popPose();
    }

    /** Indices from the outermost parent down to {@code i} (parent transforms apply first). */
    private static List<Integer> chain(List<KVAnimations.Part> parts, int i) {
        List<Integer> out = new ArrayList<>();
        for (int at = i; at >= 0; at = parts.get(at).parent()) {
            out.add(0, at);
        }
        return out;
    }

    private static void apply(PoseStack pose, KVAnimations.Part p, float frame) {
        float px = p.px() / 16f;
        float py = p.py() / 16f;
        float pz = p.pz() / 16f;
        switch (p.kind()) {
            case 0, 1 -> {
                float angle = p.kind() == 0 ? p.a() * frame : p.a() + p.b() * (float) Math.sin(p.c() * frame + p.d());
                pose.translate(px, py, pz);
                pose.mulPose(new Quaternionf().rotationAxis(angle, p.ax(), p.ay(), p.az()));
                pose.translate(-px, -py, -pz);
            }
            default -> {
                // sliding: Blender amplitude is in blocks; offset from the exported rest position
                float offset = p.b() * (float) Math.sin(p.c() * frame + p.d());
                pose.translate(p.ax() * offset, p.ay() * offset, p.az() * offset);
            }
        }
    }

    @Override
    public AABB getRenderBoundingBox(T be) {
        KVAnimations.Block anim = KVAnimations.BLOCKS.get(id(be.getBlockState()));
        float reach = anim == null ? 0.5f : Math.max(0.5f, anim.reach());
        return new AABB(be.getBlockPos()).inflate(reach);
    }

    @Override
    public boolean shouldRenderOffScreen(T be) {
        KVAnimations.Block anim = KVAnimations.BLOCKS.get(id(be.getBlockState()));
        return anim != null && anim.reach() > 1.5f;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @EventBusSubscriber(modid = KiloVolt.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {}

        /** Block entity types whose blocks have moving parts. */
        private static List<Supplier<? extends BlockEntityType<?>>> types() {
            return List.of(KVBlockEntities.CREATIVE_GENERATOR, KVBlockEntities.FE_LOAD_BANK,
                    KVBlockEntities.TRANSFORMER, KVBlockEntities.INLINE_DEVICE, KVBlockEntities.UPS,
                    KVBlockEntities.GRID_MONITOR, KVBlockEntities.WIND_TURBINE, KVBlockEntities.MICRO_HYDRO,
                    KVBlockEntities.GEOTHERMAL, KVBlockEntities.BIOMASS_GENERATOR, KVBlockEntities.DIESEL_GENERATOR,
                    KVBlockEntities.LARGE_WIND, KVBlockEntities.BESS, KVBlockEntities.ELECTRIC_MACHINE,
                    KVBlockEntities.ELECTRIC_PUMP, KVBlockEntities.GAS_TURBINE, KVBlockEntities.STEAM_PLANT,
                    KVBlockEntities.HYDRO_PLANT, KVBlockEntities.LARGE_ARC_FURNACE,
                    KVBlockEntities.FUEL_CELL);
        }

        @SubscribeEvent
        public static void models(ModelEvent.RegisterAdditional event) {
            for (KVAnimations.Block block : KVAnimations.BLOCKS.values()) {
                if (block.body() != null) {
                    event.register(model(block.body()));
                }
                for (KVAnimations.Part part : block.parts()) {
                    event.register(model(part.model()));
                }
            }
        }

        @SubscribeEvent
        @SuppressWarnings({"unchecked", "rawtypes"})
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            for (Supplier<? extends BlockEntityType<?>> type : types()) {
                event.registerBlockEntityRenderer((BlockEntityType) type.get(), c -> new AnimatedPartsRenderer<>());
            }
        }
    }
}

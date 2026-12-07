package io.github.grumpydrago.kilovolt.registry;

import io.github.grumpydrago.kilovolt.KiloVolt;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * KiloVolt's process gases: hydrogen (from the electrolyser, a fuel) and chlorine (from the chlor-alkali cell, for
 * PVC). They live in tanks, pipes and buckets only: a gas can't be poured out into the world, so the bucket
 * refuses to place it (it isn't a flowing fluid) and stays full.
 */
public final class KVFluids {
    private KVFluids() {}

    public static final DeferredRegister<FluidType> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, KiloVolt.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, KiloVolt.MOD_ID);

    /** A gas: its type, the fluid, its bucket, and the tint the client draws it with. */
    public record Gas(String name, DeferredHolder<FluidType, FluidType> type, DeferredHolder<Fluid, GasFluid> fluid,
                      DeferredItem<BucketItem> bucket, int tint) {}

    public static final Gas HYDROGEN = gas("hydrogen", 0xD0E8F4FF, -90, 300);
    public static final Gas CHLORINE = gas("chlorine", 0xD0C8E05A, 3, 300);
    public static final List<Gas> GASES = List.of(HYDROGEN, CHLORINE);

    @SuppressWarnings("unchecked")
    private static Gas gas(String name, int tint, int density, int temperature) {
        DeferredHolder<FluidType, FluidType> type = TYPES.register(name, () -> new FluidType(FluidType.Properties
                .create().descriptionId("fluid_type.kilovolt." + name).density(density).viscosity(20)
                .temperature(temperature).canSwim(false).canDrown(false).canPushEntity(false).canHydrate(false)
                .canExtinguish(false).canConvertToSource(false).supportsBoating(false)));
        DeferredItem<BucketItem>[] bucket = new DeferredItem[1];
        DeferredHolder<Fluid, GasFluid> fluid = FLUIDS.register(name,
                () -> new GasFluid(type, () -> bucket[0].get()));
        bucket[0] = KVItems.ITEMS.register(name + "_bucket", () -> new BucketItem(fluid.get(),
                new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
        return new Gas(name, type, fluid, bucket[0], tint);
    }

    /** Forces class loading so the gases register with the rest (called from the mod constructor). */
    public static void init() {}

    /** A fluid with no world form: tanks, pipes and buckets only. */
    public static final class GasFluid extends Fluid {
        private final Supplier<FluidType> type;
        private final Supplier<Item> bucket;

        GasFluid(Supplier<FluidType> type, Supplier<Item> bucket) {
            this.type = type;
            this.bucket = bucket;
        }

        @Override
        public FluidType getFluidType() {
            return type.get();
        }

        @Override
        public Item getBucket() {
            return bucket.get();
        }

        @Override
        protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid fluid,
                                            Direction direction) {
            return true;
        }

        @Override
        protected Vec3 getFlow(BlockGetter level, BlockPos pos, FluidState state) {
            return Vec3.ZERO;
        }

        @Override
        public int getTickDelay(LevelReader level) {
            return 0;
        }

        @Override
        protected float getExplosionResistance() {
            return 0;
        }

        @Override
        public float getHeight(FluidState state, BlockGetter level, BlockPos pos) {
            return 0;
        }

        @Override
        public float getOwnHeight(FluidState state) {
            return 0;
        }

        @Override
        protected BlockState createLegacyBlock(FluidState state) {
            return Blocks.AIR.defaultBlockState();
        }

        /** A "source" so recipe viewers list it (they skip flowing fluids); it never exists in the world anyway. */
        @Override
        public boolean isSource(FluidState state) {
            return true;
        }

        @Override
        public int getAmount(FluidState state) {
            return 8;
        }

        @Override
        public VoxelShape getShape(FluidState state, BlockGetter level, BlockPos pos) {
            return Shapes.empty();
        }
    }
}

package io.github.grumpydrago.kilovolt.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.grumpydrago.kilovolt.registry.KVRecipeTypes;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import io.github.grumpydrago.kilovolt.sim.renewables.FuelBurner;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;

/**
 * A recipe for an electric machine: up to two item inputs (with counts, in any slot) and optionally a fluid;
 * an item, a fluid, or both out, maybe with a byproduct by chance; and the electrical energy it takes. The
 * machine draws its rated power from the grid; a weak supply only makes it slower.
 *
 * <pre>
 * { "type": "kilovolt:flotation",
 *   "ingredients": [ { "item": "kilovolt:crushed_copper_ore", "count": 2 } ],
 *   "fluid": { "tag": "c:water", "amount": 250 },
 *   "result": { "id": "kilovolt:copper_concentrate", "count": 3 },
 *   "byproduct": { "item": { "id": "minecraft:gold_nugget" }, "chance": 0.15 },
 *   "energy": 60000 }                                    (joules)
 * </pre>
 * {@code "fluid_result": { "id": ..., "amount": ... }} adds a fluid product, and {@code "fuel_scaled": true} scales
 * the energy with the server's fuel energy scale (for fuels made from electricity, so they can never give back
 * more than they took).
 */
public record ElectricRecipe(Machine machine, List<SizedIngredient> ingredients,
                             Optional<SizedFluidIngredient> fluid, ItemStack result, Optional<Byproduct> byproduct,
                             FluidStack fluidResult, double energy, boolean fuelScaled)
        implements Recipe<MachineInput> {

    /** A second product that comes out some of the time. */
    public record Byproduct(ItemStack item, float chance) {
        public static final Codec<Byproduct> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStack.STRICT_CODEC.fieldOf("item").forGetter(Byproduct::item),
                Codec.floatRange(0, 1).optionalFieldOf("chance", 1f).forGetter(Byproduct::chance)
        ).apply(i, Byproduct::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Byproduct> STREAM_CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC, Byproduct::item, ByteBufCodecs.FLOAT, Byproduct::chance, Byproduct::new);
    }

    /** What sparks or bubbles while a machine works. */
    public enum Effect { SPARKS, BUBBLES, SMOKE, DUST, NONE }

    /**
     * The machines: block name, recipe type, rated draw, supply class, and the tanks they have (mB, 0 = none).
     * Machines above about 23 kW are more than heavy LV cable can carry on one phase (100 A at 230 V), so they take
     * 11 kV. On three phases heavy LV would carry 69 kW, but the 50 kW machines stay at 11 kV: worlds can run with
     * the phases turned off (one 230 V phase), and they are the polymer and silicon tier's step up to 11 kV.
     */
    public enum Machine {
        /** Silicon, steel, electrical steel, calcium carbide: a small electric arc furnace. */
        ARC_FURNACE("arc_furnace", "arc_furnace", 20_000, VoltageClass.LV, 0, 0, Effect.SPARKS),
        /** Hall–Héroult aluminium and electrowinning. */
        ELECTROLYTIC_CELL("electrolytic_cell", "electrolysis", 20_000, VoltageClass.LV, 0, 0, Effect.BUBBLES),
        /** Ore to crushed ore, dandelions to latex, rock salt to salt. */
        JAW_CRUSHER("jaw_crusher", "crushing", 5_000, VoltageClass.LV, 0, 0, Effect.DUST),
        /** Any furnace recipe, twice as fast, plus calcining and vulcanising. */
        INDUCTION_FURNACE("induction_furnace", "induction_smelting", 10_000, VoltageClass.LV, 0, 0, Effect.SMOKE),
        /** Ingots to wire. */
        WIRE_DRAWING_MACHINE("wire_drawing_machine", "wire_drawing", 5_000, VoltageClass.LV, 0, 0, Effect.NONE),
        /** Crushed ore to concentrate (and a byproduct) in water. */
        FLOTATION_CELL("flotation_cell", "flotation", 10_000, VoltageClass.LV, 8_000, 0, Effect.BUBBLES),
        /** Ingots to sheets, electrical steel to laminations. */
        ROLLING_MILL("rolling_mill", "rolling", 15_000, VoltageClass.LV, 0, 0, Effect.NONE),
        /** Wire and laminations to coils. */
        COIL_WINDER("coil_winder", "coil_winding", 3_000, VoltageClass.LV, 0, 0, Effect.NONE),
        /** Wire and rubber or PVC to cable. */
        CABLE_EXTRUDER("cable_extruder", "cable_extrusion", 10_000, VoltageClass.LV, 0, 0, Effect.SMOKE),
        /** Water to hydrogen. */
        HYDROGEN_ELECTROLYSER("hydrogen_electrolyser", "water_electrolysis", 20_000, VoltageClass.LV, 8_000, 8_000,
                Effect.BUBBLES),
        /** Brine to chlorine and caustic soda (membrane cell). */
        CHLOR_ALKALI_CELL("chlor_alkali_cell", "chlor_alkali", 100_000, VoltageClass.MV, 8_000, 8_000,
                Effect.BUBBLES),
        /** Calcium carbide and chlorine to PVC (the acetylene route). */
        POLYMER_REACTOR("polymer_reactor", "polymerisation", 50_000, VoltageClass.MV, 8_000, 0, Effect.SMOKE),
        /** Silicon to single-crystal boules (Czochralski). */
        CRYSTAL_PULLER("crystal_puller", "crystal_growing", 50_000, VoltageClass.MV, 0, 0, Effect.NONE),
        /** Boules to wafers. */
        WAFER_SAW("wafer_saw", "wafer_sawing", 5_000, VoltageClass.LV, 0, 0, Effect.DUST),
        /** Wafers and copper to circuit boards and solar cells. */
        PCB_ETCHER("pcb_etcher", "pcb_etching", 10_000, VoltageClass.LV, 0, 0, Effect.NONE),
        /** Battery cells, modules and racks. */
        BATTERY_ASSEMBLER("battery_assembler", "battery_assembly", 20_000, VoltageClass.LV, 8_000, 0, Effect.NONE);

        public final String block;
        public final String recipeId;
        public final double ratedWatts;
        public final VoltageClass voltageClass;
        public final int inputTank;
        public final int outputTank;
        public final Effect effect;

        Machine(String block, String recipeId, double ratedWatts, VoltageClass voltageClass, int inputTank,
                int outputTank, Effect effect) {
            this.block = block;
            this.recipeId = recipeId;
            this.ratedWatts = ratedWatts;
            this.voltageClass = voltageClass;
            this.inputTank = inputTank;
            this.outputTank = outputTank;
            this.effect = effect;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public RecipeType<ElectricRecipe> type() {
            return KVRecipeTypes.type(this);
        }

        public RecipeSerializer<ElectricRecipe> serializer() {
            return KVRecipeTypes.serializer(this);
        }

        /** Runs vanilla furnace recipes too. */
        public boolean smelts() {
            return this == INDUCTION_FURNACE;
        }

        public boolean hasFluids() {
            return inputTank > 0 || outputTank > 0;
        }

        /** System voltage it is fed at. */
        public double volts() {
            return voltageClass.systemVolts();
        }

        /**
         * Starting current as a multiple of the running current: motor-driven machines draw several times their
         * rating for a moment while they spin up (1 = no inrush).
         */
        public double inrushMultiple() {
            return switch (this) {
                case ROLLING_MILL -> 7;
                case JAW_CRUSHER -> 6;
                case WIRE_DRAWING_MACHINE, CABLE_EXTRUDER -> 5;
                case FLOTATION_CELL, COIL_WINDER, WAFER_SAW -> 4;
                case BATTERY_ASSEMBLER -> 3;
                default -> 1;
            };
        }

        /**
         * Lagging power factor at full load: induction motors about 0.8, an arc furnace 0.75, rectifier-fed cells
         * 0.9, induction heating (with its own tuning capacitors) and resistive heat near 1.
         */
        public double powerFactor() {
            return switch (this) {
                case ARC_FURNACE -> 0.75;
                case JAW_CRUSHER, WIRE_DRAWING_MACHINE, FLOTATION_CELL, ROLLING_MILL, WAFER_SAW -> 0.8;
                case COIL_WINDER, CABLE_EXTRUDER, POLYMER_REACTOR, BATTERY_ASSEMBLER -> 0.85;
                case ELECTROLYTIC_CELL, HYDROGEN_ELECTROLYSER, CHLOR_ALKALI_CELL -> 0.9;
                case INDUCTION_FURNACE, CRYSTAL_PULLER, PCB_ETCHER -> 0.95;
            };
        }

        /** Takes all three phases: everything over 7.4 kW (32 A single-phase) and everything at 11 kV. */
        public boolean threePhase() {
            return ratedWatts > THREE_PHASE_ABOVE_WATTS || voltageClass != VoltageClass.LV;
        }

        /**
         * A single-phase machine that a full set of speed upgrades takes past the single-phase limit: it can be wired
         * to all three phases, and needs to be for those upgrades to work.
         */
        public boolean canNeedThreePhase() {
            return !threePhase() && ratedWatts * Math.pow(io.github.grumpydrago.kilovolt.item.UpgradeItem.Kind.SPEED.power,
                    io.github.grumpydrago.kilovolt.blockentity.MachineHost.UPGRADE_SLOTS) > THREE_PHASE_ABOVE_WATTS;
        }

        /** The machine's block item. */
        public net.minecraft.world.item.Item item() {
            return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                    io.github.grumpydrago.kilovolt.KiloVolt.id(block));
        }
    }

    public static final int MAX_INPUTS = 2;
    /** Above this, a machine takes a three-phase supply (32 A at 230 V). */
    public static final double THREE_PHASE_ABOVE_WATTS = 7_400;

    /** Energy of a vanilla furnace recipe in the induction furnace (5 s at 10 kW). */
    public static final double SMELTING_JOULES = 50_000;

    public ElectricRecipe {
        if (ingredients.size() > MAX_INPUTS) {
            throw new IllegalArgumentException("at most 2 ingredients");
        }
        if (ingredients.isEmpty() && fluid.isEmpty()) {
            throw new IllegalArgumentException("needs an ingredient or a fluid");
        }
        if (result.isEmpty() && fluidResult.isEmpty()) {
            throw new IllegalArgumentException("needs a result or a fluid result");
        }
        ingredients = List.copyOf(ingredients);
    }

    /** An item-only recipe (the common case). */
    public ElectricRecipe(Machine machine, List<SizedIngredient> ingredients, ItemStack result, double energy) {
        this(machine, ingredients, Optional.empty(), result, Optional.empty(), FluidStack.EMPTY, energy, false);
    }

    /** The energy it takes on this server, J (see {@code fuel_scaled}). */
    public double joules() {
        return fuelScaled ? energy * FuelBurner.scale() / FuelBurner.DEFAULT_SCALE : energy;
    }

    /** Seconds at full power. */
    public double seconds() {
        return joules() / machine.ratedWatts;
    }

    public @Nullable SizedFluidIngredient fluidOrNull() {
        return fluid.orElse(null);
    }

    /** Fluid it needs per operation, mB (0 = none). */
    public int fluidAmount() {
        return fluid.map(SizedFluidIngredient::amount).orElse(0);
    }

    /** Rolls the byproduct: a copy of its stack, or empty. */
    public ItemStack rollByproduct(RandomSource random, double chanceFactor) {
        if (byproduct.isEmpty() || random.nextFloat() >= Math.min(1, byproduct.get().chance() * chanceFactor)) {
            return ItemStack.EMPTY;
        }
        return byproduct.get().item().copy();
    }

    public ItemStack rollByproduct(RandomSource random) {
        return byproduct.filter(b -> random.nextFloat() < b.chance()).map(b -> b.item().copy()).orElse(ItemStack.EMPTY);
    }

    /** "200 kJ at 20 kW · 10 s", for recipe viewers and the guide. */
    public net.minecraft.network.chat.Component info() {
        return info(joules(), machine.ratedWatts);
    }

    public static net.minecraft.network.chat.Component info(double joules, double watts) {
        return net.minecraft.network.chat.Component.translatable("info.kilovolt.machine.energy",
                io.github.grumpydrago.kilovolt.grid.Units.energy(joules),
                io.github.grumpydrago.kilovolt.grid.Units.watts(watts),
                io.github.grumpydrago.kilovolt.grid.Units.seconds(joules / watts));
    }

    /** Every loaded recipe of {@code machine}'s type. */
    public static List<ElectricRecipe> all(net.minecraft.world.item.crafting.RecipeManager recipes, Machine machine) {
        return recipes.getAllRecipesFor(machine.type()).stream().map(h -> h.value()).toList();
    }

    /** Every ingredient is met by a different slot (any order), and the fluid is there. */
    @Override
    public boolean matches(MachineInput input, Level level) {
        return slotsFor(input) != null && fluidMatches(input.fluid());
    }

    /** The tank holds the right fluid, and enough of it. */
    public boolean fluidMatches(FluidStack tank) {
        return fluid.isEmpty() || (fluid.get().ingredient().test(tank) && tank.getAmount() >= fluid.get().amount());
    }

    /** The fluid is the right kind (there may not be enough yet). */
    public boolean fluidKindMatches(FluidStack tank) {
        return fluid.isEmpty() || (!tank.isEmpty() && fluid.get().ingredient().test(tank));
    }

    /** For each ingredient, the slot that supplies it; null if they aren't all there. */
    public int @Nullable [] slotsFor(MachineInput input) {
        int[] slots = new int[ingredients.size()];
        boolean[] used = new boolean[input.size()];
        for (int i = 0; i < ingredients.size(); i++) {
            slots[i] = -1;
            for (int s = 0; s < input.size(); s++) {
                if (!used[s] && ingredients.get(i).test(input.getItem(s))) {
                    used[s] = true;
                    slots[i] = s;
                    break;
                }
            }
            if (slots[i] < 0) {
                return null;
            }
        }
        // Nothing else may sit in the input (it would never be used up).
        for (int s = 0; s < input.size(); s++) {
            if (!used[s] && !input.getItem(s).isEmpty()) {
                return null;
            }
        }
        return slots;
    }

    /** Whether {@code stack} is part of this recipe (for hoppers and hands putting things in). */
    public boolean uses(ItemStack stack) {
        for (SizedIngredient ing : ingredients) {
            if (ing.ingredient().test(stack)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public ItemStack assemble(MachineInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        ingredients.forEach(i -> list.add(i.ingredient()));
        return list;
    }

    @Override
    public boolean isSpecial() {
        return true; // not in the vanilla recipe book
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return machine.serializer();
    }

    @Override
    public RecipeType<?> getType() {
        return machine.type();
    }

    /** One serializer per machine (the machine isn't written in the JSON: the recipe type says it). */
    public static final class Serializer implements RecipeSerializer<ElectricRecipe> {
        private final MapCodec<ElectricRecipe> codec;
        private final StreamCodec<RegistryFriendlyByteBuf, ElectricRecipe> stream;

        /** The JSON fields, before checking that the recipe has something in and something out. */
        private record Raw(List<SizedIngredient> ingredients, Optional<SizedFluidIngredient> fluid,
                           Optional<ItemStack> result, Optional<Byproduct> byproduct,
                           Optional<FluidStack> fluidResult, double energy, boolean fuelScaled) {
            Raw withoutEmpties() {
                return new Raw(ingredients, fluid, result.filter(s -> !s.isEmpty()), byproduct,
                        fluidResult.filter(f -> !f.isEmpty()), energy, fuelScaled);
            }

            static Raw of(ElectricRecipe r) {
                return new Raw(r.ingredients(), r.fluid(),
                        r.result().isEmpty() ? Optional.empty() : Optional.of(r.result()), r.byproduct(),
                        r.fluidResult().isEmpty() ? Optional.empty() : Optional.of(r.fluidResult()), r.energy(),
                        r.fuelScaled());
            }
        }

        public Serializer(Machine machine) {
            MapCodec<Raw> fields = RecordCodecBuilder.mapCodec(i -> i.group(
                    SizedIngredient.FLAT_CODEC.listOf(0, MAX_INPUTS).optionalFieldOf("ingredients", List.of())
                            .forGetter(Raw::ingredients),
                    SizedFluidIngredient.FLAT_CODEC.optionalFieldOf("fluid").forGetter(Raw::fluid),
                    // Empty ({} or air) reads as absent, which is what script tools write for "no item".
                    ItemStack.OPTIONAL_CODEC.optionalFieldOf("result").forGetter(Raw::result),
                    Byproduct.CODEC.optionalFieldOf("byproduct").forGetter(Raw::byproduct),
                    FluidStack.OPTIONAL_CODEC.optionalFieldOf("fluid_result").forGetter(Raw::fluidResult),
                    Codec.doubleRange(1, 1e12).fieldOf("energy").forGetter(Raw::energy),
                    Codec.BOOL.optionalFieldOf("fuel_scaled", false).forGetter(Raw::fuelScaled)
            ).apply(i, Raw::new));
            // A recipe with nothing in or nothing out is refused with a message rather than an exception.
            this.codec = fields.xmap(Raw::withoutEmpties, raw -> raw).flatXmap(raw -> {
                if (raw.ingredients().isEmpty() && raw.fluid().isEmpty()) {
                    return DataResult.error(() -> "needs ingredients or a fluid");
                }
                if (raw.result().isEmpty() && raw.fluidResult().isEmpty()) {
                    return DataResult.error(() -> "needs a result or a fluid_result");
                }
                return DataResult.success(new ElectricRecipe(machine, raw.ingredients(), raw.fluid(),
                        raw.result().orElse(ItemStack.EMPTY), raw.byproduct(),
                        raw.fluidResult().orElse(FluidStack.EMPTY), raw.energy(), raw.fuelScaled()));
            }, r -> DataResult.success(Raw.of(r)));
            this.stream = new StreamCodec<>() {
                @Override
                public ElectricRecipe decode(RegistryFriendlyByteBuf buf) {
                    List<SizedIngredient> ings = new ArrayList<>(
                            SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_INPUTS)).decode(buf));
                    Optional<SizedFluidIngredient> fluid = ByteBufCodecs.optional(SizedFluidIngredient.STREAM_CODEC)
                            .decode(buf);
                    ItemStack result = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                    Optional<Byproduct> by = ByteBufCodecs.optional(Byproduct.STREAM_CODEC).decode(buf);
                    FluidStack fluidOut = FluidStack.OPTIONAL_STREAM_CODEC.decode(buf);
                    double energy = buf.readDouble();
                    boolean scaled = buf.readBoolean();
                    return new ElectricRecipe(machine, ings, fluid, result, by, fluidOut, energy, scaled);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, ElectricRecipe r) {
                    SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_INPUTS)).encode(buf, r.ingredients());
                    ByteBufCodecs.optional(SizedFluidIngredient.STREAM_CODEC).encode(buf, r.fluid());
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.result());
                    ByteBufCodecs.optional(Byproduct.STREAM_CODEC).encode(buf, r.byproduct());
                    FluidStack.OPTIONAL_STREAM_CODEC.encode(buf, r.fluidResult());
                    buf.writeDouble(r.energy());
                    buf.writeBoolean(r.fuelScaled());
                }
            };
        }

        @Override
        public MapCodec<ElectricRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ElectricRecipe> streamCodec() {
            return stream;
        }
    }
}

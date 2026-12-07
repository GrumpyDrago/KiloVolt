package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.progression.Milestone;
import io.github.grumpydrago.kilovolt.progression.MilestoneTrigger;
import io.github.grumpydrago.kilovolt.registry.KVDamageTypes;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import java.util.function.Consumer;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.DamagePredicate;
import net.minecraft.advancements.critereon.DamageSourcePredicate;
import net.minecraft.advancements.critereon.EntityHurtPlayerTrigger;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.advancements.critereon.TagPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.data.AdvancementProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

/** The KiloVolt advancement tree: from a first cable, through refining, to running a power system. */
final class KVAdvancements implements AdvancementProvider.AdvancementGenerator {
    /** Every advancement id, in tree order, for the language file. */
    static final String[] IDS = {"root", "safety", "shocked", "lockout", "dressed", "outlet", "arc_furnace",
            "silicon", "solar", "steel", "electrical_steel", "transformer", "electrolysis", "aluminium", "mv_cable",
            "hv_line", "batteries", "powerhouse", "black_start", "megawatt", "synchronised", "load_shed",
            "plant_tripped", "lightning_clamped", "crusher", "flotation", "rubber", "pvc", "wafer",
            "advanced_circuit", "gas_turbine", "large_arc_furnace"};

    private static final ResourceLocation BACKGROUND =
            ResourceLocation.withDefaultNamespace("textures/block/smooth_stone.png");

    private Consumer<AdvancementHolder> saver;

    @Override
    public void generate(HolderLookup.Provider registries, Consumer<AdvancementHolder> saver, ExistingFileHelper files) {
        this.saver = saver;
        AdvancementHolder root = Advancement.Builder.advancement()
                .display(KVItems.STANDARD_LV_CABLE.get(), title("root"), description("root"), BACKGROUND,
                        AdvancementType.TASK, false, false, false)
                .addCriterion("light", has(KVItems.LIGHT_LV_CABLE.get()))
                .addCriterion("standard", has(KVItems.STANDARD_LV_CABLE.get()))
                .addCriterion("heavy", has(KVItems.HEAVY_LV_CABLE.get()))
                .requirements(AdvancementRequirements.Strategy.OR)
                .save(saver, KiloVolt.id("root").toString());

        AdvancementHolder safety = item(root, "safety", KVItems.CIRCUIT_BREAKER.get(), AdvancementType.TASK);
        save(safety, "shocked", KVItems.CLASS_0_GLOVES.get(), AdvancementType.TASK, true,
                EntityHurtPlayerTrigger.TriggerInstance.entityHurtPlayer(DamagePredicate.Builder.damageInstance()
                        .type(DamageSourcePredicate.Builder.damageType()
                                .tag(TagPredicate.is(KVDamageTypes.ELECTRICAL)))));
        AdvancementHolder lockout = milestone(safety, "lockout", KVItems.PADLOCK.get(), Milestone.LOCKOUT,
                AdvancementType.TASK);
        save(lockout, "dressed", KVItems.ARC_FLASH_HOOD.get(), AdvancementType.GOAL, false,
                InventoryChangeTrigger.TriggerInstance.hasItems(KVItems.ARC_FLASH_HOOD.get(),
                        KVItems.ARC_FLASH_JACKET.get(), KVItems.ARC_FLASH_TROUSERS.get(),
                        KVItems.ARC_FLASH_BOOTS.get()));
        item(root, "outlet", KVItems.FE_OUTLET.get(), AdvancementType.TASK);

        AdvancementHolder furnace = item(root, "arc_furnace", KVItems.ARC_FURNACE.get(), AdvancementType.TASK);
        AdvancementHolder silicon = item(furnace, "silicon", KVItems.SILICON.get(), AdvancementType.TASK);
        item(silicon, "solar", KVItems.SOLAR_PANEL.get(), AdvancementType.TASK);
        AdvancementHolder steel = item(furnace, "steel", KVItems.STEEL_INGOT.get(), AdvancementType.TASK);
        AdvancementHolder electricalSteel = item(steel, "electrical_steel", KVItems.ELECTRICAL_STEEL.get(),
                AdvancementType.TASK);
        save(electricalSteel, "transformer", KVItems.POLE_TRANSFORMER.get(), AdvancementType.TASK, false,
                has(KVItems.POLE_TRANSFORMER.get()), has(KVItems.PAD_TRANSFORMER.get()),
                has(KVItems.POWER_TRANSFORMER.get()));
        AdvancementHolder cell = item(furnace, "electrolysis", KVItems.ELECTROLYTIC_CELL.get(), AdvancementType.TASK);
        AdvancementHolder aluminium = item(cell, "aluminium", KVItems.ALUMINIUM_INGOT.get(), AdvancementType.TASK);
        AdvancementHolder mv = item(aluminium, "mv_cable", KVItems.MV_CABLE.get(), AdvancementType.TASK);
        item(mv, "hv_line", KVItems.HV_OVERHEAD_LINE.get(), AdvancementType.GOAL);
        AdvancementHolder crusher = item(root, "crusher", KVItems.JAW_CRUSHER.get(), AdvancementType.TASK);
        item(crusher, "flotation", KVItems.COPPER_CONCENTRATE.get(), AdvancementType.TASK);
        AdvancementHolder rubber = item(crusher, "rubber", KVItems.RUBBER.get(), AdvancementType.TASK);
        item(rubber, "pvc", KVItems.PVC.get(), AdvancementType.GOAL);
        AdvancementHolder wafer = item(silicon, "wafer", KVItems.SILICON_WAFER.get(), AdvancementType.TASK);
        item(wafer, "advanced_circuit", KVItems.ADVANCED_CIRCUIT_BOARD.get(), AdvancementType.GOAL);
        item(furnace, "large_arc_furnace", KVItems.LARGE_ARC_FURNACE_CONTROLLER.get(), AdvancementType.GOAL);
        save(root, "batteries", KVItems.LEAD_ACID_BATTERY.get(), AdvancementType.TASK, false,
                has(KVItems.LEAD_ACID_BATTERY.get()), has(KVItems.NICKEL_IRON_BATTERY.get()),
                has(KVItems.LFP_BATTERY.get()));

        AdvancementHolder plant = milestone(root, "powerhouse", KVItems.STEAM_PLANT_CONTROLLER.get(),
                Milestone.PLANT_FORMED, AdvancementType.GOAL);
        item(plant, "gas_turbine", KVItems.GAS_TURBINE_CONTROLLER.get(), AdvancementType.GOAL);
        milestone(plant, "black_start", KVItems.FIREBOX_HATCH.get(), Milestone.BLACK_START, AdvancementType.TASK);
        milestone(plant, "megawatt", KVItems.GRID_MONITOR.get(), Milestone.MEGAWATT, AdvancementType.CHALLENGE);
        milestone(plant, "synchronised", KVItems.MV_CIRCUIT_BREAKER.get(), Milestone.SYNCHRONISED,
                AdvancementType.GOAL);
        milestone(plant, "load_shed", KVItems.FREQUENCY_RELAY.get(), Milestone.LOAD_SHED, AdvancementType.TASK);
        milestone(plant, "plant_tripped", KVItems.GENERATOR_TERMINAL.get(), Milestone.PLANT_TRIPPED,
                AdvancementType.TASK);
        milestone(root, "lightning_clamped", KVItems.SURGE_ARRESTER.get(), Milestone.LIGHTNING_CLAMPED,
                AdvancementType.GOAL);
    }

    private AdvancementHolder item(AdvancementHolder parent, String id, ItemLike item, AdvancementType type) {
        return save(parent, id, item, type, false, has(item));
    }

    private AdvancementHolder milestone(AdvancementHolder parent, String id, ItemLike icon, Milestone milestone,
            AdvancementType type) {
        return save(parent, id, icon, type, false, MilestoneTrigger.Instance.of(milestone));
    }

    /** Saves an advancement that any one of {@code criteria} completes. */
    @SafeVarargs
    private AdvancementHolder save(@Nullable AdvancementHolder parent, String id, ItemLike icon, AdvancementType type,
            boolean hidden, Criterion<?>... criteria) {
        Advancement.Builder b = Advancement.Builder.advancement();
        if (parent != null) {
            b.parent(parent);
        }
        b.display(icon, title(id), description(id), null, type, true, type != AdvancementType.TASK, hidden);
        for (int i = 0; i < criteria.length; i++) {
            b.addCriterion("c" + i, criteria[i]);
        }
        return b.requirements(AdvancementRequirements.Strategy.OR).save(saver, KiloVolt.id(id).toString());
    }

    private static Criterion<?> has(ItemLike item) {
        return InventoryChangeTrigger.TriggerInstance.hasItems(item);
    }

    private static Component title(String id) {
        return Component.translatable("advancements.kilovolt." + id + ".title");
    }

    private static Component description(String id) {
        return Component.translatable("advancements.kilovolt." + id + ".description");
    }
}

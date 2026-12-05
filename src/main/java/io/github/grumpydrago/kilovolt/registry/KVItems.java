package io.github.grumpydrago.kilovolt.registry;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.item.CableBlockItem;
import io.github.grumpydrago.kilovolt.item.MultimeterItem;
import io.github.grumpydrago.kilovolt.item.ProtectionItem;
import io.github.grumpydrago.kilovolt.item.WireCoilItem;
import io.github.grumpydrago.kilovolt.sim.Cables;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class KVItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(KiloVolt.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, KiloVolt.MOD_ID);

    public static final DeferredItem<CableBlockItem> LIGHT_LV_CABLE = ITEMS.register("light_lv_cable",
            () -> new CableBlockItem(KVBlocks.LIGHT_LV_CABLE.get(), new Item.Properties()));
    public static final DeferredItem<CableBlockItem> STANDARD_LV_CABLE = ITEMS.register("standard_lv_cable",
            () -> new CableBlockItem(KVBlocks.STANDARD_LV_CABLE.get(), new Item.Properties()));
    public static final DeferredItem<CableBlockItem> HEAVY_LV_CABLE = ITEMS.register("heavy_lv_cable",
            () -> new CableBlockItem(KVBlocks.HEAVY_LV_CABLE.get(), new Item.Properties()));

    public static final List<DeferredItem<CableBlockItem>> CABLE_ITEMS =
            List.of(LIGHT_LV_CABLE, STANDARD_LV_CABLE, HEAVY_LV_CABLE);

    public static final DeferredItem<?> CREATIVE_GENERATOR = ITEMS.registerSimpleBlockItem(
            KVBlocks.CREATIVE_GENERATOR, new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<?> RESISTIVE_HEATER = ITEMS.registerSimpleBlockItem(KVBlocks.RESISTIVE_HEATER);
    public static final DeferredItem<?> FE_OUTLET = ITEMS.registerSimpleBlockItem(KVBlocks.FE_OUTLET);
    public static final DeferredItem<?> FE_LOAD_BANK = ITEMS.registerSimpleBlockItem(
            KVBlocks.FE_LOAD_BANK, new Item.Properties().rarity(Rarity.EPIC));

    public static final DeferredItem<?> CABLE_TRAY = ITEMS.registerSimpleBlockItem(KVBlocks.CABLE_TRAY);
    public static final DeferredItem<?> CABLE_TRENCH = ITEMS.registerSimpleBlockItem(KVBlocks.CABLE_TRENCH);
    public static final DeferredItem<?> CATWALK = ITEMS.registerSimpleBlockItem(KVBlocks.CATWALK);
    public static final DeferredItem<?> CONDUIT = ITEMS.registerSimpleBlockItem(KVBlocks.CONDUIT);
    public static final DeferredItem<?> JUNCTION_BOX = ITEMS.registerSimpleBlockItem(KVBlocks.JUNCTION_BOX);
    public static final DeferredItem<?> UTILITY_POLE = ITEMS.registerSimpleBlockItem(KVBlocks.UTILITY_POLE);
    public static final DeferredItem<?> LV_WIRE_CONNECTOR = ITEMS.registerSimpleBlockItem(KVBlocks.LV_WIRE_CONNECTOR);
    public static final DeferredItem<WireCoilItem> LV_AERIAL_CABLE = ITEMS.register("lv_aerial_cable",
            () -> new WireCoilItem(Cables.LV_OVERHEAD, new Item.Properties()));
    public static final DeferredItem<Item> PORCELAIN_INSULATOR = ITEMS.registerSimpleItem("porcelain_insulator");

    public static final DeferredItem<ProtectionItem> CIRCUIT_BREAKER = ITEMS.register("circuit_breaker",
            () -> new ProtectionItem(KVBlocks.CIRCUIT_BREAKER.get(), false, new Item.Properties()));
    public static final DeferredItem<ProtectionItem> FUSE = ITEMS.register("fuse",
            () -> new ProtectionItem(KVBlocks.FUSE.get(), true, new Item.Properties()));
    public static final DeferredItem<?> ISOLATOR_SWITCH = ITEMS.registerSimpleBlockItem(KVBlocks.ISOLATOR_SWITCH);
    public static final DeferredItem<?> CONTACTOR = ITEMS.registerSimpleBlockItem(KVBlocks.CONTACTOR);
    public static final DeferredItem<?> ENERGY_METER = ITEMS.registerSimpleBlockItem(KVBlocks.ENERGY_METER);
    public static final DeferredItem<?> DISTRIBUTION_BOARD = ITEMS.registerSimpleBlockItem(KVBlocks.DISTRIBUTION_BOARD);
    public static final DeferredItem<?> LAMP = ITEMS.registerSimpleBlockItem(KVBlocks.LAMP);

    public static final DeferredItem<MultimeterItem> MULTIMETER = ITEMS.register("multimeter",
            () -> new MultimeterItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.kilovolt"))
                    .icon(() -> new ItemStack(MULTIMETER.get()))
                    .displayItems((params, output) -> ITEMS.getEntries().forEach(e -> output.accept(e.get())))
                    .build());

    private KVItems() {}
}

package io.github.grumpydrago.kilovolt.registry;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.item.CableBlockItem;
import io.github.grumpydrago.kilovolt.item.MultimeterItem;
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

    public static final DeferredItem<?> CREATIVE_GENERATOR = ITEMS.registerSimpleBlockItem(
            KVBlocks.CREATIVE_GENERATOR, new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<?> RESISTIVE_HEATER = ITEMS.registerSimpleBlockItem(KVBlocks.RESISTIVE_HEATER);
    public static final DeferredItem<?> FE_OUTLET = ITEMS.registerSimpleBlockItem(KVBlocks.FE_OUTLET);
    public static final DeferredItem<?> FE_LOAD_BANK = ITEMS.registerSimpleBlockItem(
            KVBlocks.FE_LOAD_BANK, new Item.Properties().rarity(Rarity.EPIC));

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

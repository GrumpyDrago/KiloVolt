package io.github.grumpydrago.kilovolt.registry;

import io.github.grumpydrago.kilovolt.KiloVolt;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class KVArmorMaterials {
    public static final DeferredRegister<ArmorMaterial> MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, KiloVolt.MOD_ID);

    /** Arc-rated clothing: fire-resistant cloth, about as tough as leather. */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> ARC_FLASH = MATERIALS.register("arc_flash",
            () -> new ArmorMaterial(new EnumMap<>(java.util.Map.of(ArmorItem.Type.HELMET, 1,
                    ArmorItem.Type.CHESTPLATE, 3, ArmorItem.Type.LEGGINGS, 2, ArmorItem.Type.BOOTS, 1,
                    ArmorItem.Type.BODY, 3)), 10, SoundEvents.ARMOR_EQUIP_LEATHER,
                    () -> Ingredient.of(Items.WHITE_WOOL),
                    List.of(new ArmorMaterial.Layer(KiloVolt.id("arc_flash"))), 0f, 0f));

    private KVArmorMaterials() {}
}

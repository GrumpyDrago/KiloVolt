package io.github.grumpydrago.kilovolt.registry;

import io.github.grumpydrago.kilovolt.KiloVolt;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;

/** Damage types (data-driven: {@code data/kilovolt/damage_type/*.json}); armour does not stop either. */
public final class KVDamageTypes {
    public static final ResourceKey<DamageType> ELECTROCUTION =
            ResourceKey.create(Registries.DAMAGE_TYPE, KiloVolt.id("electrocution"));
    public static final ResourceKey<DamageType> ARC_FLASH =
            ResourceKey.create(Registries.DAMAGE_TYPE, KiloVolt.id("arc_flash"));

    /** Both electrical damage types ({@code data/kilovolt/tags/damage_type/electrical.json}). */
    public static final net.minecraft.tags.TagKey<DamageType> ELECTRICAL =
            net.minecraft.tags.TagKey.create(Registries.DAMAGE_TYPE, KiloVolt.id("electrical"));

    private KVDamageTypes() {}

    public static DamageSource source(ServerLevel level, ResourceKey<DamageType> type) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type));
    }
}

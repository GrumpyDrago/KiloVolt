package io.github.grumpydrago.kilovolt.progression;

import io.github.grumpydrago.kilovolt.KiloVolt;
import java.util.function.Supplier;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Advancement criterion triggers. */
public final class KVTriggers {
    private KVTriggers() {}

    public static final DeferredRegister<CriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPE, KiloVolt.MOD_ID);

    public static final Supplier<MilestoneTrigger> MILESTONE = TRIGGERS.register("milestone", MilestoneTrigger::new);
}

package io.github.grumpydrago.kilovolt.client.dev;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.data.KVGuideBook;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/** Opens recipe-viewer and guide-book screens for {@link AutoShot}, when those mods are installed. */
final class DevScreens {
    private DevScreens() {}

    /** A KiloVolt JEI category, e.g. {@code power_station}. */
    static void jei(String category) {
        if (ModList.get().isLoaded("jei")) {
            io.github.grumpydrago.kilovolt.compat.jei.KiloVoltJeiPlugin.showCategory(category);
        } else {
            AutoShot.LOG.warn("[AutoShot] JEI not installed: no {} page", category);
        }
    }

    /** The guide book at an entry ({@code category/entry}), or its landing page. Via reflection: no compile dependency. */
    static void guide(@Nullable String entry) {
        if (!ModList.get().isLoaded("patchouli")) {
            AutoShot.LOG.warn("[AutoShot] Patchouli not installed: no guide page");
            return;
        }
        ResourceLocation book = KiloVolt.id(KVGuideBook.BOOK);
        try {
            Object api = Class.forName("vazkii.patchouli.api.PatchouliAPI").getMethod("get").invoke(null);
            if (entry == null) {
                api.getClass().getMethod("openBookGUI", ResourceLocation.class).invoke(api, book);
            } else {
                api.getClass().getMethod("openBookEntry", ResourceLocation.class, ResourceLocation.class, int.class)
                        .invoke(api, book, KiloVolt.id(entry), 0);
            }
        } catch (ReflectiveOperationException e) {
            AutoShot.LOG.warn("[AutoShot] could not open the guide", e);
        }
    }
}

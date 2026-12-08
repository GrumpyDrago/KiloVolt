package io.github.grumpydrago.kilovolt.menu;

import io.github.grumpydrago.kilovolt.KiloVolt;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class KVMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, KiloVolt.MOD_ID);

    public static final Supplier<MenuType<MachineMenu>> MACHINE = MENUS.register("machine",
            () -> IMenuTypeExtension.create(MachineMenu::client));
    public static final Supplier<MenuType<BoardMenu>> BOARD = MENUS.register("distribution_board",
            () -> IMenuTypeExtension.create(BoardMenu::client));
    public static final Supplier<MenuType<DrillingRigMenu>> DRILLING_RIG = MENUS.register("drilling_rig",
            () -> IMenuTypeExtension.create(DrillingRigMenu::client));

    private KVMenus() {}
}

package io.github.grumpydrago.kilovolt.client;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.client.screen.BoardScreen;
import io.github.grumpydrago.kilovolt.client.screen.MachineScreen;
import io.github.grumpydrago.kilovolt.menu.KVMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Client entry point: the in-game config screen (Mods → KiloVolt → Config) and the menu screens. */
@Mod(value = KiloVolt.MOD_ID, dist = Dist.CLIENT)
public final class KiloVoltClient {
    public KiloVoltClient(IEventBus modBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener(KiloVoltClient::registerScreens);
        modBus.addListener(KiloVoltClient::registerFluids);
    }

    /** The gases are drawn (in tanks, JEI, pipes) as tinted water. */
    private static void registerFluids(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        for (var gas : io.github.grumpydrago.kilovolt.registry.KVFluids.GASES) {
            event.registerFluidType(new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions() {
                @Override
                public net.minecraft.resources.ResourceLocation getStillTexture() {
                    return net.minecraft.resources.ResourceLocation.withDefaultNamespace("block/water_still");
                }

                @Override
                public net.minecraft.resources.ResourceLocation getFlowingTexture() {
                    return net.minecraft.resources.ResourceLocation.withDefaultNamespace("block/water_flow");
                }

                @Override
                public int getTintColor() {
                    return gas.tint();
                }
            }, gas.type().get());
        }
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(KVMenus.MACHINE.get(), MachineScreen::new);
        event.register(KVMenus.BOARD.get(), BoardScreen::new);
        event.register(KVMenus.DRILLING_RIG.get(),
                io.github.grumpydrago.kilovolt.client.screen.DrillingRigScreen::new);
    }
}

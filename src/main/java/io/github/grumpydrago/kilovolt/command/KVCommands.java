package io.github.grumpydrago.kilovolt.command;

import com.mojang.brigadier.CommandDispatcher;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** {@code /kilovolt stats}: grid size and what it costs, per dimension (operators). */
@EventBusSubscriber(modid = KiloVolt.MOD_ID)
public final class KVCommands {
    private KVCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("kilovolt")
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("stats").executes(ctx -> stats(ctx.getSource()))));
    }

    private static int stats(CommandSourceStack source) {
        int dimensions = 0;
        for (ServerLevel level : source.getServer().getAllLevels()) {
            GridManager grid = GridManager.getIfPresent(level);
            if (grid == null) {
                continue;
            }
            dimensions++;
            GridManager.Stats s = grid.stats();
            source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.level",
                    level.dimension().location().toString()).withStyle(ChatFormatting.GOLD), false);
            source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.nodes", s.nodes(), s.dormant(),
                    s.islands(), s.energisedIslands()), false);
            source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.time",
                    String.format(Locale.ROOT, "%.2f", s.solveMillis()),
                    Component.translatable(s.threaded() ? "command.kilovolt.stats.threaded"
                            : "command.kilovolt.stats.inline"),
                    String.format(Locale.ROOT, "%.3f", s.serverMillis())), false);
            if (s.lastError() != null) {
                source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.error",
                        String.valueOf(s.lastError().getMessage())).withStyle(ChatFormatting.RED), false);
            }
        }
        if (dimensions == 0) {
            source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.none"), false);
        }
        return dimensions;
    }
}

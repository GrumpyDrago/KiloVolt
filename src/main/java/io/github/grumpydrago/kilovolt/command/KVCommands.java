package io.github.grumpydrago.kilovolt.command;

import com.mojang.brigadier.CommandDispatcher;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.grid.GridEvents;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.TickWindow;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /kilovolt stats} (operators): KiloVolt's load over the last 5 seconds, split into the server thread
 * (grid upkeep and KiloVolt block entities: this is what costs TPS) and the solver threads (one per dimension,
 * running beside the server), then per dimension.
 */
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

    /** Server-thread share of a 50 ms tick above which the figure shows yellow, then red. */
    private static final double WARN_BUDGET = 0.02;
    private static final double BAD_BUDGET = 0.10;

    private static int stats(CommandSourceStack source) {
        List<ServerLevel> levels = new ArrayList<>();
        List<GridManager.Stats> stats = new ArrayList<>();
        for (ServerLevel level : source.getServer().getAllLevels()) {
            GridManager grid = GridManager.getIfPresent(level);
            if (grid != null) {
                levels.add(level);
                stats.add(grid.stats());
            }
        }
        if (levels.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.none"), false);
            return 0;
        }

        // Whole mod: the server thread (costs TPS) against the solver threads (run beside it).
        TickWindow server = GridEvents.serverLoad();
        double avg = server.averageMillis();
        double share = avg / MS_PER_TICK;
        source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.header")
                .withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.main", ms(avg),
                ms(server.peakMillis()), percent(share).withStyle(budgetColour(share))), false);
        int threads = 0;
        double cores = 0;
        for (GridManager.Stats s : stats) {
            if (s.threaded()) {
                threads++;
                cores += s.solverBusy();
            }
        }
        if (threads > 0) {
            int t = threads;
            double c = cores;
            source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.background", t,
                    percent(c).withStyle(ChatFormatting.AQUA)), false);
        } else {
            source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.background.off")
                    .withStyle(ChatFormatting.YELLOW), false);
        }

        // Per dimension.
        for (int i = 0; i < levels.size(); i++) {
            ServerLevel level = levels.get(i);
            GridManager.Stats s = stats.get(i);
            source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.level",
                    level.dimension().location().toString()).withStyle(ChatFormatting.GOLD), false);
            source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.nodes", s.nodes(), s.dormant(),
                    s.islands(), s.energisedIslands()), false);
            source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.level.main", ms(s.gridMillis()),
                    ms(s.machineMillis()), s.machines(), ms(s.mainPeakMillis())), false);
            String key = s.threaded() ? "command.kilovolt.stats.level.solver" : "command.kilovolt.stats.level.inline";
            source.sendSuccess(() -> Component.translatable(key, ms(s.solveMillis()), ms(s.solvePeakMillis()),
                    String.format(Locale.ROOT, "%.1f", s.solvesPerSecond()), percent(s.solverBusy())), false);
            if (s.threaded() && s.solverBusy() > 0.8) {
                source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.level.behind")
                        .withStyle(ChatFormatting.YELLOW), false);
            }
            if (s.lastError() != null) {
                source.sendSuccess(() -> Component.translatable("command.kilovolt.stats.error",
                        String.valueOf(s.lastError().getMessage())).withStyle(ChatFormatting.RED), false);
            }
        }
        return levels.size();
    }

    private static final double MS_PER_TICK = 50;

    private static String ms(double millis) {
        return String.format(Locale.ROOT, millis < 10 ? "%.3f" : "%.1f", millis);
    }

    private static MutableComponent percent(double fraction) {
        return Component.literal(String.format(Locale.ROOT, "%.1f%%", fraction * 100));
    }

    private static ChatFormatting budgetColour(double share) {
        return share < WARN_BUDGET ? ChatFormatting.GREEN : share < BAD_BUDGET ? ChatFormatting.YELLOW
                : ChatFormatting.RED;
    }
}

package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.GeneratorBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.sim.grid.SourceKind;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Base for the small generators. Every {@link #surveyTicks()} the subclass looks at its surroundings (sun,
 * wind, water, lava) and says how much it could give; every tick that is offered to the solver, and the
 * solver decides how much is actually taken.
 */
public abstract class GeneratorBlockEntity extends ElectricalBlockEntity implements ServerTicking, ComparatorSource {
    /** What the surroundings allow right now, and why (a translation key under {@code readout.kilovolt.gen.}). */
    public record Survey(double watts, String condition, List<String> args) {
        public static Survey of(double watts, String condition, String... args) {
            return new Survey(watts, condition, List.of(args));
        }
    }

    private Survey survey = Survey.of(0, "starting");
    private int countdown;
    private double outWatts;

    protected GeneratorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public GeneratorBlock.Kind kind() {
        return ((GeneratorBlock) getBlockState().getBlock()).kind();
    }

    public NodeKey key() {
        return NodeKey.block(worldPosition);
    }

    protected Direction front() {
        return getBlockState().getValue(GeneratorBlock.FACING);
    }

    protected SourceKind sourceKind() {
        return SourceKind.GRID_FOLLOWING;
    }

    protected int surveyTicks() {
        return 20;
    }

    /** Looks at the surroundings. Called on the server thread every {@link #surveyTicks()}. */
    protected abstract Survey survey(ServerLevel level);

    /** Watts offered to the solver this tick (default: the last survey, capped at the rating). */
    protected double offer(ServerLevel level) {
        return Math.min(kind().ratedWatts, survey.watts());
    }

    /** Called each tick with what the last solve actually took. */
    protected void delivered(ServerLevel level, double watts) {}

    protected boolean isActive() {
        return outWatts > 1.0;
    }

    @Override
    protected ElectricalNode describe() {
        GeneratorBlock.Kind kind = kind();
        int faces = kind.frontOnly ? ElectricalNode.face(front()) : ElectricalNode.ALL_FACES;
        return ElectricalNode.generator(faces, sourceKind(), kind.ratedWatts);
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.GENERATOR;
    }

    @Override
    public void serverTick(ServerLevel level) {
        if (--countdown <= 0) {
            countdown = surveyTicks();
            survey = survey(level);
        }
        GridManager grid = GridManager.get(level);
        outWatts = Math.max(0, grid.sourceWatts(key()));
        delivered(level, outWatts);
        grid.setAvailable(key(), offer(level));

        boolean active = isActive();
        BlockState state = getBlockState();
        if (state.getValue(GeneratorBlock.ACTIVE) != active) {
            level.setBlock(worldPosition, state.setValue(GeneratorBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
    }

    private final ComparatorSource.Tracker comparator = new ComparatorSource.Tracker();

    @Override
    public ComparatorSource.Tracker comparatorTracker() {
        return comparator;
    }

    @Override
    public int comparatorSignal() {
        return ComparatorSource.fraction(outWatts / kind().ratedWatts);
    }

    public double outputWatts() {
        return outWatts;
    }

    public Survey lastSurvey() {
        return survey;
    }

    public Component conditionLine() {
        return Component.translatable("readout.kilovolt.gen." + survey.condition(), survey.args().toArray());
    }

    public Component statusMessage() {
        return Component.translatable("message.kilovolt.generator.status", Units.watts(outWatts),
                Units.watts(Math.min(kind().ratedWatts, survey.watts())), conditionLine());
    }

    public CompoundTag snapshot(@Nullable GridManager grid) {
        CompoundTag t = new CompoundTag();
        t.putString("kind", kind().key());
        t.putDouble("out", outWatts);
        t.putDouble("avail", Math.min(kind().ratedWatts, survey.watts()));
        t.putDouble("rated", kind().ratedWatts);
        t.putString("ck", survey.condition());
        ListTag args = new ListTag();
        survey.args().forEach(a -> args.add(StringTag.valueOf(a)));
        t.put("ca", args);
        t.putBoolean("following", sourceKind() == SourceKind.GRID_FOLLOWING);
        t.putBoolean("grid", grid != null && grid.isEnergised(key()));
        return t;
    }
}

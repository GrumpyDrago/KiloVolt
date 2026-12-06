package io.github.grumpydrago.kilovolt.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code kilovolt:milestone}: something electrical a player achieved (see {@link Milestone}).
 *
 * <pre>{ "trigger": "kilovolt:milestone", "conditions": { "milestone": "black_start" } }</pre>
 */
public final class MilestoneTrigger extends SimpleCriterionTrigger<MilestoneTrigger.Instance> {
    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    public void trigger(ServerPlayer player, Milestone milestone) {
        trigger(player, instance -> instance.milestone().equals(milestone.id()));
    }

    public record Instance(Optional<ContextAwarePredicate> player, String milestone)
            implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                Codec.STRING.fieldOf("milestone").forGetter(Instance::milestone)
        ).apply(i, Instance::new));

        public static Criterion<Instance> of(Milestone milestone) {
            return KVTriggers.MILESTONE.get().createCriterion(new Instance(Optional.empty(), milestone.id()));
        }
    }
}

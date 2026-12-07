package io.github.grumpydrago.kilovolt.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.recipe.component.RecipeComponentTypeRegistry;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchemaRegistry;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.api.Scada;
import io.github.grumpydrago.kilovolt.recipe.ElectricRecipe;

/**
 * KubeJS integration, listed in {@code kubejs.plugins.txt}. Adds the {@code KiloVoltEvents} event group and the
 * {@code KiloVoltScada} binding (see {@link Scada}). Server scripts, e.g.:
 *
 * <pre>
 * KiloVoltEvents.protectionOperated(e => {
 *   if (e.cause == 'overcurrent') e.server.tell(`Breaker at ${e.pos.toShortString()} tripped at ${e.amps} A`)
 * })
 * KiloVoltEvents.electricShock(e => { if (e.player &amp;&amp; e.player.creative) e.cancel() })
 * let r = KiloVoltScada.read(level, pos)          // a map: r.island.frequencyHz ...
 * KiloVoltScada.setClosed(level, pos, false)      // open a breaker
 * </pre>
 * And recipe schemas for every machine (see {@link KiloVoltRecipeSchema}).
 */
public final class KiloVoltKubeJSPlugin implements KubeJSPlugin {
    @Override
    public void registerEvents(EventGroupRegistry registry) {
        registry.register(KiloVoltKubeEvents.GROUP);
    }

    @Override
    public void registerRecipeComponents(RecipeComponentTypeRegistry registry) {
        registry.register(KiloVoltRecipeSchema.BYPRODUCT);
    }

    /** {@code event.recipes.kilovolt.<recipe type>(result, ingredients, joules)} for every machine. */
    @Override
    public void registerRecipeSchemas(RecipeSchemaRegistry registry) {
        var ns = registry.namespace(KiloVolt.MOD_ID);
        for (ElectricRecipe.Machine m : ElectricRecipe.Machine.values()) {
            ns.register(m.recipeId, KiloVoltRecipeSchema.SCHEMA);
        }
    }

    @Override
    public void registerBindings(BindingRegistry bindings) {
        bindings.add("KiloVoltScada", Scada.class);
    }
}

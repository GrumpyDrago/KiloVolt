package io.github.grumpydrago.kilovolt.data;

import com.google.gson.JsonObject;
import io.github.grumpydrago.kilovolt.KiloVolt;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/**
 * Block model provider that swaps in the exported Blender OBJ (see {@link KVObjModels}) for any model it has
 * one for. The model is still built by the normal provider calls (parent, textures, display transforms), so
 * blockstates, rotations and item models need no changes. When the files are written, a mapped model's inline
 * elements are dropped and NeoForge's OBJ loader is pointed at the exported mesh instead.
 */
final class KVObjModelProvider extends BlockModelProvider {
    KVObjModelProvider(PackOutput output, ExistingFileHelper files) {
        super(output, KiloVolt.MOD_ID, files);
    }

    @Override
    protected void registerModels() {}

    @Override
    public void clear() {
        super.clear();
    }

    @Override
    protected CompletableFuture<?> generateAll(CachedOutput cache) {
        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (BlockModelBuilder model : generatedModels.values()) {
            ResourceLocation loc = model.getLocation();
            String name = loc.getPath().startsWith("block/") ? loc.getPath().substring("block/".length())
                    : loc.getPath();
            JsonObject json = model.toJson();
            KVObjModels.Obj obj = KVObjModels.MODELS.get(name);
            if (obj != null) {
                withObj(json, obj);
            }
            Path target = getPath(model);
            futures.add(DataProvider.saveStable(cache, json, target));
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private static void withObj(JsonObject json, KVObjModels.Obj obj) {
        json.remove("elements");
        json.addProperty("loader", "neoforge:obj");
        json.addProperty("model", KiloVolt.id("models/obj/" + obj.file() + ".obj").toString());
        json.addProperty("flip_v", true);
        json.addProperty("render_type", obj.translucent() ? "minecraft:translucent" : "minecraft:cutout");
        JsonObject textures = json.has("textures") ? json.getAsJsonObject("textures") : new JsonObject();
        textures.addProperty("white", KiloVolt.id("block/kv_white").toString());
        if (obj.stoneTexture() != null) {
            textures.addProperty("stone", obj.stoneTexture());
        }
        if (!textures.has("particle")) {  // breaking particles: keep the block's own colours where it has them
            String particle = KiloVolt.id("block/kv_white").toString();
            for (String key : new String[] {"side", "all", "front", "body", "end"}) {
                if (textures.has(key)) {
                    particle = textures.get(key).getAsString();
                    break;
                }
            }
            textures.addProperty("particle", particle);
        }
        json.add("textures", textures);
    }
}

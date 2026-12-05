package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.CableBlock;
import io.github.grumpydrago.kilovolt.block.HeaterBlock;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredBlock;

/** Block states, block models and item models. */
final class KVBlockStates extends BlockStateProvider {
    KVBlockStates(PackOutput output, ExistingFileHelper files) {
        super(output, KiloVolt.MOD_ID, files);
    }

    @Override
    protected void registerStatesAndModels() {
        for (DeferredBlock<CableBlock> cable : KVBlocks.CABLES) {
            cable(cable.get(), cable.getId().getPath());
        }
        cubeWithItem(KVBlocks.CREATIVE_GENERATOR.get(), "creative_generator");
        cubeWithItem(KVBlocks.FE_OUTLET.get(), "fe_outlet");
        cubeWithItem(KVBlocks.FE_LOAD_BANK.get(), "fe_load_bank");

        ModelFile heaterOff = models().cubeAll("resistive_heater", tex("resistive_heater"));
        ModelFile heaterOn = models().cubeAll("resistive_heater_on", tex("resistive_heater_on"));
        getVariantBuilder(KVBlocks.RESISTIVE_HEATER.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(HeaterBlock.LIT) ? heaterOn : heaterOff).build());
        simpleBlockItem(KVBlocks.RESISTIVE_HEATER.get(), heaterOff);

        itemModels().basicItem(KVItems.MULTIMETER.get());
    }

    private void cubeWithItem(Block block, String name) {
        ModelFile model = models().cubeAll(name, tex(name));
        simpleBlock(block, model);
        simpleBlockItem(block, model);
    }

    /** Multipart: a core cube plus an arm towards each connected side. */
    private void cable(CableBlock block, String name) {
        float lo = 8 - block.radius();
        float hi = 8 + block.radius();
        ResourceLocation texture = tex(name);

        ModelFile core = cableModel(name + "_core", texture)
                .element().from(lo, lo, lo).to(hi, hi, hi).allFaces((d, f) -> f.texture("#cable")).end();
        // Arm pointing north (towards -Z); rotated for the other sides.
        ModelFile arm = cableModel(name + "_side", texture)
                .element().from(lo, lo, 0).to(hi, hi, lo).allFaces((d, f) -> f.texture("#cable")).end();
        ModelFile inventory = cableModel(name + "_inventory", texture)
                .element().from(0, lo, lo).to(16, hi, hi).allFaces((d, f) -> f.texture("#cable")).end()
                .transforms().transform(net.minecraft.world.item.ItemDisplayContext.GUI)
                .rotation(30, 225, 0).scale(0.9f).end().end();

        MultiPartBlockStateBuilder multipart = getMultipartBuilder(block);
        multipart.part().modelFile(core).addModel().end();
        for (Direction dir : Direction.values()) {
            int x = dir == Direction.UP ? 270 : dir == Direction.DOWN ? 90 : 0;
            int y = switch (dir) {
                case EAST -> 90;
                case SOUTH -> 180;
                case WEST -> 270;
                default -> 0;
            };
            multipart.part().modelFile(arm).rotationX(x).rotationY(y).addModel()
                    .condition(CableBlock.PROPERTIES.get(dir), true).end();
        }
        simpleBlockItem(block, inventory);
    }

    private BlockModelBuilder cableModel(String name, ResourceLocation texture) {
        return models().getBuilder(name)
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", texture)
                .texture("cable", texture);
    }

    private ResourceLocation tex(String name) {
        return modLoc("block/" + name);
    }
}

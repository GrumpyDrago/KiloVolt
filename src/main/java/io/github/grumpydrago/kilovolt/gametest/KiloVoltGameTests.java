package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.KiloVoltConfig;
import io.github.grumpydrago.kilovolt.sim.Cables;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless in-world tests, run with {@code gradlew runGameTestServer} (no GPU needed).
 * Template {@code kilovolt:empty_3x3} lives in data/kilovolt/structure/.
 */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class KiloVoltGameTests {

    @GameTest(template = "empty_3x3")
    public static void modLoadsOnServer(GameTestHelper helper) {
        helper.assertTrue(KiloVoltConfig.SPEC.isLoaded(), "KiloVolt server config should be loaded");
        helper.assertTrue(!Cables.ALL.isEmpty(), "Cable chart should be available");

        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, Blocks.COPPER_BLOCK);
        helper.assertBlockPresent(Blocks.COPPER_BLOCK, pos);
        helper.succeed();
    }

    private KiloVoltGameTests() {}
}

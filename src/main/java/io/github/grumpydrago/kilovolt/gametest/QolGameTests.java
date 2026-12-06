package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.grid.OverheadLines;
import io.github.grumpydrago.kilovolt.grid.OverheadWires;
import io.github.grumpydrago.kilovolt.grid.WireGeometry;
import io.github.grumpydrago.kilovolt.item.WireCuttersItem;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.sim.Cables;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Quality-of-life pass: wire tools, readouts, comparators, previews. */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class QolGameTests {
    private static final String WIDE = "empty_12x3x3";

    private QolGameTests() {}

    private static int count(Player player, net.minecraft.world.item.Item item) {
        int n = 0;
        for (ItemStack s : player.getInventory().items) {
            if (s.is(item)) {
                n += s.getCount();
            }
        }
        return n;
    }

    /** Wire cutters take down the span they're aimed at, refund its cable, and leave the connectors' other wires. */
    @GameTest(template = WIDE)
    public static void cuttersCutOneSpan(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos b = h.absolutePos(new BlockPos(10, 1, 1));
        BlockPos c = h.absolutePos(new BlockPos(1, 2, 2));
        h.setBlock(new BlockPos(1, 1, 1), KVBlocks.LV_WIRE_CONNECTOR.get());
        h.setBlock(new BlockPos(10, 1, 1), KVBlocks.LV_WIRE_CONNECTOR.get());
        h.setBlock(new BlockPos(1, 2, 2), KVBlocks.LV_WIRE_CONNECTOR.get());
        h.assertTrue(OverheadLines.connect(h.getLevel(), a, b, Cables.LV_OVERHEAD) == OverheadLines.Result.OK, "a-b");
        h.assertTrue(OverheadLines.connect(h.getLevel(), a, c, Cables.LV_OVERHEAD) == OverheadLines.Result.OK, "a-c");
        OverheadWires.Wire ab = OverheadWires.get(h.getLevel()).at(b).getFirst();
        h.assertTrue(OverheadWires.get(h.getLevel()).inRegion(OverheadWires.region(ab)).contains(ab), "indexed");

        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        Vec3 pa = WireGeometry.attachPoint(h.getLevel(), a);
        Vec3 pb = WireGeometry.attachPoint(h.getLevel(), b);
        Vec3 mid = WireGeometry.point(pa, pb, 0.5, WireGeometry.sag(pa, pb));
        Vec3 feet = h.absoluteVec(new Vec3(5.5, 1, 0.3)); // inside the test's barrier walls
        player.moveTo(feet.x, feet.y, feet.z, 0, 0);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, mid);
        h.assertTrue(WireCuttersItem.aimedWire(h.getLevel(), player) != null, "aimed at the a-b span");

        ItemStack cutters = new ItemStack(KVItems.WIRE_CUTTERS.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, cutters);
        cutters.use(h.getLevel(), player, InteractionHand.MAIN_HAND);

        OverheadWires wires = OverheadWires.get(h.getLevel());
        h.assertTrue(wires.at(b).isEmpty(), "a-b cut");
        h.assertTrue(wires.at(c).size() == 1 && wires.at(a).size() == 1, "a-c kept");
        h.assertTrue(!wires.inRegion(OverheadWires.region(ab)).contains(ab), "unindexed");
        h.assertTrue(count(player, KVItems.LV_AERIAL_CABLE.get()) == OverheadLines.cost(a, b), "cable refunded");
        h.assertTrue(cutters.getDamageValue() == 1, "cutters wear");

        // Aiming at nothing does nothing.
        player.lookAt(EntityAnchorArgument.Anchor.EYES, player.getEyePosition().add(0, 0, -5));
        h.assertTrue(WireCuttersItem.aimedWire(h.getLevel(), player) == null, "no wire behind");
        h.succeed();
    }

    /** A coil whose first end is in another dimension starts again here instead of joining two worlds. */
    @GameTest(template = WIDE)
    public static void coilFirstEndKeepsItsDimension(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos b = h.absolutePos(new BlockPos(5, 1, 1));
        h.setBlock(new BlockPos(1, 1, 1), KVBlocks.LV_WIRE_CONNECTOR.get());
        h.setBlock(new BlockPos(5, 1, 1), KVBlocks.LV_WIRE_CONNECTOR.get());
        Player player = h.makeMockPlayer(GameType.CREATIVE);
        ItemStack coil = new ItemStack(KVItems.LV_AERIAL_CABLE.get(), 16);
        player.setItemInHand(InteractionHand.MAIN_HAND, coil);
        coil.set(KVDataComponents.WIRE_START.get(), GlobalPos.of(Level.NETHER, b));

        coil.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(a), Direction.UP, a, false)));
        h.assertTrue(OverheadWires.get(h.getLevel()).at(a).isEmpty(), "no wire to the other dimension");
        GlobalPos start = coil.get(KVDataComponents.WIRE_START.get());
        h.assertTrue(start != null && start.pos().equals(a) && start.dimension().equals(h.getLevel().dimension()),
                "restarted here: " + start);

        coil.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(b), Direction.UP, b, false)));
        h.assertTrue(OverheadWires.get(h.getLevel()).at(a).size() == 1, "strung in this dimension");
        h.succeed();
    }
}

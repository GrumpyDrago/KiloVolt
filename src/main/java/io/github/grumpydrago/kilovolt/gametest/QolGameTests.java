package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.PlantControllerBlock;
import io.github.grumpydrago.kilovolt.block.WayState;
import io.github.grumpydrago.kilovolt.multiblock.SteamPlantBlockEntity;
import io.github.grumpydrago.kilovolt.network.PreviewPayload;
import net.minecraft.world.level.block.Blocks;
import io.github.grumpydrago.kilovolt.blockentity.BatteryBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.DistributionBoardBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ElectricMachineBlockEntity;
import io.github.grumpydrago.kilovolt.menu.BoardMenu;
import io.github.grumpydrago.kilovolt.menu.MachineMenu;
import net.minecraft.world.item.Items;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.ProtectionCheck;
import io.github.grumpydrago.kilovolt.grid.ProtectionSpec;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.sim.protection.TripCurve;
import java.util.List;
import net.minecraft.network.chat.Component;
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

    private static BlockPos at(int x) {
        return new BlockPos(x, 1, 1);
    }

    /** Batteries give their charge to a comparator: empty 0, half 8, full 15. */
    @GameTest(template = WIDE)
    public static void batteryComparatorShowsCharge(GameTestHelper h) {
        h.setBlock(at(1), KVBlocks.LEAD_ACID_BATTERY.get());
        BatteryBlockEntity battery = h.getBlockEntity(at(1));
        BlockPos pos = h.absolutePos(at(1));
        double cap = battery.battery().capacityWh();
        int[] seen = new int[3];
        battery.setCharge(0, 1);
        seen[0] = h.getLevel().getBlockState(pos).getAnalogOutputSignal(h.getLevel(), pos);
        battery.setCharge(cap * 0.5, 1);
        seen[1] = h.getLevel().getBlockState(pos).getAnalogOutputSignal(h.getLevel(), pos);
        battery.setCharge(cap, 1);
        seen[2] = h.getLevel().getBlockState(pos).getAnalogOutputSignal(h.getLevel(), pos);
        h.assertTrue(h.getLevel().getBlockState(pos).hasAnalogOutputSignal(), "has a comparator output");
        h.assertTrue(seen[0] == 0 && seen[1] == 8 && seen[2] == 15,
                "signals " + java.util.Arrays.toString(seen));
        h.succeed();
    }

    /** A breaker rated above the cable it feeds is flagged in its readout and to the player; a matching one isn't. */
    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void oversizedBreakerIsFlagged(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.HEAVY_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.CIRCUIT_BREAKER.get().defaultBlockState()
                .setValue(InlineDeviceBlock.FACING, Direction.EAST));
        h.setBlock(at(3), KVBlocks.LIGHT_LV_CABLE.get()); // 16 A
        h.setBlock(at(4), KVBlocks.RESISTIVE_HEATER.get());
        InlineDeviceBlockEntity breaker = h.getBlockEntity(at(2));
        BlockPos pos = h.absolutePos(at(2));
        h.runAfterDelay(5, () -> {
            breaker.setSpec(new ProtectionSpec(16, TripCurve.B));
            h.assertTrue(ProtectionCheck.check(h.getLevel(), pos) == null, "16 A on 16 A cable is fine");
            breaker.setSpec(new ProtectionSpec(32, TripCurve.B));
            h.assertTrue(ProtectionCheck.check(h.getLevel(), pos) != null, "32 A on 16 A cable flagged");
            List<Component> lines = Readings.lines(Readings.snapshot(h.getLevel(), pos), false);
            h.assertTrue(lines.stream().anyMatch(l -> l.getString().contains("overheat")), "readout warns: " + lines);
            h.assertTrue(h.getLevel().getGameTime() > 0
                    && GridManager.get(h.getLevel()).fedConductorAmps(breaker.loadKey()) == 16, "fed cable rating");
            h.succeed();
        });
    }

    /** The board screen's slots fit and remove MCBs, and its buttons switch the ways. */
    @GameTest(template = WIDE)
    public static void boardMenuFitsAndSwitchesBreakers(GameTestHelper h) {
        h.setBlock(at(2), KVBlocks.DISTRIBUTION_BOARD.get());
        DistributionBoardBlockEntity board = h.getBlockEntity(at(2));
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        ItemStack mcb = new ItemStack(KVItems.CIRCUIT_BREAKER.get());
        mcb.set(KVDataComponents.PROTECTION.get(), new ProtectionSpec(20, TripCurve.C));
        player.getInventory().setItem(0, mcb);
        BoardMenu menu = new BoardMenu(1, player.getInventory(), board);
        int hotbar0 = BoardMenu.WAYS + 27; // after the ways and the 27 main inventory slots
        h.assertTrue(menu.slots.get(hotbar0).getItem().is(KVItems.CIRCUIT_BREAKER.get()), "breaker in hotbar slot");

        menu.quickMoveStack(player, hotbar0);
        h.assertTrue(board.waySpec(0) != null && board.waySpec(0).amps() == 20, "fitted into way 1");
        h.assertTrue(player.getInventory().getItem(0).isEmpty(), "taken from the player");
        h.assertTrue(board.wayState(0) == WayState.ON, "fitted on");

        menu.clickMenuButton(player, 0);
        h.assertTrue(board.wayState(0) == WayState.OFF, "button switches it off");
        menu.clickMenuButton(player, 0);
        h.assertTrue(board.wayState(0) == WayState.ON, "and on again");

        menu.quickMoveStack(player, 0);
        h.assertTrue(board.waySpec(0) == null, "taken out");
        h.assertTrue(count(player, KVItems.CIRCUIT_BREAKER.get()) == 1, "back to the player");
        ItemStack fuse = new ItemStack(KVItems.FUSE.get());
        h.assertTrue(!menu.slots.get(0).mayPlace(fuse), "fuses don't fit a board way");
        h.succeed();
    }

    /** The machine screen takes recipe inputs (not other items) and never lets anything into the output. */
    @GameTest(template = WIDE)
    public static void machineMenuTakesRecipeInputs(GameTestHelper h) {
        h.setBlock(at(2), KVBlocks.ARC_FURNACE.get());
        ElectricMachineBlockEntity furnace = h.getBlockEntity(at(2));
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 4));
        player.getInventory().setItem(1, new ItemStack(Items.DIRT, 4));
        player.getInventory().setItem(2, new ItemStack(KVItems.SPEED_UPGRADE.get()));
        MachineMenu menu = new MachineMenu(1, player.getInventory(), furnace);
        h.assertTrue(menu.hasUpgrades(), "a single-block machine has the upgrade tab");
        int hotbar0 = menu.slots.size() - 9;
        menu.quickMoveStack(player, hotbar0);
        menu.quickMoveStack(player, hotbar0 + 1);
        menu.quickMoveStack(player, hotbar0 + 2);
        h.assertTrue(furnace.count(io.github.grumpydrago.kilovolt.item.UpgradeItem.Kind.SPEED) == 1
                && player.getInventory().getItem(2).isEmpty(), "shift-click fits the upgrade");
        h.assertTrue(furnace.items().getStackInSlot(0).is(Items.IRON_INGOT)
                || furnace.items().getStackInSlot(1).is(Items.IRON_INGOT), "iron went in");
        h.assertTrue(player.getInventory().getItem(1).getCount() == 4, "dirt stayed out");
        h.assertTrue(!menu.slots.get(ElectricMachineBlockEntity.OUTPUT).mayPlace(new ItemStack(Items.IRON_INGOT)),
                "output is take-only");
        h.assertTrue(menu.ratedWatts() > 0, "data synced: " + menu.ratedWatts());
        h.succeed();
    }

    /** The build preview lists every part still missing around an unformed controller, flagging blocked cells. */
    @GameTest(template = "empty_16x12x16")
    public static void structurePreviewListsMissingParts(GameTestHelper h) {
        BlockPos rel = new BlockPos(5, 1, 3);
        h.setBlock(rel, KVBlocks.STEAM_PLANT_CONTROLLER.get().defaultBlockState()
                .setValue(PlantControllerBlock.FACING, Direction.SOUTH));
        BlockPos controller = h.absolutePos(rel);
        Direction facing = h.getLevel().getBlockState(controller).getValue(PlantControllerBlock.FACING);
        List<PreviewPayload.Ghost> all = PreviewPayload.missing(h.getLevel(), controller, facing);
        int cells = 0;
        for (String[] layer : SteamPlantBlockEntity.PATTERN.layers()) {
            for (String row : layer) {
                cells += row.replace(" ", "").replace("C", "").length();
            }
        }
        h.assertTrue(all.size() == cells, "all " + cells + " parts missing, got " + all.size());
        h.assertTrue(all.stream().noneMatch(PreviewPayload.Ghost::blocked), "nothing in the way yet");

        PreviewPayload.Ghost first = all.get(0);
        PreviewPayload.Ghost second = all.get(1);
        h.getLevel().setBlockAndUpdate(first.pos(), first.state());
        h.getLevel().setBlockAndUpdate(second.pos(), Blocks.STONE.defaultBlockState());
        List<PreviewPayload.Ghost> now = PreviewPayload.missing(h.getLevel(), controller, facing);
        h.assertTrue(now.size() == cells - 1, "one placed");
        h.assertTrue(now.stream().anyMatch(g -> g.pos().equals(second.pos()) && g.blocked()), "stone flagged");
        h.succeed();
    }

    /** A run turning a corner: the end of the run becomes the corner, and the run's start stays straight. */
    @GameTest(template = WIDE)
    public static void routesJoinAtCorners(GameTestHelper h) {
        var tray = KVBlocks.CABLE_TRAY.get().defaultBlockState();
        h.setBlock(new BlockPos(1, 1, 1), io.github.grumpydrago.kilovolt.block.CableRouteBlock.straight(tray, Direction.Axis.X));
        h.setBlock(new BlockPos(2, 1, 1), io.github.grumpydrago.kilovolt.block.CableRouteBlock.straight(tray, Direction.Axis.X));
        h.setBlock(new BlockPos(2, 1, 2), io.github.grumpydrago.kilovolt.block.CableRouteBlock.straight(tray, Direction.Axis.Z));
        var corner = h.getBlockState(new BlockPos(2, 1, 1));
        var end = h.getBlockState(new BlockPos(1, 1, 1));
        int west = 1 << 3;
        int south = 1 << 2;
        int east = 1 << 1;
        h.assertTrue(io.github.grumpydrago.kilovolt.block.CableRouteBlock.arms(corner) == (west | south),
                "corner joins west and south, got " + io.github.grumpydrago.kilovolt.block.CableRouteBlock.arms(corner));
        h.assertTrue(io.github.grumpydrago.kilovolt.block.CableRouteBlock.arms(end) == (west | east),
                "end piece runs east-west, got " + io.github.grumpydrago.kilovolt.block.CableRouteBlock.arms(end));
        h.succeed();
    }

    /**
     * Runs laid side by side or stacked stay separate circuits (their slots don't connect), while pieces of one
     * run do.
     */
    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void parallelRoutesStaySeparate(GameTestHelper h) {
        var light = io.github.grumpydrago.kilovolt.block.RouteCable.LIGHT;
        var tray = io.github.grumpydrago.kilovolt.block.CableRouteBlock.straight(
                KVBlocks.CABLE_TRAY.get().defaultBlockState(), Direction.Axis.X)
                .setValue(io.github.grumpydrago.kilovolt.block.CableRouteBlock.SLOTS.get(0), light);
        for (int x = 1; x <= 4; x++) {
            h.setBlock(new BlockPos(x, 1, 1), tray);
            h.setBlock(new BlockPos(x, 1, 2), tray); // alongside
            h.setBlock(new BlockPos(x, 2, 1), tray); // on top
        }
        GridManager grid = GridManager.get(h.getLevel());
        GridManager.NodeKey a = GridManager.NodeKey.slot(h.absolutePos(new BlockPos(2, 1, 1)), 0);
        GridManager.NodeKey along = GridManager.NodeKey.slot(h.absolutePos(new BlockPos(3, 1, 1)), 0);
        GridManager.NodeKey beside = GridManager.NodeKey.slot(h.absolutePos(new BlockPos(2, 1, 2)), 0);
        GridManager.NodeKey above = GridManager.NodeKey.slot(h.absolutePos(new BlockPos(2, 2, 1)), 0);
        h.succeedWhen(() -> {
            h.assertTrue(grid.sameIsland(a, along), "one run is one circuit");
            h.assertTrue(!grid.sameIsland(a, beside), "the run alongside is separate");
            h.assertTrue(!grid.sameIsland(a, above), "the run on top is separate");
            h.assertTrue(io.github.grumpydrago.kilovolt.block.CableRouteBlock.arms(h.getBlockState(new BlockPos(2, 1, 1)))
                    == 0b1010, "still a straight east-west piece");
        });
    }

    /** Sneak-clicking a tray takes out the cable clicked on, not the last one laid; laying fills the lane clicked. */
    @GameTest(template = WIDE)
    public static void routeCableIsPickedByLane(GameTestHelper h) {
        var light = io.github.grumpydrago.kilovolt.block.RouteCable.LIGHT;
        var none = io.github.grumpydrago.kilovolt.block.RouteCable.NONE;
        var slots = io.github.grumpydrago.kilovolt.block.CableRouteBlock.SLOTS;
        BlockPos rel = new BlockPos(5, 1, 1);
        h.setBlock(rel, io.github.grumpydrago.kilovolt.block.CableRouteBlock.straight(
                        KVBlocks.CABLE_TRAY.get().defaultBlockState(), Direction.Axis.X)
                .setValue(slots.get(0), light).setValue(slots.get(1), light).setValue(slots.get(2), light));
        BlockPos pos = h.absolutePos(rel);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        // East-west run: slot lanes lie at z = 3.5, 6.5, 9.5, 12.5 px; click over the second.
        Vec3 click = new Vec3(pos.getX() + 0.5, pos.getY() + 1 / 16.0, pos.getZ() + 6.5 / 16);
        h.getBlockState(rel).useWithoutItem(h.getLevel(), player, new BlockHitResult(click, Direction.UP, pos, false));
        var after = h.getBlockState(rel);
        h.assertTrue(after.getValue(slots.get(1)) == none, "slot 2 taken out");
        h.assertTrue(after.getValue(slots.get(0)) == light && after.getValue(slots.get(2)) == light,
                "slots 1 and 3 kept");
        h.assertTrue(count(player, KVItems.LIGHT_LV_CABLE.get()) == 1, "cable returned");
        // Lay a cable aimed at the empty fourth lane: it goes there, not into the first free slot (2).
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(KVItems.LIGHT_LV_CABLE.get(), 4));
        Vec3 fourth = new Vec3(pos.getX() + 0.5, pos.getY() + 1 / 16.0, pos.getZ() + 12.5 / 16);
        after.useItemOn(player.getMainHandItem(), h.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(fourth, Direction.UP, pos, false));
        var laid = h.getBlockState(rel);
        h.assertTrue(laid.getValue(slots.get(3)) == light && laid.getValue(slots.get(1)) == none,
                "laid in the lane clicked");
        h.succeed();
    }

    /** Clicking a breaker onto a fitted way swaps them: one in, one out, nothing duplicated or lost. */
    @GameTest(template = WIDE)
    public static void boardMenuSwapDoesNotDuplicate(GameTestHelper h) {
        h.setBlock(at(2), KVBlocks.DISTRIBUTION_BOARD.get());
        DistributionBoardBlockEntity board = h.getBlockEntity(at(2));
        board.install(0, new ProtectionSpec(16, TripCurve.B), null);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        BoardMenu menu = new BoardMenu(1, player.getInventory(), board);
        ItemStack mcb = new ItemStack(KVItems.CIRCUIT_BREAKER.get());
        mcb.set(KVDataComponents.PROTECTION.get(), new ProtectionSpec(6, TripCurve.B));
        menu.setCarried(mcb);
        menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
        h.assertTrue(board.waySpec(0) != null && board.waySpec(0).amps() == 6, "the 6 A breaker went in");
        ItemStack carried = menu.getCarried();
        ProtectionSpec out = carried.get(KVDataComponents.PROTECTION.get());
        h.assertTrue(carried.getCount() == 1 && out != null && out.amps() == 16, "the 16 A breaker came out");
        h.succeed();
    }

    /** A hopper under a biomass generator can't pull its fuel out (but one above can feed it). */
    @GameTest(template = WIDE)
    public static void hoppersCantTakeFuel(GameTestHelper h) {
        h.setBlock(at(2), KVBlocks.BIOMASS_GENERATOR.get());
        var cap = h.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                h.absolutePos(at(2)), Direction.DOWN);
        h.assertTrue(cap != null, "fuel slot exposed");
        h.assertTrue(cap.insertItem(0, new ItemStack(Items.COAL, 8), false).isEmpty(), "fuel goes in");
        h.assertTrue(cap.extractItem(0, 64, false).isEmpty(), "but doesn't come out");
        h.assertTrue(cap.getStackInSlot(0).getCount() == 8, "still there");
        h.succeed();
    }

    /** Sneak-using wire cutters on a breaker turns it and reconnects its terminals to the new sides. */
    @GameTest(template = WIDE)
    public static void cuttersTurnDevices(GameTestHelper h) {
        h.setBlock(at(2), KVBlocks.CIRCUIT_BREAKER.get().defaultBlockState()
                .setValue(InlineDeviceBlock.FACING, Direction.EAST));
        Player player = h.makeMockPlayer(GameType.CREATIVE);
        player.setShiftKeyDown(true);
        ItemStack cutters = new ItemStack(KVItems.WIRE_CUTTERS.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, cutters);
        BlockPos pos = h.absolutePos(at(2));
        cutters.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
        h.assertBlockProperty(at(2), InlineDeviceBlock.FACING, Direction.SOUTH);
        InlineDeviceBlockEntity breaker = h.getBlockEntity(at(2));
        GridManager grid = GridManager.get(h.getLevel());
        h.assertTrue(grid.node(breaker.loadKey()) != null
                && grid.node(breaker.loadKey()).connectsThrough(Direction.SOUTH), "load terminal now faces south");
        h.succeed();
    }
}

package io.github.grumpydrago.kilovolt.hazard;

import io.github.grumpydrago.kilovolt.api.event.ArcFlashEvent;
import io.github.grumpydrago.kilovolt.api.event.ElectricShockEvent;
import io.github.grumpydrago.kilovolt.api.event.LightningSurgeEvent;
import net.neoforged.neoforge.common.NeoForge;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.KiloVoltConfig;
import io.github.grumpydrago.kilovolt.block.ConnectorBlock;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.SurgeArresterBlock;
import io.github.grumpydrago.kilovolt.block.TowerPartBlock;
import io.github.grumpydrago.kilovolt.block.UtilityPoleBlock;
import io.github.grumpydrago.kilovolt.blockentity.ChargeControllerBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.DistributionBoardBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InverterBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.SolarInverterBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.TransformerBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.UpsBlockEntity;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.OverheadWires;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.grid.WireGeometry;
import io.github.grumpydrago.kilovolt.item.ArcRatedArmorItem;
import io.github.grumpydrago.kilovolt.item.InsulatingGlovesItem;
import io.github.grumpydrago.kilovolt.registry.KVDamageTypes;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import io.github.grumpydrago.kilovolt.sim.grid.IslandSummary;
import io.github.grumpydrago.kilovolt.sim.hazard.ArcFlash;
import io.github.grumpydrago.kilovolt.sim.hazard.ShockModel;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Electrical hazards in the world: electric shock, arc flash and lightning surges. The physics lives in
 * {@link ShockModel} and {@link ArcFlash}; how hard it hits depends on the {@link KiloVoltConfig#REALISM} preset.
 *
 * <ul>
 *   <li><b>Shock</b>: touching (or coming within the flashover distance of) a live bare MV / HV conductor:
 *       insulators and overhead lines; cutting into a live block. Insulating gloves rated for the voltage
 *       stop it; an RCD upstream (LV) cuts it to a jolt.</li>
 *   <li><b>Arc flash</b>: cutting into live MV / HV gear, opening a disconnector on load, closing a switch out of
 *       phase. Arc-rated clothing takes off its rating.</li>
 *   <li><b>Lightning</b> picks the tallest pole, mast or insulator nearby and sends a surge down the lines:
 *       protection trips (STANDARD), transformers and electronics are destroyed (HARDCORE). A surge arrester
 *       clamps it where it stands.</li>
 * </ul>
 */
@EventBusSubscriber(modid = KiloVolt.MOD_ID)
public final class Hazards {
    /** How close you can get to a live bare conductor before it flashes over to you. */
    public static final double MV_APPROACH = 0.4;
    public static final double HV_APPROACH = 1.5;
    public static final int CONTACT_CHECK_TICKS = 10;
    public static final int LIGHTNING_RADIUS = 16;
    public static final int SURGE_REACH = 128;

    private Hazards() {}

    // ---- realism ----------------------------------------------------------------------------

    public static double shockScale() {
        return switch (KiloVoltConfig.REALISM.get()) {
            case CASUAL -> 0.25;
            case STANDARD -> 1.0;
            case HARDCORE -> 2.5;
        };
    }

    public static double arcScale() {
        return shockScale();
    }

    /** 0: sparks only, 1: protection trips, 2: and transformers / electronics are destroyed. */
    public static int surgeSeverity() {
        return switch (KiloVoltConfig.REALISM.get()) {
            case CASUAL -> 0;
            case STANDARD -> 1;
            case HARDCORE -> 2;
        };
    }

    // ---- shock ------------------------------------------------------------------------------

    /**
     * Shocks {@code entity} touching something at {@code volts}.
     *
     * @param node where it touched, for finding an RCD upstream (null: none can help)
     * @return the damage dealt
     */
    public static float shock(ServerLevel level, LivingEntity entity, double volts, @Nullable NodeKey node) {
        if (volts < 1 || !entity.isAlive() || entity.isSpectator()
                || (entity instanceof Player p && p.getAbilities().invulnerable)) {
            return 0;
        }
        Vec3 at = entity.position().add(0, entity.getBbHeight() * 0.6, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 16, 0.3, 0.4, 0.3, 0.3);
        ItemStack gloves = InsulatingGlovesItem.protecting(entity, volts);
        if (gloves != null) {
            gloves.hurtAndBreak(1, level, entity, item -> {});
            level.playSound(null, entity.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5f, 1.8f);
            return 0;
        }
        double seconds = ShockModel.CONTACT_SECONDS;
        boolean rcd = node != null && volts <= VoltageClass.LV.maxVolts() && tripRcds(level, node);
        if (rcd) {
            seconds = ShockModel.RCD_SECONDS;
        }
        ElectricShockEvent event = NeoForge.EVENT_BUS.post(new ElectricShockEvent(level, entity, volts, rcd,
                (float) (ShockModel.damage(volts, entity.isInWaterRainOrBubble(), seconds) * shockScale())));
        if (event.isCanceled()) {
            return 0;
        }
        double damage = event.getDamage();
        level.playSound(null, entity.blockPosition(), volts > VoltageClass.LV.maxVolts()
                ? SoundEvents.LIGHTNING_BOLT_IMPACT : SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS,
                volts > VoltageClass.LV.maxVolts() ? 0.7f : 1f, 1.6f);
        if (damage <= 0) {
            return 0;
        }
        if (volts > VoltageClass.LV.maxVolts()) {
            entity.igniteForSeconds(3);
        }
        entity.hurt(KVDamageTypes.source(level, KVDamageTypes.ELECTROCUTION), (float) damage);
        return (float) damage;
    }

    /**
     * Trips every closed RCD whose load side {@code node} is on (an earth fault through a body). Searching
     * stops at RCD terminals, so one on the line side of the fault does not count, and at transformers.
     *
     * @return whether any tripped
     */
    public static boolean tripRcds(ServerLevel level, NodeKey node) {
        GridManager grid = GridManager.get(level);
        boolean any = false;
        for (NodeKey key : grid.reach(node, 1024, false, false, k -> rcdAt(level, k) != null)) {
            InlineDeviceBlockEntity rcd = rcdAt(level, key);
            if (rcd != null && rcd.loadKey().equals(key) && rcd.isClosed()) {
                rcd.earthFaultTrip();
                any = true;
            }
        }
        return any;
    }

    private static @Nullable InlineDeviceBlockEntity rcdAt(ServerLevel level, NodeKey key) {
        if (key.slot() == GridManager.BLOCK_SLOT) {
            return null;
        }
        BlockPos pos = BlockPos.of(key.pos());
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof InlineDeviceBlockEntity d
                && d.type() == InlineDeviceBlock.Type.RCD ? d : null;
    }

    // ---- arc flash --------------------------------------------------------------------------

    /**
     * An arcing fault at {@code at} on gear of class {@code voltageClass}, fed by an island that could give
     * {@code capacityWatts}. Burns, sets alight and dazzles everything near it, less what their arc-rated
     * clothing stops.
     *
     * @return incident energy at half a metre, cal/cm²
     */
    public static double arcFlash(ServerLevel level, Vec3 at, VoltageClass voltageClass, double capacityWatts) {
        double watts = ArcFlash.arcWatts(voltageClass, capacityWatts);
        double seconds = ArcFlash.clearingSeconds(voltageClass);
        if (NeoForge.EVENT_BUS.post(new ArcFlashEvent(level, at, voltageClass, capacityWatts,
                ArcFlash.incidentEnergy(watts, seconds, 0.5))).isCanceled()) {
            return 0;
        }
        level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 60, 0.4, 0.4, 0.4, 0.6);
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.1);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 12, 0.4, 0.4, 0.4, 0.02);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.2f, 1.7f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 1f, 1.4f);

        double reach = Math.sqrt(watts * seconds / (4 * Math.PI * ArcFlash.BURN_THRESHOLD * ArcFlash.JOULES_PER_CAL))
                / 100; // metres to the burn threshold
        AABB box = new AABB(at, at).inflate(Math.max(1, Math.min(24, reach)));
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            double d = e.position().add(0, e.getBbHeight() * 0.6, 0).distanceTo(at);
            double cal = ArcFlash.incidentEnergy(watts, seconds, d);
            if (cal < ArcFlash.BURN_THRESHOLD * 0.5) {
                continue;
            }
            if (e instanceof Player p && !(p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof ArcRatedArmorItem)) {
                p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60));
            }
            double damage = ArcFlash.damage(cal, ArcRatedArmorItem.rating(e)) * arcScale();
            if (damage > 0 && !(e instanceof Player p && p.getAbilities().invulnerable)) {
                e.igniteForSeconds((float) Math.min(10, cal));
                e.hurt(KVDamageTypes.source(level, KVDamageTypes.ARC_FLASH), (float) damage);
            }
        }
        double near = ArcFlash.incidentEnergy(watts, seconds, 0.5);
        if (surgeSeverity() >= 2 && near > 8) {
            BlockPos centre = BlockPos.containing(at);
            for (Direction dir : Direction.values()) {
                BlockPos p = centre.relative(dir);
                if (level.getBlockState(p).isAir() && BaseFireBlock.canBePlacedAt(level, p, dir)) {
                    level.setBlockAndUpdate(p, BaseFireBlock.getState(level, p));
                }
            }
        }
        return near;
    }

    /** What the island at {@code key} could give (0 if dead). */
    public static double capacity(GridManager grid, NodeKey key) {
        IslandSummary s = grid.island(key);
        return s == null || !s.energised() ? 0 : s.capacityWatts();
    }

    // ---- contact with bare conductors -------------------------------------------------------

    /** Every {@link #CONTACT_CHECK_TICKS}: entities touching live bare MV / HV insulators and overhead lines. */
    public static void tick(ServerLevel level, GridManager grid) {
        if (level.getGameTime() % CONTACT_CHECK_TICKS != 0) {
            return;
        }
        // Creatures only move where entities tick (near players, or in force-loaded chunks): only gear there
        // is checked, before any (costly) search for entities.
        for (NodeKey key : grid.bareConnectors()) {
            BlockPos pos = BlockPos.of(key.pos());
            if (!level.isPositionEntityTicking(pos)) {
                continue;
            }
            double volts = grid.nodeVolts(key);
            if (volts <= 1) {
                continue;
            }
            AABB box = new AABB(pos).inflate(approach(volts));
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
                shock(level, victim, volts, key);
            }
        }
        java.util.Collection<OverheadWires.Wire> wires = OverheadWires.get(level).all();
        for (OverheadWires.Wire wire : wires) {
            if (wire.spec().voltageClass() == VoltageClass.LV || !level.isLoaded(wire.a()) || !level.isLoaded(wire.b())
                    || !level.isPositionEntityTicking(wire.a()) && !level.isPositionEntityTicking(wire.b())
                    && !level.isPositionEntityTicking(BlockPos.containing(Vec3.atCenterOf(wire.a())
                            .add(Vec3.atCenterOf(wire.b())).scale(0.5)))) {
                continue;
            }
            NodeKey key = NodeKey.block(wire.a());
            double volts = grid.nodeVolts(key);
            if (volts <= 1) {
                continue;
            }
            touchingWire(level, wire, approach(volts)).forEach(victim -> shock(level, victim, volts, key));
        }
    }

    public static double approach(double volts) {
        return volts > VoltageClass.MV.maxVolts() ? HV_APPROACH : MV_APPROACH;
    }

    /** Living entities within {@code approach} of the hanging wire. */
    public static List<LivingEntity> touchingWire(ServerLevel level, OverheadWires.Wire wire, double approach) {
        Vec3 a = WireGeometry.attachPoint(level, wire.a());
        Vec3 b = WireGeometry.attachPoint(level, wire.b());
        double sag = WireGeometry.sag(a, b);
        AABB box = new AABB(a, b).expandTowards(0, -sag, 0).inflate(approach);
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive);
        if (near.isEmpty()) {
            return near;
        }
        int samples = Math.max(8, (int) (a.distanceTo(b) * 4));
        return near.stream().filter(e -> {
            AABB body = e.getBoundingBox().inflate(approach);
            for (int i = 0; i <= samples; i++) {
                if (body.contains(WireGeometry.point(a, b, i / (double) samples, sag))) {
                    return true;
                }
            }
            return false;
        }).toList();
    }

    // ---- cutting into live gear -------------------------------------------------------------

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            breakingLive(level, event.getPlayer(), event.getPos());
        }
    }

    /**
     * A player breaks the block at {@code pos}: if anything there is live they get a shock, and on MV / HV gear
     * an arc flash.
     *
     * @return the touch voltage (0 if dead)
     */
    public static double breakingLive(ServerLevel level, Player player, BlockPos pos) {
        GridManager grid = GridManager.getIfPresent(level);
        if (grid == null || player.getAbilities().instabuild) {
            return 0;
        }
        NodeKey worst = null;
        double volts = 0;
        for (NodeKey key : grid.keysAt(pos)) {
            double v = grid.nodeVolts(key);
            if (v > volts) {
                volts = v;
                worst = key;
            }
        }
        if (worst == null || volts <= 1) {
            return 0;
        }
        ElectricalNode node = grid.node(worst);
        VoltageClass vc = VoltageClass.forVolts(node == null ? volts : node.nominalVolts());
        if (vc != VoltageClass.LV) {
            arcFlash(level, Vec3.atCenterOf(pos), vc, capacity(grid, worst));
        }
        player.displayClientMessage(Component.translatable("message.kilovolt.hazard.live", Units.volts(volts)), true);
        shock(level, player, volts, worst);
        return volts;
    }

    /**
     * A player cuts an overhead wire: if it is live they get a shock (insulating gloves rated for it save them),
     * and on MV / HV an arc flash as well.
     *
     * @return the touch voltage (0 if dead)
     */
    public static double cuttingLive(ServerLevel level, Player player, OverheadWires.Wire wire) {
        GridManager grid = GridManager.getIfPresent(level);
        if (grid == null || player.getAbilities().instabuild) {
            return 0;
        }
        NodeKey a = NodeKey.block(wire.a());
        NodeKey b = NodeKey.block(wire.b());
        double va = grid.nodeVolts(a);
        double vb = grid.nodeVolts(b);
        NodeKey worst = va >= vb ? a : b;
        double volts = Math.max(va, vb);
        if (volts <= 1) {
            return 0;
        }
        VoltageClass vc = wire.spec().voltageClass();
        if (vc != VoltageClass.LV) {
            arcFlash(level, player.getEyePosition(), vc, capacity(grid, worst));
        }
        player.displayClientMessage(Component.translatable("message.kilovolt.hazard.live", Units.volts(volts)), true);
        shock(level, player, volts, worst);
        return volts;
    }

    // ---- lightning --------------------------------------------------------------------------

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof LightningBolt bolt && event.getLevel() instanceof ServerLevel level
                && !event.loadedFromDisk()) {
            BlockPos target = attractor(level, bolt.blockPosition());
            if (target != null) {
                bolt.moveTo(target.getX() + 0.5, target.getY() + 1, target.getZ() + 0.5);
            }
            surge(level, target != null ? target : bolt.blockPosition().below());
        }
    }

    /**
     * The insulator, mast or pole the strike attaches to, within {@link #LIGHTNING_RADIUS} blocks: the tallest,
     * less a quarter of a block per block of distance (the leader comes down near where it was going), or null.
     */
    public static @Nullable BlockPos attractor(ServerLevel level, BlockPos strike) {
        BlockPos best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -LIGHTNING_RADIUS; dx <= LIGHTNING_RADIUS; dx++) {
            for (int dz = -LIGHTNING_RADIUS; dz <= LIGHTNING_RADIUS; dz++) {
                int x = strike.getX() + dx;
                int z = strike.getZ() + dz;
                if (!level.isLoaded(p.set(x, strike.getY(), z))) {
                    continue;
                }
                // Highest pole / mast / insulator in the column (they're thin: not in the motion heightmap).
                int top = Math.min(level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), strike.getY() + 48);
                for (int y = top; y >= strike.getY() - 8; y--) {
                    Block block = level.getBlockState(p.set(x, y, z)).getBlock();
                    if (block instanceof ConnectorBlock || block instanceof TowerPartBlock
                            || block instanceof UtilityPoleBlock) {
                        double score = y - 0.25 * Math.sqrt(dx * dx + dz * dz);
                        if (score > bestScore) {
                            best = p.immutable();
                            bestScore = score;
                        }
                        break;
                    }
                }
            }
        }
        return best;
    }

    /**
     * A lightning surge enters the grid near {@code at} and travels along every line (flashing over open
     * contacts) until a surge arrester clamps it.
     *
     * @return the block positions it reached (unclamped)
     */
    public static Set<BlockPos> surge(ServerLevel level, BlockPos at) {
        Set<BlockPos> hit = new HashSet<>();
        GridManager grid = GridManager.getIfPresent(level);
        if (grid == null) {
            return hit;
        }
        // It enters at the grid block nearest the strike (within 2 blocks).
        BlockPos entry = null;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 2, 2))) {
            if (!grid.keysAt(p).isEmpty() && (entry == null || p.distSqr(at) < entry.distSqr(at))) {
                entry = p.immutable();
            }
        }
        if (entry == null) {
            return hit;
        }
        Set<NodeKey> reached = new HashSet<>();
        for (NodeKey start : grid.keysAt(entry)) {
            if (!reached.contains(start)) {
                reached.addAll(grid.reach(start, SURGE_REACH, true, true, k -> arrested(level, k)));
            }
        }
        LightningSurgeEvent event = NeoForge.EVENT_BUS.post(new LightningSurgeEvent(level, at, surgeSeverity()));
        if (event.isCanceled()) {
            return hit;
        }
        int severity = event.getSeverity();
        for (NodeKey key : reached) {
            BlockPos pos = BlockPos.of(key.pos());
            if (!level.isLoaded(pos)) {
                continue;
            }
            if (arrested(level, key)) {
                io.github.grumpydrago.kilovolt.progression.Milestone.LIGHTNING_CLAMPED.awardNear(level, pos);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.5,
                        pos.getZ() + 0.5, 20, 0.3, 0.3, 0.3, 0.4);
                continue;
            }
            if (!hit.add(pos.immutable())) {
                continue;
            }
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    6, 0.3, 0.3, 0.3, 0.3);
            BlockEntity be = level.getBlockEntity(pos);
            if (severity >= 1 && be instanceof InlineDeviceBlockEntity device) {
                device.surgeTrip();
            }
            if (severity >= 1 && be instanceof DistributionBoardBlockEntity board) {
                board.surgeTrip();
            }
            if (severity >= 2 && (be instanceof TransformerBlockEntity || be instanceof InverterBlockEntity
                    || be instanceof UpsBlockEntity || be instanceof SolarInverterBlockEntity
                    || be instanceof ChargeControllerBlockEntity)) {
                level.sendParticles(ParticleTypes.EXPLOSION, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        1, 0, 0, 0, 0);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                        12, 0.3, 0.3, 0.3, 0.02);
                level.destroyBlock(pos, false);
            }
        }
        return hit;
    }

    /** Whether a surge arrester touches the block of {@code key}. */
    public static boolean arrested(ServerLevel level, NodeKey key) {
        BlockPos pos = BlockPos.of(key.pos());
        if (!level.isLoaded(pos)) {
            return false;
        }
        for (Direction dir : Direction.values()) {
            BlockState state = level.getBlockState(pos.relative(dir));
            if (state.getBlock() instanceof SurgeArresterBlock) {
                return true;
            }
        }
        return false;
    }
}

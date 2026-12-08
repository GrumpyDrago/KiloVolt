package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.KiloVoltConfig;
import io.github.grumpydrago.kilovolt.block.Fixture;
import io.github.grumpydrago.kilovolt.block.FloodlightBlock;
import io.github.grumpydrago.kilovolt.block.LightFixtureBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.block.StreetLightBlock;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.LightBeams;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.item.BulbItem;
import io.github.grumpydrago.kilovolt.item.InsulatingGlovesItem;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import io.github.grumpydrago.kilovolt.sim.lighting.Bulb;
import io.github.grumpydrago.kilovolt.sim.lighting.LampState;
import io.github.grumpydrago.kilovolt.sim.lighting.LampTechnology;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A light fitting and the lamp in it (see {@link LampTechnology} for how each kind behaves). Each tick it reads the
 * voltage at its terminals, runs the lamp's state ({@link LampState}), asks the grid for the power the lamp takes at
 * that voltage and power factor, and sets its block's light level from the light the lamp actually gives. Lamps
 * wear while lit, faster on overvoltage, and burn out. Floodlights and street lights also light where their beam
 * lands ({@link LightBeams}); a street light switches itself by photocell.
 */
public class LightFixtureBlockEntity extends ElectricalBlockEntity implements ServerTicking, ComparatorSource {
    /** How often beams are re-aimed while lit, ticks. */
    static final int BEAM_TICKS = 20;
    /** A photocell's reading: lights below this sky light, puts out above {@link #PHOTOCELL_OFF}. */
    static final int PHOTOCELL_ON = 8;
    static final int PHOTOCELL_OFF = 11;
    /** Ticks a filament lamp stays too hot to touch after it goes out. */
    static final int COOL_TICKS = 200;

    private ItemStack bulb = ItemStack.EMPTY;
    /** Lit hours on the fitted lamp (kept here and written back to the item when it leaves or is saved). */
    private double hours;
    /** A correction capacitor is fitted to the ballast. */
    private boolean corrected;
    private final LampState lamp = new LampState();
    private double voltsPu;
    private double watts;
    private int hotTicks;
    private List<BlockPos> beams = List.of();
    private int beamLevel = -1;
    private boolean dark;
    private long photocellSwitchAt = -1;

    public LightFixtureBlockEntity(BlockPos pos, BlockState state) {
        this(KVBlockEntities.LAMP.get(), pos, state);
    }

    protected LightFixtureBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public Fixture fixture() {
        return getBlockState().getBlock() instanceof LightFixtureBlock b ? b.fixture() : Fixture.LAMP;
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.load(ElectricalNode.Kind.LOAD, 1); // lighting is shed after other loads
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.LAMP;
    }

    public ItemStack bulb() {
        return bulb;
    }

    public @Nullable Bulb bulbType() {
        return BulbItem.bulbOf(bulb);
    }

    public boolean corrected() {
        return corrected;
    }

    /** Fits {@code stack} (one lamp) and returns the lamp that was in it (or empty). */
    public ItemStack swapBulb(ItemStack stack, @Nullable Player player) {
        ItemStack old = removeBulb(player);
        bulb = stack;
        hours = BulbItem.hours(stack);
        lamp.extinguish();
        setChanged();
        return old;
    }

    /** Takes the lamp out (a hot filament lamp burns a bare hand). */
    public ItemStack removeBulb(@Nullable Player player) {
        if (bulb.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Bulb type = bulbType();
        if (player != null && hotTicks > 0 && type != null && type.technology.isFilament()
                && InsulatingGlovesItem.protecting(player, 0) == null && level instanceof ServerLevel server) {
            player.hurt(server.damageSources().hotFloor(), type.ratedWatts >= 200 ? 3f : 1f);
            player.displayClientMessage(Component.translatable("message.kilovolt.light.hot")
                    .withStyle(ChatFormatting.RED), true);
        }
        ItemStack out = bulb;
        BulbItem.setHours(out, (float) hours);
        bulb = ItemStack.EMPTY;
        hours = 0;
        lamp.extinguish();
        setChanged();
        return out;
    }

    /** Fits a power-factor correction capacitor to the ballast. @return false if it already has one */
    public boolean fitCapacitor() {
        if (corrected || !fixture().ballast) {
            return false;
        }
        corrected = true;
        setChanged();
        return true;
    }

    /** What drops when the fitting is broken. */
    public List<ItemStack> contents() {
        List<ItemStack> out = new ArrayList<>();
        if (!bulb.isEmpty()) {
            ItemStack b = bulb.copy();
            BulbItem.setHours(b, (float) hours);
            out.add(b);
        }
        if (corrected) {
            out.add(new ItemStack(KVItems.POWER_FACTOR_CORRECTOR.get()));
        }
        return out;
    }

    public boolean ownsBeam(BlockPos pos) {
        return beams.contains(pos);
    }

    /** Power factor of the lamp in this fitting. */
    public double powerFactor() {
        Bulb b = bulbType();
        if (b == null) {
            return 1;
        }
        return corrected && fixture().ballast ? b.technology.correctedPowerFactor : b.technology.powerFactor;
    }

    /** Whether the photocell (street lights) or nothing at all keeps it off. */
    protected boolean switchedOn() {
        return fixture() != Fixture.STREET_LIGHT || dark;
    }

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        GridManager.NodeKey key = GridManager.NodeKey.block(worldPosition);
        if (fixture() == Fixture.STREET_LIGHT) {
            photocell(level);
        }
        Bulb type = bulbType();
        boolean usable = type != null && hours < type.lifeHours;
        voltsPu = grid.loadVoltsPerUnit(key);
        LampTechnology tech = type == null ? LampTechnology.FILAMENT : type.technology;
        lamp.tick(tech, voltsPu, usable && switchedOn(), level.random.nextDouble());
        watts = usable && switchedOn() ? type.ratedWatts * lamp.demand() : 0;
        grid.setDemand(key, watts, powerFactor());

        double flux = lamp.flux();
        if (watts > 0 && grid.servedWatts(key) < 0.3 * watts) {
            flux = 0; // shed, or so browned out it's barely glowing
        }
        if (usable) {
            wear(level, type, tech);
        }
        int light = usable ? LampTechnology.lightLevel(type.fullLight, flux) : 0;
        if (light > 0 && tech.isFilament()) {
            hotTicks = COOL_TICKS;
        } else if (hotTicks > 0) {
            hotTicks--;
        }
        BlockState state = getBlockState();
        Fixture.Glow glow = type == null ? state.getValue(LightFixtureBlock.GLOW) : Fixture.Glow.of(type.glow);
        if (state.getValue(LightFixtureBlock.LIGHT) != light || state.getValue(LightFixtureBlock.GLOW) != glow) {
            level.setBlock(worldPosition, state.setValue(LightFixtureBlock.LIGHT, light)
                    .setValue(LightFixtureBlock.GLOW, glow), Block.UPDATE_CLIENTS);
        }
        aimBeams(level, light);
    }

    private void wear(ServerLevel level, Bulb type, LampTechnology tech) {
        double scale = KiloVoltConfig.BULB_LIFE_SCALE.get();
        if (scale <= 0) {
            return;
        }
        double add = 0;
        if (lamp.lit()) {
            add += tech.wearRate(voltsPu) / Bulb.TICKS_PER_HOUR;
        }
        if (lamp.started()) {
            add += tech.hoursPerStart();
        }
        if (add <= 0) {
            return;
        }
        hours += add / scale;
        if (level.getGameTime() % 100 == 0) {
            setChanged();
        }
        if (hours >= type.lifeHours) {
            hours = type.lifeHours;
            lamp.extinguish();
            level.playSound(null, worldPosition, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.4f, 1.8f);
            level.sendParticles(ParticleTypes.SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                    worldPosition.getZ() + 0.5, 4, 0.1, 0.1, 0.1, 0.01);
            setChanged();
        }
    }

    /** Street light photocell: switches at dusk and dawn, each head after its own short delay. */
    private void photocell(ServerLevel level) {
        if (level.getGameTime() % 10 != 0) {
            return;
        }
        int sky = level.getBrightness(LightLayer.SKY, worldPosition) - level.getSkyDarken();
        boolean want = dark ? sky < PHOTOCELL_OFF : sky < PHOTOCELL_ON;
        if (want == dark) {
            photocellSwitchAt = -1;
        } else if (photocellSwitchAt < 0) {
            photocellSwitchAt = level.getGameTime() + level.random.nextInt(40);
        } else if (level.getGameTime() >= photocellSwitchAt) {
            dark = want;
            photocellSwitchAt = -1;
            setChanged();
        }
    }

    /** Floodlights and street lights: put light where the beam lands. */
    private void aimBeams(ServerLevel level, int light) {
        Fixture f = fixture();
        if (f != Fixture.FLOODLIGHT && f != Fixture.STREET_LIGHT) {
            return;
        }
        if (light <= 0) {
            if (!beams.isEmpty()) {
                LightBeams.releaseAll(level, worldPosition, beams);
                beams = List.of();
            }
            beamLevel = -1;
            return;
        }
        if (light == beamLevel && Math.floorMod(level.getGameTime() + worldPosition.hashCode(), BEAM_TICKS) != 0) {
            return;
        }
        beamLevel = light;
        Map<BlockPos, Integer> wanted = f == Fixture.FLOODLIGHT ? floodBeams(level, light) : streetBeams(level, light);
        beams = LightBeams.update(level, worldPosition, beams, wanted);
    }

    private Map<BlockPos, Integer> floodBeams(ServerLevel level, int light) {
        Map<BlockPos, Integer> out = new LinkedHashMap<>();
        Vec3 aim = FloodlightBlock.aim(getBlockState());
        Vec3 from = Vec3.atCenterOf(worldPosition);
        BlockPos last = null;
        int nextMark = 8;
        for (double d = 1; d <= FloodlightBlock.REACH; d += 0.5) {
            BlockPos p = BlockPos.containing(from.add(aim.scale(d)));
            if (p.equals(worldPosition) || p.equals(last)) {
                continue;
            }
            if (!level.isLoaded(p) || !passable(level, p)) {
                break;
            }
            last = p;
            if (d >= nextMark) {
                out.put(p, light - 4 - nextMark / 8);
                nextMark += 8;
            }
        }
        if (last != null && last.distSqr(worldPosition) > 4) {
            out.put(last, light - 1 - (int) Math.sqrt(last.distSqr(worldPosition)) / 8);
        }
        return out;
    }

    private Map<BlockPos, Integer> streetBeams(ServerLevel level, int light) {
        Map<BlockPos, Integer> out = new LinkedHashMap<>();
        BlockPos p = worldPosition.below();
        BlockPos last = null;
        for (int d = 1; d <= StreetLightBlock.REACH; d++, p = p.below()) {
            if (!level.isLoaded(p) || !passable(level, p)) {
                break;
            }
            last = p;
        }
        if (last != null && worldPosition.getY() - last.getY() >= 3) {
            out.put(last, light - 1 - (worldPosition.getY() - last.getY()) / 6);
        }
        return out;
    }

    private static boolean passable(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.isAir() || s.getBlock() instanceof io.github.grumpydrago.kilovolt.block.LightBeamBlock;
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel server && !beams.isEmpty()) {
            LightBeams.releaseAll(server, worldPosition, beams);
            beams = List.of();
        }
        super.setRemoved();
    }

    // ---- readouts ---------------------------------------------------------------------------

    private final ComparatorSource.Tracker comparator = new ComparatorSource.Tracker();

    @Override
    public ComparatorSource.Tracker comparatorTracker() {
        return comparator;
    }

    /** The light level it gives. */
    @Override
    public int comparatorSignal() {
        return getBlockState().getValue(LightFixtureBlock.LIGHT);
    }

    public Component statusMessage() {
        Component name = Component.translatable(getBlockState().getBlock().getDescriptionId());
        Bulb type = bulbType();
        if (type == null) {
            return name.copy().append(": ").append(Component.translatable("message.kilovolt.light.empty")
                    .withStyle(ChatFormatting.GOLD));
        }
        Component lampName = bulb.getHoverName();
        if (hours >= type.lifeHours) {
            return name.copy().append(": ").append(Component.translatable("message.kilovolt.light.burnt_out",
                    lampName).withStyle(ChatFormatting.RED));
        }
        if (!switchedOn()) {
            return name.copy().append(": ").append(Component.translatable("message.kilovolt.light.photocell_day",
                    lampName));
        }
        if (voltsPu <= 0) {
            return name.copy().append(": ").append(Component.translatable("message.kilovolt.light.no_power",
                    lampName).withStyle(ChatFormatting.GOLD));
        }
        String life = String.format(java.util.Locale.ROOT, "%,.0f", Math.max(0, type.lifeHours - hours));
        String volts = Units.volts(voltsPu * ElectricalNode.LV_VOLTS);
        if (!lamp.lit()) {
            Component why = Component.translatable(lamp.coolTicks() > 0 ? "message.kilovolt.light.cooling"
                    : type.technology.isDischarge() ? "message.kilovolt.light.striking"
                    : "message.kilovolt.light.too_low", Units.seconds(lamp.coolTicks() / 20.0));
            return name.copy().append(": ").append(Component.translatable("message.kilovolt.light.dark", lampName,
                    volts, why).withStyle(ChatFormatting.GOLD));
        }
        Component status = Component.translatable("message.kilovolt.light.lit", lampName, Units.watts(watts),
                volts, getBlockState().getValue(LightFixtureBlock.LIGHT), life);
        if (type.technology == LampTechnology.SODIUM && lamp.warmth() < 1) {
            status = status.copy().append(" ").append(Component.translatable("message.kilovolt.light.warming",
                    Units.percent(lamp.warmth())));
        }
        return name.copy().append(": ").append(status);
    }

    /** For readouts (Jade, multimeter). */
    public CompoundTag snapshot() {
        CompoundTag t = new CompoundTag();
        Bulb type = bulbType();
        if (type != null) {
            t.putString("bulb", bulb.getDescriptionId());
            t.putDouble("life", Math.max(0, 1 - hours / type.lifeHours));
            t.putDouble("pf", powerFactor());
        }
        t.putInt("light", getBlockState().getValue(LightFixtureBlock.LIGHT));
        return t;
    }

    // ---- saving -----------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("kvFixture", true);
        if (!bulb.isEmpty()) {
            BulbItem.setHours(bulb, (float) hours);
            tag.put("bulb", bulb.save(registries));
        }
        tag.putDouble("hours", hours);
        tag.putBoolean("corrected", corrected);
        tag.putBoolean("dark", dark);
        tag.putInt("cool", lamp.coolTicks());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (!tag.contains("kvFixture")) {
            // A lamp from before lamps had bulbs: it keeps the 60 W incandescent light it always had.
            bulb = new ItemStack(KVItems.bulb(Bulb.INCANDESCENT));
            hours = 0;
            return;
        }
        bulb = tag.contains("bulb") ? ItemStack.parseOptional(registries, tag.getCompound("bulb")) : ItemStack.EMPTY;
        hours = tag.getDouble("hours");
        corrected = tag.getBoolean("corrected");
        dark = tag.getBoolean("dark");
        lamp.setCoolTicks(tag.getInt("cool"));
    }

    /** Fits a new lamp of {@code type} to the fitting at {@code pos} (world setup, tests). */
    public static void fitNew(net.minecraft.world.level.Level level, BlockPos pos, Bulb type) {
        if (level.getBlockEntity(pos) instanceof LightFixtureBlockEntity f) {
            f.swapBulb(new ItemStack(KVItems.bulb(type)), null);
        }
    }
}

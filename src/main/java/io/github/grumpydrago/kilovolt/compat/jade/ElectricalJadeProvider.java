package io.github.grumpydrago.kilovolt.compat.jade;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.grid.Readings;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Live readings on hover: the server takes a {@link Readings#snapshot}, the client renders it. */
public enum ElectricalJadeProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final ResourceLocation UID = KiloVolt.id("electrical");
    private static final String KEY = "kilovolt";

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (accessor.getLevel() instanceof ServerLevel level) {
            CompoundTag snapshot = Readings.snapshot(level, accessor.getPosition());
            if (snapshot != null) {
                data.put(KEY, snapshot);
            }
        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (!data.contains(KEY)) {
            return;
        }
        for (Component line : Readings.lines(data.getCompound(KEY), accessor.getPlayer().isShiftKeyDown())) {
            tooltip.add(line);
        }
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}

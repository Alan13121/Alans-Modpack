package dev.alan.atlas;

import dev.alan.atlas.api.AtlasPlugin;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** What the other mods have said, asked once. */
final class Plugins implements AtlasPlugin.Registry {
    private static Plugins loaded;
    final Map<BlockEntityType<?>, AtlasPlugin.Judge<?>> judges = new HashMap<>();
    final List<AtlasPlugin.Company> companies = new ArrayList<>();
    final List<AtlasPlugin.Whereabouts> whereabouts = new ArrayList<>();
    final List<AtlasPlugin.Farsight> farsights = new ArrayList<>();

    static Plugins get() {
        if (loaded != null) return loaded;
        loaded = new Plugins();
        for (var container : FabricLoader.getInstance().getEntrypointContainers("atlas", AtlasPlugin.class)) {
            try {
                container.getEntrypoint().register(loaded);
            } catch (RuntimeException | LinkageError e) {
                AtlasMod.LOG.error("The map cannot use what {} says about its places", container.getProvider().getMetadata().getId(), e);
            }
        }
        return loaded;
    }

    @Override public <T extends BlockEntity> void place(BlockEntityType<T> type, AtlasPlugin.Judge<T> judge) { judges.put(type, judge); }
    @Override public void companions(AtlasPlugin.Company company) { companies.add(company); }
    @Override public void players(AtlasPlugin.Whereabouts where) { whereabouts.add(where); }
    @Override public void farsight(AtlasPlugin.Farsight sight) { farsights.add(sight); }
}

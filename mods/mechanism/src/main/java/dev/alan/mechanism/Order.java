package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * What a puppet has been told, whatever it holds in its hands.
 * @param dimension where all of it is
 * @param depot the chest that everything goes to
 * @param from the chest that a carrier takes things out of
 * @param ores only dig these
 * @param follow carry what lies about for its owner
 * @param rest do nothing
 * @param only what it is about, nothing for everything
 * @param site what a builder builds, and where
 */
public record Order(ResourceKey<Level> dimension, Optional<Frame> area, Optional<BlockPos> depot, Optional<BlockPos> from, boolean ores, boolean follow, boolean rest, List<Item> only, Optional<Site> site) {
    public static final int MOST_SIDE = 64, MOST_ITEMS = 9;
    public static final Order NONE = new Order(Level.OVERWORLD, Optional.empty(), Optional.empty(), Optional.empty(), false, false, false, List.of(), Optional.empty());

    public static final Codec<Order> CODEC = RecordCodecBuilder.create(i -> i.group(ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Order::dimension),
        Frame.CODEC.optionalFieldOf("area").forGetter(Order::area),
        BlockPos.CODEC.optionalFieldOf("depot").forGetter(Order::depot),
        BlockPos.CODEC.optionalFieldOf("from").forGetter(Order::from),
        Codec.BOOL.optionalFieldOf("ores", false).forGetter(Order::ores),
        Codec.BOOL.optionalFieldOf("follow", false).forGetter(Order::follow),
        Codec.BOOL.optionalFieldOf("rest", false).forGetter(Order::rest),
        BuiltInRegistries.ITEM.byNameCodec().listOf().optionalFieldOf("only", List.of()).forGetter(Order::only),
        Site.CODEC.optionalFieldOf("site").forGetter(Order::site)).apply(i, Order::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Order> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    /** Whether an area may be given to a puppet. */
    public static boolean fits(Frame area) {
        for (var axis : Direction.Axis.VALUES) if (area.size(axis) < 1 || area.size(axis) > MOST_SIDE) return false;
        return true;
    }

    /** With what is new; the rest stays, unless it was meant for another world. */
    public Order with(ResourceKey<Level> dimension, Optional<Frame> area, Optional<BlockPos> depot, Optional<BlockPos> from) {
        boolean same = dimension == this.dimension;
        return new Order(dimension, area.or(() -> same ? this.area : Optional.empty()), depot.or(() -> same ? this.depot : Optional.empty()), from.or(() -> same ? this.from : Optional.empty()), ores, follow, false, only, same ? site : Optional.empty());
    }
    /** Build this; the chest stays. */
    public Order withSite(ResourceKey<Level> dimension, Site site) { return new Order(dimension, area, dimension == this.dimension ? depot : Optional.empty(), from, ores, follow, false, only, Optional.of(site)); }
    public Order withOres(boolean ores) { return new Order(dimension, area, depot, from, ores, follow, rest, only, site); }
    public Order withFollow(boolean follow) { return new Order(dimension, area, depot, from, ores, follow, rest, only, site); }
    public Order withRest(boolean rest) { return new Order(dimension, area, depot, from, ores, follow, rest, only, site); }
    Order withoutDepot() { return new Order(dimension, area, Optional.empty(), from, ores, follow, rest, only, site); }

    /** Puts an item into a place of the list, or takes out what is there. */
    public Order with(int place, Item item) {
        var only = new ArrayList<>(this.only);
        boolean there = place < only.size(), none = item == Items.AIR;
        if (none && there) only.remove(place);
        else if (!none && !only.contains(item)) {
            if (there) only.set(place, item);
            else if (only.size() < MOST_ITEMS) only.add(item);
        }
        return new Order(dimension, area, depot, from, ores, follow, rest, List.copyOf(only), site);
    }

    boolean wants(Item item) { return only.isEmpty() || only.contains(item); }
}

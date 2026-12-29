package dev.alan.cultivation;

import dev.alan.atlas.api.AtlasPlugin;
import dev.alan.atlas.api.Companion;
import dev.alan.atlas.map.PlaceKind;
import dev.alan.atlas.map.Sign;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.ArrayType;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.demon.DemonContent;
import dev.alan.cultivation.garden.GardenContent;
import dev.alan.cultivation.garden.Plant;
import dev.alan.cultivation.garden.SpiritRootBlockEntity;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.secret.SecretContent;
import dev.alan.cultivation.sense.SenseKind;
import dev.alan.cultivation.sense.Sensing;
import dev.alan.cultivation.sense.SpiritSenses;
import dev.alan.cultivation.spell.SoulWalk;
import java.util.function.Consumer;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

/** What cultivators have on the map: gates, teleport arrays, jianmus, their own plants, their pet and the body they are not in. */
public final class CultivationAtlasPlugin implements AtlasPlugin {
    private static final int BODY = 0x8A1C2E, RED = 0xE0241C;

    @Override public void register(Registry registry) {
        registry.place(SecretContent.CORE_ENTITY, (player, gate) -> PlaceKind.GATE);
        registry.place(ArrayContent.ENTITY, (player, array) -> array.type() == ArrayType.TELEPORT && open(player, array) ? PlaceKind.ARRAY : null);
        registry.place(GardenContent.ROOT_ENTITY, CultivationAtlasPlugin::plant);
        registry.companions(CultivationAtlasPlugin::companions);
        // The soul is not seen, but the body it has left is.
        registry.players((player, at) -> {
            var anchor = SoulWalk.away(player) ? player.getAttached(CultivationMod.SOUL_ANCHOR) : null;
            return anchor == null || anchor.dimension() != player.level().dimension() ? at : anchor.position();
        });
        registry.farsight(new Farsight() {
            @Override public boolean may(ServerPlayer player, ChunkPos chunk) { return SpiritSenses.far(player, chunk); }
            @Override public @Nullable Companion seen(ServerPlayer player, Entity entity) { return CultivationAtlasPlugin.seen(entity); }
            @Override public void began(ServerPlayer player) { Guide.grant(player, "ch8/far_sight"); }
        });
    }

    private static @Nullable Companion seen(Entity entity) {
        var kind = Sensing.of(entity);
        if (kind == null) return null;
        var beast = kind == SenseKind.ENEMY && entity instanceof Beast one ? one : null;
        return new Companion(entity.getUUID(), Sensing.name(entity), entity.position(), beast == null ? Sign.DOT : beast.isKing() ? Sign.CROWN : Sign.BEAST,
            beast != null ? beast.kind().element.color : kind == SenseKind.ENEMY ? RED : kind.color & 0xFFFFFF);
    }

    /** What stands on somebody else's island is their business. */
    private static boolean open(ServerPlayer player, BlockEntity block) {
        return player.level().dimension() != Grottos.DIMENSION || Grottos.reachable(player, GlobalPos.of(Grottos.DIMENSION, block.getBlockPos()));
    }

    /** A jianmu matters to everybody once it carries people; before that, like any other plant, only to whoever planted it. */
    private static @Nullable PlaceKind plant(ServerPlayer player, SpiritRootBlockEntity root) {
        boolean own = player.getUUID().equals(root.planter());
        if (root.plant() == Plant.JIANMU) return own || root.carries() && open(player, root) ? PlaceKind.JIANMU : null;
        return own ? PlaceKind.PLANT : null;
    }

    private static void companions(ServerPlayer player, Consumer<Companion> out) {
        var pet = Pets.body(player);
        if (pet != null && pet.isAlive() && pet.level() == player.level() && player.getVehicle() != pet)
            out.accept(new Companion(pet.getUUID(), pet.getDisplayName(), pet.position(), Sign.PAW, pet.kind().element.color));
        var state = DemonContent.state(player);
        state.other().filter(body -> body.dimension() == player.level().dimension()).ifPresent(body -> out.accept(new Companion(player.getUUID(),
            Component.translatable(state.avatar() ? "cultivation.atlas.body" : "cultivation.atlas.avatar"), body.position(), Sign.BODY, BODY)));
    }
}

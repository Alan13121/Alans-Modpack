package dev.alan.cultivation.client;

import dev.alan.atlas.client.api.AtlasClientPlugin;
import dev.alan.atlas.client.api.Look;
import dev.alan.atlas.client.api.MapIcon;
import dev.alan.atlas.map.Sign;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.sense.SenseKind;
import dev.alan.cultivation.sense.Senses;
import dev.alan.cultivation.sense.Sensing;
import dev.alan.cultivation.sense.SpiritSenses;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

/**
 * Beasts and their kings have signs of their own on the map, in the colour of their element. Whatever the player perceives through walls is on it as well: by the
 * spirit sense, the sight of soul cultivators, tea, or a listening bamboo.
 */
public final class CultivationAtlasClientPlugin implements AtlasClientPlugin {
    @Override public void register(Registry registry) {
        registry.look(entity -> entity instanceof Beast beast ? new Look(beast.isKing() ? Sign.CROWN : Sign.BEAST, beast.kind().element.color) : null);
        registry.icons(CultivationAtlasClientPlugin::perceived);
        registry.farsight(client -> client.player != null && client.player.isAlive() && !ShapeshiftLink.transformed(client.player) && SpiritSenses.tier(client.player) >= Senses.DEITY
            ? Component.translatable("cultivation.sense.far") : null);
    }

    private static void perceived(Minecraft client, Consumer<MapIcon> out) {
        if (client.level == null || client.player == null) return;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity == client.getCameraEntity() || SpiritSense.color(entity) == 0 && SoulSight.color(entity) == 0 && BambooHearing.color(entity) == 0) continue;
            var kind = Sensing.of(entity);
            if (kind != null && entity != client.player.getRootVehicle()) out.accept(icon(entity, kind));
        }
        // The same chest may be known twice.
        var known = new HashSet<BlockPos>();
        for (var block : SpiritSense.blocks()) block(block.pos(), block.kind(), known, out);
        for (var pos : TeaSenses.chests()) block(pos, SenseKind.CHEST, known, out);
        for (var pos : TeaSenses.ores()) block(pos, SenseKind.ORE, known, out);
    }

    private static MapIcon icon(Entity entity, SenseKind kind) {
        // Enemies look like the map shows them anyway.
        var look = kind == SenseKind.ENEMY ? entity instanceof Mob mob ? Look.of(mob) : null : new Look(Sign.DOT, kind.color & 0xFFFFFF);
        if (look == null) look = Look.ENEMY;
        var name = Sensing.name(entity);
        var foe = SpiritSense.foe(entity);
        return MapIcon.of(entity, look.sign(), look.color()).name(name).note(foe == null ? name : Component.translatable("cultivation.sense.note", name, foe.line()));
    }

    private static void block(BlockPos pos, SenseKind kind, Set<BlockPos> known, Consumer<MapIcon> out) {
        if (!known.add(pos)) return;
        var name = kind == SenseKind.CHEST ? Component.translatable("cultivation.sense.chest") : Minecraft.getInstance().level.getBlockState(pos).getBlock().getName();
        out.accept(MapIcon.at(pos.getX() + 0.5, pos.getZ() + 0.5, kind == SenseKind.CHEST ? Sign.CHEST : Sign.DOT, kind.color & 0xFFFFFF, name).note(name));
    }
}

package dev.alan.shapeshift;

import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.player.Player;

/** Looks up which entity types can be used as forms and their base stats. Works on both sides. */
public final class Forms {
    /** Creatures nobody can turn into, whatever the config says. Other mods add theirs in their own data. */
    private static final TagKey<EntityType<?>> NO_FORM = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("shapeshift", "no_form"));
    private Forms() {}
    public static String id(EntityType<?> type) { return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString(); }
    public static Optional<EntityType<?>> type(String id) {
        var parsed = Identifier.tryParse(id);
        return parsed == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.getOptional(parsed);
    }
    /** Living, non-player entities with attributes that are not tagged {@code shapeshift:no_form}. The config blocklist is checked separately on the server. */
    @SuppressWarnings("deprecation")
    public static boolean isLivingForm(EntityType<?> type) {
        return type != EntityTypes.PLAYER && DefaultAttributes.hasSupplier(type) && !type.builtInRegistryHolder().is(NO_FORM);
    }
    public static EntityDimensions dimensions(EntityType<?> type) { return type.getDimensions(); }
    /** The form a player currently has, or empty when human. */
    public static Optional<EntityType<?>> current(Player player) {
        String id = player.getAttached(ShapeshiftMod.FORM);
        return id == null ? Optional.empty() : type(id).filter(Forms::isLivingForm);
    }
}

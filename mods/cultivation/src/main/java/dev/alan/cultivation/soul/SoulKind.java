package dev.alan.cultivation.soul;

import dev.alan.cultivation.CultivationMod;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

/** What the kind of creature a soul came from says about the soul. Works for creatures of any mod; tags add the special gifts. */
public final class SoulKind {
    public static final TagKey<EntityType<?>> BOSS = tag("soul_boss"), FLIES = tag("vessel/flies"), CLIMBS = tag("vessel/climbs"), LEAPS = tag("vessel/leaps"),
        SWIFT = tag("vessel/swift"), SWIMS = tag("vessel/swims"), SEES = tag("vessel/sees");
    /** From this max health on a creature counts as mighty. */
    public static final double MIGHTY = 80;
    private SoulKind() {}

    private static TagKey<EntityType<?>> tag(String name) { return TagKey.create(Registries.ENTITY_TYPE, CultivationMod.id(name)); }

    /** Unknown when the mod the creature came from is gone. */
    public static Optional<EntityType<?>> type(Identifier id) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(id).filter(DefaultAttributes::hasSupplier);
    }

    public static Identifier id(EntityType<?> type) { return BuiltInRegistries.ENTITY_TYPE.getKey(type); }

    public static boolean is(EntityType<?> type, TagKey<EntityType<?>> tag) { return type.builtInRegistryHolder().is(tag); }

    @SuppressWarnings("unchecked")
    public static double attribute(EntityType<?> type, Holder<Attribute> attribute) {
        if (!DefaultAttributes.hasSupplier(type)) return 0;
        var supplier = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
        return supplier.hasAttribute(attribute) ? supplier.getBaseValue(attribute) : 0;
    }

    public static double health(EntityType<?> type) { return Math.max(1, attribute(type, Attributes.MAX_HEALTH)); }

    /** Whether this very creature is a boss: a beast king is of the same type as any other beast. */
    public static boolean boss(net.minecraft.world.entity.Entity entity) { return is(entity.getType(), BOSS) || entity instanceof dev.alan.cultivation.beast.Beast beast && beast.isKing(); }

    /** Bosses and mighty creatures: a single soul makes a main soul. */
    public static boolean great(EntityType<?> type) { return is(type, BOSS) || health(type) >= MIGHTY; }

    /** Shrinks giants so that a soul never towers over its master. */
    public static double fit(EntityType<?> type, double limit) {
        EntityDimensions size = type.getDimensions();
        return Math.min(1, limit / Math.max(size.height(), size.width()));
    }
}

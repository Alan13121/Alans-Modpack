package dev.alan.cultivation.alchemy;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.SafeFall;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.spell.Binding;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.SpellEntity;
import dev.alan.cultivation.spell.SpellEntity.Kind;
import dev.alan.cultivation.spell.Spells;
import dev.alan.cultivation.spell.Spells.Cast;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Instant refining and everything a bound cauldron can do. Nothing here breaks a block. */
public final class CauldronSkills {
    /** Damage at 100%, by grade of alchemist. */
    private static final float[] POWER = {4, 5, 6, 8, 10, 14, 18, 25, 32};
    private static final int CREATION_TICKS = 1200;
    /** Share of damage the cauldron around its owner keeps off. */
    public static final float WARD = 0.8f;
    private static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("c", "bosses")),
        KEPT = TagKey.create(Registries.ENTITY_TYPE, CultivationMod.id("uncapturable"));
    private static final Map<UUID, SpellEntity> WARDS = new HashMap<>();
    /** Player to the server tick at which free brewing ends. */
    private static final Map<UUID, Integer> CREATING = new HashMap<>();
    private CauldronSkills() {}

    public static float power(int realm) { return POWER[Math.clamp(realm, 0, POWER.length - 1)]; }

    public static boolean creating(ServerPlayer player) {
        Integer until = CREATING.get(player.getUUID());
        return until != null && player.level().getServer().getTickCount() < until;
    }

    private static boolean warded(Player player) {
        var ward = WARDS.get(player.getUUID());
        return ward != null && !ward.isRemoved();
    }

    /** What gets through the cauldron around the player. */
    public static float warded(LivingEntity target, DamageSource source, float damage) {
        return target instanceof ServerPlayer player && warded(player) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? damage * (1 - WARD) : damage;
    }

    static void end(ServerPlayer player) {
        var ward = WARDS.remove(player.getUUID());
        if (ward != null) ward.discard();
        CREATING.remove(player.getUUID());
    }

    public static void clear() {
        WARDS.clear();
        CREATING.clear();
    }

    /** A small cauldron at hand: the bound one, or any cauldron or ding the player holds. */
    private static boolean atHand(ServerPlayer player) {
        if (ElementStore.nativeCauldron(player).bound()) return true;
        for (ItemStack held : new ItemStack[] {player.getMainHandItem(), player.getOffhandItem()})
            if (held.is(AlchemyContent.DING) || AlchemyContent.typeOf(held) != null) return true;
        return false;
    }

    static void use(ServerPlayer player) {
        CauldronSkill skill = PillArts.selected(player);
        Cast cast = Spells.aim(player, power(Cultivations.progress(player).realm()), 1, skill == CauldronSkill.BLINK ? 48 : Spells.RANGE);
        if (skill.element != null) {
            if (!atHand(player)) player.sendOverlayMessage(Component.translatable("cultivation.message.hold_cauldron"));
            else if (!ElementStore.spend(player, Elements.of(skill.element, 1))) player.sendOverlayMessage(Component.translatable("cultivation.message.no_element", Component.translatable(skill.element.translationKey())));
            else Spells.cast(cast, skill.spell());
            return;
        }
        switch (skill) {
            case SUPPRESS -> suppress(cast);
            case CAPTURE -> capture(cast);
            case WARD -> ward(cast);
            case FLAMES -> flames(cast);
            case FROST -> frost(cast);
            case SONIC -> sonic(cast);
            case SPIRIT -> CauldronSpirit.toggle(player, Spells.floor(cast, player.position().add(Spells.flat(cast).scale(2))), cast.power());
            case BLINK -> blink(cast);
            case GATHER -> gather(cast);
            case DRAGONS -> dragons(cast);
            case CREATION -> {
                CREATING.put(player.getUUID(), player.level().getServer().getTickCount() + CREATION_TICKS);
                player.sendOverlayMessage(Component.translatable("cultivation.message.creating", CREATION_TICKS / 20));
                cast.particles(ParticleTypes.END_ROD, player.position().add(0, 1, 0), 60, 0.6, 0.8, 0.1);
                cast.sound(SoundEvents.BEACON_POWER_SELECT, 1f, 1.2f);
            }
            default -> {}
        }
    }

    private static int look(Cast cast) { return ElementStore.nativeCauldron(cast.player()).best().orElse(CauldronType.COPPER).ordinal(); }

    /** The cauldron grows huge and drops on whatever is looked at. */
    private static void suppress(Cast cast) {
        // Under a roof it starts right below the ceiling.
        Vec3 from = cast.aim().add(0, 0.5, 0);
        var roof = cast.level().clip(new ClipContext(from, from.add(0, 16, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, cast.player()));
        SpellEntity.spawn(cast, Kind.CAULDRON, roof.getLocation().add(0, -0.3, 0), new Vec3(0, -1, 0), 1, look(cast));
        cast.sound(SoundEvents.BEACON_ACTIVATE, 1f, 0.5f);
    }

    /** Whether it can be captured at all, however weak it is. */
    public static boolean capturable(LivingEntity target) {
        return !(target instanceof Player || target instanceof Npc || target.is(BOSSES) || target.is(KEPT) || target instanceof Beast beast && beast.isKing() || target instanceof OwnableEntity pet && pet.getOwnerReference() != null);
    }

    /** Pulls one creature in and refines it. Bosses, villagers, players and anyone's pets stay out; the strong have to be weakened first. */
    private static void capture(Cast cast) {
        LivingEntity target = cast.target();
        var player = cast.player();
        if (target == null) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.capture_hint"));
            return;
        }
        if (!capturable(target)) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.uncapturable", target.getDisplayName()));
            return;
        }
        if (target.getHealth() > cast.power() * 10) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.too_strong", target.getDisplayName(), Math.round(cast.power() * 10)));
            return;
        }
        Elements essence = essence(target);
        Herb herb = herb(target);
        Vec3 from = target.getBoundingBox().getCenter(), way = player.getEyePosition().subtract(from);
        for (int i = 0; i < 24; i++) cast.particles(ParticleTypes.SOUL_FIRE_FLAME, from.add(way.scale(i / 24.0)), 2, 0.1, 0.1, 0.01);
        cast.particles(ParticleTypes.POOF, from, 20, 0.4, 0.4, 0.05);
        cast.sound(SoundEvents.ENDERMAN_TELEPORT, 1f, 0.5f);
        target.discard();
        ElementStore.add(player, essence);
        if (target instanceof Beast beast && !beast.conjured()) Brewing.give(player, beast.core());
        if (herb != null) Brewing.give(player, new ItemStack(AlchemyContent.HERBS.get(herb)));
        player.sendOverlayMessage(Component.translatable("cultivation.message.captured", target.getDisplayName()));
    }

    /** As much as its max health; what it is made of depends on where it lives. */
    static Elements essence(LivingEntity target) {
        Element element = target instanceof Beast beast ? beast.kind().element : target.fireImmune() ? Element.FIRE : target.is(EntityTypeTags.AQUATIC) ? Element.WATER
            : target.is(EntityTypeTags.UNDEAD) ? Element.EARTH : target instanceof Animal ? Element.WOOD : Element.METAL;
        return Elements.of(element, Math.max(1, (long) target.getMaxHealth()));
    }

    /** Large monsters always hold the rare herb, others sometimes a common one. */
    private static @org.jspecify.annotations.Nullable Herb herb(LivingEntity target) {
        if (target instanceof Enemy && target.getMaxHealth() >= 80) return Herb.THUNDER_BLOSSOM;
        if (target.getRandom().nextInt(4) != 0) return null;
        return target.fireImmune() ? Herb.BLOOD_GINSENG : Herb.SPIRIT_GRASS;
    }

    private static void ward(Cast cast) {
        var player = cast.player();
        if (warded(player)) {
            WARDS.remove(player.getUUID()).discard();
            return;
        }
        WARDS.put(player.getUUID(), SpellEntity.spawn(cast, Kind.WARD, player.position(), new Vec3(0, 0, 1), 1, look(cast)));
        cast.sound(SoundEvents.ANVIL_PLACE, 0.8f, 0.6f);
    }

    private static void flames(Cast cast) {
        Spells.run(cast, null, age -> {
            var player = cast.player();
            Vec3 mouth = player.getEyePosition().add(0, -0.3, 0), look = player.getLookAngle();
            var random = player.getRandom();
            for (int i = 0; i < 14; i++) {
                double reach = random.nextDouble() * 9;
                Vec3 at = mouth.add(look.scale(1 + reach)).add(new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).scale(0.3 + reach * 0.7));
                cast.particles(ParticleTypes.FLAME, at, 1, 0.1, 0.1, 0.02);
            }
            if (age % 5 == 0) {
                for (LivingEntity victim : cast.around(player.position(), 10)) {
                    Vec3 to = victim.getBoundingBox().getCenter().subtract(mouth);
                    if (to.length() > 2 && to.normalize().dot(look) < 0.8 || !player.hasLineOfSight(victim)) continue;
                    cast.hurt(victim, 0.5f);
                    victim.igniteForSeconds(6);
                }
                cast.sound(SoundEvents.BLAZE_SHOOT, 0.6f, 0.7f);
            }
            return age < 40;
        });
    }

    private static void frost(Cast cast) {
        Vec3 centre = cast.player().position();
        for (LivingEntity victim : cast.around(centre, 8)) {
            cast.hurt(victim, 1);
            Binding.hold(victim, 100);
            victim.setTicksFrozen(victim.getTicksRequiredToFreeze() + 200);
            cast.particles(ParticleTypes.SNOWFLAKE, victim.getBoundingBox().getCenter(), 20, 0.4, 0.6, 0.02);
        }
        for (int i = 0; i < 72; i++) {
            double angle = Math.PI * 2 * i / 72;
            for (int r = 2; r <= 8; r += 2) cast.particles(ParticleTypes.SNOWFLAKE, centre.add(Math.cos(angle) * r, 0.3, Math.sin(angle) * r), 1, 0.2, 0.2, 0.02);
        }
        cast.sound(SoundEvents.GLASS_BREAK, 1.2f, 0.6f);
    }

    /** Goes through walls and hits everything on the line. */
    public static void sonic(Cast cast) {
        Vec3 from = cast.player().getEyePosition().add(0, -0.3, 0), to = from.add(cast.look().scale(28));
        for (int i = 1; i <= 28; i++) cast.particles(ParticleTypes.SONIC_BOOM, from.add(cast.look().scale(i)), 1, 0, 0, 0);
        for (LivingEntity victim : cast.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.5), e -> Targets.canHit(cast.player(), e)))
            if (victim.getBoundingBox().inflate(1).clip(from, to).isPresent()) {
                cast.hurt(victim, 2.5f);
                victim.push(cast.look().x * 1.2, 0.3, cast.look().z * 1.2);
                victim.syncVelocity = true;
            }
        cast.sound(SoundEvents.WARDEN_SONIC_BOOM, 1.5f, 1f);
    }

    public static void blink(Cast cast) {
        var player = cast.player();
        Vec3 eye = player.getEyePosition();
        var hit = cast.level().clip(new ClipContext(eye, eye.add(cast.look().scale(48)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 at = hit.getLocation();
        if (hit.getType() != HitResult.Type.MISS) at = at.add(Vec3.atLowerCornerOf(hit.getDirection().getUnitVec3i()).scale(hit.getDirection().getAxis().isHorizontal() ? 0.4 : hit.getDirection().getStepY() < 0 ? player.getBbHeight() + 0.1 : 0.01));
        // A wall or a low ceiling at the target: look for room a little higher up, then lower down.
        for (double dy : new double[] {0, 0.5, 1, 1.5, 2, -0.5, -1, -1.5, -2}) {
            Vec3 spot = at.add(0, dy, 0);
            if (!cast.level().noCollision(player, player.getBoundingBox().move(spot.subtract(player.position())))) continue;
            cast.particles(ParticleTypes.REVERSE_PORTAL, player.position().add(0, 1, 0), 40, 0.3, 0.6, 0.05);
            player.stopRiding();
            player.teleportTo(spot.x, spot.y, spot.z);
            SafeFall.grant(player);
            cast.particles(ParticleTypes.REVERSE_PORTAL, spot.add(0, 1, 0), 40, 0.3, 0.6, 0.05);
            cast.sound(SoundEvents.ENDERMAN_TELEPORT, 1f, 1f);
            return;
        }
        player.sendOverlayMessage(Component.translatable("cultivation.message.no_landing"));
    }

    private static void gather(Cast cast) {
        var player = cast.player();
        Elements gain = Elements.NONE;
        int count = 0;
        for (ItemEntity drop : cast.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(16, 8, 16), Entity::isAlive)) {
            ItemStack stack = drop.getItem();
            Elements value = ElementValues.of(stack);
            // Someone's sword on the ground is not firewood.
            if (value.isEmpty() || ElementValues.precious(stack)) continue;
            gain = gain.plus(value.times(stack.getCount()));
            count += stack.getCount();
            cast.particles(ParticleTypes.PORTAL, drop.position().add(0, 0.2, 0), 8, 0.1, 0.1, 0.3);
            drop.discard();
        }
        ElementStore.add(player, gain);
        player.sendOverlayMessage(Component.translatable("cultivation.message.gathered_items", count));
        cast.sound(SoundEvents.ITEM_PICKUP, 1f, 0.5f);
    }

    private static void dragons(Cast cast) {
        Vec3 centre = cast.player().position().add(0, 2.6, 0);
        for (int i = 0; i < 9; i++) {
            double angle = Math.PI * 2 * i / 9;
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            SpellEntity.spawn(cast, Kind.DRAGON, centre.add(out.scale(0.8)), out.scale(0.6).add(0, 0.8, 0).normalize(), 1, i);
        }
        cast.sound(SoundEvents.ENDER_DRAGON_GROWL, 0.8f, 1.5f);
    }
}

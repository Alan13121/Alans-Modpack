package dev.alan.cultivation.treasure;

import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.array.ArrayBlockEntity;
import dev.alan.cultivation.array.ArrayEye;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.pet.Pets;
import java.util.function.BooleanSupplier;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The god-striking whip: a weapon that hurts bosses half as much again. */
public final class GodWhip {
    static final float BOSS = 1.5f;
    private static final double REACH = 5, WIDTH = 0.35;
    private GodWhip() {}

    /** As a weapon it is as fast as a sword. The bare hand already does one damage. */
    static ItemAttributeModifiers attributes(int quality) {
        return ItemAttributeModifiers.builder()
            .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, Treasure.whipDamage(quality) - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.4, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .build();
    }

    /** What the damage of a blow is multiplied by. */
    static float times(Entity victim, @Nullable ItemStack whip) { return (Arrays.boss(victim) ? BOSS : 1) * (whip == null ? 1 : Inlay.factor(Inlay.of(whip))); }

    /** An ordinary attack with whatever is in the hand. @param attack does it, and tells whether it counted */
    public static boolean blow(ServerPlayer player, Entity target, BooleanSupplier attack) {
        ItemStack weapon = player.getWeaponItem();
        Entity victim = target instanceof EnderDragonPart part ? part.parentMob : target;
        return weapon.getItem() instanceof TreasureItem item && item.treasure == Treasure.WHIP && victim instanceof LivingEntity living
            ? Inlay.strike(Inlay.of(weapon), player.level(), living, player, attack) : attack.getAsBoolean();
    }

    static boolean sweep(ServerPlayer player, int quality, @Nullable Inlay inlay) {
        ServerLevel level = player.level();
        float damage = (Treasure.whipDamage(quality) + (float) Cultivations.attackBonus(player)) * Inlay.factor(inlay) * Pets.fangs(player);
        for (LivingEntity victim : Aim.inFront(player, REACH, WIDTH))
            if (Inlay.strike(inlay, level, victim, player, () -> victim.hurtServer(level, level.damageSources().playerAttack(player), Arrays.boss(victim) ? damage * BOSS : damage)) && !Arrays.boss(victim))
                victim.knockback(0.5, player.getX() - victim.getX(), player.getZ() - victim.getZ(), level.damageSources().playerAttack(player), damage);
        for (int angle = -70; angle <= 70; angle += 14) {
            Vec3 way = Vec3.directionFromRotation(0, player.getYRot() + angle);
            for (double d = 1.8; d <= REACH; d += 1.4) level.sendParticles(d > 4 ? ParticleTypes.SWEEP_ATTACK : ParticleTypes.CRIT, player.getX() + way.x * d, player.getY() + 0.9, player.getZ() + way.z * d, 1, 0, 0, 0, 0);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 0.7f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1f, 0.8f);
        return true;
    }

    static final ArrayEye EYE = new ArrayEye() {
        @Override public float modifyDamage(ArrayBlockEntity array, ItemStack eye, LivingEntity victim, float damage) {
            return damage * (1 + Treasure.whipEyeBonus(TreasureItem.quality(eye))) * times(victim, eye);
        }

        @Override public boolean strike(ArrayBlockEntity array, ItemStack eye, LivingEntity victim, BooleanSupplier blow) {
            return array.getLevel() instanceof ServerLevel level ? Inlay.strike(Inlay.of(eye), level, victim, array.masterInside(), blow) : blow.getAsBoolean();
        }
    };
}

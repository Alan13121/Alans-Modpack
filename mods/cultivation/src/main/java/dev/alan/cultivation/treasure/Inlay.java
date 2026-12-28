package dev.alan.cultivation.treasure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.beast.InnerCoreItem;
import dev.alan.cultivation.spell.Element;
import java.util.function.BooleanSupplier;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/** The inner core set into a treasure, and what it adds to every hit. Its grade counts, not the quality of the treasure. */
public record Inlay(Element element, int grade) {
    public static final Codec<Inlay> CODEC = RecordCodecBuilder.create(i -> i.group(Element.CODEC.fieldOf("element").forGetter(Inlay::element),
        Codec.intRange(1, BeastGrade.MAX).fieldOf("grade").forGetter(Inlay::grade)).apply(i, Inlay::new));
    private static final int[] METAL = {10, 15, 20, 30, 40}, WOOD = {5, 8, 12, 16, 20};
    /** Ticks. */
    private static final int[] WATER = {40, 50, 60, 70, 80}, FIRE = {60, 80, 100, 120, 160}, EARTH = {10, 15, 20, 25, 30};

    public static @Nullable Inlay of(ItemStack treasure) { return treasure.get(TreasureContent.INLAY); }

    public static Inlay ofCore(ItemStack core) { return new Inlay(InnerCoreItem.element(core), InnerCoreItem.grade(core)); }

    public ItemStack core() { return InnerCoreItem.stack(element, grade, 1); }

    /** How strong it is: percent for metal and wood, ticks for the others. */
    public int power() {
        int[] table = switch (element) {
            case METAL -> METAL;
            case WOOD -> WOOD;
            case WATER -> WATER;
            case FIRE -> FIRE;
            case EARTH -> EARTH;
        };
        return table[BeastGrade.clamp(grade) - 1];
    }

    /** The number people read: percent or seconds. */
    public String amount() { return element == Element.METAL || element == Element.WOOD ? String.valueOf(power()) : number(power() / 20.0); }

    static String number(double value) { return value == Math.rint(value) ? String.valueOf((int) value) : String.valueOf(value); }

    public Component description() { return Component.translatable("cultivation.inlay." + element.getSerializedName(), amount()); }

    /** What damage is multiplied by. */
    public static float factor(@Nullable Inlay inlay) { return inlay == null || inlay.element != Element.METAL ? 1 : 1 + inlay.power() / 100f; }

    /** Health given back for so much health lost. */
    public float healing(float lost) { return element == Element.WOOD ? lost * power() / 100 : 0; }

    /**
     * Deals a blow and adds what the core does. Nothing is added to a blow that did no harm.
     * @param healed who gets the life a wood core takes, or null
     * @param blow   deals the damage, {@link #factor} included, and tells whether it counted
     */
    public static boolean strike(@Nullable Inlay inlay, ServerLevel level, LivingEntity victim, @Nullable LivingEntity healed, BooleanSupplier blow) {
        if (inlay == null) return blow.getAsBoolean();
        float health = victim.getHealth(), extra = victim.getAbsorptionAmount();
        if (!blow.getAsBoolean()) return false;
        float lost = Math.max(0, health - victim.getHealth());
        if (lost > 0 || victim.getAbsorptionAmount() < extra) inlay.touch(level, victim, healed, lost);
        return true;
    }

    private void touch(ServerLevel level, LivingEntity victim, @Nullable LivingEntity healed, float lost) {
        double x = victim.getX(), y = victim.getY(0.5), z = victim.getZ(), w = victim.getBbWidth() * 0.4, h = victim.getBbHeight() * 0.25;
        level.sendParticles(new DustParticleOptions(element.color, 1.3f), x, y, z, 14, w, h, w, 0);
        level.sendParticles(spark(), x, y, z, 8, w, h, w, 0.05);
        if (element == Element.WOOD && healed != null && healed.isAlive() && lost > 0) {
            healed.heal(healing(lost));
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, healed.getX(), healed.getY(0.6), healed.getZ(), 4, 0.4, 0.4, 0.4, 0);
        }
        if (!victim.isAlive()) return;
        switch (element) {
            case WATER -> victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, power(), 1), healed);
            // Never cuts a longer fire short.
            case FIRE -> victim.igniteForTicks(power());
            case EARTH -> { if (victim instanceof Mob mob) Stun.hold(mob, power()); }
            default -> {}
        }
    }

    private ParticleOptions spark() {
        return switch (element) {
            case METAL -> ParticleTypes.ENCHANTED_HIT;
            case WOOD -> ParticleTypes.HAPPY_VILLAGER;
            case WATER -> ParticleTypes.SPLASH;
            case FIRE -> ParticleTypes.FLAME;
            case EARTH -> new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState());
        };
    }
}

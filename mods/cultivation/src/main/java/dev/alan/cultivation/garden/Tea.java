package dev.alan.cultivation.garden;

import dev.alan.cultivation.CultivationMod;
import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** The five teas. Nobody has more than one of them in their body at a time. */
public enum Tea implements StringRepresentable {
    /** Nothing harmful takes hold. */
    CLEAR(0x9FE0D8),
    /** Chests, spirit stone ore and beasts show through walls. */
    SIGHT(0xB9A2F2),
    /** Steps two blocks high, and water that carries. */
    LIGHT(0xDCEBFA),
    /** Half as much cultivation again, wherever it comes from. */
    INSIGHT(0x8CCB5E),
    /** Now large, now small, never quite straight ahead, with flowers in the footsteps. */
    DRUNKEN(0xF0A860);

    public static final com.mojang.serialization.Codec<Tea> CODEC = StringRepresentable.fromEnum(Tea::values);
    public static final int DURATION = 12000;
    /** How far {@link #SIGHT} reaches, and what {@link #INSIGHT} is worth. */
    public static final int SIGHT_RANGE = 24;
    public static final double INSIGHT_FACTOR = 1.5;
    /** On top of the usual 0.6 blocks. */
    private static final double STEP = 1.4;

    public final int color;
    public final Holder<MobEffect> effect;

    Tea(int color) {
        this.color = color;
        var made = new TeaEffect(color);
        if (name().equals("LIGHT")) made.addAttributeModifier(Attributes.STEP_HEIGHT, CultivationMod.id("effect.light_tea"), STEP, AttributeModifier.Operation.ADD_VALUE);
        effect = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, CultivationMod.id(key()), made);
    }

    private static final class TeaEffect extends MobEffect {
        TeaEffect(int color) { super(MobEffectCategory.BENEFICIAL, color); }
    }

    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    /** Name of the item and of the effect. */
    public String key() { return getSerializedName() + "_tea"; }
    public boolean works(LivingEntity entity) { return entity.hasEffect(effect); }
}

package dev.alan.cultivation.spell;

import dev.alan.cultivation.garden.PlantArts;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.array.ArrayState;
import dev.alan.cultivation.array.Arrays;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Sitting down to absorb the spirit energy of the surroundings. Sneaking or the same key stands up again. */
public final class Meditation {
    /** Cultivation per second, by realm. */
    private static final int[] GAIN = {5, 8, 12, 20, 35};
    private Meditation() {}

    public static boolean active(ServerPlayer player) { return player.getVehicle() instanceof SeatEntity; }

    public static int gain(int realm) { return GAIN[Math.clamp(realm, 0, GAIN.length - 1)]; }

    public static void toggle(ServerPlayer player) {
        if (active(player)) {
            player.stopRiding();
            return;
        }
        if (!Pets.alight(player) && (player.isPassenger() || !player.onGround() && !player.isInWater())) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.sit_ground"));
            return;
        }
        SeatEntity.sit(player);
    }

    static void tick(ServerPlayer player) {
        if (!active(player)) return;
        Element element = Element.around(player);
        var level = player.level();
        if (player.tickCount % 3 == 0) {
            // Motes of the element drift around the sitter.
            double angle = player.tickCount * 0.35, radius = 1.6 - player.tickCount % 24 / 24.0;
            for (int i = 0; i < 3; i++) {
                double a = angle + i * Math.PI * 2 / 3;
                level.sendParticles(new DustParticleOptions(element.color, 0.9f), player.getX() + Math.cos(a) * radius,
                    player.getY() + 0.4 + player.tickCount % 24 / 20.0, player.getZ() + Math.sin(a) * radius, 1, 0, 0, 0, 0);
            }
        }
        if (player.tickCount % 20 != 0) return;
        boolean vein = Element.onVein(player);
        int factor = vein ? 2 : 1;
        // The array and the tree multiply; the insight tea comes in later, where all cultivation does.
        double gathered = Arrays.meditation(player) * PlantArts.meditation(player);
        int realm = Cultivations.progress(player).realm();
        Cultivations.practise(player, (int) Math.round(gain(realm) * factor * gathered), 0);
        absorb(player, element, (int) Math.max(1, Math.round(factor * gathered)));
        boolean drawn = drawStone(player);
        // An array next to the sitter drinks along; that takes nothing away from them.
        var array = Arrays.feed(player, realm + 1);
        if (drawn) return;
        if (array != null) {
            var state = array.state();
            player.sendOverlayMessage(Component.translatable("cultivation.array.feeding", ArrayState.percent(state.riseStar() > 0 ? state.rise() : state.qi())));
            return;
        }
        player.sendOverlayMessage(Component.translatable(vein ? "cultivation.message.meditating_vein" : "cultivation.message.meditating",
            Component.translatable(element.translationKey()), SpellArts.book(player).energy(element)));
    }

    /** A stone in hand turns into cultivation, unless the realm is full already. */
    private static boolean drawStone(ServerPlayer player) {
        var stack = StoneMeditation.ready(player);
        var before = Cultivations.progress(player);
        if (stack.isEmpty() || before.cultivation() >= before.realm(CultivationMod.SPELL.realms()).need()) return false;
        Cultivations.practise(player, StoneMeditation.worth(stack), 0);
        int gained = Cultivations.progress(player).cultivation() - before.cultivation();
        player.sendOverlayMessage(Component.translatable("cultivation.message.stone_drawn", StoneMeditation.consume(player, stack), gained));
        return true;
    }

    /** Adds energy of an element, twice as much for an avatar, and says so when it is enough for the spell. */
    public static void absorb(ServerPlayer player, Element element, int amount) {
        int gathered = dev.alan.cultivation.demon.Avatar.active(player) ? amount * dev.alan.cultivation.demon.Avatar.SPEED : amount;
        SpellBook before = SpellArts.book(player), after = before.gather(element, gathered);
        player.setAttached(CultivationMod.SPELL_BOOK, after);
        if (before.gathered(element) || !after.gathered(element)) return;
        player.sendSystemMessage(Component.translatable("cultivation.message.gathered", Component.translatable(element.translationKey())).withStyle(ChatFormatting.AQUA));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 0.8f);
        SpellArts.checkLearned(player);
    }
}

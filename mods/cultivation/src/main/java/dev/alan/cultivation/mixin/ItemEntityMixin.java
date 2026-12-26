package dev.alan.cultivation.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alan.cultivation.bag.Bags;
import dev.alan.cultivation.secret.SecretRealms;
import java.util.UUID;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells storage bags what must stay on the ground: things only for show, and things meant for someone else. What lies in a secret realm waits there for as long as it takes. */
@Mixin(ItemEntity.class)
abstract class ItemEntityMixin implements Bags.Pickup {
    @Shadow private int pickupDelay;
    @Shadow private UUID target;
    @Shadow private int age;

    @Inject(method = "tick", at = @At("HEAD"))
    private void cultivation$waits(CallbackInfo info) {
        var self = (ItemEntity) (Object) this;
        if (!SecretRealms.in(self.level())) return;
        // What nobody can ever pick up is only for show, like the copy the give command throws: that has to go as usual.
        if (age > 0 && pickupDelay != 32767) age = 0;
        SecretRealms.catchFalling(self);
    }

    /** Nothing burns up in the lava of a realm, or someone's belongings would be lost there. */
    @ModifyReturnValue(method = "fireImmune", at = @At("RETURN"))
    private boolean cultivation$spared(boolean immune) { return immune || SecretRealms.in(((ItemEntity) (Object) this).level()); }

    @Override public boolean cultivation$notFor(Player player) { return pickupDelay == 32767 || target != null && !target.equals(player.getUUID()); }
}

package dev.alan.cultivation.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.ArrayMenu;
import dev.alan.cultivation.bag.BagContent;
import dev.alan.cultivation.demon.BloodAltarBlock;
import dev.alan.cultivation.garden.SpiritRootBlock;
import dev.alan.cultivation.secret.SecretContent;
import dev.alan.cultivation.soul.SoulBannerItem;
import dev.alan.cultivation.soul.SoulContent;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.sword.NativeSwordMenu;
import dev.alan.cultivation.sword.NativeSwords;
import dev.alan.cultivation.talisman.StuckTalisman;
import dev.alan.cultivation.talisman.TalismanContent;
import dev.alan.cultivation.treasure.RingEntity;
import dev.alan.cultivation.treasure.SealEntity;
import dev.alan.cultivation.treasure.TreasureContent;
import java.util.Arrays;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;

public final class CultivationClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(CultivationMod.id("main"));
    public static final KeyMapping MENU = key("menu", InputConstants.KEY_H);
    public static final KeyMapping TRIBULATION = key("tribulation", InputConstants.KEY_J);
    /** Art keys by slot. What they do depends on the path. */
    public static final KeyMapping[] ARTS = {key("art_1", InputConstants.KEY_Z), key("art_2", InputConstants.KEY_X), key("art_3", InputConstants.KEY_C),
        key("art_4", InputConstants.KEY_N), key("art_5", InputConstants.KEY_M)};
    public static final KeyMapping MEDITATE = key("meditate", InputConstants.KEY_B);

    /** Between the demon and its avatar. */
    public static final KeyMapping SWAP = key("swap_body", InputConstants.KEY_Y);

    /** Opens the storage bag without having it in the hand. */
    public static final KeyMapping BAG = key("storage_bag", InputConstants.KEY_I);

    /** Into the grotto and back. Lookup uses the same key, but only inside container screens. */
    public static final KeyMapping GROTTO = key("grotto", InputConstants.KEY_U);

    /** Calls the chosen spirit pet, or opens the list of them when held. Vanilla has its quick actions there, which need a server that offers some. */
    public static final KeyMapping PET = key("pet", InputConstants.KEY_G);

    /** The spirit sense. The window has no menu that this key would open, and letting go of it after switching windows is not a press. */
    public static final KeyMapping SENSE = key("sense", InputConstants.KEY_LALT);

    private static KeyMapping key(String name, int code) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.cultivation." + name, InputConstants.Type.KEYBOARD, code, CATEGORY));
    }

    @Override public void onInitializeClient() {
        EntityRenderers.register(CultivationMod.FLYING_SWORD, SwordRenderer::new);
        EntityRenderers.register(CultivationMod.SWORD_QI, SwordQiRenderer::new);
        EntityRenderers.register(CultivationMod.SPELL_ENTITY, SpellRenderer::new);
        EntityRenderers.register(CultivationMod.TREE_SPIRIT, TreeSpiritRenderer::new);
        EntityRenderers.register(AlchemyContent.CAULDRON_SPIRIT, CauldronSpiritRenderer::new);
        MenuScreens.register(AlchemyContent.MENU, AlchemyScreen::new);
        AlchemyTooltips.register();
        MenuScreens.register(ArrayContent.MENU, ArrayScreen::new);
        BagContent.MENUS.values().forEach(type -> MenuScreens.register(type, StorageBagScreen::new));
        BlockEntityRenderers.register(ArrayContent.ENTITY, ArrayRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(CultivationPayloads.ArrayPlaces.TYPE, (payload, context) -> {
            if (context.player().containerMenu instanceof ArrayMenu menu && menu.containerId == payload.menu()) menu.setPlaces(payload.places(), payload.joined());
        });
        ClientPlayNetworking.registerGlobalReceiver(CultivationPayloads.JianmuPlaces.TYPE, (payload, context) -> context.client().gui.setScreen(new JianmuScreen(payload)));
        ClientPlayNetworking.registerGlobalReceiver(CultivationPayloads.Heard.TYPE, (payload, context) -> BambooHearing.heard(payload.entities()));
        ClientPlayNetworking.registerGlobalReceiver(CultivationPayloads.Sensed.TYPE, (payload, context) -> SpiritSense.begin(context.client(), payload));
        ClientPlayNetworking.registerGlobalReceiver(CultivationPayloads.Foes.TYPE, (payload, context) -> SpiritSense.foes(payload.all()));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> SpiritSense.forget());
        LevelRenderEvents.COLLECT_SUBMITS.register(SenseWave::submit);
        SpiritRootBlock.openAlmanac = () -> Minecraft.getInstance().gui.setScreen(new AlmanacScreen());
        net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry.getInstance().register(dev.alan.cultivation.garden.GardenContent.PETAL, net.minecraft.client.particle.FallingLeavesParticle.TintedLeavesProvider::new);
        EntityRenderers.register(SoulContent.SOUL, SoulRenderer::new);
        SoulBannerItem.open = () -> Minecraft.getInstance().gui.setScreen(new SoulBannerScreen());
        BloodAltarBlock.open = pos -> Minecraft.getInstance().gui.setScreen(new BloodAltarScreen(pos));
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            TalismanPainter.register(helper, renderer);
            if (!(renderer instanceof AvatarRenderer<?> avatar)) return;
            helper.register(new DemonFormLayer(avatar));
            helper.register(new GoldenBodyLayer(avatar));
        });
        MenuScreens.register(SecretContent.MENU, GateScreen::new);
        BlockEntityRenderers.register(SecretContent.CORE_ENTITY, GateRenderer::new);
        BeastRenderers.register();
        EntityRenderers.register(CultivationMod.SEAT, NoopRenderer::new);
        MenuScreens.register(NativeSwordMenu.TYPE, NativeSwordScreen::new);
        MenuScreens.register(TreasureContent.MENU, ForgeScreen::new);
        MenuScreens.register(TalismanContent.MENU, TalismanScreen::new);
        EntityRenderers.register(TalismanContent.THROWN, TalismanPainter.Thrown::new);
        EntityRenderers.register(TalismanContent.VOLLEY, TalismanPainter.Circling::new);
        EntityRenderers.register(TalismanContent.STUCK, TalismanPainter.Stuck::new);
        StuckTalisman.within = sheet -> {
            var player = Minecraft.getInstance().player;
            return player != null && player.getMainHandItem().isEmpty() && sheet.belongsTo(player);
        };
        EntityRenderers.register(TreasureContent.SEAL_ENTITY, context -> new ModelRenderer<>(context, "heaven_seal", seal -> seal.radius() * 2f, SealEntity::core));
        EntityRenderers.register(TreasureContent.BOAT_ENTITY, context -> new ModelRenderer<>(context, "flying_boat_vessel", boat -> 1f));
        EntityRenderers.register(TreasureContent.RING_ENTITY, context -> new ModelRenderer<>(context, "cosmos_ring_thrown", ring -> 1f, RingEntity::core));
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, CultivationMod.id("realm"), CultivationHud::extract);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT, CultivationMod.id("art_name"), CultivationHud::name);
        HudElementRegistry.addLast(CultivationMod.id("soul"), CultivationHud::soul);
        ArtPlaque.register();
        HeldKey menu = new HeldKey(MENU), tribulation = new HeldKey(TRIBULATION), meditate = new HeldKey(MEDITATE), swap = new HeldKey(SWAP), bag = new HeldKey(BAG), grotto = new HeldKey(GROTTO), sense = new HeldKey(SENSE);
        HeldKey[] arts = Arrays.stream(ARTS).map(HeldKey::new).toArray(HeldKey[]::new);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Every key does its work once per press, however long it is held.
            if (menu.pressed(client)) client.gui.setScreen(new CultivationScreen());
            if (tribulation.pressed(client)) ClientPlayNetworking.send(new CultivationPayloads.StartTribulation());
            if (meditate.pressed(client)) {
                ClientPlayNetworking.send(new CultivationPayloads.Meditate());
                ArtPlaque.pressed(MEDITATE);
            }
            if (swap.pressed(client)) ClientPlayNetworking.send(new CultivationPayloads.SwapBody());
            if (bag.pressed(client)) ClientPlayNetworking.send(new CultivationPayloads.OpenBag());
            if (grotto.pressed(client)) ClientPlayNetworking.send(new CultivationPayloads.ToggleGrotto());
            if (sense.pressed(client)) ClientPlayNetworking.send(new CultivationPayloads.Sense(SenseConfig.wanted()));
            SpiritSense.tick(client);
            PetKey.tick(client);
            LightStep.tick(client);
            TeaSenses.tick(client);
            FlightCamera.tick(client);
            for (int slot = 0; slot < ARTS.length; slot++) {
                var change = arts[slot].tick(client);
                if (client.player != null) art(client, slot, change, arts[slot]);
            }
        });
    }

    private static void art(Minecraft client, int slot, HeldKey.Change change, HeldKey key) {
        var path = Cultivations.path(client.player);
        boolean pressed = change == HeldKey.Change.BEGAN || change == HeldKey.Change.TAPPED;
        if (pressed) ArtPlaque.pressed(ARTS[slot]);
        if (path == CultivationMod.SWORD && slot == NativeSwords.KEY) {
            // Held, not pressed.
            if (change == HeldKey.Change.BEGAN || change == HeldKey.Change.ENDED) ClientPlayNetworking.send(new CultivationPayloads.HoldSword(change == HeldKey.Change.BEGAN));
        } else if (path == CultivationMod.SWORD && slot == NativeSwords.GREAT_KEY) {
            // Which move it is depends on how long it is held. Cut short, it is none.
            if (pressed) ClientPlayNetworking.send(new CultivationPayloads.GreatMove(NativeSwords.BEGIN));
            if (change == HeldKey.Change.TAPPED || change == HeldKey.Change.ENDED) ClientPlayNetworking.send(new CultivationPayloads.GreatMove(key.cut() ? NativeSwords.CANCEL : NativeSwords.RELEASE));
        } else if (slot == SpellArts.WHEEL && path == CultivationMod.SOUL) {
            if (pressed) client.gui.setScreen(new SoulBannerScreen());
        } else if (slot == SpellArts.WHEEL && (path == CultivationMod.SPELL || path == CultivationMod.PILL || path == CultivationMod.DEMON)) {
            // The wheel is a client matter, and only stays while the key is held.
            if (change == HeldKey.Change.BEGAN && !client.player.isSpectator() && !ShapeshiftLink.transformed(client.player))
                client.gui.setScreen(path == CultivationMod.PILL ? new CauldronWheelScreen(client.player) : path == CultivationMod.DEMON ? new DemonWheelScreen() : new SpellWheelScreen());
        } else {
            if (pressed) ClientPlayNetworking.send(new CultivationPayloads.UseArt(slot, false));
            // Blows and spells go on for as long as the key is held; the server knows which moves those are.
            for (int i = 0; i < key.repeats(); i++) ClientPlayNetworking.send(new CultivationPayloads.UseArt(slot, true));
        }
    }
}

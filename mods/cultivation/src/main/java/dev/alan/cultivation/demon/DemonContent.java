package dev.alan.cultivation.demon;

import dev.alan.cultivation.CultivationMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Everything the demonic path puts into the registries. */
public final class DemonContent {
    /** Nourishment, chosen move and the second body. Survives death; only the owner needs it. */
    public static final AttachmentType<DemonState> STATE = AttachmentRegistry.create(CultivationMod.id("demon"), b -> b
        .persistent(DemonState.CODEC).copyOnDeath().syncWith(DemonState.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));
    /** Set while the heavenly demon walks; everyone sees the horns and wings. */
    public static final AttachmentType<Boolean> FORM = AttachmentRegistry.create(CultivationMod.id("demon_form"), b -> b.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

    private static final ResourceKey<Block> ALTAR_KEY = ResourceKey.create(Registries.BLOCK, CultivationMod.id("blood_altar"));
    public static final BloodAltarBlock ALTAR = Registry.register(BuiltInRegistries.BLOCK, ALTAR_KEY, new BloodAltarBlock(BlockBehaviour.Properties.of().setId(ALTAR_KEY)
        .mapColor(MapColor.COLOR_BLACK).strength(3, 1200).sound(SoundType.DEEPSLATE_BRICKS).noOcclusion().lightLevel(s -> 6)));

    private DemonContent() {}

    public static DemonState state(Player player) { return player.getAttachedOrElse(STATE, DemonState.NONE); }

    public static void register() {
        var key = ResourceKey.create(Registries.ITEM, CultivationMod.id("blood_altar"));
        var item = Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(ALTAR, new Item.Properties().setId(key).useBlockDescriptionPrefix()));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(item));
        DemonArts.register();
        Avatar.register();
    }
}

package dev.alan.cultivation.talisman;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * One talisman that is stuck on a creature.
 * @param attack what the realm of whoever threw it adds to its damage
 * @param due    the game time at which it goes off or comes loose; clients are not told
 * @param echo   whether it only shows an effect that spread here from another sheet: there is no paper to give back
 */
public record Sheet(Talisman talisman, int quality, UUID owner, float attack, long due, boolean echo) {
    /** Never by itself: it comes loose together with the effect it stands for. */
    public static final long OPEN = Long.MAX_VALUE;

    public static final StreamCodec<RegistryFriendlyByteBuf, Sheet> STREAM_CODEC = StreamCodec.of(Sheet::write, Sheet::read);
    public static final StreamCodec<RegistryFriendlyByteBuf, List<Sheet>> LIST_CODEC = STREAM_CODEC.apply(ByteBufCodecs.list());

    public Sheet(Talisman talisman, int quality, UUID owner, float attack, long due) { this(talisman, quality, owner, attack, due, false); }

    Sheet at(long time) { return new Sheet(talisman, quality, owner, attack, time, echo); }

    private static void write(FriendlyByteBuf out, Sheet sheet) {
        out.writeEnum(sheet.talisman);
        out.writeByte(sheet.quality);
        UUIDUtil.STREAM_CODEC.encode(out, sheet.owner);
    }

    private static Sheet read(FriendlyByteBuf in) { return new Sheet(in.readEnum(Talisman.class), in.readByte(), UUIDUtil.STREAM_CODEC.decode(in), 0, OPEN); }
}

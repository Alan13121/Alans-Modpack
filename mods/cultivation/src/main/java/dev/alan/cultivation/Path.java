package dev.alan.cultivation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * A way of cultivating. Paths are registered, never enumerated: add one by registering another instance.
 * @param realms the realm ladder
 * @param open   whether players can walk it yet; closed paths only show up in the screen as a preview
 * @param arts   what the art keys do on this path
 */
public record Path(Identifier id, List<Realm> realms, boolean open, Arts arts) {
    /** The moves of a path. Slots are the art keys, in the order they are listed in the controls. */
    public interface Arts {
        Arts NONE = new Arts() {};
        /** Why the path cannot be walked yet, or null when it can. */
        default @Nullable Component barred(ServerPlayer player) { return null; }
        /** The realm the next tribulation leads to, or -1 when there is none to be had right now. Both sides ask. */
        default int nextRealm(Player player, PathProgress progress, List<Realm> ladder) { return progress.atLastRealm(ladder) ? -1 : progress.realm() + 1; }
        /** Why {@link #nextRealm} has nothing to offer although there are realms left. */
        default Component unqualified(Player player) { return Component.translatable("cultivation.message.not_qualified"); }
        /** The realm index that counts as nascent soul on this path; demonic cultivators need it on several paths. */
        default int nascentRealm() { return 3; }
        /** An art key was pressed. */
        default void use(ServerPlayer player, int slot) {}
        /** Whether the move on this key goes on for as long as the key is held, as blows and spells do. Whatever is switched on and off does not. */
        default boolean repeats(ServerPlayer player, int slot) { return false; }
        /** The meditation key was pressed. */
        default void meditate(ServerPlayer player) { player.sendOverlayMessage(Component.translatable("cultivation.message.no_meditation")); }
        /** The player just reached a new realm on this path. */
        default void brokeThrough(ServerPlayer player) {}
        /** Every server tick while the path is walked. */
        default void tick(ServerPlayer player) {}
        /** The player left the path, died or logged out: end everything that is running. */
        default void stop(ServerPlayer player) {}
    }

    private static final Map<Identifier, Path> REGISTRY = new LinkedHashMap<>();

    public static Path register(Path path) {
        if (REGISTRY.putIfAbsent(path.id, path) != null) throw new IllegalStateException("Duplicate path " + path.id);
        return path;
    }

    public static List<Path> all() { return List.copyOf(REGISTRY.values()); }

    public static @Nullable Path get(Identifier id) { return REGISTRY.get(id); }

    public String translationKey() { return "cultivation.path." + id.getNamespace() + "." + id.getPath(); }
}

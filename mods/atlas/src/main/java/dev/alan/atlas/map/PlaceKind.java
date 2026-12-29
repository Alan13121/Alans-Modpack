package dev.alan.atlas.map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** What the map writes down by itself. The other mods say which of their blocks is which; none of them has to be there. */
public enum PlaceKind {
    VILLAGE(Sign.VILLAGE, 0x8A5A2B), TEMPLE(Sign.TEMPLE, 0xB8862B), STRONGHOLD(Sign.STRONGHOLD, 0x2F7F63), FORTRESS(Sign.FORTRESS, 0x7A1F24),
    BASTION(Sign.BASTION, 0x3D3540), END_CITY(Sign.END_CITY, 0x8B4F96), TRIAL_CHAMBERS(Sign.TRIAL, 0xB5592E), ANCIENT_CITY(Sign.ANCIENT_CITY, 0x0F5C66),
    MONUMENT(Sign.MONUMENT, 0x2A7C86), MANSION(Sign.MANSION, 0x5A3A22), MONSTER_CITY(Sign.SKYLINE, 0x5B2C83), MINESHAFT(Sign.MINE_CART, 0x6B5B45),
    GATE(Sign.GATE, 0xA8322A, Finding.BLOCK), ARRAY(Sign.ARRAY, 0x2B6FB3, Finding.BLOCK), JIANMU(Sign.TREE, 0x1F7A3A, Finding.BLOCK), PLANT(Sign.SPROUT, 0x4C9A2A, Finding.OWN),
    CONTROLLER(Sign.CONTROLLER, 0x1F7F9C, Finding.OWN), TELEPORTER(Sign.TELEPORTER, 0x2A8FBF, Finding.OWN), ALTAR(Sign.ALTAR, 0x8E2A7E, Finding.BLOCK);

    /** Large buildings of the world are known from its structures; blocks can be taken away again; and some matter only to whoever put them there. */
    private enum Finding { STRUCTURE, BLOCK, OWN }

    public static final Codec<PlaceKind> CODEC = Codec.STRING.comapFlatMap(name -> {
        for (PlaceKind kind : values()) if (kind.id().equals(name)) return DataResult.success(kind);
        return DataResult.error(() -> "No such kind of place: " + name);
    }, PlaceKind::id);

    public final Sign sign;
    public final int color;
    private final Finding finding;

    PlaceKind(Sign sign, int color) { this(sign, color, Finding.STRUCTURE); }
    PlaceKind(Sign sign, int color, Finding finding) {
        this.sign = sign;
        this.color = color;
        this.finding = finding;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    /** Whether a player who has hidden these kinds sees this one. Kinds that are new to the game are shown until somebody hides them. */
    public boolean shown(List<String> hidden) { return !hidden.contains(id()); }

    /** The hidden kinds after this one was switched on or off. */
    public List<String> toggled(List<String> hidden) {
        return shown(hidden) ? Stream.concat(hidden.stream(), Stream.of(id())).toList() : hidden.stream().filter(id -> !id.equals(id())).toList();
    }

    public String translationKey() { return "atlas.place." + id(); }
    public boolean structure() { return finding == Finding.STRUCTURE; }
    public boolean own() { return finding == Finding.OWN; }
}

package dev.alan.atlas.map;

/** How a dimension is mapped. The other mods' dimensions are known by name only, so none of them has to be there. */
public enum WorldKind {
    /** Seen from above. */
    SURFACE,
    /** Rock from top to bottom: from above there would be nothing but the ceiling. */
    CAVES,
    /** Another place every time: the map lasts as long as the visit. */
    PASSING;

    public static WorldKind of(String namespace, String path, boolean ceiling) {
        if (ceiling || namespace.equals("mineworld")) return CAVES;
        return namespace.equals("cultivation") && path.equals("secret_realm") ? PASSING : SURFACE;
    }
}

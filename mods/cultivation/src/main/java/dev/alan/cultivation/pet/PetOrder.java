package dev.alan.cultivation.pet;

/** What the client may ask for about its pets. Sent by position, so new ones go to the end. */
public enum PetOrder {
    /** The key: the chosen one comes out or goes back. */
    CALL,
    /** The same for a certain one, which is chosen with that. */
    FIELD,
    CHOOSE, RENAME,
    /** Between looking for enemies and only helping. */
    MOOD,
    COMPACT, RELEASE
}

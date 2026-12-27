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
    COMPACT, RELEASE,
    /** What the reins say about flying. They are held by the client, the server only learns of it. */
    TAKE_OFF, LAND,
    /** One core out of the bag, as "element:grade"; with ":all" behind it as many as it can use. */
    FEED,
    /** The next kind whose move a king borrows. */
    BORROW
}

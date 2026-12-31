package dev.alan.cultivation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/** Breaks text into lines. The game only breaks at spaces if there are any, which leaves Chinese text with numbers in it ragged. */
public final class Lines {
    /** Never at the start of a line. */
    private static final String CLOSING = "\u3002\uff0c\u3001\uff1b\uff1a\uff09\uff01\uff1f\u300d\uff0f";
    private static final String OPENING = "\uff08\u300c";
    private Lines() {}

    /** @param width how wide a piece of text is */
    public static List<String> of(String text, int room, ToIntFunction<String> width) {
        var lines = new ArrayList<String>();
        int start = 0, fits = 0;
        for (int end = 1; end <= text.length(); end++) {
            if (end < text.length() && !breaks(text, end)) continue;
            if (fits > start && width.applyAsInt(text.substring(start, end).stripTrailing()) > room) {
                lines.add(text.substring(start, fits).strip());
                start = fits;
            }
            fits = end;
        }
        if (start < text.length()) lines.add(text.substring(start).strip());
        return lines;
    }

    /** Whether a line may end before this character. */
    private static boolean breaks(String text, int at) {
        char before = text.charAt(at - 1), after = text.charAt(at);
        if (after == ' ' || CLOSING.indexOf(after) >= 0 || OPENING.indexOf(before) >= 0) return false;
        if (before == ' ') return !unit(text, at);
        return wide(before) || wide(after);
    }

    /** A number stays with what it counts: "20 blocks" may break in English, but not before a single Chinese measure word. */
    private static boolean unit(String text, int at) { return at >= 2 && wide(text.charAt(at)) && !wide(text.charAt(at - 2)); }

    private static boolean wide(char c) { return c >= 0x2E80; }
}

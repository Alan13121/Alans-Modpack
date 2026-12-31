package dev.alan.cultivation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class LinesTest {
    /** Chinese characters are twice as wide as Latin ones. */
    private static List<String> lines(String text, int room) { return Lines.of(text, room, s -> s.chars().map(c -> c >= 0x2E80 ? 2 : 1).sum()); }

    @Test void englishBreaksBetweenWords() {
        assertEquals(List.of("one two", "three", "four"), lines("one two three four", 9));
        assertEquals(List.of("unbreakable", "a"), lines("unbreakable a", 5));
        assertEquals(List.of(), lines("", 5));
    }

    @Test void chineseBreaksAnywhereButBeforePunctuation() {
        assertEquals(List.of("\u4e00\u4e8c\u4e09", "\u56db\u4e94"), lines("\u4e00\u4e8c\u4e09\u56db\u4e94", 6));
        assertEquals(List.of("\u4e00\u4e8c", "\u4e09\u3002"), lines("\u4e00\u4e8c\u4e09\u3002", 6));
    }

    @Test void numbersStayWithWhatTheyCount() {
        assertEquals(List.of("\u4e00\u4e8c", "20 \u683c\u4e09"), lines("\u4e00\u4e8c 20 \u683c\u4e09", 8));
        assertEquals(List.of("\u4e00\u4e8c", "120%"), lines("\u4e00\u4e8c120%", 6));
    }
}

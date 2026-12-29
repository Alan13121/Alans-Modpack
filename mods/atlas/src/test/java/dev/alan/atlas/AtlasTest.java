package dev.alan.atlas;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AtlasTest {
    @Test void modIdIsValid() {
        assertTrue(AtlasMod.MOD_ID.matches("[a-z][a-z0-9_]*"));
    }
}

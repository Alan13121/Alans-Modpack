package dev.alan.mechanism;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MechanismsTest {
    @Test void modIdIsValid() {
        assertTrue(MechanismsMod.MOD_ID.matches("[a-z][a-z0-9_]*"));
    }
}

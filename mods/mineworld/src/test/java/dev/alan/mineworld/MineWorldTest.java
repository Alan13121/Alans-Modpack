package dev.alan.mineworld;

import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MineWorldTest {
    @Test void modIdIsValid() {
        assertTrue(MineWorldMod.MOD_ID.matches("[a-z][a-z0-9_]*"));
    }

    /** The eyes render type blends by alpha, so an opaque black pixel in the glow layer would paint the body black. */
    @Test void glowBatGlowLayerHasNoOpaqueBlack() throws Exception {
        BufferedImage image;
        try (var in = MineWorldTest.class.getResourceAsStream("/assets/mineworld/textures/entity/glow_bat_glow.png")) {
            assertNotNull(in);
            image = ImageIO.read(in);
        }
        int glowing = 0;
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            int argb = image.getRGB(x, y);
            if (argb >>> 24 == 0) continue;
            assertNotEquals(0, argb & 0xFFFFFF, "opaque black at " + x + "," + y);
            glowing++;
        }
        assertTrue(glowing > 0, "the glow layer still has glowing pixels");
    }
}

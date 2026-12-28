package dev.alan.cultivation.sword;

import dev.alan.cultivation.spell.Element;
import java.util.HashSet;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TemperTest {
    @Test void everyElementHasACharacterOfItsOwn() {
        var seen = new HashSet<Temper>();
        for (Element element : Element.values()) assertTrue(seen.add(Temper.of(element)));
        assertEquals(Temper.of(Element.METAL), Temper.of((Element) null));
        assertFalse(Temper.of(Element.EARTH).playful());
        assertTrue(Temper.of(Element.FIRE).shiver > 0);
    }

    /** Drawn, the blade lies along z: turned, its tip has to point that way. */
    @Test void theTipPointsWhereItShould() {
        for (Vec3 way : new Vec3[] {new Vec3(1, 0, 0), new Vec3(0, 0, -1), new Vec3(1, 2, -3), new Vec3(-2, -1, 0.5), new Vec3(0, 1, 0)}) {
            var tip = SwordSpirit.aim(way).transform(new Vector3f(0, 0, 1));
            Vec3 wanted = way.normalize();
            assertEquals(wanted.x, tip.x, 1e-3);
            assertEquals(wanted.y, tip.y, 1e-3);
            assertEquals(wanted.z, tip.z, 1e-3);
        }
    }
}

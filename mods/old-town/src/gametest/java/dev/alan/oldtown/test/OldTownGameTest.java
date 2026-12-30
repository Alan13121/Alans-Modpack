package dev.alan.oldtown.test;

import com.mojang.blaze3d.platform.NativeImage;
import dev.alan.oldtown.client.OldTownClient;
import java.io.IOException;
import java.util.ArrayList;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** The pack is on without anybody asking for it, and can be switched off. */
public final class OldTownGameTest implements FabricClientGameTest {
    private static final Identifier STONE = Identifier.withDefaultNamespace("textures/block/stone.png");

    @Override public void runTest(ClientGameTestContext context) {
        String id = OldTownClient.PACK.toString();
        context.runOnClient(mc -> check(mc.getResourcePackRepository().getSelectedIds().contains(id), "the pack is on from the start: " + mc.getResourcePackRepository().getSelectedIds()));
        check(context.computeOnClient(OldTownGameTest::width) == 64, "stone comes from the pack");
        context.runOnClient(mc -> {
            var ids = new ArrayList<>(mc.getResourcePackRepository().getSelectedIds());
            ids.remove(id);
            mc.getResourcePackRepository().setSelected(ids);
            mc.reloadResourcePacks();
        });
        context.waitFor(mc -> mc.gui.overlay() == null, 1200);
        check(context.computeOnClient(OldTownGameTest::width) == 16, "without the pack stone is the usual one");
    }

    private static int width(Minecraft mc) {
        try (var in = mc.getResourceManager().getResourceOrThrow(STONE).open(); var image = NativeImage.read(in)) {
            return image.getWidth();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
}

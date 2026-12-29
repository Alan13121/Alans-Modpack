package dev.alan.mechanism.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** The creative tab, with the test all mods share. */
public final class TabGameTest extends MechanismTest {
    @Override public void runTest(ClientGameTestContext context) { if (wanted("tabs")) new dev.alan.test.CreativeTabGameTest().runTest(context); }
}

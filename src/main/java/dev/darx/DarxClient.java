package dev.darx;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;

public class DarxClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Config.load();
        ClientTickEvents.END_CLIENT_TICK.register(DarxClient::tick);
        ServerTickEvents.END_SERVER_TICK.register(Modules::serverTick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> Config.save());
        HudElementRegistry.addLast(Identifier.of("darx", "hud"), (ctx, counter) -> Hud.render(ctx));
    }

    /** True only in your own world that is not opened to LAN. */
    static boolean localWorld(MinecraftClient c) {
        return c.isInSingleplayer() && c.getServer() != null && !c.getServer().isRemote();
    }

    private static void tick(MinecraftClient c) {
        if (c.player == null || c.world == null || c.interactionManager == null) return;
        for (Module m : Modules.ALL) {
            boolean down = c.currentScreen == null && m.key > 0 && InputUtil.isKeyPressed(c.getWindow(), m.key);
            if (down && !m.wasDown) m.press(c);
            m.wasDown = down;
            if (m.enabled && (!m.localOnly || localWorld(c))) m.tick(c);
        }
    }
}

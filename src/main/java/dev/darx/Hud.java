package dev.darx;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class Hud {
    static int width = 80, height = 10;

    static int accent() {
        try { return 0xFF000000 | Integer.parseInt(Modules.COLOR.value, 16); }
        catch (NumberFormatException e) { return 0xFF9D6BFF; }
    }

    static void render(DrawContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (!Modules.HUD.enabled || c.player == null || c.options.hudHidden) return;
        List<String> lines = new ArrayList<>();
        if (Modules.WATERMARK.on()) lines.add("DARX CLIENT");
        if (Modules.FPS.on()) lines.add("FPS " + c.getCurrentFps());
        if (Modules.COORDS.on())
            lines.add(String.format("XYZ %.1f %.1f %.1f", c.player.getX(), c.player.getY(), c.player.getZ()));
        if (Modules.LIST.on())
            for (Module m : Modules.ALL)
                if (m.enabled && m != Modules.HUD)
                    lines.add(m.name + (m.localOnly && !DarxClient.localWorld(c) ? " (off here)" : ""));
        int x = Modules.HUD_X.integer(), y = Modules.HUD_Y.integer();
        width = 80;
        for (int i = 0; i < lines.size(); i++) {
            width = Math.max(width, c.textRenderer.getWidth(lines.get(i)));
            ctx.drawTextWithShadow(c.textRenderer, lines.get(i), x, y + i * 10, i == 0 ? accent() : 0xFFFFFFFF);
        }
        height = Math.max(10, lines.size() * 10);
    }
}

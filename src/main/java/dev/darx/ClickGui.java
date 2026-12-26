package dev.darx;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class ClickGui extends Screen {
    private static final Identifier LOGO = Identifier.of("darx", "icon.png");
    private static final int ROW = 18;
    private Module.Category category = Module.Category.COMBAT;
    private Module selected = Modules.AURA;
    private Module binding;
    private Setting typing, sliding;
    private boolean draggingHud;
    private int left, top, w, h, scroll;

    ClickGui() { super(Text.literal("DARX CLIENT")); }

    @Override public boolean shouldPause() { return false; }
    @Override public void renderBackground(DrawContext ctx, int mx, int my, float delta) {}
    @Override public void removed() { Config.save(); }

    @Override protected void init() {
        w = Math.min(440, width - 16);
        h = Math.min(250, height - 16);
        left = (width - w) / 2;
        top = (height - h) / 2;
    }

    private int modX() { return left + w / 5; }
    private int setX() { return left + w / 2; }

    private void label(DrawContext ctx, String s, int x, int y, int color) {
        ctx.drawTextWithShadow(textRenderer, s, x, y, color);
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(left, top, left + w, top + h, 0xF0121218);
        ctx.fill(left, top, left + w, top + 26, 0xFF1B1B24);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, left + 4, top + 3, 0, 0, 20, 20, 20, 20);
        label(ctx, "DARX CLIENT", left + 30, top + 9, Hud.accent());
        int y = top + 32;
        for (Module.Category cat : Module.Category.values()) {
            label(ctx, cat.name(), left + 6, y + 5, cat == category ? Hud.accent() : 0xFF8A8A99);
            y += ROW;
        }
        y = top + 32;
        for (Module m : Modules.ALL) {
            if (m.category != category) continue;
            ctx.fill(modX(), y, setX() - 4, y + ROW - 2, m == selected ? 0xFF2A2A38 : 0xFF1B1B24);
            if (m.enabled) ctx.fill(modX(), y, modX() + 2, y + ROW - 2, Hud.accent());
            label(ctx, textRenderer.trimToWidth(m.name, setX() - modX() - 12), modX() + 6, y + 4,
                    m.enabled ? 0xFFFFFFFF : 0xFF8A8A99);
            y += ROW;
        }
        ctx.enableScissor(setX(), top + 28, left + w, top + h - 4);
        y = top + 32 - scroll;
        label(ctx, "Key: " + (binding == selected ? "press a key..." : keyName(selected.key)), setX() + 4, y + 4, 0xFFFFFFFF);
        y += ROW;
        for (Setting s : selected.settings) {
            int right = left + w - 6;
            ctx.fill(setX(), y, right, y + ROW - 2, 0xFF1B1B24);
            if (s.type == Setting.Type.NUMBER) {
                int fill = (int) ((right - setX()) * (s.num() - s.min) / (s.max - s.min));
                ctx.fill(setX(), y + ROW - 4, setX() + fill, y + ROW - 2, Hud.accent());
            }
            String value = s.type == Setting.Type.BOOL ? (s.on() ? "ON" : "OFF")
                    : s.type == Setting.Type.NUMBER ? String.format("%.2f", s.num())
                    : s.value + (typing == s ? "_" : "");
            label(ctx, s.name + ": " + value, setX() + 4, y + 4, 0xFFFFFFFF);
            y += ROW;
        }
        if (selected.localOnly) label(ctx, "Single-player only", setX() + 4, y + 4, 0xFF8A8A99);
        ctx.disableScissor();
    }

    private static String keyName(int key) {
        return key <= 0 ? "NONE" : InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString();
    }

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        typing = null;
        if (mx < left || mx > left + w || my < top || my > top + h) {
            int hx = Modules.HUD_X.integer(), hy = Modules.HUD_Y.integer();
            draggingHud = mx >= hx && mx <= hx + Hud.width && my >= hy && my <= hy + Hud.height;
            return true;
        }
        if (my < top + 28) return true;
        int row = (int) ((my - top - 32) / ROW);
        if (mx < modX()) {
            var cats = Module.Category.values();
            if (row >= 0 && row < cats.length) {
                category = cats[row];
                selected = Modules.ALL.stream().filter(m -> m.category == category).findFirst().orElseThrow();
                scroll = 0;
            }
        } else if (mx < setX()) {
            var mods = Modules.ALL.stream().filter(m -> m.category == category).toList();
            if (row >= 0 && row < mods.size()) {
                selected = mods.get(row);
                scroll = 0;
                // left click on the accent edge or right click toggles
                boolean toggle = click.button() == 1 || mx < modX() + 8;
                if (toggle && selected != Modules.GUI && !isAction(selected)) selected.enabled = !selected.enabled;
            }
        } else {
            int i = (int) ((my - top - 32 + scroll) / ROW) - 1;
            if (i == -1) binding = selected;
            else if (i >= 0 && i < selected.settings.size()) {
                Setting s = selected.settings.get(i);
                if (s.type == Setting.Type.BOOL) s.value = Boolean.toString(!s.on());
                else if (s.type == Setting.Type.TEXT) typing = s;
                else { sliding = s; slide(mx); }
            }
        }
        return true;
    }

    private static boolean isAction(Module m) {
        return m instanceof Modules.Sorter || m instanceof Modules.FastSwap || m instanceof Modules.Macro;
    }

    private void slide(double mx) {
        double part = (mx - setX()) / (left + w - 6 - setX());
        sliding.set(sliding.min + part * (sliding.max - sliding.min));
    }

    @Override public boolean mouseDragged(Click click, double dx, double dy) {
        if (sliding != null) slide(click.x());
        if (draggingHud) {
            Modules.HUD_X.set(click.x());
            Modules.HUD_Y.set(click.y());
        }
        return true;
    }

    @Override public boolean mouseReleased(Click click) {
        sliding = null;
        draggingHud = false;
        return true;
    }

    @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        int max = Math.max(0, (selected.settings.size() + 2) * ROW - (h - 36));
        scroll = (int) Math.max(0, Math.min(max, scroll - vertical * ROW));
        return true;
    }

    @Override public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (binding != null) {
            boolean clear = key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_DELETE;
            // the GUI key can be changed but never removed
            if (!clear) binding.key = key;
            else if (binding != Modules.GUI) binding.key = 0;
            binding.wasDown = true;
            binding = null;
            return true;
        }
        if (typing != null) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !typing.value.isEmpty())
                typing.value = typing.value.substring(0, typing.value.length() - 1);
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_ESCAPE) typing = null;
            return true;
        }
        return super.keyPressed(input);
    }

    @Override public boolean charTyped(CharInput input) {
        if (typing != null && typing.value.length() < 64) typing.value += Character.toString(input.codepoint());
        return true;
    }
}

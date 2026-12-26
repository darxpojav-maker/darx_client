package dev.darx;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;

public class Module {
    enum Category { COMBAT, INVENTORY, MACRO, CLIENT }
    final String name;
    final Category category;
    final boolean localOnly;
    final List<Setting> settings = new ArrayList<>();
    volatile boolean enabled;
    int key;
    boolean wasDown;

    Module(String name, Category category, boolean localOnly) {
        this.name = name; this.category = category; this.localOnly = localOnly;
    }
    <T extends Setting> T add(T s) { settings.add(s); return s; }
    /** Called when the module's key is pressed. Action modules override this. */
    void press(MinecraftClient c) { enabled = !enabled; Config.save(); }
    void tick(MinecraftClient c) {}
}

package dev.darx;

import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import org.lwjgl.glfw.GLFW;
import static dev.darx.Module.Category.*;

public final class Modules {
    static final KillAura AURA = new KillAura();
    static final TriggerBot TRIGGER = new TriggerBot();
    static final Damage MACE = new Damage("Mace Damage", true);
    static final Damage HAND = new Damage("Hand Damage", false);
    static final Module HUD = new Module("HUD", CLIENT, false);
    static final Setting WATERMARK = HUD.add(Setting.bool("Watermark", true));
    static final Setting LIST = HUD.add(Setting.bool("Module list", true));
    static final Setting COORDS = HUD.add(Setting.bool("Coordinates", true));
    static final Setting FPS = HUD.add(Setting.bool("FPS", true));
    static final Setting HUD_X = HUD.add(Setting.number("X", 5, 0, 2000, 1));
    static final Setting HUD_Y = HUD.add(Setting.number("Y", 5, 0, 2000, 1));
    static final Setting COLOR = HUD.add(Setting.text("Color (hex)", "9D6BFF"));
    static final Module GUI = new Module("ClickGUI", CLIENT, false) {
        @Override void press(MinecraftClient c) { c.setScreen(new ClickGui()); }
    };

    static final List<Module> ALL = List.of(AURA, TRIGGER, MACE, HAND,
            new AutoTotem(), new Refill(), new Sorter(), new FastSwap(),
            new Macro("Macro 1"), new Macro("Macro 2"), HUD, GUI);

    static {
        HUD.enabled = true;
        GUI.key = GLFW.GLFW_KEY_RIGHT_SHIFT;
    }

    static void serverTick(MinecraftServer server) {
        MinecraftClient c = MinecraftClient.getInstance();
        var clientPlayer = c.player;
        if (clientPlayer == null) return;
        ServerPlayerEntity p = server.getPlayerManager().getPlayer(clientPlayer.getUuid());
        if (p == null) return;
        boolean allowed = !server.isRemote();
        MACE.apply(p, allowed);
        HAND.apply(p, allowed);
    }

    static void attack(MinecraftClient c, Entity e) {
        c.interactionManager.attackEntity(c.player, e);
        c.player.swingHand(Hand.MAIN_HAND);
    }

    static void click(MinecraftClient c, int slot, int button) {
        c.interactionManager.clickSlot(c.player.playerScreenHandler.syncId, slot, button, SlotActionType.SWAP, c.player);
    }

    static boolean inventoryFree(MinecraftClient c) {
        return c.currentScreen == null && c.player.currentScreenHandler == c.player.playerScreenHandler
                && c.player.playerScreenHandler.getCursorStack().isEmpty();
    }

    static class KillAura extends Module {
        final Setting range = add(Setting.number("Range", 3, 1, 3, 0.1));
        final Setting passive = add(Setting.bool("Attack animals", false));
        KillAura() { super("Mob Aura", COMBAT, true); }
        @Override void tick(MinecraftClient c) {
            if (c.currentScreen != null || c.player.getAttackCooldownProgress(0.5f) < 1) return;
            Entity best = null;
            double bestDist = range.num() * range.num();
            for (Entity e : c.world.getEntities()) {
                boolean wanted = e instanceof HostileEntity || (passive.on() && e instanceof PassiveEntity);
                if (!wanted || !((LivingEntity) e).isAlive() || !c.player.canSee(e)) continue;
                double d = c.player.squaredDistanceTo(e);
                if (d <= bestDist) { best = e; bestDist = d; }
            }
            if (best != null) attack(c, best);
        }
    }

    static class TriggerBot extends Module {
        final Setting cooldown = add(Setting.number("Min cooldown", 1, 0.1, 1, 0.05));
        TriggerBot() { super("Trigger Bot", COMBAT, true); }
        @Override void tick(MinecraftClient c) {
            if (c.currentScreen == null && c.crosshairTarget instanceof EntityHitResult hit
                    && hit.getEntity() instanceof HostileEntity mob && mob.isAlive()
                    && c.player.getAttackCooldownProgress(0.5f) >= cooldown.num()) attack(c, mob);
        }
    }

    /** Adds a temporary attack-damage modifier on the integrated server. */
    static class Damage extends Module {
        final Setting bonus = add(Setting.number("Bonus damage", 10, 1, 1000, 1));
        final Setting falling;
        final boolean mace;
        final Identifier id;
        Damage(String name, boolean mace) {
            super(name, COMBAT, true);
            this.mace = mace;
            this.id = Identifier.of("darx", mace ? "mace_bonus" : "hand_bonus");
            this.falling = mace ? add(Setting.bool("Only while falling", false)) : null;
        }
        void apply(ServerPlayerEntity p, boolean allowed) {
            EntityAttributeInstance attr = p.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            if (attr == null) return;
            boolean holding = mace ? p.getMainHandStack().isOf(Items.MACE) : p.getMainHandStack().isEmpty();
            boolean fallOk = falling == null || !falling.on() || p.fallDistance > 1.5;
            if (allowed && enabled && holding && fallOk) {
                attr.updateModifier(new EntityAttributeModifier(id, bonus.num(), EntityAttributeModifier.Operation.ADD_VALUE));
            } else {
                attr.removeModifier(id);
            }
        }
    }

    static class AutoTotem extends Module {
        AutoTotem() { super("Auto Totem", INVENTORY, true); }
        @Override void tick(MinecraftClient c) {
            if (!inventoryFree(c) || c.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) return;
            for (int slot = 9; slot <= 44; slot++) {
                if (c.player.playerScreenHandler.getSlot(slot).getStack().isOf(Items.TOTEM_OF_UNDYING)) {
                    click(c, slot, 40);
                    return;
                }
            }
        }
    }

    static class Refill extends Module {
        private ItemStack last = ItemStack.EMPTY;
        private int lastSlot = -1;
        Refill() { super("Hotbar Refill", INVENTORY, true); }
        @Override void tick(MinecraftClient c) {
            if (!inventoryFree(c)) { lastSlot = -1; return; }
            int sel = c.player.getInventory().getSelectedSlot();
            ItemStack held = c.player.getMainHandStack();
            if (sel == lastSlot && held.isEmpty() && !last.isEmpty()) {
                for (int slot = 9; slot <= 35; slot++) {
                    if (ItemStack.areItemsAndComponentsEqual(last, c.player.playerScreenHandler.getSlot(slot).getStack())) {
                        click(c, slot, sel);
                        break;
                    }
                }
            }
            lastSlot = sel;
            last = held.copy();
        }
    }

    /** Key press sorts the 27 main slots by item id, one move per tick. */
    static class Sorter extends Module {
        private int next = -1;
        Sorter() { super("Sort Inventory", INVENTORY, true); }
        @Override void press(MinecraftClient c) {
            if (DarxClient.localWorld(c)) { next = 9; enabled = true; }
        }
        private String sortKey(MinecraftClient c, int slot) {
            ItemStack s = c.player.playerScreenHandler.getSlot(slot).getStack();
            return s.isEmpty() ? "~" : Registries.ITEM.getId(s.getItem()).toString();
        }
        @Override void tick(MinecraftClient c) {
            if (next < 9) next = 9;
            if (!inventoryFree(c)) return;
            while (next < 35) {
                int best = next;
                for (int i = next + 1; i <= 35; i++)
                    if (sortKey(c, i).compareTo(sortKey(c, best)) < 0) best = i;
                if (best != next) {
                    // three hotbar swaps exchange two slots without using the cursor
                    click(c, next, 0); click(c, best, 0); click(c, next, 0);
                    next++;
                    return;
                }
                next++;
            }
            next = -1;
            enabled = false;
        }
    }

    static class FastSwap extends Module {
        final Setting first = add(Setting.number("Slot A", 1, 1, 9, 1));
        final Setting second = add(Setting.number("Slot B", 2, 1, 9, 1));
        FastSwap() { super("Fast Swap", MACRO, true); }
        @Override void press(MinecraftClient c) {
            if (!DarxClient.localWorld(c)) return;
            var inv = c.player.getInventory();
            int a = first.integer() - 1;
            inv.setSelectedSlot(inv.getSelectedSlot() == a ? second.integer() - 1 : a);
        }
    }

    /** Steps: 1-9 selects a slot, a attacks the crosshair entity, u uses the held item. */
    static class Macro extends Module {
        final Setting steps = add(Setting.text("Steps", "1,a,2,u"));
        final Setting delay = add(Setting.number("Delay (ticks)", 4, 1, 40, 1));
        private String[] running;
        private int index, wait;
        Macro(String name) { super(name, MACRO, true); }
        @Override void press(MinecraftClient c) {
            if (!DarxClient.localWorld(c)) return;
            running = steps.value.split(",");
            index = 0; wait = 0; enabled = true;
        }
        @Override void tick(MinecraftClient c) {
            if (running == null || index >= running.length || c.currentScreen != null) {
                running = null; enabled = false; return;
            }
            if (wait-- > 0) return;
            String s = running[index++].trim();
            if (s.matches("[1-9]")) c.player.getInventory().setSelectedSlot(Integer.parseInt(s) - 1);
            else if (s.equals("u")) c.interactionManager.interactItem(c.player, Hand.MAIN_HAND);
            else if (s.equals("a") && c.crosshairTarget instanceof EntityHitResult hit
                    && hit.getEntity() instanceof HostileEntity mob) attack(c, mob);
            wait = delay.integer();
        }
    }
}

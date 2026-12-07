package dev.lunex.hud;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.util.ActionResult;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.entity.effect.StatusEffectInstance;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.util.Identifier;

public class LunexHudClient implements ClientModInitializer {

    private static final Identifier LOGO = Identifier.of("lunexhud", "textures/gui/logo.png");
    private static final int LOGO_TEX_W = 88;
    private static final int LOGO_TEX_H = 45;
    private static final int LOGO_W = 44;
    private static final int LOGO_H = 22;

    // colours (ARGB)
    private static final int PANEL_BG = 0xB0101018;
    private static final int PANEL_EDGE = 0xFF8C6EFF;
    private static final int LABEL = 0xFFA58BFF;
    private static final int VALUE = 0xFFFFFFFF;
    private static final int SEP = 0xFF5A4A99;

    private boolean menuKeyWasDown = false;

    @Override
    public void onInitializeClient() {
        LunexWaypoints.load();
        LunexCommands.register();

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient()) LunexFeatures.onAttack(entity);
            return ActionResult.PASS;
        });

        HudElementRegistry.addLast(Identifier.of("lunexhud", "panel"), (context, tickCounter) -> {
            LunexFeatures.clearFire(MinecraftClient.getInstance());
            render(context);
            renderEffects(context);
            renderTargetInfo(context);
            renderArmor(context);
            renderWaypoints(context);
        });

        // Right Shift opens the Lunex menu
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            LunexFeatures.tick(client);
            boolean down = GLFW.glfwGetKey(client.getWindow().getHandle(), GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
            if (down && !menuKeyWasDown && client.currentScreen == null && client.player != null) {
                client.setScreen(new LunexMenuScreen());
            }
            menuKeyWasDown = down;
        });
    }

    private static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 1 && n <= 10 ? r[n] : String.valueOf(n);
    }

    private static String time(StatusEffectInstance e) {
        if (e.isInfinite()) return "inf";
        int sec = e.getDuration() / 20;
        return (sec / 60) + ":" + String.format("%02d", sec % 60);
    }

    private static void renderEffects(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!LunexSettings.showEffects || mc.player == null || mc.options.hudHidden) return;
        TextRenderer font = mc.textRenderer;

        List<StatusEffectInstance> effects = new ArrayList<>(mc.player.getStatusEffects());
        if (effects.isEmpty()) return;

        int x = 4;
        int y = 32;
        int rowH = 12;
        for (StatusEffectInstance e : effects) {
            if (LunexFeatures.isOurNightVision(e)) continue;
            String name = e.getEffectType().value().getName().getString();
            String lvl = e.getAmplifier() > 0 ? " " + roman(e.getAmplifier() + 1) : "";
            String left = name + lvl;
            String right = time(e);
            int w = font.getWidth(left) + 10 + font.getWidth(right);
            int color = 0xFF000000 | e.getEffectType().value().getColor();

            ctx.fill(x, y, x + w + 8, y + rowH, PANEL_BG);
            ctx.fill(x, y, x + 2, y + rowH, color);
            ctx.drawTextWithShadow(font, left, x + 5, y + 2, color);
            ctx.drawTextWithShadow(font, right, x + 5 + font.getWidth(left) + 10, y + 2, VALUE);
            y += rowH + 1;
        }
    }

    private static final EquipmentSlot[] ARMOR_SLOTS = {
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static void renderTargetInfo(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!LunexSettings.targetInfo || mc.player == null || mc.options.hudHidden) return;
        Entity t = LunexFeatures.getInfoTarget();
        if (!(t instanceof LivingEntity le) || le.getHealth() <= 0.0f) return;
        TextRenderer font = mc.textRenderer;

        String name = le.getName().getString();
        float hp = le.getHealth();
        float max = Math.max(le.getMaxHealth(), 1.0f);
        float ratio = Math.max(0.0f, Math.min(hp / max, 1.0f));
        String hpText = String.format("%.1f / %.0f", hp, max);

        int w = Math.max(90, Math.max(font.getWidth(name), font.getWidth(hpText)) + 14);
        int h = 32;
        int x = (ctx.getScaledWindowWidth() - w) / 2;
        int y = 3 + LOGO_H + 10 + 4;

        int barColor = ratio > 0.6f ? 0xFF5ECF1D : (ratio > 0.3f ? 0xFFE8C21A : 0xFFE5483C);

        ctx.fill(x, y, x + w, y + h, PANEL_BG);
        ctx.fill(x, y, x + w, y + 1, PANEL_EDGE);
        ctx.drawCenteredTextWithShadow(font, Text.literal(name), x + w / 2, y + 4, VALUE);
        int bx = x + 6;
        int bw = w - 12;
        int by = y + 15;
        ctx.fill(bx, by, bx + bw, by + 5, 0xFF14161B);
        ctx.fill(bx, by, bx + Math.round(bw * ratio), by + 5, barColor);
        ctx.drawCenteredTextWithShadow(font, Text.literal(hpText), x + w / 2, y + 22, LABEL);
    }

    private static void renderArmor(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!LunexSettings.armorHud || mc.player == null || mc.options.hudHidden) return;
        TextRenderer font = mc.textRenderer;

        int x = ctx.getScaledWindowWidth() - 22;
        int y = ctx.getScaledWindowHeight() / 2 - 40;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack s = mc.player.getEquippedStack(slot);
            if (s.isEmpty()) continue;
            ctx.fill(x - 2, y - 2, x + 18, y + 20, PANEL_BG);
            ctx.drawItem(s, x, y);
            if (s.isDamageable()) {
                int max = Math.max(s.getMaxDamage(), 1);
                float r = Math.max(0.0f, Math.min((max - s.getDamage()) / (float) max, 1.0f));
                int color = r > 0.6f ? 0xFF5ECF1D : (r > 0.3f ? 0xFFE8C21A : 0xFFE5483C);
                ctx.fill(x, y + 17, x + 16, y + 19, 0xFF000000);
                ctx.fill(x, y + 17, x + Math.round(16 * r), y + 19, color);
                String txt = Math.round(r * 100) + "%";
                ctx.drawTextWithShadow(font, txt, x - 6 - font.getWidth(txt), y + 5, color);
            }
            y += 24;
        }
    }

    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private static void renderWaypoints(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!LunexSettings.waypointsShow || mc.player == null || mc.options.hudHidden) return;
        if (LunexWaypoints.LIST.isEmpty()) return;
        TextRenderer font = mc.textRenderer;

        final double px = mc.player.getX();
        final double py = mc.player.getY();
        final double pz = mc.player.getZ();
        final double yaw = mc.player.getYaw();

        List<LunexWaypoints.Waypoint> sorted = new ArrayList<>(LunexWaypoints.LIST);
        sorted.sort(Comparator.comparingDouble(w ->
                (w.x + 0.5 - px) * (w.x + 0.5 - px) + (w.z + 0.5 - pz) * (w.z + 0.5 - pz)));
        int count = Math.min(sorted.size(), 5);

        String[] lines = new String[count];
        int[] colors = new int[count];
        int maxW = 0;
        for (int i = 0; i < count; i++) {
            LunexWaypoints.Waypoint w = sorted.get(i);
            double dx = w.x + 0.5 - px;
            double dy = w.y - py;
            double dz = w.z + 0.5 - pz;
            int dist = (int) Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz));
            double rel = Math.toDegrees(Math.atan2(-dx, dz)) - yaw;
            rel = ((rel + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
            int idx = ((int) Math.round(rel / 45.0) % 8 + 8) % 8;
            lines[i] = ARROWS[idx] + " " + w.name + "  " + dist + " м";
            colors[i] = Math.abs(rel) < 20.0 ? 0xFF5ECF1D : VALUE;
            maxW = Math.max(maxW, font.getWidth(lines[i]));
        }

        int w = maxW + 12;
        int h = count * 11 + 6;
        int x = ctx.getScaledWindowWidth() - w - 4;
        int y = 4;
        ctx.fill(x, y, x + w, y + h, PANEL_BG);
        ctx.fill(x, y, x + w, y + 1, PANEL_EDGE);
        for (int i = 0; i < count; i++) {
            ctx.drawTextWithShadow(font, lines[i], x + 6, y + 4 + i * 11, colors[i]);
        }
    }

    private static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!LunexSettings.showPanel || mc.player == null || mc.options.hudHidden) return;
        TextRenderer font = mc.textRenderer;

        int fps = mc.getCurrentFps();
        int ping = 0;
        if (mc.getNetworkHandler() != null) {
            PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            if (entry != null) ping = entry.getLatency();
        }
        String coords = mc.player.getBlockX() + ", " + mc.player.getBlockY() + ", " + mc.player.getBlockZ();

        String[][] parts = {
            {"FPS ", String.valueOf(fps)},
            {"PING ", ping + "ms"},
            {"XYZ ", coords}
        };

        int pad = 5;
        int gap = 7;
        int sepW = 1;

        int textW = 0;
        for (int i = 0; i < parts.length; i++) {
            textW += font.getWidth(parts[i][0]) + font.getWidth(parts[i][1]);
            if (i < parts.length - 1) textW += gap * 2 + sepW;
        }

        int panelW = pad + LOGO_W + gap + textW + pad;
        int panelH = LOGO_H + pad * 2;
        int x = (ctx.getScaledWindowWidth() - panelW) / 2;
        int y = 3;

        // background + border
        ctx.fill(x, y, x + panelW, y + panelH, PANEL_BG);
        ctx.fill(x, y, x + panelW, y + 1, PANEL_EDGE);
        ctx.fill(x, y + panelH - 1, x + panelW, y + panelH, PANEL_EDGE);
        ctx.fill(x, y, x + 1, y + panelH, PANEL_EDGE);
        ctx.fill(x + panelW - 1, y, x + panelW, y + panelH, PANEL_EDGE);

        // logo
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, x + pad, y + pad, 0f, 0f,
                LOGO_W, LOGO_H, LOGO_TEX_W, LOGO_TEX_H, LOGO_TEX_W, LOGO_TEX_H);

        // stats
        int cx = x + pad + LOGO_W + gap;
        int ty = y + (panelH - font.fontHeight) / 2 + 1;
        for (int i = 0; i < parts.length; i++) {
            ctx.drawTextWithShadow(font, parts[i][0], cx, ty, LABEL);
            cx += font.getWidth(parts[i][0]);
            ctx.drawTextWithShadow(font, parts[i][1], cx, ty, VALUE);
            cx += font.getWidth(parts[i][1]);
            if (i < parts.length - 1) {
                cx += gap;
                ctx.fill(cx, y + pad + 3, cx + sepW, y + panelH - pad - 3, SEP);
                cx += sepW + gap;
            }
        }
    }
}

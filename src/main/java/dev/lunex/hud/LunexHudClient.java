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
import net.minecraft.item.Items;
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
        LunexSettings.load();
        LunexWaypoints.load();
        LunexFriends.load();
        LunexCommands.register();

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient()) LunexFeatures.onAttack(entity);
            return ActionResult.PASS;
        });

        HudElementRegistry.addLast(Identifier.of("lunexhud", "panel"), (context, tickCounter) -> {
            LunexFeatures.clearFire(MinecraftClient.getInstance());
            renderAmbience(context);
            render(context);
            renderEffects(context);
            renderDamageNumbers(context);
            renderFriendIcons(context);
            renderTargetEsp(context);
            renderTargetInfo(context);
            renderArmor(context);
            renderTotemCounter(context);
            renderWaypointLines(context);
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
        ctx.drawCenteredTextWithShadow(font, Text.literal(name), x + w / 2, y + 4, LunexFriends.isFriend(le) ? 0xFF5ECF1D : VALUE);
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

        // a row of four slots just to the left of the hotbar (and of the off-hand slot)
        int slotW = 20;
        int x = ctx.getScaledWindowWidth() / 2 - 91 - 34 - ARMOR_SLOTS.length * slotW;
        int y = ctx.getScaledWindowHeight() - 26;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack s = mc.player.getEquippedStack(slot);
            if (!s.isEmpty()) {
                ctx.fill(x - 2, y - 2, x + 18, y + 20, PANEL_BG);
                ctx.drawItem(s, x, y);
                if (s.isDamageable()) {
                    int max = Math.max(s.getMaxDamage(), 1);
                    float r = Math.max(0.0f, Math.min((max - s.getDamage()) / (float) max, 1.0f));
                    int color = r > 0.6f ? 0xFF5ECF1D : (r > 0.3f ? 0xFFE8C21A : 0xFFE5483C);
                    ctx.fill(x, y + 17, x + 16, y + 19, 0xFF000000);
                    ctx.fill(x, y + 17, x + Math.round(16 * r), y + 19, color);
                    String txt = Math.round(r * 100) + "%";
                    ctx.drawTextWithShadow(font, txt, x + (16 - font.getWidth(txt)) / 2, y - 12, color);
                }
            }
            x += slotW;
        }
    }

    /** Target ESP: glowing orange crescents orbiting the target (screen space, no particles). */
    private static void renderTargetEsp(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!LunexSettings.targetEsp || mc.player == null || mc.options.hudHidden) return;
        Entity t = LunexFeatures.getEspTarget();
        if (t == null) return;

        boolean friend = LunexFriends.isFriend(t);
        int glowRgb = friend ? 0x00C040 : 0xFF5A00;
        int headRgb = friend ? 0xA8FFC0 : 0xFFD27A;
        int bodyRgb = friend ? 0x2EE06A : 0xFF8A1F;

        double[] cam = new double[3];
        double[] pos = new double[3];
        LunexFeatures.getCamera(cam);
        LunexFeatures.getTargetPos(pos);

        double yr = Math.toRadians(mc.player.getYaw());
        double pr = Math.toRadians(mc.player.getPitch());
        double[] f = {-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr)};
        double[] r = {-Math.cos(yr), 0.0, -Math.sin(yr)};
        double[] u = {
            r[1] * f[2] - r[2] * f[1],
            r[2] * f[0] - r[0] * f[2],
            r[0] * f[1] - r[1] * f[0]
        };

        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        double tanHalf = Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2.0);
        double aspect = sw / (double) sh;

        double h = t.getHeight();
        double w = t.getWidth();
        double[] c = toCam(pos[0] - cam[0], pos[1] + h * 0.5 - cam[1], pos[2] - cam[2], r, u, f);
        if (c[2] < NEAR) return;
        int[] ctr = project(c, tanHalf, aspect, sw, sh);

        double pxPerBlock = (sh / 2.0) / (c[2] * tanHalf);
        double radius = Math.max(0.6, w * 0.95) * pxPerBlock;
        double vert = h * 0.5 * pxPerBlock;
        double time = System.nanoTime() / 1.0e9;
        int segs = 24;

        for (int orbit = 0; orbit < 2; orbit++) {
            double tilt = orbit == 0 ? 0.6 : -0.6;
            double speed = orbit == 0 ? 2.6 : -2.2;
            double head = time * speed + orbit * Math.PI;
            double dir = Math.signum(speed);
            for (int i = segs - 1; i >= 0; i--) {
                double a = head - dir * i * 0.10;
                double ex = Math.cos(a) * radius;
                double ey = Math.sin(a) * vert * 0.55;
                double rx = ex * Math.cos(tilt) - ey * Math.sin(tilt);
                double ry = ex * Math.sin(tilt) + ey * Math.cos(tilt);
                int x = ctr[0] + (int) Math.round(rx);
                int y = ctr[1] + (int) Math.round(ry);

                double k = 1.0 - i / (double) segs;                 // 1 at the head, 0 at the tail
                double depth = 0.55 + 0.45 * Math.sin(a);           // parts behind the target are dimmer
                int alpha = (int) Math.round(255.0 * k * k * depth);
                if (alpha < 6) continue;
                int size = Math.max(1, (int) Math.round((0.04 + 0.13 * k) * pxPerBlock));
                int glow = size * 3;

                ctx.fill(x - glow / 2, y - glow / 2, x - glow / 2 + glow, y - glow / 2 + glow,
                        ((alpha / 5) << 24) | glowRgb);
                ctx.fill(x - size / 2, y - size / 2, x - size / 2 + size, y - size / 2 + size,
                        (alpha << 24) | (i < 4 ? headRgb : bodyRgb));
            }
        }
    }

    /** Ambience: a soft colour filter over the world (it does not change the in-game time). */
    private static void renderAmbience(DrawContext ctx) {
        int mode = LunexSettings.ambience;
        if (mode <= 0 || mode >= LunexFeatures.AMBIENCE_COLORS.length) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        ctx.fill(0, 0, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight(), LunexFeatures.AMBIENCE_COLORS[mode]);
    }

    /** Floating damage numbers above the target (screen space). */
    private static void renderDamageNumbers(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!LunexSettings.damageNumbers || mc.player == null || mc.options.hudHidden || LunexFeatures.DAMAGE.isEmpty()) return;
        TextRenderer font = mc.textRenderer;

        double[] cam = new double[3];
        LunexFeatures.getCamera(cam);
        double yr = Math.toRadians(mc.player.getYaw());
        double pr = Math.toRadians(mc.player.getPitch());
        double[] f = {-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr)};
        double[] r = {-Math.cos(yr), 0.0, -Math.sin(yr)};
        double[] u = {
            r[1] * f[2] - r[2] * f[1],
            r[2] * f[0] - r[0] * f[2],
            r[0] * f[1] - r[1] * f[0]
        };

        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        double tanHalf = Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2.0);
        double aspect = sw / (double) sh;
        long now = System.nanoTime();

        for (LunexFeatures.DamageNumber d : LunexFeatures.DAMAGE) {
            double t = (now - d.born) / 1.4e9;
            if (t < 0.0 || t > 1.0) continue;
            double[] c = toCam(d.x - cam[0], d.y + t * 0.9 - cam[1], d.z - cam[2], r, u, f);
            if (c[2] < NEAR) continue;
            int[] pt = project(c, tanHalf, aspect, sw, sh);
            int alpha = (int) Math.round(255.0 * (1.0 - t * t));
            if (alpha < 8) continue;
            int tw = font.getWidth(d.text);
            ctx.drawTextWithShadow(font, d.text, pt[0] - tw / 2, pt[1] - 4, (alpha << 24) | d.rgb);
        }
    }

    private static ItemStack totemStack = null;

    /** Totem Counter: how many totems of undying are in the inventory (including the off-hand), right of the hotbar. */
    private static void renderTotemCounter(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!LunexSettings.totemCounter || mc.player == null || mc.options.hudHidden) return;
        if (totemStack == null) totemStack = new ItemStack(Items.TOTEM_OF_UNDYING);
        TextRenderer font = mc.textRenderer;

        int total = 0;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            if (s.isOf(Items.TOTEM_OF_UNDYING)) total += s.getCount();
        }

        String txt = "x" + total;
        int color = total == 0 ? 0xFFE5483C : (total == 1 ? 0xFFE8C21A : 0xFF5ECF1D);
        int x = ctx.getScaledWindowWidth() / 2 + 91 + 30;
        int y = ctx.getScaledWindowHeight() - 26;
        int tw = font.getWidth(txt);
        ctx.fill(x - 2, y - 2, x + 16 + 4 + tw + 4, y + 18, PANEL_BG);
        ctx.fill(x - 2, y + 17, x + 16 + 4 + tw + 4, y + 18, color);
        ctx.drawItem(totemStack, x, y);
        ctx.drawTextWithShadow(font, txt, x + 20, y + 4, color);
    }

    private static final Identifier ICON = Identifier.of("lunexhud", "textures/gui/icon.png");

    /** Lunex icon to the left of the nickname of every friend (screen space, placed where the name tag is). */
    private static void renderFriendIcons(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!LunexSettings.friendIcons || mc.player == null || mc.world == null || mc.options.hudHidden) return;
        if (LunexFriends.count() == 0) return;
        TextRenderer font = mc.textRenderer;

        double[] cam = new double[3];
        double[] pos = new double[3];
        LunexFeatures.getCamera(cam);
        double yr = Math.toRadians(mc.player.getYaw());
        double pr = Math.toRadians(mc.player.getPitch());
        double[] f = {-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr)};
        double[] r = {-Math.cos(yr), 0.0, -Math.sin(yr)};
        double[] u = {
            r[1] * f[2] - r[2] * f[1],
            r[2] * f[0] - r[0] * f[2],
            r[0] * f[1] - r[1] * f[0]
        };

        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        double tanHalf = Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2.0);
        double aspect = sw / (double) sh;

        for (var pl : mc.world.getPlayers()) {
            if (pl == mc.player || !LunexFriends.isFriend(pl)) continue;
            if (!LunexFeatures.getFriendPos(pl.getId(), pos)) continue;
            double[] c = toCam(pos[0] - cam[0], pos[1] + pl.getHeight() + 0.6 - cam[1], pos[2] - cam[2], r, u, f);
            if (c[2] < NEAR || c[2] > 96.0) continue;
            int[] pt = project(c, tanHalf, aspect, sw, sh);
            double pxPerBlock = (sh / 2.0) / (c[2] * tanHalf);
            // the real name tag is 0.025 blocks per font pixel wide
            double textHalf = font.getWidth(pl.getDisplayName()) / 2.0 * 0.025 * pxPerBlock;
            int size = (int) Math.max(6, Math.min(24, Math.round(0.26 * pxPerBlock)));
            int x = (int) Math.round(pt[0] - textHalf) - size - 2;
            int y = pt[1] - size / 2;
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, ICON, x, y, 0f, 0f, size, size, 32, 32, 32, 32);
        }
    }

    private static final double LINE_HEIGHT = 16.0;
    private static final double NEAR = 0.3;
    private static final int LINE_COLOR = 0xFFE0489E;

    private static double[] toCam(double dx, double dy, double dz, double[] r, double[] u, double[] f) {
        return new double[]{
            dx * r[0] + dy * r[1] + dz * r[2],
            dx * u[0] + dy * u[1] + dz * u[2],
            dx * f[0] + dy * f[1] + dz * f[2]
        };
    }

    private static int[] project(double[] c, double tanHalf, double aspect, int sw, int sh) {
        double nx = c[0] / (c[2] * tanHalf * aspect);
        double ny = c[1] / (c[2] * tanHalf);
        return new int[]{
            (int) Math.round(sw / 2.0 + nx * sw / 2.0),
            (int) Math.round(sh / 2.0 - ny * sh / 2.0)
        };
    }

    /** Draws every waypoint as a straight vertical line with a diamond and a label (screen space, no particles). */
    private static void renderWaypointLines(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!LunexSettings.waypointsShow || !LunexSettings.waypointBeam || mc.player == null || mc.options.hudHidden) return;
        if (LunexWaypoints.LIST.isEmpty()) return;
        TextRenderer font = mc.textRenderer;

        double[] cam = new double[3];
        LunexFeatures.getCamera(cam);
        double yr = Math.toRadians(mc.player.getYaw());
        double pr = Math.toRadians(mc.player.getPitch());
        double[] f = {-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr)};
        double[] r = {-Math.cos(yr), 0.0, -Math.sin(yr)};
        double[] u = {
            r[1] * f[2] - r[2] * f[1],
            r[2] * f[0] - r[0] * f[2],
            r[0] * f[1] - r[1] * f[0]
        };

        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        double tanHalf = Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2.0);
        double aspect = sw / (double) sh;

        for (LunexWaypoints.Waypoint w : LunexWaypoints.LIST) {
            double dx = w.x + 0.5 - cam[0];
            double dy = w.y - cam[1];
            double dz = w.z + 0.5 - cam[2];
            if (LunexSettings.waypointRange && dx * dx + dy * dy + dz * dz > 40000.0) continue;
            double[] a = toCam(dx, dy, dz, r, u, f);
            double[] b = toCam(dx, dy + LINE_HEIGHT, dz, r, u, f);
            if (a[2] < NEAR && b[2] < NEAR) continue;
            boolean topVisible = b[2] >= NEAR;
            if (a[2] < NEAR) {
                double t = (NEAR - a[2]) / (b[2] - a[2]);
                a = new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, NEAR};
            }
            if (b[2] < NEAR) {
                double t = (NEAR - b[2]) / (a[2] - b[2]);
                b = new double[]{b[0] + (a[0] - b[0]) * t, b[1] + (a[1] - b[1]) * t, NEAR};
            }
            int[] pa = project(a, tanHalf, aspect, sw, sh);
            int[] pb = project(b, tanHalf, aspect, sw, sh);

            int lx = pb[0] - pa[0];
            int ly = pb[1] - pa[1];
            int n = Math.min(Math.max(Math.abs(lx), Math.abs(ly)), 3000);
            for (int i = 0; i <= n; i++) {
                int x = n == 0 ? pa[0] : pa[0] + (int) Math.round(lx * (double) i / n);
                int y = n == 0 ? pa[1] : pa[1] + (int) Math.round(ly * (double) i / n);
                if (x < 0 || x >= sw || y < 0 || y >= sh) continue;
                ctx.fill(x, y, x + 1, y + 1, LINE_COLOR);
            }

            // diamond + label at the top end
            int tx = pb[0];
            int ty = pb[1];
            if (topVisible && tx > 0 && tx < sw && ty > 0 && ty < sh) {
                for (int k = -3; k <= 3; k++) {
                    int half = 3 - Math.abs(k);
                    ctx.fill(tx - half, ty + k, tx + half + 1, ty + k + 1, LINE_COLOR);
                }
            }
            int dist = (int) Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz));
            String label = w.name + "  " + dist + " м";
            int tw = font.getWidth(label);
            int lbx = Math.max(2, Math.min(tx - tw / 2, sw - tw - 6));
            int lby = Math.max(4, Math.min(ty - 16, sh - 20));
            ctx.fill(lbx - 3, lby - 2, lbx + tw + 3, lby + 10, PANEL_BG);
            ctx.drawTextWithShadow(font, label, lbx, lby, VALUE);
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
        if (LunexSettings.waypointRange) {
            sorted.removeIf(wp -> (wp.x + 0.5 - px) * (wp.x + 0.5 - px) + (wp.y - py) * (wp.y - py)
                    + (wp.z + 0.5 - pz) * (wp.z + 0.5 - pz) > 40000.0);
        }
        int count = Math.min(sorted.size(), 5);
        if (count == 0) return;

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

        // panel size: normal (1.0) or small (0.5): half-size logo, tighter spacing, no coordinates
        boolean compact = LunexSettings.panelSize == 1;
        int logoW = compact ? LOGO_W / 2 : LOGO_W;
        int logoH = compact ? LOGO_H / 2 : LOGO_H;

        String[][] parts = compact
                ? new String[][]{
                    {"FPS ", String.valueOf(fps)},
                    {"PING ", ping + "ms"}
                }
                : new String[][]{
                    {"FPS ", String.valueOf(fps)},
                    {"PING ", ping + "ms"},
                    {"XYZ ", coords}
                };

        int pad = compact ? 3 : 5;
        int gap = compact ? 4 : 7;
        int sepW = 1;

        int textW = 0;
        for (int i = 0; i < parts.length; i++) {
            textW += font.getWidth(parts[i][0]) + font.getWidth(parts[i][1]);
            if (i < parts.length - 1) textW += gap * 2 + sepW;
        }

        int panelW = pad + logoW + gap + textW + pad;
        int panelH = Math.max(logoH, font.fontHeight) + pad * 2;
        int x = (ctx.getScaledWindowWidth() - panelW) / 2;
        int y = 3;

        // background + border
        ctx.fill(x, y, x + panelW, y + panelH, PANEL_BG);
        ctx.fill(x, y, x + panelW, y + 1, PANEL_EDGE);
        ctx.fill(x, y + panelH - 1, x + panelW, y + panelH, PANEL_EDGE);
        ctx.fill(x, y, x + 1, y + panelH, PANEL_EDGE);
        ctx.fill(x + panelW - 1, y, x + panelW, y + panelH, PANEL_EDGE);

        // logo
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, x + pad, y + (panelH - logoH) / 2, 0f, 0f,
                logoW, logoH, LOGO_TEX_W, LOGO_TEX_H, LOGO_TEX_W, LOGO_TEX_H);

        // stats
        int cx = x + pad + logoW + gap;
        int ty = y + (panelH - font.fontHeight) / 2 + 1;
        for (int i = 0; i < parts.length; i++) {
            ctx.drawTextWithShadow(font, parts[i][0], cx, ty, LABEL);
            cx += font.getWidth(parts[i][0]);
            ctx.drawTextWithShadow(font, parts[i][1], cx, ty, VALUE);
            cx += font.getWidth(parts[i][1]);
            if (i < parts.length - 1) {
                cx += gap;
                ctx.fill(cx, y + (compact ? 4 : pad + 3), cx + sepW, y + panelH - (compact ? 4 : pad + 3), SEP);
                cx += sepW + gap;
            }
        }
    }
}

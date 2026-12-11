package dev.lunex.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.Window;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class LunexMenuScreen extends Screen {

    private static final Identifier LOGO = Identifier.of("lunexhud", "textures/gui/logo.png");
    private static final int LOGO_TEX_W = 88;
    private static final int LOGO_TEX_H = 45;
    private static final int LOGO_W = 44;
    private static final int LOGO_H = 22;

    private static final String[] TAB_NAMES = {"Визуалы", "Бой", "Мир", "Метки", "Экран", "Оптим."};
    private static final int[] TAB_COLORS = {0xFF7B3FF2, 0xFFE5483C, 0xFF3FA9F5, 0xFFE0489E, 0xFF27B5A6, 0xFFF29A1F};
    private static final int TAB_COUNT = 6;

    private static final int ROWS = 5;
    private static final int COLS = 2;

    private static class Entry {
        final String name;
        final int cat;
        final BooleanSupplier get;     // null for action buttons
        final Consumer<Boolean> set;
        final Runnable action;
        final Supplier<String> label;  // optional dynamic title

        Entry(Supplier<String> label, int cat, Runnable action) {
            this.name = "";
            this.label = label;
            this.cat = cat;
            this.get = null;
            this.set = null;
            this.action = action;
        }

        String title() {
            return label != null ? label.get() : name;
        }

        Entry(String name, int cat, BooleanSupplier get, Consumer<Boolean> set, Runnable action) {
            this.label = null;
            this.name = name;
            this.cat = cat;
            this.get = get;
            this.set = set;
            this.action = action;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private int tab = 0;
    private String status = "";
    private boolean wasDown = false;
    private boolean inited = false;

    // layout
    private int px, py, panelW, panelH, rowH, cardW, cardH, gridX, gridY, tabY, tabW;
    private static final int GAP = 6;

    public LunexMenuScreen() {
        super(Text.literal("Lunex Visuals"));
        // tab 0: Визуалы
        entries.add(new Entry("Панель", 0, () -> LunexSettings.showPanel, v -> LunexSettings.showPanel = v, null));
        entries.add(new Entry("Список эффектов", 0, () -> LunexSettings.showEffects, v -> LunexSettings.showEffects = v, null));
        entries.add(new Entry("Fullbright", 0, () -> LunexSettings.fullbright, v -> LunexSettings.fullbright = v, null));
        entries.add(new Entry("No Fire", 0, () -> LunexSettings.noFire, v -> LunexSettings.noFire = v, null));
        entries.add(new Entry("Инфо о цели", 0, () -> LunexSettings.targetInfo, v -> LunexSettings.targetInfo = v, null));
        entries.add(new Entry("Броня на экране", 0, () -> LunexSettings.armorHud, v -> LunexSettings.armorHud = v, null));
        entries.add(new Entry(() -> "Размер панели: " + (LunexSettings.panelSize == 0 ? "1.0" : "0.5"), 0,
                () -> LunexSettings.panelSize = 1 - LunexSettings.panelSize));
        entries.add(new Entry("Иконки друзей", 0, () -> LunexSettings.friendIcons, v -> LunexSettings.friendIcons = v, null));
        entries.add(new Entry("Totem Counter", 0, () -> LunexSettings.totemCounter, v -> LunexSettings.totemCounter = v, null));
        // tab 1: Бой
        entries.add(new Entry("Target ESP", 1, () -> LunexSettings.targetEsp, v -> LunexSettings.targetEsp = v, null));
        entries.add(new Entry("Траектория", 1, () -> LunexSettings.trajectory, v -> LunexSettings.trajectory = v, null));
        entries.add(new Entry("Эффект убийства", 1, () -> LunexSettings.killEffect, v -> LunexSettings.killEffect = v, null));
        entries.add(new Entry("Цифры урона", 1, () -> LunexSettings.damageNumbers, v -> LunexSettings.damageNumbers = v, null));
        entries.add(new Entry("Частицы удара", 1, () -> LunexSettings.hitParticles, v -> LunexSettings.hitParticles = v, null));
        // tab 1 extra: kill style
        entries.add(new Entry(() -> "Килл: " + LunexFeatures.KILL_STYLES[LunexSettings.killStyle], 1,
                () -> LunexSettings.killStyle = (LunexSettings.killStyle + 1) % LunexFeatures.KILL_STYLES.length));
        // tab 1 extra: friends
        entries.add(new Entry(() -> "Друзья: " + LunexFriends.count() + " (сброс)", 1,
                () -> { LunexFriends.clear(); status = "Список друзей очищен"; }));
        // tab 2: Мир
        entries.add(new Entry(() -> "Ambience: " + LunexFeatures.AMBIENCE_NAMES[LunexSettings.ambience], 2,
                () -> LunexSettings.ambience = (LunexSettings.ambience + 1) % LunexFeatures.AMBIENCE_NAMES.length));
        entries.add(new Entry(() -> "Погода: " + LunexFeatures.WEATHER_NAMES[LunexSettings.weatherMode], 2,
                () -> LunexSettings.weatherMode = (LunexSettings.weatherMode + 1) % LunexFeatures.WEATHER_NAMES.length));
        entries.add(new Entry("Leek (мокрая земля)", 2, () -> LunexSettings.leek, v -> LunexSettings.leek = v, null));
        // tab 3: Метки
        entries.add(new Entry("Показывать метки", 3, () -> LunexSettings.waypointsShow, v -> LunexSettings.waypointsShow = v, null));
        entries.add(new Entry("Линия в мире", 3, () -> LunexSettings.waypointBeam, v -> LunexSettings.waypointBeam = v, null));
        entries.add(new Entry("Метка здесь", 3, null, null, this::markHere));
        entries.add(new Entry("Удалить последнюю", 3, null, null, this::removeLastMark));
        entries.add(new Entry("Очистить все", 3, null, null, this::clearMarks));
        // tab 3: Экран
        entries.add(new Entry("Окно 4:3", 4, null, null, () -> setRatio(4, 3)));
        entries.add(new Entry("Окно 16:9", 4, null, null, () -> setRatio(16, 9)));
        entries.add(new Entry("Окно 16:5", 4, null, null, () -> setRatio(16, 5)));
        // tab 4: Оптимизация
        entries.add(new Entry("Эко-частицы", 5, () -> LunexSettings.ecoParticles, v -> LunexSettings.ecoParticles = v, null));
        entries.add(new Entry("Дальность 8 чанков", 5, () -> LunexSettings.viewCap, v -> LunexSettings.viewCap = v, null));
        entries.add(new Entry("Симуляция 6 чанков", 5, () -> LunexSettings.simCap, v -> LunexSettings.simCap = v, null));
        entries.add(new Entry("Лёгкая траектория", 5, () -> LunexSettings.lightTrajectory, v -> LunexSettings.lightTrajectory = v, null));
        entries.add(new Entry("Метки до 200 м", 5, () -> LunexSettings.waypointRange, v -> LunexSettings.waypointRange = v, null));
        entries.add(new Entry("Без теней", 5, () -> LunexSettings.noShadows, v -> LunexSettings.noShadows = v, null));
    }

    private List<Entry> visible() {
        List<Entry> out = new ArrayList<>();
        for (Entry e : entries) {
            if (e.cat == tab) out.add(e);
        }
        return out;
    }

    private void layout() {
        panelW = Math.min(this.width - 12, 372);
        int avail = this.height - 8 - 36 - 28 - 22;
        rowH = Math.max(24, Math.min(34, avail / ROWS));
        panelH = 36 + 28 + rowH * ROWS + 22;
        px = (this.width - panelW) / 2;
        py = Math.max(4, (this.height - panelH) / 2);
        cardW = (panelW - 16 - GAP) / COLS;
        cardH = rowH - GAP;
        gridX = px + 8;
        tabY = py + 36;
        gridY = tabY + 28;
        tabW = (panelW - 16 - (TAB_COUNT - 1) * 4) / TAB_COUNT;
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void onClick(int mx, int my) {
        for (int t = 0; t < TAB_COUNT; t++) {
            int tx = px + 8 + t * (tabW + 4);
            if (inside(mx, my, tx, tabY + 2, tabW, 20)) {
                tab = t;
                return;
            }
        }
        List<Entry> vis = visible();
        for (int i = 0; i < vis.size(); i++) {
            int x = gridX + (i % COLS) * (cardW + GAP);
            int y = gridY + (i / COLS) * rowH;
            if (inside(mx, my, x, y, cardW, cardH)) {
                Entry e = vis.get(i);
                if (e.get != null) {
                    e.set.accept(!e.get.getAsBoolean());
                } else if (e.action != null) {
                    e.action.run();
                }
                LunexSettings.save();
                return;
            }
        }
    }

    private void markHere() {
        LunexWaypoints.Waypoint w = LunexWaypoints.addHere(MinecraftClient.getInstance());
        status = w == null ? "Нет игрока" : "Метка «" + w.name + "»: " + w.x + " " + w.y + " " + w.z;
    }

    private void removeLastMark() {
        status = LunexWaypoints.removeLast() ? "Последняя метка удалена" : "Меток нет";
    }

    private void clearMarks() {
        LunexWaypoints.clear();
        status = "Все метки удалены";
    }

    private void setRatio(int rw, int rh) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Window window = mc.getWindow();
        if (window.isFullscreen()) {
            status = "Выйди из полноэкранного режима (F11)";
            return;
        }
        int h = window.getHeight();
        int w = Math.round(h * rw / (float) rh);
        GLFWVidMode mode = GLFW.glfwGetVideoMode(GLFW.glfwGetPrimaryMonitor());
        if (mode != null && w > mode.width()) {
            w = mode.width();
            h = Math.round(w * rh / (float) rw);
        }
        GLFW.glfwSetWindowSize(window.getHandle(), w, h);
        status = "Окно: " + w + "x" + h + " (" + rw + ":" + rh + ")";
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        layout();
        TextRenderer font = this.textRenderer;

        // left mouse button (polled, so we don't depend on input method signatures)
        long handle = MinecraftClient.getInstance().getWindow().getHandle();
        boolean down = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (!inited) {
            inited = true;
            wasDown = down;
        } else if (down && !wasDown) {
            onClick(mouseX, mouseY);
        }
        wasDown = down;

        // panel
        int edge = 0xFF8C6EFF;
        ctx.fill(px, py, px + panelW, py + panelH, 0xF0181A22);
        ctx.fill(px, py, px + panelW, py + 1, edge);
        ctx.fill(px, py + panelH - 1, px + panelW, py + panelH, edge);
        ctx.fill(px, py, px + 1, py + panelH, edge);
        ctx.fill(px + panelW - 1, py, px + panelW, py + panelH, edge);

        // header
        ctx.fill(px + 1, py + 1, px + panelW - 1, py + 34, 0xF0101218);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, px + 8, py + 6, 0f, 0f,
                LOGO_W, LOGO_H, LOGO_TEX_W, LOGO_TEX_H, LOGO_TEX_W, LOGO_TEX_H);
        ctx.drawTextWithShadow(font, "Lunex Visuals - Update 14", px + 8 + LOGO_W + 8, py + 8, 0xFFA58BFF);
        ctx.drawTextWithShadow(font, TAB_NAMES[tab], px + 8 + LOGO_W + 8, py + 19, 0xFFFFFFFF);

        // tabs
        for (int t = 0; t < TAB_COUNT; t++) {
            int tx = px + 8 + t * (tabW + 4);
            boolean active = (t == tab);
            boolean hover = inside(mouseX, mouseY, tx, tabY + 2, tabW, 20);
            int col = TAB_COLORS[t];
            ctx.fill(tx, tabY + 2, tx + tabW, tabY + 22, col);
            ctx.fill(tx, tabY + 19, tx + tabW, tabY + 22, 0x66000000);
            if (hover && !active) ctx.fill(tx, tabY + 2, tx + tabW, tabY + 22, 0x33FFFFFF);
            if (active) {
                ctx.fill(tx, tabY + 2, tx + tabW, tabY + 3, 0xFFFFFFFF);
                ctx.fill(tx, tabY + 21, tx + tabW, tabY + 22, 0xFFFFFFFF);
                ctx.fill(tx, tabY + 2, tx + 1, tabY + 22, 0xFFFFFFFF);
                ctx.fill(tx + tabW - 1, tabY + 2, tx + tabW, tabY + 22, 0xFFFFFFFF);
            }
            ctx.drawCenteredTextWithShadow(font, Text.literal(TAB_NAMES[t]), tx + tabW / 2, tabY + 2 + 6, 0xFFFFFFFF);
        }

        // cards
        List<Entry> vis = visible();
        for (int i = 0; i < vis.size(); i++) {
            Entry e = vis.get(i);
            int x = gridX + (i % COLS) * (cardW + GAP);
            int y = gridY + (i / COLS) * rowH;
            boolean hover = inside(mouseX, mouseY, x, y, cardW, cardH);
            boolean toggle = e.get != null;
            boolean on = toggle && e.get.getAsBoolean();

            int base;
            int shade;
            if (!toggle) {
                base = hover ? 0xFF3A3F4B : 0xFF2E323C;
                shade = 0xFF1B1D23;
            } else if (on) {
                base = hover ? 0xFF6FE02E : 0xFF5ECF1D;
                shade = 0xFF3E9A10;
            } else {
                base = hover ? 0xFF353944 : 0xFF2A2D36;
                shade = 0xFF1B1D23;
            }
            ctx.fill(x, y, x + cardW, y + cardH, base);
            ctx.fill(x, y + cardH - 3, x + cardW, y + cardH, shade);

            int body = cardH - 3;
            int is = Math.min(body - 6, 18);
            int ix = x + 5;
            int iy = y + (body - is) / 2;
            ctx.fill(ix, iy, ix + is, iy + is, TAB_COLORS[e.cat]);
            ctx.fill(ix, iy + is - 2, ix + is, iy + is, 0x55000000);
            ctx.drawCenteredTextWithShadow(font, Text.literal(e.title().substring(0, 1)), ix + is / 2, iy + (is - 8) / 2, 0xFFFFFFFF);

            ctx.drawTextWithShadow(font, e.title(), ix + is + 6, y + (body - 8) / 2, on ? 0xFFFFFFFF : 0xFFE0E0E0);

            if (toggle) {
                int sw = 22;
                int sh = 10;
                int sx = x + cardW - sw - 6;
                int sy = y + (body - sh) / 2;
                ctx.fill(sx, sy, sx + sw, sy + sh, on ? 0xFF2F7A0B : 0xFF14161B);
                int kx = on ? sx + sw - sh + 1 : sx + 1;
                ctx.fill(kx, sy + 1, kx + sh - 2, sy + sh - 1, on ? 0xFFFFFFFF : 0xFF8A8F9C);
            } else {
                ctx.drawTextWithShadow(font, ">", x + cardW - 12, y + (body - 8) / 2, 0xFFA58BFF);
            }
        }

        // footer
        int fy = py + panelH - 15;
        if (!status.isEmpty()) {
            ctx.drawTextWithShadow(font, status, px + 8, fy, 0xFFB0B0B0);
        } else {
            ctx.drawTextWithShadow(font, tab == 3 ? "Чат: /lunex mark X Y Z [имя]" : "ESC - закрыть", px + 8, fy, 0xFF6F7380);
        }
    }
}

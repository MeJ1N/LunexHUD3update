package dev.lunex.hud;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Coordinate waypoints ("метки"). Saved to config/lunexhud_waypoints.txt. */
public class LunexWaypoints {

    public static class Waypoint {
        public final String name;
        public final int x;
        public final int y;
        public final int z;

        public Waypoint(String name, int x, int y, int z) {
            this.name = name;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    public static final List<Waypoint> LIST = new ArrayList<>();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("lunexhud_waypoints.txt");
    }

    public static void load() {
        LIST.clear();
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                String[] p = line.split("\\|");
                if (p.length < 4) continue;
                LIST.add(new Waypoint(p[0], Integer.parseInt(p[1].trim()),
                        Integer.parseInt(p[2].trim()), Integer.parseInt(p[3].trim())));
            }
        } catch (Exception ignored) {
            // a broken file simply means no saved marks
        }
    }

    public static void save() {
        try {
            List<String> lines = new ArrayList<>();
            for (Waypoint w : LIST) {
                lines.add(w.name + "|" + w.x + "|" + w.y + "|" + w.z);
            }
            Files.write(file(), lines, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            // saving is best effort
        }
    }

    private static String clean(String name) {
        return name.replace("|", " ").replace("\n", " ").replace("\r", " ").trim();
    }

    public static Waypoint add(String name, int x, int y, int z) {
        String n = (name == null || clean(name).isEmpty()) ? ("Метка " + (LIST.size() + 1)) : clean(name);
        Waypoint w = new Waypoint(n, x, y, z);
        LIST.add(w);
        save();
        return w;
    }

    public static Waypoint addHere(MinecraftClient mc) {
        if (mc.player == null) return null;
        return add(null, (int) Math.floor(mc.player.getX()), (int) Math.floor(mc.player.getY()),
                (int) Math.floor(mc.player.getZ()));
    }

    public static boolean removeLast() {
        if (LIST.isEmpty()) return false;
        LIST.remove(LIST.size() - 1);
        save();
        return true;
    }

    public static void clear() {
        LIST.clear();
        save();
    }
}

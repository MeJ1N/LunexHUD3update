package dev.lunex.hud;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** All menu switches. Saved to config/lunexhud_settings.properties and restored on the next start. */
public class LunexSettings {
    public static boolean showPanel = true;
    public static boolean showEffects = true;
    public static boolean targetEsp = false;
    public static boolean fullbright = false;
    public static boolean noFire = false;
    public static boolean trajectory = false;
    public static boolean killEffect = false;
    public static boolean targetInfo = false;
    public static boolean armorHud = false;
    public static boolean hitParticles = false;
    public static boolean damageNumbers = false;
    // totem counter next to the hotbar
    public static boolean totemCounter = false;
    // top panel size (0 = normal 1.0, 1 = small 0.5)
    public static int panelSize = 0;
    // Lunex icon next to the nicknames of friends
    public static boolean friendIcons = true;
    // wet ground ("Leek")
    public static boolean leek = false;
    // waypoints
    public static boolean waypointsShow = true;
    public static boolean waypointBeam = true;
    // kill effect style (0 lightning, 1 souls, 2 fireworks, 3 totem, 4 fire, 5 hearts, 6 ash, 7 ice, 8 black hole)
    public static int killStyle = 0;
    // weather (0 auto, 1 clear, 2 rain, 3 thunder, 4 snow)
    public static int weatherMode = 0;
    // ambience colour filter (0 off, 1 sunset, 2 night, 3 cold, 4 warm)
    public static int ambience = 0;
    // optimization
    public static boolean ecoParticles = false;
    public static boolean noShadows = false;
    public static boolean viewCap = false;
    public static boolean simCap = false;
    public static boolean lightTrajectory = false;
    public static boolean waypointRange = false;
    // game option values remembered while a limit is on (so they can be restored later)
    public static boolean savedShadows = true;
    public static int savedView = 12;
    public static int savedSim = 12;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("lunexhud_settings.properties");
    }

    private static boolean b(Properties p, String key, boolean def) {
        String v = p.getProperty(key);
        return v == null ? def : Boolean.parseBoolean(v.trim());
    }

    private static int i(Properties p, String key, int def) {
        try {
            String v = p.getProperty(key);
            return v == null ? def : Integer.parseInt(v.trim());
        } catch (Exception e) {
            return def;
        }
    }

    public static void load() {
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(f)) {
                p.load(in);
            }
            showPanel = b(p, "showPanel", showPanel);
            showEffects = b(p, "showEffects", showEffects);
            targetEsp = b(p, "targetEsp", targetEsp);
            fullbright = b(p, "fullbright", fullbright);
            noFire = b(p, "noFire", noFire);
            trajectory = b(p, "trajectory", trajectory);
            killEffect = b(p, "killEffect", killEffect);
            targetInfo = b(p, "targetInfo", targetInfo);
            armorHud = b(p, "armorHud", armorHud);
            hitParticles = b(p, "hitParticles", hitParticles);
            damageNumbers = b(p, "damageNumbers", damageNumbers);
            leek = b(p, "leek", leek);
            totemCounter = b(p, "totemCounter", totemCounter);
            friendIcons = b(p, "friendIcons", friendIcons);
            panelSize = Math.max(0, Math.min(i(p, "panelSize", panelSize), 1));
            waypointsShow = b(p, "waypointsShow", waypointsShow);
            waypointBeam = b(p, "waypointBeam", waypointBeam);
            killStyle = Math.max(0, Math.min(i(p, "killStyle", killStyle), 8));
            weatherMode = Math.max(0, Math.min(i(p, "weatherMode", weatherMode), 4));
            ambience = Math.max(0, Math.min(i(p, "ambience", ambience), 4));
            ecoParticles = b(p, "ecoParticles", ecoParticles);
            noShadows = b(p, "noShadows", noShadows);
            viewCap = b(p, "viewCap", viewCap);
            simCap = b(p, "simCap", simCap);
            lightTrajectory = b(p, "lightTrajectory", lightTrajectory);
            waypointRange = b(p, "waypointRange", waypointRange);
            savedShadows = b(p, "savedShadows", savedShadows);
            savedView = i(p, "savedView", savedView);
            savedSim = i(p, "savedSim", savedSim);
        } catch (Exception ignored) {
            // a broken file simply means default settings
        }
    }

    public static void save() {
        try {
            Properties p = new Properties();
            p.setProperty("showPanel", String.valueOf(showPanel));
            p.setProperty("showEffects", String.valueOf(showEffects));
            p.setProperty("targetEsp", String.valueOf(targetEsp));
            p.setProperty("fullbright", String.valueOf(fullbright));
            p.setProperty("noFire", String.valueOf(noFire));
            p.setProperty("trajectory", String.valueOf(trajectory));
            p.setProperty("killEffect", String.valueOf(killEffect));
            p.setProperty("targetInfo", String.valueOf(targetInfo));
            p.setProperty("armorHud", String.valueOf(armorHud));
            p.setProperty("hitParticles", String.valueOf(hitParticles));
            p.setProperty("damageNumbers", String.valueOf(damageNumbers));
            p.setProperty("leek", String.valueOf(leek));
            p.setProperty("totemCounter", String.valueOf(totemCounter));
            p.setProperty("friendIcons", String.valueOf(friendIcons));
            p.setProperty("panelSize", String.valueOf(panelSize));
            p.setProperty("waypointsShow", String.valueOf(waypointsShow));
            p.setProperty("waypointBeam", String.valueOf(waypointBeam));
            p.setProperty("killStyle", String.valueOf(killStyle));
            p.setProperty("weatherMode", String.valueOf(weatherMode));
            p.setProperty("ambience", String.valueOf(ambience));
            p.setProperty("ecoParticles", String.valueOf(ecoParticles));
            p.setProperty("noShadows", String.valueOf(noShadows));
            p.setProperty("viewCap", String.valueOf(viewCap));
            p.setProperty("simCap", String.valueOf(simCap));
            p.setProperty("lightTrajectory", String.valueOf(lightTrajectory));
            p.setProperty("waypointRange", String.valueOf(waypointRange));
            p.setProperty("savedShadows", String.valueOf(savedShadows));
            p.setProperty("savedView", String.valueOf(savedView));
            p.setProperty("savedSim", String.valueOf(savedSim));
            try (OutputStream out = Files.newOutputStream(file())) {
                p.store(out, "Lunex HUD settings");
            }
        } catch (Exception ignored) {
            // saving is best effort
        }
    }
}

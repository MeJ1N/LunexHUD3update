package dev.lunex.hud;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Friends list. A friend's Target ESP is drawn in green. Saved to config/lunexhud_friends.txt. */
public class LunexFriends {

    // lower-case nick -> nick as typed
    private static final Map<String, String> NAMES = new LinkedHashMap<>();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("lunexhud_friends.txt");
    }

    public static void load() {
        NAMES.clear();
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                String n = line.trim();
                if (!n.isEmpty()) NAMES.put(n.toLowerCase(Locale.ROOT), n);
            }
        } catch (Exception ignored) {
            // a broken file simply means no saved friends
        }
    }

    private static void save() {
        try {
            Files.write(file(), new ArrayList<>(NAMES.values()), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            // saving is best effort
        }
    }

    /** Adds the nick, or removes it if it is already a friend. Returns true if it is a friend now. */
    public static boolean toggle(String nick) {
        String key = nick.toLowerCase(Locale.ROOT);
        boolean now;
        if (NAMES.containsKey(key)) {
            NAMES.remove(key);
            now = false;
        } else {
            NAMES.put(key, nick);
            now = true;
        }
        save();
        return now;
    }

    public static boolean isFriend(Entity e) {
        if (!(e instanceof PlayerEntity)) return false;
        return NAMES.containsKey(e.getName().getString().toLowerCase(Locale.ROOT));
    }

    public static int count() {
        return NAMES.size();
    }

    public static List<String> list() {
        return new ArrayList<>(NAMES.values());
    }

    public static void clear() {
        NAMES.clear();
        save();
    }
}

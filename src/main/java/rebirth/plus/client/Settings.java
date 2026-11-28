package rebirth.plus.client;

import com.google.gson.*;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Reglages du telephone + reperes de la carte (sauves sur le PC du joueur). */
public final class Settings {
    public static boolean sounds = true, cosmetics = true, hud = true;
    public static int theme = 0, mapScale = 2, volume = 80, notifVolume = 70;
    public static int target = -1;
    public static final List<Waypoint> waypoints = new ArrayList<>();
    public static final int[] THEMES = {0xFF8B5CF6, 0xFF3B82F6, 0xFF10B981, 0xFFF43F5E, 0xFFF59E0B, 0xFF06B6D4};
    public static final String[] THEME_NAMES = {"Violet", "Bleu", "Vert", "Rose", "Or", "Cyan"};

    public record Waypoint(String name, int x, int y, int z, String dim, int color) {}

    private Settings() {}

    public static int accent() { return THEMES[Math.floorMod(theme, THEMES.length)]; }

    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("rebirthplus-phone.json"); }

    public static void load() {
        try {
            if (!Files.exists(file())) return;
            JsonObject o = JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8)).getAsJsonObject();
            sounds = !o.has("sounds") || o.get("sounds").getAsBoolean();
            cosmetics = !o.has("cosmetics") || o.get("cosmetics").getAsBoolean();
            hud = !o.has("hud") || o.get("hud").getAsBoolean();
            theme = o.has("theme") ? o.get("theme").getAsInt() : 0;
            mapScale = o.has("mapScale") ? o.get("mapScale").getAsInt() : 2;
            volume = o.has("volume") ? o.get("volume").getAsInt() : 80;
            notifVolume = o.has("notifVolume") ? o.get("notifVolume").getAsInt() : 70;
            target = o.has("target") ? o.get("target").getAsInt() : -1;
            waypoints.clear();
            if (o.has("waypoints")) for (JsonElement e : o.getAsJsonArray("waypoints")) {
                JsonObject w = e.getAsJsonObject();
                waypoints.add(new Waypoint(w.get("name").getAsString(), w.get("x").getAsInt(), w.get("y").getAsInt(), w.get("z").getAsInt(),
                        w.get("dim").getAsString(), w.get("color").getAsInt()));
            }
            if (target >= waypoints.size()) target = -1;
        } catch (Exception ignored) {}
    }

    /** volume des notifications (0 a 1) */
    public static float nv() { return sounds ? Math.max(0, Math.min(100, notifVolume)) / 100f : 0f; }

    public static void save() {
        JsonObject o = new JsonObject();
        o.addProperty("sounds", sounds); o.addProperty("cosmetics", cosmetics); o.addProperty("hud", hud);
        o.addProperty("theme", theme); o.addProperty("mapScale", mapScale); o.addProperty("volume", volume); o.addProperty("notifVolume", notifVolume); o.addProperty("target", target);
        JsonArray a = new JsonArray();
        for (Waypoint w : waypoints) {
            JsonObject j = new JsonObject();
            j.addProperty("name", w.name()); j.addProperty("x", w.x()); j.addProperty("y", w.y()); j.addProperty("z", w.z());
            j.addProperty("dim", w.dim()); j.addProperty("color", w.color());
            a.add(j);
        }
        o.add("waypoints", a);
        try { Files.writeString(file(), new GsonBuilder().setPrettyPrinting().create().toJson(o), StandardCharsets.UTF_8); } catch (IOException ignored) {}
    }
}

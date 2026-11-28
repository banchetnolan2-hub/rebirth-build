package rebirth.tech.client.games;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import rebirth.tech.Reg;

import java.nio.file.Files;
import java.nio.file.Path;

/** Sons retro des mini-jeux (coupables avec le bouton du jeu, reglage garde dans config/). */
public final class GameSounds {
    private static Boolean muted;

    private GameSounds() {}

    private static Path file() { return Minecraft.getInstance().gameDirectory.toPath().resolve("config/rebirthtech-jeux-muet.txt"); }

    public static boolean muted() {
        if (muted == null) muted = Files.exists(file());
        return muted;
    }

    public static void toggle() {
        muted = !muted();
        try {
            if (muted) { Files.createDirectories(file().getParent()); Files.writeString(file(), "1"); }
            else Files.deleteIfExists(file());
        } catch (Exception ignored) {}
    }

    public static void play(String name) { play(name, 1f); }

    public static void play(String name, float pitch) {
        if (muted()) return;
        var r = Reg.GAME_SOUNDS.get(name);
        if (r == null) return;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(r.get(), pitch, 0.35f));
    }
}

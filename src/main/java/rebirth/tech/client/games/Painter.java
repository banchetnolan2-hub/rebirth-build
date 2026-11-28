package rebirth.tech.client.games;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

/** Dessin sur la toile de jeu 160 x 100, a l'ecran (GuiPainter) ou sur une TV dans le monde (WorldPainter). */
public interface Painter {
    void rect(float x, float y, float w, float h, int argb);

    void text(String s, float x, float y, int argb, float scale);

    default Font font() { return Minecraft.getInstance().font; }

    /** largeur d'un texte en unites de la toile (hauteur d'une ligne = 4,5 x scale) */
    default float width(String s, float scale) { return font().width(s) * scale / 2f; }

    default void center(String s, float cx, float y, int argb, float scale) {
        text(s, cx - width(s, scale) / 2f, y, argb, scale);
    }

    default void frame(float x, float y, float w, float h, float t, int argb) {
        rect(x, y, w, t, argb); rect(x, y + h - t, w, t, argb); rect(x, y + t, t, h - 2 * t, argb); rect(x + w - t, y + t, t, h - 2 * t, argb);
    }

    /** disque plein approxime par des bandes */
    default void disc(float cx, float cy, float r, int argb) {
        int n = Math.max(3, (int) (r * 2));
        for (int i = 0; i < n; i++) {
            float y0 = -r + 2 * r * i / n, y1 = -r + 2 * r * (i + 1) / n, ym = (y0 + y1) / 2;
            float hw = (float) Math.sqrt(Math.max(0, r * r - ym * ym));
            rect(cx - hw, cy + y0, hw * 2, y1 - y0, argb);
        }
    }
}

package rebirth.plus.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

/** Ecran du repeteur Wi-Fi : etat, antenne reliee, appareils connectes, nom, marche/arret. */
public class RepeaterScreen extends Screen {
    private final CompoundTag t;
    private EditBox name;

    public RepeaterScreen(CompoundTag t) { super(Component.literal("Répéteur Wi-Fi")); this.t = t; }

    int px() { return width / 2 - 130; }
    int py() { return height / 2 - 95; }

    @Override
    protected void init() {
        int x = px(), y = py();
        name = new EditBox(font, x + 14, y + 40, 160, 16, Component.literal("Nom"));
        name.setMaxLength(24);
        name.setValue(t.getString("name"));
        addRenderableWidget(name);
        addRenderableWidget(Button.builder(Component.literal("Renommer"), b -> send(false)).bounds(x + 180, y + 38, 66, 20).build());
        boolean off = t.getBoolean("off");
        addRenderableWidget(Button.builder(Component.literal(off ? "Allumer le Wi-Fi" : "Éteindre le Wi-Fi"), b -> { t.putBoolean("off", !off); send(true); })
                .bounds(x + 14, y + 162, 120, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Fermer"), b -> onClose()).bounds(x + 180, y + 162, 66, 20).build());
    }

    private void send(boolean toggle) {
        CompoundTag a = new CompoundTag();
        a.putInt("x", t.getInt("x")); a.putInt("y", t.getInt("y")); a.putInt("z", t.getInt("z"));
        a.putString("name", name.getValue());
        if (toggle) a.putBoolean("off", t.getBoolean("off"));
        ClientHooks.action("rep_set", a);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = px(), y = py(), w = 260, h = 190;
        Draw.round(g, x, y, w, h, 12, 0xF0111827);
        Draw.round(g, x, y, w, 28, 12, 0xFF0EA5E9);
        g.fill(x, y + 18, x + w, y + 28, 0xFF0EA5E9);
        Draw.text(g, font, "📶 Répéteur Wi-Fi", x + 12, y + 9, 0xFFFFFFFF, 1.1f, true);
        Draw.text(g, font, "Nom du réseau", x + 14, y + 31, 0xFF94A3B8, 0.7f, false);
        boolean off = t.getBoolean("off"), linked = t.getBoolean("linked");
        int sy = y + 66;
        int col = off ? 0xFF64748B : linked ? 0xFF22C55E : 0xFFEF4444;
        Draw.round(g, x + 14, sy, w - 28, 22, 6, 0xFF1F2937);
        Draw.round(g, x + 20, sy + 7, 8, 8, 4, col);
        String st = off ? "Éteint" : linked ? "En marche — Wi-Fi disponible sur 20 blocs" : "Pas d'antenne à moins de 500 blocs";
        Draw.text(g, font, st, x + 34, sy + 7, 0xFFFFFFFF, 0.8f, false);
        sy += 28;
        String ant = t.contains("ad") ? "Antenne la plus proche : " + t.getInt("ad") + " blocs (" + t.getInt("ax") + " " + t.getInt("az") + ")" : "Aucune antenne posée par un admin";
        Draw.text(g, font, ant, x + 14, sy, linked ? 0xFFE2E8F0 : 0xFFFCA5A5, 0.75f, false);
        sy += 14;
        var dev = t.getList("dev", Tag.TAG_STRING);
        Draw.text(g, font, "Appareils connectés (" + dev.size() + ") :", x + 14, sy, 0xFF94A3B8, 0.75f, false);
        sy += 11;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < dev.size(); i++) sb.append(i > 0 ? ", " : "").append(dev.getString(i));
        Draw.wrap(g, font, dev.isEmpty() ? "personne à portée" : sb.toString(), x + 14, sy, w - 28, 0xFFE2E8F0, 3);
        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}

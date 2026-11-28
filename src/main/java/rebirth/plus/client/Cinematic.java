package rebirth.plus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;

/**
 * v7 : cinematique de bienvenue (premiere connexion). La camera survole le spawn autour du joueur
 * pendant que des textes presentent REBIRTH. Echap pour passer.
 */
public final class Cinematic extends Screen {
    static final long DURATION = 24_000;
    static final String[][] CARDS = {
            {"BIENVENUE SUR", "REBIRTH"},
            {"Le dernier serveur", "de la bande"},
            {"13 îles d'events", "Course, arène, labyrinthe, boss…"},
            {"REBIRTH TECH", "Machines · Énergie · Recherche"},
            {"Ton téléphone", "Banque, carte, boutique, messages…"},
            {"Pour commencer", "Ouvre l'appli Objectifs : les quêtes du tutoriel t'attendent"}};

    private final long start = System.currentTimeMillis();
    private ArmorStand cam;
    private double cx, cy, cz;
    private boolean hidGui;

    private Cinematic() { super(Component.literal("REBIRTH")); }

    public static void start() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> { if (mc.player != null && mc.level != null) mc.setScreen(new Cinematic()); });
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        if (cam == null && mc.player != null && mc.level != null) {
            cx = mc.player.getX(); cy = mc.player.getY(); cz = mc.player.getZ();
            cam = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
            cam.setInvisible(true);
            cam.setNoGravity(true);
            place(0);
            mc.setCameraEntity(cam);
            hidGui = mc.options.hideGui;
            mc.options.hideGui = true;
        }
    }

    private void place(float t) {
        double a = Math.toRadians(-40 + t * 220), r = 46 - t * 14, h = 26 - t * 12;
        double x = cx + Math.cos(a) * r, z = cz + Math.sin(a) * r, y = cy + h;
        double dx = cx - x, dy = cy + 2 - y, dz = cz - z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        cam.setPos(x, y, z);
        cam.xo = x; cam.yo = y; cam.zo = z;
        cam.xOld = x; cam.yOld = y; cam.zOld = z;
        cam.setYRot(yaw); cam.yRotO = yaw; cam.setYHeadRot(yaw); cam.yHeadRotO = yaw;
        cam.setXRot(pitch); cam.xRotO = pitch;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g) {}

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long el = System.currentTimeMillis() - start;
        if (el >= DURATION || cam == null) { onClose(); return; }
        float t = el / (float) DURATION;
        place(t);
        int bar = height / 9;
        g.fill(0, 0, width, bar, 0xFF000000);
        g.fill(0, height - bar, width, height, 0xFF000000);
        float per = DURATION / (float) CARDS.length;
        int i = Math.min(CARDS.length - 1, (int) (el / per));
        float local = (el - i * per) / per;
        float a = local < 0.15f ? local / 0.15f : local > 0.85f ? (1 - local) / 0.15f : 1f;
        int alpha = Math.max(4, Math.min(255, (int) (a * 255)));
        String big = CARDS[i][0], small = CARDS[i][1];
        float bs = i == 0 ? 2.4f : 2.0f;
        Draw.centered(g, font, i == 0 ? small : big, width / 2, height / 2 - 26, (alpha << 24) | 0xFFFFFF, i == 0 ? 3.2f : bs, true);
        Draw.centered(g, font, i == 0 ? big : small, width / 2, height / 2 + (i == 0 ? -46 : 4), (alpha << 24) | (i == 0 ? 0xC69BFF : 0xFFD34D), i == 0 ? 1.2f : 1.0f, true);
        Draw.centered(g, font, "Échap pour passer", width / 2, height - bar / 2 - 4, 0x88FFFFFF, 0.7f, false);
        g.fill(0, height - bar - 2, (int) (width * t), height - bar, 0xFFC69BFF);
    }

    @Override
    public void onClose() {
        Minecraft mc = Minecraft.getInstance();
        if (cam != null) { mc.setCameraEntity(mc.player); mc.options.hideGui = hidGui; cam = null; }
        super.onClose();
    }

    @Override
    public void removed() {
        Minecraft mc = Minecraft.getInstance();
        if (cam != null) { mc.setCameraEntity(mc.player); mc.options.hideGui = hidGui; cam = null; }
    }
}

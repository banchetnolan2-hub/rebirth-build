package rebirth.plus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import rebirth.plus.RebirthPlus;
import rebirth.plus.Wild;

/**
 * Mini-jeu de la peche : maintiens clic gauche (ou Espace) pour mouliner. Garde la tension dans la zone verte
 * pour remonter le poisson. Trop de tension = le fil casse ; plus de tension du tout = il s'echappe.
 */
public class FishScreen extends Screen {
    private final String token;
    private final Wild.Fish fish;
    private final int size, tier;
    private float tension = 40, progress = 20, pull = 0, pullTarget = 0, fishX = 0.5f;
    private int ticks = 0, slack = 0;
    private boolean reeling = false, done = false, won = false;
    private int doneTicks = 0;
    private float zoneLo, zoneHi;

    public static void open(CompoundTag t) {
        Wild.Fish f = Wild.FISH.get(t.getString("fish"));
        if (f == null) return;
        Minecraft.getInstance().setScreen(new FishScreen(t.getString("token"), f, t.getInt("size"), t.getInt("tier"), t.contains("zone") ? t.getFloat("zone") : 1f));
    }

    private FishScreen(String token, Wild.Fish fish, int size, int tier, float zone) {
        super(Component.literal("Pêche"));
        this.token = token; this.fish = fish; this.size = size; this.tier = tier;
        float width = (44 - fish.rarity() * 5 + tier * 5) * zone;
        float mid = 52;
        zoneLo = mid - width / 2; zoneHi = mid + width / 2;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void tick() {
        if (done) { if (++doneTicks > 30) onClose(); return; }
        ticks++;
        // le poisson tire par a-coups, plus fort s'il est rare
        float strength = 0.9f + fish.rarity() * 0.45f;
        if (ticks % (14 - Math.min(10, fish.rarity() * 2)) == 0) pullTarget = (float) (Math.random() * strength * 2.2);
        pull += (pullTarget - pull) * 0.25f;
        fishX = 0.5f + 0.4f * (float) Math.sin(ticks / (9.0 - fish.rarity()));
        float reel = 2.6f - tier * 0.25f;
        if (reeling) tension += reel + pull * 0.9f;
        else tension -= 2.4f - pull * 0.4f;
        tension = Math.max(0, tension);
        boolean in = tension >= zoneLo && tension <= zoneHi;
        progress += in ? 1.05f + tier * 0.2f : -0.7f;
        progress = Math.max(0, Math.min(100, progress));
        slack = tension <= 1 ? slack + 1 : 0;
        if (tension >= 100) finish(false, "Le fil a cassé !");
        else if (slack > 60 || (progress <= 0 && ticks > 60)) finish(false, "Il s'est échappé…");
        else if (progress >= 100) finish(true, null);
        if (ticks % 6 == 0 && reeling)
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.FISHING_BOBBER_RETRIEVE, 1.4f + tension / 200f, 0.25f));
    }

    private String msg;

    private void finish(boolean ok, String m) {
        done = true; won = ok; msg = m;
        CompoundTag t = new CompoundTag();
        t.putString("token", token); t.putBoolean("ok", ok);
        ClientHooks.action("fish_result", t);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ok ? SoundEvents.PLAYER_LEVELUP : SoundEvents.ITEM_BREAK, ok ? 1.6f : 0.9f, 0.6f));
    }

    @Override
    public boolean mouseClicked(double x, double y, int b) { if (b == 0) reeling = true; return true; }

    @Override
    public boolean mouseReleased(double x, double y, int b) { if (b == 0) reeling = false; return true; }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 32) { reeling = true; return true; }
        if (key == 256) { if (!done) finish(false, "Tu as lâché la canne"); else onClose(); return true; }
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) { if (key == 32) reeling = false; return true; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        int w = 220, h = 150, x = width / 2 - w / 2, y = height / 2 - h / 2;
        int col = Wild.RARITY_COLOR[fish.rarity()];
        Draw.round(g, x - 2, y - 2, w + 4, h + 4, 12, Draw.alpha(col, 0.6f));
        Draw.roundGradient(g, x, y, w, h, 10, 0xF00C2A44, 0xF0061424);
        g.drawCenteredString(font, done ? (won ? "ATTRAPÉ !" : "RATÉ") : "ÇA MORD !", x + w / 2, y + 8, done ? (won ? 0xFF4ADE80 : 0xFFFF5A6E) : 0xFFFFFFFF);
        String who = done && won ? fish.name() + " • " + rebirth.plus.server.Fishing.size(size) : Wild.RARITY[fish.rarity()] + " • ???";
        Draw.centered(g, font, who, x + w / 2, y + 20, col, 0.85f, false);
        // eau + poisson
        int wx = x + 14, wy = y + 36, ww = w - 60, wh = 70;
        g.fillGradient(wx, wy, wx + ww, wy + wh, 0xFF0E4A7A, 0xFF08243E);
        for (int i = 0; i < 6; i++) {
            int yy = wy + 8 + i * 11, off = (ticks * 2 + i * 17) % 30;
            for (int xx = wx - 30 + off; xx < wx + ww; xx += 30) g.fill(Math.max(wx, xx), yy, Math.min(wx + ww, xx + 12), yy + 1, 0x2238BDF8);
        }
        ItemStack st = new ItemStack(BuiltInRegistries.ITEM.get(RebirthPlus.rl("fish_" + fish.id())));
        int fx = wx + (int) (fishX * (ww - 24)), fy = wy + wh - 28 - (int) (progress / 100f * (wh - 34));
        g.pose().pushPose();
        g.pose().translate(fx, fy, 0);
        g.pose().scale(1.4f, 1.4f, 1);
        if (done && won || !done) g.renderItem(st, 0, 0);
        g.pose().popPose();
        // fil
        int lineX = wx + ww / 2;
        int lc = tension > zoneHi ? 0xFFFF5A6E : tension < zoneLo ? 0xFFFFD34D : 0xFFFFFFFF;
        for (int yy = wy; yy < fy + 8; yy += 2) {
            float t = (yy - wy) / (float) Math.max(1, fy + 8 - wy);
            int lx = (int) (lineX + (fx + 10 - lineX) * t);
            g.fill(lx, yy, lx + 1, yy + 1, lc);
        }
        // barre de tension
        int bx = x + w - 38, by = wy, bh = wh;
        g.fill(bx, by, bx + 12, by + bh, 0xFF1A1F2C);
        int zl = by + bh - (int) (zoneHi / 100f * bh), zh = by + bh - (int) (zoneLo / 100f * bh);
        g.fill(bx, zl, bx + 12, zh, 0xAA22C55E);
        g.fill(bx, by, bx + 12, by + (int) (0.06f * bh), 0xAAEF4444);
        int ty = by + bh - (int) (Math.min(100, tension) / 100f * bh);
        g.fill(bx - 3, ty - 1, bx + 15, ty + 2, 0xFFFFFFFF);
        Draw.text(g, font, "TENSION", bx - 6, by + bh + 3, 0xFF9FB4C8, 0.6f, false);
        // progression
        int px = x + w - 18;
        g.fill(px, by, px + 6, by + bh, 0xFF1A1F2C);
        g.fill(px, by + bh - (int) (progress / 100f * bh), px + 6, by + bh, col | 0xFF000000);
        // aide
        String help = done ? (won ? "Ajouté à ton inventaire !" : msg) : reeling ? "Tu mouLines… garde la barre dans le vert" : "Maintiens clic gauche ou ESPACE pour mouliner";
        Draw.centered(g, font, help.replace("mouLines", "moulines"), x + w / 2, y + h - 22, 0xFFD0E4F4, 0.8f, false);
        Draw.centered(g, font, "Canne : " + (tier == 2 ? "carbone" : tier == 1 ? "fer" : "bois"), x + w / 2, y + h - 11, 0xFF6E8AA4, 0.7f, false);
    }
}

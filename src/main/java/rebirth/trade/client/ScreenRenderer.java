package rebirth.trade.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import rebirth.trade.block.ScreenBE;
import rebirth.trade.block.ScreenBlock;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Dessine un ecran geant dans le monde, en direct : seul le bloc maitre (en bas a gauche) dessine tout le rectangle.
 * Les donnees viennent du « feed » envoye a tout le monde toutes les 10 s.
 */
public class ScreenRenderer implements BlockEntityRenderer<ScreenBE> {
    /** pixels par bloc */
    static final int PX = 64;
    static final int LIGHT = 0xF000F0;
    public static final int[] ACCENTS = {0xFF3B82F6, 0xFF22C55E, 0xFFFACC15, 0xFFA78BFA, 0xFFEF4444, 0xFF14B8A6, 0xFFF97316, 0xFFEC4899};
    static final int UP = 0xFF22C55E, DOWN = 0xFFEF4444, TXT = 0xFFE8ECF6, DIM = 0xFF8A93AB;

    private final Font font;

    public ScreenRenderer(BlockEntityRendererProvider.Context ctx) { this.font = ctx.getFont(); }

    @Override
    public boolean shouldRenderOffScreen(ScreenBE be) { return true; }

    @Override
    public int getViewDistance() { return 96; }

    @Override
    public void render(ScreenBE be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        var level = be.getLevel();
        if (level == null) return;
        BlockPos pos = be.getBlockPos();
        if (!ScreenBlock.master(level, pos).equals(pos)) return;
        BlockState st = be.getBlockState();
        if (!(st.getBlock() instanceof ScreenBlock)) return;
        Direction f = st.getValue(ScreenBlock.FACING);
        int[] sz = ScreenBlock.size(level, pos);
        int W = sz[0] * PX, H = sz[1] * PX;
        ps.pushPose();
        ps.translate(0.5, 0.5, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-f.toYRot()));
        ps.translate(-0.5, -0.5 + sz[1], -0.5 + 2 / 16f + 0.004);
        ps.scale(1f / PX, -1f / PX, 1f / PX);
        Ctx c = new Ctx(ps.last().pose(), buf);
        draw(c, be.cfg, W, H, level.getGameTime() + pt);
        ps.popPose();
    }

    // ------------------------------------------------------------------ outils de dessin
    record Ctx(Matrix4f m, MultiBufferSource buf) {}

    static void rect(Ctx c, float x0, float y0, float x1, float y1, int argb, float z) {
        VertexConsumer v = c.buf.getBuffer(RenderType.textBackground());
        int a = argb >>> 24, r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        // les deux faces, pour ne jamais disparaitre (l'echelle negative inverse le sens)
        v.vertex(c.m, x0, y0, z).color(r, g, b, a).uv2(LIGHT).endVertex();
        v.vertex(c.m, x0, y1, z).color(r, g, b, a).uv2(LIGHT).endVertex();
        v.vertex(c.m, x1, y1, z).color(r, g, b, a).uv2(LIGHT).endVertex();
        v.vertex(c.m, x1, y0, z).color(r, g, b, a).uv2(LIGHT).endVertex();
        v.vertex(c.m, x0, y0, z).color(r, g, b, a).uv2(LIGHT).endVertex();
        v.vertex(c.m, x1, y0, z).color(r, g, b, a).uv2(LIGHT).endVertex();
        v.vertex(c.m, x1, y1, z).color(r, g, b, a).uv2(LIGHT).endVertex();
        v.vertex(c.m, x0, y1, z).color(r, g, b, a).uv2(LIGHT).endVertex();
    }

    void text(Ctx c, String s, float x, float y, int color, float scale) {
        Matrix4f m = new Matrix4f(c.m).translate(x, y, 0.6f).scale(scale, scale, 1);
        font.drawInBatch(s, 0, 0, color, false, m, c.buf, Font.DisplayMode.POLYGON_OFFSET, 0, LIGHT);
    }

    float width(String s, float scale) { return font.width(s) * scale; }

    String cut(String s, float maxW, float scale) {
        if (width(s, scale) <= maxW) return s;
        while (s.length() > 1 && width(s + "…", scale) > maxW) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    static void seg(Ctx c, float x0, float y0, float x1, float y1, float th, int col) {
        float dx = x1 - x0, dy = y1 - y0, len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1e-3) return;
        float nx = -dy / len * th / 2, ny = dx / len * th / 2;
        VertexConsumer v = c.buf.getBuffer(RenderType.textBackground());
        int a = col >>> 24, r = col >> 16 & 255, g = col >> 8 & 255, b = col & 255;
        float z = 0.4f;
        v.vertex(c.m, x0 + nx, y0 + ny, z).color(r, g, b, a).uv2(LIGHT).endVertex();
        v.vertex(c.m, x1 + nx, y1 + ny, z).color(r, g, b, a).uv2(LIGHT).endVertex();
        v.vertex(c.m, x1 - nx, y1 - ny, z).color(r, g, b, a).uv2(LIGHT).endVertex();
        v.vertex(c.m, x0 - nx, y0 - ny, z).color(r, g, b, a).uv2(LIGHT).endVertex();
        v.vertex(c.m, x0 + nx, y0 + ny, z).color(r, g, b, a).uv2(LIGHT).endVertex();
        v.vertex(c.m, x0 - nx, y0 - ny, z).color(r, g, b, a).uv2(LIGHT).endVertex();
        v.vertex(c.m, x1 - nx, y1 - ny, z).color(r, g, b, a).uv2(LIGHT).endVertex();
        v.vertex(c.m, x1 + nx, y1 + ny, z).color(r, g, b, a).uv2(LIGHT).endVertex();
    }

    // ------------------------------------------------------------------ mise en page
    void draw(Ctx c, CompoundTag cfg, int W, int H, float time) {
        int acc = ACCENTS[Math.floorMod(cfg.getInt("acc"), ACCENTS.length)];
        float ts = Math.max(1, Math.min(4, cfg.getInt("size")));
        rect(c, 0, 0, W, H, 0xFF05070D, 0.1f);
        rect(c, 0, 0, W, 1.5f, acc, 0.2f);
        ListTag pages = cfg.getList("pages", Tag.TAG_COMPOUND);
        if (pages.isEmpty()) return;
        int dur = Math.max(3, cfg.getInt("dur"));
        int page = (int) (time / 20 / dur) % pages.size();
        CompoundTag pg = pages.getCompound(page);
        boolean bar = cfg.getBoolean("bar");
        float barH = bar ? 12 * ts : 0;
        float x0 = 3, y0 = 4, w = W - 6, h = H - 7 - barH;
        int lay = pg.getInt("lay");
        ListTag z = pg.getList("z", Tag.TAG_COMPOUND);
        if (lay == 2 && W >= H) {
            zone(c, z, 0, x0, y0, w / 2 - 2, h, acc, ts, time);
            zone(c, z, 1, x0 + w / 2 + 2, y0, w / 2 - 2, h, acc, ts, time);
        } else if (lay == 2) {
            zone(c, z, 0, x0, y0, w, h / 2 - 2, acc, ts, time);
            zone(c, z, 1, x0, y0 + h / 2 + 2, w, h / 2 - 2, acc, ts, time);
        } else if (lay == 4) {
            zone(c, z, 0, x0, y0, w / 2 - 2, h / 2 - 2, acc, ts, time);
            zone(c, z, 1, x0 + w / 2 + 2, y0, w / 2 - 2, h / 2 - 2, acc, ts, time);
            zone(c, z, 2, x0, y0 + h / 2 + 2, w / 2 - 2, h / 2 - 2, acc, ts, time);
            zone(c, z, 3, x0 + w / 2 + 2, y0 + h / 2 + 2, w / 2 - 2, h / 2 - 2, acc, ts, time);
        } else zone(c, z, 0, x0, y0, w, h, acc, ts, time);
        if (bar) ticker(c, 0, H - barH, W, barH, ts, time, cfg.getInt("spd"));
        // indicateur de page
        if (pages.size() > 1) for (int i = 0; i < pages.size(); i++) rect(c, W - 4 - (pages.size() - i) * 5, 2.5f, W - 1 - (pages.size() - i) * 5, 3.5f, i == page ? acc : 0xFF3A4152, 0.3f);
    }

    void zone(Ctx c, ListTag z, int i, float x, float y, float w, float h, int acc, float ts, float time) {
        if (i >= z.size()) return;
        CompoundTag zn = z.getCompound(i);
        rect(c, x, y, x + w, y + h, 0xFF0D1222, 0.15f);
        CompoundTag feed = TradeClient.feed;
        switch (zn.getString("w")) {
            case "chart" -> chart(c, feed, zn.getString("a"), zn.getString("tf"), x, y, w, h, acc, ts);
            case "grid" -> grid(c, feed, x, y, w, h, ts);
            case "movers" -> movers(c, feed, x, y, w, h, acc, ts);
            case "news" -> news(c, feed, x, y, w, h, acc, ts);
            case "rank" -> rank(c, feed, x, y, w, h, acc, ts);
            case "clock" -> clock(c, x, y, w, h, acc, ts);
            case "text" -> bigText(c, zn.getString("txt"), x, y, w, h, acc);
            case "ticker" -> { float th = Math.min(h, 48 * ts); ticker(c, x, y + (h - th) / 2, w, th, ts, time, 1); }
            default -> {}
        }
    }

    static CompoundTag asset(CompoundTag feed, String id) {
        for (Tag t : feed.getList("assets", Tag.TAG_COMPOUND)) if (((CompoundTag) t).getString("id").equals(id)) return (CompoundTag) t;
        return null;
    }

    void title(Ctx c, String s, float x, float y, int acc, float ts) {
        rect(c, x, y, x + 1.5f, y + 9 * ts, acc, 0.2f);
        text(c, s, x + 4, y + ts, TXT, ts);
    }

    void chart(Ctx c, CompoundTag feed, String id, String tf, float x, float y, float w, float h, int acc, float ts) {
        CompoundTag a = asset(feed, id);
        if (a == null) { text(c, "En attente des cours…", x + 4, y + 4, DIM, ts); return; }
        double ch = a.getDouble("ch");
        title(c, id + "  " + a.getString("n"), x + 3, y + 3, acc, ts);
        String p = money(a.getDouble("p"));
        float big = ts * 2;
        text(c, p, x + 6, y + 14 * ts, TXT, big);
        text(c, pct(ch) + " 24 h", x + 10 + width(p, big), y + 14 * ts + 5 * ts, ch >= 0 ? UP : DOWN, ts);
        int[] sp = a.getIntArray(tf.equals("h") ? "sh" : "sp");
        float gx = x + 4, gy = y + 34 * ts, gw = w - 8, gh = h - 34 * ts - 4;
        if (sp.length < 2 || gh < 8) return;
        float mn = Float.MAX_VALUE, mx = -Float.MAX_VALUE;
        for (int v : sp) { float fv = Float.intBitsToFloat(v); mn = Math.min(mn, fv); mx = Math.max(mx, fv); }
        float r = Math.max(1e-6f, mx - mn);
        int col = Float.intBitsToFloat(sp[sp.length - 1]) >= Float.intBitsToFloat(sp[0]) ? UP : DOWN;
        for (int k = 0; k <= 3; k++) rect(c, gx, gy + gh * k / 3, gx + gw, gy + gh * k / 3 + 0.3f, 0x30FFFFFF, 0.2f);
        float px = -1, py = -1;
        for (int i = 0; i < sp.length; i++) {
            float xx = gx + gw * i / (sp.length - 1), yy = gy + gh - (Float.intBitsToFloat(sp[i]) - mn) / r * gh;
            rect(c, xx, yy, xx + gw / sp.length + 0.2f, gy + gh, (col & 0x00FFFFFF) | 0x28000000, 0.18f);
            if (px >= 0) seg(c, px, py, xx, yy, 1.2f, col);
            px = xx; py = yy;
        }
        text(c, tf.equals("h") ? "48 h" : "60 min", gx + gw - width("60 min", ts * 0.7f), gy + 1, DIM, ts * 0.7f);
    }

    void grid(Ctx c, CompoundTag feed, float x, float y, float w, float h, float ts) {
        ListTag as = feed.getList("assets", Tag.TAG_COMPOUND);
        if (as.isEmpty()) { text(c, "En attente des cours…", x + 4, y + 4, DIM, ts); return; }
        int n = as.size();
        int cols = Math.max(1, (int) Math.round(Math.sqrt(n * w / Math.max(1, h))));
        int rows = (n + cols - 1) / cols;
        float cw = w / cols, chh = h / rows;
        float s = Math.min(ts, Math.max(0.4f, chh / 30));
        for (int i = 0; i < n; i++) {
            CompoundTag a = as.getCompound(i);
            float cx = x + (i % cols) * cw, cy = y + (i / cols) * chh;
            double ch = a.getDouble("ch");
            rect(c, cx + 1, cy + 1, cx + cw - 1, cy + chh - 1, ch >= 0 ? 0xFF0F2A1C : 0xFF2A0F12, 0.17f);
            text(c, a.getString("id"), cx + 3, cy + 3, a.getString("k").equals("crypto") ? 0xFFC4B5FD : 0xFF93C5FD, s);
            text(c, money(a.getDouble("p")), cx + 3, cy + 3 + 10 * s, TXT, s);
            text(c, pct(ch), cx + 3, cy + 3 + 20 * s, ch >= 0 ? UP : DOWN, s);
        }
    }

    void movers(Ctx c, CompoundTag feed, float x, float y, float w, float h, int acc, float ts) {
        List<CompoundTag> l = new ArrayList<>();
        for (Tag t : feed.getList("assets", Tag.TAG_COMPOUND)) l.add((CompoundTag) t);
        l.sort(Comparator.comparingDouble(a -> -a.getDouble("ch")));
        title(c, "HAUSSES ET BAISSES", x + 3, y + 3, acc, ts);
        float row = 11 * ts;
        int n = (int) Math.max(1, (h - 16 * ts) / row / 2);
        float yy = y + 16 * ts;
        for (int i = 0; i < Math.min(n, l.size()); i++, yy += row) line(c, l.get(i), x + 4, yy, w - 8, ts, "▲");
        for (int i = 0; i < Math.min(n, l.size()); i++, yy += row) line(c, l.get(l.size() - 1 - i), x + 4, yy, w - 8, ts, "▼");
    }

    void line(Ctx c, CompoundTag a, float x, float y, float w, float ts, String arrow) {
        double ch = a.getDouble("ch");
        text(c, arrow + " " + a.getString("id"), x, y, ch >= 0 ? UP : DOWN, ts);
        String p = money(a.getDouble("p")), pc = pct(ch);
        text(c, p, x + w * 0.45f, y, TXT, ts);
        text(c, pc, x + w - width(pc, ts), y, ch >= 0 ? UP : DOWN, ts);
    }

    void news(Ctx c, CompoundTag feed, float x, float y, float w, float h, int acc, float ts) {
        title(c, "ACTUALITÉS", x + 3, y + 3, acc, ts);
        float yy = y + 16 * ts;
        for (Tag t : feed.getList("news", Tag.TAG_COMPOUND)) {
            if (yy + 20 * ts > y + h) break;
            CompoundTag n = (CompoundTag) t;
            double p = n.getDouble("pct");
            text(c, n.getString("a") + "  " + pct(p), x + 5, yy, p >= 0 ? UP : DOWN, ts);
            text(c, cut(n.getString("txt"), w - 10, ts * 0.8f), x + 5, yy + 9 * ts, TXT, ts * 0.8f);
            yy += 21 * ts;
        }
    }

    void rank(Ctx c, CompoundTag feed, float x, float y, float w, float h, int acc, float ts) {
        title(c, "TRADERS DE LA SEMAINE", x + 3, y + 3, acc, ts);
        float yy = y + 16 * ts;
        int i = 0;
        for (Tag t : feed.getList("lbWeek", Tag.TAG_COMPOUND)) {
            if (yy + 10 * ts > y + h) break;
            CompoundTag e = (CompoundTag) t;
            double v = e.getDouble("v");
            text(c, (++i) + ". " + e.getString("n"), x + 5, yy, i == 1 ? 0xFFFACC15 : TXT, ts);
            String vs = (v >= 0 ? "+" : "") + money(v) + " RD";
            text(c, vs, x + w - 5 - width(vs, ts), yy, v >= 0 ? UP : DOWN, ts);
            yy += 11 * ts;
        }
        if (i == 0) text(c, "Personne n'a encore tradé cette semaine.", x + 5, yy, DIM, ts * 0.8f);
    }

    void clock(Ctx c, float x, float y, float w, float h, int acc, float ts) {
        LocalTime t = LocalTime.now();
        String s = String.format("%02d:%02d", t.getHour(), t.getMinute());
        float sc = Math.min(h / 12f, w / Math.max(1, font.width(s)) * 0.8f);
        text(c, s, x + w / 2 - width(s, sc) / 2, y + h / 2 - 5 * sc, TXT, sc);
        String sub = "BOURSE OUVERTE";
        float ss = Math.max(0.5f, sc / 4);
        text(c, sub, x + w / 2 - width(sub, ss) / 2, y + h / 2 + 5 * sc, acc, ss);
    }

    void bigText(Ctx c, String s, float x, float y, float w, float h, int acc) {
        if (s.isEmpty()) return;
        float sc = Math.min(h / 12f, w / Math.max(1, font.width(s)) * 0.9f);
        text(c, s, x + w / 2 - width(s, sc) / 2, y + h / 2 - 4.5f * sc, acc, sc);
    }

    void ticker(Ctx c, float x, float y, float w, float h, float ts, float time, int spd) {
        rect(c, x, y, x + w, y + h, 0xFF0A0F1C, 0.12f);
        CompoundTag feed = TradeClient.feed;
        ListTag as = feed.getList("assets", Tag.TAG_COMPOUND);
        if (as.isEmpty()) return;
        float s = h / 12f;
        List<String[]> parts = new ArrayList<>();
        float total = 0;
        for (Tag t : as) {
            CompoundTag a = (CompoundTag) t;
            String[] p = {a.getString("id") + " " + money(a.getDouble("p")) + " ", pct(a.getDouble("ch")) + "     ", a.getDouble("ch") >= 0 ? "1" : "0"};
            parts.add(p);
            total += width(p[0] + p[1], s);
        }
        float speed = (spd <= 0 ? 0.6f : spd == 1 ? 1.2f : 2.4f) * s;
        float off = (time * speed) % total;
        float xx = x - off;
        for (int rep = 0; rep < 3 && xx < x + w; rep++) {
            for (String[] p : parts) {
                float pw0 = width(p[0], s), pw1 = width(p[1], s);
                // on n'affiche que les morceaux entierement dans l'ecran (pas de debordement)
                if (xx >= x && xx + pw0 <= x + w) text(c, p[0], xx, y + 2 * s, TXT, s);
                if (xx + pw0 >= x && xx + pw0 + width(p[1].trim(), s) <= x + w) text(c, p[1], xx + pw0, y + 2 * s, p[2].equals("1") ? UP : DOWN, s);
                xx += pw0 + pw1;
                if (xx > x + w) break;
            }
        }
    }

    // ------------------------------------------------------------------ format
    static String money(double v) {
        String f = Math.abs(v) >= 1000 ? "%,.0f" : Math.abs(v) >= 10 ? "%,.2f" : "%,.3f";
        return String.format(Locale.FRANCE, f, v).replace(' ', ' ').replace(' ', ' ');
    }

    static String pct(double v) { return (v >= 0 ? "+" : "") + String.format(Locale.FRANCE, "%.2f", v) + " %"; }
}

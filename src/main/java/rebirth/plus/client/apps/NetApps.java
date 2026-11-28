package rebirth.plus.client.apps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import rebirth.plus.client.ClientHooks;
import rebirth.plus.client.ClientState;
import rebirth.plus.client.Draw;

import java.util.ArrayList;
import java.util.List;

/** Appli Reseau (joueurs : etat du reseau, commandes d'antenne et cagnotte) et appli Antennes (admin). */
final class NetApps {
    private NetApps() {}

    static String px = "", pz = "", msg = "";

    private static List<CompoundTag> orders() {
        List<CompoundTag> l = new ArrayList<>();
        for (Tag t : ClientState.netorders.getList("orders", Tag.TAG_COMPOUND)) l.add((CompoundTag) t);
        return l;
    }

    private static String state(String st) {
        return switch (st) {
            case "open" -> "Cagnotte en cours";
            case "funded" -> "Financée : en attente de l'admin";
            case "done" -> "Installée ✔";
            case "refused" -> "Refusée (remboursée)";
            default -> st;
        };
    }

    private static int stateColor(String st) {
        return switch (st) {
            case "open" -> 0xFF38BDF8;
            case "funded" -> 0xFFF59E0B;
            case "done" -> 0xFF4ADE80;
            default -> 0xFFF87171;
        };
    }

    // ================================================================== joueurs
    static void player(AppView v, GuiGraphics g) {
        int top = v.cy, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        CompoundTag n = ClientState.net;
        int net = ClientState.net(), phone = n.getInt("phone");
        Draw.roundGradient(g, v.cx, y, v.cw, 40, 9, net == 5 ? 0xFF7C3AED : net == 4 ? 0xFF0EA5E9 : 0xFF6B7280, 0xFF111827);
        g.drawString(v.font, net == 0 ? "✖ Pas de réseau" : "📶 " + net + "G • " + n.getInt("bars") + " barre" + (n.getInt("bars") > 1 ? "s" : ""), v.cx + 8, y + 6, 0xFFFFFFFF, true);
        Draw.text(g, v.font, "Ton téléphone : " + (phone == 5 ? "5G (antenne à 1000 blocs)" : phone == 4 ? "4G (antenne à 100 blocs)" : "aucun"), v.cx + 8, y + 19, 0xDDFFFFFF, 0.7f, false);
        Draw.text(g, v.font, "Wi-Fi ici : " + (n.getBoolean("wifi") ? "oui" : "non") + " • " + ClientState.netinfra.getList("antennas", Tag.TAG_COMPOUND).size() + " antenne(s)", v.cx + 8, y + 29, 0xDDFFFFFF, 0.7f, false);
        y += 46;

        y = v.section(g, v.cx, y, "Commander une antenne");
        boolean narrow = !v.wide;
        Draw.round(g, v.cx, y, v.cw, narrow ? 92 : 66, 8, v.CARD);
        Draw.text(g, v.font, "Cagnotte commune : " + ClientState.netorders.getInt("price") + " pièces, l'admin l'installe.", v.cx + 6, y + 4, v.DIM, 0.7f, false);
        int fw = (v.cw - 20) / 2;
        Draw.round(g, v.cx + 6, y + 15, fw, 14, 5, v.CARD2);
        Draw.round(g, v.cx + 12 + fw, y + 15, fw, 14, 5, v.CARD2);
        Draw.text(g, v.font, "X : " + (px.isEmpty() ? "—" : px), v.cx + 10, y + 19, v.TXT, 0.8f, false);
        Draw.text(g, v.font, "Z : " + (pz.isEmpty() ? "—" : pz), v.cx + 16 + fw, y + 19, v.TXT, 0.8f, false);
        int bw = narrow ? v.cw - 12 : (v.cw - 16) / 3;
        int b2x = narrow ? v.cx + 6 : v.cx + 8 + bw, b3x = narrow ? v.cx + 6 : v.cx + 10 + 2 * bw;
        int b2y = narrow ? y + 48 : y + 33, b3y = narrow ? y + 63 : y + 33;
        if (y + 33 >= top && b3y + 13 <= bottom) {
            v.soft(g, v.cx + 6, y + 33, bw, 13, "Ma position", () -> {
                var p = Minecraft.getInstance().player;
                if (p != null) { px = String.valueOf(p.getBlockX()); pz = String.valueOf(p.getBlockZ()); }
                v.click();
            });
            v.soft(g, b2x, b2y, bw, 13, "Repère GPS", () -> {
                var wl = rebirth.plus.client.Settings.waypoints;
                int t = rebirth.plus.client.Settings.target;
                if (t >= 0 && t < wl.size()) { px = String.valueOf(wl.get(t).x()); pz = String.valueOf(wl.get(t).z()); }
                v.click();
            });
            v.button(g, b3x, b3y, bw, 13, "Commander", 0xFF0EA5E9, () -> {
                try {
                    CompoundTag t = new CompoundTag();
                    t.putInt("x", Integer.parseInt(px.trim())); t.putInt("z", Integer.parseInt(pz.trim()));
                    t.putString("msg", msg);
                    ClientHooks.action("net_order", t);
                } catch (NumberFormatException ignored) {}
                v.click();
            });
        }
        Draw.text(g, v.font, Draw.cut(v.font, "« Ma position » ou ton repère GPS, puis « Commander ».", Math.round((v.cw - 12) / 0.65f)), v.cx + 6, narrow ? y + 80 : y + 52, v.FAINT, 0.65f, false);
        y += narrow ? 98 : 72;

        y = v.section(g, v.cx, y, "Commandes");
        List<CompoundTag> os = orders();
        if (os.isEmpty()) { Draw.text(g, v.font, "Aucune commande pour l'instant.", v.cx + 4, y + 2, v.FAINT, 0.8f, false); y += 14; }
        for (CompoundTag o : os) {
            String st = o.getString("st");
            int h = st.equals("open") ? 50 : 34;
            if (y + h > top && y < bottom) {
                Draw.round(g, v.cx, y, v.cw, h - 3, 8, v.CARD);
                Draw.round(g, v.cx + 4, y + 5, 2, h - 13, 1, stateColor(st));
                g.drawString(v.font, Draw.cut(v.font, "X " + o.getInt("x") + " / Z " + o.getInt("z") + " • " + o.getString("byName"), v.cw - 16), v.cx + 10, y + 4, v.TXT, false);
                Draw.text(g, v.font, state(st) + (o.getLong("mine") > 0 ? " • tu as donné " + o.getLong("mine") : ""), v.cx + 10, y + 15, stateColor(st), 0.7f, false);
                if (st.equals("open")) {
                    long paid = o.getLong("paid"), price = Math.max(1, ClientState.netorders.getInt("price"));
                    Draw.round(g, v.cx + 10, y + 25, v.cw - 20, 4, 2, v.CARD2);
                    Draw.round(g, v.cx + 10, y + 25, (int) Math.max(2, (v.cw - 20) * paid / price), 4, 2, 0xFF38BDF8);
                    String id = o.getString("id");
                    int cb = (v.cw - 24) / 3;
                    long[] amounts = {100, 500, price - paid};
                    String[] labels = {"+100", "+500", "Le reste (" + (price - paid) + ")"};
                    for (int i = 0; i < 3; i++) {
                        long am = amounts[i];
                        if (y + 32 >= top && y + 45 <= bottom) v.soft(g, v.cx + 10 + i * (cb + 2), y + 32, cb, 12, labels[i], () -> {
                            CompoundTag t = new CompoundTag();
                            t.putString("id", id); t.putLong("amount", am);
                            ClientHooks.action("net_contrib", t);
                            v.click();
                        });
                    }
                }
            }
            y += h;
        }
        v.endScroll(g, y + 4, top, bottom);
    }

    // ================================================================== admin
    static void admin(AppView v, GuiGraphics g) {
        int top = v.cy, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        v.button(g, v.cx, y, v.cw, 16, "Prendre une antenne (à poser)", 0xFF0EA5E9, () -> {
            CompoundTag t = new CompoundTag();
            t.putString("to", AppView.myName()); t.putString("kind", "item"); t.putString("id", "rebirthplus:antenna"); t.putLong("n", 1);
            ClientHooks.action("adm_give", t);
            v.click();
        });
        y += 20;
        Draw.text(g, v.font, "Pose-la à l'endroit demandé (13 blocs libres au-dessus), puis « Réglé ».", v.cx + 2, y, v.DIM, 0.65f, false);
        y += 12;
        y = v.section(g, v.cx, y, "Commandes des joueurs");
        List<CompoundTag> os = orders();
        os.sort((a, b) -> Integer.compare(rank(a.getString("st")), rank(b.getString("st"))));
        if (os.isEmpty()) { Draw.text(g, v.font, "Aucune commande.", v.cx + 4, y + 2, v.FAINT, 0.8f, false); y += 14; }
        for (CompoundTag o : os) {
            String st = o.getString("st");
            boolean active = st.equals("open") || st.equals("funded");
            int h = active ? 64 : 30;
            if (y + h > top && y < bottom) {
                Draw.round(g, v.cx, y, v.cw, h - 3, 8, v.CARD);
                Draw.round(g, v.cx + 4, y + 5, 2, h - 13, 1, stateColor(st));
                g.drawString(v.font, Draw.cut(v.font, o.getString("byName") + " • X " + o.getInt("x") + " / Z " + o.getInt("z"), v.cw - 16), v.cx + 10, y + 4, v.TXT, false);
                Draw.text(g, v.font, state(st) + " • " + o.getLong("paid") + " / " + ClientState.netorders.getInt("price"), v.cx + 10, y + 15, stateColor(st), 0.7f, false);
                if (active) {
                    String m = o.getString("msg");
                    Draw.text(g, v.font, Draw.cut(v.font, m.isEmpty() ? "(pas de message)" : "« " + m + " »", Math.round((v.cw - 20) / 0.7f)), v.cx + 10, y + 25, v.DIM, 0.7f, false);
                    String id = o.getString("id");
                    int bw = (v.cw - 24) / 3;
                    if (y + 38 >= top && y + 52 <= bottom) {
                        v.button(g, v.cx + 10, y + 38, bw, 14, "Y aller", 0xFF2563EB, () -> send(v, "net_tp", id));
                        v.button(g, v.cx + 12 + bw, y + 38, bw, 14, "Réglé ✔", 0xFF16A34A, () -> send(v, "net_done", id));
                        v.button(g, v.cx + 14 + 2 * bw, y + 38, bw, 14, "Refuser", 0xFFB91C1C, () -> send(v, "net_refuse", id));
                    }
                }
            }
            y += h;
        }
        v.endScroll(g, y + 4, top, bottom);
    }

    private static int rank(String st) { return st.equals("funded") ? 0 : st.equals("open") ? 1 : 2; }

    private static void send(AppView v, String action, String id) {
        ClientHooks.action(action, "id", id);
        v.click();
    }
}

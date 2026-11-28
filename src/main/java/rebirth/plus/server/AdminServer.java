package rebirth.plus.server;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.Catalog;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.util.*;
import java.util.function.Function;

/** Cote serveur du telephone admin. Tout est reserve aux op (niveau 2) et note dans logs/rebirth_admin.log. */
public final class AdminServer {
    /** infos en plus pour l'appli Joueurs (rempli par REBIRTH TECH : recherches, tech coins...) */
    public static Function<UUID, CompoundTag> EXTRA = null;

    private AdminServer() {}

    static void handle(ServerPlayer p, PlayerData d, String action, CompoundTag a) {
        if (!p.hasPermissions(2)) return;
        String who = d.name;
        switch (action) {
            case "adm_cmd" -> {
                String cmd = a.getString("cmd");
                if (cmd.isEmpty() || cmd.length() > 2000) return;
                boolean quiet = cmd.startsWith("setblock") || cmd.startsWith("data merge") || cmd.startsWith("forceload");
                if (!quiet) AdminLog.log(who + " : /" + cmd);
                Result r = run(p, cmd);
                if (!r.ok) AdminLog.log("  échec : " + r.msg);
                if (!quiet || !r.ok) {
                    CompoundTag t = new CompoundTag();
                    t.putString("cmd", cmd.length() > 60 ? cmd.substring(0, 60) + "…" : cmd);
                    t.putBoolean("ok", r.ok);
                    t.putString("msg", r.msg.length() > 160 ? r.msg.substring(0, 160) + "…" : r.msg);
                    Net.to(p, new Net.Sync("admres", t));
                }
            }
            case "adm_sync" -> { Logic.syncMe(p); Net.to(p, new Net.Sync("adm", data())); }
            case "adm_give" -> give(p, who, a.getString("to"), a.getString("kind"), a.getString("id"), a.getLong("n"));
            case "adm_set" -> {
                String k = a.getString("key");
                if (!List.of("bourse_fee", "contract_mult", "shop_tech", "shop_explo", "shop_nature", "explo_mult", "nature_mult").contains(k)) return;
                Logic.data().settings.putInt(k, a.getInt("v"));
                Logic.dirty();
                AdminLog.log(who + " règle " + k + " = " + a.getInt("v"));
                Net.to(p, new Net.Sync("adm", data()));
                Bourse.broadcast();
            }
            case "adm_rate" -> {
                String cur = a.getString("cur");
                if (!Arrays.asList(Wallet.CURRENCIES).contains(cur)) return;
                Bourse.setRate(cur, a.getDouble("rate"));
                AdminLog.log(who + " fixe le cours " + cur + " à " + Bourse.fmt(Bourse.rate(cur)));
                Bourse.broadcast();
            }
            case "adm_event" -> { Bourse.event(a.getString("cur"), a.getBoolean("crash")); AdminLog.log(who + " déclenche un événement de Bourse"); }
            case "adm_step" -> { Bourse.step(false); AdminLog.log(who + " force une cotation"); }
            case "adm_delpost" -> { PhotoServer.adminDelete(a.getString("id")); AdminLog.log(who + " supprime une publication"); }
            case "adm_log" -> {
                CompoundTag t = new CompoundTag();
                ListTag l = new ListTag();
                for (String s : AdminLog.last()) l.add(StringTag.valueOf(s));
                t.put("lines", l);
                Net.to(p, new Net.Sync("admlog", t));
            }
            default -> {}
        }
    }

    private static void give(ServerPlayer admin, String who, String to, String kind, String id, long n) {
        Map.Entry<UUID, PlayerData> e = Logic.data().byName(to);
        ServerPlayer t = e == null ? null : Logic.server().getPlayerList().getPlayer(e.getKey());
        if (t == null) { Logic.notify(admin, "toast", "Don impossible", "Le joueur doit être connecté", 0xFF5A5A, "✖"); return; }
        PlayerData td = Logic.pd(t);
        String what;
        switch (kind) {
            case "coins", "tech", "explo", "nature" -> {
                if (n == 0 || Math.abs(n) > 1_000_000) return;
                Wallet.add(t, kind, n, "Cadeau de l'admin", true);
                what = n + " " + Wallet.name(kind);
            }
            case "xp" -> { if (n <= 0) return; Logic.addXp(t, (int) Math.min(n, 1_000_000), "admin"); what = n + " XP"; }
            case "title" -> {
                Catalog.Title ti = Catalog.TITLES.get(id);
                if (ti == null) return;
                td.titles.add(id); Logic.dirty();
                Logic.notify(t, "toast", "Nouveau titre", "« " + ti.name() + " »", 0xC69BFF, "♔");
                Logic.syncMe(t);
                what = "le titre " + ti.name();
            }
            case "cosmetic" -> {
                Catalog.Cosmetic c = Catalog.COSMETICS.get(id);
                if (c == null) return;
                td.owned.add(id); Logic.dirty();
                Logic.notify(t, "toast", "Nouveau cosmétique", c.name(), c.color(), "✦");
                Logic.syncMe(t);
                what = "le cosmétique " + c.name();
            }
            case "item" -> {
                var item = BuiltInRegistries.ITEM.getOptional(new net.minecraft.resources.ResourceLocation(id)).orElse(null);
                if (item == null || n <= 0) return;
                var st = new net.minecraft.world.item.ItemStack(item, (int) Math.min(n, 64 * 9));
                while (!st.isEmpty()) {
                    var part = st.split(Math.min(st.getMaxStackSize(), st.getCount()));
                    if (!t.getInventory().add(part)) t.drop(part, false);
                }
                what = n + " × " + id;
            }
            default -> { return; }
        }
        AdminLog.log(who + " donne " + what + " à " + td.name);
        Logic.notify(admin, "toast", "Don envoyé", what + " → " + td.name, 0x8BE36B, "✔");
        Net.to(admin, new Net.Sync("adm", data()));
    }

    static CompoundTag data() {
        CompoundTag t = new CompoundTag();
        ListTag pl = new ListTag();
        for (Map.Entry<UUID, PlayerData> e : Logic.data().players.entrySet()) {
            PlayerData d = e.getValue();
            CompoundTag c = new CompoundTag();
            c.putString("n", d.name); c.putString("u", e.getKey().toString());
            ServerPlayer sp = Logic.server().getPlayerList().getPlayer(e.getKey());
            c.putBoolean("on", sp != null);
            if (sp != null) {
                c.putInt("x", sp.getBlockX()); c.putInt("y", sp.getBlockY()); c.putInt("z", sp.getBlockZ());
                c.putString("dim", sp.level().dimension().location().getPath());
                c.putFloat("hp", sp.getHealth());
            }
            c.putLong("coins", d.coins); c.putInt("lv", d.level); c.putLong("explo", d.explo); c.putLong("nature", d.nature);
            c.putInt("play", d.playMinutes);
            if (EXTRA != null) c.put("x2", EXTRA.apply(e.getKey()));
            pl.add(c);
        }
        t.put("players", pl);
        t.put("settings", Logic.data().settings.copy());
        ListTag posts = new ListTag();
        for (PhotoServer.Post po : PhotoServer.posts()) {
            CompoundTag c = new CompoundTag();
            c.putString("id", po.id); c.putString("an", po.authorName); c.putString("x", po.text); c.putInt("rep", po.reports.size()); c.putBoolean("ph", po.photo != null && !po.photo.isEmpty());
            c.putLong("t", po.time);
            posts.add(c);
        }
        t.put("posts", posts);
        t.putInt("photos", PhotoServer.photoCount());
        return t;
    }

    /** Resultat d'une commande lancee depuis le telephone admin (le chat est cache par le telephone : on renvoie le message). */
    public record Result(boolean ok, String msg) {}

    public static Result run(ServerPlayer p, String cmd) {
        List<String> out = new ArrayList<>();
        net.minecraft.commands.CommandSource cap = new net.minecraft.commands.CommandSource() {
            @Override public void sendSystemMessage(net.minecraft.network.chat.Component c) { out.add(c.getString()); p.sendSystemMessage(c); }
            @Override public boolean acceptsSuccess() { return true; }
            @Override public boolean acceptsFailure() { return true; }
            @Override public boolean shouldInformAdmins() { return false; }
        };
        net.minecraft.commands.CommandSourceStack src = p.createCommandSourceStack().withSource(cap);
        var disp = Logic.server().getCommands().getDispatcher();
        var parse = disp.parse(cmd, src);
        if (!parse.getExceptions().isEmpty() || parse.getReader().canRead()) {
            String m = parse.getExceptions().isEmpty() ? "commande inconnue ou incomplète" : parse.getExceptions().values().iterator().next().getMessage();
            return new Result(false, m);
        }
        int n;
        try {
            n = disp.execute(parse);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
            return new Result(false, ex.getMessage());
        } catch (Exception ex) {
            return new Result(false, "erreur : " + ex.getClass().getSimpleName());
        }
        String last = out.isEmpty() ? "" : out.get(out.size() - 1);
        return new Result(n > 0, n > 0 ? (last.isEmpty() ? "OK" : last) : (last.isEmpty() ? "la commande n'a rien fait" : last));
    }
}

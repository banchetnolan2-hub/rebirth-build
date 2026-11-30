package rebirth.plus.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.Catalog;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.util.Map;
import java.util.UUID;

/** Actions envoyees par le telephone. Tout est verifie cote serveur. */
public final class Actions {
    private Actions() {}

    public static void handle(ServerPlayer p, String action, CompoundTag a) {
        PlayerData d = Logic.pd(p);
        if (!Network.allowed(p, action)) return;
        if (action.startsWith("ev_")) { rebirth.plus.server.ev.EvManager.handle(p, action, a); return; }
        switch (action) {
            case "sync" -> { if (a.getString("what").equals("goals")) Goals.sync(p); else sync(p, a.getString("what")); }
            case "app_open" -> Goals.openedApp(p, a.getString("app"));
            case "skill_buy" -> { String r = rebirth.plus.skill.Skills.buy(p, a.getString("tree"), a.getString("id")); if (r != null) Logic.notify(p, "toast", "Arbre", r, 0xF87171, "✖"); else if (a.getString("tree").equals("explo")) ExploContracts.send(p); }
            case "skill_sync" -> rebirth.plus.skill.Skills.sync(p);
            case "skill_recover" -> { String r = rebirth.plus.skill.Bound.recover(p, a.getString("id")); Logic.notify(p, "toast", "Récupérer", r == null ? "Objet redonné !" : r, r == null ? 0x34D399 : 0xF87171, r == null ? "✔" : "✖"); }
            case "ec_sync" -> ExploContracts.send(p);
            case "ec_reroll" -> { String r = ExploContracts.reroll(p, a.getInt("slot")); if (r != null) Logic.notify(p, "toast", "Contrats", r, 0xF87171, "✖"); }
            case "manger_set" -> { if (p.hasPermissions(2)) { Logic.data().settings.putBoolean("manger_off", !a.getBoolean("on")); Logic.dirty(); Logic.notify(p, "toast", "/manger", a.getBoolean("on") ? "Activé" : "Désactivé", 0xFFD34D, "🍞"); } }
            case "jobs_sync" -> Jobs.send(p);
            case "map_up" -> MapStore.upload(p, a);
            case "photo_wild" -> Nature.photo(p, a);
            case "music_up" -> MusicServer.upload(p, d, a);
            case "deco_buy" -> Deco.buy(p, d, a);
            case "mat_buy" -> Materials.buy(p, d, a);
            case "garage_buy" -> Garage.buy(p, d, a);
            case "rep_set" -> Network.repeaterSet(p, a);
            case "agenda_sync", "agenda_add", "agenda_del" -> Agenda.handle(p, action, a);
            case "race_sync", "race_point", "race_undo", "race_save", "race_cancel", "race_del", "race_start", "race_quit" -> Races.handle(p, d, action, a);
            case "cs_sync", "cs_slot", "cs_roul", "cs_bj", "cs_crash", "cs_mines", "cs_plinko", "cs_race", "cs_poker" -> Casino.handle(p, d, action, a);
            case "contest_sync", "contest_vote", "contest_tp", "adm_contest2", "adm_hunt", "adm_hunt_stop", "adm_hunt_time" -> Contests.handle(p, d, action, a);
            case "music_del" -> MusicServer.delete(p, d, a.getString("t"), a.getBoolean("refund"));
            case "spk_set", "spk_ended" -> Speakers.action(p, a, action);
            case "exp_sync", "exp_create", "exp_invite", "exp_join", "exp_leave" -> Adventure.handle(p, d, action, a);
            case "map_get" -> MapStore.send(p, a.getString("d"));
            case "wp_share" -> shareWaypoint(p, d, a);
            case "net_sync", "net_order", "net_contrib", "net_done", "net_refuse", "net_tp" -> Network.handle(p, d, action, a);
            case "title" -> {
                String id = a.getString("id");
                if (d.titles.contains(id)) { d.title = id; Logic.dirty(); Logic.refreshName(p); Logic.syncMe(p); }
            }
            case "call_start", "call_accept", "call_end" -> Calls.handle(p, d, action, a);
            case "visio_start", "visio_invite", "visio_accept", "visio_end", "live_start", "live_stop", "live_watch", "live_unwatch", "live_frame" -> Visio.handle(p, action, a);
            case "mk_sync", "mk_sell", "mk_buy", "mk_bid", "mk_offer", "mk_accept", "mk_refuse", "mk_cancel", "mk_claim", "mk_rate", "mk_admdel" -> Market.handle(p, d, action, a);
            case "note_save" -> {
                String x = a.getString("x");
                if (x.length() > 2000) x = x.substring(0, 2000);
                int i = a.getInt("i");
                CompoundTag n = new CompoundTag();
                n.putString("x", x); n.putLong("d", System.currentTimeMillis());
                if (i >= 0 && i < d.notes.size()) { if (x.isBlank()) d.notes.remove(i); else d.notes.set(i, n); }
                else if (!x.isBlank() && d.notes.size() < 50) d.notes.add(0, n);
                Logic.dirty(); Logic.syncMe(p);
            }
            case "note_del" -> {
                int i = a.getInt("i");
                if (i >= 0 && i < d.notes.size()) { d.notes.remove(i); Logic.dirty(); Logic.syncMe(p); }
            }
            case "wear", "unwear", "wear_color" -> Wardrobe.handle(p, d, action, a);
            case "cosm_buy", "cosm_add", "wear_c" -> Wardrobe.cosm(p, d, action, a);
            case "equip" -> {
                String slot = a.getString("slot"), id = a.getString("id");
                Catalog.Cosmetic c = Catalog.COSMETICS.get(id);
                if (!id.isEmpty() && (c == null || !d.owned.contains(id) || !c.slot().name().equalsIgnoreCase(slot))) return;
                switch (slot.toUpperCase()) {
                    case "AURA" -> d.aura = id;
                    case "TRAIL" -> d.trail = id;
                    case "WINGS" -> d.wings = id;
                    case "HAT" -> d.hat = id;
                    case "PET" -> d.pet = id;
                    case "EFFECT" -> d.effect = id;
                    default -> { return; }
                }
                Logic.dirty(); Logic.broadcastWorld(); Logic.syncMe(p);
            }
            case "buy" -> {
                Catalog.Cosmetic c = Catalog.COSMETICS.get(a.getString("id"));
                if (c == null || c.price() <= 0 || d.owned.contains(c.id())) return;
                if (d.coins < c.price()) { Logic.notify(p, "toast", "Pas assez de pièces", "Il te faut " + Logic.coins(c.price()), 0xFF5A5A, "✖"); return; }
                d.coins -= c.price(); d.owned.add(c.id()); d.addBank("-" + c.price() + "  Achat : " + c.name());
                Logic.dirty();
                Logic.notify(p, "toast", "Achat réussi", c.name(), c.color(), "✦");
                Logic.syncMe(p);
            }
            case "pay" -> pay(p, d, a.getString("to"), a.getLong("amount"));
            case "msg" -> { if ("#serveur".equals(a.getString("to"))) groupMessage(p, d, a.getString("text")); else message(p, d, a.getString("to"), a.getString("text")); }
            case "msg_react" -> react(p, d, a.getString("key"), a.getString("e"));
            case "msg_gread" -> { d.v7.putInt("gread", Logic.data().chat.getList("group", net.minecraft.nbt.Tag.TAG_COMPOUND).size()); Logic.dirty(); Net.to(p, new Net.Sync("inbox", Logic.inbox(p))); }
            case "read" -> {
                String with = a.getString("with");
                for (int i = 0; i < d.messages.size(); i++) {
                    PlayerData.Msg m = d.messages.get(i);
                    if (!m.read() && m.from().equalsIgnoreCase(with)) d.messages.set(i, new PlayerData.Msg(m.from(), m.to(), m.text(), m.time(), true));
                }
                Logic.dirty(); Logic.syncMe(p);
                Net.to(p, new Net.Sync("inbox", Logic.inbox(p)));
                // v7 : accuse de lecture chez l'autre
                var ow = Logic.data().byName(with);
                ServerPlayer op = ow == null ? null : Logic.server().getPlayerList().getPlayer(ow.getKey());
                if (op != null) Net.to(op, new Net.Sync("inbox", Logic.inbox(op)));
            }
            case "share" -> { d.share = a.getBoolean("on"); Logic.dirty(); Logic.syncMe(p); }
            case "join" -> {
                int n = a.getInt("island");
                if (n < 1 || n > Catalog.ISLANDS.length || !Logic.data().revealed.contains(n)) return;
                Catalog.Island is = Catalog.ISLANDS[n - 1];
                p.teleportTo(Logic.server().overworld(), is.x() + 0.5, is.y(), is.z() + 0.5, 180f, 0f);
            }
            case "radio_get" -> RadioServer.send(p, a.getString("track"));
            case "style", "buy_skin", "wp_up", "wp_list", "wp_get", "wp_del" -> StyleServer.handle(p, d, action, a);
            case "bourse_sync" -> Bourse.send(p);
            case "explo_sync" -> Explore.send(p);
            case "dest_gps" -> Explore.destGps(p);
            case "explo_hint" -> Explore.hint(p, d);
            case "nature_sync" -> Nature.send(p);
            case "fish_result" -> Fishing.result(p, a.getString("token"), a.getBoolean("ok"));
            case "shop_sync" -> Shops.send(p);
            case "shop_buy" -> Shops.buy(p, a.getString("id"));
            case "adm_contest" -> { if (p.hasPermissions(2)) Fishing.startContest(Math.max(1, Math.min(60, a.getInt("min")))); }
            case "adm_cmd", "adm_sync", "adm_give", "adm_set", "adm_rate", "adm_event", "adm_step", "adm_delpost", "adm_log" -> AdminServer.handle(p, d, action, a);
            case "bourse_buy" -> Bourse.buy(p, a.getString("cur"), a.getLong("amount"));
            case "bourse_sell" -> Bourse.sell(p, a.getString("cur"), a.getLong("amount"));
            case "photo_up", "video_up", "blob_up", "photo_hd", "video_hd", "video_get", "photo_list", "photo_get", "photo_del", "print", "soc_sync", "soc_post", "soc_like", "soc_comment", "soc_report", "soc_del", "soc_follow", "soc_view" -> PhotoServer.handle(p, d, action, a);
            default -> {}
        }
    }

    private static void sync(ServerPlayer p, String what) {
        switch (what) {
            case "me" -> Logic.syncMe(p);
            case "world" -> Net.to(p, new Net.Sync("world", Logic.world()));
            case "lb" -> Net.to(p, new Net.Sync("lb", Logic.leaderboard()));
            case "events" -> Net.to(p, new Net.Sync("events", Logic.events(p)));
            case "inbox" -> Net.to(p, new Net.Sync("inbox", Logic.inbox(p)));
            case "bank" -> Net.to(p, new Net.Sync("bank", Logic.bank(p)));
            case "radio" -> RadioServer.sendList(p);
            case "factory" -> { if (Logic.FACTORY != null) Net.to(p, new Net.Sync("factory", Logic.FACTORY.apply(p))); }
            default -> {}
        }
    }

    private static void pay(ServerPlayer p, PlayerData d, String to, long amount) {
        Map.Entry<UUID, PlayerData> t = Logic.data().byName(to);
        if (t == null || t.getKey().equals(p.getUUID())) { Logic.notify(p, "toast", "Virement impossible", "Joueur introuvable", 0xFF5A5A, "✖"); return; }
        if (amount <= 0 || amount > d.coins) { Logic.notify(p, "toast", "Virement impossible", "Montant invalide", 0xFF5A5A, "✖"); return; }
        PlayerData td = t.getValue();
        d.coins -= amount; d.addBank("-" + amount + "  Virement à " + td.name);
        td.coins += amount; td.earned += amount; td.addBank("+" + amount + "  Virement de " + d.name);
        Logic.dirty();
        Logic.notify(p, "toast", "Virement envoyé", Logic.coins(amount) + " → " + td.name, 0x8BE36B, "◎");
        ServerPlayer tp = Logic.server().getPlayerList().getPlayer(t.getKey());
        if (tp != null) {
            Logic.notify(tp, "toast", "Virement reçu", d.name + " t'envoie " + Logic.coins(amount), 0x8BE36B, "◎");
            Logic.checkUnlocks(tp, td);
            Logic.syncMe(tp);
            Net.to(tp, new Net.Sync("bank", Logic.bank(tp)));
        }
        Logic.syncMe(p);
        Net.to(p, new Net.Sync("bank", Logic.bank(p)));
    }

    /** v7 : discussion de groupe de tout le serveur (100 derniers messages) */
    private static void groupMessage(ServerPlayer p, PlayerData d, String text) {
        text = text == null ? "" : text.trim();
        if (text.isEmpty() || text.length() > 200) return;
        var list = Logic.data().chat.getList("group", net.minecraft.nbt.Tag.TAG_COMPOUND);
        net.minecraft.nbt.CompoundTag m = new net.minecraft.nbt.CompoundTag();
        m.putString("f", d.name); m.putString("x", text); m.putLong("d", System.currentTimeMillis());
        list.add(m);
        while (list.size() > 100) list.remove(0);
        Logic.data().chat.put("group", list);
        d.messagesSent++;
        d.v7.putInt("gread", list.size());
        Logic.dirty();
        Logic.checkUnlocks(p, d);
        for (ServerPlayer o : Logic.server().getPlayerList().getPlayers()) {
            if (o != p) Logic.notify(o, "msg", "# Serveur · " + d.name, text, 0x5BE37D, "✉");
            Net.to(o, new Net.Sync("inbox", Logic.inbox(o)));
        }
    }

    /** v7 : reaction sur un message (cle = auteur|heure) ; meme emoji = on retire */
    private static void react(ServerPlayer p, PlayerData d, String key, String e) {
        if (key == null || key.isEmpty() || key.length() > 64 || e == null || e.length() > 4) return;
        var r = Logic.data().chat.getCompound("react");
        var one = r.getCompound(key);
        if (e.equals(one.getString(d.name)) || e.isEmpty()) one.remove(d.name); else one.putString(d.name, e);
        if (one.isEmpty()) r.remove(key); else r.put(key, one);
        if (r.size() > 2000) { var ks = new java.util.ArrayList<>(r.getAllKeys()); for (int i = 0; i < 500; i++) r.remove(ks.get(i)); }
        Logic.data().chat.put("react", r);
        Logic.dirty();
        for (ServerPlayer o : Logic.server().getPlayerList().getPlayers()) Net.to(o, new Net.Sync("inbox", Logic.inbox(o)));
    }

    private static void message(ServerPlayer p, PlayerData d, String to, String text) {
        text = text == null ? "" : text.trim();
        if (text.isEmpty() || text.length() > 200) return;
        Map.Entry<UUID, PlayerData> t = Logic.data().byName(to);
        if (t == null || t.getKey().equals(p.getUUID())) return;
        PlayerData td = t.getValue();
        long now = System.currentTimeMillis();
        d.addMessage(new PlayerData.Msg(d.name, td.name, text, now, true));
        td.addMessage(new PlayerData.Msg(d.name, td.name, text, now, false));
        d.messagesSent++;
        Logic.dirty();
        Logic.checkUnlocks(p, d);
        ServerPlayer tp = Logic.server().getPlayerList().getPlayer(t.getKey());
        if (tp != null) {
            Logic.notify(tp, "msg", d.name, text, 0x5BE37D, "✉");
            Net.to(tp, new Net.Sync("inbox", Logic.inbox(tp)));
            Logic.syncMe(tp);
        }
        Net.to(p, new Net.Sync("inbox", Logic.inbox(p)));
        Logic.syncMe(p);
    }

    /** envoie un repere de carte a un autre joueur */
    private static void shareWaypoint(ServerPlayer p, PlayerData d, CompoundTag a) {
        var e = Logic.data().byName(a.getString("to"));
        ServerPlayer t = e == null ? null : Logic.server().getPlayerList().getPlayer(e.getKey());
        if (t == null) { Logic.notify(p, "toast", "Joueur hors ligne", "Le repère n'a pas pu être envoyé", 0xFF5A5A, "✖"); return; }
        CompoundTag w = new CompoundTag();
        String name = a.getString("name");
        w.putString("name", (name.length() > 24 ? name.substring(0, 24) : name) + " (" + d.name + ")");
        w.putInt("x", a.getInt("x")); w.putInt("z", a.getInt("z")); w.putInt("y", a.getInt("y")); w.putString("d", a.getString("d"));
        w.putBoolean("shared", true);
        Net.to(t, new Net.Sync("waypoint", w));
        Logic.notify(t, "toast", d.name + " t'envoie un repère", name + " • " + a.getInt("x") + " / " + a.getInt("z"), 0x0A84FF, "⌖");
        Logic.notify(p, "toast", "Repère envoyé", "à " + t.getGameProfile().getName(), 0x8BE36B, "✔");
    }
}

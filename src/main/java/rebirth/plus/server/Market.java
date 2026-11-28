package rebirth.plus.server;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.util.Set;
import java.util.UUID;

/**
 * v5 : appli « Leboncoin » — les joueurs vendent leurs objets entre eux.
 * Prix fixe, enchere (avec achat immediat possible), offres. L'objet quitte l'inventaire a la mise en vente ;
 * l'acheteur le recoit dans sa boite aux lettres (appli). Taxe de 5 %. Notes des vendeurs. L'admin peut retirer une annonce.
 */
public final class Market {
    private Market() {}

    public static final double TAX = 0.05;
    public static final int MAX_PER_PLAYER = 20;
    /** objets REBIRTH personnels : jamais en vente */
    static final Set<String> FORBIDDEN = Set.of("rebirthplus:admin_phone", "rebirthplus:antenna");

    static CompoundTag m() { return Logic.data().market; }
    public static ListTag listings() { ListTag l = m().getList("list", Tag.TAG_COMPOUND); m().put("list", l); return l; }
    static CompoundTag box(String uuid) { CompoundTag b = m().getCompound("mail"); m().put("mail", b); return b; }
    static ListTag mail(String uuid) { ListTag l = box(uuid).getList(uuid, Tag.TAG_COMPOUND); box(uuid).put(uuid, l); return l; }
    static CompoundTag rates() { CompoundTag r = m().getCompound("rates"); m().put("rates", r); return r; }

    static CompoundTag find(String id) {
        for (Tag x : listings()) if (((CompoundTag) x).getString("id").equals(id)) return (CompoundTag) x;
        return null;
    }

    static void remove(String id) { listings().removeIf(x -> ((CompoundTag) x).getString("id").equals(id)); }

    static PlayerData pdOf(String uuid) {
        try { return Logic.data().players.get(UUID.fromString(uuid)); } catch (Exception e) { return null; }
    }

    static ServerPlayer online(String uuid) {
        try { return Logic.server().getPlayerList().getPlayer(UUID.fromString(uuid)); } catch (Exception e) { return null; }
    }

    /** pieces versees a quelqu'un (connecte ou non) */
    static void pay(String uuid, long amount, String why) {
        PlayerData d = pdOf(uuid);
        if (d == null || amount <= 0) return;
        d.coins += amount; d.earned += amount;
        d.addBank("+" + amount + "  " + why);
        ServerPlayer p = online(uuid);
        if (p != null) Logic.syncMe(p);
    }

    static void sendMail(String uuid, ItemStack item, long coins, String text) {
        CompoundTag t = new CompoundTag();
        if (item != null && !item.isEmpty()) t.put("item", item.save(new CompoundTag()));
        if (coins > 0) t.putLong("coins", coins);
        t.putString("x", text); t.putLong("d", System.currentTimeMillis());
        mail(uuid).add(t);
        ServerPlayer p = online(uuid);
        if (p != null) Logic.notify(p, "toast", "Leboncoin", text, 0xFF6E14, "✉");
    }

    static void notify(String uuid, String title, String text) {
        ServerPlayer p = online(uuid);
        if (p != null) Logic.notify(p, "toast", title, text, 0xFF6E14, "⚑");
    }

    static String itemName(CompoundTag l) { return ItemStack.of(l.getCompound("item")).getHoverName().getString(); }

    static void pendingRate(String buyer, String seller, String sname, String item) {
        CompoundTag pr = m().getCompound("torate"); m().put("torate", pr);
        ListTag l = pr.getList(buyer, Tag.TAG_COMPOUND);
        CompoundTag t = new CompoundTag(); t.putString("s", seller); t.putString("sn", sname); t.putString("it", item);
        l.add(t);
        if (l.size() > 20) l.remove(0);
        pr.put(buyer, l);
    }

    /** vente conclue : le vendeur touche le prix moins 5 %, l'acheteur recoit l'objet dans sa boite */
    static void conclude(CompoundTag l, String buyer, String bname, long price, boolean alreadyPaid) {
        String seller = l.getString("s");
        ItemStack it = ItemStack.of(l.getCompound("item"));
        long net = Math.round(price * (1 - TAX));
        pay(seller, net, "Leboncoin : vente de " + it.getHoverName().getString() + " à " + bname + " (" + price + " − 5 %)");
        sendMail(buyer, it, 0, "Achat : " + it.getCount() + "× " + it.getHoverName().getString() + " (" + price + " ◎)");
        notify(seller, "Vendu !", it.getHoverName().getString() + " à " + bname + " pour " + price + " ◎");
        pendingRate(buyer, seller, l.getString("sn"), it.getHoverName().getString());
        remove(l.getString("id"));
        AdminLog.log("Leboncoin : " + l.getString("sn") + " vend " + it.getCount() + "x " + it.getHoverName().getString() + " a " + bname + " pour " + price);
        Logic.dirty();
    }

    static boolean spend(ServerPlayer p, PlayerData d, long amount, String why) {
        if (amount <= 0 || d.coins < amount) { Logic.notify(p, "toast", "Pas assez de pièces", "Il faut " + amount + " ◎", 0xFF5A5A, "✖"); return false; }
        d.coins -= amount;
        d.addBank("-" + amount + "  " + why);
        return true;
    }

    // ------------------------------------------------------------------ actions
    static void handle(ServerPlayer p, PlayerData d, String action, CompoundTag a) {
        String me = p.getStringUUID();
        long now = System.currentTimeMillis();
        switch (action) {
            case "mk_sync" -> {}
            case "mk_sell" -> {
                int inv = a.getInt("inv");
                if (inv < 0 || inv >= p.getInventory().items.size()) return;
                ItemStack s = p.getInventory().items.get(inv);
                if (s.isEmpty()) return;
                String key = BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
                if (FORBIDDEN.contains(key) || rebirth.plus.skill.Bound.isBound(s)) { Logic.notify(p, "toast", "Interdit", "Cet objet ne peut pas être vendu", 0xFF5A5A, "✖"); return; }
                int mine = 0;
                for (Tag x : listings()) if (((CompoundTag) x).getString("s").equals(me)) mine++;
                if (mine >= MAX_PER_PLAYER) { Logic.notify(p, "toast", "Trop d'annonces", MAX_PER_PLAYER + " annonces maximum", 0xFF5A5A, "✖"); return; }
                boolean auction = a.getBoolean("auction");
                long price = a.getLong("price"), buyNow = a.getLong("buyNow");
                int count = Math.max(1, Math.min(s.getCount(), a.contains("count") ? a.getInt("count") : s.getCount()));
                if (price < 1 || price > 10_000_000) return;
                if (auction && buyNow != 0 && buyNow <= price) buyNow = 0;
                int minutes = Math.max(10, Math.min(7 * 24 * 60, a.getInt("minutes")));
                ItemStack sold = s.split(count);
                p.getInventory().setChanged();
                CompoundTag l = new CompoundTag();
                l.putString("id", Long.toString(Math.abs(new java.util.Random().nextLong()), 36).substring(0, 8));
                l.putString("s", me); l.putString("sn", d.name);
                l.put("item", sold.save(new CompoundTag()));
                l.putBoolean("auction", auction);
                l.putLong("price", price);
                if (auction) { l.putLong("buyNow", buyNow); l.putLong("end", now + minutes * 60_000L); }
                l.putBoolean("offers", !auction && a.getBoolean("offers"));
                l.putString("desc", clean(a.getString("desc"), 120));
                l.putLong("t", now);
                listings().add(l);
                AdminLog.log("Leboncoin : " + d.name + " met en vente " + sold.getCount() + "x " + sold.getHoverName().getString() + " (" + price + ")");
                Logic.notify(p, "toast", "Annonce en ligne", sold.getHoverName().getString() + " — " + price + " ◎", 0xFF6E14, "✔");
                Logic.dirty();
            }
            case "mk_buy" -> {
                CompoundTag l = find(a.getString("id"));
                if (l == null || l.getString("s").equals(me)) return;
                long price = l.getBoolean("auction") ? l.getLong("buyNow") : l.getLong("price");
                if (price <= 0) return;
                if (!spend(p, d, price, "Leboncoin : achat de " + itemName(l))) return;
                // enchere en cours : le dernier encherisseur est rembourse
                if (l.getBoolean("auction") && !l.getString("b").isEmpty()) {
                    pay(l.getString("b"), l.getLong("bid"), "Leboncoin : enchère remboursée (achat immédiat par un autre)");
                    notify(l.getString("b"), "Enchère perdue", itemName(l) + " a été acheté directement");
                }
                conclude(l, me, d.name, price, true);
            }
            case "mk_bid" -> {
                CompoundTag l = find(a.getString("id"));
                if (l == null || !l.getBoolean("auction") || l.getString("s").equals(me) || now >= l.getLong("end")) return;
                long cur = l.getLong("bid"), amount = a.getLong("amount");
                long min = l.getString("b").isEmpty() ? l.getLong("price") : cur + Math.max(1, Math.round(cur * 0.05));
                if (amount < min) { Logic.notify(p, "toast", "Enchère trop basse", "Minimum : " + min + " ◎", 0xFF5A5A, "✖"); return; }
                if (l.getLong("buyNow") > 0 && amount >= l.getLong("buyNow")) { handle(p, d, "mk_buy", a); return; }
                if (!spend(p, d, amount, "Leboncoin : enchère sur " + itemName(l) + " (bloquée)")) return;
                if (!l.getString("b").isEmpty()) {
                    pay(l.getString("b"), cur, "Leboncoin : enchère dépassée, remboursée");
                    notify(l.getString("b"), "Enchère dépassée", d.name + " a mis " + amount + " ◎ sur " + itemName(l));
                }
                l.putLong("bid", amount); l.putString("b", me); l.putString("bn", d.name);
                l.putInt("bids", l.getInt("bids") + 1);
                // anti derniere seconde : +2 min si l'enchere finissait dans moins de 2 min
                if (l.getLong("end") - now < 120_000) l.putLong("end", now + 120_000);
                notify(l.getString("s"), "Nouvelle enchère", d.name + " : " + amount + " ◎ sur " + itemName(l));
                Logic.syncMe(p);
                Logic.dirty();
            }
            case "mk_offer" -> {
                CompoundTag l = find(a.getString("id"));
                if (l == null || !l.getBoolean("offers") || l.getString("s").equals(me)) return;
                long amount = a.getLong("amount");
                if (amount < 1 || amount > d.coins) { Logic.notify(p, "toast", "Offre impossible", "Tu n'as pas assez de pièces", 0xFF5A5A, "✖"); return; }
                ListTag of = l.getList("of", Tag.TAG_COMPOUND);
                of.removeIf(x -> ((CompoundTag) x).getString("u").equals(me));
                CompoundTag o = new CompoundTag(); o.putString("u", me); o.putString("n", d.name); o.putLong("a", amount);
                of.add(o);
                l.put("of", of);
                notify(l.getString("s"), "Nouvelle offre", d.name + " propose " + amount + " ◎ pour " + itemName(l));
                Logic.notify(p, "toast", "Offre envoyée", amount + " ◎ — le vendeur va répondre", 0xFF6E14, "✔");
                Logic.dirty();
            }
            case "mk_accept", "mk_refuse" -> {
                CompoundTag l = find(a.getString("id"));
                if (l == null || !l.getString("s").equals(me)) return;
                String who = a.getString("u");
                ListTag of = l.getList("of", Tag.TAG_COMPOUND);
                CompoundTag offer = null;
                for (Tag x : of) if (((CompoundTag) x).getString("u").equals(who)) offer = (CompoundTag) x;
                if (offer == null) return;
                of.remove(offer);
                if (action.equals("mk_refuse")) { notify(who, "Offre refusée", itemName(l) + " : " + offer.getLong("a") + " ◎"); Logic.dirty(); break; }
                PlayerData bd = pdOf(who);
                long amount = offer.getLong("a");
                if (bd == null || bd.coins < amount) { Logic.notify(p, "toast", "Offre caduque", offer.getString("n") + " n'a plus assez de pièces", 0xFF5A5A, "✖"); Logic.dirty(); break; }
                bd.coins -= amount;
                bd.addBank("-" + amount + "  Leboncoin : offre acceptée pour " + itemName(l));
                ServerPlayer bp = online(who);
                if (bp != null) Logic.syncMe(bp);
                conclude(l, who, offer.getString("n"), amount, true);
            }
            case "mk_cancel" -> {
                CompoundTag l = find(a.getString("id"));
                if (l == null || !l.getString("s").equals(me)) return;
                if (l.getBoolean("auction") && !l.getString("b").isEmpty()) { Logic.notify(p, "toast", "Impossible", "Quelqu'un a déjà enchéri", 0xFF5A5A, "✖"); return; }
                sendMail(me, ItemStack.of(l.getCompound("item")), 0, "Annonce retirée : " + itemName(l));
                remove(l.getString("id"));
                Logic.dirty();
            }
            case "mk_claim" -> {
                ListTag box = mail(me);
                int i = a.getInt("i");
                for (int k = box.size() - 1; k >= 0; k--) {
                    if (i >= 0 && k != i) continue;
                    CompoundTag t = box.getCompound(k);
                    if (t.contains("item")) {
                        ItemStack it = ItemStack.of(t.getCompound("item"));
                        if (!p.getInventory().add(it)) p.drop(it, false);
                    }
                    if (t.getLong("coins") > 0) pay(me, t.getLong("coins"), "Leboncoin : " + t.getString("x"));
                    box.remove(k);
                }
                Logic.dirty();
            }
            case "mk_rate" -> {
                CompoundTag pr = m().getCompound("torate");
                ListTag l = pr.getList(me, Tag.TAG_COMPOUND);
                int i = a.getInt("i");
                if (i < 0 || i >= l.size()) return;
                CompoundTag t = l.getCompound(i);
                l.remove(i);
                pr.put(me, l);
                int stars = Math.max(1, Math.min(5, a.getInt("stars")));
                CompoundTag r = rates().getCompound(t.getString("s"));
                r.putInt("sum", r.getInt("sum") + stars); r.putInt("n", r.getInt("n") + 1);
                ListTag rev = r.getList("rev", Tag.TAG_COMPOUND);
                CompoundTag rv = new CompoundTag(); rv.putString("n", d.name); rv.putInt("s", stars); rv.putString("x", clean(a.getString("x"), 100)); rv.putString("it", t.getString("it"));
                rev.add(0, rv);
                while (rev.size() > 15) rev.remove(rev.size() - 1);
                r.put("rev", rev);
                rates().put(t.getString("s"), r);
                notify(t.getString("s"), "Nouvel avis", d.name + " : " + "★".repeat(stars));
                Logic.dirty();
            }
            case "mk_admdel" -> {
                if (!p.hasPermissions(2)) return;
                CompoundTag l = find(a.getString("id"));
                if (l == null) return;
                if (!l.getString("b").isEmpty()) pay(l.getString("b"), l.getLong("bid"), "Leboncoin : enchère remboursée (annonce retirée par l'admin)");
                sendMail(l.getString("s"), ItemStack.of(l.getCompound("item")), 0, "Ton annonce « " + itemName(l) + " » a été retirée par un admin");
                remove(l.getString("id"));
                AdminLog.log(d.name + " retire l'annonce Leboncoin de " + l.getString("sn") + " : " + itemName(l));
                Logic.dirty();
            }
            default -> { return; }
        }
        Logic.syncMe(p);
        sync(p);
    }

    /** chaque seconde : fin des encheres */
    static void second() {
        long now = System.currentTimeMillis();
        boolean changed = false;
        for (Tag x : listings().copy()) {
            CompoundTag l = (CompoundTag) x;
            if (!l.getBoolean("auction") || now < l.getLong("end")) continue;
            if (l.getString("b").isEmpty()) {
                sendMail(l.getString("s"), ItemStack.of(l.getCompound("item")), 0, "Enchère terminée sans acheteur : " + itemName(l));
                remove(l.getString("id"));
            } else conclude(l, l.getString("b"), l.getString("bn"), l.getLong("bid"), true);
            changed = true;
        }
        if (changed) { Logic.dirty(); for (ServerPlayer p : Logic.server().getPlayerList().getPlayers()) sync(p); }
    }

    static void sync(ServerPlayer p) {
        String me = p.getStringUUID();
        CompoundTag t = new CompoundTag();
        t.put("list", listings().copy());
        t.put("mail", mail(me).copy());
        t.put("torate", m().getCompound("torate").getList(me, Tag.TAG_COMPOUND).copy());
        CompoundTag rs = new CompoundTag();
        CompoundTag all = rates();
        for (String k : all.getAllKeys()) rs.put(k, all.getCompound(k));
        t.put("rates", rs);
        t.putLong("now", System.currentTimeMillis());
        Net.to(p, new Net.Sync("market", t));
    }

    private static String clean(String s, int max) {
        s = s == null ? "" : s.replaceAll("[\\p{Cntrl}]", "").trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
}

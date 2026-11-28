package rebirth.plus.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.util.*;

/**
 * Les 3 metiers (Tech, Exploration, Nature) : niveau 1 -> 50, historique des gains, classement.
 * Equite : chaque metier compte en "valeur" (pieces equivalentes au cours de reference) pour que 1 h de jeu
 * rapporte a peu pres pareil quel que soit le metier.
 */
public final class Jobs {
    public static final String[] JOBS = {"tech", "explo", "nature"};
    /** valeur d'une unite de chaque monnaie, en "points de metier" (reglable : job_w_tech, job_w_explo, job_w_nature, en centiemes) */
    private static final int[] DEFAULT_W = {100, 100, 100};
    public static final int MAX_LEVEL = 50;

    private Jobs() {}

    static int idx(String job) { for (int i = 0; i < 3; i++) if (JOBS[i].equals(job)) return i; return -1; }

    static double weight(int i) {
        CompoundTag s = Logic.data().settings;
        String k = "job_w_" + JOBS[i];
        return (s.contains(k) ? s.getInt(k) : DEFAULT_W[i]) / 100.0;
    }

    /** points necessaires pour atteindre un niveau (niveau 1 = 0) : courbe douce, niveau 50 ~ 60 000 points */
    public static long need(int level) { return level <= 1 ? 0 : Math.round(25 * Math.pow(level - 1, 2)); }

    public static int level(long pts) {
        int l = 1;
        while (l < MAX_LEVEL && pts >= need(l + 1)) l++;
        return l;
    }

    static long today() { return System.currentTimeMillis() / 86_400_000L; }

    /** gain dans un metier (appele par Wallet / REBIRTH TECH) */
    public static void earn(UUID id, String job, long amount) {
        int i = idx(job);
        if (i < 0 || amount <= 0) return;
        PlayerData d = Logic.data().players.get(id);
        if (d == null) return;
        long pts = Math.round(amount * weight(i));
        int before = level(d.jobs.getLong(job));
        d.jobs.putLong(job, d.jobs.getLong(job) + pts);
        CompoundTag h = d.jobs.getCompound("h");
        String k = Long.toString(today());
        int[] day = h.contains(k) ? h.getIntArray(k) : new int[3];
        if (day.length < 3) day = Arrays.copyOf(day, 3);
        day[i] += (int) Math.min(Integer.MAX_VALUE - day[i], pts);
        h.put(k, new IntArrayTag(day));
        // on garde 30 jours
        List<String> keys = new ArrayList<>(h.getAllKeys());
        keys.sort(Comparator.comparingLong(Long::parseLong));
        while (keys.size() > 30) h.remove(keys.remove(0));
        d.jobs.put("h", h);
        Logic.dirty();
        int after = level(d.jobs.getLong(job));
        if (after > before) {
            ServerPlayer p = Logic.server().getPlayerList().getPlayer(id);
            if (p != null) levelUp(p, d, job, after);
        }
    }

    /** temps de jeu par metier (le metier "actif" = celui qui a rapporte dans les 5 dernieres minutes) */
    static final Map<UUID, long[]> LAST = new HashMap<>();

    static String name(String job) { return switch (job) { case "tech" -> "Ingénieur"; case "explo" -> "Explorateur"; default -> "Naturaliste"; }; }

    private static void levelUp(ServerPlayer p, PlayerData d, String job, int lv) {
        Logic.notify(p, "big", name(job) + " niveau " + lv, "Ouvre l'appli Métier pour voir tes récompenses", Wallet.color(job), Wallet.symbol(job));
        String title = switch (lv) {
            case 10 -> job + "_10";
            case 25 -> job + "_25";
            case 50 -> job + "_50";
            default -> null;
        };
        if (title != null && rebirth.plus.Catalog.TITLES.containsKey(title)) {
            d.titles.add(title);
            Logic.notify(p, "toast", "Nouveau titre", "« " + rebirth.plus.Catalog.TITLES.get(title).name() + " »", 0xC69BFF, "♔");
        }
        Logic.syncMe(p);
    }

    /** donnees de l'appli Metier : mes niveaux, historique 14 jours, classement de chaque metier */
    static void send(ServerPlayer p) {
        PlayerData me = Logic.pd(p);
        CompoundTag t = new CompoundTag();
        for (String j : JOBS) {
            CompoundTag c = new CompoundTag();
            long pts = me.jobs.getLong(j);
            int lv = level(pts);
            c.putLong("pts", pts); c.putInt("lv", lv); c.putLong("cur", need(lv)); c.putLong("next", lv >= MAX_LEVEL ? need(lv) : need(lv + 1));
            // classement
            List<Map.Entry<UUID, PlayerData>> all = new ArrayList<>(Logic.data().players.entrySet());
            all.sort((a, b) -> Long.compare(b.getValue().jobs.getLong(j), a.getValue().jobs.getLong(j)));
            ListTag lb = new ListTag();
            int rank = 0;
            for (int i = 0; i < all.size(); i++) {
                PlayerData pd = all.get(i).getValue();
                if (all.get(i).getKey().equals(p.getUUID())) rank = i + 1;
                if (i < 10 && pd.jobs.getLong(j) > 0) {
                    CompoundTag e = new CompoundTag();
                    e.putString("n", pd.name); e.putLong("p", pd.jobs.getLong(j)); e.putInt("l", level(pd.jobs.getLong(j)));
                    lb.add(e);
                }
            }
            c.put("lb", lb);
            c.putInt("rank", rank);
            t.put(j, c);
        }
        // historique 14 jours
        CompoundTag h = me.jobs.getCompound("h");
        ListTag hist = new ListTag();
        long today = today();
        for (long dday = today - 13; dday <= today; dday++) {
            int[] v = h.contains(Long.toString(dday)) ? h.getIntArray(Long.toString(dday)) : new int[3];
            hist.add(new IntArrayTag(v.length < 3 ? Arrays.copyOf(v, 3) : v));
        }
        t.put("hist", hist);
        // equite : gain moyen par joueur et par jour sur 7 jours, pour chaque metier (affiche aussi au tel admin)
        t.put("avg", averages());
        Net.to(p, new Net.Sync("jobs", t));
    }

    /** moyenne des points gagnes par jour actif, par metier, sur les 7 derniers jours (tous les joueurs) */
    public static IntArrayTag averages() {
        long[] sum = new long[3]; long[] n = new long[3];
        long today = today();
        for (PlayerData d : Logic.data().players.values()) {
            CompoundTag h = d.jobs.getCompound("h");
            for (long dday = today - 6; dday <= today; dday++) {
                String k = Long.toString(dday);
                if (!h.contains(k)) continue;
                int[] v = h.getIntArray(k);
                for (int i = 0; i < Math.min(3, v.length); i++) if (v[i] > 0) { sum[i] += v[i]; n[i]++; }
            }
        }
        int[] out = new int[3];
        for (int i = 0; i < 3; i++) out[i] = n[i] == 0 ? 0 : (int) (sum[i] / n[i]);
        return new IntArrayTag(out);
    }
}

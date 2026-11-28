package rebirth.plus.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import rebirth.plus.RebirthPlus;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Photos (appli Photo + Paint) et reseau social REBIRTH.
 * Les images sont des PNG reduits gardes dans le dossier du monde (rebirthplus_photos/), les infos dans social.dat.
 */
public final class PhotoServer {
    public static final int MAX_BYTES = 30000, PER_PLAYER = 50, MAX_POSTS = 300;

    public record Photo(String id, String owner, String ownerName, long time, boolean gallery) {}

    public static final class Post {
        public String id, author, authorName, text, photo;
        public long time;
        public final Set<String> likes = new LinkedHashSet<>();
        public final List<String[]> comments = new ArrayList<>(); // {nom, texte, uuid}
        public final Set<String> reports = new LinkedHashSet<>();
        /** v7 : story (24 h) et qui l'a vue */
        public boolean story;
        public final Set<String> views = new LinkedHashSet<>();
    }

    static final Map<String, Photo> PHOTOS = new LinkedHashMap<>();
    static final List<Post> POSTS = new ArrayList<>();
    /** v4.1 : photos qui sont des videos de 5 s (fichier .rbv a cote de la miniature .png) */
    static final Set<String> VIDEOS = new HashSet<>();
    public static final int VIDEO_MAX = 12_000_000, PHOTO_HD_MAX = 1_500_000;
    private static final Map<String, Object[]> UPLOADS = new HashMap<>();
    private static final Map<String, byte[]> THUMBS = new HashMap<>(); // cle -> {ByteArrayOutputStream, thumb, n, recu, uuid}

    public static boolean isVideo(String id) { load(); return VIDEOS.contains(id); }

    public static Post postById(String id) { for (Post p : POSTS) if (p.id.equals(id)) return p; return null; }
    /** uuid -> abonnements (uuid) */
    static final Map<String, Set<String>> FOLLOWS = new HashMap<>();
    private static boolean loaded = false, dirty = false;

    private PhotoServer() {}

    // ------------------------------------------------------------------ fichiers
    private static Path dir() {
        Path p = Logic.server().getWorldPath(LevelResource.ROOT).resolve("rebirthplus_photos");
        try { Files.createDirectories(p); } catch (IOException ignored) {}
        return p;
    }

    private static Path vfile(String id) { return dir().resolve(id.replaceAll("[^a-z0-9]", "") + ".rbv"); }

    private static Path hdfile(String id) { return dir().resolve(id.replaceAll("[^a-z0-9]", "") + ".jpg"); }
    private static Path vhfile(String id) { return dir().resolve(id.replaceAll("[^a-z0-9]", "") + ".rbh"); }

    /** envoi d'un gros fichier au client, en morceaux (les paquets serveur -> client sont limites) */
    private static void sendChunks(ServerPlayer p, String key, byte[] bytes) {
        int part = 30_000, total = Math.max(1, (bytes.length + part - 1) / part);
        for (int i = 0; i < total; i++)
            Net.to(p, new Net.Chunk(key, i, total, Arrays.copyOfRange(bytes, i * part, Math.min(bytes.length, (i + 1) * part))));
    }

    private static void deleteFiles(String id) {
        try { Files.deleteIfExists(file(id)); Files.deleteIfExists(vfile(id)); Files.deleteIfExists(hdfile(id)); Files.deleteIfExists(vhfile(id)); } catch (IOException ignored) {}
        VIDEOS.remove(id);
    }

    private static Path file(String id) { return dir().resolve(id.replaceAll("[^a-z0-9]", "") + ".png"); }

    static void load() {
        if (loaded) return;
        loaded = true;
        PHOTOS.clear(); POSTS.clear(); FOLLOWS.clear(); VIDEOS.clear();
        try {
            Path f = dir().resolve("social.dat");
            if (!Files.exists(f)) return;
            CompoundTag t = NbtIo.readCompressed(f.toFile());
            for (Tag x : t.getList("photos", Tag.TAG_COMPOUND)) {
                CompoundTag p = (CompoundTag) x;
                PHOTOS.put(p.getString("id"), new Photo(p.getString("id"), p.getString("o"), p.getString("on"), p.getLong("t"), p.getBoolean("g")));
            }
            for (Tag x : t.getList("posts", Tag.TAG_COMPOUND)) {
                CompoundTag p = (CompoundTag) x;
                Post po = new Post();
                po.id = p.getString("id"); po.author = p.getString("a"); po.authorName = p.getString("an"); po.text = p.getString("x");
                po.photo = p.getString("ph"); po.time = p.getLong("t");
                for (Tag l : p.getList("likes", Tag.TAG_STRING)) po.likes.add(l.getAsString());
                for (Tag l : p.getList("rep", Tag.TAG_STRING)) po.reports.add(l.getAsString());
                po.story = p.getBoolean("st");
                for (Tag l : p.getList("vw", Tag.TAG_STRING)) po.views.add(l.getAsString());
                for (Tag c : p.getList("com", Tag.TAG_COMPOUND)) { CompoundTag cc = (CompoundTag) c; po.comments.add(new String[]{cc.getString("n"), cc.getString("x"), cc.getString("u")}); }
                POSTS.add(po);
            }
            for (Tag v : t.getList("videos", Tag.TAG_STRING)) VIDEOS.add(v.getAsString());
            CompoundTag fo = t.getCompound("follows");
            for (String k : fo.getAllKeys()) {
                Set<String> s = new LinkedHashSet<>();
                for (Tag l : fo.getList(k, Tag.TAG_STRING)) s.add(l.getAsString());
                FOLLOWS.put(k, s);
            }
        } catch (Exception e) {
            RebirthPlus.LOG.error("Lecture de social.dat impossible", e);
        }
    }

    public static void save() {
        if (!loaded || !dirty) return;
        dirty = false;
        CompoundTag t = new CompoundTag();
        ListTag pl = new ListTag();
        for (Photo p : PHOTOS.values()) {
            CompoundTag c = new CompoundTag();
            c.putString("id", p.id()); c.putString("o", p.owner()); c.putString("on", p.ownerName()); c.putLong("t", p.time()); c.putBoolean("g", p.gallery());
            pl.add(c);
        }
        t.put("photos", pl);
        ListTag po = new ListTag();
        for (Post p : POSTS) po.add(postTag(p, true));
        t.put("posts", po);
        CompoundTag fo = new CompoundTag();
        FOLLOWS.forEach((k, v) -> { ListTag l = new ListTag(); v.forEach(s -> l.add(StringTag.valueOf(s))); fo.put(k, l); });
        t.put("follows", fo);
        ListTag vl = new ListTag();
        VIDEOS.forEach(v -> vl.add(StringTag.valueOf(v)));
        t.put("videos", vl);
        try { NbtIo.writeCompressed(t, dir().resolve("social.dat").toFile()); } catch (IOException e) { RebirthPlus.LOG.error("Sauvegarde de social.dat impossible", e); }
    }

    /** a appeler a l'arret du serveur : on oublie tout (un autre monde peut etre charge ensuite) */
    public static void unload() { save(); loaded = false; PHOTOS.clear(); POSTS.clear(); FOLLOWS.clear(); VIDEOS.clear(); UPLOADS.clear(); }

    private static void dirty() { dirty = true; }

    private static String newId() {
        String id;
        do { id = Long.toString(Math.abs(new Random().nextLong()), 36); if (id.length() > 11) id = id.substring(0, 11); } while (PHOTOS.containsKey(id));
        return id;
    }

    // ------------------------------------------------------------------ actions
    static void handle(ServerPlayer p, PlayerData d, String action, CompoundTag a) {
        load();
        String me = p.getStringUUID();
        boolean op = p.hasPermissions(2);
        switch (action) {
            case "photo_up" -> upload(p, d, a.getByteArray("png"), a.getBoolean("paint"), a.getString("print"));
            case "video_get" -> {
                String id = a.getString("id");
                if (!VIDEOS.contains(id)) return;
                try {
                    CompoundTag t = new CompoundTag();
                    t.putString("id", id); t.putByteArray("b", Files.readAllBytes(vfile(id)));
                    Net.to(p, new Net.Sync("video", t));
                } catch (IOException ignored) {}
            }
            case "video_up", "blob_up" -> videoPart(p, d, a);
            case "photo_hd" -> {
                String id = a.getString("id");
                if (!PHOTOS.containsKey(id)) return;
                try { if (Files.exists(hdfile(id))) sendChunks(p, "hd:" + id, Files.readAllBytes(hdfile(id))); } catch (IOException ignored) {}
            }
            case "video_hd" -> {
                String id = a.getString("id");
                if (!VIDEOS.contains(id)) return;
                try { if (Files.exists(vhfile(id))) sendChunks(p, "vh:" + id, Files.readAllBytes(vhfile(id))); } catch (IOException ignored) {}
            }
            case "photo_list" -> Net.to(p, new Net.Sync("photos", gallery(me)));
            case "photo_get" -> {
                String id = a.getString("id");
                if (!PHOTOS.containsKey(id)) return;
                try {
                    CompoundTag t = new CompoundTag();
                    t.putString("id", id); t.putByteArray("png", Files.readAllBytes(file(id)));
                    if (VIDEOS.contains(id)) t.putBoolean("video", true);
                    if (Files.exists(hdfile(id))) t.putBoolean("hd", true);
                    if (Files.exists(vhfile(id))) t.putBoolean("vhd", true);
                    Net.to(p, new Net.Sync("photo", t));
                } catch (IOException ignored) {}
            }
            case "photo_del" -> {
                Photo ph = PHOTOS.get(a.getString("id"));
                if (ph == null || !(ph.owner().equals(me) || op)) return;
                boolean used = false;
                for (Post po : POSTS) if (ph.id().equals(po.photo)) used = true;
                if (used) PHOTOS.put(ph.id(), new Photo(ph.id(), ph.owner(), ph.ownerName(), ph.time(), false));
                else { PHOTOS.remove(ph.id()); deleteFiles(ph.id()); }
                dirty();
                Net.to(p, new Net.Sync("photos", gallery(me)));
            }
            case "print" -> {
                Photo ph = PHOTOS.get(a.getString("id"));
                if (ph == null || !ph.owner().equals(me)) return;
                givePainting(p, ph.id(), a.getString("size"));
            }
            case "soc_sync" -> Net.to(p, new Net.Sync("social", social(p)));
            case "soc_post" -> {
                String text = clean(a.getString("text"), 200);
                String photo = a.getString("photo");
                if (!photo.isEmpty() && (!PHOTOS.containsKey(photo) || !PHOTOS.get(photo).owner().equals(me))) photo = "";
                if (text.isEmpty() && photo.isEmpty()) return;
                Post po = new Post();
                po.id = newId(); po.author = me; po.authorName = d.name; po.text = text; po.photo = photo; po.time = System.currentTimeMillis();
                po.story = a.getBoolean("story");
                // v7 : les stories de plus de 24 h disparaissent
                long old = System.currentTimeMillis() - 86_400_000L;
                POSTS.removeIf(x -> x.story && x.time < old);
                // concours en cours : la publication avec #concours devient une participation (avec la position pour la construction)
                if (!po.story && Contests.entry(p, po)) po.text = clean(po.text, 240);
                POSTS.add(0, po);
                while (POSTS.size() > MAX_POSTS) POSTS.remove(POSTS.size() - 1);
                dirty();
                Logic.addXp(p, 10, "post");
                for (ServerPlayer o : Logic.server().getPlayerList().getPlayers())
                    if (FOLLOWS.getOrDefault(o.getStringUUID(), Set.of()).contains(me))
                        Logic.notify(o, "toast", d.name + (po.story ? " a publié une story" : " a publié"), text.isEmpty() ? "Une nouvelle photo" : text, 0x1DA1F2, "✎");
                broadcast();
            }
            case "soc_like" -> {
                Post po = post(a.getString("id"));
                if (po == null) return;
                if (!po.likes.remove(me)) {
                    po.likes.add(me);
                    ServerPlayer au = player(po.author);
                    if (au != null && !po.author.equals(me)) Logic.notify(au, "toast", "♥ " + d.name, "aime ta publication", 0xFF3B6B, "♥");
                }
                dirty(); broadcast();
            }
            case "soc_comment" -> {
                Post po = post(a.getString("id"));
                String text = clean(a.getString("text"), 120);
                if (po == null || text.isEmpty()) return;
                po.comments.add(new String[]{d.name, text, me});
                while (po.comments.size() > 40) po.comments.remove(0);
                ServerPlayer au = player(po.author);
                if (au != null && !po.author.equals(me)) Logic.notify(au, "toast", d.name + " a commenté", text, 0x1DA1F2, "💬");
                dirty(); broadcast();
            }
            case "soc_view" -> {
                Post po = post(a.getString("id"));
                if (po == null || !po.story || po.author.equals(me) || !po.views.add(me)) return;
                dirty();
                ServerPlayer au = player(po.author);
                if (au != null) Net.to(au, new Net.Sync("social", social(au)));
            }
            case "soc_report" -> {
                Post po = post(a.getString("id"));
                if (po == null || po.author.equals(me)) return;
                po.reports.add(me);
                dirty();
                AdminLog.log(d.name + " signale la publication " + po.id + " de " + po.authorName + " : " + po.text);
                for (ServerPlayer o : Logic.server().getPlayerList().getPlayers())
                    if (o.hasPermissions(2)) Logic.notify(o, "toast", "Publication signalée", po.authorName + " : " + po.text, 0xFF9F0A, "⚑");
                Logic.notify(p, "toast", "Merci !", "L'admin va regarder cette publication", 0xFF9F0A, "⚑");
                broadcast();
            }
            case "soc_del" -> {
                Post po = post(a.getString("id"));
                if (po == null || !(po.author.equals(me) || op)) return;
                POSTS.remove(po);
                if (op && !po.author.equals(me)) AdminLog.log(d.name + " supprime la publication de " + po.authorName + " : " + po.text);
                dirty(); broadcast();
            }
            case "soc_follow" -> {
                String who = a.getString("uuid");
                if (who.equals(me) || who.isEmpty()) return;
                Set<String> s = FOLLOWS.computeIfAbsent(me, k -> new LinkedHashSet<>());
                if (!s.remove(who)) {
                    s.add(who);
                    ServerPlayer w = player(who);
                    if (w != null) Logic.notify(w, "toast", "Nouvel abonné", d.name + " s'abonne à toi", 0x1DA1F2, "☺");
                }
                dirty(); broadcast();
            }
            default -> {}
        }
    }

    private static String clean(String s, int max) {
        s = s == null ? "" : s.replaceAll("[\\p{Cntrl}§]", "").trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static Post post(String id) {
        for (Post p : POSTS) if (p.id.equals(id)) return p;
        return null;
    }

    private static ServerPlayer player(String uuid) {
        try { return Logic.server().getPlayerList().getPlayer(UUID.fromString(uuid)); } catch (Exception e) { return null; }
    }

    private static void upload(ServerPlayer p, PlayerData d, byte[] png, boolean paint, String print) { upload(p, d, png, paint, print, null); }

    /** morceau de video (envoyee en plusieurs fois : les paquets client -> serveur sont limites a 32 Ko) */
    private static void videoPart(ServerPlayer p, PlayerData d, CompoundTag a) {
        String key = p.getStringUUID() + ":" + a.getString("k");
        if ("thumb".equals(a.getString("kind"))) {
            byte[] th = a.getByteArray("thumb");
            if (th.length <= MAX_BYTES) { THUMBS.keySet().removeIf(k -> k.startsWith(p.getStringUUID() + ":")); THUMBS.put(key, th); }
            return;
        }
        int i = a.getInt("i"), n = a.getInt("n");
        if (n < 1 || n > 500 || i < 0 || i >= n) return;
        Object[] u = UPLOADS.get(key);
        if (i == 0) {
            UPLOADS.keySet().removeIf(k -> k.startsWith(p.getStringUUID() + ":"));
            byte[] th = a.contains("thumb") ? a.getByteArray("thumb") : THUMBS.remove(key);
            u = new Object[]{new java.io.ByteArrayOutputStream(), th, n, 0, a.getString("kind")};
            UPLOADS.put(key, u);
        }
        if (u == null || (int) u[3] != i) { UPLOADS.remove(key); return; }
        java.io.ByteArrayOutputStream bo = (java.io.ByteArrayOutputStream) u[0];
        byte[] b = a.getByteArray("b");
        if (bo.size() + b.length > VIDEO_MAX) { UPLOADS.remove(key); Logic.notify(p, "toast", "Vidéo refusée", "Vidéo trop lourde", 0xFF5A5A, "✖"); return; }
        bo.write(b, 0, b.length);
        u[3] = i + 1;
        if (i + 1 < n) return;
        UPLOADS.remove(key);
        byte[] all = bo.toByteArray();
        String kind = (String) u[4];
        if ("photo".equals(kind)) {
            // photo HD (JPEG 1280x720) + miniature PNG
            try {
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(all));
                if (img == null || img.getWidth() > 1920 || img.getHeight() > 1080 || all.length > PHOTO_HD_MAX) throw new IOException("image");
            } catch (IOException e) { Logic.notify(p, "toast", "Photo refusée", "Image illisible", 0xFF5A5A, "✖"); return; }
            upload(p, d, (byte[]) u[1], false, "", null, all, null);
            return;
        }
        // video : [taille][petite video RBV1][taille][video HD RBV1] (ou ancien format : petite video seule)
        byte[] lo = all, hi = null;
        try (var in = new java.io.DataInputStream(new ByteArrayInputStream(all))) {
            if ("video2".equals(kind)) {
                lo = new byte[in.readInt()]; in.readFully(lo);
                hi = new byte[in.readInt()]; in.readFully(hi);
            }
            for (byte[] x : hi == null ? new byte[][]{lo} : new byte[][]{lo, hi}) {
                var v = new java.io.DataInputStream(new ByteArrayInputStream(x));
                if (v.readInt() != 0x52425631) throw new IOException("format");
                v.readInt();
                int frames = v.readInt();
                if (frames < 1 || frames > 200) throw new IOException("images");
            }
        } catch (Exception e) { Logic.notify(p, "toast", "Vidéo refusée", "Fichier illisible", 0xFF5A5A, "✖"); return; }
        upload(p, d, (byte[]) u[1], false, "", lo, null, hi);
    }

    private static String upload(ServerPlayer p, PlayerData d, byte[] png, boolean paint, String print, byte[] video) { return upload(p, d, png, paint, print, video, null, null); }

    private static String upload(ServerPlayer p, PlayerData d, byte[] png, boolean paint, String print, byte[] video, byte[] hd, byte[] videoHd) {
        if (png == null || png.length < 20 || png.length > MAX_BYTES) { Logic.notify(p, "toast", "Photo refusée", "Image trop lourde", 0xFF5A5A, "✖"); return null; }
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
            if (img == null || img.getWidth() > 256 || img.getHeight() > 256) throw new IllegalArgumentException();
        } catch (Exception e) {
            Logic.notify(p, "toast", "Photo refusée", "Image illisible", 0xFF5A5A, "✖");
            return null;
        }
        String me = p.getStringUUID();
        // 50 photos max dans la galerie : la plus ancienne part
        List<Photo> mine = new ArrayList<>();
        for (Photo ph : PHOTOS.values()) if (ph.owner().equals(me) && ph.gallery()) mine.add(ph);
        while (mine.size() >= PER_PLAYER) {
            Photo old = mine.remove(0);
            boolean used = false;
            for (Post po : POSTS) if (old.id().equals(po.photo)) used = true;
            if (used) PHOTOS.put(old.id(), new Photo(old.id(), old.owner(), old.ownerName(), old.time(), false));
            else { PHOTOS.remove(old.id()); deleteFiles(old.id()); }
        }
        String id = newId();
        try {
            Files.write(file(id), png);
            if (video != null) { Files.write(vfile(id), video); VIDEOS.add(id); }
            if (videoHd != null) Files.write(vhfile(id), videoHd);
            if (hd != null) Files.write(hdfile(id), hd);
        } catch (IOException e) { Logic.notify(p, "toast", "Photo perdue", "Écriture impossible sur le serveur", 0xFF5A5A, "✖"); return null; }
        PHOTOS.put(id, new Photo(id, me, d.name, System.currentTimeMillis(), true));
        dirty();
        if (!print.isEmpty()) givePainting(p, id, print);
        else Logic.notify(p, "toast", video != null ? "Vidéo enregistrée" : paint ? "Dessin enregistré" : "Photo enregistrée", "Dans ta galerie (" + (mine.size() + 1) + " / " + PER_PLAYER + ")", 0xF97316, paint ? "✎" : "◉");
        Net.to(p, new Net.Sync("photos", gallery(me)));
        return id;
    }

    /** tailles de tableau proposees (largeur x hauteur en blocs) */
    public static final String[] SIZES = {"1x1", "2x1", "2x2", "3x2", "4x2", "4x3"};

    private static void givePainting(ServerPlayer p, String photo, String size) {
        if (!Arrays.asList(SIZES).contains(size)) size = "2x1";
        ItemStack st = new ItemStack(RebirthPlus.PAINTING.get());
        CompoundTag t = st.getOrCreateTag();
        t.putString("photo", photo);
        t.putInt("w", size.charAt(0) - '0'); t.putInt("h", size.charAt(2) - '0');
        if (!p.getInventory().add(st)) p.drop(st, false);
        Logic.notify(p, "toast", "Tableau imprimé", "Taille " + size.replace('x', '×') + " — pose-le sur un mur", 0xF97316, "▣");
    }

    static CompoundTag gallery(String me) {
        ListTag l = new ListTag();
        List<Photo> mine = new ArrayList<>();
        for (Photo ph : PHOTOS.values()) if (ph.owner().equals(me) && ph.gallery()) mine.add(ph);
        Collections.reverse(mine);
        for (Photo ph : mine) {
            CompoundTag c = new CompoundTag();
            c.putString("id", ph.id()); c.putLong("t", ph.time());
            l.add(c);
        }
        CompoundTag t = new CompoundTag();
        t.put("list", l);
        t.putInt("max", PER_PLAYER);
        return t;
    }

    private static CompoundTag postTag(Post p, boolean full) {
        CompoundTag c = new CompoundTag();
        c.putString("id", p.id); c.putString("a", p.author); c.putString("an", p.authorName); c.putString("x", p.text);
        c.putString("ph", p.photo == null ? "" : p.photo); c.putLong("t", p.time);
        ListTag lk = new ListTag();
        p.likes.forEach(s -> lk.add(StringTag.valueOf(s)));
        c.put("likes", lk);
        ListTag cm = new ListTag();
        List<String[]> com = full ? p.comments : p.comments.subList(Math.max(0, p.comments.size() - 20), p.comments.size());
        for (String[] x : com) { CompoundTag cc = new CompoundTag(); cc.putString("n", x[0]); cc.putString("x", x[1]); cc.putString("u", x[2]); cm.add(cc); }
        c.put("com", cm);
        if (p.story) { c.putBoolean("st", true); ListTag vw = new ListTag(); p.views.forEach(s -> vw.add(StringTag.valueOf(s))); c.put("vw", vw); }
        if (full) { ListTag rp = new ListTag(); p.reports.forEach(s -> rp.add(StringTag.valueOf(s))); c.put("rep", rp); }
        else c.putInt("rep", p.reports.size());
        return c;
    }

    static CompoundTag social(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag();
        int nPosts = 0;
        long dayAgo = System.currentTimeMillis() - 86_400_000L;
        for (Post po : POSTS) {
            if (po.story) { if (po.time >= dayAgo) l.add(postTag(po, false)); continue; }
            if (nPosts++ < 80) l.add(postTag(po, false));
        }
        t.put("posts", l);
        // profils : nom, uuid, abonnes, abonnements
        CompoundTag pr = new CompoundTag();
        for (Map.Entry<UUID, PlayerData> e : Logic.data().players.entrySet()) {
            String u = e.getKey().toString();
            CompoundTag c = new CompoundTag();
            c.putString("n", e.getValue().name);
            int followers = 0;
            for (Set<String> s : FOLLOWS.values()) if (s.contains(u)) followers++;
            c.putInt("fr", followers);
            c.putInt("fg", FOLLOWS.getOrDefault(u, Set.of()).size());
            c.putInt("lv", e.getValue().level);
            c.putString("ti", e.getValue().title);
            pr.put(u, c);
        }
        t.put("profiles", pr);
        ListTag mine = new ListTag();
        FOLLOWS.getOrDefault(p.getStringUUID(), Set.of()).forEach(s -> mine.add(StringTag.valueOf(s)));
        t.put("following", mine);
        t.putString("me", p.getStringUUID());
        return t;
    }

    private static void broadcast() {
        for (ServerPlayer o : Logic.server().getPlayerList().getPlayers()) Net.to(o, new Net.Sync("social", social(o)));
    }

    // ------------------------------------------------------------------ admin (telephone admin)
    /** publication automatique du serveur (ex. gros gain au casino) */
    public static void systemPost(String text) {
        load();
        Post po = new Post();
        po.id = newId(); po.author = "rebirth"; po.authorName = "REBIRTH Casino"; po.text = clean(text, 200); po.photo = ""; po.time = System.currentTimeMillis();
        POSTS.add(0, po);
        while (POSTS.size() > MAX_POSTS) POSTS.remove(POSTS.size() - 1);
        dirty();
        broadcast();
    }

    public static List<Post> posts() { load(); return POSTS; }

    public static void adminDelete(String id) {
        load();
        POSTS.removeIf(p -> p.id.equals(id));
        dirty(); broadcast();
    }

    public static int photoCount() { load(); return PHOTOS.size(); }

    /** une photo de ce joueur (la plus recente), ou null */
    public static String lastPhoto(String uuid) {
        load();
        String last = null;
        for (Photo p : PHOTOS.values()) if (p.owner().equals(uuid)) last = p.id();
        return last;
    }
}

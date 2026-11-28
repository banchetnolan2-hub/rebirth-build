package rebirth.plus.server;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.util.*;

/**
 * Grande aventure de l'Exploration :
 * - tours flottantes (une par case de 1500 blocs, entre Y 180 et 250) : on n'y entre qu'en EXPEDITION ;
 *   une tour terminee l'est pour tout le serveur ;
 * - 4 lieux legendaires uniques (arbre geant, lac de cristal, epave de vaisseau, statue colossale) :
 *   annonce a tout le serveur pour le premier qui les trouve.
 */
public final class Adventure {
    public static final int CELL = 1500, SHIELD = 22;
    public static final String[] LEGENDS = {"Arbre géant ancien", "Lac de cristal", "Épave de vaisseau", "Statue colossale"};

    private Adventure() {}

    static CompoundTag a() { return Logic.data().adventure; }

    static long seed() { return Logic.server().overworld().getSeed(); }

    // ------------------------------------------------------------------ tours
    /** centre de la tour de la case (cx, cz) */
    public static BlockPos towerPos(int cx, int cz) {
        Random r = new Random(seed() * 31 + cx * 341873128712L + cz * 132897987541L);
        int x = cx * CELL + 250 + r.nextInt(CELL - 500), z = cz * CELL + 250 + r.nextInt(CELL - 500);
        return new BlockPos(x, 180 + r.nextInt(70), z);
    }

    static String towerId(int cx, int cz) { return "t" + cx + "_" + cz; }

    static CompoundTag towers() { CompoundTag t = a().getCompound("towers"); a().put("towers", t); return t; }

    /** tour la plus proche du point, dans les cases voisines */
    static Object[] nearestTower(double x, double z) {
        int cx = Math.floorDiv((int) x, CELL), cz = Math.floorDiv((int) z, CELL);
        Object[] best = null;
        double bd = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (towers().getCompound(towerId(cx + dx, cz + dz)).getBoolean("skip")) continue;
            BlockPos p = towerPos(cx + dx, cz + dz);
            double d = Math.hypot(p.getX() - x, p.getZ() - z);
            if (d < bd) { bd = d; best = new Object[]{towerId(cx + dx, cz + dz), p, d}; }
        }
        return best;
    }

    // ------------------------------------------------------------------ lieux legendaires
    public static BlockPos legendXZ(int type) {
        CompoundTag o = legends().getCompound("l" + type);
        if (o.contains("ox")) return new BlockPos(o.getInt("ox"), 0, o.getInt("oz"));
        return legendBase(type, 0);
    }

    /** position d'origine, decalee de 350 blocs vers l'exterieur a chaque essai si l'endroit est deja occupe */
    static BlockPos legendBase(int type, int tries) {
        Random r = new Random(seed() * 7 + type * 9_871_313L);
        double ang = type * Math.PI / 2 + r.nextDouble() * 1.2 - 0.6;
        int dist = 1800 + r.nextInt(2400) + tries * 350;
        return new BlockPos((int) Math.round(Math.cos(ang) * dist), 0, (int) Math.round(Math.sin(ang) * dist));
    }

    /** des constructions de joueurs a moins de 48 blocs ? (blocs avec inventaire hors coffres de structure, machines de mods, panneaux, lits) */
    static boolean occupied(ServerLevel l, BlockPos c) {
        int r = 3;
        for (int cx = (c.getX() >> 4) - r; cx <= (c.getX() >> 4) + r; cx++)
            for (int cz = (c.getZ() >> 4) - r; cz <= (c.getZ() >> 4) + r; cz++) {
                if (!l.hasChunk(cx, cz)) continue;
                for (net.minecraft.world.level.block.entity.BlockEntity be : l.getChunk(cx, cz).getBlockEntities().values()) {
                    if (be instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity rc) {
                        if (rc.saveWithoutMetadata().contains("LootTable")) continue; // coffre de structure jamais ouvert
                        return true;
                    }
                    var key = net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
                    if (key == null) continue;
                    if (!key.getNamespace().equals("minecraft")) return true;
                    String k = key.getPath();
                    if (k.contains("furnace") || k.equals("smoker") || k.contains("sign") || k.equals("bed") || k.equals("brewing_stand") || k.equals("enchanting_table") || k.equals("hopper")) return true;
                }
            }
        return false;
    }

    static CompoundTag legends() { CompoundTag t = a().getCompound("legends"); a().put("legends", t); return t; }

    // ------------------------------------------------------------------ chaque seconde, pour chaque joueur
    static void second(ServerPlayer p, PlayerData d) {
        if (p.level().dimension() != Level.OVERWORLD) return;
        ServerLevel l = p.serverLevel();
        // tours : construction quand on approche, reperage, bouclier
        Object[] t = nearestTower(p.getX(), p.getZ());
        if (t != null) {
            String id = (String) t[0];
            BlockPos c = (BlockPos) t[1];
            double dist = (double) t[2];
            CompoundTag tw = towers().getCompound(id);
            if (dist < 220 && !tw.getBoolean("built") && occupied(l, c)) {
                // monde deja cree : une base de joueur est dessous -> pas de tour dans cette case
                tw.putBoolean("skip", true); towers().put(id, tw); Logic.dirty();
                rebirth.plus.RebirthPlus.LOG.info("[REBIRTH+] tour " + id + " annulee (constructions de joueurs dessous)");
            } else if (dist < 220 && !tw.getBoolean("built")) {
                Builds.Tower b = Builds.tower(l, c, seed() ^ id.hashCode());
                Builds.fillTowerChest(l, b.chest(), seed() ^ id.hashCode() * 3L);
                tw.putBoolean("built", true);
                tw.putInt("x", c.getX()); tw.putInt("y", c.getY()); tw.putInt("z", c.getZ());
                tw.putInt("cx", b.chest().getX()); tw.putInt("cy", b.chest().getY()); tw.putInt("cz", b.chest().getZ());
                towers().put(id, tw);
                Logic.dirty();
            }
            if (dist < 320 && !tw.getBoolean("skip") && addKnown(d, "towers", id)) {
                Logic.notify(p, "big", "TOUR FLOTTANTE REPÉRÉE", tw.getBoolean("done") ? "Déjà conquise par " + tw.getString("by") : "Crée une expédition pour y entrer (appli Explo)", 0xA78BFA, "✧");
            }
        }
        // lieux legendaires
        for (int i = 0; i < 4; i++) {
            BlockPos xz = legendXZ(i);
            double dist = Math.hypot(xz.getX() - p.getX(), xz.getZ() - p.getZ());
            if (dist > 140) continue;
            CompoundTag lg = legends().getCompound("l" + i);
            if (!lg.getBoolean("built")) {
                l.getChunk(xz.getX() >> 4, xz.getZ() >> 4);
                // monde deja cree : on ne construit jamais sur une base de joueur -> on deplace le lieu plus loin
                if (occupied(l, xz)) {
                    int tries = lg.getInt("tries") + 1;
                    BlockPos nx = legendBase(i, tries);
                    lg.putInt("tries", tries); lg.putInt("ox", nx.getX()); lg.putInt("oz", nx.getZ());
                    legends().put("l" + i, lg);
                    Logic.dirty();
                    rebirth.plus.RebirthPlus.LOG.info("[REBIRTH+] lieu legendaire " + i + " deplace (constructions de joueurs) vers " + nx.getX() + " " + nx.getZ());
                    continue;
                }
                int y = l.getHeight(Heightmap.Types.WORLD_SURFACE_WG, xz.getX(), xz.getZ());
                if (y <= l.getMinBuildHeight() + 2) continue;
                Builds.legend(l, i, new BlockPos(xz.getX(), y, xz.getZ()), seed() + i);
                lg.putBoolean("built", true); lg.putInt("y", y);
                legends().put("l" + i, lg);
                Logic.dirty();
            }
            if (dist < 30 && addKnown(d, "legends", "l" + i)) {
                if (!lg.contains("first")) {
                    lg.putString("first", d.name);
                    lg.putLong("t", System.currentTimeMillis());
                    legends().put("l" + i, lg);
                    Logic.dirty();
                    for (ServerPlayer o : Logic.server().getPlayerList().getPlayers())
                        Logic.notify(o, "big", "★ LIEU LÉGENDAIRE DÉCOUVERT ★", d.name + " a trouvé : " + LEGENDS[i], 0xFFD166, "★");
                    Logic.server().getPlayerList().broadcastSystemMessage(net.minecraft.network.chat.Component.literal("★ " + d.name + " a découvert un lieu légendaire : " + LEGENDS[i] + " !").withStyle(net.minecraft.ChatFormatting.GOLD), false);
                    Explore.gainPublic(p, 500, "Lieu légendaire : " + LEGENDS[i]);
                } else {
                    Logic.notify(p, "big", "LIEU LÉGENDAIRE", LEGENDS[i] + " (découvert par " + lg.getString("first") + ")", 0xFFD166, "★");
                    Explore.gainPublic(p, 60, "Visite : " + LEGENDS[i]);
                }
            }
        }
    }

    private static boolean addKnown(PlayerData d, String key, String id) {
        ListTag l = d.explore.getList(key, Tag.TAG_STRING);
        for (Tag x : l) if (x.getAsString().equals(id)) return false;
        l.add(StringTag.valueOf(id));
        d.explore.put(key, l);
        Logic.dirty();
        return true;
    }

    /** point de montee d'une tour (au sol, 20 blocs au nord du centre) */
    public static BlockPos beam(BlockPos c) { return new BlockPos(c.getX(), 0, c.getZ() - 20); }

    /** bouclier des tours + rayon de montee : appele toutes les 5 ticks pour chaque joueur */
    static void shield(ServerPlayer p) {
        if (p.level().dimension() != Level.OVERWORLD || p.isSpectator()) return;
        Object[] t = nearestTower(p.getX(), p.getZ());
        if (t == null) return;
        String id = (String) t[0];
        BlockPos c = (BlockPos) t[1];
        // rayon de montee : un membre de l'expedition qui se tient au point de montee est emmene sur l'ile
        BlockPos b = beam(c);
        if (p.getY() < c.getY() - 2 && Math.hypot(p.getX() - b.getX() - 0.5, p.getZ() - b.getZ() - 0.5) < 2.5 && inExpedition(p, id)) {
            p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 1.5, 0.4, 0.05);
            p.teleportTo(p.serverLevel(), c.getX() + 0.5, c.getY() + 1, c.getZ() - 11.5, 180f, 0f);
            p.serverLevel().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1.4f);
            return;
        }
        if ((double) t[2] > SHIELD + 4 || (p.isCreative() && p.hasPermissions(2))) return;
        if (p.getY() < c.getY() - 14 || p.getY() > c.getY() + 50) return;
        if (inExpedition(p, id)) return;
        Vec3 away = new Vec3(p.getX() - c.getX() - 0.5, 0, p.getZ() - c.getZ() - 0.5);
        if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
        away = away.normalize().scale(1.4);
        p.setDeltaMovement(away.x, 0.5, away.z);
        p.hurtMarked = true;
        p.displayClientMessage(net.minecraft.network.chat.Component.literal("✦ Une force te repousse : il faut être en expédition pour entrer dans la tour").withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), true);
    }

    /** le joueur peut-il casser / poser des blocs ici ? (tours : seulement en expedition) */
    public static boolean canEdit(ServerPlayer p, BlockPos pos) {
        if (p.level().dimension() != Level.OVERWORLD || (p.isCreative() && p.hasPermissions(2))) return true;
        Object[] t = nearestTower(pos.getX(), pos.getZ());
        if (t == null || (double) t[2] > 18) return true;
        BlockPos c = (BlockPos) t[1];
        if (pos.getY() < c.getY() - 12 || pos.getY() > c.getY() + 45) return true;
        return false; // les tours ne se cassent pas (meme en expedition : il faut grimper)
    }

    // ------------------------------------------------------------------ expeditions
    static CompoundTag exps() { CompoundTag t = a().getCompound("exps"); a().put("exps", t); return t; }

    private static final long DURATION = 3L * 3600 * 1000;

    /** expedition active dont le joueur est membre, pour cette tour */
    static boolean inExpedition(ServerPlayer p, String tower) {
        long now = System.currentTimeMillis();
        for (String k : exps().getAllKeys()) {
            CompoundTag e = exps().getCompound(k);
            if (!e.getString("tower").equals(tower) || e.getLong("end") < now) continue;
            for (Tag x : e.getList("members", Tag.TAG_STRING)) if (x.getAsString().equals(p.getStringUUID())) return true;
        }
        return false;
    }

    static void handle(ServerPlayer p, PlayerData d, String action, CompoundTag a) {
        long now = System.currentTimeMillis();
        switch (action) {
            case "exp_sync" -> send(p);
            case "exp_create" -> {
                String tower = a.getString("tower");
                if (!known(d, "towers", tower)) return;
                CompoundTag tw = towers().getCompound(tower);
                if (tw.getBoolean("done")) { Logic.notify(p, "toast", "Tour déjà conquise", "Par " + tw.getString("by"), 0xFF5A5A, "✖"); return; }
                for (String k : exps().getAllKeys()) {
                    CompoundTag e = exps().getCompound(k);
                    if (e.getString("chef").equals(p.getStringUUID()) && e.getLong("end") > now) { Logic.notify(p, "toast", "Tu as déjà une expédition", "Termine-la ou attends la fin", 0xFF5A5A, "✖"); return; }
                }
                CompoundTag e = new CompoundTag();
                String id = Long.toString(now, 36);
                e.putString("id", id); e.putString("tower", tower); e.putString("chef", p.getStringUUID()); e.putString("chefName", d.name);
                e.putLong("end", now + DURATION);
                ListTag m = new ListTag(); m.add(StringTag.valueOf(p.getStringUUID())); e.put("members", m);
                ListTag mn = new ListTag(); mn.add(StringTag.valueOf(d.name)); e.put("names", mn);
                e.put("invited", new ListTag());
                exps().put(id, e);
                Logic.dirty();
                Logic.notify(p, "big", "EXPÉDITION LANCÉE", "Tu as 3 h pour conquérir la tour. Invite tes amis !", 0xA78BFA, "✧");
                broadcast();
            }
            case "exp_invite" -> {
                CompoundTag e = exps().getCompound(a.getString("id"));
                if (!e.getString("chef").equals(p.getStringUUID())) return;
                var t = Logic.data().byName(a.getString("to"));
                if (t == null) return;
                ListTag inv = e.getList("invited", Tag.TAG_STRING);
                inv.add(StringTag.valueOf(t.getKey().toString()));
                e.put("invited", inv);
                Logic.dirty();
                ServerPlayer tp = Logic.server().getPlayerList().getPlayer(t.getKey());
                if (tp != null) Logic.notify(tp, "big", "Invitation en expédition", d.name + " t'invite : appli Explo → Expéditions", 0xA78BFA, "✧");
                broadcast();
            }
            case "exp_join" -> {
                CompoundTag e = exps().getCompound(a.getString("id"));
                if (e.getLong("end") < now) return;
                boolean invited = false;
                for (Tag x : e.getList("invited", Tag.TAG_STRING)) if (x.getAsString().equals(p.getStringUUID())) invited = true;
                if (!invited) return;
                ListTag m = e.getList("members", Tag.TAG_STRING);
                for (Tag x : m) if (x.getAsString().equals(p.getStringUUID())) return;
                m.add(StringTag.valueOf(p.getStringUUID())); e.put("members", m);
                ListTag mn = e.getList("names", Tag.TAG_STRING); mn.add(StringTag.valueOf(d.name)); e.put("names", mn);
                if (!known(d, "towers", e.getString("tower"))) addKnown(d, "towers", e.getString("tower"));
                Logic.dirty();
                broadcast();
            }
            case "exp_leave" -> {
                CompoundTag e = exps().getCompound(a.getString("id"));
                if (e.getString("chef").equals(p.getStringUUID())) exps().remove(a.getString("id"));
                else {
                    e.getList("members", Tag.TAG_STRING).removeIf(x -> x.getAsString().equals(p.getStringUUID()));
                    e.getList("names", Tag.TAG_STRING).removeIf(x -> x.getAsString().equals(d.name));
                }
                Logic.dirty();
                broadcast();
            }
            default -> {}
        }
    }

    private static boolean known(PlayerData d, String key, String id) {
        for (Tag x : d.explore.getList(key, Tag.TAG_STRING)) if (x.getAsString().equals(id)) return true;
        return false;
    }

    /** ouverture d'un coffre : si c'est le sommet d'une tour, la tour est conquise */
    public static void openedChest(ServerPlayer p, BlockPos pos) {
        for (String id : towers().getAllKeys()) {
            CompoundTag tw = towers().getCompound(id);
            if (tw.getBoolean("done") || tw.getInt("cx") != pos.getX() || tw.getInt("cy") != pos.getY() || tw.getInt("cz") != pos.getZ()) continue;
            if (!inExpedition(p, id)) return;
            tw.putBoolean("done", true);
            tw.putString("by", Logic.pd(p).name);
            towers().put(id, tw);
            // recompense : tous les membres de l'expedition
            long now = System.currentTimeMillis();
            List<String> names = new ArrayList<>();
            for (String k : new ArrayList<>(exps().getAllKeys())) {
                CompoundTag e = exps().getCompound(k);
                if (!e.getString("tower").equals(id) || e.getLong("end") < now) continue;
                for (Tag x : e.getList("members", Tag.TAG_STRING)) {
                    ServerPlayer m = Logic.server().getPlayerList().getPlayer(UUID.fromString(x.getAsString()));
                    if (m != null) { Explore.gainPublic(m, 400, "Tour flottante conquise !"); names.add(m.getGameProfile().getName()); }
                }
                exps().remove(k);
            }
            Logic.dirty();
            String who = String.join(", ", names);
            for (ServerPlayer o : Logic.server().getPlayerList().getPlayers())
                Logic.notify(o, "big", "TOUR FLOTTANTE CONQUISE", who, 0xA78BFA, "✧");
            broadcast();
            return;
        }
    }

    static CompoundTag data(ServerPlayer p) {
        PlayerData d = Logic.pd(p);
        long now = System.currentTimeMillis();
        CompoundTag t = new CompoundTag();
        ListTag tl = new ListTag();
        for (Tag x : d.explore.getList("towers", Tag.TAG_STRING)) {
            String id = x.getAsString();
            CompoundTag tw = towers().getCompound(id);
            String[] xy = id.substring(1).split("_");
            BlockPos c = towerPos(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]));
            CompoundTag o = new CompoundTag();
            o.putString("id", id); o.putInt("x", c.getX()); o.putInt("y", c.getY()); o.putInt("z", c.getZ());
            o.putBoolean("done", tw.getBoolean("done")); o.putString("by", tw.getString("by"));
            BlockPos bm = beam(c); o.putInt("bx", bm.getX()); o.putInt("bz", bm.getZ());
            tl.add(o);
        }
        t.put("towers", tl);
        ListTag el = new ListTag();
        for (String k : exps().getAllKeys()) {
            CompoundTag e = exps().getCompound(k);
            if (e.getLong("end") < now) continue;
            boolean mine = false, inv = false;
            for (Tag x : e.getList("members", Tag.TAG_STRING)) if (x.getAsString().equals(p.getStringUUID())) mine = true;
            for (Tag x : e.getList("invited", Tag.TAG_STRING)) if (x.getAsString().equals(p.getStringUUID())) inv = true;
            if (!mine && !inv) continue;
            CompoundTag o = e.copy();
            o.remove("members"); o.remove("invited");
            o.putBoolean("mine", mine); o.putBoolean("chef", e.getString("chef").equals(p.getStringUUID()));
            o.putLong("left", e.getLong("end") - now);
            el.add(o);
        }
        t.put("exps", el);
        ListTag ll = new ListTag();
        for (int i = 0; i < 4; i++) {
            CompoundTag lg = legends().getCompound("l" + i);
            CompoundTag o = new CompoundTag();
            o.putString("n", LEGENDS[i]);
            o.putBoolean("seen", known(d, "legends", "l" + i));
            o.putString("first", lg.getString("first"));
            if (known(d, "legends", "l" + i)) { BlockPos xz = legendXZ(i); o.putInt("x", xz.getX()); o.putInt("z", xz.getZ()); }
            ll.add(o);
        }
        t.put("legends", ll);
        return t;
    }

    static void send(ServerPlayer p) { Net.to(p, new Net.Sync("adv", data(p))); }

    static void broadcast() { for (ServerPlayer p : Logic.server().getPlayerList().getPlayers()) send(p); }
}

package rebirth.plus.server;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import rebirth.plus.RebirthPlus;
import rebirth.plus.Wild;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.util.*;

/**
 * La peche REBIRTH remplace celle de Minecraft : quand ca mord, le serveur choisit un poisson (lieu, heure,
 * canne, appat) puis le joueur joue au mini-jeu de la barre de tension. Le serveur valide le resultat.
 */
public final class Fishing {
    private record Pending(String token, String fish, int size, long start, int tier) {}

    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    /** record du serveur par espece : "nom|taille" */
    public static final Map<String, String> RECORDS = new HashMap<>();
    // concours de peche
    public static long contestEnd = 0;
    private static final Map<String, Integer> CONTEST = new HashMap<>();
    private static final Random RNG = new Random();

    private Fishing() {}

    /** niveau de la canne : 0 bois (et canne de Minecraft), 1 fer, 2 carbone */
    public static int tier(ItemStack rod) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(rod.getItem());
        if (id.getPath().equals("legendary_rod")) return 3;
        if (id.getPath().equals("carbon_rod")) return 2;
        if (id.getPath().equals("iron_rod")) return 1;
        return 0;
    }

    // ------------------------------------------------------------------ ca mord !
    public static void bite(ServerPlayer p, BlockPos hook, ItemStack rod) {
        ServerLevel lvl = p.serverLevel();
        int tier = tier(rod);
        // appat (pris dans l'inventaire, le meilleur d'abord)
        int bait = 0;
        for (ItemStack s : p.getInventory().items) {
            if (s.isEmpty()) continue;
            String path = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
            if (RebirthPlus.MODID.equals(BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace()) && path.equals("golden_bait")) { bait = 2; s.shrink(1); break; }
        }
        if (bait == 0) for (ItemStack s : p.getInventory().items) {
            if (!s.isEmpty() && RebirthPlus.MODID.equals(BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace())
                    && BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().equals("bait")) { bait = 1; s.shrink(1); break; }
        }
        // lieu
        Wild.Fish pick = pick(p, places(lvl, hook), lvl.isNight(), deep(lvl, hook), tier, bait);
        if (pick == null) pick = Wild.FISH.get(lvl.getBiome(hook).is(BiomeTags.IS_OCEAN) ? "sardine" : "gardon");
        // taille : les grandes tailles sont plus rares
        double k = Math.pow(RNG.nextDouble(), 1.8 - 0.25 * Math.min(tier, 2));
        int size = pick.min() + (int) Math.round(k * (pick.max() - pick.min()));
        String token = Long.toString(RNG.nextLong(), 36);
        PENDING.put(p.getUUID(), new Pending(token, pick.id(), size, System.currentTimeMillis(), tier));
        CompoundTag t = new CompoundTag();
        t.putString("token", token); t.putString("fish", pick.id()); t.putInt("size", size); t.putInt("tier", tier); t.putInt("rarity", pick.rarity());
        t.putFloat("zone", zoneBonus(p));
        Net.to(p, new Net.Sync("fishing", t));
    }

    /** v9 : oeil du pecheur = zone verte 10 % plus large */
    public static float zoneBonus(ServerPlayer p) { return rebirth.plus.skill.Skills.on(p, "nature", "oeil_pecheur") ? 1.1f : 1f; }

    static boolean deep(ServerLevel lvl, BlockPos hook) {
        int depth = 0;
        for (BlockPos q = hook.below(); depth < 16 && lvl.getFluidState(q).is(FluidTags.WATER); q = q.below()) depth++;
        return depth >= 6;
    }

    /** les lieux de peche du bouchon (ocean, river, fresh, cold, warm, swamp, cave, deep_dark, mushroom, cherry, end, mod) */
    static Set<String> places(ServerLevel lvl, BlockPos hook) {
        Set<String> s = new HashSet<>();
        var biome = lvl.getBiome(hook);
        boolean ocean = biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(BiomeTags.IS_BEACH);
        float temp = biome.value().getBaseTemperature();
        if (ocean) s.add("ocean"); else s.add("fresh");
        if (biome.is(BiomeTags.IS_RIVER)) s.add("river");
        if (temp < 0.3f) s.add("cold");
        if (temp > 0.9f) s.add(ocean ? "warm_ocean" : "warm");
        if (biome.unwrapKey().map(k -> k.location().getPath().contains("swamp")).orElse(false) || biome.is(BiomeTags.IS_RIVER)) s.add("swamp");
        if (lvl.dimension() == net.minecraft.world.level.Level.OVERWORLD && hook.getY() < 0) s.add("cave");
        if (biome.is(net.minecraft.world.level.biome.Biomes.DEEP_DARK)) s.add("deep_dark");
        if (biome.is(net.minecraft.world.level.biome.Biomes.MUSHROOM_FIELDS)) s.add("mushroom");
        if (biome.is(net.minecraft.world.level.biome.Biomes.CHERRY_GROVE)) s.add("cherry");
        if (lvl.dimension() == net.minecraft.world.level.Level.END) s.add("end");
        if (biome.unwrapKey().map(k -> !k.location().getNamespace().equals("minecraft")).orElse(false)) s.add("mod");
        return s;
    }

    /** End et biomes des mods : seulement avec « Eaux lointaines » */
    static final Set<String> FAR = Set.of("end", "mod");

    /** tire un poisson parmi ceux du lieu (null si aucun) */
    public static Wild.Fish pick(ServerPlayer p, Set<String> places, boolean night, boolean deep, int tier, int bait) {
        boolean far = rebirth.plus.skill.Skills.on(p, "nature", "eaux_lointaines");
        boolean rare = rebirth.plus.skill.Skills.on(p, "nature", "pecheur_rare");
        int tc = Math.min(tier, 2) + (tier >= 3 ? 1 : 0);
        List<Wild.Fish> ok = new ArrayList<>();
        List<Double> w = new ArrayList<>();
        double[] base = {60, 25, 10, 4, 1};
        for (Wild.Fish f : Wild.FISH.values()) {
            String wh = f.where();
            if (FAR.contains(wh) && !far) continue;
            // eaux chaudes : les gros poissons (epique+) seulement en ocean chaud
            boolean place = wh.equals("warm") ? places.contains("warm_ocean") || (places.contains("warm") && f.rarity() < 3) : places.contains(wh);
            if (!place || (f.night() && !night) || (f.deep() && !deep)) continue;
            double wt = base[f.rarity()];
            if (f.rarity() >= 1) wt *= 1 + 0.35 * tc + 0.4 * bait;
            if (f.rarity() >= 3) wt *= 1 + 0.5 * tc + 0.8 * bait;
            if (rare && f.rarity() >= 2) wt *= 1.5;
            // lieux speciaux : leurs poissons passent devant les poissons d'eau douce
            if (!List.of("ocean", "fresh", "river", "cold", "warm", "swamp").contains(wh)) wt *= 3;
            ok.add(f); w.add(wt);
        }
        if (ok.isEmpty()) return null;
        double total = 0;
        for (double x : w) total += x;
        double r = RNG.nextDouble() * total;
        for (int i = 0; i < ok.size(); i++) { r -= w.get(i); if (r <= 0) return ok.get(i); }
        return ok.get(ok.size() - 1);
    }

    // ------------------------------------------------------------------ resultat du mini-jeu
    static void result(ServerPlayer p, String token, boolean success) {
        Pending pe = PENDING.remove(p.getUUID());
        if (pe == null || !pe.token().equals(token)) return;
        Wild.Fish f = Wild.FISH.get(pe.fish());
        if (f == null) return;
        if (!success) {
            p.displayClientMessage(Component.literal("Le " + f.name().toLowerCase(Locale.ROOT) + " s'est échappé…").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (System.currentTimeMillis() - pe.start() < 1500) return; // trop rapide pour etre vrai
        PlayerData d = Logic.pd(p);
        ItemStack st = new ItemStack(item(f.id()));
        st.getOrCreateTag().putInt("size", pe.size());
        st.getOrCreateTag().putString("by", d.name);
        if (!p.getInventory().add(st)) p.drop(st, false);
        p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.FISHING_BOBBER_SPLASH, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1f);
        // records et premiere prise
        CompoundTag best = d.naturalist.getCompound("fish");
        boolean first = !best.contains(f.id());
        boolean pr = pe.size() > best.getInt(f.id());
        if (pr) { best.putInt(f.id(), pe.size()); d.naturalist.put("fish", best); }
        d.naturalist.putInt("caught", d.naturalist.getInt("caught") + 1);
        Logic.dirty();
        String sz = size(pe.size());
        Logic.notify(p, first ? "big" : "toast", first ? "NOUVELLE ESPÈCE !" : Wild.RARITY[f.rarity()], f.name() + "  •  " + sz + (pr && !first ? "  •  record perso !" : ""), Wild.RARITY_COLOR[f.rarity()] & 0xFFFFFF, "❀");
        if (first) Nature.gain(p, Wild.FIRST_CATCH[f.rarity()], "Première prise : " + f.name());
        Logic.addXp(p, 4 + f.rarity() * 8, "peche");
        String rec = RECORDS.get(f.id());
        int recSize = rec == null ? 0 : Integer.parseInt(rec.substring(rec.indexOf('|') + 1));
        if (pe.size() > recSize) {
            RECORDS.put(f.id(), d.name + "|" + pe.size());
            saveRecords();
            if (rec != null || f.rarity() >= 2)
                Logic.server().getPlayerList().broadcastSystemMessage(Component.literal("❀ ").withStyle(ChatFormatting.GREEN)
                        .append(Component.literal(d.name).withStyle(ChatFormatting.YELLOW))
                        .append(Component.literal(" bat le record du serveur : " + f.name() + " de " + sz + " !").withStyle(ChatFormatting.GREEN)), false);
        }
        // concours
        if (System.currentTimeMillis() < contestEnd) {
            int pts = (int) Math.round(100.0 * pe.size() / f.max() * (1 + f.rarity() * 0.5));
            CONTEST.merge(d.name, pts, Integer::sum);
            p.displayClientMessage(Component.literal("Concours : +" + pts + " pts (total " + CONTEST.get(d.name) + ")").withStyle(ChatFormatting.AQUA), false);
        }
        Nature.send(p);
    }

    public static Item item(String fish) {
        return BuiltInRegistries.ITEM.get(RebirthPlus.rl("fish_" + fish));
    }

    public static String size(int cm) { return cm >= 100 ? String.format(Locale.FRANCE, "%.2f m", cm / 100.0) : cm + " cm"; }

    // ------------------------------------------------------------------ concours de peche
    public static void startContest(int minutes) {
        contestEnd = System.currentTimeMillis() + minutes * 60_000L;
        CONTEST.clear();
        Logic.notifyAll("big", "CONCOURS DE PÊCHE !", minutes + " minutes : le plus gros total gagne", 0x0EA5E9, "❀");
        Logic.server().getPlayerList().broadcastSystemMessage(Component.literal("❀ Concours de pêche : " + minutes + " minutes ! Plus le poisson est grand et rare, plus il rapporte de points.").withStyle(ChatFormatting.AQUA), false);
        AdminLog.log("Concours de pêche lancé (" + minutes + " min)");
    }

    /** appele chaque seconde */
    static void tick() {
        if (contestEnd == 0 || System.currentTimeMillis() < contestEnd) return;
        contestEnd = 0;
        String win = null;
        int best = 0;
        for (Map.Entry<String, Integer> e : CONTEST.entrySet()) if (e.getValue() > best) { best = e.getValue(); win = e.getKey(); }
        if (win == null) { Logic.notifyAll("toast", "Concours de pêche terminé", "Personne n'a rien attrapé…", 0x0EA5E9, "❀"); return; }
        Logic.notifyAll("big", "FIN DU CONCOURS", win + " gagne avec " + best + " points !", 0xFBBF24, "♔");
        Logic.server().getPlayerList().broadcastSystemMessage(Component.literal("♔ " + win + " gagne le concours de pêche (" + best + " pts) !").withStyle(ChatFormatting.GOLD), false);
        var e = Logic.data().byName(win);
        if (e != null) {
            ServerPlayer sp = Logic.server().getPlayerList().getPlayer(e.getKey());
            e.getValue().titles.add("roi_peche");
            if (sp != null) { Wallet.add(sp, "nature", 100, "Concours de pêche gagné", true); Jobs.earn(sp.getUUID(), "nature", 100); Logic.syncMe(sp); }
            else e.getValue().nature += 100;
            Logic.dirty();
        }
        AdminLog.log("Concours de pêche gagné par " + win + " (" + best + " pts)");
        CONTEST.clear();
    }

    // les records du serveur sont gardes dans les reglages
    static void loadRecords() {
        RECORDS.clear();
        CompoundTag t = Logic.data().settings.getCompound("fishRecords");
        for (String k : t.getAllKeys()) RECORDS.put(k, t.getString(k));
    }

    private static void saveRecords() {
        CompoundTag t = new CompoundTag();
        RECORDS.forEach(t::putString);
        Logic.data().settings.put("fishRecords", t);
        Logic.dirty();
    }
}

package rebirth.plus.server;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import rebirth.plus.Wild;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.time.LocalDate;
import java.util.*;

/**
 * Nature : Bestiaire (rencontrer, faire naitre, apprivoiser - pas les monstres), Herbier (Carnet de naturaliste),
 * et les records de peche (voir Fishing). Rapporte des Nature coins. Nourrir ne rapporte rien.
 */
public final class Nature {
    private Nature() {}

    static int mult() { CompoundTag s = Logic.data().settings; return s.contains("nature_mult") ? s.getInt("nature_mult") : 100; }

    static void gain(ServerPlayer p, int base, String why) {
        if (mult() <= 0 || base <= 0) return;
        long n = Math.max(1, Math.round(base * mult() / 100.0 * rebirth.plus.skill.Powers.coinMult(p, "nature")));
        Wallet.add(p, "nature", n, why, true);
        Jobs.earn(p.getUUID(), "nature", n);
        Logic.addXp(p, (int) Math.max(2, n), "nature");
    }

    static boolean addTo(CompoundTag t, String key, String v) {
        ListTag l = t.getList(key, Tag.TAG_STRING);
        for (Tag x : l) if (x.getAsString().equals(v)) return false;
        l.add(StringTag.valueOf(v));
        t.put(key, l);
        Logic.dirty();
        return true;
    }

    /** un animal (pas un monstre) */
    public static boolean creature(Entity e) {
        if (!(e instanceof LivingEntity) || e instanceof Player || e instanceof Enemy) return false;
        MobCategory c = e.getType().getCategory();
        return c != MobCategory.MONSTER && c != MobCategory.MISC;
    }

    static String name(EntityType<?> t) { return t.getDescription().getString(); }

    // ------------------------------------------------------------------ rencontrer (toutes les 5 s)
    static void scan(ServerPlayer p, PlayerData d) {
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(8), Nature::creature)) {
            if (!p.hasLineOfSight(e)) continue;
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
            if (addTo(d.naturalist, "seen", id)) {
                Logic.notify(p, "toast", "Bestiaire : nouvelle espèce", name(e.getType()), 0x4ADE80, "❀");
                gain(p, Wild.MEET, "Rencontre : " + name(e.getType()));
            }
        }
    }

    // ------------------------------------------------------------------ faire naitre / apprivoiser
    // ------------------------------------------------------------------ v7 : espece du jour (bonus x3) et nourrir
    static final String[] DAILY_SPECIES = {"minecraft:cow", "minecraft:sheep", "minecraft:pig", "minecraft:chicken", "minecraft:rabbit", "minecraft:fox",
            "minecraft:wolf", "minecraft:cat", "minecraft:horse", "minecraft:donkey", "minecraft:llama", "minecraft:goat", "minecraft:bee",
            "minecraft:turtle", "minecraft:axolotl", "minecraft:frog", "minecraft:panda", "minecraft:parrot", "minecraft:camel", "minecraft:mooshroom"};

    public static String speciesOfDay() {
        long day = java.time.LocalDate.now(java.time.ZoneId.of("Europe/Paris")).toEpochDay();
        return DAILY_SPECIES[(int) Math.floorMod(day * 7919L + 13, DAILY_SPECIES.length)];
    }

    static int bonus(EntityType<?> type) { return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString().equals(speciesOfDay()) ? 3 : 1; }

    /** nourrir un animal (clic droit avec sa nourriture) : petit gain, 15 par jour maximum */
    public static void fed(ServerPlayer p, Entity e) {
        PlayerData d = Logic.pd(p);
        long now = System.currentTimeMillis();
        // pas deux fois le meme animal en moins de 30 s
        String last = d.v7.getString("fedLast");
        if (last.equals(e.getStringUUID()) && now - d.v7.getLong("fedT") < 30_000) return;
        d.v7.putString("fedLast", e.getStringUUID()); d.v7.putLong("fedT", now);
        d.v7.putInt("fedN", d.v7.getInt("fedN") + 1);
        String today = LocalDate.now().toString();
        if (!today.equals(d.naturalist.getString("fday"))) { d.naturalist.putString("fday", today); d.naturalist.putInt("fcount", 0); }
        int c = d.naturalist.getInt("fcount");
        if (c < 15) { d.naturalist.putInt("fcount", c + 1); gain(p, bonus(e.getType()), "Nourri : " + name(e.getType())); }
        Logic.dirty();
    }

    public static void bred(ServerPlayer p, EntityType<?> type) {
        PlayerData d = Logic.pd(p);
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        d.v7.putInt("bredN", d.v7.getInt("bredN") + 1);
        addTo(d.naturalist, "seen", id);
        if (addTo(d.naturalist, "bred", id)) {
            Logic.notify(p, "toast", "Bestiaire : première naissance", name(type), 0x4ADE80, "❀");
            gain(p, Wild.BREED_FIRST * bonus(type), "Naissance : " + name(type));
            return;
        }
        String today = LocalDate.now().toString();
        if (!today.equals(d.naturalist.getString("bday"))) { d.naturalist.putString("bday", today); d.naturalist.putInt("bcount", 0); }
        int c = d.naturalist.getInt("bcount");
        if (c < Wild.BREED_DAY_CAP) { d.naturalist.putInt("bcount", c + 1); gain(p, Wild.BREED_AGAIN * bonus(type), "Naissance : " + name(type) + (bonus(type) > 1 ? " (espèce du jour ×3)" : "")); }
    }

    public static void tamed(ServerPlayer p, EntityType<?> type) {
        PlayerData d = Logic.pd(p);
        d.v7.putInt("tamedN", d.v7.getInt("tamedN") + 1);
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        addTo(d.naturalist, "seen", id);
        if (addTo(d.naturalist, "tamed", id)) {
            Logic.notify(p, "toast", "Bestiaire : apprivoisé !", name(type), 0x4ADE80, "❀");
            gain(p, Wild.TAME_FIRST * bonus(type), "Apprivoisé : " + name(type));
        } else gain(p, Wild.TAME_AGAIN * bonus(type), "Apprivoisé : " + name(type));
    }

    // ------------------------------------------------------------------ herbier
    public static boolean plant(BlockState s) {
        Block b = s.getBlock();
        return b instanceof BushBlock || b instanceof LeavesBlock || b instanceof CactusBlock || b instanceof SugarCaneBlock || b instanceof VineBlock
                || b instanceof BambooStalkBlock || b instanceof KelpBlock || b instanceof SeaPickleBlock || b instanceof GrowingPlantBlock
                || b instanceof AzaleaBlock || b instanceof SporeBlossomBlock || b instanceof CaveVinesBlock || b instanceof ChorusFlowerBlock
                || s.is(net.minecraft.tags.BlockTags.FLOWERS) || s.is(net.minecraft.tags.BlockTags.SAPLINGS);
    }

    /** clic droit avec le Carnet de naturaliste */
    public static void herb(ServerPlayer p, BlockPos pos, BlockState s) {
        if (!plant(s)) { p.displayClientMessage(net.minecraft.network.chat.Component.literal("Ce n'est pas une plante").withStyle(net.minecraft.ChatFormatting.GRAY), true); return; }
        PlayerData d = Logic.pd(p);
        String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
        if (addTo(d.naturalist, "herb", id)) {
            boolean rare = id.startsWith("rebirthplus:rare_");
            Logic.notify(p, rare ? "big" : "toast", rare ? "PLANTE RARE !" : "Herbier : nouvelle plante", s.getBlock().getName().getString(), 0x86EFAC, "❀");
            gain(p, rare ? Wild.HERB * 6 : Wild.HERB, "Herbier : " + s.getBlock().getName().getString());
            p.level().playSound(null, pos, net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1.2f);
        } else p.displayClientMessage(net.minecraft.network.chat.Component.literal("Déjà dans ton herbier : " + s.getBlock().getName().getString()).withStyle(net.minecraft.ChatFormatting.GRAY), true);
    }

    // ------------------------------------------------------------------ synchro pour l'appli Nature
    public static CompoundTag data(ServerPlayer p) {
        PlayerData d = Logic.pd(p);
        CompoundTag t = d.naturalist.copy();
        t.putLong("coins", d.nature);
        t.putLong("earned", d.natureEarned);
        CompoundTag rec = new CompoundTag();
        Fishing.RECORDS.forEach((k, v) -> rec.putString(k, v));
        t.put("server", rec);
        t.putLong("contest", Fishing.contestEnd);
        t.putString("sotd", speciesOfDay());
        t.putInt("fedN", d.v7.getInt("fedN")); t.putInt("bredN", d.v7.getInt("bredN")); t.putInt("tamedN", d.v7.getInt("tamedN"));
        t.putInt("fcount", LocalDate.now().toString().equals(d.naturalist.getString("fday")) ? d.naturalist.getInt("fcount") : 0);
        return t;
    }

    static void send(ServerPlayer p) { Net.to(p, new Net.Sync("nature", data(p))); }

    // ------------------------------------------------------------------ photo animaliere
    /** note automatique des animaux photographies : rarete, distance, cadrage, action (bebe, en mouvement) */
    static void photo(ServerPlayer p, CompoundTag a) {
        PlayerData d = Logic.pd(p);
        CompoundTag album = d.naturalist.getCompound("album");
        long day = System.currentTimeMillis() / 86_400_000L;
        if (d.naturalist.getLong("pday") != day) { d.naturalist.putLong("pday", day); d.naturalist.putInt("pgain", 0); }
        int best = 0; String bestName = null;
        for (Tag x : a.getList("a", Tag.TAG_COMPOUND)) {
            CompoundTag o = (CompoundTag) x;
            Entity e = p.serverLevel().getEntity(o.getInt("id"));
            if (e == null || e.distanceTo(p) > 64 || !creature(e)) continue;
            String type = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
            String v = e.getPersistentData().getString("rbv");
            float dist = o.getFloat("d"), cos = o.getFloat("c");
            int score = 20;
            score += dist >= 3 && dist <= 14 ? 25 : dist <= 24 ? 15 : 5;
            score += cos > 0.985f ? 25 : cos > 0.95f ? 15 : 5;
            if (o.getBoolean("baby")) score += 10;
            if (o.getBoolean("move")) score += 10;
            if (!v.isEmpty()) score += 30;
            score = Math.min(100, score);
            String key = v.isEmpty() ? type : type + "#" + v;
            int old = album.getInt(key);
            if (score > old) {
                album.putInt(key, score);
                int reward = old == 0 ? (v.isEmpty() ? 5 : 25) : (score - old >= 10 ? 2 : 0);
                int gained = d.naturalist.getInt("pgain");
                if (reward > 0 && gained < 80) {
                    d.naturalist.putInt("pgain", gained + reward);
                    gain(p, reward, (old == 0 ? "Nouvelle photo : " : "Meilleure photo : ") + e.getType().getDescription().getString() + " (" + score + "/100)");
                }
            }
            if (score > best) { best = score; bestName = e.getType().getDescription().getString() + (v.isEmpty() ? "" : " " + v); }
        }
        d.naturalist.put("album", album);
        Logic.dirty();
        if (bestName != null) Logic.notify(p, "toast", "Photo animalière : " + best + "/100", bestName, 0x4ADE80, "◉");
    }
}

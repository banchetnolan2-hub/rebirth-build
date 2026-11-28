package rebirth.plus.server;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import rebirth.plus.RebirthPlus;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.util.*;

/**
 * Soins des animaux (Nature) : faim, bonheur, niveau et nom de chaque animal suivi par un joueur
 * (nourri, apprivoise, brosse...). Un animal heureux donne plus (butin en plus a sa mort, bebes plus souvent rares).
 * Variantes rares (~1 %) : legere teinte + nom special (vu aux jumelles).
 */
public final class Pets {
    public static final String[] VARIANTS = {"dore", "albinos", "sombre", "rose"};
    public static final String[] VARIANT_NAMES = {"doré", "albinos", "sombre", "rose"};
    public static final int[] VARIANT_TINT = {0xFFE6A8, 0xFFFFFF, 0x8A8FA6, 0xFFB8DA};

    private Pets() {}

    static long now() { return System.currentTimeMillis(); }

    public static CompoundTag tag(Entity e) { return e.getPersistentData().getCompound("rbpet"); }

    static void save(Entity e, CompoundTag t) { e.getPersistentData().put("rbpet", t); }

    /** met a jour la faim / le bonheur selon le temps passe (1 point de faim toutes les 6 min, bonheur 1 / 10 min) */
    static CompoundTag tick(Entity e) {
        CompoundTag t = tag(e);
        if (!t.contains("o")) return t;
        long last = t.getLong("t"), n = now();
        if (last == 0) { t.putLong("t", n); return t; }
        long min = (n - last) / 60_000;
        if (min <= 0) return t;
        int deco = decoNearby(e);
        t.putInt("h", Math.max(0, t.getInt("h") - (int) (min / 6)));
        t.putInt("j", Math.max(0, t.getInt("j") - (int) (min / (deco > 0 ? 25 : 10))));
        t.putLong("t", n);
        save(e, t);
        return t;
    }

    /** blocs deco Nature autour (niche, panier, mangeoire, nichoir) */
    static int decoNearby(Entity e) {
        int n = 0;
        var l = e.level();
        var p = e.blockPosition();
        for (int dx = -5; dx <= 5; dx++) for (int dy = -2; dy <= 2; dy++) for (int dz = -5; dz <= 5; dz++) {
            var b = l.getBlockState(p.offset(dx, dy, dz)).getBlock();
            if (b == RebirthPlus.DOGHOUSE.get() || b == RebirthPlus.PET_BASKET.get() || b == RebirthPlus.FEEDER.get() || b == RebirthPlus.BIRDHOUSE.get()) n++;
        }
        return n;
    }

    public static boolean happy(Entity e) { CompoundTag t = tag(e); return t.contains("o") && t.getInt("j") >= 70 && t.getInt("h") >= 50; }

    private static void adopt(ServerPlayer p, Entity e, CompoundTag t) {
        if (t.contains("o")) return;
        t.putString("o", p.getStringUUID());
        t.putInt("h", 60); t.putInt("j", 50); t.putInt("l", 1); t.putLong("t", now());
        if (e.hasCustomName()) t.putString("n", e.getCustomName().getString());
    }

    private static void xp(ServerPlayer p, Entity e, CompoundTag t, int n) {
        t.putInt("x", t.getInt("x") + n);
        int lvl = t.getInt("l");
        while (lvl < 20 && t.getInt("x") >= 20 * lvl) { t.putInt("x", t.getInt("x") - 20 * lvl); lvl++;
            p.displayClientMessage(Component.literal("❀ " + name(e, t) + " passe niveau " + lvl + " !").withStyle(ChatFormatting.GREEN), true);
            Nature.gain(p, 3, "Animal niveau " + lvl);
        }
        t.putInt("l", Math.max(1, lvl));
    }

    public static String name(Entity e, CompoundTag t) {
        String base = e.hasCustomName() ? e.getCustomName().getString() : e.getType().getDescription().getString();
        String v = e.getPersistentData().getString("rbv");
        int k = Arrays.asList(VARIANTS).indexOf(v);
        return k >= 0 && !e.hasCustomName() ? base + " " + VARIANT_NAMES[k] : base;
    }

    /** clic droit sur un animal */
    static void interact(ServerPlayer p, PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof Animal a) || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        ItemStack s = e.getItemStack();
        CompoundTag t = tick(a);
        boolean mine = t.getString("o").equals(p.getStringUUID());
        ServerLevel l = p.serverLevel();
        if (s.is(RebirthPlus.NOTEBOOK.get()) || s.is(RebirthPlus.BINOCULARS.get())) {
            info(p, a);
            e.setCanceled(true);
            return;
        }
        if (a.isFood(s) || (a instanceof AbstractHorse && (s.is(net.minecraft.world.item.Items.APPLE) || s.is(net.minecraft.world.item.Items.GOLDEN_CARROT) || s.is(net.minecraft.world.item.Items.SUGAR)))) {
            adopt(p, a, t);
            if (!t.getString("o").equals(p.getStringUUID())) return;
            t.putInt("h", Math.min(100, t.getInt("h") + 25));
            t.putInt("j", Math.min(100, t.getInt("j") + 4));
            xp(p, a, t, 2);
            save(a, t);
            remember(p, a, t);
            return;
        }
        if (!mine && !(a instanceof TamableAnimal ta && ta.isOwnedBy(p))) return;
        if (!mine) { adopt(p, a, t); mine = true; }
        if (s.is(RebirthPlus.BRUSH.get())) {
            long day = now() / 86_400_000L;
            if (t.getLong("b") == day) { p.displayClientMessage(Component.literal("Déjà brossé aujourd'hui").withStyle(ChatFormatting.GRAY), true); e.setCanceled(true); return; }
            t.putLong("b", day);
            t.putInt("j", Math.min(100, t.getInt("j") + 20));
            xp(p, a, t, 5);
            l.sendParticles(ParticleTypes.HEART, a.getX(), a.getY() + a.getBbHeight(), a.getZ(), 6, 0.3, 0.3, 0.3, 0);
            e.setCanceled(true);
        } else if (s.is(RebirthPlus.TREAT.get())) {
            t.putInt("j", Math.min(100, t.getInt("j") + 30));
            t.putInt("h", Math.min(100, t.getInt("h") + 10));
            xp(p, a, t, 4);
            if (!p.isCreative()) s.shrink(1);
            l.sendParticles(ParticleTypes.HEART, a.getX(), a.getY() + a.getBbHeight(), a.getZ(), 10, 0.4, 0.3, 0.4, 0);
            e.setCanceled(true);
        } else if (s.isEmpty() && p.isShiftKeyDown()) {
            if (now() - t.getLong("p") < 60_000) return;
            t.putLong("p", now());
            t.putInt("j", Math.min(100, t.getInt("j") + 3));
            xp(p, a, t, 1);
            l.sendParticles(ParticleTypes.HEART, a.getX(), a.getY() + a.getBbHeight(), a.getZ(), 3, 0.2, 0.2, 0.2, 0);
            e.setCanceled(true);
        } else return;
        save(a, t);
        remember(p, a, t);
    }

    /** fiche de l'animal (jumelles / carnet) */
    static void info(ServerPlayer p, Animal a) {
        CompoundTag t = tick(a);
        CompoundTag o = new CompoundTag();
        o.putString("n", name(a, t));
        o.putString("type", BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString());
        o.putString("v", a.getPersistentData().getString("rbv"));
        o.putBoolean("owned", t.contains("o"));
        o.putBoolean("mine", t.getString("o").equals(p.getStringUUID()));
        o.putInt("h", t.getInt("h")); o.putInt("j", t.getInt("j")); o.putInt("l", Math.max(1, t.getInt("l"))); o.putInt("x", t.getInt("x"));
        o.putBoolean("baby", a.isBaby());
        o.putFloat("hp", a.getHealth()); o.putFloat("mhp", a.getMaxHealth());
        Net.to(p, new Net.Sync("petinfo", o));
    }

    /** liste "Mes animaux" (30 max) */
    static void remember(ServerPlayer p, Entity e, CompoundTag t) {
        PlayerData d = Logic.pd(p);
        ListTag l = d.naturalist.getList("pets", Tag.TAG_COMPOUND);
        String id = e.getStringUUID();
        l.removeIf(x -> ((CompoundTag) x).getString("u").equals(id));
        CompoundTag o = new CompoundTag();
        o.putString("u", id); o.putString("n", name(e, t)); o.putString("type", BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
        o.putInt("l", Math.max(1, t.getInt("l"))); o.putInt("h", t.getInt("h")); o.putInt("j", t.getInt("j"));
        o.putString("v", e.getPersistentData().getString("rbv"));
        l.add(0, o);
        while (l.size() > 30) l.remove(l.size() - 1);
        d.naturalist.put("pets", l);
        Logic.dirty();
    }

    // ------------------------------------------------------------------ variantes rares
    /** un animal apparait pour la premiere fois : ~1 % de chances d'etre une variante rare */
    public static void spawned(Entity e) {
        if (!(e instanceof Animal) || e.getPersistentData().contains("rbv")) return;
        var r = e.level().random;
        e.getPersistentData().putString("rbv", r.nextInt(100) == 0 ? VARIANTS[r.nextInt(VARIANTS.length)] : "");
    }

    /** bebe : herite de la variante d'un parent (beaucoup plus souvent si le parent est heureux) */
    public static void baby(Entity parentA, Entity parentB, Entity child) {
        if (child == null) return;
        String va = parentA == null ? "" : parentA.getPersistentData().getString("rbv"), vb = parentB == null ? "" : parentB.getPersistentData().getString("rbv");
        String v = !va.isEmpty() ? va : vb;
        var r = child.level().random;
        boolean happy = (parentA != null && happy(parentA)) || (parentB != null && happy(parentB));
        String out = "";
        if (!v.isEmpty() && r.nextInt(100) < (happy ? 60 : 25)) out = v;
        else if (happy && r.nextInt(100) < 4) out = VARIANTS[r.nextInt(VARIANTS.length)];
        child.getPersistentData().putString("rbv", out);
    }

    /** envoie la variante au joueur qui commence a voir l'animal (pour la teinte) */
    public static void tracked(ServerPlayer p, Entity e) {
        String v = e.getPersistentData().getString("rbv");
        if (v.isEmpty()) return;
        CompoundTag t = new CompoundTag();
        t.putInt("id", e.getId()); t.putString("v", v);
        Net.to(p, new Net.Sync("variant", t));
    }

    /** un animal heureux donne un peu plus a sa mort */
    public static void drops(Entity e, Collection<net.minecraft.world.entity.item.ItemEntity> drops) {
        if (!happy(e) || drops.isEmpty()) return;
        var first = drops.iterator().next();
        drops.add(new net.minecraft.world.entity.item.ItemEntity(e.level(), e.getX(), e.getY(), e.getZ(), first.getItem().copy()));
    }
}

package rebirth.plus.wild;

import com.mojang.datafixers.util.Pair;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import rebirth.plus.RebirthPlus;
import rebirth.plus.net.Net;
import rebirth.plus.server.Logic;
import rebirth.plus.skill.Bound;
import rebirth.plus.skill.SkillTree;
import rebirth.plus.skill.Skills;

import java.util.*;
import java.util.function.Supplier;

/** Equipement des arbres (v9) : grappin, bottes de vitesse + planeur, boussole des structures, sacs Sophisticated, canne legendaire. */
public final class ExploGear {
    private ExploGear() {}

    public static final UUID BOOTS_SPEED = UUID.fromString("6b1c0e10-9a51-4c1f-8a0a-0e5f0a9d0010");
    public static final int GRAPPLE_RANGE = 30, GRAPPLE_RANGE2 = 45;
    public static final long GRAPPLE_CD = 3000, COMPASS_CD = 60_000;

    private static final Map<UUID, Long> GRAPPLE_LAST = new HashMap<>(), COMPASS_LAST = new HashMap<>();
    /** pas de degats de chute jusqu'a ce moment (apres un grappin) */
    private static final Map<UUID, Long> NO_FALL = new HashMap<>();

    /** objet donne par chaque noeud (les sacs Sophisticated ne sont pas lies : ce sont les objets d'un autre mod) */
    public static final Map<String, Supplier<ItemStack>> ITEM_OF = new LinkedHashMap<>();
    private static final Set<String> NOT_BOUND = Set.of("sac", "sac2", "apprenti");

    /** « Recuperer » seulement pour l'equipement lie (pas les sacs ni le chaudron : sinon on en aurait gratuitement) */
    public static boolean recoverable(String node) { return ITEM_OF.containsKey(node) && !NOT_BOUND.contains(node); }

    static {
        ITEM_OF.put("bottes", () -> new ItemStack(RebirthPlus.SPEED_BOOTS.get()));
        ITEM_OF.put("grappin", () -> new ItemStack(RebirthPlus.GRAPPLE.get()));
        ITEM_OF.put("boussole", () -> new ItemStack(RebirthPlus.STRUCTURE_COMPASS.get()));
        ITEM_OF.put("canne_legendaire", () -> new ItemStack(RebirthPlus.LEGENDARY_ROD.get()));
        ITEM_OF.put("apprenti", () -> new ItemStack(RebirthPlus.HERBALIST_CAULDRON.get()));
        ITEM_OF.put("sac", () -> foreign("sophisticatedbackpacks:iron_backpack"));
        ITEM_OF.put("sac2", () -> foreign("sophisticatedbackpacks:gold_backpack"));
        Skills.UNAVAILABLE.put("explo:sac", () -> foreign("sophisticatedbackpacks:iron_backpack").isEmpty());
        Skills.UNAVAILABLE.put("explo:sac2", () -> foreign("sophisticatedbackpacks:gold_backpack").isEmpty());
    }

    /** a appeler au demarrage du mod (charge les objets des noeuds) */
    public static void init() {}

    static ItemStack foreign(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Item it = rl == null ? null : BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
        return it == null || it == Items.AIR ? ItemStack.EMPTY : new ItemStack(it);
    }

    /** appele apres l'achat d'un noeud : donne l'objet */
    public static void bought(ServerPlayer p, SkillTree.Node n) {
        Supplier<ItemStack> s = ITEM_OF.get(n.id());
        if (s == null) return;
        ItemStack st = s.get();
        if (st.isEmpty()) return;
        if (NOT_BOUND.contains(n.id())) { if (!p.getInventory().add(st)) p.drop(st, false); }
        else Bound.give(p, st, n.id());
    }

    // ------------------------------------------------------------------ grappin
    /** tire le joueur vers target ; faux si en recharge, trop loin, pas debloque ou en event */
    public static boolean pull(ServerPlayer p, Vec3 target) {
        if (!Skills.on(p, "explo", "grappin")) return false;
        int range = Skills.has(p, "explo", "grappin2") ? GRAPPLE_RANGE2 : GRAPPLE_RANGE;
        Vec3 from = p.getEyePosition();
        if (from.distanceTo(target) > range + 0.5) return false;
        long now = System.currentTimeMillis();
        Long last = GRAPPLE_LAST.get(p.getUUID());
        if (last != null && now - last < GRAPPLE_CD) return false;
        GRAPPLE_LAST.put(p.getUUID(), now);
        Vec3 d = target.subtract(p.position());
        double len = d.length();
        if (len < 0.01) return false;
        double speed = Math.min(2.2, 0.6 + len * 0.12);
        Vec3 v = d.scale(speed / len).add(0, 0.25, 0);
        p.setDeltaMovement(v);
        p.hurtMarked = true;
        p.fallDistance = 0;
        NO_FALL.put(p.getUUID(), now + 1500 + (long) (len * 40));
        p.level().playSound(null, p.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.8f, 1.4f);
        return true;
    }

    public static boolean noFall(ServerPlayer p) {
        Long t = NO_FALL.get(p.getUUID());
        return t != null && System.currentTimeMillis() < t;
    }

    public static class Grapple extends Item {
        public Grapple(Properties p) { super(p); }

        @Override
        public InteractionResultHolder<ItemStack> use(Level l, Player pl, InteractionHand h) {
            ItemStack s = pl.getItemInHand(h);
            if (!(pl instanceof ServerPlayer p)) return InteractionResultHolder.success(s);
            if (!Bound.canUse(p, s)) { Logic.notify(p, "toast", "Grappin", "Ce grappin n'est pas à toi", 0xF87171, "✖"); return InteractionResultHolder.fail(s); }
            if (!Skills.active(p)) { Logic.notify(p, "toast", "Grappin", "Coupé pendant les events", 0xF87171, "✖"); return InteractionResultHolder.fail(s); }
            int range = Skills.has(p, "explo", "grappin2") ? GRAPPLE_RANGE2 : GRAPPLE_RANGE;
            Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(range));
            BlockHitResult hit = l.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.BLOCK) { l.playSound(null, p.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 0.6f, 0.7f); return InteractionResultHolder.fail(s); }
            Vec3 target = Vec3.atCenterOf(hit.getBlockPos()).add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.8));
            if (pull(p, target)) {
                p.getCooldowns().addCooldown(this, (int) (GRAPPLE_CD / 50));
                ((ServerLevel) l).sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, target.x, target.y, target.z, 8, 0.2, 0.2, 0.2, 0.1);
                return InteractionResultHolder.success(s);
            }
            return InteractionResultHolder.fail(s);
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> t, TooltipFlag f) {
            t.add(Component.literal("Clic droit vers un bloc : tire-toi jusqu'à lui").withStyle(ChatFormatting.AQUA));
            owner(s, t);
        }
    }

    static void owner(ItemStack s, List<Component> t) {
        if (Bound.isBound(s)) t.add(Component.literal("Lié à " + s.getTag().getString("rb_oname")).withStyle(ChatFormatting.DARK_GRAY));
    }

    // ------------------------------------------------------------------ bottes + planeur
    public static class SpeedBoots extends ArmorItem {
        public SpeedBoots(Properties p) { super(ArmorMaterials.LEATHER, Type.BOOTS, p); }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> t, TooltipFlag f) {
            t.add(Component.literal("+15 % de vitesse  •  Planeur : Maj en tombant").withStyle(ChatFormatting.AQUA));
            owner(s, t);
        }
    }

    /** equipement TECH porte au torse ou aux pieds : les bottes ne marchent pas */
    static boolean techGear(ServerPlayer p) {
        for (EquipmentSlot sl : new EquipmentSlot[]{EquipmentSlot.CHEST, EquipmentSlot.FEET}) {
            ItemStack s = p.getItemBySlot(sl);
            if (!s.isEmpty() && BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("rebirthtech")) return true;
        }
        return false;
    }

    static boolean bootsOn(ServerPlayer p) {
        ItemStack b = p.getItemBySlot(EquipmentSlot.FEET);
        return b.is(RebirthPlus.SPEED_BOOTS.get()) && Bound.canUse(p, b) && Skills.on(p, "explo", "bottes") && !techGear(p);
    }

    /** chaque seconde (via Powers.second) */
    public static void second(ServerPlayer p) {
        AttributeInstance sp = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (sp == null) return;
        boolean on = bootsOn(p);
        boolean has = sp.getModifier(BOOTS_SPEED) != null;
        if (on && !has) sp.addTransientModifier(new AttributeModifier(BOOTS_SPEED, "Bottes de vitesse", 0.15, AttributeModifier.Operation.MULTIPLY_BASE));
        else if (!on && has) sp.removeModifier(BOOTS_SPEED);
    }

    /** joueurs en train de planer */
    private static final Set<UUID> GLIDING = new HashSet<>();

    /** chaque tick : planeur (chute lente, jamais de montee) */
    public static void tick(ServerPlayer p) {
        UUID id = p.getUUID();
        if (p.onGround() || p.isInWater() || p.isFallFlying() || p.getAbilities().flying || !p.isShiftKeyDown()
                || !bootsOn(p) || !Skills.has(p, "explo", "planeur")) { GLIDING.remove(id); return; }
        // demarre apres 6 blocs de chute, puis continue tant que Maj est tenu en l'air
        if (!GLIDING.contains(id)) {
            if (p.fallDistance < 6 || p.getDeltaMovement().y >= 0) return;
            GLIDING.add(id);
        }
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 10, 0, true, false, false));
        p.fallDistance = 0;
    }

    // ------------------------------------------------------------------ boussole des structures
    public static class StructureCompass extends Item {
        public StructureCompass(Properties p) { super(p); }

        @Override
        public InteractionResultHolder<ItemStack> use(Level l, Player pl, InteractionHand h) {
            ItemStack s = pl.getItemInHand(h);
            if (pl instanceof ServerPlayer p) locate(p, s);
            return InteractionResultHolder.success(s);
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> t, TooltipFlag f) {
            t.add(Component.literal("Clic droit : la structure inconnue la plus proche").withStyle(ChatFormatting.AQUA));
            owner(s, t);
        }
    }

    static void locate(ServerPlayer p, ItemStack s) {
        if (!Bound.canUse(p, s)) { Logic.notify(p, "toast", "Boussole", "Cette boussole n'est pas à toi", 0xF87171, "✖"); return; }
        if (!Skills.on(p, "explo", "boussole")) { Logic.notify(p, "toast", "Boussole", "Coupée pendant les events", 0xF87171, "✖"); return; }
        long now = System.currentTimeMillis();
        Long last = COMPASS_LAST.get(p.getUUID());
        if (last != null && now - last < COMPASS_CD) { Logic.notify(p, "toast", "Boussole", "Recharge : " + (COMPASS_CD - (now - last)) / 1000 + " s", 0xF87171, "⌛"); return; }
        COMPASS_LAST.put(p.getUUID(), now);
        ServerLevel lvl = p.serverLevel();
        var reg = lvl.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Set<String> seen = new HashSet<>();
        for (var t : Logic.pd(p).explore.getList("structs", net.minecraft.nbt.Tag.TAG_STRING)) seen.add(t.getAsString());
        var possible = lvl.getChunkSource().getGenerator().getBiomeSource().possibleBiomes();
        List<Holder<Structure>> list = new ArrayList<>();
        for (var e : reg.entrySet()) {
            if (seen.contains(e.getKey().location().toString())) continue;
            boolean can = false;
            for (var b : e.getValue().biomes()) if (possible.contains(b)) { can = true; break; }
            if (can) list.add(reg.getHolderOrThrow(e.getKey()));
        }
        if (list.isEmpty()) { Logic.notify(p, "toast", "Boussole", "Tu as tout trouvé dans cette dimension !", 0x34D399, "✔"); return; }
        // recherche limitee (10 structures au hasard, 32 chunks) pour ne jamais figer le serveur
        Collections.shuffle(list, new Random());
        if (list.size() > 10) list = new ArrayList<>(list.subList(0, 10));
        Pair<BlockPos, Holder<Structure>> r = lvl.getChunkSource().getGenerator().findNearestMapStructure(lvl, HolderSet.direct(list), p.blockPosition(), 32, false);
        if (r == null) { Logic.notify(p, "toast", "Boussole", "Rien de nouveau tout près : réessaie plus loin", 0xF59E0B, "?"); return; }
        BlockPos b = r.getFirst();
        String name = rebirth.plus.server.Explore.pretty(r.getSecond().unwrapKey().map(k -> k.location().toString()).orElse("?"));
        CompoundTag w = new CompoundTag();
        w.putString("name", name); w.putInt("x", b.getX()); w.putInt("z", b.getZ());
        Net.to(p, new Net.Sync("waypoint", w));
        double dx = b.getX() - p.getX(), dz = b.getZ() - p.getZ();
        Logic.notify(p, "toast", name, Math.round(Math.hypot(dx, dz)) + " blocs " + rebirth.plus.server.Explore.direction(dx, dz) + " (GPS posé)", 0xFBBF24, "✧");
        lvl.playSound(null, p.blockPosition(), SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 0.8f, 1.2f);
    }

    // ------------------------------------------------------------------ canne legendaire
    public static class LegendaryRod extends FishingRodItem {
        public LegendaryRod(Properties p) { super(p); }

        @Override
        public InteractionResultHolder<ItemStack> use(Level l, Player pl, InteractionHand h) {
            if (!Bound.canUse(pl, pl.getItemInHand(h))) {
                if (pl instanceof ServerPlayer p) Logic.notify(p, "toast", "Canne", "Cette canne n'est pas à toi", 0xF87171, "✖");
                return InteractionResultHolder.fail(pl.getItemInHand(h));
            }
            return super.use(l, pl, h);
        }

        @Override
        public boolean isFoil(ItemStack s) { return true; }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> t, TooltipFlag f) {
            t.add(Component.literal("La canne légendaire : le mini-jeu le plus facile").withStyle(ChatFormatting.GOLD));
            owner(s, t);
        }
    }
}

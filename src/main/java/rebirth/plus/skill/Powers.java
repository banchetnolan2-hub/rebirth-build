package rebirth.plus.skill;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeMod;

import java.util.*;

/** Pouvoirs passifs des arbres Explo / Nature (tous coupes pendant un event, via Skills.on). */
public final class Powers {
    private Powers() {}

    public static final UUID MOUNT_SPEED = UUID.fromString("6b1c0e10-9a51-4c1f-8a0a-0e5f0a9d0001");
    public static final UUID MOUNT_HEALTH = UUID.fromString("6b1c0e10-9a51-4c1f-8a0a-0e5f0a9d0002");
    public static final UUID MOUNT_JUMP = UUID.fromString("6b1c0e10-9a51-4c1f-8a0a-0e5f0a9d0003");
    public static final UUID SWIM = UUID.fromString("6b1c0e10-9a51-4c1f-8a0a-0e5f0a9d0004");
    public static final UUID PET_HEALTH = UUID.fromString("6b1c0e10-9a51-4c1f-8a0a-0e5f0a9d0005");
    public static final UUID PET_DAMAGE = UUID.fromString("6b1c0e10-9a51-4c1f-8a0a-0e5f0a9d0006");

    /** au-dessus : les iles d'events (Y ~ 881) */
    public static final int ISLAND_Y = 800;

    /** derniere monture bonifiee par joueur (pour retirer le bonus quand il descend) */
    private static final Map<UUID, AbstractHorse> MOUNT = new HashMap<>();

    // ------------------------------------------------------------------ chute / degats
    /** distance de chute effective */
    public static float fall(ServerPlayer p, float dist) {
        if (!Skills.active(p)) return dist;
        if (rebirth.plus.wild.ExploGear.noFall(p)) return 0;
        if (Skills.has(p, "explo", "pied_chevre") && dist < 8) return 0;
        if (Skills.has(p, "explo", "pas_leger")) return dist * 0.7f;
        return dist;
    }

    /** multiplicateur des degats recus */
    public static float hurtMult(ServerPlayer p, DamageSource s) {
        if (s.getEntity() instanceof Enemy && p.getY() < ISLAND_Y && Skills.on(p, "explo", "cuir_epais")) return 0.9f;
        return 1f;
    }

    // ------------------------------------------------------------------ chaque seconde
    public static void second(ServerPlayer p) {
        boolean act = Skills.active(p);
        if (!act) rebirth.plus.wild.Tisanes.clear(p);
        // vision nocturne sous la couche 40
        if (act && Skills.has(p, "explo", "oeil_nuit") && p.getY() < 40) keepEffect(p, new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, true));
        // nage
        modifier(p.getAttribute(ForgeMod.SWIM_SPEED.get()), SWIM, "Pied marin", 0.3, AttributeModifier.Operation.MULTIPLY_BASE, act && Skills.has(p, "explo", "pied_marin"));
        mount(p, act);
        rebirth.plus.wild.ExploGear.second(p);
        pets(p, act);
        if (act && Skills.has(p, "nature", "pouce_vert") && p.tickCount % 100 < 20) greenThumb(p);
    }

    private static void mount(ServerPlayer p, boolean act) {
        AbstractHorse h = p.getVehicle() instanceof AbstractHorse a && a.isTamed() ? a : null;
        AbstractHorse last = MOUNT.get(p.getUUID());
        if (last != null && last != h) { clearMount(last); MOUNT.remove(p.getUUID()); }
        if (h == null) return;
        boolean c1 = act && Skills.has(p, "explo", "cavalier"), c2 = act && Skills.has(p, "explo", "grand_cavalier");
        if (!c1 && !c2) { clearMount(h); MOUNT.remove(p.getUUID()); return; }
        // les deux pouvoirs ne s'additionnent pas : on retire puis on remet la bonne valeur
        AttributeInstance sp = h.getAttribute(Attributes.MOVEMENT_SPEED);
        double want = c2 ? 0.4 : 0.2;
        if (sp != null && (sp.getModifier(MOUNT_SPEED) == null || sp.getModifier(MOUNT_SPEED).getAmount() != want)) sp.removeModifier(MOUNT_SPEED);
        modifier(sp, MOUNT_SPEED, "Cavalier", want, AttributeModifier.Operation.MULTIPLY_BASE, true);
        modifier(h.getAttribute(Attributes.MAX_HEALTH), MOUNT_HEALTH, "Cavalier", 4, AttributeModifier.Operation.ADDITION, true);
        modifier(h.getAttribute(Attributes.JUMP_STRENGTH), MOUNT_JUMP, "Grand cavalier", 0.2, AttributeModifier.Operation.ADDITION, c2);
        MOUNT.put(p.getUUID(), h);
    }

    private static void clearMount(AbstractHorse h) {
        for (Attribute a : new Attribute[]{Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH}) {
            AttributeInstance i = h.getAttribute(a);
            if (i != null) i.removeModifier(a == Attributes.MOVEMENT_SPEED ? MOUNT_SPEED : MOUNT_JUMP);
        }
        AttributeInstance hp = h.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null && hp.getModifier(MOUNT_HEALTH) != null) { hp.removeModifier(MOUNT_HEALTH); h.setHealth(Math.min(h.getHealth(), h.getMaxHealth())); }
    }

    /** chien / chat (ami des betes, compagnon) + familier qui donne un effet */
    private static void pets(ServerPlayer p, boolean act) {
        boolean friend = act && Skills.has(p, "nature", "ami_betes"), fighter = act && Skills.has(p, "nature", "compagnon"), fam = act && Skills.has(p, "nature", "familier");
        if (!Skills.has(p, "nature", "ami_betes") && !Skills.has(p, "nature", "familier")) return;
        boolean luck = false, night = false, speed = false;
        for (TamableAnimal a : p.level().getEntitiesOfClass(TamableAnimal.class, p.getBoundingBox().inflate(32), a -> p.getUUID().equals(a.getOwnerUUID()))) {
            boolean dogOrCat = a instanceof Wolf || a instanceof Cat;
            if (dogOrCat) {
                AttributeInstance hp = a.getAttribute(Attributes.MAX_HEALTH);
                modifier(hp, PET_HEALTH, "Ami des bêtes", 8, AttributeModifier.Operation.ADDITION, friend);
                if (!friend && a.getHealth() > a.getMaxHealth()) a.setHealth(a.getMaxHealth());
                if (friend && a.getHealth() < a.getMaxHealth()) keepEffect(a, new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false));
            }
            if (a instanceof Wolf) modifier(a.getAttribute(Attributes.ATTACK_DAMAGE), PET_DAMAGE, "Compagnon", 0.5, AttributeModifier.Operation.MULTIPLY_BASE, fighter);
            if (fam && a.distanceToSqr(p) < 16 * 16) {
                if (a instanceof Parrot) luck = true;
                else if (a instanceof Cat) night = true;
                else if (a instanceof Wolf) speed = true;
            }
        }
        if (luck) keepEffect(p, new MobEffectInstance(MobEffects.LUCK, 60, 0, true, false, true));
        if (night) keepEffect(p, new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, true));
        if (speed) keepEffect(p, new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0, true, false, true));
    }

    /** pouce vert : quelques cultures proches poussent un cran de plus de temps en temps */
    private static void greenThumb(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        BlockPos c = p.blockPosition();
        for (int i = 0; i < 6; i++) {
            BlockPos q = c.offset(l.random.nextInt(9) - 4, l.random.nextInt(3) - 1, l.random.nextInt(9) - 4);
            BlockState s = l.getBlockState(q);
            if (s.getBlock() instanceof CropBlock crop && !crop.isMaxAge(s) && l.random.nextInt(4) == 0) l.setBlock(q, crop.getStateForAge(crop.getAge(s) + 1), 2);
        }
    }

    // ------------------------------------------------------------------ cueilleur
    /** baies x2 : cueillette d'un buisson mur (clic droit) */
    public static void berries(ServerPlayer p, BlockPos pos, BlockState s) {
        if (!Skills.on(p, "nature", "cueilleur")) return;
        if (s.getBlock() instanceof net.minecraft.world.level.block.SweetBerryBushBlock && s.getValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE) >= 2)
            net.minecraft.world.level.block.Block.popResource(p.level(), pos, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SWEET_BERRIES, s.getValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE) == 3 ? 2 : 1));
        else if (net.minecraft.world.level.block.CaveVines.hasGlowBerries(s))
            net.minecraft.world.level.block.Block.popResource(p.level(), pos, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GLOW_BERRIES));
    }

    /** pommes x2 : chance de pomme en plus en cassant des feuilles de chene */
    public static void leaves(ServerPlayer p, BlockPos pos, BlockState s) {
        if (!Skills.on(p, "nature", "cueilleur")) return;
        if ((s.is(net.minecraft.world.level.block.Blocks.OAK_LEAVES) || s.is(net.minecraft.world.level.block.Blocks.DARK_OAK_LEAVES)) && p.getRandom().nextInt(200) == 0)
            net.minecraft.world.level.block.Block.popResource(p.level(), pos, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.APPLE));
    }

    // ------------------------------------------------------------------ outils
    /** ajoute (on) ou retire (off) un modificateur a UUID fixe */
    static void modifier(AttributeInstance i, UUID id, String name, double amount, AttributeModifier.Operation op, boolean on) {
        if (i == null) return;
        boolean has = i.getModifier(id) != null;
        if (on && !has) i.addTransientModifier(new AttributeModifier(id, name, amount, op));
        else if (!on && has) i.removeModifier(id);
    }

    /** remet l'effet quand il va finir (evite le clignotement de la vision nocturne) */
    static void keepEffect(LivingEntity e, MobEffectInstance want) {
        MobEffectInstance cur = e.getEffect(want.getEffect());
        if (cur == null || (cur.getAmplifier() <= want.getAmplifier() && cur.getDuration() < want.getDuration() - 40)) e.addEffect(want);
    }

    /** Explo / Nature coins : +25 % avec le sommet de l'arbre */
    public static double coinMult(ServerPlayer p, String tree) {
        return Skills.has(p, tree, tree.equals("explo") ? "maitre" : "gardien") ? 1.25 : 1.0;
    }
}

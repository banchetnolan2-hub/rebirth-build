package rebirth.plus.wild;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import rebirth.plus.RebirthPlus;
import rebirth.plus.server.Logic;
import rebirth.plus.skill.Skills;

import java.util.*;

/** Herbes rares (6) + chaudron d'herboriste + tisanes a effets (v9). */
public final class Tisanes {
    private Tisanes() {}

    /** herbe -> nom, effet, niveau de recette (1 = Tisanes I, 2 = Tisanes II), couleur */
    public record Herb(String id, String name, String tisane, MobEffect effect, int level, int color) {}

    public static final Map<String, Herb> HERBS = new LinkedHashMap<>();

    private static void h(String id, String name, String tisane, MobEffect e, int lvl, int color) { HERBS.put(id, new Herb(id, name, tisane, e, lvl, color)); }

    static {
        h("sauge_desert", "Sauge du désert", "Tisane de sauge", MobEffects.FIRE_RESISTANCE, 1, 0xD9A066);
        h("menthe_glaces", "Menthe des glaces", "Tisane de menthe", MobEffects.MOVEMENT_SPEED, 1, 0x7DD3FC);
        h("mousse_grottes", "Mousse des grottes", "Tisane de mousse", MobEffects.WATER_BREATHING, 1, 0x65A30D);
        h("lys_lune", "Lys de lune", "Tisane de lys", MobEffects.NIGHT_VISION, 2, 0xC4B5FD);
        h("fleur_cimes", "Fleur des cimes", "Tisane des cimes", MobEffects.JUMP, 2, 0xF9A8D4);
        h("racine_braise", "Racine de braise", "Tisane de braise", MobEffects.LUCK, 2, 0xEF4444);
    }

    /** base 5 min ; x2 avec Tisanes II */
    public static final int BASE_TICKS = 5 * 60 * 20;

    /** effets donnes par une tisane : PlayerData.v7.tisfx = {id d'effet : fin (temps de jeu)} (survit aux redemarrages) */
    private static CompoundTag fx(ServerPlayer p) {
        var d = Logic.pd(p);
        CompoundTag t = d.v7.getCompound("tisfx");
        d.v7.put("tisfx", t);
        return t;
    }

    // ------------------------------------------------------------------ preparer / boire
    /** une tisane de cette herbe (vide si la recette n'est pas debloquee) */
    public static ItemStack brew(ServerPlayer p, String herb) {
        Herb h = HERBS.get(herb);
        if (h == null || !Skills.has(p, "nature", "apprenti")) return ItemStack.EMPTY;
        if (!Skills.has(p, "nature", h.level() == 1 ? "tisanes1" : "tisanes2")) return ItemStack.EMPTY;
        ItemStack s = new ItemStack(RebirthPlus.TISANE.get());
        s.getOrCreateTag().putString("rb_tisane", herb);
        s.getTag().putInt("ticks", Skills.has(p, "nature", "tisanes2") ? BASE_TICKS * 2 : BASE_TICKS);
        return s;
    }

    public static void drink(ServerPlayer p, ItemStack s) {
        if (s.isEmpty() || !s.hasTag()) return;
        Herb h = HERBS.get(s.getTag().getString("rb_tisane"));
        if (h == null) return;
        if (!Skills.active(p)) { Logic.notify(p, "toast", "Tisane", "Sans effet pendant les events", 0xF87171, "✖"); return; }
        int ticks = Math.max(20, s.getTag().getInt("ticks"));
        p.addEffect(new MobEffectInstance(h.effect(), ticks, 0, false, true, true));
        var key = BuiltInRegistries.MOB_EFFECT.getKey(h.effect());
        if (key != null) { fx(p).putLong(key.toString(), p.level().getGameTime() + ticks); Logic.dirty(); }
        CompoundCount.add(p, h.id());
    }

    /** retire les effets des tisanes (inscription a un event) ; les autres effets restent */
    public static void clear(ServerPlayer p) {
        var d = Logic.pd(p);
        if (!d.v7.contains("tisfx")) return;
        CompoundTag t = d.v7.getCompound("tisfx");
        long now = p.level().getGameTime();
        for (String k : t.getAllKeys()) {
            if (t.getLong(k) <= now) continue; // tisane deja finie : l'effet actuel vient d'ailleurs
            MobEffect e = BuiltInRegistries.MOB_EFFECT.get(new net.minecraft.resources.ResourceLocation(k));
            MobEffectInstance cur = e == null ? null : p.getEffect(e);
            // amplificateur 0 seulement : les effets des events (ex. saut 128) ne sont jamais touches
            if (cur != null && cur.getAmplifier() == 0) p.removeEffect(e);
        }
        d.v7.remove("tisfx");
        Logic.dirty();
    }

    /** nombre de tisanes differentes deja bues (succes) */
    static final class CompoundCount {
        static void add(ServerPlayer p, String herb) {
            var d = Logic.pd(p);
            var t = d.v7.getCompound("tis");
            t.putBoolean(herb, true);
            d.v7.put("tis", t);
            Logic.dirty();
        }
    }

    public static int kinds(rebirth.plus.data.PlayerData d) { return d.v7.getCompound("tis").size(); }

    // ------------------------------------------------------------------ cueillette
    /** herbe trouvee en cassant une plante (4 %), selon le biome et l'heure */
    public static void picked(ServerPlayer p, BlockPos pos, BlockState s) {
        if (!Skills.on(p, "nature", "herbes")) return;
        if (!(s.is(Blocks.GRASS) || s.is(Blocks.TALL_GRASS) || s.is(Blocks.FERN) || s.is(Blocks.LARGE_FERN) || s.is(net.minecraft.tags.BlockTags.FLOWERS)
                || s.is(Blocks.CRIMSON_ROOTS) || s.is(Blocks.WARPED_ROOTS) || s.is(Blocks.NETHER_SPROUTS) || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.AZALEA))) return;
        if (p.getRandom().nextInt(25) != 0) return;
        String herb = forPlace(p, pos);
        if (herb == null) return;
        Block.popResource(p.level(), pos, new ItemStack(RebirthPlus.HERB_BLOCKS.get(herb).get()));
        p.displayClientMessage(Component.literal("❀ Herbe rare : " + HERBS.get(herb).name()).withStyle(ChatFormatting.GREEN), true);
    }

    static String forPlace(ServerPlayer p, BlockPos pos) {
        Level l = p.level();
        var b = l.getBiome(pos);
        if (l.dimension() == Level.NETHER) return "racine_braise";
        if (b.is(Biomes.LUSH_CAVES)) return "mousse_grottes";
        if (!l.isDay() && l.dimension() == Level.OVERWORLD) return "lys_lune";
        if (b.is(BiomeTags.IS_MOUNTAIN) || b.is(Biomes.MEADOW) || b.is(Biomes.JAGGED_PEAKS) || b.is(Biomes.FROZEN_PEAKS) || b.is(Biomes.STONY_PEAKS)) return "fleur_cimes";
        if (b.is(Biomes.DESERT) || b.is(BiomeTags.IS_BADLANDS) || b.is(Biomes.SAVANNA)) return "sauge_desert";
        if (b.value().coldEnoughToSnow(pos) || b.is(Biomes.SNOWY_PLAINS) || b.is(Biomes.SNOWY_TAIGA) || b.is(Biomes.ICE_SPIKES)) return "menthe_glaces";
        return null;
    }

    // ------------------------------------------------------------------ objets / blocs
    /** tisane : se boit comme une potion */
    public static class TisaneItem extends Item {
        public TisaneItem(Properties p) { super(p); }

        @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.DRINK; }
        @Override public int getUseDuration(ItemStack s) { return 32; }

        @Override
        public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) { return ItemUtils.startUsingInstantly(l, p, h); }

        @Override
        public ItemStack finishUsingItem(ItemStack s, Level l, LivingEntity e) {
            if (e instanceof ServerPlayer p) {
                drink(p, s);
                if (!p.getAbilities().instabuild) {
                    s.shrink(1);
                    ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                    if (s.isEmpty()) return bottle;
                    if (!p.getInventory().add(bottle)) p.drop(bottle, false);
                }
            }
            return s;
        }

        @Override
        public Component getName(ItemStack s) {
            Herb h = s.hasTag() ? HERBS.get(s.getTag().getString("rb_tisane")) : null;
            return h == null ? super.getName(s) : Component.literal(h.tisane());
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> t, TooltipFlag f) {
            Herb h = s.hasTag() ? HERBS.get(s.getTag().getString("rb_tisane")) : null;
            if (h == null) return;
            int min = Math.max(1, s.getTag().getInt("ticks") / 1200);
            t.add(Component.literal(h.effect().getDisplayName().getString() + " (" + min + " min)").withStyle(ChatFormatting.BLUE));
        }
    }

    /** chaudron d'herboriste : clic droit avec une herbe rare + une fiole d'eau dans l'inventaire */
    public static class Cauldron extends Block {
        public Cauldron(Properties p) { super(p); }

        @Override
        @SuppressWarnings("deprecation")
        public InteractionResult use(BlockState st, Level l, BlockPos pos, Player pl, InteractionHand hand, BlockHitResult hit) {
            if (!(pl instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            ItemStack inHand = p.getItemInHand(hand);
            String herb = null;
            for (var e : RebirthPlus.HERB_BLOCKS.entrySet()) if (inHand.is(e.getValue().get().asItem())) herb = e.getKey();
            if (herb == null) { p.displayClientMessage(Component.literal("Clic droit avec une herbe rare (et une fiole d'eau dans ton sac)").withStyle(ChatFormatting.GRAY), true); return InteractionResult.CONSUME; }
            if (!Skills.has(p, "nature", "apprenti")) { p.displayClientMessage(Component.literal("Débloque « Apprenti naturaliste » dans l'arbre Nature").withStyle(ChatFormatting.RED), true); return InteractionResult.CONSUME; }
            ItemStack t = brew(p, herb);
            if (t.isEmpty()) { p.displayClientMessage(Component.literal("Recette pas encore débloquée (arbre Nature : Tisanes)").withStyle(ChatFormatting.RED), true); return InteractionResult.CONSUME; }
            int water = -1;
            for (int i = 0; i < p.getInventory().items.size(); i++) {
                ItemStack s = p.getInventory().items.get(i);
                if (s.is(Items.POTION) && PotionUtils.getPotion(s) == Potions.WATER) { water = i; break; }
            }
            if (water < 0 && !p.getAbilities().instabuild) { p.displayClientMessage(Component.literal("Il te faut une fiole d'eau").withStyle(ChatFormatting.RED), true); return InteractionResult.CONSUME; }
            if (!p.getAbilities().instabuild) { inHand.shrink(1); p.getInventory().items.get(water).shrink(1); }
            if (!p.getInventory().add(t)) p.drop(t, false);
            l.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8f, 1.2f);
            ((net.minecraft.server.level.ServerLevel) l).sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 10, 0.3, 0.2, 0.3, 0);
            return InteractionResult.CONSUME;
        }
    }

    static String id(Item i) { return BuiltInRegistries.ITEM.getKey(i).toString(); }
}

package rebirth.plus.wild;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import rebirth.plus.RebirthPlus;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Carte au tresor. Commune : le X est marque (coordonnees exactes). Rare (3 etapes) et legendaire (5 etapes) :
 * une chaine d'indices, chaque etape revele la suivante, puis le X final (a 8 blocs pres).
 * Clic droit : lire l'indice ; pres du X : deterrer le tresor.
 */
public class TreasureMap extends Item {
    public static final String[] RARITY = {"commune", "rare", "légendaire"};
    private static final String[] DIRS = {"l'est", "le sud-est", "le sud", "le sud-ouest", "l'ouest", "le nord-ouest", "le nord", "le nord-est"};

    public TreasureMap(Properties p) { super(p); }

    public static ItemStack of(int rarity) {
        ItemStack s = new ItemStack(RebirthPlus.TREASURE_MAP.get());
        s.getOrCreateTag().putInt("r", Math.max(0, Math.min(2, rarity)));
        return s;
    }

    public static int rarity(ItemStack s) { return s.hasTag() ? s.getTag().getInt("r") : 0; }

    @Override
    public Rarity getRarity(ItemStack s) { return switch (rarity(s)) { case 2 -> Rarity.EPIC; case 1 -> Rarity.RARE; default -> Rarity.UNCOMMON; }; }

    @Override
    public Component getName(ItemStack s) { return Component.literal("Carte au trésor " + RARITY[rarity(s)]); }

    @Override
    public boolean isFoil(ItemStack s) { return rarity(s) == 2; }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
        CompoundTag t = s.getOrCreateTag();
        if (!t.contains("steps")) tip.add(Component.literal("Clic droit pour déchiffrer la carte").withStyle(ChatFormatting.GRAY));
        else {
            int i = t.getInt("i"), n = t.getList("steps", 10).size();
            tip.add(Component.literal("Étape " + Math.min(i + 1, n) + " / " + n).withStyle(ChatFormatting.GOLD));
            tip.add(Component.literal(t.getList("steps", 10).getCompound(Math.min(i, n - 1)).getString("c")).withStyle(ChatFormatting.GRAY));
        }
    }

    private static String dir(double dx, double dz) {
        double a = Math.toDegrees(Math.atan2(dz, dx));
        int k = (int) Math.floorMod(Math.round(a / 45.0), 8);
        return DIRS[k];
    }

    /** prepare les etapes a partir de la position du joueur */
    private static void init(ServerPlayer p, ItemStack s) {
        CompoundTag t = s.getOrCreateTag();
        int r = rarity(s), n = r == 0 ? 1 : r == 1 ? 3 : 5;
        RandomSource rand = p.getRandom();
        ServerLevel l = p.serverLevel();
        double x = p.getX(), z = p.getZ();
        ListTag steps = new ListTag();
        for (int i = 0; i < n; i++) {
            double ang = rand.nextDouble() * Math.PI * 2;
            int dist = (r == 0 ? 250 : 140) + rand.nextInt(r == 0 ? 400 : 220);
            int nx = (int) Math.round(x + Math.cos(ang) * dist), nz = (int) Math.round(z + Math.sin(ang) * dist);
            CompoundTag st = new CompoundTag();
            st.putInt("x", nx); st.putInt("z", nz);
            String biome = l.getBiome(new BlockPos(nx, 64, nz)).unwrapKey().map(k -> rebirth.plus.server.Explore.pretty(k.location().toString())).orElse("?");
            boolean last = i == n - 1;
            String clue;
            if (r == 0) clue = "Le X est marqué en X " + nx + " / Z " + nz + " (" + biome + ")";
            else if (last) clue = "Le trésor dort vers X " + (nx + rand.nextInt(17) - 8) + " / Z " + (nz + rand.nextInt(17) - 8) + " : cherche à 8 blocs près !";
            else clue = "Marche environ " + Math.round(dist / 10.0) * 10 + " blocs vers " + dir(nx - x, nz - z) + ", jusqu'à : " + biome + ".";
            st.putString("c", clue);
            st.putString("b", biome);
            steps.add(st);
            x = nx; z = nz;
        }
        t.put("steps", steps);
        t.putInt("i", 0);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        CompoundTag t = s.getOrCreateTag();
        if (!t.contains("steps")) {
            init(p, s);
            p.playNotifySound(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1f);
            show(p, s, "Tu déchiffres la carte…");
            return InteractionResultHolder.success(s);
        }
        ListTag steps = t.getList("steps", 10);
        int i = t.getInt("i");
        CompoundTag st = steps.getCompound(Math.min(i, steps.size() - 1));
        double d = Math.hypot(st.getInt("x") + 0.5 - p.getX(), st.getInt("z") + 0.5 - p.getZ());
        boolean last = i >= steps.size() - 1;
        if (!last && d < 16) {
            t.putInt("i", i + 1);
            p.playNotifySound(net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.7f, 1.6f);
            show(p, s, "Étape trouvée ! Nouvel indice :");
            return InteractionResultHolder.success(s);
        }
        if (last && d < (rarity(s) == 0 ? 5 : 9)) {
            dig(p, st, rarity(s));
            s.shrink(1);
            return InteractionResultHolder.consume(s);
        }
        // chaud / froid
        String hint = d < 30 ? "Tu brûles !" : d < 80 ? "Tu chauffes…" : d < 200 ? "C'est encore loin." : "Très loin d'ici.";
        show(p, s, hint + " (" + Math.round(d) + " blocs)");
        return InteractionResultHolder.success(s);
    }

    private static void show(ServerPlayer p, ItemStack s, String head) {
        CompoundTag t = s.getOrCreateTag();
        ListTag steps = t.getList("steps", 10);
        int i = Math.min(t.getInt("i"), steps.size() - 1);
        p.sendSystemMessage(Component.literal("✧ " + head).withStyle(ChatFormatting.GOLD));
        p.sendSystemMessage(Component.literal("   " + steps.getCompound(i).getString("c")).withStyle(ChatFormatting.YELLOW));
        rebirth.plus.server.Logic.notify(p, "toast", "Carte au trésor " + RARITY[rarity(s)], steps.getCompound(i).getString("c"), 0xFFD166, "✧");
    }

    /** deterre le tresor : coffre juste sous la surface + Explo coins */
    private static void dig(ServerPlayer p, CompoundTag st, int r) {
        ServerLevel l = p.serverLevel();
        BlockPos top = l.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, p.blockPosition());
        BlockPos chest = top.below();
        l.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
        if (l.getBlockEntity(chest) instanceof ChestBlockEntity be) {
            RandomSource rand = p.getRandom();
            Item[] pool = {Items.GOLD_NUGGET, Items.AMETHYST_SHARD, Items.LANTERN, Items.CANDLE, Items.FLOWER_POT, Items.PAINTING, Items.GLOW_BERRIES, Items.SPYGLASS, Items.FIREWORK_ROCKET, Items.CAKE};
            int n = 4 + r * 3;
            for (int i = 0; i < n; i++) {
                Item it = pool[rand.nextInt(pool.length)];
                be.setItem(rand.nextInt(27), new ItemStack(it, it.getMaxStackSize() > 1 ? 1 + rand.nextInt(6) : 1));
            }
            if (r >= 1) be.setItem(13, of(rand.nextInt(4) == 0 ? Math.min(2, r + 1) : r));
            be.setChanged();
        }
        int coins = r == 0 ? 80 : r == 1 ? 250 : 700;
        rebirth.plus.server.Explore.gainPublic(p, coins, "Trésor déterré (" + RARITY[r] + ")");
        rebirth.plus.server.Logic.notify(p, "big", "TRÉSOR DÉTERRÉ !", "Un coffre est apparu sous tes pieds", 0xFFD166, "✧");
        l.sendParticles(net.minecraft.core.particles.ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 60, 0.6, 1, 0.6, 0.3);
        l.playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1f);
        if (r == 2) for (ServerPlayer o : rebirth.plus.server.Logic.server().getPlayerList().getPlayers())
            rebirth.plus.server.Logic.notify(o, "toast", "Trésor légendaire", p.getGameProfile().getName() + " a déterré un trésor légendaire !", 0xFFD166, "✧");
    }
}

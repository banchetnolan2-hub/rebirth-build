package rebirth.plus.server.ev;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import org.slf4j.Logger;
import rebirth.plus.server.Logic;

import java.util.Collection;
import java.util.List;

/** Petits outils communs aux events v6. */
public final class Ev {
    private static final Logger LOG = LogUtils.getLogger();
    private Ev() {}

    public static ServerLevel level() { return Logic.server().getLevel(Level.OVERWORLD); }
    public static List<ServerPlayer> players() { return Logic.server().getPlayerList().getPlayers(); }

    public static void log(String where, Exception e) { LOG.error("[REBIRTH events] {}", where, e); }

    /** commande en tant que serveur (silencieuse) */
    public static void cmd(String c) {
        try {
            var src = Logic.server().createCommandSourceStack().withSuppressedOutput().withPermission(4).withLevel(level());
            Logic.server().getCommands().performPrefixedCommand(src, c);
        } catch (Exception e) { log("cmd " + c, e); }
    }

    public static void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
        ServerLevel l = level();
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                    l.setBlock(new BlockPos(x, y, z), s, Block.UPDATE_CLIENTS);
    }

    public static void tp(ServerPlayer p, double x, double y, double z, float yaw) {
        if (p.isPassenger()) p.stopRiding();
        p.teleportTo(level(), x, y, z, yaw, 0);
        p.fallDistance = 0;
    }

    /** arrivee sur une ile : meme etiquettes que l'ancien systeme (la salle de controle s'en sert) */
    public static void arrive(Game g, ServerPlayer p) {
        if (p.getTags().contains("ev_here") && p.getTags().contains("ev_" + g.key)) return;
        if (p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL) { p.addTag("ev_av"); p.setGameMode(GameType.ADVENTURE); }
        p.addTag("ev_here"); p.addTag("ev_" + g.key);
        setScore(p.getScoreboardName(), "evisle", g.isl.num());
        title(List.of(p), g.isl.name(), g.how(), 0xC69BFF);
        sound(List.of(p), "minecraft:block.beacon.activate", 1f);
    }

    public static Objective obj(String name) {
        Scoreboard sb = Logic.server().getScoreboard();
        Objective o = sb.getObjective(name);
        if (o == null) o = sb.addObjective(name, ObjectiveCriteria.DUMMY, Component.literal(name), ObjectiveCriteria.RenderType.INTEGER);
        return o;
    }

    public static void setScore(String holder, String objective, int v) {
        Logic.server().getScoreboard().getOrCreatePlayerScore(holder, obj(objective)).setScore(v);
    }

    public static void addPoints(ServerPlayer p, int n) {
        var s = Logic.server().getScoreboard().getOrCreatePlayerScore(p.getScoreboardName(), obj("evpts"));
        s.setScore(s.getScore() + n);
    }

    public static void title(Collection<ServerPlayer> ps, String title, String sub, int color) {
        for (ServerPlayer p : ps) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(8, 50, 15));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub == null ? "" : sub).withStyle(s -> s.withColor(0xDDDDDD))));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title).withStyle(s -> s.withColor(TextColor.fromRgb(color)).withBold(true))));
        }
    }

    public static void sound(Collection<ServerPlayer> ps, String id, float pitch) {
        SoundEvent e = SoundEvent.createVariableRangeEvent(new ResourceLocation(id));
        for (ServerPlayer p : ps) p.playNotifySound(e, SoundSource.MASTER, 1f, pitch);
    }

    public static void freeze(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 6, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.JUMP, 30, 128, false, false));
    }

    public static void firework(ServerPlayer p) {
        ItemStack st = new ItemStack(Items.FIREWORK_ROCKET);
        CompoundTag fw = st.getOrCreateTagElement("Fireworks");
        net.minecraft.nbt.ListTag ex = new net.minecraft.nbt.ListTag();
        CompoundTag e = new CompoundTag(); e.putByte("Type", (byte) 1); e.putIntArray("Colors", new int[]{0xFFD700, 0xFF8C00}); ex.add(e);
        fw.put("Explosions", ex); fw.putByte("Flight", (byte) 1);
        level().addFreshEntity(new FireworkRocketEntity(level(), p.getX(), p.getY() + 1, p.getZ(), st));
    }

    public static String time(int ticks) {
        int s = ticks / 20;
        return String.format("%d:%02d", s / 60, s % 60);
    }

    public static String chrono(int ticks) {
        int s = ticks / 20;
        return String.format("%d:%02d.%d", s / 60, s % 60, (ticks % 20) / 2);
    }

    // ------------------------------------------------------------------ kit (objets marques, retires a la fin)
    public static ItemStack mark(ItemStack s) {
        s.getOrCreateTag().putBoolean("rb_ev", true);
        s.getOrCreateTag().putBoolean("Unbreakable", true);
        return s;
    }

    public static void give(ServerPlayer p, ItemStack s) {
        mark(s);
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    /** 1 epee, 2 arc, 3 epee + arc, 4 complet ; team -1 = pas d'equipe */
    static void kit(ServerPlayer p, int k, int team) {
        if (k == 1 || k == 3 || k == 4) give(p, new ItemStack(Items.IRON_SWORD));
        if (k == 2 || k == 3 || k == 4) { give(p, new ItemStack(Items.BOW)); give(p, new ItemStack(Items.ARROW, 64)); }
        if (k == 4) {
            give(p, new ItemStack(Items.SHIELD));
            give(p, new ItemStack(Items.COOKED_BEEF, 16));
            Item[] armor = {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int i = 0; i < 4; i++) {
                ItemStack a = mark(new ItemStack(armor[i]));
                if (team >= 0) a.getOrCreateTagElement("display").putInt("color", team == 0 ? 0xD03030 : 0x3050D0);
                if (p.getItemBySlot(slots[i]).isEmpty()) p.setItemSlot(slots[i], a);
                else if (!p.getInventory().add(a)) p.drop(a, false);
            }
        } else if (team >= 0) {
            ItemStack a = mark(new ItemStack(Items.LEATHER_CHESTPLATE));
            a.getOrCreateTagElement("display").putInt("color", team == 0 ? 0xD03030 : 0x3050D0);
            if (p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) p.setItemSlot(EquipmentSlot.CHEST, a);
        }
    }

    /** retire tous les objets donnes par les events */
    public static void clearKit(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.hasTag() && s.getTag().getBoolean("rb_ev")) inv.setItem(i, ItemStack.EMPTY);
        }
        p.inventoryMenu.broadcastChanges();
    }

    public static ItemStack named(net.minecraft.world.item.Item it, String name, int count) {
        ItemStack s = new ItemStack(it, count);
        s.setHoverName(Component.literal(name).withStyle(x -> x.withItalic(false).withColor(0xFFD34D)));
        return s;
    }

    public static ItemStack wool(int team) { return new ItemStack(team == 0 ? Items.RED_WOOL : Items.BLUE_WOOL); }
    public static DyeColor dye(int team) { return team == 0 ? DyeColor.RED : DyeColor.BLUE; }
    public static boolean isEntity(EntityType<?> t, net.minecraft.world.entity.Entity e) { return e.getType() == t; }
}

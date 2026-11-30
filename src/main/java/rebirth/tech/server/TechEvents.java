package rebirth.tech.server;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;
import rebirth.tech.MachineType;
import rebirth.tech.RebirthTech;
import rebirth.tech.Research;
import rebirth.tech.be.MachineBE;
import rebirth.tech.compat.PlusBridge;
import rebirth.tech.data.TechData;
import rebirth.tech.logic.Recipes;
import rebirth.tech.net.TNet;

import java.util.Locale;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

@Mod.EventBusSubscriber(modid = RebirthTech.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TechEvents {
    private static int ticks;

    private TechEvents() {}

    // ------------------------------------------------------------------ blocs verrouilles par la recherche
    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isCreative()) return;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(e.getPlacedBlock().getBlock());
        if (!id.getNamespace().equals(RebirthTech.MODID)) return;
        String node = Research.BLOCK_NODE.get(id.getPath());
        if (node == null) return;
        TechData.P d = TechData.get().of(p.getUUID());
        if (d.done.contains(node)) return;
        e.setCanceled(true);
        p.displayClientMessage(Component.literal("✖ Recherche requise : " + Research.NODES.get(node).name() + "  (touche K ou tablette de recherche)")
                .withStyle(ChatFormatting.RED), true);
    }

    // ------------------------------------------------------------------ v3 : ascenseur (sauter = monter, s'accroupir = descendre)
    private static final java.util.Map<java.util.UUID, Long> LIFT = new java.util.HashMap<>();

    private static rebirth.tech.be.MachineBE elevatorAt(net.minecraft.world.level.Level l, net.minecraft.core.BlockPos p) {
        return l.getBlockEntity(p) instanceof rebirth.tech.be.MachineBE m && m.type == rebirth.tech.MachineType.ELEVATOR ? m : null;
    }

    private static void ride(ServerPlayer p, int dir) {
        var l = p.level();
        long now = l.getGameTime();
        if (now < LIFT.getOrDefault(p.getUUID(), 0L)) return;
        var under = p.blockPosition().below();
        // le joueur se tient sur la plaque (un peu plus haute que le sol) ou juste au-dessus
        rebirth.tech.be.MachineBE from = elevatorAt(l, p.blockPosition());
        if (from == null) from = elevatorAt(l, under);
        if (from == null) return;
        var start = from.getBlockPos();
        for (int i = 1; i <= 24; i++) {
            var q = start.offset(0, dir * i, 0);
            if (elevatorAt(l, q) != null && l.getBlockState(q.above()).getCollisionShape(l, q.above()).isEmpty() && l.getBlockState(q.above(2)).getCollisionShape(l, q.above(2)).isEmpty()) {
                if (!from.elevatorUse()) { p.displayClientMessage(Component.literal("✖ L'ascenseur n'a plus d'énergie").withStyle(ChatFormatting.RED), true); return; }
                p.teleportTo(q.getX() + 0.5, q.getY() + 0.3, q.getZ() + 0.5);
                l.playSound(null, q, net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT, net.minecraft.sounds.SoundSource.BLOCKS, 0.4f, 1.8f);
                LIFT.put(p.getUUID(), now + 8);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onJump(net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) ride(p, 1);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.player instanceof ServerPlayer p && p.isShiftKeyDown() && p.onGround()) ride(p, -1);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            TechData.P pd = TechData.get().of(p.getUUID());
            pd.name = p.getGameProfile().getName();
            if (!pd.pendingMsg.isEmpty()) {
                p.sendSystemMessage(Component.literal(pd.pendingMsg).withStyle(ChatFormatting.AQUA));
                pd.pendingMsg = "";
                TechData.get().setDirty();
            }
            sync(p);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) rebirth.tech.games.ConsoleManager.logout(p);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        ticks++;
        if (ticks % 100 == 0) {
            TechData d = TechData.get();
            for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) {
                TechData.P pd = d.players.get(p.getUUID());
                if (pd != null && pd.changed) sync(p);
            }
        }
        if (ticks % 20 == 0) OsServer.tick(e.getServer());
        rebirth.tech.games.ConsoleManager.tick(e.getServer());
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent e) {
        Recipes.initAssembly();
        PlusBridge.install();
        Refund.run();
        e.getServer().sendSystemMessage(Component.literal("[REBIRTH TECH] prêt — " + Research.NODES.size() + " recherches, "
                + MachineType.values().length + " machines" + (RebirthTech.plus() ? ", lié à REBIRTH+" : "")));
    }

    // ------------------------------------------------------------------ synchro et deblocage
    public static void sync(ServerPlayer p) {
        TechData.P d = TechData.get().of(p.getUUID());
        d.changed = false;
        CompoundTag t = new CompoundTag();
        t.putDouble("points", d.points);
        ListTag l = new ListTag();
        for (String s : d.done) l.add(StringTag.valueOf(s));
        t.put("done", l);
        TNet.to(p, new TNet.Sync(t));
    }

    public static void request(ServerPlayer p, String id) {
        if (id.isEmpty()) { sync(p); return; }
        Research.Node n = Research.NODES.get(id);
        TechData data = TechData.get();
        TechData.P d = data.of(p.getUUID());
        if (n == null || !Research.available(n, d.done)) return;
        if (d.points < n.cost()) {
            p.displayClientMessage(Component.literal("Pas assez de points de recherche (" + (int) d.points + " / " + n.cost() + ")").withStyle(ChatFormatting.RED), true);
            return;
        }
        // v9 : objets a livrer (pris dans l'inventaire)
        String miss = missingItems(p, n);
        if (miss != null) {
            p.displayClientMessage(Component.literal("Il manque : " + miss).withStyle(ChatFormatting.RED), true);
            return;
        }
        takeItems(p, n);
        d.points -= n.cost();
        d.done.add(n.id());
        if (!n.title().isEmpty()) PlusBridge.grant(p, "title:" + n.title());
        if (d.done.containsAll(Research.NODES.keySet())) PlusBridge.grant(p, "title:maitre_toile");
        data.setDirty();
        sync(p);
        p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.2f);
        if (RebirthTech.plus()) PlusBridge.unlocked(p, n);
        else p.sendSystemMessage(Component.literal("⚡ Recherche terminée : " + n.name()).withStyle(ChatFormatting.AQUA));
        rebirth.tech.logic.TechEconomy.research(p, n);
        TechData.get().of(p.getUUID()).osDirty = true;
    }

    /** null si le joueur a tous les objets demandes, sinon le premier qui manque ("16× Plaque de fer") */
    public static String missingItems(ServerPlayer p, Research.Node n) {
        if (p.isCreative()) return null;
        for (String c : n.items()) {
            String[] k = Research.cost(c);
            var item = BuiltInRegistries.ITEM.getOptional(new ResourceLocation(k[0])).orElse(null);
            if (item == null) continue;
            int need = Integer.parseInt(k[1]);
            if (p.getInventory().countItem(item) < need) return need + "× " + item.getDescription().getString();
        }
        return null;
    }

    private static void takeItems(ServerPlayer p, Research.Node n) {
        if (p.isCreative()) return;
        for (String c : n.items()) {
            String[] k = Research.cost(c);
            var item = BuiltInRegistries.ITEM.getOptional(new ResourceLocation(k[0])).orElse(null);
            if (item == null) continue;
            int left = Integer.parseInt(k[1]);
            var inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
                var st = inv.getItem(i);
                if (!st.is(item)) continue;
                int t = Math.min(left, st.getCount());
                st.shrink(t);
                left -= t;
            }
        }
        p.inventoryMenu.broadcastChanges();
    }

    // ------------------------------------------------------------------ appli Usine de REBIRTH+
    public static CompoundTag factoryTag(ServerPlayer p) {
        TechData.P d = TechData.get().of(p.getUUID());
        CompoundTag t = new CompoundTag();
        t.putString("points", String.format(Locale.FRANCE, "%.1f", d.points));
        t.putInt("unlocked", d.done.size());
        t.putInt("total", Research.NODES.size());
        Research.Node next = null;
        for (Research.Node n : Research.NODES.values())
            if (Research.available(n, d.done) && (next == null || n.cost() < next.cost())) next = n;
        if (next != null) t.putString("next", next.name() + " (" + next.cost() + " pts)");
        long total = 0;
        ListTag l = new ListTag();
        var server = ServerLifecycleHooks.getCurrentServer();
        for (TechData.M m : d.machines) {
            MachineType type = MachineType.byId(m.type());
            if (type == null) continue;
            ServerLevel lvl = server.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(m.dim())));
            BlockPos pos = m.blockPos();
            CompoundTag x = new CompoundTag();
            x.putString("n", type.name);
            x.putString("i", pos.getX() + " " + pos.getY() + " " + pos.getZ());
            if (lvl != null && lvl.isLoaded(pos) && lvl.getBlockEntity(pos) instanceof MachineBE be) {
                total += be.energy.stored();
                x.putInt("s", be.light());
                x.putInt("e", be.energy.capacity() <= 0 ? 0 : (int) (100L * be.energy.stored() / be.energy.capacity()));
            } else { x.putInt("s", 0); x.putInt("e", 0); x.putString("i", x.getString("i") + " (zone non chargée)"); }
            if (l.size() < 40) l.add(x);
        }
        t.put("machines", l);
        t.putString("energy", rf(total));
        return t;
    }

    public static String rf(long v) {
        if (v >= 1_000_000) return String.format(Locale.FRANCE, "%.2f M RF", v / 1_000_000.0);
        if (v >= 1000) return String.format(Locale.FRANCE, "%.1f k RF", v / 1000.0);
        return v + " RF";
    }

    // ------------------------------------------------------------------ commandes
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(literal("rbtech")
                .then(literal("list").executes(c -> {
                    TechData d = TechData.get();
                    int machines = d.players.values().stream().mapToInt(p -> p.machines.size()).sum();
                    c.getSource().sendSuccess(() -> Component.literal("[REBIRTH TECH] " + d.players.size() + " joueur(s), " + machines + " machine(s), "
                            + Research.NODES.size() + " recherches"), false);
                    return 1;
                }))
                .then(literal("points").requires(s -> s.hasPermission(2)).then(argument("targets", EntityArgument.players())
                        .then(argument("amount", IntegerArgumentType.integer()).executes(c -> {
                            int n = IntegerArgumentType.getInteger(c, "amount");
                            for (ServerPlayer p : EntityArgument.getPlayers(c, "targets")) {
                                TechData.P d = TechData.get().of(p.getUUID());
                                d.points = Math.max(0, d.points + n);
                                TechData.get().setDirty();
                                sync(p);
                            }
                            c.getSource().sendSuccess(() -> Component.literal("[REBIRTH TECH] points de recherche modifiés"), true);
                            return 1;
                        }))))
                .then(literal("console").then(literal("join").then(argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(c -> {
                    rebirth.tech.games.ConsoleManager.join(c.getSource().getPlayerOrException(), net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(c, "pos"));
                    return 1;
                }))))
                .then(literal("coins").requires(s -> s.hasPermission(2)).then(argument("targets", EntityArgument.players())
                        .then(argument("amount", IntegerArgumentType.integer()).executes(c -> {
                            int n = IntegerArgumentType.getInteger(c, "amount");
                            for (ServerPlayer p : EntityArgument.getPlayers(c, "targets")) {
                                TechData.P d = TechData.get().of(p.getUUID());
                                d.coins = Math.max(0, d.coins + n);
                                d.osDirty = true;
                                TechData.get().setDirty();
                            }
                            c.getSource().sendSuccess(() -> Component.literal("[REBIRTH TECH] tech coins modifi\u00e9s"), true);
                            return 1;
                        }))))
                .then(literal("unlockall").requires(s -> s.hasPermission(2)).then(argument("targets", EntityArgument.players()).executes(c -> {
                    for (ServerPlayer p : EntityArgument.getPlayers(c, "targets")) {
                        TechData.get().of(p.getUUID()).done.addAll(Research.NODES.keySet());
                        TechData.get().setDirty();
                        sync(p);
                    }
                    c.getSource().sendSuccess(() -> Component.literal("[REBIRTH TECH] toutes les recherches débloquées"), true);
                    return 1;
                })))
                .then(literal("reset").requires(s -> s.hasPermission(2)).then(argument("targets", EntityArgument.players()).executes(c -> {
                    for (ServerPlayer p : EntityArgument.getPlayers(c, "targets")) {
                        TechData.P d = TechData.get().of(p.getUUID());
                        d.done.clear(); d.done.add("electricity"); d.points = 0;
                        TechData.get().setDirty();
                        sync(p);
                    }
                    return 1;
                }))));
    }
}

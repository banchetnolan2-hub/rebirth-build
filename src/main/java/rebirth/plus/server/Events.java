package rebirth.plus.server;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import rebirth.plus.Catalog;
import rebirth.plus.RebirthPlus;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.util.ArrayList;

@Mod.EventBusSubscriber(modid = RebirthPlus.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Events {
    private static int ticks = 0;

    private Events() {}

    // ------------------------------------------------------------------ connexion
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PlayerData d = Logic.pd(p);
        ARRIVALS.put(p.getUUID(), 60);
        Network.login(p);
        StyleServer.paint(p);
        if (!d.gotPhone) {
            d.gotPhone = true;
            ItemStack phone = new ItemStack(RebirthPlus.PHONE.get());
            if (!p.getInventory().add(phone)) p.drop(phone, false);
            Logic.notify(p, "big", "Bienvenue sur REBIRTH+", "Ton téléphone est dans ton inventaire — clic droit !", 0xB98CFF, "☎");
        }
        long day = System.currentTimeMillis() / 86_400_000L;
        if (d.lastDaily != day) {
            d.lastDaily = day;
            Logic.addCoins(p, 75, "Bonus de connexion du jour");
            Logic.notify(p, "toast", "Bonus du jour", "+75 pièces pour ta connexion", 0xFFD34D, "◎");
        }
        Goals.firstLogin(p);
        Logic.checkUnlocks(p, d);
        int unread = d.unread();
        if (unread > 0) Logic.notify(p, "toast", "Messages", unread + " message(s) non lu(s)", 0x5BE37D, "✉");
        Logic.syncMe(p);
        Logic.refreshName(p);
        RadioServer.sendList(p);
        Visio.syncLives();
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer csp) { Calls.logout(csp); Visio.logout(csp); Casino.logout(csp); Races.logout(csp); rebirth.plus.server.ev.EvManager.logout(csp); }
        if (e.getEntity() instanceof ServerPlayer sp) { Explore.forget(sp); MapStore.logout(sp.getUUID()); Logic.server().execute(Logic::broadcastWorld); }
    }

    // ------------------------------------------------------------------ titre devant le nom
    @SubscribeEvent
    public static void onName(PlayerEvent.NameFormat e) {
        String title = titleOf(e.getEntity());
        if (title != null) e.setDisplayname(Logic.titlePrefix(title).append(e.getDisplayname()));
    }

    @SubscribeEvent
    public static void onTabName(PlayerEvent.TabListNameFormat e) {
        String title = titleOf(e.getEntity());
        if (title != null) e.setDisplayName(Logic.titlePrefix(title).append(e.getEntity().getGameProfile().getName()));
    }

    private static String titleOf(Player p) {
        if (p.level().isClientSide) {
            return DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> () -> rebirth.plus.client.ClientState.titleOf(p.getUUID()));
        }
        if (Logic.server() == null) return null;
        PlayerData d = Logic.data().players.get(p.getUUID());
        return d == null ? null : d.title;
    }

    // ------------------------------------------------------------------ gains d'XP
    @SubscribeEvent
    public static void onKill(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer dead) rebirth.plus.server.ev.EvManager.died(dead);
        if (!(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        LivingEntity v = e.getEntity();
        if (!(v instanceof Enemy)) return;
        PlayerData d = Logic.pd(p);
        d.kills++;
        int xp = v.getMaxHealth() >= 100 ? 60 : 6;
        Logic.addXp(p, xp, "monstre");
        if (v.getMaxHealth() >= 100) Logic.addCoins(p, 25, "Boss vaincu");
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer sp && !Adventure.canEdit(sp, e.getPos())) { e.setCanceled(true); return; }
        if (e.getPlayer() instanceof ServerPlayer sp2) Garden.harvest(sp2, e.getPos(), e.getState());
        if (!(e.getPlayer() instanceof ServerPlayer p) || p.isCreative()) return;
        BlockState s = e.getState();
        if (!s.is(Tags.Blocks.ORES)) return;
        String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        int xp = id.contains("diamond") || id.contains("emerald") ? 12 : id.contains("ancient_debris") ? 18
                : id.contains("gold") || id.contains("redstone") || id.contains("lapis") ? 4 : id.contains("coal") ? 1 : 2;
        Logic.pd(p).mined++;
        Logic.addXp(p, xp, "minerai");
    }

    /** Boutique Deco : retire les recettes de la deco vendue apres chaque chargement des donnees */
    @SubscribeEvent
    public static void onReloadListeners(net.minecraftforge.event.AddReloadListenerEvent e) {
        e.addListener(new Deco.RecipeFilter(e.getServerResources().getRecipeManager()));
    }

    /** cartes au tresor dans les coffres des structures */
    @SubscribeEvent
    public static void onLoot(net.minecraftforge.event.LootTableLoadEvent e) {
        String id = e.getName().toString();
        if (!id.startsWith("minecraft:chests/")) return;
        String[] ok = {"village", "shipwreck", "ruined_portal", "temple", "pillager", "igloo", "underwater_ruin", "woodland", "ancient_city", "bastion", "stronghold", "mineshaft", "simple_dungeon", "buried_treasure"};
        boolean match = false;
        for (String k : ok) if (id.contains(k)) match = true;
        if (!match) return;
        var pool = net.minecraft.world.level.storage.loot.LootPool.lootPool().name("rebirth_treasure")
                .setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1))
                .when(net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition.randomChance(0.12f));
        int[] w = {80, 17, 3};
        for (int r = 0; r < 3; r++) {
            CompoundTag tag = new CompoundTag();
            tag.putInt("r", r);
            pool.add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(RebirthPlus.TREASURE_MAP.get()).setWeight(w[r])
                    .apply(net.minecraft.world.level.storage.loot.functions.SetNbtFunction.setTag(tag)));
        }
        e.getTable().addPool(pool.build());
    }

    @SubscribeEvent
    public static void onEat(net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Finish e) {
        if (e.getEntity() instanceof ServerPlayer p) Garden.eaten(p, e.getItem());
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp && !Adventure.canEdit(sp, e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRightClickBlock(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (e.getLevel().getBlockState(e.getPos()).is(net.minecraft.world.level.block.Blocks.CHEST)) { Adventure.openedChest(p, e.getPos()); Contests.openedChest(p, e.getPos()); }
        // v9 : coffre de structure jamais ouvert (il a encore sa table de butin)
        if (e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && e.getLevel().getBlockEntity(e.getPos()) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity rc && rc.saveWithoutMetadata().contains("LootTable"))
            ExploContracts.chestOpened(p, e.getPos());
        Garden.rightClick(p, e);
        if (e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && !p.isShiftKeyDown()) rebirth.plus.skill.Powers.berries(p, e.getPos(), e.getLevel().getBlockState(e.getPos()));
    }

    /** v9 : cueilleur (pommes) */
    @SubscribeEvent
    public static void onBreakPower(net.minecraftforge.event.level.BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p) { rebirth.plus.skill.Powers.leaves(p, e.getPos(), e.getState()); rebirth.plus.wild.Tisanes.picked(p, e.getPos(), e.getState()); }
    }

    @SubscribeEvent
    public static void onAdvancement(AdvancementEvent.AdvancementEarnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (e.getAdvancement().getDisplay() == null) return;
        Logic.addXp(p, 25, "progrès");
        Logic.addCoins(p, 10, "Progrès débloqué");
    }

    // ------------------------------------------------------------------ boucle serveur : temps de jeu + events
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || Logic.server() == null) return;
        ticks++;
        try { rebirth.plus.server.ev.EvManager.tick(); } catch (Exception ex) { rebirth.plus.server.ev.Ev.log("tick", ex); }
        for (ServerPlayer p : Logic.server().getPlayerList().getPlayers()) {
            try { rebirth.plus.wild.ExploGear.tick(p); } catch (Exception ex) { rebirth.plus.server.ev.Ev.log("gear", ex); }
        }
        if (ticks % 5 == 0) Casino.tick();
        Visio.tick(ticks);
        if (ticks % 2 == 0) Races.tick();
        if (ticks % 20 == 0) {
            for (ServerPlayer p : Logic.server().getPlayerList().getPlayers()) perSecond(p);
            Calls.second();
            Market.second();
            Bourse.tick();
            Fishing.tick();
            Contests.tick();
            Contests.tickContest();
        }
        if (ticks % 40 == 0) positions();
        if (ticks % 5 == 0) for (ServerPlayer p : Logic.server().getPlayerList().getPlayers()) Adventure.shield(p);
    }

    /** effet d'arrivee : quelques secondes apres la connexion (le temps que le monde charge) */
    private static final java.util.Map<java.util.UUID, Integer> ARRIVALS = new java.util.HashMap<>();

    private static void perSecond(ServerPlayer p) {
        Integer arr = ARRIVALS.get(p.getUUID());
        if (arr != null) {
            if (arr <= 20) { ARRIVALS.remove(p.getUUID()); Effects.at(p, 60); }
            else ARRIVALS.put(p.getUUID(), arr - 20);
        }
        PlayerData d = Logic.pd(p);
        Network.perSecond(p);
        Explore.second(p, d);
        Adventure.second(p, d);
        try { rebirth.plus.skill.Powers.second(p); } catch (Exception ex) { rebirth.plus.server.ev.Ev.log("powers", ex); }
        if (d.playSeconds % 5 == 0) Nature.scan(p, d);
        if (d.playSeconds % 5 == 0) try { Goals.check(p); } catch (Exception ex) { rebirth.plus.server.ev.Ev.log("goals", ex); }
        if (!p.isSpectator()) {
            d.playSeconds++;
            if (d.playSeconds % 60 == 0) {
                d.playMinutes++;
                Goals.minute(p);
                Logic.addXp(p, 2, "temps de jeu");
                if (d.playMinutes % 5 == 0) Logic.addCoins(p, 5, null);
            }
        }
        String holder = p.getScoreboardName();
        // points d'event gagnes
        int ev = Logic.score(holder, "evpts");
        if (ev != Integer.MIN_VALUE) {
            if (d.lastEvpts < 0 || ev < d.lastEvpts) d.lastEvpts = ev;
            else if (ev > d.lastEvpts) {
                int gain = ev - d.lastEvpts;
                d.lastEvpts = ev;
                d.eventsDone++;
                Logic.notify(p, "toast", "+" + gain + " point(s) d'event", "+" + (gain * 40) + " XP  •  +" + (gain * 22) + " pièces", 0xFF9F43, "⚑");
                Logic.addCoins(p, gain * 22L, "Event REBIRTH");
                Logic.addXp(p, gain * 40, "event");
            }
        }
        // arrivee sur une ile + revelation
        int isle = Logic.score(holder, "evisle");
        if (isle != Integer.MIN_VALUE && isle != d.lastIsle) {
            d.lastIsle = isle;
            if (isle >= 1 && isle <= Catalog.ISLANDS.length) {
                Catalog.Island is = Catalog.ISLANDS[isle - 1];
                if (Logic.data().revealed.add(isle)) {
                    Logic.data().setDirty();
                    Logic.notifyAll("big", "NOUVEL EVENT", is.name() + " vient d'être révélé !", 0xFF7AE0, "✦");
                } else {
                    Logic.notify(p, "toast", "Bienvenue", is.name(), 0xFF7AE0, "✈");
                }
            }
        }
        // defi du moment reussi
        int done = Logic.score(holder, "df_done"), cur = Logic.score("#cur", "df");
        if (d.lastDefi == -1) d.lastDefi = done == Integer.MIN_VALUE ? -2 : done;
        else if (done != Integer.MIN_VALUE && done != d.lastDefi) {
            d.lastDefi = done;
            if (done == cur) {
                Logic.notify(p, "big", "DÉFI RÉUSSI !", "+100 XP  •  +40 pièces", 0x5BE37D, "✔");
                Logic.addCoins(p, 60, "Défi du moment");
                Logic.addXp(p, 100, "défi");
            }
        }
        // nouveaux records / champions (tags hof_)
        for (String tag : new ArrayList<>(p.getTags())) {
            if (tag.startsWith("hof_") && d.knownTags.add(tag)) {
                Logic.notify(p, "big", "NOUVEAU RECORD !", "Tu entres au panthéon de REBIRTH", 0xFFD34D, "♔");
                Logic.addCoins(p, 110, "Record / victoire d'event");
                Logic.addXp(p, 150, "record");
                Logic.checkUnlocks(p, d);
            }
        }
        Logic.dirty();
    }

    private static void positions() {
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag();
        for (ServerPlayer p : Logic.server().getPlayerList().getPlayers()) {
            PlayerData d = Logic.pd(p);
            if (!d.share) continue;
            CompoundTag x = new CompoundTag();
            x.putString("n", d.name); x.putInt("x", p.getBlockX()); x.putInt("y", p.getBlockY()); x.putInt("z", p.getBlockZ());
            x.putString("d", p.level().dimension().location().toString());
            l.add(x);
        }
        t.put("list", l);
        Net.all(new Net.Sync("pos", t));
    }

    // ------------------------------------------------------------------ demarrage
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        Commands.register(e.getDispatcher());
    }

    @SubscribeEvent
    public static void onSave(net.minecraftforge.event.level.LevelEvent.Save e) {
        if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel l && l.dimension() == net.minecraft.world.level.Level.OVERWORLD) { PhotoServer.save(); MapStore.save(); }
    }

    @SubscribeEvent
    public static void onFall(net.minecraftforge.event.entity.living.LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            e.setDistance(rebirth.plus.skill.Powers.fall(p, e.getDistance()));
            if (e.getDistance() >= 4) Effects.burst(p, p.getX(), p.getY() + 0.1, p.getZ(), 25);
        }
    }

    /** v9 : contrat « dormir dans un nouveau biome » */
    @SubscribeEvent
    public static void onWake(net.minecraftforge.event.entity.player.PlayerWakeUpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !e.updateLevel() && p.level().isDay()) ExploContracts.slept(p);
    }

    /** v9 : cuir epais (-10 % des monstres hors iles) */
    @SubscribeEvent
    public static void onHurtPower(net.minecraftforge.event.entity.living.LivingHurtEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) e.setAmount(e.getAmount() * rebirth.plus.skill.Powers.hurtMult(p, e.getSource()));
    }

    @SubscribeEvent
    public static void onKillFx(net.minecraftforge.event.entity.living.LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && !(e.getEntity() instanceof net.minecraft.world.entity.player.Player))
            Effects.burst(p, e.getEntity().getX(), e.getEntity().getY() + e.getEntity().getBbHeight() / 2, e.getEntity().getZ(), 30);
    }

    @SubscribeEvent
    public static void onFished(net.minecraftforge.event.entity.player.ItemFishedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        e.setCanceled(true);
        var rod = p.getMainHandItem().getItem() instanceof net.minecraft.world.item.FishingRodItem ? p.getMainHandItem() : p.getOffhandItem();
        Fishing.bite(p, e.getHookEntity().blockPosition(), rod);
    }

    @SubscribeEvent
    public static void onBaby(net.minecraftforge.event.entity.living.BabyEntitySpawnEvent e) {
        if (e.getCausedByPlayer() instanceof ServerPlayer p && e.getChild() != null && Nature.creature(e.getChild())) Nature.bred(p, e.getChild().getType());
        if (e.getChild() != null && !e.getChild().level().isClientSide) Pets.baby(e.getParentA(), e.getParentB(), e.getChild());
    }

    @SubscribeEvent
    public static void onEntityInteract(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            Pets.interact(p, e);
            // v7 : nourrir un animal
            if (e.getTarget() instanceof net.minecraft.world.entity.animal.Animal an && Nature.creature(an) && an.isFood(e.getItemStack())
                    && (an.isBaby() || an.canFallInLove())) Nature.fed(p, an);
        }
    }

    @SubscribeEvent
    public static void onJoinLevel(net.minecraftforge.event.entity.EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide && !e.loadedFromDisk()) Pets.spawned(e.getEntity());
    }

    @SubscribeEvent
    public static void onStartTracking(net.minecraftforge.event.entity.player.PlayerEvent.StartTracking e) {
        if (e.getEntity() instanceof ServerPlayer p) Pets.tracked(p, e.getTarget());
    }

    @SubscribeEvent
    public static void onDrops(net.minecraftforge.event.entity.living.LivingDropsEvent e) {
        if (!e.getEntity().level().isClientSide) Pets.drops(e.getEntity(), e.getDrops());
    }

    @SubscribeEvent
    public static void onTame(net.minecraftforge.event.entity.living.AnimalTameEvent e) {
        if (e.getTamer() instanceof ServerPlayer p) Nature.tamed(p, e.getAnimal().getType());
    }

    @SubscribeEvent
    public static void onStopped(net.minecraftforge.event.server.ServerStoppedEvent e) { PhotoServer.unload(); MapStore.stopped(); }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent e) {
        RadioServer.scan();
        Fishing.loadRecords();
        EcoReset.onStarted(e.getServer());
        e.getServer().sendSystemMessage(Component.literal("[REBIRTH+] prêt").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}

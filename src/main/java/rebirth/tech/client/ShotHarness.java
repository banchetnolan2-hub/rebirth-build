package rebirth.tech.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import rebirth.tech.MachineType;
import rebirth.tech.RebirthTech;
import rebirth.tech.Reg;
import rebirth.tech.Research;
import rebirth.tech.be.MachineBE;
import rebirth.tech.block.ConveyorBlock;
import rebirth.tech.block.MachineBlock;
import rebirth.tech.data.TechData;
import rebirth.tech.item.ConcentrateItem;
import rebirth.tech.server.TechEvents;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Outil de captures d'ecran automatiques (developpement uniquement).
 * Ne fait rien du tout en jeu normal : il faut lancer le client avec -Drebirthtech.shots=true.
 */
@Mod.EventBusSubscriber(modid = RebirthTech.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ShotHarness {
    private static final boolean ON = Boolean.getBoolean("rebirthtech.shots");
    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static int wait = 0, frames = 0;
    private static boolean started, built;
    private static int y0;

    private interface Step { void run(Minecraft mc); }

    private ShotHarness() {}

    private static volatile boolean paintOk = true;

    private static void log(String s) { System.out.println("[SHOTS] " + s); }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        frames++;
        try {
            if (!started) {
                if (mc.screen instanceof TitleScreen || (mc.screen != null && mc.screen.getClass().getSimpleName().contains("Onboarding"))) {
                    started = true;
                    log("creation du monde");
                    mc.options.hideGui = true;
                    LevelSettings ls = new LevelSettings("shots", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel("shots", ls, new WorldOptions(42L, false, false),
                            ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
                }
                return;
            }
            if (!built) {
                if (mc.player == null || mc.getSingleplayerServer() == null || mc.level == null) return;
                if (wait++ < 200) return;
                built = true;
                plan(mc);
                wait = 0;
                return;
            }
            if (wait > 0) { wait--; return; }
            Step s = STEPS.poll();
            if (s == null) return;
            s.run(mc);
        } catch (Throwable t) {
            log("ERREUR " + t);
            t.printStackTrace();
        }
    }

    // ------------------------------------------------------------------ outils
    private static void server(Minecraft mc, java.util.function.BiConsumer<MinecraftServer, ServerPlayer> r) {
        MinecraftServer srv = mc.getSingleplayerServer();
        srv.execute(() -> r.accept(srv, srv.getPlayerList().getPlayers().get(0)));
    }

    private static void then(int frames, Step s) { STEPS.add(mc -> { s.run(mc); wait = frames; }); }

    private static void shot(String name) {
        then(4, mc -> {
            Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> {});
            log("capture " + name);
        });
    }

    private static void view(double x, double y, double z, float yaw, float pitch) {
        then(90, mc -> {
            mc.setScreen(null);
            server(mc, (srv, p) -> p.teleportTo(srv.overworld(), x + 0.5, y, z + 0.5, yaw, pitch));
        });
    }

    private static BlockState machine(MachineType t, Direction f) {
        return Reg.MACHINES.get(t).get().defaultBlockState().setValue(MachineBlock.FACING, f);
    }

    private static MachineBE put(ServerLevel l, ServerPlayer p, BlockPos pos, MachineType t, Direction f) {
        l.setBlock(pos, machine(t, f), 3);
        MachineBE be = (MachineBE) l.getBlockEntity(pos);
        be.setOwner(p);
        TechData.get().addMachine(p.getUUID(), t.id, l.dimension().location().toString(), pos);
        return be;
    }

    private static void set(ServerLevel l, BlockPos p, Block b) { l.setBlock(p, b.defaultBlockState(), 3); }

    // ------------------------------------------------------------------ scenario
    private static final BlockPos CRUSH = new BlockPos(-6, 0, 0), WASH = new BlockPos(-5, 0, 0), FOUND = new BlockPos(-4, 0, 0),
            GEN = new BlockPos(-7, 0, 0), BAT = new BlockPos(1, 0, 0), RESEARCH = new BlockPos(3, 0, 3), DESK = new BlockPos(5, 0, 3),
            FUSION = new BlockPos(12, 2, 0), ASSEMBLER = new BlockPos(-11, 1, 0), QUARRY = new BlockPos(0, 0, 40), FARM = new BlockPos(-16, 0, 8),
            SOLAR = new BlockPos(3, 0, 0), GEO = new BlockPos(7, 0, 0),
            MAGMA = new BlockPos(-4, 0, 14), TESLA = new BlockPos(0, 0, 14), CHARGER = new BlockPos(2, 0, 14), TERMINAL = new BlockPos(4, 0, 14),
            REPL = new BlockPos(6, 0, 14), RECYC = new BlockPos(8, 0, 14), MOBF = new BlockPos(10, 0, 14), PAD1 = new BlockPos(-8, 0, 14), PAD2 = new BlockPos(-6, 0, 14),
            ANTI = new BlockPos(24, 3, 0), CONSOLE = new BlockPos(-11, 0, 22), TVM = new BlockPos(-13, 0, 20);

    private static BlockPos at(BlockPos rel) { return rel.offset(0, y0, 0); }

    private static void plan(Minecraft mc) {
        y0 = mc.player.getBlockY();
        log("construction a y=" + y0);
        then(60, m -> server(m, (srv, p) -> build(srv, p)));
        then(400, m -> log("les machines tournent..."));

        boolean all = "all".equals(System.getProperty("rebirthtech.shotset", "new"));
        if (all) planOld(mc);
        planV3(mc);
        then(20, m -> { log("FINI"); m.stop(); });
    }

    private static void planOld(Minecraft mc) {
        // vues du monde
        view(-5, y0 + 2.2, 6, 180, 18);  shot("01_chaine_minerais_x4");
        view(12, y0 + 3, 9, 180, 8);      shot("02_reacteur_fusion");
        view(-11, y0 + 2.5, 5, 180, 15);  shot("03_assembleur");
        view(-1, y0 + 9, 13, 180, 30);    shot("04_vue_ensemble");
        view(-16, y0 + 3, 13, 180, 30);   shot("05_ferme");
        view(1, y0 + 2.6, 20, 180, 14);   shot("05b_machines_v2");
        view(24, y0 + 4, 13, 180, 6);     shot("05c_reacteur_antimatiere");
        view(-7, y0 + 2.2, 18, 180, 22);  shot("05d_teleporteurs");
        view(-6, y0 + 1.6, 2.6, 180, 20); shot("05e_broyeur_sans_hologramme");
        view(6, y0 + 1.9, 7.2, 180, 22);  shot("05f_pc_et_neons");

        // arbre de recherche
        then(10, m -> server(m, (srv, p) -> {
            TechData.P d = TechData.get().of(p.getUUID());
            d.done.clear();
            d.done.addAll(List.of("electricity", "storage", "crushing", "research", "solar", "smelting", "logistics", "washing", "speed1", "commerce",
                    "agriculture", "geothermal", "recycling", "drilling", "efficiency", "advanced_power", "magma"));
            d.points = 412.5;
            TechEvents.sync(p);
        }));
        then(40, m -> ClientResearch.openTree());
        shot("06_arbre_recherche");

        // interfaces des machines
        Object[][] guis = {
                {CRUSH, "07_gui_broyeur"}, {WASH, "08_gui_laveur"}, {FOUND, "09_gui_fonderie"}, {GEN, "10_gui_generateur"},
                {BAT, "11_gui_batterie"}, {FUSION, "12_gui_reacteur_fusion"}, {ASSEMBLER, "13_gui_assembleur"}, {RESEARCH, "14_gui_station_recherche"},
                {QUARRY, "16_gui_foreuse"}, {FARM, "17_gui_ferme"}, {SOLAR, "18_gui_solaire"},
                {MAGMA, "18b_gui_magma"}, {TESLA, "18c_gui_tesla"}, {ANTI, "18d_gui_antimatiere"}, {PAD1, "18e_gui_teleporteur"},
                {CHARGER, "18f_gui_recharge"}, {TERMINAL, "18g_gui_stockage"}, {RECYC, "18i_gui_recycleur"}, {MOBF, "18j_gui_ferme_monstres"}
        };
        for (Object[] g : guis) {
            BlockPos pos = (BlockPos) g[0];
            then(50, m -> server(m, (srv, p) -> {
                BlockPos q = at(pos);
                p.teleportTo(srv.overworld(), q.getX() + 0.5, q.getY() + 1, q.getZ() + 3.5, 180, 30);
                if (srv.overworld().getBlockEntity(q) instanceof MachineBE be) NetworkHooks.openScreen(p, be, q);
            }));
            shot((String) g[1]);
            then(5, m -> m.player.closeContainer());
        }

        // schema du multibloc (bouton Schema)
        then(50, m -> server(m, (srv, p) -> {
            BlockPos q = at(ANTI);
            p.teleportTo(srv.overworld(), q.getX() + 0.5, q.getY() + 1, q.getZ() + 3.5, 180, 30);
            if (srv.overworld().getBlockEntity(q) instanceof MachineBE be) NetworkHooks.openScreen(p, be, q);
        }));
        then(30, m -> { if (m.screen instanceof MachineScreen ms) ms.mouseClicked(ms.getGuiLeft() + 176 - 30, ms.getGuiTop() + 7, 0); });
        shot("18k_schema_multibloc");
        then(5, m -> m.player.closeContainer());

        // recettes
        String[] recipes = {"circuit", "motor", "machine_frame", "combustion_generator", "cable", "crusher", "washer", "foundry",
                "battery", "research_station", "tablet", "computer", "assembler_controller", "fusion_casing", "fusion_controller",
                "magma_generator", "recycler", "storage_terminal", "mob_farm", "charger", "antimatter_casing", "antimatter_controller", "link_card", "soul_trap"};
        int n = 19;
        for (String r : recipes) {
            String file = String.format("%02d_craft_%s", n++, r);
            then(40, m -> server(m, (srv, p) -> craft(srv, p, r)));
            shot(file);
            then(5, m -> m.player.closeContainer());
        }

        // onglet creatif
        then(40, m -> {
            m.setScreen(new CreativeModeInventoryScreen(m.player, m.player.connection.enabledFeatures(), true));
            try {
                var meth = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", net.minecraft.world.item.CreativeModeTab.class);
                meth.setAccessible(true);
                meth.invoke(m.screen, Reg.TAB.get());
            } catch (Exception ex) { log("onglet : " + ex); }
        });
        shot(String.format("%02d_onglet_creatif", n++));

        // tablette et PC (REBIRTH OS)
        then(10, m -> server(m, (srv, p) -> {
            TechData.P d = TechData.get().of(p.getUUID());
            d.coins = 245; d.earned = 380;
            rebirth.tech.logic.TechEconomy.produced(p.getUUID(), 2_400_000);
            d.contracts.clear();
            d.contracts.add(new TechData.Contract("crush", 64, 16));
            d.contracts.add(new TechData.Contract("energy", 200, 16));
            d.contracts.add(new TechData.Contract("research", 12, 11));
            d.contracts.get(0).progress = 64; d.contracts.get(1).progress = 87; d.contracts.get(2).progress = 4;
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Reg.TABLET.get()));
        }));
        String[][] osShots = {{"t", null, "tablette_accueil"}, {"t", "usine", "tablette_usine"}, {"t", "recherche", "tablette_recherche"},
                {"t", "contrats", "tablette_contrats"}, {"t", "boutique", "tablette_boutique"},
                {"p", null, "pc_bureau"}, {"p", "usine", "pc_usine"}, {"p", "boutique", "pc_boutique"}, {"p", "contrats", "pc_contrats"}};
        int on = n;
        for (String[] o : osShots) {
            then(50, m -> openOs(m, o[0].equals("p"), o[1]));
            shot(String.format("%02d_%s", on++, o[2]));
        }
        n = on;
        then(5, m -> m.setScreen(null));

        // ---------------- v3 : jeux multi (etat simule cote client) : ecran du joueur + TV dans le monde
        String[][] multi = {{"pong", "2"}, {"connect4", "2"}, {"tictactoe", "2"}, {"tron", "4"}, {"battleship", "2"}, {"bomber", "4"}, {"racing", "3"}};
        int mn = n;
        for (String[] g : multi) {
            then(10, m -> fakeConsole(g[0], Integer.parseInt(g[1])));
            then(30, m -> m.setScreen(new rebirth.tech.client.games.ConsoleScreen(at(CONSOLE))));
            shot(String.format("%02d_console_%s", mn++, g[0]));
        }
        for (String g : new String[]{"tron", "bomber"}) {
            then(5, m -> fakeConsole(g, 4));
            view(-11.5, y0 + 1.2, 25.5, 180, 4);
            then(5, m -> fakeConsole(g, 4));
            shot(String.format("%02d_tv_%s", mn++, g));
        }
        then(5, m -> m.setScreen(null));
        // jeux solo du PC (on les offre au joueur pour les captures)
        then(10, m -> server(m, (srv, p) -> {
            TechData.P d = TechData.get().of(p.getUUID());
            for (var gi : rebirth.tech.games.GameInfo.ALL.values()) if (!gi.multi() && !gi.id().equals("shooter")) d.bought.add("game_" + gi.id());
            d.records.put("snake", 37); TechData.get().bestScore.put("snake", 52); TechData.get().bestName.put("snake", "Alex");
        }));
        then(40, m -> openOs(m, true, "jeux"));
        shot(String.format("%02d_pc_store_jeux", mn++));
        for (var gi : rebirth.tech.games.GameInfo.ALL.values()) {
            if (gi.multi()) continue;
            then(5, m -> soloStart(m, gi.id()));
            then(70, m -> soloPlay(m));
            shot(String.format("%02d_jeu_%s", mn++, gi.id()));
        }
        n = mn;
        then(5, m -> m.setScreen(null));

        // appli Usine du telephone REBIRTH+
        final int phoneN = n;
        then(40, m -> {
            m.setScreen(null);
            try {
                Class<?> ps = Class.forName("rebirth.plus.client.PhoneScreen");
                Object screen = ps.getConstructor().newInstance();
                m.setScreen((net.minecraft.client.gui.screens.Screen) screen);
                var open = ps.getDeclaredMethod("open", String.class);
                open.setAccessible(true);
                open.invoke(screen, "home");
            } catch (Exception ex) { log("telephone : " + ex); }
        });
        then(60, m -> {});
        shot(String.format("%02d_telephone_accueil", phoneN));

        // test du bug « le fond clignote / le jeu bloque » : applis avec liste qui defile
        String[] apps = {"profile", "map", "msgs", "radio", "bank", "events"};
        int k = phoneN + 1;
        for (String app : apps) {
            final String file = String.format("%02d_telephone_%s", k++, app);
            then(5, m -> openPhone(m, app));
            then(90, m -> log("telephone " + app + " ouvert, FPS=" + m.getFps()));
            shot(file);
            then(3, m -> m.setScreen(null));
            then(40, m -> log("apres fermeture de " + app + " : decoupage actif = " + org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST) + ", FPS=" + m.getFps()));
        }
        view(-1, y0 + 9, 13, 180, 30);
        shot(String.format("%02d_monde_apres_telephone", k));
    }

    // ================================================================== v3 : captures des nouveaux blocs
    private static int sn = 1;

    private static void snap(String name) { shot(String.format("v3_%02d_%s", sn++, name)); }

    private static void planV3(Minecraft mc) {
        then(10, m -> server(m, (srv, p) -> {
            TechData.P d = TechData.get().of(p.getUUID());
            d.coins = 245; d.earned = 380;
            rebirth.tech.logic.TechEconomy.produced(p.getUUID(), 2_400_000);
            var pd = rebirth.plus.server.Logic.pd(p);
            pd.coins = 4200; pd.level = 23;
            pd.owned.add("skin_phone_neon"); pd.owned.add("skin_pc_violet"); pd.owned.add("skin_tablet_ocean");
            p.getInventory().add(new net.minecraft.world.item.ItemStack(rebirth.plus.RebirthPlus.PHONE_5G.get()));
            rebirth.plus.server.Logic.syncMe(p);
        }));
        then(20, m -> { installAll(); rebirth.plus.client.ClientState.netinfra = new net.minecraft.nbt.CompoundTag(); });
        // TECH 3.2 : la grande toile (les anciens plans restent disponibles avec -Pshotset=all)
        planToile(mc);
        if ("all".equals(System.getProperty("rebirthtech.shotset", "new"))) {
            planV9(mc);
            planV7(mc);
            planV7Tech(mc);
            planV7Apps(mc);
            planV6(mc);
        }
    }

    // ================================================================== TECH 3.2 : la grande toile
    private static final MachineType[] TOILE = {MachineType.ROLLING_MILL, MachineType.WIRE_DRAWER, MachineType.CIRCUIT_FACTORY, MachineType.REFINERY,
            MachineType.CHEM_PLANT, MachineType.ASSEMBLY_LINE, MachineType.GREENHOUSE, MachineType.LAUNCHER, MachineType.SOUND, MachineType.VENDING};

    private static void planToile(Minecraft mc) {
        BlockPos base = new BlockPos(-60, 0, -60);
        then(10, m -> server(m, (srv, p) -> {
            ServerLevel l = srv.overworld();
            BlockPos b = at(base);
            for (int x = -4; x <= 34; x++) for (int z = -6; z <= 12; z++) {
                l.setBlock(b.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
                for (int y = 0; y <= 6; y++) l.setBlock(b.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
            }
            TechData.P d = TechData.get().of(p.getUUID());
            d.done.addAll(Research.NODES.keySet());
            d.points = 1234;
            // les 10 machines en ligne
            for (int i = 0; i < TOILE.length; i++) {
                MachineType t = TOILE[i];
                BlockPos q = b.offset(i * 3, 0, 0);
                MachineBE be = put(l, p, q, t, Direction.SOUTH);
                be.energy.set(be.energy.capacity());
                switch (t) {
                    case ROLLING_MILL -> be.inv.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 64));
                    case WIRE_DRAWER -> be.inv.setStackInSlot(0, new ItemStack(Reg.COPPER_ROD.get(), 64));
                    case CIRCUIT_FACTORY -> { be.inv.setStackInSlot(0, new ItemStack(Reg.COPPER_PLATE.get(), 32)); be.inv.setStackInSlot(1, new ItemStack(Reg.COPPER_WIRE.get(), 64)); }
                    case REFINERY -> be.inv.setStackInSlot(0, new ItemStack(Items.COAL, 64));
                    case CHEM_PLANT -> { be.tank = 8000; be.inv.setStackInSlot(0, new ItemStack(Reg.TAR.get(), 64)); be.inv.setStackInSlot(1, new ItemStack(Items.SAND, 64)); }
                    case ASSEMBLY_LINE -> {
                        for (int k = 1; k <= 3; k++) l.setBlock(q.north(k), Reg.CONVEYOR.get().defaultBlockState()
                                .setValue(ConveyorBlock.FACING, Direction.SOUTH), 3);
                        be.inv.setStackInSlot(0, new ItemStack(Reg.IRON_PLATE.get(), 64));
                        be.inv.setStackInSlot(1, new ItemStack(Reg.MOTOR.get(), 32));
                        be.inv.setStackInSlot(2, new ItemStack(Reg.PROCESSOR.get(), 32));
                    }
                    case GREENHOUSE -> { be.inv.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS)); be.inv.setStackInSlot(1, new ItemStack(Items.BONE_MEAL, 64)); }
                    case LAUNCHER -> { be.inv.setStackInSlot(0, new ItemStack(Items.GUNPOWDER, 64)); be.inv.setStackInSlot(1, new ItemStack(Items.PINK_DYE, 16)); be.fwMode = 2; }
                    case SOUND -> { be.urls.add("https://www.youtube.com/watch?v=dQw4w9WgXcQ"); be.urls.add("https://exemple.fr/musique.mp3"); be.urls.add("https://exemple.fr/radio.ogg"); }
                    default -> {}
                }
            }
            // deux machines repeintes (kits de peinture)
            MachineBE g1 = put(l, p, b.offset(0, 0, 6), MachineType.CRUSHER, Direction.SOUTH); g1.setSkin("gold");
            MachineBE g2 = put(l, p, b.offset(2, 0, 6), MachineType.CRUSHER, Direction.SOUTH); g2.setSkin("carbon");
            MachineBE g3 = put(l, p, b.offset(4, 0, 6), MachineType.CRUSHER, Direction.SOUTH); g3.setSkin("retro");
            MachineBE g4 = put(l, p, b.offset(6, 0, 6), MachineType.CRUSHER, Direction.SOUTH); g4.setSkin("ice");
            MachineBE g5 = put(l, p, b.offset(8, 0, 6), MachineType.CRUSHER, Direction.SOUTH); g5.setSkin("rose");
            put(l, p, b.offset(10, 0, 6), MachineType.CRUSHER, Direction.SOUTH);
            l.setBlock(b.offset(12, 0, 6), Reg.ARCADE.get().defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.SOUTH), 3);
            // mur de deco : neons, tubes, blocs industriels
            BlockPos w = b.offset(16, 0, 8);
            int i = 0;
            for (var n : Reg.NEON.values()) { l.setBlock(w.offset(i % 16, i / 16, 0), n.get().defaultBlockState(), 3); i++; }
            i = 0;
            for (var n : Reg.NEON_TUBE.values()) { l.setBlock(w.offset(i, 2, -1), n.get().defaultBlockState(), 3); i++; }
            i = 0;
            for (var dd : Reg.DECO.values()) { l.setBlock(w.offset(i % 12, 3 + i / 12, 0), dd.get().defaultBlockState(), 3); i++; }
            l.setBlock(w.offset(2, 0, -3), Reg.DECO.get("cage_lamp").get().defaultBlockState(), 3);
            TechEvents.sync(p);
        }));
        then(300, m -> log("la toile tourne..."));
        then(10, m -> server(m, (srv, p) -> {
            if (srv.overworld().getBlockEntity(at(base.offset(21, 0, 0))) instanceof MachineBE be) be.config(p, "fire", new net.minecraft.nbt.CompoundTag());
        }));
        then(10, m -> server(m, (srv, p) -> { BlockPos q = at(base); p.teleportTo(srv.overworld(), q.getX() + 6.5, q.getY() + 2.5, q.getZ() + 6.5, 150, 25); }));
        then(60, m -> {});
        snap("toile_machines_1");
        then(10, m -> server(m, (srv, p) -> { BlockPos q = at(base); p.teleportTo(srv.overworld(), q.getX() + 22.5, q.getY() + 2.5, q.getZ() + 6.5, 160, 25); }));
        then(25, m -> {});
        snap("toile_machines_2_feux");
        then(10, m -> server(m, (srv, p) -> { BlockPos q = at(base); p.teleportTo(srv.overworld(), q.getX() + 15.5, q.getY() + 1.8, q.getZ() + 3.5, 180, 25); }));
        then(40, m -> {});
        snap("toile_chaine_serre");
        then(10, m -> server(m, (srv, p) -> { BlockPos q = at(base); p.teleportTo(srv.overworld(), q.getX() + 6.5, q.getY() + 2.2, q.getZ() + 11.5, 180, 20); }));
        then(40, m -> {});
        snap("toile_peintures_arcade");
        then(10, m -> server(m, (srv, p) -> { BlockPos q = at(base); p.teleportTo(srv.overworld(), q.getX() + 24.5, q.getY() + 2.5, q.getZ() + 1.5, 0, 10); }));
        then(40, m -> {});
        snap("toile_deco_neons");
        // interfaces des 10 machines
        String[] names = {"laminoir", "trefilerie", "usine_circuits", "raffinerie", "usine_chimique", "chaine_montage", "serre", "lance_feux", "sono", "distributeur"};
        for (int i = 0; i < TOILE.length; i++) {
            final int k = i;
            then(15, m -> server(m, (srv, p) -> {
                BlockPos q = at(base.offset(k * 3, 0, 0));
                p.teleportTo(srv.overworld(), q.getX() + 0.5, q.getY() + 1, q.getZ() + 3.5, 180, 30);
                if (srv.overworld().getBlockEntity(q) instanceof MachineBE be) NetworkHooks.openScreen(p, be, q);
            }));
            then(30, m -> {});
            snap("toile_gui_" + names[k]);
            then(5, m -> m.player.closeContainer());
        }
        for (String id : new String[]{"rolling_mill", "circuit_factory", "chemical_plant", "assembly_line", "greenhouse"}) {
            then(30, m -> { try { rebirth.tech.compat.jei.TechJei.show(id); } catch (Throwable t) { log("jei : " + t); } });
            then(30, m -> {});
            snap("toile_jei_" + id);
            then(5, m -> m.setScreen(null));
        }
        // la toile de recherche : une partie debloquee seulement, pour voir les 3 etats
        then(10, m -> server(m, (srv, p) -> {
            TechData.P d = TechData.get().of(p.getUUID());
            d.done.clear();
            for (String s : new String[]{"electricity", "storage", "crushing", "research", "smelting", "logistics", "workshop", "industry", "rolling", "copper_rods",
                    "decoration", "neon_warm", "ind_grate", "leisure", "confetti", "sound", "agriculture", "greenhouse", "washing", "solar"}) d.done.add(s);
            TechEvents.sync(p);
        }));
        then(30, m -> ClientResearch.openTree());
        then(40, m -> {});
        snap("toile_arbre_entier");
        then(10, m -> { if (m.screen != null) for (int z = 0; z < 6; z++) m.screen.mouseScrolled(m.getWindow().getGuiScaledWidth() / 2.0, m.getWindow().getGuiScaledHeight() / 2.0, 1); });
        then(30, m -> {});
        snap("toile_arbre_zoom");
        then(5, m -> m.setScreen(null));
        then(10, m -> server(m, (srv, p) -> { TechData.get().of(p.getUUID()).done.addAll(Research.NODES.keySet()); TechEvents.sync(p); }));
        // borne d'arcade
        then(20, m -> ArcadeScreen.open());
        then(30, m -> {});
        snap("toile_arcade_menu");
        then(10, m -> { if (m.screen != null) m.screen.mouseClicked(40, 46, 0); });
        then(60, m -> {});
        snap("toile_arcade_snake");
        then(5, m -> m.setScreen(null));
        // la Bourse sur le PC (si REBIRTH TRADE est la)
        then(10, m -> server(m, (srv, p) -> {
            var pd = rebirth.plus.server.Logic.pd(p);
            pd.coins = 25000;
            rebirth.plus.server.Logic.syncMe(p);
        }));
        then(10, m -> { installAll(); openOs(m, true, null); });
        then(40, m -> {});
        snap("toile_pc_bureau_bourse");
        then(10, m -> openOs(m, true, "bourse"));
        then(10, m -> bourse(m, "act", "ex_in", "v", 20000));
        then(40, m -> {});
        then(10, m -> bourse(m, "act", "buy", "a", "MINR"));
        then(10, m -> bourse(m, "act", "buy", "a", "BLOC"));
        then(10, m -> bourse(m, "act", "buy", "a", "PECH"));
        then(60, m -> {});
        snap("toile_bourse_marche");
        then(10, m -> bourse(m, "detail", "MINR"));
        then(80, m -> {});
        snap("toile_bourse_detail");
        then(10, m -> bourse(m, "tab", "wallet"));
        then(30, m -> {});
        snap("toile_bourse_portefeuille");
        then(10, m -> bourse(m, "tab", "ranking"));
        then(30, m -> {});
        snap("toile_bourse_classement");
        then(10, m -> bourse(m, "tab", "shop"));
        then(30, m -> {});
        snap("toile_bourse_boutique");
        then(5, m -> m.setScreen(null));
        // REBIRTH+ : appli Visio (appel video simule avec soi-meme, pour voir le rendu) et Lives
        then(10, m -> openPhone(m, "visio"));
        then(30, m -> {});
        snap("visio_appel_choix");
        then(10, m -> {
            var t = new net.minecraft.nbt.CompoundTag();
            t.putString("state", "active");
            t.putString("host", m.player.getGameProfile().getName());
            var l = new net.minecraft.nbt.ListTag();
            for (int i = 0; i < 3; i++) { var c = new net.minecraft.nbt.CompoundTag(); c.putUUID("u", m.player.getUUID()); c.putString("n", "Joueur " + (i + 1)); l.add(c); }
            t.put("members", l);
            t.putLong("since", System.currentTimeMillis() - 83_000);
            t.putBoolean("voice", true);
            rebirth.plus.client.VisioClient.onVisio(t);
            openPhone(m, "visio");
        });
        then(40, m -> {});
        snap("visio_appel_groupe_tel");
        then(10, m -> m.setScreen(new rebirth.plus.client.VisioScreen(null)));
        then(40, m -> {});
        snap("visio_appel_grand_ecran");
        then(10, m -> m.setScreen(null));
        then(30, m -> {});
        snap("visio_vignette_jeu");
        then(10, m -> {
            var t = new net.minecraft.nbt.CompoundTag();
            t.putString("state", "none");
            rebirth.plus.client.VisioClient.onVisio(t);
            rebirth.plus.client.ClientHooks.action("live_start", new net.minecraft.nbt.CompoundTag());
        });
        then(60, m -> {});
        snap("visio_live_en_direct");
        then(10, m -> { openPhone(m, "visio"); try { var f2 = Class.forName("rebirth.plus.client.apps.VisioApp").getDeclaredField("tab"); f2.setAccessible(true); f2.set(null, "live"); } catch (Exception ex) { log("visio " + ex); } });
        then(30, m -> {});
        snap("visio_lives");
        then(10, m -> rebirth.plus.client.ClientHooks.action("live_stop", new net.minecraft.nbt.CompoundTag()));
        then(10, m -> m.setScreen(null));
    }

    /** pilote l'appli Bourse (REBIRTH TRADE) par reflexion : rien ne se passe si le mod n'est pas la */
    private static void bourse(Minecraft m, String what, Object... a) {
        try {
            switch (what) {
                case "act" -> {
                    var tc = Class.forName("rebirth.trade.client.TradeClient");
                    var t = new net.minecraft.nbt.CompoundTag();
                    if (a[0].equals("ex_in")) t.putLong("v", ((Number) a[2]).longValue());
                    else { t.putString("a", (String) a[2]); t.putDouble("v", 2500); }
                    tc.getMethod("act", String.class, net.minecraft.nbt.CompoundTag.class).invoke(null, a[0], t);
                }
                case "detail" -> {
                    var meth = m.screen.getClass().getDeclaredMethod("openDetail", String.class);
                    meth.setAccessible(true);
                    meth.invoke(m.screen, a[0]);
                }
                case "tab" -> {
                    var f = m.screen.getClass().getDeclaredField("tab");
                    f.setAccessible(true);
                    f.set(m.screen, a[0]);
                }
                default -> {}
            }
        } catch (Throwable t) { log("bourse : " + t); }
    }

    /** v9 : arbres Explo / Nature (rework) */
    private static void planV9(Minecraft mc) {
        then(10, m -> server(m, (srv, p) -> {
            var d = rebirth.plus.server.Logic.pd(p);
            d.explo = 2400; d.nature = 1800;
            for (String id : new String[]{"vagabond", "pas_leger", "bottes", "grappin", "boussole", "oeil_nuit", "cavalier"}) rebirth.plus.skill.Skills.buy(p, "explo", id);
            for (String id : new String[]{"apprenti", "oeil_pecheur", "herbes", "tisanes1", "ami_betes"}) rebirth.plus.skill.Skills.buy(p, "nature", id);
            rebirth.plus.server.Logic.syncMe(p);
            rebirth.plus.skill.Skills.sync(p);
        }));
        then(20, m -> {});
        then(10, m -> openPhone(m, "explo"));
        then(40, m -> {});
        snap("v9_tel_explo_arbre_carte");
        then(10, m -> m.setScreen(new rebirth.plus.client.SkillTreeScreen("explo", null)));
        then(40, m -> {});
        snap("v9_arbre_explo");
        then(10, m -> m.setScreen(new rebirth.plus.client.SkillTreeScreen("nature", null)));
        then(40, m -> {});
        snap("v9_arbre_nature");
        then(10, m -> openPhone(m, "nature"));
        then(40, m -> {});
        snap("v9_tel_nature_arbre_carte");
        then(10, m -> { openPhone(m, "nature"); var v = phoneView(m); if (v != null) v.tab = "fish"; });
        then(40, m -> {});
        snap("v9_tel_nature_peche");
        then(10, m -> server(m, (srv, p) -> {
            p.getInventory().clearContent();
            p.getInventory().add(new net.minecraft.world.item.ItemStack(rebirth.plus.RebirthPlus.HERBALIST_CAULDRON.get()));
            p.getInventory().add(new net.minecraft.world.item.ItemStack(rebirth.plus.RebirthPlus.LEGENDARY_ROD.get()));
            for (var h : rebirth.plus.RebirthPlus.HERB_BLOCKS.values()) p.getInventory().add(new net.minecraft.world.item.ItemStack(h.get()));
            p.getInventory().add(rebirth.plus.wild.Tisanes.brew(p, "sauge_desert"));
            for (String f : new String[]{"sakura", "ender", "sculk", "mystere", "cristal", "requin"}) p.getInventory().add(new net.minecraft.world.item.ItemStack(rebirth.plus.server.Fishing.item(f)));
        }));
        then(20, m -> m.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(m.player)));
        then(40, m -> {});
        snap("v9_inventaire_objets");
        then(10, m -> m.setScreen(null));
    }

    private static void planV7(Minecraft mc) {
        then(40, m -> m.setScreen(null));
        then(10, m -> server(m, (srv, p) -> rebirth.plus.server.Goals.check(p)));
        for (String tab : new String[]{"quests", "ach", "season"}) {
            then(10, m -> {
                openPhone(m, "goals");
                try { var f = Class.forName("rebirth.plus.client.apps.GoalsApp").getDeclaredField("tab"); f.setAccessible(true); f.set(null, tab); } catch (Exception ex) { log("goals " + ex); }
            });
            then(50, m -> {});
            snap("v7_objectifs_" + tab);
        }
        then(10, m -> m.setScreen(null));
        then(10, m -> server(m, (srv, p) -> rebirth.plus.server.Goals.manger(p)));
        then(10, m -> rebirth.plus.client.Cinematic.start());
        then(80, m -> {});
        snap("v7_cinematique_1");
        then(200, m -> {});
        snap("v7_cinematique_2");
        then(10, m -> m.setScreen(null));
        then(20, m -> {});
    }

    /** v7 : Messages (groupe, reactions), Rezo (stories), Banque (courbe), Carte (calques) */
    private static void planV7Apps(Minecraft mc) {
        then(10, m -> server(m, (srv, p) -> {
            var rd = rebirth.plus.server.Logic.data();
            var gl = new net.minecraft.nbt.ListTag();
            String me = rebirth.plus.server.Logic.pd(p).name;
            Object[][] msgs = {{"Lucas", "Qui vient à l'île 5 ce soir ?", 3_600_000L}, {"Emma", "Moi ! 20h ?", 3_500_000L}, {"Lucas", "Parfait, je prends la TNT", 3_400_000L},
                    {me, "Je ramène des cookies", 600_000L}, {"Emma", "GG pour hier au Spleef", 120_000L}};
            long now = System.currentTimeMillis();
            for (Object[] o : msgs) {
                var t = new net.minecraft.nbt.CompoundTag();
                t.putString("f", (String) o[0]); t.putString("x", (String) o[1]); t.putLong("d", now - (Long) o[2]);
                gl.add(t);
            }
            rd.chat.put("group", gl);
            var r = new net.minecraft.nbt.CompoundTag();
            var one = new net.minecraft.nbt.CompoundTag(); one.putString("Emma", "\u2764"); one.putString("Lucas", "\u2764");
            r.put(me + "|" + (now - 600_000L), one);
            var two = new net.minecraft.nbt.CompoundTag(); two.putString(me, "\u263a");
            r.put("Lucas|" + (now - 3_400_000L), two);
            rd.chat.put("react", r);
            var d = rebirth.plus.server.Logic.pd(p);
            long[] bh = new long[60];
            for (int i = 0; i < bh.length; i++) bh[i] = 3200 + (long) (i * 16 + Math.sin(i / 4.0) * 180);
            d.v7.putLongArray("bh", bh);
            var st = new net.minecraft.nbt.CompoundTag(); st.putString("text", "Ma nouvelle base est finie !"); st.putString("photo", ""); st.putBoolean("story", true);
            rebirth.plus.server.Actions.handle(p, "soc_post", st);
            rebirth.plus.net.Net.to(p, new rebirth.plus.net.Net.Sync("inbox", rebirth.plus.server.Logic.inbox(p)));
        }));
        then(20, m -> {});
        then(10, m -> { openPhone(m, "msgs"); var v = phoneView(m); if (v != null) v.conv = null; });
        then(40, m -> {});
        snap("v7_tel_messages_liste");
        then(10, m -> { var v = phoneView(m); if (v != null) v.conv = "#serveur"; });
        then(40, m -> {});
        snap("v7_tel_messages_groupe");
        then(10, m -> m.setScreen(null));
        then(10, m -> openOs(m, true, null));
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("msgs", null, true); });
        then(10, m -> { var o = os(m); if (o != null && o.shotView("msgs") instanceof rebirth.plus.client.apps.AppView v) v.conv = "#serveur"; });
        then(40, m -> {});
        snap("v7_pc_messages");
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("bank", null, true); });
        then(40, m -> {});
        snap("v7_pc_banque");
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("map", null, true); });
        then(60, m -> {});
        snap("v7_pc_carte");
        then(5, m -> m.setScreen(null));
        then(10, m -> openPhone(m, "bank"));
        then(40, m -> {});
        snap("v7_tel_banque");
        then(10, m -> openPhone(m, "social"));
        then(40, m -> {});
        snap("v7_tel_rezo_stories");
        then(10, m -> { try { var f = Class.forName("rebirth.plus.client.apps.SocialApps").getDeclaredField("storyAuthor"); f.setAccessible(true); f.set(null, m.player.getStringUUID());
            var f2 = Class.forName("rebirth.plus.client.apps.SocialApps").getDeclaredField("storyStart"); f2.setAccessible(true); f2.set(null, System.currentTimeMillis()); } catch (Exception ex) { log("story " + ex); } });
        then(40, m -> {});
        snap("v7_tel_rezo_story");
        then(10, m -> m.setScreen(null));
        then(10, m -> openPhone(m, "map"));
        then(60, m -> {});
        snap("v7_tel_carte");
        then(10, m -> m.setScreen(null));
        // exploration et nature
        then(10, m -> openPhone(m, "explo"));
        then(40, m -> {});
        snap("v7_tel_explo_destination");
        then(10, m -> m.setScreen(null));
        then(10, m -> openOs(m, true, null));
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("explo", null, true); });
        then(10, m -> { var o = os(m); if (o != null && o.shotView("explo") instanceof rebirth.plus.client.apps.AppView v) { v.tab = "biomes"; v.scroll = 120; } });
        then(40, m -> {});
        snap("v7_pc_explo_carnet_biomes");
        then(10, m -> { var o = os(m); if (o != null && o.shotView("explo") instanceof rebirth.plus.client.apps.AppView v) { v.tab = "structs"; v.scroll = 120; } });
        then(30, m -> {});
        snap("v7_pc_explo_carnet_structures");
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("nature", null, true); });
        then(40, m -> {});
        snap("v7_pc_nature_espece_du_jour");
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("goals", null, true); });
        then(40, m -> {});
        snap("v7_pc_objectifs");
        then(5, m -> m.setScreen(null));
    }

    /** v7 : compacteur, four a arc, malaxeur + JEI + tablette/PC style iPad */
    private static void planV7Tech(Minecraft mc) {
        then(10, m -> server(m, (srv, p) -> {
            ServerLevel l = srv.overworld();
            BlockPos b = at(new BlockPos(-30, 0, -30));
            for (int x = -3; x <= 9; x++) for (int z = -3; z <= 6; z++) { l.setBlock(b.offset(x, -1, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 3);
                for (int y = 0; y <= 4; y++) l.setBlock(b.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3); }
            MachineType[] row = {MachineType.COMPACTOR, MachineType.ARC_FURNACE, MachineType.MIXER};
            net.minecraft.world.item.Item[] in = {Items.IRON_INGOT, Items.SAND, Items.WHITE_CONCRETE_POWDER};
            for (int i = 0; i < 3; i++) {
                MachineBE be = put(l, p, b.offset(i * 3, 0, 0), row[i], Direction.SOUTH);
                be.energy.set(be.energy.capacity());
                be.inv.setStackInSlot(0, new ItemStack(in[i], 64));
            }
            TechData.P d = TechData.get().of(p.getUUID());
            d.done.add("industry");
            TechEvents.sync(p);
        }));
        then(120, m -> {});
        then(10, m -> server(m, (srv, p) -> { BlockPos q = at(new BlockPos(-27, 0, -30)); p.teleportTo(srv.overworld(), q.getX() + 0.5, q.getY() + 1.6, q.getZ() + 5.5, 180, 20); }));
        then(60, m -> {});
        snap("v7_machines_industrie");
        String[] names = {"compacteur", "four_arc", "malaxeur"};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            then(20, m -> server(m, (srv, p) -> {
                BlockPos q = at(new BlockPos(-30 + k * 3, 0, -30));
                p.teleportTo(srv.overworld(), q.getX() + 0.5, q.getY() + 1, q.getZ() + 3.5, 180, 30);
                if (srv.overworld().getBlockEntity(q) instanceof MachineBE be) NetworkHooks.openScreen(p, be, q);
            }));
            then(30, m -> {});
            snap("v7_gui_" + names[k]);
            then(5, m -> m.player.closeContainer());
        }
        for (String id : new String[]{"compactor", "arc_furnace", "mixer"}) {
            then(30, m -> { try { rebirth.tech.compat.jei.TechJei.show(id); } catch (Throwable t) { log("jei : " + t); } });
            then(30, m -> {});
            snap("v7_jei_" + id);
            then(5, m -> m.setScreen(null));
        }
        then(30, m -> ClientResearch.openTree());
        snap("v7_arbre_recherche");
        then(5, m -> m.setScreen(null));
        then(10, m -> openOs(m, false, null));
        then(40, m -> {});
        snap("v7_tablette_accueil");
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("guide", "m_compactor", false); });
        then(30, m -> {});
        snap("v7_tablette_guide_compacteur");
        then(5, m -> m.setScreen(null));
        then(10, m -> openOs(m, true, null));
        then(40, m -> {});
        snap("v7_pc_accueil");
        then(5, m -> m.setScreen(null));
    }

    private static rebirth.plus.client.apps.AppView phoneView(Minecraft m) {
        try {
            var f = m.screen.getClass().getDeclaredField("view");
            f.setAccessible(true);
            return (rebirth.plus.client.apps.AppView) f.get(m.screen);
        } catch (Exception ex) { log("view : " + ex); return null; }
    }

    private static void adminApp(Minecraft m, String app, String isle, String tab) {
        if (!(m.screen != null && m.screen.getClass().getSimpleName().equals("PhoneScreen"))) rebirth.plus.client.ClientHooks.openAdminPhone();
        try {
            var meth = m.screen.getClass().getDeclaredMethod("open", String.class);
            meth.setAccessible(true);
            meth.invoke(m.screen, app);
            var v = phoneView(m);
            if (v != null) v.islandSel = isle;
            var tf = Class.forName("rebirth.plus.client.apps.EventsAdmin").getDeclaredField("tab");
            tf.setAccessible(true);
            tf.set(null, tab);
        } catch (Exception ex) { log("admin : " + ex); }
    }

    private static void ev(ServerPlayer p, String action, String isle) {
        var t = new net.minecraft.nbt.CompoundTag(); t.putString("isle", isle);
        rebirth.plus.server.ev.EvManager.handle(p, action, t);
    }

    /** v6 : events des iles en Java, appli admin, bandeau et ecran geant */
    private static void planV6(Minecraft mc) {
        // les machines TECH (pour juger les textures)
        then(10, m -> { m.options.hideGui = true; });
        view(-2, y0 + 3, -7, 0, 22);
        snap("v6_machines_1");
        view(6, y0 + 3, 8, 180, 20);
        snap("v6_machines_2");
        view(-3, y0 + 2, 11, 0, 15);
        snap("v6_machines_3");
        then(40, m -> { m.setScreen(null); rebirth.plus.client.ClientHooks.openAdminPhone(); });
        then(10, m -> adminApp(m, "a_events", null, "ctrl"));
        then(60, m -> {});
        snap("v6_admin_liste_iles");
        for (String tab : new String[]{"ctrl", "opts", "players", "scores", "screen"}) {
            then(10, m -> adminApp(m, "a_events", "tntrun", tab));
            then(40, m -> {});
            snap("v6_admin_tntrun_" + tab);
        }
        for (String isle : new String[]{"course", "vagues", "ctf", "elytres", "roi"}) {
            then(10, m -> adminApp(m, "a_events", isle, "opts"));
            then(30, m -> {});
            snap("v6_admin_reglages_" + isle);
        }
        then(5, m -> m.setScreen(null));
        // TNT Run en vrai (l'arene est reconstruite par le code)
        then(10, m -> server(m, (srv, p) -> {
            ServerLevel l = srv.overworld();
            p.teleportTo(l, 9216.5, 912, 0.5, 180, 10);
        }));
        then(200, m -> {});
        then(10, m -> server(m, (srv, p) -> {
            ServerLevel l = srv.overworld();
            int gy = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 9216, -24);
            l.setBlock(new BlockPos(9216, gy, -24), rebirth.plus.RebirthPlus.EVENT_SCREEN.get().defaultBlockState()
                    .setValue(rebirth.plus.evscreen.EventScreen.ScreenBlock.FACING, Direction.SOUTH), 3);
            ev(p, "ev_go", "tntrun");
        }));
        then(30, m -> { m.options.hideGui = false; });
        snap("v6_tntrun_compte_a_rebours");
        then(10, m -> server(m, (srv, p) -> { p.getAbilities().flying = true; p.onUpdateAbilities(); p.teleportTo(srv.overworld(), 9216.5, 916, 30.5, 180, 30); }));
        then(80, m -> {});
        snap("v6_tntrun_arene");
        then(10, m -> server(m, (srv, p) -> {
            ServerLevel l = srv.overworld();
            int gy = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 9216, -14);
            p.getAbilities().flying = true; p.onUpdateAbilities();
            p.teleportTo(l, 9216.5, gy + 2.5, -13.5, 180, -12);
        }));
        then(60, m -> {});
        snap("v6_tntrun_ecran_geant");
        then(30, m -> {});
        snap("v6_tntrun_bandeau");
        then(10, m -> adminApp(m, "a_events", "tntrun", "scores"));
        then(40, m -> {});
        snap("v6_admin_tntrun_en_cours");
        then(10, m -> { m.setScreen(null); });
        then(10, m -> server(m, (srv, p) -> ev(p, "ev_stop", "tntrun")));
        then(60, m -> {});
        then(10, m -> server(m, (srv, p) -> {
            var t = new net.minecraft.nbt.CompoundTag(); t.putString("isle", "tntrun"); t.putInt("mode", 3); t.putString("text", "Ça commence dans 5 minutes !");
            rebirth.plus.server.ev.EvManager.handle(p, "ev_screen", t);
        }));
        then(60, m -> {});
        snap("v6_ecran_annonce");
        // Spleef : vue de dessus de l'arene
        then(10, m -> server(m, (srv, p) -> { p.getAbilities().flying = false; p.onUpdateAbilities(); p.teleportTo(srv.overworld(), 7168.5, 895, -6890.5, 180, 25); }));
        then(200, m -> {});
        then(10, m -> server(m, (srv, p) -> ev(p, "ev_go", "spleef")));
        then(30, m -> {});
        snap("v6_spleef_depart");
        then(10, m -> server(m, (srv, p) -> { p.getAbilities().flying = true; p.onUpdateAbilities(); p.teleportTo(srv.overworld(), 7168.5, 898, -6890.5, 180, 35); }));
        then(40, m -> {});
        snap("v6_spleef_arene");
        then(90, m -> {});
        snap("v6_spleef_bandeau");
        then(10, m -> server(m, (srv, p) -> ev(p, "ev_stop", "spleef")));
        // telephone facon iPhone
        then(20, m -> { m.options.hideGui = true; openPhone(m, "home"); });
        then(60, m -> {});
        snap("v6_tel_accueil");
        for (String app : new String[]{"msgs", "settings", "shop", "casino"}) {
            then(8, m -> openPhone(m, app));
            then(40, m -> {});
            snap("v6_tel_" + app);
        }
        then(5, m -> m.setScreen(null));
        then(20, m -> { m.options.hideGui = true; });
    }

    /** v5.1 : on ouvre TOUTES les applis une par une (telephone, tablette, PC), avec reseau et Wi-Fi */
    private static void planV51(Minecraft mc) {
        then(10, m -> server(m, (srv, p) -> {
            ServerLevel l = srv.overworld();
            BlockPos b = at(new BlockPos(20, 0, 20));
            p.teleportTo(l, b.getX() + 0.5, b.getY() + 1, b.getZ() + 3.5, 180, 10);
            l.setBlock(b.offset(-6, 1, -6), rebirth.plus.RebirthPlus.ANTENNA.get().defaultBlockState(), 3);
            l.setBlock(b.offset(0, 1, 0), rebirth.plus.RebirthPlus.WIFI_REPEATER.get().defaultBlockState(), 3);
            var d = rebirth.plus.server.Logic.pd(p); d.coins = 50000; rebirth.plus.server.Logic.syncMe(p);
            p.getInventory().add(new net.minecraft.world.item.ItemStack(rebirth.plus.RebirthPlus.PHONE_5G.get()));
            var t = new net.minecraft.nbt.CompoundTag(); t.putString("id", "rebirthplus:tenue_chic_veste");
            rebirth.plus.server.Actions.handle(p, "cosm_buy", t);
        }));
        then(60, m -> {});
        // ecran du repeteur
        then(10, m -> server(m, (srv, p) -> rebirth.plus.server.Network.openRepeater(p, at(new BlockPos(20, 1, 20)))));
        then(40, m -> {});
        snap("v51_repeteur_ecran");
        then(10, m -> m.setScreen(null));
        java.util.List<String> phone = new java.util.ArrayList<>();
        for (var a : rebirth.plus.client.apps.AppView.APPS) phone.add(a.id());
        for (String a : phone) {
            then(8, m -> openPhone(m, a));
            then(32, m -> {});
            snap("v51_tel_" + a);
        }
        then(10, m -> m.setScreen(null));
        java.util.List<String> os = new java.util.ArrayList<>(java.util.List.of("usine", "recherche", "contrats", "boutique", "guide", "jeux", "metier", "store", "bourse"));
        for (var a : rebirth.plus.client.apps.AppView.PC_ONLY) os.add(a.id());
        for (String a : os) {
            then(8, m -> openOs(m, false, a));
            then(32, m -> {});
            snap("v51_tablette_" + a);
        }
        for (String a : os) {
            then(8, m -> openOs(m, true, a));
            then(32, m -> {});
            snap("v51_pc_" + a);
        }
        then(10, m -> m.setScreen(null));
    }

    private static void planV5(Minecraft mc) {
        // ---------------- v5 : Notes, Leboncoin, Garage, Casino, Meteo, Courses, Reglages
        then(10, m -> server(m, (srv, p) -> {
            var d = rebirth.plus.server.Logic.pd(p); d.coins = 25000; rebirth.plus.server.Logic.syncMe(p);
            p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 12));
            p.getInventory().add(new net.minecraft.world.item.ItemStack(rebirth.plus.RebirthPlus.PHONE_5G.get()));
            int dslot = 0;
            for (int i = 0; i < p.getInventory().items.size(); i++) if (p.getInventory().items.get(i).is(net.minecraft.world.item.Items.DIAMOND)) dslot = i;
            var t = new net.minecraft.nbt.CompoundTag(); t.putInt("inv", dslot); t.putLong("price", 500); t.putBoolean("offers", true);
            rebirth.plus.server.Actions.handle(p, "mk_sell", t);
            var n = new net.minecraft.nbt.CompoundTag(); n.putInt("i", -1); n.putString("x", "Liste de courses\n- 64 bûches\n- verre pour la serre\n- appeler Alex pour la course de bateaux");
            rebirth.plus.server.Actions.handle(p, "note_save", n);
            var b = new net.minecraft.nbt.CompoundTag(); b.putLong("bet", 100);
            rebirth.plus.server.Actions.handle(p, "cs_slot", b);
        }));
        then(10, m -> server(m, (srv, p) -> p.teleportTo(srv.overworld(), 0.5, y0 + 1, 40.5, 0, 0)));
        then(200, m -> openPhone(m, "map"));
        then(60, m -> log("carte : " + rebirth.plus.client.MapTex.known() + " chunks connus"));
        snap("v5_telephone_carte");
        then(10, m -> openOs(m, true, "map"));
        then(60, m -> {});
        snap("v5_pc_carte");
        then(10, m -> m.setScreen(null));
        String[] apps = {"notes", "market", "garage", "meteo", "courses", "settings"};
        for (String a : apps) {
            then(20, m -> openPhone(m, a));
            then(50, m -> {});
            snap("v5_telephone_" + a);
        }
        for (String gm : new String[]{"slot", "bj", "roul", "mines", "plinko", "race", "crash", "poker"}) {
            then(10, m -> server(m, (srv, p) -> {
                var b = new net.minecraft.nbt.CompoundTag(); b.putLong("bet", 100); b.putString("op", gm.equals("poker") ? "join" : "start"); b.putLong("amount", 500);
                switch (gm) {
                    case "bj" -> rebirth.plus.server.Actions.handle(p, "cs_bj", b);
                    case "mines" -> { b.putInt("mines", 3); rebirth.plus.server.Actions.handle(p, "cs_mines", b); }
                    case "plinko" -> rebirth.plus.server.Actions.handle(p, "cs_plinko", b);
                    case "race" -> rebirth.plus.server.Actions.handle(p, "cs_race", b);
                    case "crash" -> rebirth.plus.server.Actions.handle(p, "cs_crash", b);
                    case "poker" -> rebirth.plus.server.Actions.handle(p, "cs_poker", b);
                    default -> {}
                }
            }));
            then(10, m -> { m.setScreen(null); openOs(m, true, "casino"); });
            then(10, m -> rebirth.plus.client.apps.CasinoApp.game = gm);
            then(gm.equals("race") ? 80 : 50, m -> {});
            snap("v5_casino_" + gm);
        }
        then(10, m -> { m.setScreen(null); openOs(m, true, "casino"); });
        then(10, m -> rebirth.plus.client.apps.CasinoApp.game = "");
        then(50, m -> {});
        snap("v5_pc_casino_accueil");
        then(10, m -> m.setScreen(null));
    }

    private static void planV41(Minecraft mc) {
        // ---------------- v4.1 : PC sans widgets, Garde-robe, tenue par-dessus l'armure, appareil photo, appels, trepied
        then(20, m -> openOs(m, true, null));
        then(60, m -> {});
        snap("v41_pc_bureau_sans_widgets");
        then(10, m -> server(m, (srv, p) -> {
            var it = rebirth.plus.RebirthPlus.OUTFITS;
            p.getInventory().clearContent();
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE));
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_HELMET));
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_LEGGINGS));
            p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(rebirth.plus.RebirthPlus.PHONE_5G.get()));
            for (int i = 3; i < 9; i++) p.getInventory().setItem(10 + i, new net.minecraft.world.item.ItemStack(it.get(i).get()));
            p.getInventory().setItem(9, new net.minecraft.world.item.ItemStack(it.get(0).get()));
            p.getInventory().setItem(30, new net.minecraft.world.item.ItemStack(rebirth.plus.RebirthPlus.TRIPOD_ITEM.get()));
            // porte la veste decontractee par-dessus le plastron en diamant
            var t = new net.minecraft.nbt.CompoundTag(); t.putString("slot", "chest"); t.putInt("inv", 9);
            rebirth.plus.server.Actions.handle(p, "wear", t);
            var c = new net.minecraft.nbt.CompoundTag(); c.putString("slot", "chest"); c.putInt("color", 0x7C3AED);
            rebirth.plus.server.Actions.handle(p, "wear_color", c);
        }));
        then(30, m -> { m.setScreen(null); openPhone(m, "home"); });
        then(10, m -> phoneApp(m, "wardrobe"));
        then(10, m -> { var o = m.screen; if (o instanceof rebirth.plus.client.PhoneScreen ps) ps.openApp("wardrobe"); });
        then(10, m -> { if (m.screen instanceof rebirth.plus.client.PhoneScreen ps) { try { var f = ps.getClass().getDeclaredField("view"); f.setAccessible(true); var v = (rebirth.plus.client.apps.AppView) f.get(ps); v.tab = "chest"; } catch (Exception ex) { log("" + ex); } } });
        then(50, m -> {});
        snap("v41_garde_robe");
        then(10, m -> { m.setScreen(null); m.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        then(50, m -> {});
        snap("v41_veste_par_dessus_diamant");
        then(10, m -> m.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        // appareil photo
        then(10, m -> { m.options.hideGui = false; rebirth.plus.client.Camera.open(null); });
        then(40, m -> {});
        snap("v41_appareil_photo_viseur");
        then(5, m -> rebirth.plus.client.Camera.shutter());
        then(30, m -> {});
        snap("v41_appareil_photo_apres_photo");
        then(10, m -> m.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)));
        then(20, m -> m.setScreen(null));
        // appel entrant (simule) puis telephone
        then(10, m -> { var t = new net.minecraft.nbt.CompoundTag(); t.putString("state", "in"); t.putString("other", "Alex"); t.putLong("since", System.currentTimeMillis()); rebirth.plus.client.ClientState.call = t; });
        then(30, m -> {});
        snap("v41_appel_bandeau");
        then(10, m -> openPhone(m, "phone"));
        then(40, m -> {});
        snap("v41_appel_entrant_telephone");
        then(10, m -> { rebirth.plus.client.ClientState.call.putString("state", "active"); });
        then(30, m -> {});
        snap("v41_appel_en_cours");
        then(10, m -> { rebirth.plus.client.ClientState.call = new net.minecraft.nbt.CompoundTag(); m.setScreen(null); m.options.hideGui = true; });
        // trepied
        then(10, m -> server(m, (srv, p) -> {
            ServerLevel l = srv.overworld();
            BlockPos b = at(new BlockPos(90, 1, 90));
            l.setBlock(b, rebirth.plus.RebirthPlus.TRIPOD.get().defaultBlockState().setValue(rebirth.plus.photo.Tripod.TripodBlock.FACING, Direction.NORTH).setValue(rebirth.plus.photo.Tripod.TripodBlock.PHONE, true), 3);
            l.setBlock(b.offset(2, 0, 0), rebirth.plus.RebirthPlus.TRIPOD.get().defaultBlockState().setValue(rebirth.plus.photo.Tripod.TripodBlock.FACING, Direction.EAST), 3);
        }));
        view(91, y0 + 1, 93, 160, 20);
        then(60, m -> {});
        snap("v41_trepied");
    }

    private static void planV4b(Minecraft mc) {
        // ---------------- v4 etapes 3 a 5
        String[] apps = {"map", "explo", "nature", "contest", "shop_deco", "radio"};
        for (String a : apps) {
            then(20, m -> phoneApp(m, a));
            then(50, m -> {});
            snap("v4b_telephone_" + a);
        }
        then(10, m -> m.setScreen(null));
        // tour flottante + lieu legendaire, construits pres du joueur
        then(10, m -> server(m, (srv, p) -> {
            ServerLevel l = srv.overworld();
            rebirth.plus.server.Builds.tower(l, new BlockPos(300, 200, 300), 42L);
            rebirth.plus.server.Builds.legend(l, 2, at(new BlockPos(-200, 0, 200)), 7L);
            p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
        }));
        view(300, 201, 312, 180, -35);
        then(120, m -> {});
        snap("v4b_tour_flottante");
        view(-200, y0 + 25, 240, 180, 25);
        then(120, m -> server(m, (srv, p) -> { p.getAbilities().flying = false; p.onUpdateAbilities(); }));
        snap("v4b_lieu_legendaire_epave");
        // enceinte + console avec bots
        then(10, m -> server(m, (srv, p) -> {
            ServerLevel l = srv.overworld();
            BlockPos b = at(new BlockPos(90, 0, 90));
            for (int x = -2; x <= 6; x++) for (int z = -2; z <= 4; z++) for (int y = 0; y <= 6; y++) l.setBlock(b.offset(x, y, z), y == 0 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            l.setBlock(b.above(), rebirth.plus.RebirthPlus.SPEAKER.get().defaultBlockState(), 3);
            l.setBlock(b.offset(3, 1, 0), Reg.CONSOLE.get().defaultBlockState(), 3);
            l.setBlock(b.offset(5, 1, 2), rebirth.plus.RebirthPlus.WIFI_REPEATER.get().defaultBlockState(), 3);
        }));
        view(91.5, y0 + 3, 96, 180, 15);
        then(60, m -> {});
        snap("v4b_enceinte_console");
        then(10, m -> rebirth.plus.client.SpeakerClient.open(at(new BlockPos(90, 0, 90)).above()));
        then(40, m -> {});
        snap("v4b_enceinte_ecran");
        then(10, m -> m.setScreen(new rebirth.tech.client.games.ConsoleScreen(at(new BlockPos(93, 1, 90)))));
        then(40, m -> {});
        snap("v4b_console_ecran");
        then(10, m -> m.setScreen(null));
        // tenues teignables portees
        then(10, m -> server(m, (srv, p) -> {
            var it = rebirth.plus.RebirthPlus.OUTFITS;
            net.minecraft.world.entity.EquipmentSlot[] sl = {net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
            for (int i = 0; i < 3; i++) p.setItemSlot(sl[i], new net.minecraft.world.item.ItemStack(it.get(i).get()));
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
            m.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        }));
        then(60, m -> {});
        snap("v4b_tenue_casual");
        for (int set = 1; set < 3; set++) {
            int s0 = set;
            then(10, m -> server(m, (srv, p) -> {
                var it = rebirth.plus.RebirthPlus.OUTFITS;
                net.minecraft.world.entity.EquipmentSlot[] sl = {net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
                for (int i = 0; i < 3; i++) p.setItemSlot(sl[i], new net.minecraft.world.item.ItemStack(it.get(s0 * 3 + i).get()));
            }));
            then(40, m -> {});
            snap("v4b_tenue_" + (set == 1 ? "chic" : "sport"));
        }
        then(10, m -> m.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
    }

    /** toutes les applis installees sur les 3 appareils */
    private static void installAll() {
        java.util.List<String> ids = new java.util.ArrayList<>(java.util.List.of("usine", "recherche", "contrats", "boutique", "guide", "jeux", "style", "metier", "store", "bourse"));
        for (var a : rebirth.plus.client.apps.AppView.APPS) ids.add(a.id());
        for (var a : rebirth.plus.client.apps.AppView.PC_ONLY) ids.add(a.id());
        for (var a : rebirth.plus.client.apps.AppView.PRO) ids.add(a.id());
        ids.addAll(rebirth.plus.client.apps.AppView.EXTRA_APPS.keySet());
        for (String dev : rebirth.plus.Styles.DEVICES) {
            var st = rebirth.plus.client.ClientStyle.of(dev).copy();
            st.put("inst", rebirth.plus.client.apps.AppView.strList(ids));
            rebirth.plus.client.ClientStyle.save(dev, st);
        }
    }

    private static void planV4(Minecraft mc) {
        // ---------------- v4 etape 2 : reseau, Store, Boutique, Metier, couleurs
        then(10, m -> server(m, (srv, p) -> {
            ServerLevel l = srv.overworld();
            BlockPos a = at(new BlockPos(70, 0, -60));
            for (int x = -3; x <= 12; x++) for (int z = -3; z <= 6; z++) for (int y = 0; y <= 14; y++) l.setBlock(a.offset(x, y, z), y == 0 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            l.setBlock(a.above(), rebirth.plus.RebirthPlus.ANTENNA.get().defaultBlockState(), 3);
            l.setBlock(a.offset(6, 1, 0), rebirth.plus.RebirthPlus.WIFI_REPEATER.get().defaultBlockState(), 3);
            l.setBlock(a.offset(9, 1, 0), Reg.COMPUTER.get().defaultBlockState().setValue(rebirth.tech.block.ComputerBlock.FACING, Direction.SOUTH), 3);
            if (l.getBlockEntity(a.offset(9, 1, 0)) instanceof rebirth.tech.be.ComputerBE be) be.setColor(0xA78BFA);
            l.setBlock(a.offset(11, 1, 0), Reg.COMPUTER.get().defaultBlockState().setValue(rebirth.tech.block.ComputerBlock.FACING, Direction.SOUTH), 3);
            if (l.getBlockEntity(a.offset(11, 1, 0)) instanceof rebirth.tech.be.ComputerBE be) be.setColor(0xF87171);
            var phone = new net.minecraft.world.item.ItemStack(rebirth.plus.RebirthPlus.PHONE_5G.get());
            phone.getOrCreateTag().putInt("skinc", 0x22D3EE);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, phone);
        }));
        view(75, y0 + 3, -48, 165, -8);
        then(80, m -> {});
        snap("v4_antenne_repeteur_pc_colores");
        then(10, m -> rebirth.plus.client.ClientState.netinfra = new net.minecraft.nbt.CompoundTag());
        then(40, m -> openPhone(m, "home"));
        snap("v4_telephone_5g_accueil");
        for (String a : new String[]{"store", "net", "shop"}) {
            then(30, m -> phoneApp(m, a));
            then(40, m -> {});
            snap("v4_telephone_" + a);
        }
        // 4G : on simule un telephone 4G (2 barres)
        then(10, m -> { var n = new net.minecraft.nbt.CompoundTag(); n.putInt("phone", 4); n.putInt("net", 4); n.putInt("bars", 2); rebirth.plus.client.ClientState.net = n; openPhone(m, "home"); });
        then(40, m -> {});
        snap("v4_telephone_4g_accueil");
        then(10, m -> { rebirth.plus.client.ClientState.net = new net.minecraft.nbt.CompoundTag(); });
        then(10, m -> { var n = new net.minecraft.nbt.CompoundTag(); n.putInt("phone", 4); n.putInt("net", 4); n.putInt("bars", 2); rebirth.plus.client.ClientState.net = n; openPhone(m, "msgs"); });
        then(20, m -> {});
        snap("v4_telephone_4g_chargement");
        then(10, m -> { var n = new net.minecraft.nbt.CompoundTag(); n.putInt("phone", 4); n.putInt("net", 0); n.putInt("bars", 0); rebirth.plus.client.ClientState.net = n; openPhone(m, "home"); });
        then(40, m -> {});
        snap("v4_telephone_pas_de_reseau");
        then(10, m -> rebirth.plus.client.ClientState.net = new net.minecraft.nbt.CompoundTag());
        // Metier sur PC et tablette
        then(20, m -> openOs(m, true, "metier"));
        then(60, m -> {});
        snap("v4_pc_metier_tech");
        then(10, m -> { var o = os(m); if (o != null && o.shotView("metier") instanceof rebirth.plus.client.apps.AppView v) v.tab = "explo"; });
        then(30, m -> {});
        snap("v4_pc_metier_explo");
        then(10, m -> openOs(m, true, "store"));
        then(50, m -> {});
        snap("v4_pc_store");
        then(10, m -> openOs(m, false, "metier"));
        then(50, m -> {});
        snap("v4_tablette_metier");
        // pas de Wi-Fi : infrastructure avec un repeteur tres loin
        then(10, m -> {
            var t = new net.minecraft.nbt.CompoundTag();
            var l = new net.minecraft.nbt.ListTag();
            var r = new net.minecraft.nbt.CompoundTag(); r.putInt("x", 99999); r.putInt("y", 0); r.putInt("z", 99999); r.putString("d", "minecraft:overworld");
            l.add(r); t.put("repeaters", l); t.put("antennas", new net.minecraft.nbt.ListTag());
            rebirth.plus.client.ClientState.netinfra = t;
            openOs(m, true, null);
        });
        then(40, m -> {});
        snap("v4_pc_pas_de_wifi");
        then(10, m -> { rebirth.plus.client.ClientState.netinfra = new net.minecraft.nbt.CompoundTag(); m.setScreen(null); });
        // admin : appli Antennes avec une commande
        then(10, m -> server(m, (srv, p) -> {
            var t = new net.minecraft.nbt.CompoundTag(); t.putInt("x", 420); t.putInt("z", -310); t.putString("msg", "Pour notre base dans la jungle !");
            rebirth.plus.server.Actions.handle(p, "net_order", t);
        }));
        then(30, m -> { m.setScreen(null); rebirth.plus.client.ClientHooks.openAdminPhone(); });
        then(10, m -> { try { var ps = m.screen; var meth = ps.getClass().getDeclaredMethod("open", String.class); meth.setAccessible(true); meth.invoke(ps, "a_net"); } catch (Exception ex) { log("" + ex); } });
        then(50, m -> {});
        snap("v4_telephone_admin_antennes");
        then(10, m -> m.setScreen(null));
    }

    private static void planBloc78(Minecraft mc) {
        // ---------------- bloc 7 : cosmetiques (chapeaux, compagnons) + garde-robe 3D
        then(10, m -> server(m, (srv, p) -> {
            var d = rebirth.plus.server.Logic.pd(p);
            for (var c : rebirth.plus.Catalog.COSMETICS.values()) d.owned.add(c.id());
            d.hat = "hat_couronne"; d.pet = "pet_dragon"; d.aura = "aura_lucioles";
            rebirth.plus.server.Logic.syncMe(p);
            rebirth.plus.server.Logic.broadcastWorld();
            m.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        }));
        view(-1, y0 + 1, 13, 180, 10);
        then(60, m -> m.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        snap("cosmetiques_couronne_dragon");
        String[][] combos = {{"hat_casquette", "pet_drone"}, {"hat_explorateur", "pet_hibou"}, {"hat_fete", "pet_fantome"}, {"hat_chantier", "pet_cube"}};
        for (String[] c : combos) {
            then(10, m -> server(m, (srv, p) -> {
                var d = rebirth.plus.server.Logic.pd(p);
                d.hat = c[0]; d.pet = c[1];
                rebirth.plus.server.Logic.broadcastWorld();
            }));
            then(30, m -> {});
            snap("cosmetiques_" + c[0].substring(4) + "_" + c[1].substring(4));
        }
        then(10, m -> m.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        then(10, m -> phoneApp(m, "wardrobe"));
        then(10, m -> { try { var f = m.screen.getClass().getDeclaredField("view"); f.setAccessible(true); ((rebirth.plus.client.apps.AppView) f.get(m.screen)).tab = "HAT"; } catch (Exception ex) { log("" + ex); } });
        then(40, m -> {});
        snap("telephone_garde_robe_chapeaux");
        then(10, m -> openOs(m, true, null));
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("wardrobe", null, true); });
        then(10, m -> { var o = os(m); if (o != null && o.shotView("wardrobe") instanceof rebirth.plus.client.apps.AppView v) v.tab = "PET"; });
        then(40, m -> {});
        snap("pc_garde_robe_compagnons");
        then(5, m -> m.setScreen(null));
        // ---------------- bloc 8 : JEI
        for (String id : new String[]{"crusher", "assembler_controller", "centrifuge", "sawmill"}) {
            then(30, m -> { try { rebirth.tech.compat.jei.TechJei.show(id); } catch (Throwable t) { log("jei : " + t); } });
            then(30, m -> {});
            snap("jei_" + id);
            then(5, m -> m.setScreen(null));
        }
    }

    private static void planBloc6(Minecraft mc) {
        final BlockPos[] P = new BlockPos[1];
        then(10, m -> server(m, (srv, p) -> {
            ServerLevel l = srv.overworld();
            BlockPos b = at(new BlockPos(30, 0, 30));
            P[0] = b;
            for (int x = -2; x <= 30; x++) for (int z = -4; z <= 12; z++) l.setBlock(b.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
            MachineType[] row = {MachineType.WIND, MachineType.HYDRO, MachineType.FLOAT_SOLAR, MachineType.PRESS, MachineType.SAWMILL, MachineType.CENTRIFUGE,
                    MachineType.PRINTER, MachineType.SORTER, MachineType.VACUUM, MachineType.ELEVATOR, MachineType.DRONE,
                    MachineType.COMPACTOR, MachineType.ARC_FURNACE, MachineType.MIXER};
            for (int i = 0; i < row.length; i++) {
                BlockPos q = b.offset(i * 2, 0, 0);
                if (row[i] == MachineType.FLOAT_SOLAR) l.setBlock(q.below(), Blocks.WATER.defaultBlockState(), 3);
                if (row[i] == MachineType.HYDRO) { l.setBlock(q.east(), Blocks.WATER.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 3), 3); }
                MachineBE be = put(l, p, q, row[i], Direction.SOUTH);
                be.energy.set(be.energy.capacity() / 2);
                if (row[i] == MachineType.SAWMILL) be.inv.setStackInSlot(0, new ItemStack(Items.OAK_LOG, 32));
                if (row[i] == MachineType.CENTRIFUGE) be.inv.setStackInSlot(0, new ItemStack(Items.GRAVEL, 32));
                if (row[i] == MachineType.PRESS) be.inv.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 32));
                if (row[i] == MachineType.COMPACTOR) be.inv.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 64));
                if (row[i] == MachineType.ARC_FURNACE) be.inv.setStackInSlot(0, new ItemStack(Items.SAND, 64));
                if (row[i] == MachineType.MIXER) be.inv.setStackInSlot(0, new ItemStack(Items.WHITE_CONCRETE_POWDER, 64));
                if (row[i] == MachineType.PRINTER) { be.inv.setStackInSlot(0, new ItemStack(Items.CLAY_BALL, 32)); be.inv.setStackInSlot(1, new ItemStack(Items.LANTERN)); }
                if (row[i] == MachineType.SORTER) { be.inv.setStackInSlot(0, new ItemStack(Items.COBBLESTONE)); be.inv.setStackInSlot(1, new ItemStack(Items.IRON_INGOT)); }
            }
            // batterie geante formee (3x3x3 derriere le controleur)
            BlockPos gb = b.offset(4, 0, 6);
            put(l, p, gb, MachineType.GIANT_BATTERY, Direction.SOUTH);
            BlockPos c = gb.relative(Direction.NORTH, 1);
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                BlockPos q = c.offset(dx, dy, dz);
                if (q.equals(gb)) continue;
                l.setBlock(q, dx == 0 && dy == 0 && dz == 0 ? Reg.MACHINES.get(MachineType.BATTERY).get().defaultBlockState() : Reg.BATTERY_CASING.get().defaultBlockState(), 3);
            }
            // cables des 3 tensions + cables aeriens entre deux poteaux
            for (int i = 0; i < 3; i++) {
                net.minecraft.world.level.block.Block cb = i == 0 ? Reg.CABLE.get() : i == 1 ? Reg.REINFORCED_CABLE.get() : Reg.SUPER_CABLE.get();
                for (int x = 0; x < 6; x++) l.setBlock(b.offset(10 + x, 0, 6 + i * 2), cb.defaultBlockState(), 3);
            }
            BlockPos pa = b.offset(18, 0, 6), pb = b.offset(28, 0, 6);
            for (int y = 0; y < 5; y++) { l.setBlock(pa.above(y), Blocks.SPRUCE_FENCE.defaultBlockState(), 3); l.setBlock(pb.above(y), Blocks.SPRUCE_FENCE.defaultBlockState(), 3); }
            l.setBlock(pa.above(5), Reg.CABLE_CONNECTOR.get().defaultBlockState(), 3);
            l.setBlock(pb.above(5), Reg.CABLE_CONNECTOR.get().defaultBlockState(), 3);
            if (l.getBlockEntity(pa.above(5)) instanceof rebirth.tech.be.ConnectorBE ca && l.getBlockEntity(pb.above(5)) instanceof rebirth.tech.be.ConnectorBE cbb) {
                ca.link(pb.above(5)); cbb.link(pa.above(5));
            }
            TechData.P d = TechData.get().of(p.getUUID());
            for (var n : Research.NODES.keySet()) d.done.add(n);
            d.done.remove("drones"); d.done.remove("printing");
            d.points = 300;
            TechEvents.sync(p);
        }));
        then(200, m -> log("machines v3 en marche"));
        view(40, y0 + 4, 40, 200, 18);
        snap("machines_bloc6_vue");
        view(36, y0 + 3, 41, 180, 25);
        snap("machines_atelier");
        view(38, y0 + 5, 44, 160, 20);
        snap("cables_et_batterie_geante");
        view(53, y0 + 2, 47, 180, -12);
        snap("cables_aeriens");
        view(30, y0 + 1, 36, 180, -15);
        snap("eolienne_et_hydro");
        Object[][] guis = {{new BlockPos(30 + 10, 0, 30), "gui_centrifugeuse"}, {new BlockPos(30 + 12, 0, 30), "gui_imprimante_3d"}, {new BlockPos(30 + 14, 0, 30), "gui_trieur"},
                {new BlockPos(30 + 34 - 34 + 4, 0, 36), "gui_batterie_geante"}};
        for (Object[] g : guis) {
            BlockPos pos = (BlockPos) g[0];
            then(40, m -> server(m, (srv, p) -> {
                BlockPos q = at(pos);
                p.teleportTo(srv.overworld(), q.getX() + 0.5, q.getY() + 1, q.getZ() + 3.5, 180, 30);
                if (srv.overworld().getBlockEntity(q) instanceof MachineBE be) NetworkHooks.openScreen(p, be, q);
            }));
            snap((String) g[1]);
            then(5, m -> m.player.closeContainer());
        }
        then(30, m -> ClientResearch.openTree());
        snap("arbre_recherche_v3");
        then(10, m -> openOs(m, true, null));
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("guide", "m_wind_turbine", true); });
        then(30, m -> {});
        snap("guide_eolienne");
        then(5, m -> m.setScreen(null));
    }

    private static void planBloc5(Minecraft mc) {
        // donnees d'exploration et de nature pour les captures
        then(10, m -> server(m, (srv, p) -> {
            var d = rebirth.plus.server.Logic.pd(p);
            var e = d.explore;
            net.minecraft.nbt.ListTag b = new net.minecraft.nbt.ListTag(), st = new net.minecraft.nbt.ListTag();
            for (String x : new String[]{"minecraft:plains", "minecraft:forest", "minecraft:river", "minecraft:desert", "minecraft:jungle", "minecraft:snowy_taiga", "minecraft:cherry_grove", "minecraft:mangrove_swamp"})
                b.add(net.minecraft.nbt.StringTag.valueOf(x));
            for (String x : new String[]{"minecraft:village_plains", "minecraft:shipwreck", "minecraft:ruined_portal", "minecraft:desert_pyramid"}) st.add(net.minecraft.nbt.StringTag.valueOf(x));
            e.put("biomes", b); e.put("structs", st); e.putLong("dist", 1_234_567); e.putInt("km", 12);
            e.put("found", new net.minecraft.nbt.IntArrayTag(new int[]{3, 7, 12}));
            d.explo = 185; d.nature = 96;
            var n = d.naturalist;
            net.minecraft.nbt.ListTag seen = new net.minecraft.nbt.ListTag();
            for (String x : new String[]{"minecraft:cow", "minecraft:sheep", "minecraft:pig", "minecraft:wolf", "minecraft:cat", "minecraft:horse", "minecraft:axolotl", "minecraft:fox"})
                seen.add(net.minecraft.nbt.StringTag.valueOf(x));
            n.put("seen", seen);
            n.put("bred", seen.copy()); n.put("tamed", new net.minecraft.nbt.ListTag());
            ((net.minecraft.nbt.ListTag) n.get("tamed")).add(net.minecraft.nbt.StringTag.valueOf("minecraft:wolf"));
            net.minecraft.nbt.ListTag herb = new net.minecraft.nbt.ListTag();
            for (String x : new String[]{"minecraft:poppy", "minecraft:dandelion", "minecraft:cornflower", "minecraft:oak_sapling", "minecraft:fern", "minecraft:red_mushroom"}) herb.add(net.minecraft.nbt.StringTag.valueOf(x));
            n.put("herb", herb);
            net.minecraft.nbt.CompoundTag fish = new net.minecraft.nbt.CompoundTag();
            fish.putInt("gardon", 21); fish.putInt("brochet", 87); fish.putInt("carpe", 64); fish.putInt("thon", 212); fish.putInt("koi", 55);
            n.put("fish", fish); n.putInt("caught", 23);
            rebirth.plus.server.Logic.syncMe(p);
        }));
        then(20, m -> phoneApp(m, "explo"));
        then(50, m -> {});
        snap("telephone_explo");
        then(10, m -> phoneApp(m, "nature"));
        then(50, m -> {});
        snap("telephone_nature_bestiaire");
        then(10, m -> { try { var f = m.screen.getClass().getDeclaredField("view"); f.setAccessible(true); ((rebirth.plus.client.apps.AppView) f.get(m.screen)).tab = "fish"; } catch (Exception ex) { log("" + ex); } });
        then(30, m -> {});
        snap("telephone_nature_peche");
        then(10, m -> openOs(m, true, null));
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("explo", null, true); });
        then(50, m -> {});
        snap("pc_explo_grand_ecran");
        then(10, m -> openOs(m, false, "shop_nature"));
        then(50, m -> {});
        snap("tablette_boutique_nature");
        then(10, m -> openOs(m, false, "shop_explo"));
        then(50, m -> {});
        snap("tablette_boutique_explo");
        // mini-jeu de peche (simule)
        then(10, m -> {
            net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
            t.putString("token", "demo"); t.putString("fish", "brochet"); t.putInt("size", 84); t.putInt("tier", 1); t.putInt("rarity", 1);
            rebirth.plus.client.FishScreen.open(t);
        });
        then(25, m -> {});
        snap("peche_mini_jeu");
        then(5, m -> m.setScreen(null));
        // deco nature + aquarium dans le monde
        then(10, m -> server(m, (srv, p) -> {
            ServerLevel l = srv.overworld();
            BlockPos b = at(new BlockPos(-40, 0, 20));
            for (int x = -4; x <= 8; x++) for (int z = -2; z <= 4; z++) l.setBlock(b.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            String[] ids = {"planter", "birdhouse", "feeder", "doghouse", "pet_basket", "adventure_lantern", "fish_basket"};
            for (int i = 0; i < ids.length; i++) {
                var blk = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("rebirthplus", ids[i]));
                var st2 = blk.defaultBlockState();
                if (st2.hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING)) st2 = st2.setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.SOUTH);
                l.setBlock(b.offset(-3 + i * 2, 0, 0), st2, 3);
            }
            BlockPos aq = b.offset(5, 0, 2);
            l.setBlock(aq, net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("rebirthplus", "aquarium")).defaultBlockState(), 3);
            if (l.getBlockEntity(aq) instanceof rebirth.plus.wild.WildBlocks.AquariumBE be) {
                be.fish.set(0, new ItemStack(rebirth.plus.RebirthPlus.FISH.get("clown").get()));
                be.fish.set(1, new ItemStack(rebirth.plus.RebirthPlus.FISH.get("koi").get()));
                be.fish.set(2, new ItemStack(rebirth.plus.RebirthPlus.FISH.get("lanterne").get()));
                be.setChanged(); l.sendBlockUpdated(aq, be.getBlockState(), be.getBlockState(), 3);
            }
        }));
        view(-37.5, y0 + 2.2, 27, 180, 20);
        then(40, m -> {});
        snap("deco_nature_aquarium");
        // radar : on se place pres de la balise n°1
        then(10, m -> server(m, (srv, p) -> {
            int[] bb = rebirth.plus.server.Explore.beacon(rebirth.plus.server.Logic.pd(p), 0);
            srv.overworld().getChunk((bb[0] + 20) >> 4, (bb[1] + 20) >> 4);
            int y = srv.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, bb[0] + 20, bb[1] + 20);
            p.teleportTo(srv.overworld(), bb[0] + 20.5, y + 1, bb[1] + 20.5, 135, 10);
        }));
        then(80, m -> phoneApp(m, "map"));
        then(60, m -> {});
        snap("telephone_carte_radar_balise");
        then(5, m -> m.setScreen(null));
        then(160, m -> {});
        snap("balise_colonne_lumiere");
        // onglet creatif REBIRTH+
        then(20, m -> {
            m.setScreen(new CreativeModeInventoryScreen(m.player, m.player.connection.enabledFeatures(), true));
            try {
                var meth = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", net.minecraft.world.item.CreativeModeTab.class);
                meth.setAccessible(true);
                meth.invoke(m.screen, rebirth.plus.RebirthPlus.TAB.get());
            } catch (Exception ex) { log("onglet : " + ex); }
        });
        then(20, m -> {});
        snap("onglet_creatif_rebirthplus");
        then(5, m -> m.setScreen(null));
    }

    private static void phoneApp(Minecraft m, String app) {
        openPhone(m, app);
    }

    private static void planBloc34(Minecraft mc) {
        // ---------------- bloc 3 : photo, rezo, paint, tableaux
        view(-1, y0 + 9, 13, 180, 30);
        then(10, m -> rebirth.plus.client.Photos.take(false, () -> {}));
        then(60, m -> {});
        view(6, y0 + 1.9, 7.2, 180, 22);
        then(10, m -> rebirth.plus.client.Photos.take(false, () -> {}));
        then(60, m -> {});
        then(10, m -> rebirth.plus.client.Photos.take(true, () -> {}));
        then(80, m -> {});
        then(10, m -> phoneApp(m, "photo"));
        then(60, m -> {});
        snap("telephone_photo_galerie");
        then(10, m -> {
            var ids = rebirth.plus.client.Photos.galleryIds();
            if (!ids.isEmpty() && m.screen != null) {
                try {
                    var f = m.screen.getClass().getDeclaredField("view");
                    f.setAccessible(true);
                    if (f.get(m.screen) instanceof rebirth.plus.client.apps.AppView v) v.photoView = ids.get(0);
                } catch (Exception ex) { log("photo : " + ex); }
            }
        });
        then(40, m -> {});
        snap("telephone_photo_apercu_tableau");
        then(10, m -> {
            var ids = rebirth.plus.client.Photos.galleryIds();
            net.minecraft.nbt.CompoundTag a = new net.minecraft.nbt.CompoundTag();
            a.putString("text", "Premi\u00e8re photo de la base, la fusion arrive bient\u00f4t !");
            a.putString("photo", ids.isEmpty() ? "" : ids.get(ids.size() - 1));
            rebirth.plus.client.ClientHooks.action("soc_post", a);
            net.minecraft.nbt.CompoundTag b = new net.minecraft.nbt.CompoundTag();
            b.putString("text", "Qui vient \u00e0 l'event de ce soir ? Je ram\u00e8ne les cellules.");
            b.putString("photo", "");
            rebirth.plus.client.ClientHooks.action("soc_post", b);
        });
        then(40, m -> phoneApp(m, "social"));
        then(60, m -> {});
        snap("telephone_rezo_fil");
        then(10, m -> openOs(m, true, null));
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("social", null, true); });
        then(60, m -> {});
        snap("pc_rezo_grand_ecran");
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("paint", null, true); });
        then(30, m -> { var o = os(m); if (o != null && o.shotView("paint") instanceof rebirth.plus.client.apps.AppView v) v.paintDemo(); });
        then(20, m -> {});
        snap("pc_paint");
        // tableaux accroches au mur (photo de la galerie)
        then(10, m -> {
            var probe = new rebirth.plus.entity.PhotoPainting(rebirth.plus.RebirthPlus.PAINTING_ENTITY.get(), m.level);
            paintOk = m.getEntityRenderDispatcher().getRenderer(probe) != null;
            log("rendu des tableaux present : " + paintOk);
        });
        then(10, m -> server(m, (srv, p) -> {
            if (!paintOk) { log("tableaux ignores (pas de rendu)"); return; }
            String ph = rebirth.plus.server.PhotoServer.lastPhoto(p.getStringUUID());
            if (ph == null) { log("pas de photo pour les tableaux"); return; }
            ServerLevel l = srv.overworld();
            BlockPos base = at(new BlockPos(-30, 0, 40));
            for (int x = -6; x <= 6; x++) for (int y = 0; y <= 5; y++) l.setBlock(base.offset(x, y, 0), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
            var e1 = new rebirth.plus.entity.PhotoPainting(l, base.offset(-2, 2, 1), Direction.SOUTH, ph, 4, 3);
            if (e1.survives()) l.addFreshEntity(e1); else log("tableau 4x3 impossible");
            var e2 = new rebirth.plus.entity.PhotoPainting(l, base.offset(3, 2, 1), Direction.SOUTH, ph, 2, 1);
            if (e2.survives()) l.addFreshEntity(e2); else log("tableau 2x1 impossible");
        }));
        then(5, m -> m.setScreen(null));
        view(-30, y0 + 2.6, 47, 180, 4);
        then(60, m -> {});
        snap("tableaux_au_mur");

        // ---------------- bloc 4 : bourse + telephone admin
        then(10, m -> server(m, (srv, p) -> {
            for (int i = 0; i < 40; i++) rebirth.plus.server.Bourse.step(false);
            rebirth.plus.server.Bourse.event("explo", true);
            rebirth.plus.server.Wallet.add(p, "explo", 120, null, false);
            rebirth.plus.server.Wallet.add(p, "nature", 45, null, false);
        }));
        then(40, m -> phoneApp(m, "bourse"));
        then(60, m -> {});
        snap("telephone_bourse");
        then(10, m -> openOs(m, true, null));
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("bourse", null, true); });
        then(60, m -> {});
        snap("pc_bourse_grand_ecran");
        then(10, m -> openOs(m, false, "bourse"));
        then(60, m -> {});
        snap("tablette_bourse");
        then(10, m -> { m.setScreen(null); rebirth.plus.client.ClientHooks.openAdminPhone(); });
        then(60, m -> {});
        snap("telephone_admin_accueil");
        for (String a : new String[]{"a_events", "a_players", "a_give", "a_bourse", "a_server", "a_log"}) {
            then(10, m -> {
                if (m.screen == null) rebirth.plus.client.ClientHooks.openAdminPhone();
                try {
                    var meth = m.screen.getClass().getDeclaredMethod("open", String.class);
                    meth.setAccessible(true);
                    meth.invoke(m.screen, a);
                } catch (Exception ex) { log("admin : " + ex); }
            });
            then(50, m -> {});
            snap("telephone_admin_" + a.substring(2));
        }
        then(5, m -> m.setScreen(null));
    }

    private static void fakePlus() {
        var cs = rebirth.plus.client.ClientState.class;
        net.minecraft.nbt.CompoundTag in = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.ListTag names = new net.minecraft.nbt.ListTag();
        for (String n : new String[]{"Alex", "Sam", "Léa"}) names.add(net.minecraft.nbt.StringTag.valueOf(n));
        in.put("names", names);
        net.minecraft.nbt.ListTag msgs = new net.minecraft.nbt.ListTag();
        String me = rebirth.plus.client.apps.AppView.myName();
        String[][] conv = {{"Alex", me, "T'es où ? On lance la fusion ce soir"}, {me, "Alex", "J'arrive, je finis mes câbles"},
                {"Alex", me, "Ok ! Ramène des cellules de fusion stp"}, {"Sam", me, "GG pour le record au Snake"}, {"Léa", me, "Event à 21 h sur l'île 3 !"}};
        long t = System.currentTimeMillis() - 600_000;
        for (String[] c : conv) {
            net.minecraft.nbt.CompoundTag m = new net.minecraft.nbt.CompoundTag();
            m.putString("f", c[0]); m.putString("t", c[1]); m.putString("x", c[2]); m.putLong("d", t += 60_000); m.putBoolean("r", !c[0].equals("Léa"));
            msgs.add(m);
        }
        in.put("msgs", msgs);
        rebirth.plus.client.ClientState.inbox = in;
        net.minecraft.nbt.CompoundTag bank = new net.minecraft.nbt.CompoundTag();
        bank.put("names", names.copy());
        bank.putLong("coins", 4200);
        net.minecraft.nbt.ListTag log = new net.minecraft.nbt.ListTag();
        for (String l : new String[]{"+120  Niveau 23", "-400  Achat : Coque néon", "+500  Event : course", "-50  Virement à Sam", "+75  Défi du jour"})
            log.add(net.minecraft.nbt.StringTag.valueOf(l));
        bank.put("log", log);
        rebirth.plus.client.ClientState.bank = bank;
    }

    private static void style(String dev, String wp, int acc, boolean light, List<String> widgets, String skin) {
        var st = rebirth.plus.client.ClientStyle.of(dev).copy();
        st.putString("wp", wp); st.putInt("acc", acc); st.putBoolean("light", light);
        st.put("widgets", rebirth.plus.client.apps.AppView.strList(widgets));
        st.putString("skin", skin);
        rebirth.plus.client.ClientStyle.save(dev, st);
    }

    private static rebirth.tech.client.os.OsScreen os(Minecraft m) {
        return m.screen instanceof rebirth.tech.client.os.OsScreen o ? o : null;
    }

    private static void planBloc2(Minecraft mc) {
        // telephone : accueil d'origine puis personnalise
        then(40, m -> openPhone(m, "home"));
        snap("telephone_accueil_origine");
        then(10, m -> openPhone(m, "style"));
        then(60, m -> {});
        snap("telephone_appli_personnaliser");
        then(10, m -> style("phone", "b:2", 0xEC4899, false, List.of("clock", "coins", "level", "daytime"), "skin_phone_neon"));
        then(40, m -> openPhone(m, "home"));
        snap("telephone_accueil_perso_coque_neon");
        then(10, m -> style("phone", "b:5", 0x3B82F6, true, List.of("clock", "msgs"), ""));
        then(10, m -> openPhone(m, "msgs"));
        then(40, m -> fakePlus());
        snap("telephone_mode_clair_messages");
        then(10, m -> style("phone", "b:0", 0x8B5CF6, false, List.of("clock"), "skin_phone_neon"));

        // tablette : accueil en mode clair + guide
        then(10, m -> style("tablet", "b:1", 0x10B981, true, List.of("clock", "tcoins", "coins", "level"), "skin_tablet_ocean"));
        then(40, m -> openOs(m, false, null));
        snap("tablette_accueil_mode_clair");
        then(10, m -> style("tablet", "b:3", 0x06B6D4, false, List.of("clock", "tcoins", "energy"), "skin_tablet_ocean"));
        then(40, m -> openOs(m, false, "guide"));
        snap("tablette_guide");

        // PC : bureau, fenetres multiples, applis du telephone en grand, guide, personnaliser
        then(10, m -> style("pc", "b:6", 0x22D3EE, false, List.of("clock", "tcoins", "energy", "machines", "coins"), "skin_pc_violet"));
        then(40, m -> openOs(m, true, null));
        snap("pc_bureau");
        then(10, m -> { var o = os(m); if (o != null) { o.shotOpen("usine", null, false); o.shotOpen("msgs", null, false); } });
        then(30, m -> { fakePlus(); var o = os(m); if (o != null && o.shotView("msgs") instanceof rebirth.plus.client.apps.AppView v) v.conv = "Alex"; });
        snap("pc_deux_fenetres_messages_grand_ecran");
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("map", null, true); });
        snap("pc_carte_grand_ecran");
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("guide", "m_crusher", true); });
        snap("pc_guide_fiche_broyeur");
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("guide", "m_fusion_controller", true); });
        snap("pc_guide_fiche_fusion");
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("guide", "monnaies", true); });
        snap("pc_guide_monnaies");
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("bank", null, true); });
        then(30, m -> fakePlus());
        snap("pc_banque_grand_ecran");
        then(10, m -> { var o = os(m); if (o != null) o.shotOpen("style", null, true); });
        then(40, m -> {});
        snap("pc_personnaliser");
        then(10, m -> style("pc", "b:8", 0xF43F5E, true, List.of("clock", "tcoins", "coins", "level"), "skin_pc_violet"));
        then(10, m -> openOs(m, true, null));
        then(10, m -> { var o = os(m); if (o != null) { o.shotOpen("boutique", null, false); o.shotOpen("profile", null, false); } });
        then(40, m -> {});
        snap("pc_mode_clair_fenetres");
        then(10, m -> style("pc", "b:6", 0x22D3EE, false, List.of("clock", "tcoins", "energy", "machines"), "skin_pc_violet"));
        then(5, m -> m.setScreen(null));
    }


    // ------------------------------------------------------------------ jeux simules pour les captures
    private static final String[] NAMES = {"Dev", "Alex", "Sam", "L\u00e9a"};

    private static void fakeConsole(String game, int n) {
        var r = net.minecraft.util.RandomSource.create(game.hashCode());
        var g = rebirth.tech.games.MultiGame.create(game, n, r);
        for (int i = 0; i < 400 && !g.over(); i++) {
            for (int p = 0; p < n; p++) {
                if (game.equals("racing")) g.input[p] = 1 | (r.nextInt(5) == 0 ? (r.nextBoolean() ? 4 : 8) : 0);
                else if (i % 7 == 0) g.input[p] = new int[]{1, 2, 4, 8, 1 | 16, 8 | 16}[r.nextInt(6)];
            }
            switch (game) {
                case "connect4" -> { if (i < 14) for (int p = 0; p < 2; p++) g.action(p, r.nextInt(7)); }
                case "tictactoe" -> { if (i < 3) for (int p = 0; p < 2; p++) g.action(p, r.nextInt(9)); }
                case "battleship" -> { if (i < 40) for (int p = 0; p < 2; p++) g.action(p, r.nextInt(64)); }
                default -> {}
            }
            g.tick();
            if (game.equals("tron") && i > 120) break;
            if (game.equals("pong") && i > 90) break;
            if (game.equals("bomber") && i > 160) break;
            if (game.equals("racing") && i > 140) break;
        }
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putString("game", game);
        t.putInt("status", 1);
        t.putInt("me", 0);
        net.minecraft.nbt.ListTag names = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < n; i++) names.add(net.minecraft.nbt.StringTag.valueOf(NAMES[i]));
        t.put("names", names);
        t.putLong("tv", at(TVM).asLong());
        net.minecraft.nbt.CompoundTag st = new net.minecraft.nbt.CompoundTag();
        g.write(st, 0);
        byte[] al = new byte[n];
        for (int i = 0; i < n; i++) al[i] = (byte) (g.alive[i] ? 1 : 0);
        st.putByteArray("al", al);
        st.putInt("win", -2);
        st.putInt("cd", 0);
        t.put("state", st);
        rebirth.tech.client.games.ClientConsole.STATES.put(at(CONSOLE), t);
        rebirth.tech.client.games.ClientConsole.TIME.put(at(CONSOLE), System.currentTimeMillis() + 600_000);
    }

    private static void soloStart(Minecraft m, String id) {
        if (!(m.screen instanceof rebirth.tech.client.os.OsScreen)) openOs(m, true, "jeux");
        try {
            var meth = rebirth.tech.client.os.OsScreen.class.getDeclaredMethod("startGame", String.class);
            meth.setAccessible(true);
            meth.invoke(m.screen, id);
        } catch (Exception ex) { log("jeu : " + ex); }
    }

    /** quelques touches au hasard pour que le jeu ne soit pas vide sur la capture */
    private static void soloPlay(Minecraft m) {
        try {
            var f = rebirth.tech.client.os.OsScreen.class.getDeclaredField("playing");
            f.setAccessible(true);
            var g = (rebirth.tech.client.games.SoloGame) f.get(m.screen);
            if (g == null) return;
            var r = new java.util.Random(g.id.hashCode());
            for (int i = 0; i < 160 && !g.over; i++) {
                int b = new int[]{1, 2, 4, 8, 16}[r.nextInt(5)];
                if (g.id.equals("mines") && i == 0) { g.click(70, 50, 0); g.click(30, 30, 1); g.click(120, 70, 0); }
                if (g.id.equals("flappy") && i % 9 == 0) g.press(16);
                else if (g.id.equals("runner") && i % 25 == 0) g.press(16);
                else if (i % 6 == 0 && !g.id.equals("flappy") && !g.id.equals("runner")) g.press(b);
                g.held = g.id.equals("shooter") || g.id.equals("breakout") ? 16 | (i / 20 % 2 == 0 ? 4 : 8) : 0;
                if (g.id.equals("breakout") && i == 1) g.press(16);
                g.step();
            }
        } catch (Exception ex) { log("jeu : " + ex); }
    }

    private static void openOs(Minecraft m, boolean pc, String app) {
        var sc = new rebirth.tech.client.os.OsScreen(pc);
        m.setScreen(sc);
        if (app == null) return;
        try {
            var meth = rebirth.tech.client.os.OsScreen.class.getDeclaredMethod("openApp", String.class);
            meth.setAccessible(true);
            meth.invoke(sc, app);
        } catch (Exception ex) { log("os : " + ex); }
    }

    private static void openPhone(Minecraft m, String app) {
        try {
            Class<?> ps = Class.forName("rebirth.plus.client.PhoneScreen");
            Object screen = ps.getConstructor().newInstance();
            m.setScreen((net.minecraft.client.gui.screens.Screen) screen);
            var open = ps.getDeclaredMethod("open", String.class);
            open.setAccessible(true);
            open.invoke(screen, app);
        } catch (Exception ex) { log("telephone : " + ex); }
    }

    // ------------------------------------------------------------------ construction de la scene
    private static void build(MinecraftServer srv, ServerPlayer p) {
        ServerLevel l = srv.overworld();
        l.setDayTime(6000);
        l.setWeatherParameters(20000, 0, false, false);
        l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, srv);
        l.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, srv);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();

        // chaine minerai x4 : generateur -> broyeur -> laveur -> fonderie -> tuyaux -> coffre
        MachineBE gen = put(l, p, at(GEN), MachineType.COMBUSTION, Direction.SOUTH);
        gen.inv.setStackInSlot(0, new ItemStack(Items.COAL_BLOCK, 64));
        MachineBE cr = put(l, p, at(CRUSH), MachineType.CRUSHER, Direction.SOUTH);
        cr.inv.setStackInSlot(0, new ItemStack(Items.IRON_ORE, 48));
        MachineBE wa = put(l, p, at(WASH), MachineType.WASHER, Direction.SOUTH);
        wa.tank = 6000;
        set(l, at(WASH).below(), Blocks.WATER);
        MachineBE fo = put(l, p, at(FOUND), MachineType.FOUNDRY, Direction.SOUTH);
        for (int x = -7; x <= -4; x++) set(l, at(new BlockPos(x, 1, 0)), Reg.CABLE.get());
        set(l, at(new BlockPos(-3, 0, 0)), Reg.ITEM_PIPE.get());
        set(l, at(new BlockPos(-2, 0, 0)), Reg.ITEM_PIPE.get());
        set(l, at(new BlockPos(-2, 1, 0)), Reg.ITEM_PIPE.get());
        set(l, at(new BlockPos(-1, 1, 0)), Reg.ITEM_PIPE.get());
        set(l, at(new BlockPos(0, 1, 0)), Blocks.CHEST);
        set(l, at(new BlockPos(0, 0, 0)), Blocks.IRON_BLOCK);

        // batterie + solaires + geothermie
        MachineBE bat = put(l, p, at(BAT), MachineType.BATTERY, Direction.SOUTH);
        bat.energy.set(640_000);
        set(l, at(new BlockPos(2, 0, 0)), Reg.REINFORCED_CABLE.get());
        put(l, p, at(SOLAR), MachineType.SOLAR, Direction.SOUTH);
        put(l, p, at(SOLAR.east()), MachineType.SOLAR, Direction.SOUTH);
        put(l, p, at(SOLAR.east(2)), MachineType.SOLAR_ADV, Direction.SOUTH);
        put(l, p, at(GEO), MachineType.GEOTHERMAL, Direction.SOUTH);
        set(l, at(GEO.below()), Blocks.LAVA);
        set(l, at(GEO.east()), Blocks.MAGMA_BLOCK);

        // tapis roulant
        for (int x = -7; x <= 0; x++) l.setBlock(at(new BlockPos(x, 0, 3)), Reg.CONVEYOR.get().defaultBlockState().setValue(ConveyorBlock.FACING, Direction.EAST), 3);
        set(l, at(new BlockPos(1, 0, 3)), Blocks.BARREL);
        for (int i = 0; i < 4; i++) {
            var it = new net.minecraft.world.entity.item.ItemEntity(l, at(new BlockPos(-7 + i * 2, 0, 3)).getX() + 0.5, y0 + 0.3, 3.5, new ItemStack(i % 2 == 0 ? Items.IRON_INGOT : Items.GOLD_INGOT, 8));
            it.setPickUpDelay(32767);
            l.addFreshEntity(it);
        }

        // station de recherche + terminal
        MachineBE rs = put(l, p, at(RESEARCH), MachineType.RESEARCH, Direction.SOUTH);
        rs.energy.set(25000);
        rs.inv.setStackInSlot(0, new ItemStack(Items.REDSTONE, 32));
        // v2.1 : bureau avec le PC + neons
        set(l, at(DESK), Blocks.SPRUCE_PLANKS);
        set(l, at(DESK.east()), Blocks.SPRUCE_PLANKS);
        l.setBlock(at(DESK.above()), Reg.COMPUTER.get().defaultBlockState().setValue(rebirth.tech.block.ComputerBlock.FACING, Direction.SOUTH), 3);
        for (int x = -13; x <= -10; x++) for (int y = 0; y < 3; y++)
            l.setBlock(at(new BlockPos(x, y, 20)), Reg.TV.get().defaultBlockState().setValue(rebirth.tech.block.TvBlock.FACING, Direction.SOUTH), 3);
        for (int x = -14; x <= -9; x++) for (int y = -1; y < 4; y++) set(l, at(new BlockPos(x, y, 19)), Blocks.SMOOTH_QUARTZ);
        l.setBlock(at(CONSOLE), Reg.CONSOLE.get().defaultBlockState().setValue(rebirth.tech.block.ConsoleBlock.FACING, Direction.SOUTH), 3);
        if (l.getBlockEntity(at(CONSOLE)) instanceof rebirth.tech.be.ConsoleBE cb) cb.cart = rebirth.tech.item.CartridgeItem.of("tron");
        int ni = 0;
        for (var nb : Reg.NEON.values()) { set(l, at(new BlockPos(7 + ni, 0, 4)), nb.get()); set(l, at(new BlockPos(7 + ni, 1, 4)), nb.get()); ni++; }

        // reacteur a fusion 5x5x5
        BlockPos c = at(FUSION).north(2);
        for (int dx = -2; dx <= 2; dx++) for (int dy = -2; dy <= 2; dy++) for (int dz = -2; dz <= 2; dz++) {
            int k = (Math.abs(dx) == 2 ? 1 : 0) + (Math.abs(dy) == 2 ? 1 : 0) + (Math.abs(dz) == 2 ? 1 : 0);
            BlockPos q = c.offset(dx, dy, dz);
            if (k >= 2) set(l, q, Reg.FUSION_CASING.get());
            else if (k == 1) set(l, q, Reg.FUSION_GLASS.get());
            else set(l, q, dx == 0 && dy == 0 && dz == 0 ? Reg.FUSION_CORE.get() : Blocks.AIR);
        }
        MachineBE fu = put(l, p, at(FUSION), MachineType.FUSION, Direction.SOUTH);
        fu.inv.setStackInSlot(0, new ItemStack(Reg.FUSION_CELL.get(), 16));
        set(l, at(FUSION).south(), Reg.REINFORCED_CABLE.get());

        // assembleur 3x3x3
        BlockPos ac = at(ASSEMBLER).north();
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++)
            set(l, ac.offset(dx, dy, dz), dx == 0 && dy == 0 && dz == 0 ? Reg.MACHINE_FRAME.get() : Reg.ASSEMBLER_CASING.get());
        MachineBE as = put(l, p, at(ASSEMBLER), MachineType.ASSEMBLER, Direction.SOUTH);
        as.energy.set(180_000);
        as.inv.setStackInSlot(0, new ItemStack(Reg.ADVANCED_CIRCUIT.get(), 4));
        as.inv.setStackInSlot(1, new ItemStack(Items.DIAMOND, 6));
        as.inv.setStackInSlot(2, new ItemStack(Items.ENDER_PEARL, 3));
        as.inv.setStackInSlot(3, new ItemStack(Items.REDSTONE, 24));
        as.inv.setStackInSlot(6, new ItemStack(Reg.ELITE_CIRCUIT.get(), 1));

        // foreuse (loin, elle creuse)
        MachineBE qu = put(l, p, at(QUARRY), MachineType.QUARRY, Direction.SOUTH);
        qu.energy.set(90_000);

        // ferme
        MachineBE fa = put(l, p, at(FARM), MachineType.FARM, Direction.SOUTH);
        fa.energy.set(28_000);
        fa.inv.setStackInSlot(0, new ItemStack(Items.BONE_MEAL, 40));
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            if (dx == 0 && dz == 0) continue;
            BlockPos q = at(FARM).offset(dx, 0, dz);
            if (dx == 0 && dz == 2) { set(l, q.below(), Blocks.WATER); continue; }
            set(l, q.below(), Blocks.FARMLAND);
            Block crop = (dx + 4) % 3 == 0 ? Blocks.CARROTS : (dx + 4) % 3 == 1 ? Blocks.WHEAT : Blocks.POTATOES;
            l.setBlock(q, ((CropBlock) crop).getStateForAge(2 + Math.floorMod(dx * 7 + dz * 3, 6)), 3);
        }
        set(l, at(FARM).above(), Reg.CABLE.get());
        // ---------------- v2
        MachineBE mg = put(l, p, at(MAGMA), MachineType.MAGMA, Direction.SOUTH);
        mg.inv.setStackInSlot(0, new ItemStack(Items.MAGMA_BLOCK, 64));
        MachineBE te = put(l, p, at(TESLA), MachineType.TESLA, Direction.SOUTH);
        te.energy.set(420_000);
        MachineBE ch = put(l, p, at(CHARGER), MachineType.CHARGER, Direction.SOUTH);
        ch.energy.set(150_000);
        ch.inv.setStackInSlot(0, new ItemStack(Reg.CHAINSAW.get()));
        ch.inv.setStackInSlot(1, new ItemStack(Reg.ELECTRIC_DRILL.get()));
        put(l, p, at(TERMINAL), MachineType.TERMINAL, Direction.SOUTH);
        set(l, at(TERMINAL.north()), Reg.ITEM_PIPE.get());
        set(l, at(TERMINAL.north(2)), Reg.ITEM_PIPE.get());
        set(l, at(TERMINAL.north(2).east()), Blocks.CHEST);
        set(l, at(TERMINAL.north(2).west()), Blocks.CHEST);
        if (l.getBlockEntity(at(TERMINAL.north(2).east())) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c1) {
            net.minecraft.world.item.Item[] its = {Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.REDSTONE, Items.COAL, Items.OAK_LOG, Items.COBBLESTONE,
                    Items.EMERALD, Items.LAPIS_LAZULI, Items.COPPER_INGOT, Items.QUARTZ, Items.GLOWSTONE_DUST, Items.ENDER_PEARL, Items.BLAZE_ROD, Items.SLIME_BALL};
            for (int i = 0; i < its.length; i++) c1.setItem(i, new ItemStack(its[i], 10 + i * 4));
        }
        if (l.getBlockEntity(at(TERMINAL.north(2).west())) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c2) {
            for (int i = 0; i < 20; i++) c2.setItem(i, new ItemStack(i % 2 == 0 ? Items.COBBLESTONE : Items.DIRT, 64));
            c2.setItem(21, new ItemStack(Reg.CIRCUIT.get(), 32)); c2.setItem(22, new ItemStack(Reg.MOTOR.get(), 12));
        }
        MachineBE rc = put(l, p, at(RECYC), MachineType.RECYCLER, Direction.SOUTH);
        rc.energy.set(50_000);
        rc.inv.setStackInSlot(0, new ItemStack(Items.PISTON, 16));
        MachineBE mf = put(l, p, at(MOBF), MachineType.MOB_FARM, Direction.SOUTH);
        mf.energy.set(90_000);
        ItemStack soul = new ItemStack(Reg.SOUL_CRYSTAL.get());
        soul.getOrCreateTag().putString("entity", "minecraft:zombie");
        mf.inv.setStackInSlot(0, soul);
        cr.upgrades.setStackInSlot(0, new ItemStack(Reg.SPEED_MODULE.get(), 4));
        cr.upgrades.setStackInSlot(1, new ItemStack(Reg.YIELD_MODULE.get(), 2));
        cr.upgrades.setStackInSlot(2, new ItemStack(Reg.EFFICIENCY_MODULE.get(), 3));
        MachineBE p1 = put(l, p, at(PAD1), MachineType.TELEPORTER, Direction.SOUTH);
        MachineBE p2 = put(l, p, at(PAD2), MachineType.TELEPORTER, Direction.SOUTH);
        p1.energy.set(200_000); p2.energy.set(200_000);
        p1.link(l.dimension().location().toString(), at(PAD2));
        p2.link(l.dimension().location().toString(), at(PAD1));
        // reacteur a antimatiere 7x7x7
        BlockPos ac2 = at(ANTI).north(3);
        for (int dx = -3; dx <= 3; dx++) for (int dy = -3; dy <= 3; dy++) for (int dz = -3; dz <= 3; dz++) {
            int k = (Math.abs(dx) == 3 ? 1 : 0) + (Math.abs(dy) == 3 ? 1 : 0) + (Math.abs(dz) == 3 ? 1 : 0);
            BlockPos q = ac2.offset(dx, dy, dz);
            if (k >= 2) set(l, q, Reg.ANTIMATTER_CASING.get());
            else if (k == 1) set(l, q, (dx + dy + dz) % 2 == 0 ? Reg.ANTIMATTER_GLASS.get() : Reg.ANTIMATTER_GLASS.get());
            else set(l, q, dx == 0 && dy == 0 && dz == 0 ? Reg.ANTIMATTER_CORE.get() : Blocks.AIR);
        }
        MachineBE an = put(l, p, at(ANTI), MachineType.ANTIMATTER, Direction.SOUTH);
        an.inv.setStackInSlot(0, new ItemStack(Reg.ANTIMATTER_CELL.get(), 8));
        ItemStack drill = new ItemStack(Reg.ELECTRIC_DRILL.get());
        rebirth.tech.item.Powered.set(drill, 450_000);
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, drill);
        log("scene construite");
    }

    // ------------------------------------------------------------------ table de craft remplie
    private static void craft(MinecraftServer srv, ServerPlayer p, String id) {
        var opt = srv.getRecipeManager().byKey(RebirthTech.rl(id));
        if (opt.isEmpty()) { log("recette absente " + id); return; }
        var recipe = opt.get();
        BlockPos table = at(new BlockPos(-2, 0, 8));
        srv.overworld().setBlock(table, Blocks.CRAFTING_TABLE.defaultBlockState(), 3);
        p.teleportTo(srv.overworld(), table.getX() + 0.5, table.getY() + 1, table.getZ() + 2.5, 180, 30);
        p.openMenu(new SimpleMenuProvider((cid, inv, pl) -> new CraftingMenu(cid, inv, ContainerLevelAccess.create(p.level(), table)),
                Component.literal("Recette : ").append(recipe.getResultItem(srv.registryAccess()).getHoverName())));
        if (!(p.containerMenu instanceof CraftingMenu cm)) return;
        var ings = recipe.getIngredients();
        int w = recipe instanceof ShapedRecipe s ? s.getWidth() : 3, h = recipe instanceof ShapedRecipe s2 ? s2.getHeight() : 3;
        int ox = (3 - w) / 2, oy = (3 - h) / 2;
        for (int i = 0; i < ings.size(); i++) {
            Ingredient in = ings.get(i);
            if (in.isEmpty() || in.getItems().length == 0) continue;
            int gx, gy;
            if (recipe instanceof ShapelessRecipe) { gx = i % 3; gy = i / 3; }
            else { gx = ox + i % w; gy = oy + i / w; }
            cm.getSlot(1 + gx + gy * 3).set(in.getItems()[0].copyWithCount(1));
        }
        cm.slotsChanged(cm.getSlot(1).container);
        cm.broadcastChanges();
    }
}

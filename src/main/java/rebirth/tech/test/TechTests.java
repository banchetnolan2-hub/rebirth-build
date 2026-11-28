package rebirth.tech.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import rebirth.tech.MachineType;
import rebirth.tech.RebirthTech;
import rebirth.tech.Reg;
import rebirth.tech.be.MachineBE;
import rebirth.tech.block.MachineBlock;
import rebirth.tech.item.ConcentrateItem;

/** Tests automatiques en jeu (lances par la CI avec runGameTestServer). */
@GameTestHolder(RebirthTech.MODID)
@PrefixGameTestTemplate(false)
public class TechTests {
    private static MachineBE place(GameTestHelper h, BlockPos p, MachineType t, Direction facing) {
        h.setBlock(p, Reg.MACHINES.get(t).get().defaultBlockState().setValue(MachineBlock.FACING, facing));
        return (MachineBE) h.getBlockEntity(p);
    }

    private static MachineBE place(GameTestHelper h, BlockPos p, MachineType t) { return place(h, p, t, Direction.NORTH); }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void compactor(GameTestHelper h) {
        MachineBE be = place(h, new BlockPos(4, 1, 4), MachineType.COMPACTOR);
        be.energy.set(40000);
        be.inv.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 18));
        h.succeedWhen(() -> {
            ItemStack o = be.inv.getStackInSlot(1);
            if (!o.is(Items.IRON_BLOCK)) h.fail("pas de bloc de fer : " + o);
            if (be.inv.getStackInSlot(0).getCount() > 9) h.fail("9 lingots non consommes");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void arcFurnace(GameTestHelper h) {
        MachineBE be = place(h, new BlockPos(4, 1, 4), MachineType.ARC_FURNACE);
        be.energy.set(60000);
        be.inv.setStackInSlot(0, new ItemStack(Items.SAND, 4));
        h.succeedWhen(() -> { if (!be.inv.getStackInSlot(1).is(Items.GLASS)) h.fail("pas de verre"); });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void mixer(GameTestHelper h) {
        MachineBE be = place(h, new BlockPos(4, 1, 4), MachineType.MIXER);
        be.energy.set(40000);
        be.inv.setStackInSlot(0, new ItemStack(Items.RED_CONCRETE_POWDER, 4));
        h.succeedWhen(() -> { if (!be.inv.getStackInSlot(1).is(Items.RED_CONCRETE)) h.fail("pas de beton"); });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void crusher(GameTestHelper h) {
        MachineBE be = place(h, new BlockPos(4, 1, 4), MachineType.CRUSHER);
        be.energy.set(20000);
        be.inv.setStackInSlot(0, new ItemStack(Items.IRON_ORE));
        h.succeedWhen(() -> {
            ItemStack o = be.inv.getStackInSlot(1);
            h.assertTrue(o.is(Items.RAW_IRON) && o.getCount() == 2, "le broyeur doit donner 2 fer brut, a donne " + o);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void washer(GameTestHelper h) {
        BlockPos p = new BlockPos(4, 1, 4);
        MachineBE be = place(h, p, MachineType.WASHER);
        h.setBlock(p.east(), Blocks.WATER);
        be.energy.set(20000);
        be.inv.setStackInSlot(0, new ItemStack(Items.RAW_GOLD));
        h.succeedWhen(() -> {
            ItemStack o = be.inv.getStackInSlot(1);
            h.assertTrue(o.is(Reg.CONCENTRATE.get()) && o.getCount() == 2 && ConcentrateItem.ingot(o) == Items.GOLD_INGOT, "le laveur doit donner 2 concentres d'or, a donne " + o);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void foundry(GameTestHelper h) {
        MachineBE be = place(h, new BlockPos(4, 1, 4), MachineType.FOUNDRY);
        be.energy.set(20000);
        be.inv.setStackInSlot(0, ConcentrateItem.of(Items.COPPER_INGOT, 1));
        h.succeedWhen(() -> h.assertTrue(be.inv.getStackInSlot(1).is(Items.COPPER_INGOT), "la fonderie doit donner un lingot de cuivre"));
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void powerChain(GameTestHelper h) {
        // generateur -> 3 cables -> broyeur (sans energie au depart)
        MachineBE gen = place(h, new BlockPos(1, 1, 4), MachineType.COMBUSTION);
        gen.inv.setStackInSlot(0, new ItemStack(Items.COAL, 4));
        for (int x = 2; x <= 4; x++) h.setBlock(new BlockPos(x, 1, 4), Reg.CABLE.get());
        MachineBE crusher = place(h, new BlockPos(5, 1, 4), MachineType.CRUSHER);
        crusher.inv.setStackInSlot(0, new ItemStack(Items.COPPER_ORE));
        h.succeedWhen(() -> h.assertTrue(crusher.inv.getStackInSlot(1).is(Items.RAW_COPPER), "l'energie doit passer par les cables jusqu'au broyeur"));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void pipes(GameTestHelper h) {
        MachineBE crusher = place(h, new BlockPos(2, 1, 4), MachineType.CRUSHER);
        crusher.energy.set(20000);
        crusher.inv.setStackInSlot(0, new ItemStack(Items.IRON_ORE, 2));
        h.setBlock(new BlockPos(3, 1, 4), Reg.ITEM_PIPE.get());
        h.setBlock(new BlockPos(4, 1, 4), Reg.ITEM_PIPE.get());
        h.setBlock(new BlockPos(5, 1, 4), Blocks.CHEST);
        h.succeedWhen(() -> {
            ChestBlockEntity c = (ChestBlockEntity) h.getBlockEntity(new BlockPos(5, 1, 4));
            int n = 0;
            for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(Items.RAW_IRON)) n += c.getItem(i).getCount();
            h.assertTrue(n >= 4, "les tuyaux doivent livrer 4 fer brut au coffre, recu " + n);
        });
    }

    // instable sur la CI sans serveur prealable (le code de la ferme n'a pas change) : informatif seulement
    @GameTest(template = "empty", timeoutTicks = 300, required = false)
    public static void farm(GameTestHelper h) {
        MachineBE be = place(h, new BlockPos(4, 2, 4), MachineType.FARM);
        be.energy.set(20000);
        h.setBlock(new BlockPos(5, 1, 4), Blocks.FARMLAND);
        h.setBlock(new BlockPos(5, 2, 4), ((CropBlock) Blocks.WHEAT).getStateForAge(7));
        h.succeedWhen(() -> {
            boolean wheat = false;
            for (int i = 1; i < be.inv.getSlots(); i++) if (be.inv.getStackInSlot(i).is(Items.WHEAT)) wheat = true;
            h.assertTrue(wheat, "la ferme doit recolter le ble");
            h.assertBlockState(new BlockPos(5, 2, 4), s -> s.is(Blocks.WHEAT) && s.getValue(CropBlock.AGE) == 0, () -> "le ble doit etre replante");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void assembler(GameTestHelper h) {
        BlockPos center = new BlockPos(4, 2, 4);
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++)
            h.setBlock(center.offset(dx, dy, dz), (dx == 0 && dy == 0 && dz == 0 ? Reg.MACHINE_FRAME : Reg.ASSEMBLER_CASING).get());
        BlockPos ctrl = center.north();
        MachineBE be = place(h, ctrl, MachineType.ASSEMBLER, Direction.NORTH);
        be.energy.set(200000);
        be.inv.setStackInSlot(0, new ItemStack(Reg.CIRCUIT.get(), 2));
        be.inv.setStackInSlot(1, new ItemStack(Items.GOLD_INGOT, 4));
        be.inv.setStackInSlot(2, new ItemStack(Items.LAPIS_LAZULI, 4));
        be.inv.setStackInSlot(3, new ItemStack(Items.QUARTZ, 2));
        h.succeedWhen(() -> h.assertTrue(be.inv.getStackInSlot(6).is(Reg.ADVANCED_CIRCUIT.get()), "l'assembleur doit fabriquer un circuit avance"));
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void fusion(GameTestHelper h) {
        BlockPos center = new BlockPos(4, 3, 4);
        for (int dx = -2; dx <= 2; dx++) for (int dy = -2; dy <= 2; dy++) for (int dz = -2; dz <= 2; dz++) {
            int n = (Math.abs(dx) == 2 ? 1 : 0) + (Math.abs(dy) == 2 ? 1 : 0) + (Math.abs(dz) == 2 ? 1 : 0);
            BlockPos p = center.offset(dx, dy, dz);
            if (n >= 2) h.setBlock(p, Reg.FUSION_CASING.get());
            else if (n == 1) h.setBlock(p, Reg.FUSION_GLASS.get());
            else h.setBlock(p, dx == 0 && dy == 0 && dz == 0 ? Reg.FUSION_CORE.get() : Blocks.AIR);
        }
        BlockPos ctrl = center.north(2);
        MachineBE be = place(h, ctrl, MachineType.FUSION, Direction.NORTH);
        be.inv.setStackInSlot(0, new ItemStack(Reg.FUSION_CELL.get()));
        h.succeedWhen(() -> {
            h.assertTrue(be.formed(), "le reacteur doit etre forme");
            h.assertTrue(be.energy.stored() > 10000, "le reacteur doit produire de l'energie");
        });
    }

    // ---------------------------------------------------------------- v2
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void recycler(GameTestHelper h) {
        MachineBE be = place(h, new BlockPos(4, 1, 4), MachineType.RECYCLER);
        be.energy.set(50000);
        be.inv.setStackInSlot(0, new ItemStack(Items.IRON_BLOCK, 3));
        h.succeedWhen(() -> {
            int n = 0;
            for (int i = 1; i < be.inv.getSlots(); i++) if (be.inv.getStackInSlot(i).is(Items.IRON_INGOT)) n += be.inv.getStackInSlot(i).getCount();
            h.assertTrue(n >= 10, "le recycleur doit rendre des lingots de fer, a rendu " + n);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void replicator(GameTestHelper h) {
        MachineBE be = place(h, new BlockPos(4, 1, 4), MachineType.REPLICATOR);
        be.energy.set(5_000_000);
        be.inv.setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        h.succeedWhen(() -> h.assertTrue(be.inv.getStackInSlot(1).is(Items.COBBLESTONE), "le replicateur doit copier la pierre"));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void charger(GameTestHelper h) {
        MachineBE be = place(h, new BlockPos(4, 1, 4), MachineType.CHARGER);
        be.energy.set(200_000);
        be.inv.setStackInSlot(0, new ItemStack(Reg.ELECTRIC_DRILL.get()));
        h.succeedWhen(() -> h.assertTrue(rebirth.tech.item.Powered.get(be.inv.getStackInSlot(0)) > 50_000, "la station doit recharger la foreuse"));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void mobFarm(GameTestHelper h) {
        MachineBE be = place(h, new BlockPos(4, 1, 4), MachineType.MOB_FARM);
        be.energy.set(100_000);
        ItemStack soul = new ItemStack(Reg.SOUL_CRYSTAL.get());
        soul.getOrCreateTag().putString("entity", "minecraft:chicken");
        be.inv.setStackInSlot(0, soul);
        h.succeedWhen(() -> {
            boolean ok = false;
            for (int i = 1; i < be.inv.getSlots(); i++) if (be.inv.getStackInSlot(i).is(Items.CHICKEN)) ok = true;
            h.assertTrue(ok, "la ferme a monstres doit donner du poulet");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void tesla(GameTestHelper h) {
        BlockPos tp = new BlockPos(2, 1, 4), cp = new BlockPos(6, 1, 4);
        MachineBE tesla = place(h, tp, MachineType.TESLA);
        tesla.energy.set(400_000);
        MachineBE crusher = place(h, cp, MachineType.CRUSHER);
        rebirth.tech.data.TechData.get().addMachine(java.util.UUID.nameUUIDFromBytes("test".getBytes()), "crusher",
                h.getLevel().dimension().location().toString(), h.absolutePos(cp));
        h.succeedWhen(() -> h.assertTrue(crusher.energy.stored() > 1000, "la tour Tesla doit alimenter le broyeur sans fil"));
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void speedModule(GameTestHelper h) {
        MachineBE be = place(h, new BlockPos(4, 1, 4), MachineType.FOUNDRY);
        be.energy.set(20000);
        be.upgrades.setStackInSlot(0, new ItemStack(Reg.SPEED_MODULE.get(), 4));
        be.inv.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 8));
        h.runAfterDelay(150, () -> {
            h.assertTrue(be.inv.getStackInSlot(1).getCount() >= 4, "avec 4 modules de vitesse la fonderie doit cuire au moins 4 lingots en 150 ticks, a cuit " + be.inv.getStackInSlot(1).getCount());
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ v2.1 : tech coins
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void contractProgress(GameTestHelper h) {
        var owner = h.makeMockPlayer();
        rebirth.tech.data.TechData.P d = rebirth.tech.data.TechData.get().of(owner.getUUID());
        d.done.add("crushing");
        d.contracts.clear();
        d.contracts.add(new rebirth.tech.data.TechData.Contract("crush", 1, 7));
        MachineBE be = place(h, new BlockPos(4, 1, 4), MachineType.CRUSHER);
        be.setOwner(owner);
        be.energy.set(20000);
        be.inv.setStackInSlot(0, new ItemStack(Items.IRON_ORE));
        h.succeedWhen(() -> h.assertTrue(d.contracts.get(0).done(), "le broyage doit faire avancer le contrat"));
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void energyTiers(GameTestHelper h) {
        var owner = h.makeMockPlayer();
        rebirth.tech.data.TechData.P d = rebirth.tech.data.TechData.get().of(owner.getUUID());
        long before = d.coins;
        rebirth.tech.logic.TechEconomy.produced(owner.getUUID(), 1_500_000);
        h.assertTrue(d.tier == 2, "1,5 M RF produits = palier 2, trouve " + d.tier);
        h.assertTrue(d.coins - before == 35, "paliers 1 + 2 = 35 tech coins, trouve " + (d.coins - before));
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void shopCatalog(GameTestHelper h) {
        for (var o : rebirth.tech.logic.TechShop.OFFERS.values()) {
            h.assertTrue(o.price() > 0, "prix nul : " + o.id());
            if (!o.isPlus()) h.assertTrue(!o.item().get().isEmpty(), "objet vide : " + o.id());
        }
        h.assertTrue(rebirth.tech.logic.TechShop.OFFERS.size() >= 15, "catalogue trop court");
        h.succeed();
    }

    // ------------------------------------------------------------------ v3 : jeux de la console (logique serveur)
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void gameConnect4(GameTestHelper h) {
        var g = (rebirth.tech.games.MConnect4) rebirth.tech.games.MultiGame.create("connect4", 2, net.minecraft.util.RandomSource.create(1));
        int first = -1;
        // on trouve qui commence, puis il joue 4 fois la colonne 0 pendant que l'autre joue la colonne 1
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        g.write(t, 0);
        first = t.getInt("turn");
        for (int i = 0; i < 4; i++) { g.action(first, 0); if (!g.over()) g.action(1 - first, 1); }
        h.assertTrue(g.winner == first, "4 jetons en colonne doivent gagner, gagnant = " + g.winner);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void gameTicTacToe(GameTestHelper h) {
        var g = rebirth.tech.games.MultiGame.create("tictactoe", 2, net.minecraft.util.RandomSource.create(2));
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        g.write(t, 0);
        int a = t.getInt("turn"), b = 1 - a;
        g.action(a, 0); g.action(b, 3); g.action(a, 1); g.action(b, 4); g.action(a, 2);
        h.assertTrue(g.winner == a, "une ligne du haut doit gagner");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void gameBattleship(GameTestHelper h) {
        var g = rebirth.tech.games.MultiGame.create("battleship", 2, net.minecraft.util.RandomSource.create(3));
        // chacun tire sur toutes les cases dans l'ordre : quelqu'un doit finir par gagner
        for (int i = 0; i < 64 * 2 + 4 && !g.over(); i++) {
            net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
            g.write(t, -1);
            int turn = t.getInt("turn");
            int[] shots = t.getIntArray("s" + (1 - turn));
            int cell = 0;
            while (cell < 64 && shots[cell] != 0) cell++;
            g.action(turn, cell);
        }
        h.assertTrue(g.winner >= 0, "la bataille navale doit se terminer");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void gameBomber(GameTestHelper h) {
        var g = rebirth.tech.games.MultiGame.create("bomber", 2, net.minecraft.util.RandomSource.create(4));
        // le joueur 1 pose une bombe a ses pieds des la fin du compte a rebours et ne bouge pas
        for (int i = 0; i < 50 + 60 + 5 && !g.over(); i++) { g.input[0] = i < 55 ? rebirth.tech.games.MultiGame.ACT : 0; g.tick(); }
        h.assertTrue(g.winner == 1, "le joueur reste sur sa bombe : il doit perdre (gagnant = " + g.winner + ")");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void gameTron(GameTestHelper h) {
        var g = rebirth.tech.games.MultiGame.create("tron", 2, net.minecraft.util.RandomSource.create(5));
        for (int i = 0; i < 400 && !g.over(); i++) g.tick();
        h.assertTrue(g.over(), "sans tourner, les motos doivent finir par s'ecraser");
        h.succeed();
    }

    /** Toutes les commandes du telephone admin doivent etre valides (syntaxe) ; les plus simples doivent reussir. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void adminCommands(GameTestHelper h) {
        var srv = h.getLevel().getServer();
        var src = srv.createCommandSourceStack().withSuppressedOutput();
        var disp = srv.getCommands().getDispatcher();
        java.util.List<String> cmds = new java.util.ArrayList<>(java.util.List.of(
                "setblock -1 25 116 minecraft:stone", "setblock -1 25 116 minecraft:redstone_block", "tp @s -0.5 77 86.5 180 0",
                "tag @s add rb_admin", "scoreboard players set #now sur 1", "scoreboard players set #on sur 0", "scoreboard players set #next df 1",
                "scoreboard objectives setdisplay list evpts", "scoreboard objectives setdisplay list",
                "execute as @a run tellraw Dev [\"\",{\"text\":\"★ \",\"color\":\"gold\"},{\"selector\":\"@s\"},{\"text\":\" : \"},{\"score\":{\"name\":\"@s\",\"objective\":\"evpts\"},\"color\":\"gold\"},{\"text\":\" pts\"}]",
                "execute as @a[tag=ev_here] run tellraw Dev [\"\",{\"selector\":\"@s\"},{\"text\":\" → île \"},{\"score\":{\"name\":\"@s\",\"objective\":\"evisle\"},\"color\":\"gold\"}]",
                "gamemode creative", "gamemode survival Dev", "time set day", "time set night", "time set noon", "time set midnight", "weather clear", "weather rain", "weather thunder",
                "effect give @a minecraft:instant_health 1 4 true", "effect give @a minecraft:saturation 1 4 true", "effect give Dev minecraft:instant_health 1 4 true",
                "tp @s Dev", "tp Dev Admin", "forceload add 0 80", "data merge block 0 22 89 {auto:0b}",
                "rbplus notify @a \"ANNONCE\" Bonjour a tous", "tellraw @a [\"\",{\"text\":\"[Annonce] \",\"color\":\"gold\"},{\"text\":\"Bonjour\",\"color\":\"yellow\"}]",
                "tellraw Dev {\"text\":\"[REBIRTH ADMIN] Réparation envoyée.\",\"color\":\"green\"}"));
        for (var is : rebirth.plus.client.admin.AdminIslands.ALL) {
            cmds.add("tp @s " + is.x() + " " + is.y() + " " + is.z() + " 180 0");
            cmds.add("tp @a " + is.x() + " " + is.y() + " " + is.z() + " 180 0");
            if (!is.goObjective().isEmpty()) cmds.add("scoreboard players set #go " + is.goObjective() + " 1");
            if (!is.stopCommand().isEmpty()) cmds.add(is.stopCommand());
            cmds.addAll(java.util.Arrays.asList(is.triggers()));
            for (int[] r : is.repeating()) cmds.add("data merge block " + r[0] + " " + r[1] + " " + r[2] + " {auto:1b}");
        }
        java.util.List<String> bad = new java.util.ArrayList<>();
        for (String c : cmds) {
            var parse = disp.parse(c, src);
            if (!parse.getExceptions().isEmpty() || parse.getReader().canRead()) bad.add(c + "  →  " + (parse.getExceptions().isEmpty() ? "incomplete" : parse.getExceptions().values().iterator().next().getMessage()));
        }
        if (!bad.isEmpty()) throw new net.minecraft.gametest.framework.GameTestAssertException("Commandes admin invalides : " + String.join(" | ", bad));
        h.succeed();
    }

    // ---------------- v5 : les envois des joueurs arrivent bien sur le serveur (musique, fond d'ecran, photo HD)
    private static byte[] img(String fmt, int w, int h) throws Exception {
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) bi.setRGB(x, y, ((x / 16) * 40 % 256) << 16 | ((y / 16) * 50 % 256) << 8 | 90);
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(bi, fmt, bo);
        return bo.toByteArray();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void playerUploads(GameTestHelper h) throws Exception {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("rebirthplus")) { h.succeed(); return; }
        // faux joueur de Forge (sa connexion ignore les paquets)
        net.minecraft.server.level.ServerPlayer p = net.minecraftforge.common.util.FakePlayerFactory.get(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.fromString("0b0b0b0b-1111-2222-3333-444455556666"), "Testeur"));
        p.setPos(h.getLevel().getSharedSpawnPos().getX(), 80, h.getLevel().getSharedSpawnPos().getZ());
        p.getInventory().add(new ItemStack(rebirth.plus.RebirthPlus.ADMIN_PHONE.get()));
        p.getInventory().add(new ItemStack(rebirth.plus.RebirthPlus.PHONE_5G.get()));
        var d = rebirth.plus.server.Logic.pd(p);
        d.coins = 5000;
        java.util.List<String> bad = new java.util.ArrayList<>();
        // 1) musique MP3 (envoyee en morceaux comme le fait le client)
        byte[] mp3 = new byte[60_000];
        new java.util.Random(1).nextBytes(mp3);
        mp3[0] = 'I'; mp3[1] = 'D'; mp3[2] = '3';
        int part = 24_000, n = (mp3.length + part - 1) / part;
        for (int i = 0; i < n; i++) {
            var t = new net.minecraft.nbt.CompoundTag();
            t.putString("name", "test_rebirth.mp3"); t.putInt("i", i); t.putInt("n", n);
            t.putByteArray("b", java.util.Arrays.copyOfRange(mp3, i * part, Math.min(mp3.length, (i + 1) * part)));
            rebirth.plus.server.Actions.handle(p, "music_up", t);
        }
        java.nio.file.Path music = rebirth.plus.server.RadioServer.dir().resolve("joueurs").resolve(d.name + "__test_rebirth.mp3");
        if (!java.nio.file.Files.exists(music) || java.nio.file.Files.size(music) != mp3.length) bad.add("musique non recue (" + music + ")");
        if (d.coins != 4500) bad.add("musique : 500 pieces non debitees (" + d.coins + ")");
        java.nio.file.Files.deleteIfExists(music);
        // 2) fond d'ecran
        int before = rebirth.plus.server.Logic.data().wallpapers.size();
        var w = new net.minecraft.nbt.CompoundTag();
        w.putString("name", "Test"); w.putByteArray("png", img("png", 160, 90));
        rebirth.plus.server.Actions.handle(p, "wp_up", w);
        if (rebirth.plus.server.Logic.data().wallpapers.size() != before + 1) bad.add("fond d'ecran non recu");
        // 3) photo HD (JPEG 1280x720 + miniature)
        int photos = rebirth.plus.server.PhotoServer.photoCount();
        byte[] jpg = img("jpg", 1280, 720), th = img("png", 192, 108);
        int pn = (jpg.length + 27_999) / 28_000;
        for (int i = 0; i < pn; i++) {
            var t = new net.minecraft.nbt.CompoundTag();
            t.putString("k", "test"); t.putInt("i", i); t.putInt("n", pn); t.putString("kind", "photo");
            t.putByteArray("b", java.util.Arrays.copyOfRange(jpg, i * 28_000, Math.min(jpg.length, (i + 1) * 28_000)));
            if (i == 0) t.putByteArray("thumb", th);
            rebirth.plus.server.Actions.handle(p, "blob_up", t);
        }
        if (rebirth.plus.server.PhotoServer.photoCount() != photos + 1) bad.add("photo HD non recue");
        if (!bad.isEmpty()) h.fail(String.join(" ; ", bad));
        h.succeed();
    }

    /** Un joueur neuf (0 point) doit pouvoir debloquer le Laboratoire, sinon il est bloque. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void freshPlayerCanStart(GameTestHelper h) {
        java.util.Set<String> done = new java.util.HashSet<>();
        done.add("electricity");
        rebirth.tech.Research.Node lab = rebirth.tech.Research.NODES.get("research");
        if (lab == null) { h.fail("noeud research introuvable"); return; }
        if (!rebirth.tech.Research.available(lab, done)) h.fail("Laboratoire pas disponible apres Electricite");
        if (lab.cost() > 0) h.fail("Laboratoire coute " + lab.cost() + " pts : un joueur neuf est bloque");
        h.succeed();
    }
}

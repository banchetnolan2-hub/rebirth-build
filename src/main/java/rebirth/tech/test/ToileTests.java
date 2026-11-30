package rebirth.tech.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import rebirth.tech.MachineType;
import rebirth.tech.RebirthTech;
import rebirth.tech.Reg;
import rebirth.tech.Research;
import rebirth.tech.be.MachineBE;
import rebirth.tech.block.MachineBlock;
import rebirth.tech.data.TechData;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** v9 : tests de la grande toile (nouvelles machines, remboursement du Replicateur, coherence de l'arbre). */
@GameTestHolder(RebirthTech.MODID)
@PrefixGameTestTemplate(false)
public class ToileTests {
    private static MachineBE place(GameTestHelper h, BlockPos p, MachineType t, Direction facing) {
        h.setBlock(p, Reg.MACHINES.get(t).get().defaultBlockState().setValue(MachineBlock.FACING, facing));
        MachineBE be = (MachineBE) h.getBlockEntity(p);
        be.energy.set(be.energy.capacity());
        return be;
    }

    private static MachineBE place(GameTestHelper h, MachineType t) { return place(h, new BlockPos(4, 1, 4), t, Direction.NORTH); }

    private static void expect(GameTestHelper h, MachineBE be, int slot, net.minecraft.world.item.Item it) {
        h.succeedWhen(() -> { if (!be.inv.getStackInSlot(slot).is(it)) h.fail("attendu " + it + " en case " + slot + ", trouve " + be.inv.getStackInSlot(slot) + " (statut " + be.status + ")"); });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void rollingMill(GameTestHelper h) {
        MachineBE be = place(h, MachineType.ROLLING_MILL);
        be.inv.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 4));
        expect(h, be, 1, Reg.IRON_ROD.get());
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void wireDrawer(GameTestHelper h) {
        MachineBE be = place(h, MachineType.WIRE_DRAWER);
        be.inv.setStackInSlot(0, new ItemStack(Reg.COPPER_ROD.get(), 4));
        expect(h, be, 1, Reg.COPPER_WIRE.get());
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void refinery(GameTestHelper h) {
        MachineBE be = place(h, MachineType.REFINERY);
        be.inv.setStackInSlot(0, new ItemStack(Items.COAL, 4));
        expect(h, be, 1, Reg.TAR.get());
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void circuitFactory(GameTestHelper h) {
        MachineBE be = place(h, MachineType.CIRCUIT_FACTORY);
        be.inv.setStackInSlot(0, new ItemStack(Reg.COPPER_PLATE.get(), 2));
        be.inv.setStackInSlot(1, new ItemStack(Reg.COPPER_WIRE.get(), 4));
        expect(h, be, 2, Reg.CIRCUIT_BOARD.get());
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void chemPlant(GameTestHelper h) {
        MachineBE be = place(h, MachineType.CHEM_PLANT);
        be.tank = 4000;
        be.inv.setStackInSlot(0, new ItemStack(Reg.TAR.get(), 4));
        be.inv.setStackInSlot(1, new ItemStack(Items.SAND, 2));
        expect(h, be, 2, Reg.PLASTIC.get());
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void assemblyLine(GameTestHelper h) {
        // machine tournee vers le nord : les 3 tapis sont derriere elle (au sud)
        MachineBE be = place(h, new BlockPos(4, 1, 2), MachineType.ASSEMBLY_LINE, Direction.NORTH);
        for (int i = 1; i <= 3; i++) h.setBlock(new BlockPos(4, 1, 2 + i), Reg.CONVEYOR.get().defaultBlockState());
        be.inv.setStackInSlot(0, new ItemStack(Reg.IRON_PLATE.get(), 2));
        be.inv.setStackInSlot(1, new ItemStack(Reg.MOTOR.get(), 1));
        be.inv.setStackInSlot(2, new ItemStack(Reg.PROCESSOR.get(), 1));
        expect(h, be, 3, Reg.ROBOT_ARM.get());
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void assemblyLineNeedsBelts(GameTestHelper h) {
        MachineBE be = place(h, MachineType.ASSEMBLY_LINE);
        be.inv.setStackInSlot(0, new ItemStack(Reg.IRON_PLATE.get(), 2));
        be.inv.setStackInSlot(1, new ItemStack(Reg.MOTOR.get(), 1));
        be.inv.setStackInSlot(2, new ItemStack(Reg.PROCESSOR.get(), 1));
        h.runAfterDelay(60, () -> {
            if (!be.inv.getStackInSlot(3).isEmpty()) h.fail("la chaine sans tapis ne doit rien produire");
            if (be.status != MachineBE.STRUCTURE) h.fail("statut attendu : structure incomplete, trouve " + be.status);
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void greenhouse(GameTestHelper h) {
        MachineBE be = place(h, MachineType.GREENHOUSE);
        be.inv.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS, 1));
        be.inv.setStackInSlot(1, new ItemStack(Items.BONE_MEAL, 4));
        h.succeedWhen(() -> {
            boolean wheat = false;
            for (int i = 2; i < be.inv.getSlots(); i++) if (be.inv.getStackInSlot(i).is(Items.WHEAT)) wheat = true;
            if (!wheat) h.fail("la serre doit donner du ble (statut " + be.status + ")");
            if (!be.inv.getStackInSlot(0).is(Items.WHEAT_SEEDS)) h.fail("la graine doit rester dans la serre");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void launcherFires(GameTestHelper h) {
        MachineBE be = place(h, MachineType.LAUNCHER);
        var p = h.makeMockPlayer();
        be.setOwner(p);
        TechData.get().of(p.getUUID()).done.add("fw_rockets");
        be.fwMode = 1;
        be.inv.setStackInSlot(0, new ItemStack(Items.GUNPOWDER, 4));
        h.setBlock(new BlockPos(5, 1, 4), Blocks.REDSTONE_BLOCK);
        h.succeedWhen(() -> {
            int n = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.projectile.FireworkRocketEntity.class,
                    new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(4, 1, 4))).inflate(40)).size();
            if (n < 1) h.fail("aucune fusee lancee");
            if (be.inv.getStackInSlot(0).getCount() != 3) h.fail("1 poudre doit etre consommee");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void replicatorRefund(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        TechData.P d = TechData.get().of(id);
        d.machines.add(new TechData.M("replicator", "minecraft:overworld", 0L));
        d.machines.add(new TechData.M("replicator", "minecraft:overworld", 1L));
        d.done.add("replication");
        long before = d.coins;
        rebirth.tech.server.Refund.run();
        if (d.coins - before != 2L * rebirth.tech.server.Refund.PER_MACHINE + rebirth.tech.server.Refund.PER_RESEARCH) h.fail("remboursement faux : " + (d.coins - before));
        if (d.done.contains("replication") || !d.machines.isEmpty()) h.fail("le replicateur doit disparaitre des donnees");
        long again = d.coins;
        rebirth.tech.server.Refund.run();
        if (d.coins != again) h.fail("le remboursement ne doit avoir lieu qu'une fois");
        TechData.get().players.remove(id);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void webIsConsistent(GameTestHelper h) {
        if (Research.NODES.size() < 110) h.fail("la toile doit avoir plus de 110 recherches : " + Research.NODES.size());
        Set<Long> pos = new HashSet<>();
        for (Research.Node n : Research.NODES.values()) {
            for (String r : n.requires()) if (!Research.NODES.containsKey(r)) h.fail(n.id() + " demande une recherche inconnue : " + r);
            if (!pos.add(((long) n.x() << 32) ^ (n.y() & 0xFFFFFFFFL))) h.fail("deux recherches au meme endroit : " + n.id());
            for (String c : n.items()) {
                String[] k = Research.cost(c);
                if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(new net.minecraft.resources.ResourceLocation(k[0])).isEmpty())
                    h.fail(n.id() + " demande un objet inconnu : " + k[0]);
            }
            for (String u : n.unlocks()) if (!Reg.ALL.containsKey(u)) h.fail(n.id() + " debloque un bloc inconnu : " + u);
        }
        // tout est atteignable depuis "Electricite"
        Set<String> done = new HashSet<>(Set.of("electricity"));
        boolean grew = true;
        while (grew) {
            grew = false;
            for (Research.Node n : Research.NODES.values()) if (!done.contains(n.id()) && done.containsAll(n.requires())) { done.add(n.id()); grew = true; }
        }
        if (done.size() != Research.NODES.size()) {
            Set<String> miss = new HashSet<>(Research.NODES.keySet());
            miss.removeAll(done);
            h.fail("recherches impossibles a atteindre : " + miss);
        }
        h.succeed();
    }
}

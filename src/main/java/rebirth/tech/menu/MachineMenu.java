package rebirth.tech.menu;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.SlotItemHandler;
import rebirth.tech.MachineType;
import rebirth.tech.Reg;
import rebirth.tech.be.MachineBE;

/** Menu commun a toutes les machines. Les positions des cases dependent du type. */
public class MachineMenu extends AbstractContainerMenu {
    public final MachineBE be;
    public final MachineType type;
    public final ContainerData data;
    private final int machineSlots;
    private int upgradeEnd;

    public static MachineMenu client(int id, Inventory inv, FriendlyByteBuf buf) {
        MachineBE be = (MachineBE) inv.player.level().getBlockEntity(buf.readBlockPos());
        return new MachineMenu(id, inv, be, new SimpleContainerData(11));
    }

    public MachineMenu(int id, Inventory pinv, MachineBE be, ContainerData data) {
        super(Reg.MENU.get(), id);
        this.be = be;
        this.type = be.type;
        this.data = data;
        addDataSlots(data);
        int n = 0;
        for (int i = 0; i < type.inputs; i++) { int[] p = inputPos(type, i); addSlot(new SlotItemHandler(be.inv, i, p[0], p[1])); n++; }
        for (int i = 0; i < type.outputs; i++) {
            int[] p = outputPos(type, i);
            addSlot(new SlotItemHandler(be.inv, type.inputs + i, p[0], p[1]) {
                @Override public boolean mayPlace(ItemStack s) { return false; }
            });
            n++;
        }
        machineSlots = n;
        if (type.upgradable()) for (int i = 0; i < MachineBE.UPGRADE_SLOTS; i++) addSlot(new SlotItemHandler(be.upgrades, i, 184, 22 + i * 20));
        upgradeEnd = slots.size();
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(pinv, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(pinv, c, 8 + c * 18, 142));
    }

    public static int[] inputPos(MachineType t, int i) {
        return switch (t) {
            case ASSEMBLER -> new int[]{26 + (i % 3) * 18, 26 + (i / 3) * 18};
            case FARM -> new int[]{44, 53};
            case COMBUSTION, FUSION, MAGMA, ANTIMATTER -> new int[]{144, 53};
            case CHARGER -> new int[]{53 + i * 18, 35};
            case RECYCLER, MOB_FARM -> new int[]{44, 35};
            case RESEARCH -> new int[]{80, 53};
            case SORTER, DRONE -> new int[]{62 + (i % 3) * 18, 17 + (i / 3) * 18};
            case PRINTER -> new int[]{56, i == 0 ? 26 : 50};
            case CIRCUIT_FACTORY, CHEM_PLANT -> new int[]{34 + i * 20, 35};
            case ASSEMBLY_LINE -> new int[]{26 + i * 18, 35};
            case GREENHOUSE -> new int[]{44, i == 0 ? 26 : 50};
            case LAUNCHER -> new int[]{26 + i * 18, 53};
            default -> new int[]{56, 35};
        };
    }

    public static int[] outputPos(MachineType t, int i) {
        return switch (t) {
            case QUARRY, FARM, RECYCLER, MOB_FARM, VACUUM -> new int[]{98 + (i % 3) * 18, 17 + (i / 3) * 18};
            case GREENHOUSE -> new int[]{98 + (i % 3) * 18, 26 + (i / 3) * 18};
            case ASSEMBLER -> new int[]{134, 35};
            default -> new int[]{116 + i * 18, 35};
        };
    }

    public int energy() { return (data.get(0) & 0xFFFF) | ((data.get(1) & 0xFFFF) << 16); }
    public int capacity() { return (data.get(2) & 0xFFFF) | ((data.get(3) & 0xFFFF) << 16); }
    public int progress() { return data.get(4) & 0xFFFF; }
    public int maxProgress() { return data.get(5) & 0xFFFF; }
    public int tank() { return data.get(6) & 0xFFFF; }
    public int status() { return data.get(7); }
    public int rate() { return (data.get(8) & 0xFFFF) | ((data.get(10) & 0xFFFF) << 16); }
    public int extra() { return data.get(9); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem(), copy = s.copy();
        if (index < upgradeEnd) {
            if (!moveItemStackTo(s, upgradeEnd, slots.size(), true)) return ItemStack.EMPTY;
        } else if (s.getItem() instanceof rebirth.tech.item.SimpleItems.Module && type.upgradable()) {
            if (!moveItemStackTo(s, machineSlots, upgradeEnd, false)) return ItemStack.EMPTY;
        } else {
            if (type.inputs == 0 || !be.validInput(s) || !moveItemStackTo(s, 0, type.inputs, false)) return ItemStack.EMPTY;
        }
        if (s.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player p) {
        return !be.isRemoved() && p.distanceToSqr(be.getBlockPos().getX() + 0.5, be.getBlockPos().getY() + 0.5, be.getBlockPos().getZ() + 0.5) < 64;
    }
}

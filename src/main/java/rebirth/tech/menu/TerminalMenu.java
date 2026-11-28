package rebirth.tech.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import rebirth.tech.MachineType;
import rebirth.tech.Reg;
import rebirth.tech.be.MachineBE;
import rebirth.tech.logic.Pipes;
import rebirth.tech.net.TNet;

import java.util.*;

/** Terminal de stockage : voit tous les inventaires relies par des tuyaux (ou colles au terminal). */
public class TerminalMenu extends AbstractContainerMenu {
    public static final int GRID_Y = 30, INV_Y = 150;
    public final BlockPos pos;
    private final Player player;
    private int ticks;
    private int lastHash = 0;

    public static TerminalMenu client(int id, Inventory inv, FriendlyByteBuf buf) { return new TerminalMenu(id, inv, buf.readBlockPos()); }

    public TerminalMenu(int id, Inventory pinv, BlockPos pos) {
        super(Reg.TERMINAL_MENU.get(), id);
        this.pos = pos;
        this.player = pinv.player;
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(pinv, c + r * 9 + 9, 8 + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(pinv, c, 8 + c * 18, INV_Y + 58));
    }

    // ------------------------------------------------------------------ reseau
    public static List<IItemHandler> handlers(Level level, BlockPos start) {
        List<IItemHandler> out = new ArrayList<>();
        List<IItemHandler> machines = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> q = new ArrayDeque<>();
        q.add(start); seen.add(start);
        int guard = 0;
        while (!q.isEmpty() && guard++ < 1024) {
            BlockPos p = q.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (!seen.add(n)) continue;
                if (Pipes.isPipe(level, n)) { q.add(n); continue; }
                BlockEntity be = level.getBlockEntity(n);
                if (be == null) continue;
                if (be instanceof MachineBE m && (m.type == MachineType.TERMINAL)) continue;
                IItemHandler h = be.getCapability(ForgeCapabilities.ITEM_HANDLER, d.getOpposite()).orElse(null);
                if (h == null) continue;
                (be instanceof MachineBE ? machines : out).add(h);
            }
        }
        out.addAll(machines);
        return out;
    }

    private List<IItemHandler> net() { return handlers(player.level(), pos); }

    public ItemStack insert(ItemStack s) {
        ItemStack left = s;
        for (IItemHandler h : net()) {
            left = ItemHandlerHelper.insertItemStacked(h, left, false);
            if (left.isEmpty()) break;
        }
        return left;
    }

    public ItemStack extract(ItemStack proto, int amount) {
        ItemStack got = ItemStack.EMPTY;
        for (IItemHandler h : net()) {
            for (int i = 0; i < h.getSlots() && amount > 0; i++) {
                ItemStack s = h.getStackInSlot(i);
                if (!ItemStack.isSameItemSameTags(s, proto)) continue;
                ItemStack e = h.extractItem(i, amount, false);
                if (e.isEmpty()) continue;
                if (got.isEmpty()) got = e; else got.grow(e.getCount());
                amount -= e.getCount();
            }
            if (amount <= 0) break;
        }
        return got;
    }

    /** Liste agregee pour l'ecran. */
    private ListTag snapshot() {
        Map<String, ItemStack> agg = new LinkedHashMap<>();
        Map<String, Long> counts = new HashMap<>();
        for (IItemHandler h : net()) {
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (s.isEmpty()) continue;
                String key = s.getItem().toString() + (s.hasTag() ? s.getTag().toString() : "");
                agg.putIfAbsent(key, s.copyWithCount(1));
                counts.merge(key, (long) s.getCount(), Long::sum);
            }
        }
        ListTag l = new ListTag();
        agg.forEach((k, s) -> {
            CompoundTag t = new CompoundTag();
            t.put("i", s.save(new CompoundTag()));
            t.putLong("n", counts.get(k));
            l.add(t);
        });
        return l;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (!(player instanceof ServerPlayer sp) || ticks++ % 10 != 0) return;
        ListTag l = snapshot();
        int h = l.hashCode();
        if (h == lastHash && ticks > 1) return;
        lastHash = h;
        CompoundTag t = new CompoundTag();
        t.put("items", l);
        TNet.to(sp, new TNet.TermSync(t));
    }

    public void forceResync() { lastHash = 0; ticks = 0; }

    /** 0 = prendre une pile, 1 = prendre 1, 2 = deposer ce qu'on tient, 3 = prendre une pile vers le curseur */
    public void action(ServerPlayer p, int mode, ItemStack proto) {
        switch (mode) {
            case 0, 1, 3 -> {
                ItemStack got = extract(proto, mode == 1 ? 1 : proto.getMaxStackSize());
                if (got.isEmpty()) break;
                if (mode == 3 && getCarried().isEmpty()) setCarried(got);
                else if (!p.getInventory().add(got)) { ItemStack left = insert(got); if (!left.isEmpty()) p.drop(left, false); }
            }
            case 2 -> {
                ItemStack c = getCarried();
                if (!c.isEmpty()) setCarried(insert(c));
            }
            default -> {}
        }
        forceResync();
        broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || p.level().isClientSide) return ItemStack.EMPTY;
        ItemStack s = slot.getItem();
        ItemStack left = insert(s.copy());
        slot.set(left);
        forceResync();
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player p) {
        return p.level().getBlockEntity(pos) instanceof MachineBE && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) < 64;
    }
}

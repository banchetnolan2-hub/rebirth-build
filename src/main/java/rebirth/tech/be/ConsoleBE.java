package rebirth.tech.be;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import rebirth.tech.Reg;
import rebirth.tech.item.CartridgeItem;

/** La console garde la cartouche inseree. */
public class ConsoleBE extends BlockEntity {
    public ItemStack cart = ItemStack.EMPTY;
    /** manettes rangees dans la console : 2 fournies, jusqu'a 4 */
    public int pads = 2;

    public ConsoleBE(BlockPos p, BlockState s) { super(Reg.CONSOLE_BE.get(), p, s); }

    public String game() { return cart.isEmpty() ? "" : CartridgeItem.game(cart); }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        if (!cart.isEmpty()) t.put("cart", cart.save(new CompoundTag()));
        t.putInt("pads", pads);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        cart = t.contains("cart") ? ItemStack.of(t.getCompound("cart")) : ItemStack.EMPTY;
        pads = t.contains("pads") ? Math.max(2, Math.min(4, t.getInt("pads"))) : 2;
    }
}
